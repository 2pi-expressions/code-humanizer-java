// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.cli;

import com.twopiexpressions.humanizer.java.engine.Layout;
import com.twopiexpressions.humanizer.java.engine.RepairScope;
import com.twopiexpressions.humanizer.java.syntax.SourceText;
import java.io.IOException;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Resolves changed-line inputs relative to the caller and applies the full-file promotion policy.
 */
public final class ChangeSelection {

    static final Map<String, String> SETTINGS = Map.ofEntries(
        Map.entry("changed", "all, head, index, or tree (default all)"),
        Map.entry("before-tree", "baseline directory for one after tree"),
        Map.entry("spillover", "strict or minimal (default strict)"),
        Map.entry("full-on", "both, repair, format, or never (default both)"),
        Map.entry("full-change-percent", "changed percentage, 100 disables (default 75)"),
        Map.entry("full-unchanged-max", "maximum unchanged run threshold, 0 disables (default 10)"),
        Map.entry("full-unchanged-percentile", "unchanged run percentile rank (default 75)"),
        Map.entry("full-unchanged-percentile-max", "percentile run threshold, 0 disables (default 3)"),
        Map.entry("full-trigger", "or or and (default or)")
    );

    /**
     * A baseline file and its corresponding working file.
     *
     * @param before the baseline file the working file is compared with
     * @param after the working file whose changed lines are selected
     */
    public record Pair(Path before, Path after) {
    }

    private final String git;
    private final Path tree;
    private final Map<Path, List<Range>> ranges = new LinkedHashMap<>();
    private final Map<Path, Path> pairs = new LinkedHashMap<>();
    private final Map<Path, GitBaseline> repositories = new HashMap<>();
    private final RepairScope.Spillover spillover;
    private final String fullOn;
    private final int percent;
    private final int longest;
    private final int percentile;
    private final int percentileMax;
    private final boolean allTriggers;

    private record Range(int first, int last) {
    }

    /**
     * Builds a selection for one invocation from merged settings and any explicit range or pair arguments.
     *
     * @param settings merged settings, including the change-selection and full-file promotion settings
     * @param directory the caller's directory, against which relative paths resolve
     * @param lines {@code --lines} arguments, each a file and its one-based line ranges
     * @param comparisons {@code --compare} arguments, each a baseline file and its working file
     */
    public ChangeSelection(Map<String, String> settings, Path directory, List<String> lines, List<Pair> comparisons) {
        if (!lines.isEmpty() && !comparisons.isEmpty()) {
            throw new IllegalArgumentException("Choose either --lines or --compare");
        }
        String fallback = settings.containsKey("before-tree") ? "tree" : "all";
        String selected = choice(settings, "changed", fallback, "all", "head", "index", "staged", "tree");
        String changed = lines.isEmpty() && comparisons.isEmpty() ? selected : "all";
        git = switch (changed) {
            case "head" -> "head";
            case "index", "staged" -> "index";
            default -> null;
        };
        if (changed.equals("tree") && !settings.containsKey("before-tree")) {
            throw new IllegalArgumentException("Tree comparison requires --before-tree");
        }
        tree = changed.equals("tree") ? resolve(directory, Path.of(settings.get("before-tree"))) : null;
        for (String lineSpec : lines) {
            int colon = lineSpec.lastIndexOf(':');
            if (colon <= 0) {
                throw new IllegalArgumentException("--lines takes <file>:<first[-last],...>");
            }
            Path file = resolve(directory, Path.of(lineSpec.substring(0, colon)));
            List<Range> fileRanges = ranges.computeIfAbsent(file, unused -> new ArrayList<>());
            for (String range : lineSpec.substring(colon + 1).split(",", -1)) {
                String[] ends = range.split("-", -1);
                int first = number("line", ends[0], 1, Integer.MAX_VALUE - 1);
                int last = ends.length == 2 ? number("line", ends[1], first, Integer.MAX_VALUE - 1) : first;
                if (ends.length > 2) {
                    throw new IllegalArgumentException("Invalid line range " + range);
                }
                fileRanges.add(new Range(first, last));
            }
        }
        for (Pair comparison : comparisons) {
            Path before = resolve(directory, comparison.before());
            Path after = resolve(directory, comparison.after());
            if (before.equals(after) || pairs.putIfAbsent(after, before) != null) {
                throw new IllegalArgumentException(
                    "Comparison requires a distinct baseline and one pair per file: " + after
                );
            }
        }
        if (pairs.values().stream().anyMatch(pairs::containsKey)) {
            throw new IllegalArgumentException("A baseline file cannot also be an after file in the same run");
        }
        spillover = RepairScope.Spillover.valueOf(
            choice(settings, "spillover", "strict", "strict", "minimal").toUpperCase(Locale.ROOT)
        );
        fullOn = choice(settings, "full-on", "both", "both", "repair", "format", "never");
        percent = threshold(settings, "full-change-percent", 75, 0, 100);
        longest = threshold(settings, "full-unchanged-max", 10, 0, Integer.MAX_VALUE);
        percentile = threshold(settings, "full-unchanged-percentile", 75, 1, 100);
        percentileMax = threshold(settings, "full-unchanged-percentile-max", 3, 0, Integer.MAX_VALUE);
        allTriggers = choice(settings, "full-trigger", "or", "or", "and").equals("and");
    }

