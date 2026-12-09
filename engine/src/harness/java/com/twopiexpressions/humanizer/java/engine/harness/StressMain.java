// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.engine.harness;

import com.twopiexpressions.humanizer.java.conformance.corpus.CorpusEntry;
import com.twopiexpressions.humanizer.java.conformance.corpus.CorpusFiles;
import com.twopiexpressions.humanizer.java.conformance.corpus.CorpusManifest;
import com.twopiexpressions.humanizer.java.conformance.corpus.SourceUnit;
import com.twopiexpressions.humanizer.java.conformance.corpus.Tier;
import com.twopiexpressions.humanizer.java.engine.CodeStatistics;
import com.twopiexpressions.humanizer.java.engine.Configuration;
import com.twopiexpressions.humanizer.java.engine.Engine;
import com.twopiexpressions.humanizer.java.engine.FileStatistics;
import com.twopiexpressions.humanizer.java.engine.Finding;
import com.twopiexpressions.humanizer.java.engine.Layout;
import com.twopiexpressions.humanizer.java.engine.RepairResult;
import com.twopiexpressions.humanizer.java.engine.Rule;
import com.twopiexpressions.humanizer.java.engine.Rules;
import com.twopiexpressions.humanizer.java.engine.Settings;
import com.twopiexpressions.humanizer.java.syntax.Outcome;
import com.twopiexpressions.humanizer.java.syntax.ReadOptions;
import com.twopiexpressions.humanizer.java.syntax.SourceModel;
import com.twopiexpressions.humanizer.java.syntax.Syntax;
import com.twopiexpressions.humanizer.java.syntax.Token;
import com.twopiexpressions.humanizer.java.syntax.TokenKind;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.TreeMap;

/**
 * The stress runs of the evaluation harness. Every corpus file of a tier is repaired with the standard rules, and each
 * repair must fail only expectedly: it settles, a second repair changes nothing, nothing repairable is left, and every
 * finding left is reported as not repairable. Options: {@code --repo}, {@code --corpus}, and {@code --out}
 * directories; {@code --manifest file}; {@code --tier}; {@code --max N}, a fixed line limit instead of the automatic
 * one, repeatable for one run each; {@code --flatten}, which first removes every line break that does not end a line
 * comment; {@code --only entry}, repeatable; {@code --settings file}, whose formatting settings override the style of
 * each source root; {@code --rules ids}, a comma-separated list of rules in the order to apply them.
 * Without {@code --max} or {@code --flatten}, the run repairs the corpus as it is and also reports the files whose
 * repair leaves more findings of a rule that are not repairable than the input had. Exits with 1 when a run fails.
 */
public final class StressMain {

    /**
     * Not instantiable: static members only.
     */
    private StressMain() {
        // Static methods only.
    }

