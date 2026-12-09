// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.conformance.run;

import com.twopiexpressions.humanizer.java.conformance.check.Checker;
import com.twopiexpressions.humanizer.java.conformance.check.Checkers;
import com.twopiexpressions.humanizer.java.conformance.compare.RuleMap;
import com.twopiexpressions.humanizer.java.conformance.corpus.CorpusEntry;
import com.twopiexpressions.humanizer.java.conformance.corpus.CorpusManifest;
import com.twopiexpressions.humanizer.java.conformance.corpus.Tier;
import com.twopiexpressions.humanizer.java.conformance.transform.Transformers;
import com.twopiexpressions.humanizer.java.conformance.triage.TriageLedger;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Runs the harness. Options: {@code --repo}, {@code --corpus}, and {@code --out} directories; {@code --tier core} or
 * {@code extended}; {@code --transform id}, repeatable, one run each; {@code --checker id}, repeatable, the checkers to
 * run, among which one named {@code reference} is the one the others are compared with; {@code --only entry}; and
 * {@code --no-checkers}, so that a run checks the invariants only.
 * Exits with 1 when any run has a hard failure.
 */
public final class ConformanceMain {

    /**
     * Not instantiable: static members only.
     */
    private ConformanceMain() {
        // Static methods only.
    }

    /**
     * The command-line entry point.
     *
     * @param args the command line
     *
     * @throws IOException when a file cannot be read or written
     */
    public static void main(String[] args) throws IOException {
        System.exit(run(args, System.out));
    }

    /**
     * Runs with arguments and returns the exit status.
     *
     * @param args the command line
     * @param out where the output goes
     *
     * @throws IOException when a file cannot be read or written
     */
    public static int run(String[] args, PrintStream out) throws IOException {
        Options options = Options.parse(args);
        Path configuration = options.repo().resolve("conformance");
        List<CorpusEntry> entries = select(CorpusManifest.read(configuration.resolve("corpus.txt")), options);
        RuleMap rules = RuleMap.read(configuration.resolve("rule-map.txt"));
        boolean failed = false;

        for (String transformId : options.transforms()) {
            String name = options.tier().id() + "-" + transformId + options.only().map(id -> "-" + id).orElse("");
            List<Checker> checkers = new ArrayList<>();

            if (!options.noCheckers()) {
                for (String checkerId : options.checkers()) {
                    checkers.add(Checkers.byId(checkerId));
                }
            }
            ConformanceRun.Config config = new ConformanceRun.Config(
                name,
                options.repo(),
                options.corpus(),
                options.out(),
                entries,
                Transformers.byId(transformId),
                checkers,
                rules,
                TriageLedger.read(configuration.resolve("triage.txt"))
            );
            RunResult result = ConformanceRun.execute(config);
            Path reports = options.out().resolve("reports").resolve("conformance").resolve(name);
            SummaryReport.write(result, reports.resolve("summary.md"));
            JsonLines.write(result, reports.resolve("results.jsonl"));
            out.println(SummaryReport.oneLine(result) + " Report: " + reports.resolve("summary.md"));
            failed |= result.hardFailureCount() > 0;
        }
        return failed ? 1 : 0;
    }

    /**
     * The corpus entries the options select: those of the tier, or the one named.
     *
     * @param all every entry
     * @param options the options
     *
     * @return the selected entries
     */
    private static List<CorpusEntry> select(List<CorpusEntry> all, Options options) {
        List<CorpusEntry> selected = (
            all.stream()
            .filter(entry -> options.only().map(entry.id()::equals).orElse(entry.tier() == options.tier()))
            .toList()
        );

        if (selected.isEmpty()) {
            throw new IllegalArgumentException("No corpus entries selected");
        }
        return selected;
    }

    /**
     * The command line's options.
     *
     * @param repo the repository
     * @param corpus the unpacked corpus
     * @param out where reports go
     * @param tier the tier
     * @param transforms the transforms to run, one run each
     * @param checkers the checkers, or empty for all
     * @param only the one entry to run, if any
     * @param noCheckers whether no checker runs
     */
    private record Options(
        Path repo,
        Path corpus,
        Path out,
        Tier tier,
        List<String> transforms,
        List<String> checkers,
        Optional<String> only,
        boolean noCheckers
    ) {

        /**
         * Parses the command line.
         *
         * @param args the arguments
         *
         * @return the options
         */
        static Options parse(String[] args) {
            Path repo = null;
            Path corpus = null;
            Path out = null;
            Tier tier = Tier.CORE;
            List<String> transforms = new ArrayList<>();
            List<String> checkers = new ArrayList<>();
            String only = null;
            boolean noCheckers = false;

            for (int i = 0; i < args.length; i++) {
                String option = args[i];

                switch (option) {
                    case "--repo" -> repo = Path.of(value(args, ++i, option));
                    case "--corpus" -> corpus = Path.of(value(args, ++i, option));
                    case "--out" -> out = Path.of(value(args, ++i, option));
                    case "--tier" -> tier = Tier.parse(value(args, ++i, option));
                    case "--transform" -> transforms.add(value(args, ++i, option));
                    case "--checker" -> checkers.add(value(args, ++i, option));
                    case "--only" -> only = value(args, ++i, option);
                    case "--no-checkers" -> noCheckers = true;
                    default -> throw new IllegalArgumentException("Unknown option: " + option);
                }
            }
            if (repo == null || corpus == null || out == null) {
                throw new IllegalArgumentException("--repo, --corpus, and --out are required");
            }
            if (transforms.isEmpty()) {
                transforms.add("identity");
            }
            return new Options(
                repo,
                corpus,
                out,
                tier,
                List.copyOf(transforms),
                List.copyOf(checkers),
                Optional.ofNullable(only),
                noCheckers
            );
        }

        /**
         * An option's value, which must follow it.
         *
         * @param args the arguments
         * @param index the option's index
         * @param option the option's name, for the message
         *
         * @return the value
         */
        private static String value(String[] args, int index, String option) {
            if (index >= args.length) {
                throw new IllegalArgumentException(option + " needs a value");
            }
            return args[index];
        }
    }
}
