// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.conformance.compare;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * {@code conformance/rule-map.txt}: how each reference rule relates to the new rules.
 */
public final class RuleMap {

    /**
     * The mapping of a reference rule that is reported but never compared.
     */
    public static final String POLICY = "policy";

    /**
     * The mapping of a reference rule whose new rule does not exist yet.
     */
    public static final String UNMIGRATED = "unmigrated";

    private final Map<String, String> mappings;

    /**
     * Creates a map.
     *
     * @param mappings this implementation's rule for each reference rule
     */
    private RuleMap(Map<String, String> mappings) {
        this.mappings = mappings;
    }

    /**
     * Reads a rule map file.
     *
     * @param file the file
     *
     * @throws IOException when a file cannot be read or written
     */
    public static RuleMap read(Path file) throws IOException {
        return parse(Files.readAllLines(file, StandardCharsets.UTF_8));
    }

    /**
     * Parses lines of a reference rule and its mapping; {@code #} starts a comment.
     *
     * @param lines the lines
     */
    public static RuleMap parse(List<String> lines) {
        Map<String, String> mappings = new LinkedHashMap<>();

        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            int hash = line.indexOf('#');
            String content = (hash < 0 ? line : line.substring(0, hash)).strip();

            if (content.isEmpty()) {
                continue;
            }
            String[] columns = content.split("\\s+");

            if (columns.length != 2) {
                throw new IllegalArgumentException(
                    "Rule map line " + (i + 1) + ": expected a reference rule and its mapping"
                );
            }
            if (mappings.put(columns[0], columns[1]) != null) {
                throw new IllegalArgumentException("Rule map line " + (i + 1) + ": duplicate rule " + columns[0]);
            }
        }
        return new RuleMap(mappings);
    }

    /**
     * The reference rules listed.
     */
    public Set<String> rules() {
        return Set.copyOf(mappings.keySet());
    }

    /**
     * A reference rule's mapping; an unlisted rule is unmigrated.
     *
     * @param referenceRule the reference checker's rule
     */
    public String mapping(String referenceRule) {
        return mappings.getOrDefault(referenceRule, UNMIGRATED);
    }

    /**
     * The new rule a reference rule is compared with, if any.
     *
     * @param referenceRule the reference checker's rule
     */
    public Optional<String> target(String referenceRule) {
        String mapping = mapping(referenceRule);
        return mapping.equals(POLICY) || mapping.equals(UNMIGRATED) ? Optional.empty() : Optional.of(mapping);
    }

    /**
     * All new rules that some reference rule is compared with.
     */
    public Set<String> targets() {
        return (
            mappings.values()
            .stream()
            .filter(mapping -> !mapping.equals(POLICY) && !mapping.equals(UNMIGRATED))
            .collect(Collectors.toUnmodifiableSet())
        );
    }
}