    /**
     * The command-line entry point.
     *
     * @param args the options
     *
     * @throws IOException when the corpus cannot be read or the report written
     */
    public static void main(String[] args) throws IOException {
        Path repo = null;
        Path corpus = null;
        Path out = null;
        Path manifest = null;
        Tier tier = Tier.CORE;
        List<Integer> limits = new ArrayList<>();
        boolean flatten = false;
        Set<String> only = new LinkedHashSet<>();
        Path settingsFile = null;
        String selection = null;
        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--repo" -> repo = Path.of(args[++i]);
                case "--corpus" -> corpus = Path.of(args[++i]);
                case "--out" -> out = Path.of(args[++i]);
                case "--manifest" -> manifest = Path.of(args[++i]);
                case "--tier" -> tier = Tier.parse(args[++i]);
                case "--max" -> limits.add(Integer.parseInt(args[++i]));
                case "--flatten" -> flatten = true;
                case "--only" -> only.add(args[++i]);
                case "--settings" -> settingsFile = Path.of(args[++i]);
                case "--rules" -> selection = args[++i];
                default -> throw new IllegalArgumentException("Unknown option: " + args[i]);
            }
        }
        if (repo == null || corpus == null || out == null) {
            throw new IllegalArgumentException("--repo, --corpus, and --out are required");
        }
        if (limits.isEmpty()) {
            limits.add(Configuration.AUTOMATIC);
        }
        Map<String, String> overrides = settingsFile == null ? Map.of() : settings(settingsFile);
        String profile = settingsFile == null ? "" : "-" + settingsFile.getFileName().toString().replaceFirst(
            "\\.properties$", ""
        );
        List<CorpusEntry> entries = CorpusManifest.read(
            manifest == null ? repo.resolve("conformance/corpus.txt") : manifest
        );
        String inputSet = manifest == null ? "" : "-" + manifest.getFileName().toString().replaceFirst("\\.txt$", "");
        List<Rule> rules = selectedRules(selection);
        String ruleProfile = selection == null ? "" : "-" + String.join("-", rules.stream().map(Rule::id).toList());
        boolean failed = false;
        for (int limit : limits) {
            String name = (
                tier.id() + "-stress-" + (limit == Configuration.AUTOMATIC ? "automatic" : Integer.toString(limit))
                + (flatten ? "-flattened" : "") + inputSet + profile + ruleProfile
            );
            Run run = new Run(name, limit, flatten, overrides, rules);
            for (CorpusEntry entry : entries) {
                if (entry.tier() != tier || !only.isEmpty() && !only.contains(entry.id())) {
                    continue;
                }
                run.entry(entry, CorpusFiles.list(entry, repo, corpus));
            }
            Path report = out.resolve("reports").resolve("stress").resolve(name + ".md");
            Files.createDirectories(report.getParent());
            Files.writeString(report, run.report());
            System.out.println(run.oneLine() + " Report: " + report);
            failed |= run.failed();
        }
        System.exit(failed ? 1 : 0);
    }

    /**
     * Selects production rules in the requested order for a stress run.
     *
     * @param selection comma-separated rule IDs, or null for the standard rules
     *
     * @return the selected rules
     */
    private static List<Rule> selectedRules(String selection) {
        List<Rule> standard = Rules.standard();
        if (selection == null) {
            return standard;
        }
        Map<String, Rule> byId = new LinkedHashMap<>();
        for (Rule rule : standard) {
            byId.put(rule.id(), rule);
        }
        List<Rule> selected = new ArrayList<>();
        for (String id : new LinkedHashSet<>(List.of(selection.split(",", -1)))) {
            Rule rule = byId.get(id);
            if (rule == null) {
                throw new IllegalArgumentException("Unknown stress rule " + id);
            }
            selected.add(rule);
        }
        return selected;
    }

    /**
     * Reads the engine settings for a stress run.
     *
     * @param file the settings file
     *
     * @throws IOException when the file cannot be read
     *
     * @return the settings by name
     */
    private static Map<String, String> settings(Path file) throws IOException {
        Properties properties = new Properties();
        try (var reader = Files.newBufferedReader(file)) {
            properties.load(reader);
        }
        Map<String, String> values = new LinkedHashMap<>();
        for (String name : properties.stringPropertyNames()) {
            values.put(name, properties.getProperty(name));
        }
        return values;
    }

    /**
     * One stress run over a tier.
     */
    private static final class Run {

        private final String name;
        private final int limit;
        private final boolean flatten;
        private final Map<String, String> overrides;
        private final List<Rule> rules;
        private int files;
        private int changed;
        private final Map<String, Integer> left = new TreeMap<>();
        private final Map<String, List<String>> defects = new LinkedHashMap<>();
        private final Map<String, List<String>> created = new TreeMap<>();

        /**
         * Creates a run.
         *
         * @param name
         *     the run's name, as its report is named
         *
         * @param limit
         *     the maximum line length, or {@link com.twopiexpressions.humanizer.java.engine.Configuration#AUTOMATIC}
         *
         * @param flatten
         *     whether the inputs are flattened first
         *
         * @param overrides
         *     settings that take precedence over the source root's style
         *
         * @param rules
         *     rules in their repair order
         */
        Run(String name, int limit, boolean flatten, Map<String, String> overrides, List<Rule> rules) {
            this.name = name;
            this.limit = limit;
            this.flatten = flatten;
            this.overrides = overrides;
            this.rules = rules;
        }

        /**
         * Runs over one corpus entry, one source root at a time, so that each root gets its own automatic limit.
         *
         * @param entry the entry
         * @param units its files
         */
        void entry(CorpusEntry entry, List<SourceUnit> units) {
            Map<String, List<SourceUnit>> byRoot = new LinkedHashMap<>();
            for (SourceUnit unit : units) {
                byRoot.computeIfAbsent(unit.rootName(), key -> new ArrayList<>()).add(unit);
            }
            for (List<SourceUnit> root : byRoot.values()) {
                Configuration base = EngineSupport.configuration(root.get(0).style());
                if (!overrides.isEmpty()) {
                    Map<String, String> values = Settings.values(base);
                    values.putAll(overrides);
                    base = Settings.configuration(values);
                }
                List<SourceModel> models = new ArrayList<>();
                List<SourceUnit> read = new ArrayList<>();
                List<FileStatistics> statistics = new ArrayList<>();
                for (SourceUnit unit : root) {
                    if (EngineSupport.read(unit) instanceof Outcome.Read model) {
                        models.add(model.model());
                        read.add(unit);
                        statistics.add(FileStatistics.of(unit.displayPath(), new Layout(model.model(), base)));
                    } else {
                        defect("declined", unit.entryId() + " " + unit.displayPath());
                    }
                }
                Configuration config = (
                    limit == Configuration.AUTOMATIC
                    ? base.resolved(CodeStatistics.of(statistics).automaticLimit())
                    : base.withMaxLineLength(limit)
                );
                Engine engine = new Engine(config, rules);
                for (int i = 0; i < models.size(); i++) {
                    file(engine, read.get(i), models.get(i));
                }
            }
        }

        /**
         * Repairs one file and records what goes wrong: a crash, a cycle, a repair that is not idempotent, a repairable
         * finding left, or, on the corpus as it is, more findings that repair cannot fix than the input had.
         *
         * @param engine the engine with the run's configuration
         * @param unit the corpus file
         * @param input its source model
         */
        private void file(Engine engine, SourceUnit unit, SourceModel input) {
            files++;
            String where = unit.entryId() + " " + unit.displayPath();
            try {
                SourceModel model = input;
                if (flatten) {
                    Outcome outcome = Syntax.read(
                        flatten(input).getBytes(StandardCharsets.UTF_8),
                        ReadOptions.of(unit.fileName()).withSourceLevel(unit.sourceLevel())
                    );
                    if (!(outcome instanceof Outcome.Read read)) {
                        defect("flattened text declined", where);
                        return;
                    }
                    model = read.model();
                }
                Map<String, Integer> before = unrepairable(engine.check(model));
                RepairResult result = engine.repair(model);
                if (result.changed()) {
                    changed++;
                    if (engine.repair(result.model()).changed()) {
                        defect("not idempotent", where);
                    }
                }
                for (Finding finding : result.remaining()) {
                    if (finding.repairable()) {
                        defect(
                            "repairable finding left: " + finding.rule(),
                            where + ":" + finding.line() + " " + finding.message()
                        );
                    }
                }
                Map<String, Integer> after = unrepairable(result.remaining());
                after.forEach((rule, count) -> left.merge(rule, count, Integer::sum));
                if (!flatten && limit == Configuration.AUTOMATIC) {
                    after.forEach((rule, count) -> {
                        int had = before.getOrDefault(rule, 0);
                        if (count > had) {
                            created.computeIfAbsent(rule, key -> new ArrayList<>()).add(
                                where + " " + had + " -> " + count
                            );
                        }
                    });
                }
            } catch (RuntimeException e) {
                defect(e.getClass().getSimpleName(), where + ": " + e.getMessage());
            }
        }

        /**
         * The number of findings of each rule that repair cannot fix.
         *
         * @param findings the findings
         *
         * @return the counts by rule
         */
        private static Map<String, Integer> unrepairable(List<Finding> findings) {
            Map<String, Integer> counts = new TreeMap<>();
            for (Finding finding : findings) {
                if (!finding.repairable()) {
                    counts.merge(finding.rule(), 1, Integer::sum);
                }
            }
            return counts;
        }

        /**
         * Records a defect.
         *
         * @param kind what kind of defect
         * @param where the file and, if any, the line
         */
        private void defect(String kind, String where) {
            defects.computeIfAbsent(kind, key -> new ArrayList<>()).add(where);
        }

        /**
         * Whether the run found a defect, which fails its Gradle task.
         *
         * @return whether it did
         */
        boolean failed() {
            return !defects.isEmpty();
        }

        /**
         * The run's summary line.
         *
         * @return the summary
         */
        String oneLine() {
            int count = defects.values().stream().mapToInt(List::size).sum();
            return name + ": " + files + " files, " + changed + " changed, " + count + " defects.";
        }

        /**
         * The run's report in Markdown: defects, findings left that repair cannot fix, and files where repair left more
         * of them.
         *
         * @return the report
         */
        String report() {
            StringBuilder report = new StringBuilder("# Stress run " + name + "\n\n" + oneLine() + "\n\n");
            report.append("## Defects\n\n");
            if (defects.isEmpty()) {
                report.append("None.\n");
            }
            defects.forEach((kind, list) -> {
                report.append("- **").append(kind).append("**: ").append(list.size()).append('\n');
                list.stream().limit(20).forEach(item -> report.append("  - `").append(item).append("`\n"));
            });
            report.append("\n## Findings left, not repairable\n\n| Rule | Findings |\n|---|--:|\n");
            left.forEach(
                (rule, count) -> report.append("| `").append(rule).append("` | ").append(count).append(" |\n")
            );
            if (!flatten && limit == Configuration.AUTOMATIC) {
                report.append("\n## Files whose repair leaves more unrepairable findings of a rule\n\n");
                if (created.isEmpty()) {
                    report.append("None.\n");
                }
                created.forEach((rule, list) -> {
                    report.append("- **").append(rule).append("**: ").append(list.size()).append('\n');
                    list.stream().limit(20).forEach(item -> report.append("  - `").append(item).append("`\n"));
                });
            }
            return report.toString();
        }
    }

    /**
     * The text with every line break between tokens replaced by a space, except a line break that ends a line comment,
     * a Markdown doc comment's lines included. Comments and text blocks are tokens, so they are unchanged.
     *
     * @param model the source
     *
     * @return the flattened text
     */
    static String flatten(SourceModel model) {
        StringBuilder out = new StringBuilder();
        boolean space = false;
        boolean newline = false;
        boolean afterLineComment = false;
        for (Token token : model.tokens()) {
            TokenKind kind = token.kind();
            if (kind == TokenKind.WHITESPACE || kind == TokenKind.LINE_TERMINATOR && !afterLineComment) {
                space = out.length() > 0;
                continue;
            }
            if (kind == TokenKind.LINE_TERMINATOR) {
                newline = true;
                continue;
            }
            if (kind == TokenKind.CONTROL_Z) {
                continue;
            }
            out.append(newline ? "\n" : space ? " " : "");
            space = false;
            newline = false;
            out.append(token.text());
            afterLineComment = kind == TokenKind.LINE_COMMENT || kind == TokenKind.MARKDOWN_COMMENT;
        }
        return out.append('\n').toString();
    }
}
