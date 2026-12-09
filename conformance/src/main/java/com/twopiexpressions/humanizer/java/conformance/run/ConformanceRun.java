// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.conformance.run;

import com.twopiexpressions.humanizer.java.conformance.check.CheckResult;
import com.twopiexpressions.humanizer.java.conformance.check.Checker;
import com.twopiexpressions.humanizer.java.conformance.check.Checkers;
import com.twopiexpressions.humanizer.java.conformance.check.Finding;
import com.twopiexpressions.humanizer.java.conformance.compare.CheckerComparison;
import com.twopiexpressions.humanizer.java.conformance.compare.Discrepancy;
import com.twopiexpressions.humanizer.java.conformance.compare.LineText;
import com.twopiexpressions.humanizer.java.conformance.compare.RuleMap;
import com.twopiexpressions.humanizer.java.conformance.corpus.CorpusEntry;
import com.twopiexpressions.humanizer.java.conformance.corpus.CorpusFiles;
import com.twopiexpressions.humanizer.java.conformance.corpus.SourceUnit;
import com.twopiexpressions.humanizer.java.conformance.invariant.HardFailure;
import com.twopiexpressions.humanizer.java.conformance.invariant.Invariants;
import com.twopiexpressions.humanizer.java.conformance.source.JavaSource;
import com.twopiexpressions.humanizer.java.conformance.source.Javac;
import com.twopiexpressions.humanizer.java.conformance.source.ParsedSource;
import com.twopiexpressions.humanizer.java.conformance.transform.Application;
import com.twopiexpressions.humanizer.java.conformance.transform.RepairLoopException;
import com.twopiexpressions.humanizer.java.conformance.transform.RepeatedPasses;
import com.twopiexpressions.humanizer.java.conformance.transform.TransformResult;
import com.twopiexpressions.humanizer.java.conformance.transform.Transformer;
import com.twopiexpressions.humanizer.java.conformance.triage.TriageEntry;
import com.twopiexpressions.humanizer.java.conformance.triage.TriageLedger;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Runs one transform and the checkers over corpus entries.
 */
public final class ConformanceRun {

    /**
     * The name of an invariant, such as I6, in a mutation's expectation.
     */
    private static final Pattern INVARIANT = Pattern.compile("I[1-9]");

    /**
     * How many further applications explain a failed idempotence check.
     */
    private static final int EXPLAINING_APPLICATIONS = 8;

    /**
     * What to run.
     *
     * @param name the run name, used for output and report directories
     * @param repoRoot the repository root, for local entries
     * @param corpusDir the directory holding unpacked Maven entries
     * @param outDir the build directory receiving {@code conformance/<name>}
     * @param entries the corpus entries to run over
     * @param transformer the transform
     * @param checkers the checkers; a reference checker, if present, has the identifier {@code reference}
     * @param rules the map from the reference checker's rules to the other checker's
     * @param ledger the triage ledger, fresh for this run
     */
    public record Config(
        String name,
        Path repoRoot,
        Path corpusDir,
        Path outDir,
        List<CorpusEntry> entries,
        Transformer transformer,
        List<Checker> checkers,
        RuleMap rules,
        TriageLedger ledger
    ) {
    }

    /**
     * Not instantiable: static members only.
     */
    private ConformanceRun() {
        // Static methods only.
    }

    /**
     * Runs over every file of every entry, sequentially and in corpus order.
     *
     * @param config the run's options
     *
     * @throws IOException when a file cannot be read or written
     */
    public static RunResult execute(Config config) throws IOException {
        Path outputRoot = config.outDir().resolve("conformance").resolve(config.name());
        deleteRecursively(outputRoot);
        List<FileRecord> files = new ArrayList<>();

        for (CorpusEntry entry : config.entries()) {
            Path entryOutput = outputRoot.resolve(entry.id());

            for (SourceUnit unit : CorpusFiles.list(entry, config.repoRoot(), config.corpusDir())) {
                files.add(process(config, unit, entryOutput));
            }
        }
        Set<String> covered = config.entries().stream().map(CorpusEntry::id).collect(Collectors.toSet());
        List<TriageEntry> stale = config.checkers().isEmpty() ? List.of() : config.ledger().stale(covered);
        List<String> checkerIds = config.checkers().stream().map(Checker::id).toList();
        return new RunResult(config.name(), config.transformer().id(), checkerIds, files, stale);
    }

