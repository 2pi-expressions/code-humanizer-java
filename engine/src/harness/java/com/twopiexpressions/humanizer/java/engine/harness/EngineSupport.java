// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.engine.harness;

import com.twopiexpressions.humanizer.java.conformance.corpus.SourceUnit;
import com.twopiexpressions.humanizer.java.conformance.corpus.Style;
import com.twopiexpressions.humanizer.java.conformance.transform.TransformResult.LineRange;
import com.twopiexpressions.humanizer.java.engine.CodeStatistics;
import com.twopiexpressions.humanizer.java.engine.Configuration;
import com.twopiexpressions.humanizer.java.engine.FileStatistics;
import com.twopiexpressions.humanizer.java.engine.Layout;
import com.twopiexpressions.humanizer.java.engine.RepairResult;
import com.twopiexpressions.humanizer.java.syntax.Edit;
import com.twopiexpressions.humanizer.java.syntax.Outcome;
import com.twopiexpressions.humanizer.java.syntax.ReadOptions;
import com.twopiexpressions.humanizer.java.syntax.Syntax;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;

/**
 * What the harness components share: reading a corpus file, its configuration, and the lines a repair changed.
 */
final class EngineSupport {

    /**
     * Not instantiable: static members only.
     */
    private EngineSupport() {
        // Static methods only.
    }

    /**
     * Reads a corpus file at its entry's source level.
     *
     * @param unit the corpus file
     */
    static Outcome read(SourceUnit unit) {
        return Syntax.read(unit.bytes(), ReadOptions.of(unit.fileName()).withSourceLevel(unit.sourceLevel()));
    }

    /**
     * The automatic maximum line length of each source root of a corpus entry, by entry and root name.
     */
    private static final Map<String, Integer> AUTOMATIC_LIMITS = new ConcurrentHashMap<>();

    /**
     * The configuration of a corpus entry's style; the other options keep their defaults.
     *
     * @param style the corpus entry's style
     */
    static Configuration configuration(Style style) {
        Configuration.Indent indent = (
            style.indent().tab()
            ? Configuration.Indent.ofTab()
            : Configuration.Indent.ofSpaces(style.indent().spaces())
        );
        return Configuration.defaults().withIndentation(indent, style.continuationLevels());
    }

    /**
     * The configuration of a corpus file, with the automatic maximum line length chosen from all the files of its
     * source root. This profile compares original literal spellings. The runner checks a file's input first, so
     * the first file of a root that reaches
     * here is an input file, and the statistics are those of the input root.
     *
     * @param unit the corpus file
     */
    static Configuration configuration(SourceUnit unit) {
        Configuration base = configuration(unit.style()).toBuilder().stringLiteralReflow(false).build();
        int limit = AUTOMATIC_LIMITS.computeIfAbsent(
            unit.entryId() + "/" + unit.rootName(), key -> automaticLimit(unit, base)
        );
        return base.resolved(limit);
    }

