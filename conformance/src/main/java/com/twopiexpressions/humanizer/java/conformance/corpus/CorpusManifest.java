package com.twopiexpressions.humanizer.java.conformance.corpus;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Reads {@code conformance/corpus.txt}.
 */
public final class CorpusManifest {

    /**
     * Not instantiable: static members only.
     */
    private CorpusManifest() {
        // Static methods only.
    }

    /**
     * Reads a manifest file.
     *
     * @param file the file
     *
     * @throws IOException when a file cannot be read or written
     */
    public static List<CorpusEntry> read(Path file) throws IOException {
        return parse(Files.readAllLines(file, StandardCharsets.UTF_8));
    }

    /**
     * Parses manifest lines; {@code #} starts a comment.
     *
     * @param lines the lines
     */
    public static List<CorpusEntry> parse(List<String> lines) {
        List<CorpusEntry> entries = new ArrayList<>();
        Set<String> ids = new HashSet<>();

        for (int i = 0; i < lines.size(); i++) {
            String line = stripComment(lines.get(i)).strip();

            if (line.isEmpty()) {
                continue;
            }
            try {
                CorpusEntry entry = parseEntry(line.split("\\s+"));

                if (!ids.add(entry.id())) {
                    throw new IllegalArgumentException("Duplicate entry id " + entry.id());
                }
                entries.add(entry);
            } catch (IllegalArgumentException e) {
                throw new IllegalArgumentException("Corpus manifest line " + (i + 1) + ": " + e.getMessage(), e);
            }
        }
        return List.copyOf(entries);
    }

    /**
     * A manifest line without its comment.
     *
     * @param line the line
     *
     * @return the line before {@code #}
     */
    private static String stripComment(String line) {
        int hash = line.indexOf('#');
        return hash < 0 ? line : line.substring(0, hash);
    }

    /**
     * An entry from a manifest line's columns: id, tier, source level, indent, continuation, kind, and origin.
     *
     * @param columns the columns
     *
     * @return the entry
     */
    private static CorpusEntry parseEntry(String[] columns) {
        if (columns.length < 7) {
            throw new IllegalArgumentException("Expected: id tier level indent cont origin");
        }
        int level = Integer.parseInt(columns[2]);

        if (level < 8 || level > 25) {
            throw new IllegalArgumentException("Source level must be from 8 to 25: " + level);
        }
        Style style = new Style(IndentUnit.parse(columns[3]), Integer.parseInt(columns[4]));
        Origin origin = switch (columns[5]) {
            case "maven" -> {
                if (columns.length != 7) {
                    throw new IllegalArgumentException("A maven origin takes exactly one coordinate");
                }
                yield new Origin.Maven(columns[6]);
            }
            case "local" -> new Origin.Local(Arrays.asList(columns).subList(6, columns.length));
            default -> throw new IllegalArgumentException("Origin must be 'maven' or 'local': " + columns[5]);
        };
        return new CorpusEntry(columns[0], Tier.parse(columns[1]), level, style, origin);
    }
}