    /**
     * Runs the transform and the checkers on one file and applies the invariants.
     *
     * @param config the run's options
     * @param unit the corpus file
     * @param entryOutput where the entry's outputs go
     *
     * @return the file's record
     *
     * @throws IOException when a file cannot be read or written
     */
    private static FileRecord process(Config config, SourceUnit unit, Path entryOutput) throws IOException {
        ParsedSource inputTree = Javac.parse(
            JavaSource.decode(unit.bytes()).text(), unit.sourceLevel(), unit.fileName()
        );
        Map<String, CheckResult> inputChecks = check(config.checkers(), unit);
        Application first = Application.of(config.transformer(), unit);
        boolean changed = first.result() != null && !Arrays.equals(first.result().output(), unit.bytes());
        SourceUnit outputUnit = unit;

        if (changed) {
            Path root = entryOutput.resolve(unit.rootName());
            Path file = root.resolve(unit.relativePath());
            Files.createDirectories(file.getParent());
            Files.write(file, first.result().output());
            outputUnit = unit.withContent(root, first.result().output());
        }
        Application second = first.result() == null ? first : Application.of(config.transformer(), outputUnit);
        Invariants.Result invariants = Invariants.evaluate(unit, inputTree, first, second);
        Map<String, CheckResult> outputChecks = changed ? check(config.checkers(), outputUnit) : inputChecks;
        List<HardFailure> failures = new ArrayList<>(invariants.failures());
        failures.addAll(pairedCheckerFailures(config.transformer(), inputChecks, outputChecks));
        failures.addAll(repairIncomplete(config.transformer(), outputChecks));
        Optional<String> expected = first.result() == null ? Optional.empty() : first.result().expectedFailure();

        if (expected.isEmpty()) {
            explainIdempotence(config.transformer(), outputUnit, failures);
        }

        if (expected.isPresent()) {
            boolean detected = failures.stream().anyMatch(failure -> failure.kind().equals(expected.get()));
            failures.removeIf(failure -> INVARIANT.matcher(failure.kind()).matches());

            if (!detected) {
                failures.add(
                    new HardFailure("MUTATION_UNDETECTED", "The mutation should have failed " + expected.get())
                );
            }
        }
        List<Discrepancy> discrepancies = new ArrayList<>(invariants.discrepancies());
        discrepancies.addAll(compare(config.rules(), unit, outputUnit, inputChecks, outputChecks, changed));
        List<TriagedDiscrepancy> triaged = new ArrayList<>();

        for (Discrepancy discrepancy : discrepancies) {
            Optional<TriageEntry> entry = config.ledger().match(unit.entryId(), unit.displayPath(), discrepancy);
            triaged.add(new TriagedDiscrepancy(discrepancy, entry));
        }
        String status = first.result() == null ? "CRASHED" : first.result().status().name();
        String detail = first.result() == null ? "" : first.result().detail();
        int repaired = changed ? repaired(unit, outputUnit, inputChecks, outputChecks) : 0;
        return new FileRecord(
            unit.entryId(),
            unit.displayPath(),
            inputTree.parsed(),
            status,
            detail,
            changed,
            expected,
            failures,
            triaged,
            inputChecks,
            outputChecks,
            repaired
        );
    }

    /**
     * When the idempotence check fails, keeps applying the transform to its own output to tell apart a cycle across
     * applications, of any length, from applications that never settle.
     *
     * @param transformer the transform
     * @param output the output
     * @param failures the hard failures, to add the explanation to
     */
    private static void explainIdempotence(Transformer transformer, SourceUnit output, List<HardFailure> failures) {
        for (int i = 0; i < failures.size(); i++) {
            if (!failures.get(i).kind().equals("I3")) {
                continue;
            }
            String explanation;

            try {
                RepeatedPasses.untilSettled(
                    output.bytes(),
                    bytes -> reapply(transformer, output, bytes),
                    bytes -> new String(bytes, StandardCharsets.ISO_8859_1),
                    EXPLAINING_APPLICATIONS
                );
                explanation = "further applications settle";
            } catch (RepairLoopException e) {
                String message = e.getMessage().replaceAll("\\bpasses\\b", "applications").replaceAll(
                    "\\bpass\\b", "application"
                );
                explanation = "applying it repeatedly, " + message;
            } catch (RuntimeException | StackOverflowError e) {
                explanation = "a further application threw " + e;
            }
            failures.set(i, new HardFailure("I3", failures.get(i).detail() + "; " + explanation));
        }
    }

    /**
     * Transforms a file's output again, for the idempotence check.
     *
     * @param transformer the transform
     * @param unit the input
     * @param bytes the first output
     *
     * @return the second output, or empty when the transform does not support it
     */
    private static Optional<byte[]> reapply(Transformer transformer, SourceUnit unit, byte[] bytes) {
        TransformResult result = transformer.transform(unit.withContent(unit.root(), bytes));
        return Arrays.equals(result.output(), bytes) ? Optional.empty() : Optional.of(result.output());
    }

    /**
     * Runs every checker on a file.
     *
     * @param checkers the checkers
     * @param unit the file
     *
     * @return the results, by checker
     */
    private static Map<String, CheckResult> check(List<Checker> checkers, SourceUnit unit) {
        Map<String, CheckResult> results = new LinkedHashMap<>();

        for (Checker checker : checkers) {
            CheckResult result;

            try {
                result = checker.check(unit);
            } catch (RuntimeException | StackOverflowError e) {
                result = CheckResult.failed("The checker threw " + e);
            }
            results.put(checker.id(), result);
        }
        return results;
    }

