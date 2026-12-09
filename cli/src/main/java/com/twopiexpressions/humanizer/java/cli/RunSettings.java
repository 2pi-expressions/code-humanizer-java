// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.cli;

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Shared settings for reading sources and selecting rules, plus the engine's formatting settings.
 *
 * @param formatting the engine's formatting settings by name
 * @param sourceLevel the Java release whose syntax the sources are read with
 * @param encoding the charset the sources are decoded with
 * @param rules the rule IDs to run; empty runs all rules
 * @param skipRules the rule IDs not to run
 * @param changes the changed-line selection and full-file promotion settings by name
 */
public record RunSettings(
    Map<String, String> formatting,
    int sourceLevel,
    Charset encoding,
    Set<String> rules,
    Set<String> skipRules,
    Map<String, String> changes
) {

    static final Map<String, String> NAMES = Map.of(
        "source-level", "a Java release number, or 0 to infer it",
        "encoding",     "a JVM charset name",
        "rules",        "comma-separated rule IDs (empty means all)",
        "skip-rules",   "comma-separated rule IDs"
    );

    /**
     * Settings without a changed-line policy.
     *
     * @param formatting the engine's formatting settings by name
     * @param sourceLevel the Java release whose syntax the sources are read with
     * @param encoding the charset the sources are decoded with
     * @param rules the rule IDs to run; empty runs all rules
     * @param skipRules the rule IDs not to run
     */
    public RunSettings(
        Map<String, String> formatting, int sourceLevel, Charset encoding, Set<String> rules, Set<String> skipRules
    ) {
        this(formatting, sourceLevel, encoding, rules, skipRules, Map.of());
    }

    /**
     * Parses a merged settings map. The caller provides the inferred source level.
     *
     * @param settings the merged settings by name, from the settings file and the command line
     * @param inferredSourceLevel the source level to use when the settings leave it at 0 or unset
     *
     * @return the parsed settings, with the run settings removed from the formatting settings
     */
    public static RunSettings parse(Map<String, String> settings, int inferredSourceLevel) {
        Map<String, String> formatting = new LinkedHashMap<>(settings);
        String source = formatting.remove("source-level");
        String encoding = formatting.remove("encoding");
        Set<String> rules = ruleList(formatting.remove("rules"));
        Set<String> skipRules = ruleList(formatting.remove("skip-rules"));
        Map<String, String> changes = new LinkedHashMap<>();
        for (String name : ChangeSelection.SETTINGS.keySet()) {
            if (formatting.containsKey(name)) {
                changes.put(name, formatting.remove(name));
            }
        }
        int level = source == null ? 0 : Integer.parseInt(source.strip());
        if (level != 0 && level < 8) {
            throw new IllegalArgumentException("source-level must be at least 8, or 0 to infer it");
        }
        return new RunSettings(
            formatting,
            level == 0 ? inferredSourceLevel : level,
            encoding == null ? StandardCharsets.UTF_8 : Charset.forName(encoding.strip()),
            rules,
            skipRules,
            Map.copyOf(changes)
        );
    }

    private static Set<String> ruleList(String value) {
        return (
            value == null ? Set.of() : Arrays.stream(value.split(",")).map(String::strip).filter(id -> !id.isEmpty())
            .collect(Collectors.toCollection(LinkedHashSet::new))
        );
    }
}