    private static Path resolve(Path directory, Path path) {
        return directory.resolve(path).toAbsolutePath().normalize();
    }

    private static String choice(Map<String, String> settings, String name, String fallback, String... choices) {
        String value = settings.getOrDefault(name, fallback).strip().toLowerCase(Locale.ROOT);
        if (!List.of(choices).contains(value)) {
            throw new IllegalArgumentException(name + " takes " + String.join(", ", choices));
        }
        return value;
    }

    private static int threshold(Map<String, String> settings, String name, int fallback, int min, int max) {
        return number(name, settings.getOrDefault(name, Integer.toString(fallback)), min, max);
    }

    private static int number(String name, String value, int min, int max) {
        try {
            int result = Integer.parseInt(value.strip());
            if (result >= min && result <= max) {
                return result;
            }
        } catch (NumberFormatException ignored) {
            // Report the setting and its permitted range below.
        }
        throw new IllegalArgumentException(name + " must be between " + min + " and " + max + ": " + value);
    }

    boolean partial() {
        return git != null || tree != null || !ranges.isEmpty() || !pairs.isEmpty();
    }

    /**
     * Supplies the source paths when the invocation identifies files through comparisons or Git.
     *
     * @param directory the caller's directory; Git selection returns only changed Java files below it
     *
     * @return the selected source files, empty when the invocation names its files explicitly
     *
     * @throws IOException when the Git repository cannot be read
     */
    public List<Path> defaultPaths(Path directory) throws IOException {
        if (git != null) {
            GitBaseline repository = repository(directory);
            return (
                repository.paths().stream().filter(path -> path.startsWith(directory))
                .filter(
                    path -> path.toString().endsWith(".java") && Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)
                )
                .sorted().toList()
            );
        }
        return !pairs.isEmpty() ? List.copyOf(pairs.keySet()) : List.copyOf(ranges.keySet());
    }

    boolean treeComparison() {
        return tree != null;
    }

    void validateInputs(List<Runner.Input> inputs) {
        if (tree != null && !Files.isDirectory(tree)) {
            throw new IllegalArgumentException("No such baseline directory: " + tree);
        }
        if (tree != null && inputs.stream().map(Runner.Input::root).distinct().count() > 1) {
            throw new IllegalArgumentException("--before-tree compares one after source tree");
        }
        for (Path required : pairs.keySet()) {
            if (inputs.stream().noneMatch(input -> input.file().equals(required))) {
                throw new IllegalArgumentException("Compared file is outside the selected inputs: " + required);
            }
        }
        for (Path required : ranges.keySet()) {
            if (inputs.stream().noneMatch(input -> input.file().equals(required))) {
                throw new IllegalArgumentException("Line range is outside the selected inputs: " + required);
            }
        }
    }

    Path baselineFile(Runner.Input input) {
        return tree == null ? pairs.get(input.file()) : tree.resolve(input.relative());
    }

    boolean overlapsBaselineTree(Path destination) throws IOException {
        return tree != null && Files.isDirectory(tree) && destination.startsWith(tree.toRealPath());
    }

    private GitBaseline repository(Path path) throws IOException {
        Path root = GitBaseline.root(path);
        GitBaseline baseline = repositories.get(root);
        if (baseline == null) {
            baseline = new GitBaseline(root, git);
            repositories.put(root, baseline);
        }
        return baseline;
    }

    BitSet changed(Runner.Input input, byte[] current, Charset charset) throws IOException {
        Path file = input.file();
        if (!ranges.isEmpty()) {
            BitSet selected = new BitSet();
            List<Range> requested = ranges.get(file);
            if (requested != null) {
                String text = currentText(current, charset);
                if (text == null) {
                    return unreadable();
                }
                long lines = text.lines().count();
                for (Range range : requested) {
                    if (range.last() > lines) {
                        throw new IllegalArgumentException("Line range extends beyond " + file);
                    }
                    selected.set(range.first(), range.last() + 1);
                }
            }
            return selected;
        }
        byte[] before;
        if (git != null) {
            GitBaseline repository = repository(file.getParent());
            if (!repository.contains(file) || repository.identical(file, current)) {
                return new BitSet();
            }
            before = repository.before(file);
        } else {
            Path baseline = baselineFile(input);
            if (baseline == null) {
                return new BitSet();
            }
            before = tree != null && Files.notExists(baseline) ? new byte[0] : Files.readAllBytes(baseline);
        }
        if (Arrays.equals(before, current)) {
            return new BitSet();
        }
        String text = currentText(current, charset);
        if (text == null) {
            return unreadable();
        }
        try {
            return ChangedLines.compare(SourceText.decode(before, charset).text(), text);
        } catch (CharacterCodingException e) {
            throw new IOException("Cannot decode baseline for " + file + " as " + charset.name(), e);
        }
    }

    private static String currentText(byte[] current, Charset charset) {
        try {
            return SourceText.decode(current, charset).text();
        } catch (CharacterCodingException e) {
            return null;
        }
    }

    private static BitSet unreadable() {
        // Let the normal source reader report the decoding failure.
        BitSet lines = new BitSet();
        lines.set(1);
        return lines;
    }

    RepairScope scope(Layout layout, BitSet changed, Runner.Mode mode) {
        if (fullOn.equals("both") || fullOn.equals(mode == Runner.Mode.FORMAT ? "format" : "repair")) {
            ChangedLines.Size size = ChangedLines.measure(layout, changed);
            List<Integer> runs = size.runs();
            int rank = (int) ((runs.size() * (long) percentile + 99) / 100);
            int enabled = (percent < 100 ? 1 : 0) + (longest > 0 ? 1 : 0) + (percentileMax > 0 ? 1 : 0);
            int met = 0;
            if (percent < 100 && size.total() > 0 && 100L * size.modified() >= (long) percent * size.total()) {
                met++;
            }
            if (longest > 0 && (runs.isEmpty() || runs.get(runs.size() - 1) <= longest)) {
                met++;
            }
            if (percentileMax > 0 && (rank == 0 || runs.get(rank - 1) <= percentileMax)) {
                met++;
            }
            if (met > 0 && (!allTriggers || met == enabled)) {
                return null;
            }
        }
        return new RepairScope(changed, spillover);
    }
}