    /**
     * The failures of the repair's own checker. Its findings are the evidence that a repair is complete, so a checker
     * that threw on the input or the output leaves that evidence missing, which must not pass as a clean result.
     * Other checkers only observe, and their failures stay in the record.
     *
     * @param transformer the transform
     * @param inputChecks the checkers' results on the input
     * @param outputChecks the checkers' results on the output
     *
     * @return the hard failures
     */
    private static List<HardFailure> pairedCheckerFailures(
        Transformer transformer, Map<String, CheckResult> inputChecks, Map<String, CheckResult> outputChecks
    ) {
        Optional<String> paired = transformer.pairedChecker();
        if (paired.isEmpty()) {
            return List.of();
        }
        List<HardFailure> failures = new ArrayList<>();
        List<Map.Entry<String, Map<String, CheckResult>>> sides = (
            outputChecks == inputChecks
            ? List.of(Map.entry("input", inputChecks))
            : List.of(Map.entry("input", inputChecks), Map.entry("output", outputChecks))
        );
        for (Map.Entry<String, Map<String, CheckResult>> side : sides) {
            CheckResult result = side.getValue().get(paired.get());
            if (result != null && result.status() == CheckResult.Status.FAILED) {
                failures.add(new HardFailure(
                    "CHECKER_FAILED",

                    "The repair's checker " + paired.get() + " failed on the " + side.getKey() + ": "
                    + result.problem()
                ));
            }
        }
        return failures;
    }

    /**
     * The repairable findings a repair left: a repair whose own checker still finds something it can repair is
     * incomplete.
     *
     * @param transformer the transform
     * @param outputChecks the checkers' results on the output
     *
     * @return the hard failures
     */
    private static List<HardFailure> repairIncomplete(Transformer transformer, Map<String, CheckResult> outputChecks) {
        Optional<String> paired = transformer.pairedChecker();

        if (paired.isEmpty() || !outputChecks.containsKey(paired.get())) {
            return List.of();
        }
        return (
            outputChecks.get(paired.get())
            .findings()
            .stream()
            .filter(Finding::repairable)
            .map(
                finding -> new HardFailure(
                    "REPAIR_INCOMPLETE",
                    finding.rule() + " at " + finding.line() + ":" + finding.column() + ": " + finding.message()
                )
            )
            .toList()
        );
    }

    /**
     * Compares the reference checker with the new one on the input, and the reference checker's findings in the output
     * with those in the input.
     *
     * @param rules the map between the checkers' rules
     * @param input the input
     * @param output the output
     * @param inputChecks the results on the input
     * @param outputChecks the results on the output
     * @param changed whether the transform changed the file
     *
     * @return the discrepancies
     */
    private static List<Discrepancy> compare(
        RuleMap rules,
        SourceUnit input,
        SourceUnit output,
        Map<String, CheckResult> inputChecks,
        Map<String, CheckResult> outputChecks,
        boolean changed
    ) {
        List<Discrepancy> discrepancies = new ArrayList<>();
        CheckResult referenceInput = inputChecks.get(Checkers.REFERENCE);

        if (referenceInput == null || !referenceInput.isChecked()) {
            return discrepancies;
        }
        LineText inputLines = LineText.of(input.bytes());
        Optional<CheckResult> freshInput = (
            inputChecks.entrySet()
            .stream()
            .filter(entry -> !entry.getKey().equals(Checkers.REFERENCE))
            .map(Map.Entry::getValue)
            .findFirst()
        );

        if (freshInput.isPresent() && freshInput.get().isChecked()) {
            discrepancies.addAll(
                CheckerComparison.agreement(referenceInput.findings(), freshInput.get().findings(), rules, inputLines)
            );
        }
        CheckResult referenceOutput = outputChecks.get(Checkers.REFERENCE);

        if (changed && referenceOutput.isChecked()) {
            LineText outputLines = LineText.of(output.bytes());
            discrepancies.addAll(
                CheckerComparison.newInOutput(
                    referenceInput.findings(), inputLines, referenceOutput.findings(), outputLines
                )
            );
        }
        return discrepancies;
    }

    /**
     * How many of the input's findings the output no longer has.
     *
     * @param input the input
     * @param output the output
     * @param inputChecks the results on the input
     * @param outputChecks the results on the output
     *
     * @return the count
     */
    private static int repaired(
        SourceUnit input,
        SourceUnit output,
        Map<String, CheckResult> inputChecks,
        Map<String, CheckResult> outputChecks
    ) {
        LineText inputLines = LineText.of(input.bytes());
        LineText outputLines = LineText.of(output.bytes());
        int repaired = 0;

        for (Map.Entry<String, CheckResult> entry : inputChecks.entrySet()) {
            CheckResult after = outputChecks.get(entry.getKey());

            if (entry.getValue().isChecked() && after.isChecked()) {
                repaired += CheckerComparison.repaired(
                    entry.getValue().findings(), inputLines, after.findings(), outputLines
                );
            }
        }
        return repaired;
    }

    /**
     * Deletes a directory and what it holds.
     *
     * @param directory the directory
     *
     * @throws IOException when it cannot be deleted
     */
    private static void deleteRecursively(Path directory) throws IOException {
        if (!Files.exists(directory)) {
            return;
        }
        try (Stream<Path> walk = Files.walk(directory)) {
            for (Path path : walk.sorted(Comparator.reverseOrder()).toList()) {
                Files.delete(path);
            }
        }
    }
}