    /**
     * The automatic maximum line length of a corpus file's source root, from the statistics of all its files read at
     * the root's source level, as a front end would choose it for a code base.
     *
     * @param unit a file of the root
     * @param base the configuration the statistics measure with
     *
     * @return the limit
     */
    private static int automaticLimit(SourceUnit unit, Configuration base) {
        List<FileStatistics> files = new ArrayList<>();
        try (Stream<Path> walk = Files.walk(unit.root())) {
            for (Path path : walk.filter(path -> path.toString().endsWith(".java")).sorted().toList()) {
                Outcome outcome = Syntax.read(
                    Files.readAllBytes(path),
                    ReadOptions.of(path.getFileName().toString()).withSourceLevel(unit.sourceLevel())
                );
                if (outcome instanceof Outcome.Read read) {
                    files.add(FileStatistics.of(path.toString(), new Layout(read.model(), base)));
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return CodeStatistics.of(files).automaticLimit();
    }

    /**
     * The input lines a repair changed, merged into ranges. The text is tracked as pieces: runs of input text and runs
     * of text that passes inserted. Each pass's edits split, drop, and insert pieces. Afterwards, input text missing
     * between two surviving runs, or text inserted between them, marks the lines it touches. A removed range that ends
     * at the start of a line, but starts inside another, joins the two, so it marks that line as well.
     *
     * @param input the input
     * @param passes the repair's passes, in order
     */
    static List<LineRange> regions(String input, List<RepairResult.Pass> passes) {
        List<int[]> pieces = new ArrayList<>();
        pieces.add(new int[] { 0, input.length() });
        for (RepairResult.Pass pass : passes) {
            List<Edit> edits = new ArrayList<>(pass.edits());
            edits.sort(Comparator.comparingInt(Edit::start).thenComparingInt(Edit::end));
            for (int k = edits.size() - 1; k >= 0; k--) {
                Edit edit = edits.get(k);
                int first = split(pieces, edit.start());
                int last = split(pieces, edit.end());
                pieces.subList(first, last).clear();
                if (!edit.replacement().isEmpty()) {
                    pieces.add(first, new int[] { -1, edit.replacement().length() });
                }
            }
        }
        int[] lineStarts = lineStarts(input);
        TreeSet<Integer> changed = new TreeSet<>();
        int inCursor = 0;
        boolean inserted = false;
        for (int[] piece : pieces) {
            if (piece[0] < 0) {
                inserted = true;
                continue;
            }
            if (piece[0] > inCursor || inserted) {
                mark(changed, lineStarts, inCursor, piece[0], inserted);
            }
            inCursor = piece[0] + piece[1];
            inserted = false;
        }
        if (inCursor < input.length() || inserted) {
            mark(changed, lineStarts, inCursor, input.length(), inserted);
        }
        List<LineRange> ranges = new ArrayList<>();
        for (int line : changed) {
            if (!ranges.isEmpty() && ranges.get(ranges.size() - 1).last() + 1 >= line) {
                LineRange previous = ranges.remove(ranges.size() - 1);
                ranges.add(new LineRange(previous.first(), Math.max(previous.last(), line)));
            } else {
                ranges.add(new LineRange(line, line));
            }
        }
        return ranges;
    }

    /**
     * Ensures a piece boundary at an offset of the current text, and returns the index of the piece that starts there.
     *
     * @param pieces the pieces of the current text: runs of input text, or of inserted text marked -1
     * @param offset the offset
     */
    private static int split(List<int[]> pieces, int offset) {
        int position = 0;
        for (int i = 0; i < pieces.size(); i++) {
            int[] piece = pieces.get(i);
            if (position == offset) {
                return i;
            }
            if (offset < position + piece[1]) {
                int head = offset - position;
                int[] tail = { piece[0] < 0 ? -1 : piece[0] + head, piece[1] - head };
                piece[1] = head;
                pieces.add(i + 1, tail);
                return i + 1;
            }
            position += piece[1];
        }
        return pieces.size();
    }

    /**
     * Marks the lines a change of input text from one offset to another touches; equal offsets are an insertion. Text
     * inserted where the removed range ends, at the start of a line, changes that line too.
     *
     * @param changed the changed lines, to add to
     * @param lineStarts the offsets where the lines start
     * @param from the input offset where the change starts
     * @param to the input offset where it ends
     * @param inserted whether text was inserted where the removed range ends
     */
    private static void mark(TreeSet<Integer> changed, int[] lineStarts, int from, int to, boolean inserted) {
        int first = lineOf(lineStarts, from);
        int last = lineOf(lineStarts, Math.max(from, to - 1));
        for (int line = first; line <= last; line++) {
            changed.add(line);
        }
        if (
            to > from && Arrays.binarySearch(lineStarts, to) >= 0
            && (inserted || Arrays.binarySearch(lineStarts, from) < 0)
        ) {
            changed.add(lineOf(lineStarts, to));
        }
    }

    /**
     * The offsets where the lines of a text start, for mapping offsets to input lines.
     *
     * @param text the text
     *
     * @return the offsets
     */
    private static int[] lineStarts(String text) {
        List<Integer> starts = new ArrayList<>();
        starts.add(0);
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '\r' && i + 1 < text.length() && text.charAt(i + 1) == '\n') {
                continue;
            }
            if (c == '\n' || c == '\r') {
                starts.add(i + 1);
            }
        }
        return starts.stream().mapToInt(Integer::intValue).toArray();
    }

    /**
     * The 1-based line of an offset.
     *
     * @param lineStarts the offsets where the lines start
     * @param offset the offset
     */
    private static int lineOf(int[] lineStarts, int offset) {
        int low = 0;
        int high = lineStarts.length - 1;
        while (low < high) {
            int middle = (low + high + 1) >>> 1;
            if (lineStarts[middle] <= offset) {
                low = middle;
            } else {
                high = middle - 1;
            }
        }
        return low + 1;
    }
}
