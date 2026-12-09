// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.conformance.run;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import com.twopiexpressions.humanizer.java.conformance.check.CheckResult;
import com.twopiexpressions.humanizer.java.conformance.check.Checker;
import com.twopiexpressions.humanizer.java.conformance.check.Checkers;
import com.twopiexpressions.humanizer.java.conformance.check.Finding;
import com.twopiexpressions.humanizer.java.conformance.compare.Discrepancy;
import com.twopiexpressions.humanizer.java.conformance.compare.RuleMap;
import com.twopiexpressions.humanizer.java.conformance.corpus.CorpusEntry;
import com.twopiexpressions.humanizer.java.conformance.corpus.Origin;
import com.twopiexpressions.humanizer.java.conformance.corpus.SourceUnit;
import com.twopiexpressions.humanizer.java.conformance.corpus.Style;
import com.twopiexpressions.humanizer.java.conformance.corpus.Tier;
import com.twopiexpressions.humanizer.java.conformance.invariant.HardFailure;
import com.twopiexpressions.humanizer.java.conformance.transform.TransformResult;
import com.twopiexpressions.humanizer.java.conformance.transform.Transformer;
import com.twopiexpressions.humanizer.java.conformance.triage.TriageLedger;
import com.twopiexpressions.humanizer.java.conformance.triage.Verdict;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ConformanceRunTest {

    private static final String SOURCE = "package p;\n\nimport java.util.*;\n\nclass A {\n}\n";

    @TempDir
    Path temp;

    @Test
    void recordsAnIncompleteRepairAndATriagedDisagreement() throws IOException {
        RuleMap rules = RuleMap.parse(List.of("StarImportViolation new-rule"));
        TriageLedger ledger = TriageLedger.parse(
            List.of("t | src/p/A.java | COLUMN_DIFFERS | new-rule | POLICY_DIFFERENCE | test | import java.util.*;")
        );
        List<Checker> checkers = List.of(new ReferenceChecker(), new FakeChecker());

        RunResult result = ConformanceRun.execute(config(new PairedIdentity(), checkers, rules, ledger));

        FileRecord file = result.files().getFirst();
        assertThat(file.failures()).extracting(HardFailure::kind).containsExactly("REPAIR_INCOMPLETE");
        assertThat(file.discrepancies()).singleElement().satisfies(triaged -> {
            assertThat(triaged.discrepancy().kind()).isEqualTo(Discrepancy.Kind.COLUMN_DIFFERS);
            assertThat(triaged.triage()).hasValueSatisfying(
                entry -> assertThat(entry.verdict()).isEqualTo(Verdict.POLICY_DIFFERENCE)
            );
        });
        assertThat(result.staleTriage()).isEmpty();
        assertThat(SummaryReport.render(result)).contains("**REPAIR_INCOMPLETE**").contains("| t | 1 |");
        assertThat(JsonLines.toJson(file)).contains(
            "\"rule\":\"StarImportViolation\",\"line\":3,\"column\":1,\"repairable\":false,\"message\":\"star import\"",
            "\"rule\":\"new-rule\",\"line\":3,\"column\":2,\"repairable\":true,\"message\":\"fake finding\""
        );
    }

    @Test
    void writesChangedOutputAndRecordsInvariantFailures() throws IOException {
        Transformer rename = new Transformer() {
            @Override
            public String id() {
                return "rename";
            }

            @Override
            public TransformResult transform(SourceUnit unit) {
                String text = new String(unit.bytes(), StandardCharsets.UTF_8).replace("class A", "class B");
                return TransformResult.changed(text.getBytes(StandardCharsets.UTF_8));
            }
        };

        RunResult result = ConformanceRun.execute(
            config(rename, List.of(), RuleMap.parse(List.of()), TriageLedger.empty())
        );

        FileRecord file = result.files().getFirst();
        assertThat(file.changed()).isTrue();
        assertThat(file.failures()).extracting(HardFailure::kind).contains("I6");
        assertThat(temp.resolve("out/conformance/test/t/src/p/A.java")).content().contains("class B");
        assertThat(JsonLines.toJson(file)).startsWith("{\"entry\":\"t\",\"path\":\"src/p/A.java\"");
    }

    @Test
    void reportsUnsupportedFilesByReason() throws IOException {
        Transformer declining = new Transformer() {
            @Override
            public String id() {
                return "declining";
            }

            @Override
            public TransformResult transform(SourceUnit unit) {
                return TransformResult.unsupported(unit.bytes(), "a reason");
            }
        };

        RunResult result = ConformanceRun.execute(
            config(declining, List.of(), RuleMap.parse(List.of()), TriageLedger.empty())
        );

        assertThat(result.unsupportedCount()).isEqualTo(1);
        assertThat(result.files().getFirst().transformDetail()).isEqualTo("a reason");

        assertThat(SummaryReport.render(result))
        .contains("0 changed, 1 unsupported,")
        .contains("## Unsupported files\n\n### a reason (1)\n\n- t `src/p/A.java`");

        assertThat(JsonLines.toJson(result.files().getFirst())).contains("\"transformDetail\":\"a reason\"");
    }

    @Test
    void explainsAFailedIdempotenceCheckAsACycleAcrossApplications() throws IOException {
        Transformer toggle = new Transformer() {
            @Override
            public String id() {
                return "toggle";
            }

            @Override
            public TransformResult transform(SourceUnit unit) {
                String text = new String(unit.bytes(), StandardCharsets.UTF_8);
                String toggled = text.contains("class A") ? text.replace("class A", "class B") : text.replace(
                    "class B", "class A"
                );
                return TransformResult.changed(toggled.getBytes(StandardCharsets.UTF_8));
            }
        };

        RunResult result = ConformanceRun.execute(
            config(toggle, List.of(), RuleMap.parse(List.of()), TriageLedger.empty())
        );

        assertThat(result.files().getFirst().failures())
        .filteredOn(failure -> failure.kind().equals("I3"))
        .singleElement()
        .satisfies(failure -> assertThat(failure.detail()).endsWith("a cycle of 2 applications"));
    }

    @Test
    void reportsAMutationThatFailedToChangeTheProgramAndKeepsStaleTriageVisible() throws IOException {
        Transformer ineffectiveMutation = new Transformer() {
            @Override
            public String id() {
                return "ineffective-mutation";
            }

            @Override
            public TransformResult transform(SourceUnit unit) {
                String text = new String(unit.bytes(), StandardCharsets.UTF_8);
                byte[] formatted = text.replace("class A {\n", "class A { \n").getBytes(StandardCharsets.UTF_8);
                return TransformResult.mutated(formatted, "I6");
            }
        };
        TriageLedger ledger = TriageLedger.parse(List.of(
            "t | src/p/A.java | COLUMN_DIFFERS | new-rule | POLICY_DIFFERENCE | previous case | import java.util.*;"
        ));

        RunResult result = ConformanceRun.execute(
            config(ineffectiveMutation, List.of(new ReferenceChecker()), RuleMap.parse(List.of()), ledger)
        );

        FileRecord record = result.files().getFirst();
        assertThat(record.changed()).isTrue();
        assertThat(record.expectedFailure()).contains("I6");
        assertThat(record.failures()).containsExactly(
            new HardFailure("MUTATION_UNDETECTED", "The mutation should have failed I6")
        );
        assertThat(SummaryReport.render(result)).contains(
            "**MUTATION_UNDETECTED**",
            "## Stale triage entries",
            "ledger line 1: t `src/p/A.java` COLUMN_DIFFERS new-rule, POLICY_DIFFERENCE: previous case"
        );
    }

    @Test
    void keepsCheckerRefusalsAndCrashesDistinctInTheJsonRecord() throws IOException {
        Checker declines = new Checker() {
            @Override
            public String id() {
                return Checkers.REFERENCE;
            }

            @Override
            public CheckResult check(SourceUnit unit) {
                return CheckResult.unparsable("Unexpected \"*\"\r\n\tat C:\\source" + (char) 1);
            }
        };
        Checker crashes = new Checker() {
            @Override
            public String id() {
                return "crashing";
            }

            @Override
            public CheckResult check(SourceUnit unit) {
                throw new IllegalStateException("unavailable");
            }
        };

        RunResult result = ConformanceRun.execute(config(
            new PairedIdentity(), List.of(declines, crashes), RuleMap.parse(List.of()), TriageLedger.empty()
        ));

        FileRecord record = result.files().getFirst();
        assertThat(record.discrepancies()).isEmpty();
        assertThat(record.inputChecks().get(Checkers.REFERENCE).status()).isEqualTo(CheckResult.Status.UNPARSABLE);
        assertThat(record.inputChecks().get("crashing").status()).isEqualTo(CheckResult.Status.FAILED);
        String json = JsonLines.toJson(record);
        assertThat(json).doesNotContain("\r", "\n", "\t").contains(
            "\"status\":\"UNPARSABLE\",\"problem\":\"Unexpected \\\"*\\\"\\r\\n\\tat C:\\\\source\\u0001\"",
            "\"status\":\"FAILED\",\"problem\":\"The checker threw java.lang.IllegalStateException: unavailable\""
        );
    }

    @Test
    void failsARunWhoseRepairCheckerFailedInsteadOfPassingItsMissingEvidence() throws IOException {
        Checker crashes = new Checker() {
            @Override
            public String id() {
                return "paired";
            }

            @Override
            public CheckResult check(SourceUnit unit) {
                throw new IllegalStateException("unavailable");
            }
        };
        Transformer pairedWithCrash = new Transformer() {
            @Override
            public String id() {
                return "paired-identity";
            }

            @Override
            public Optional<String> pairedChecker() {
                return Optional.of("paired");
            }

            @Override
            public TransformResult transform(SourceUnit unit) {
                return TransformResult.unchanged(unit.bytes());
            }
        };

        RunResult result = ConformanceRun.execute(config(
            pairedWithCrash, List.of(crashes), RuleMap.parse(List.of()), TriageLedger.empty()
        ));

        assertThat(result.files().getFirst().failures()).containsExactly(new HardFailure(
            "CHECKER_FAILED",

            "The repair's checker paired failed on the input: The checker threw java.lang.IllegalStateException: "
            + "unavailable"
        ));
        assertThat(result.hardFailureCount()).isPositive();
    }

    @Test
    void failsARunWhoseRepairCheckerFailedOnlyOnTheRepairedOutput() throws IOException {
        Checker crashesOnOutput = new Checker() {
            @Override
            public String id() {
                return "paired";
            }

            @Override
            public CheckResult check(SourceUnit unit) {
                if (new String(unit.bytes(), StandardCharsets.UTF_8).contains("// repaired")) {
                    throw new IllegalStateException("cannot read the output");
                }
                return CheckResult.checked(List.of());
            }
        };
        Transformer marking = new Transformer() {
            @Override
            public String id() {
                return "marking";
            }

            @Override
            public Optional<String> pairedChecker() {
                return Optional.of("paired");
            }

            @Override
            public TransformResult transform(SourceUnit unit) {
                String text = new String(unit.bytes(), StandardCharsets.UTF_8);
                return (
                    text.contains("// repaired")
                    ? TransformResult.unchanged(unit.bytes())
                    : TransformResult.changed((text + "// repaired\n").getBytes(StandardCharsets.UTF_8))
                );
            }
        };

        FileRecord record = ConformanceRun.execute(config(
            marking, List.of(crashesOnOutput), RuleMap.parse(List.of()), TriageLedger.empty()
        )).files().getFirst();

        // The added comment also breaks comment preservation; only the checker's failure is this case's subject.
        assertThat(record.failures()).filteredOn(failure -> failure.kind().equals("CHECKER_FAILED"))
        .extracting(HardFailure::kind, HardFailure::detail).containsExactly(tuple(
            "CHECKER_FAILED",

            "The repair's checker paired failed on the output: The checker threw java.lang.IllegalStateException: "
            + "cannot read the output"
        ));
    }

    @Test
    void recordsACrashingTransformWithoutApplyingItAgain() throws IOException {
        int[] applications = { 0 };
        Transformer crashing = new Transformer() {
            @Override
            public String id() {
                return "crashing";
            }

            @Override
            public TransformResult transform(SourceUnit unit) {
                applications[0]++;
                throw new IllegalStateException("broken transform");
            }
        };

        FileRecord record = ConformanceRun.execute(
            config(crashing, List.of(), RuleMap.parse(List.of()), TriageLedger.empty())
        ).files().getFirst();

        assertThat(applications[0]).isOne();
        assertThat(record.transformStatus()).isEqualTo("CRASHED");
        assertThat(record.transformDetail()).isEmpty();
        assertThat(record.changed()).isFalse();
        assertThat(record.expectedFailure()).isEmpty();
        assertThat(record.failures()).containsExactly(
            new HardFailure("I8", "The transform threw java.lang.IllegalStateException: broken transform")
        );
    }

    @Test
    void explainsAnUnstableTransformThatSettlesOrThrowsWhenAppliedAgain() throws IOException {
        for (boolean throwing : new boolean[] { false, true }) {
            Transformer marking = new Transformer() {
                @Override
                public String id() {
                    return "marking";
                }

                @Override
                public TransformResult transform(SourceUnit unit) {
                    String text = new String(unit.bytes(), StandardCharsets.UTF_8);
                    if (text.endsWith("//\n//\n")) {
                        if (throwing) {
                            throw new IllegalStateException("third application");
                        }
                        return TransformResult.unchanged(unit.bytes());
                    }
                    return TransformResult.changed((text + "//\n").getBytes(StandardCharsets.UTF_8));
                }
            };

            FileRecord record = ConformanceRun.execute(
                config(marking, List.of(), RuleMap.parse(List.of()), TriageLedger.empty())
            ).files().getFirst();

            assertThat(record.failures()).singleElement().satisfies(failure -> {
                assertThat(failure.kind()).isEqualTo("I3");
                assertThat(failure.detail()).endsWith(
                    throwing
                    ? "; a further application threw java.lang.IllegalStateException: third application"
                    : "; further applications settle"
                );
            });
        }
    }

    @Test
    void comparesOnlyTheCheckerResultsThatCompletedAndReplacesAnEarlierRun() throws IOException {
        Transformer rename = new Transformer() {
            @Override
            public String id() {
                return "rename";
            }

            @Override
            public TransformResult transform(SourceUnit unit) {
                String text = new String(unit.bytes(), StandardCharsets.UTF_8);
                return TransformResult.changed(
                    text.replace("import java.util.*;", "import java.util.List;")
                    .getBytes(StandardCharsets.UTF_8)
                );
            }
        };
        Checker referenceOnInput = new Checker() {
            @Override
            public String id() {
                return Checkers.REFERENCE;
            }

            @Override
            public CheckResult check(SourceUnit unit) {
                String text = new String(unit.bytes(), StandardCharsets.UTF_8);
                return (
                    text.contains("java.util.*")
                    ? CheckResult.checked(List.of(new Finding("StarImportViolation", 3, 1, "star import", false)))
                    : CheckResult.unparsable("reference refuses the output")
                );
            }
        };
        Checker crashing = new Checker() {
            @Override
            public String id() {
                return "crashing";
            }

            @Override
            public CheckResult check(SourceUnit unit) {
                throw new IllegalStateException("unavailable");
            }
        };
        ConformanceRun.Config config = config(
            rename, List.of(referenceOnInput, crashing), RuleMap.parse(List.of()), TriageLedger.empty()
        );
        Path stale = temp.resolve("out/conformance/test/stale.txt");
        Files.createDirectories(stale.getParent());
        Files.writeString(stale, "from an earlier run\n");

        FileRecord record = ConformanceRun.execute(config).files().getFirst();

        assertThat(stale).doesNotExist();
        assertThat(temp.resolve("out/conformance/test/t/src/p/A.java")).content().contains("import java.util.List;");
        assertThat(record.changed()).isTrue();
        assertThat(record.discrepancies()).isEmpty();
        assertThat(record.repaired()).isZero();
        assertThat(record.outputChecks().get(Checkers.REFERENCE).status()).isEqualTo(CheckResult.Status.UNPARSABLE);
        assertThat(record.inputChecks().get("crashing").status()).isEqualTo(CheckResult.Status.FAILED);
    }

    private ConformanceRun.Config config(
        Transformer transformer,
        List<Checker> checkers,
        RuleMap rules,
        TriageLedger ledger
    ) throws IOException {
        Path file = temp.resolve("src/p/A.java");
        Files.createDirectories(file.getParent());
        Files.writeString(file, SOURCE);
        CorpusEntry entry = new CorpusEntry("t", Tier.CORE, 25, Style.HUMANE, new Origin.Local(List.of("src")));
        return new ConformanceRun.Config(
            "test",
            temp,
            temp.resolve("corpus"),
            temp.resolve("out"),
            List.of(entry),
            transformer,
            checkers,
            rules,
            ledger
        );
    }

    private static final class ReferenceChecker implements Checker {

        @Override
        public String id() {
            return Checkers.REFERENCE;
        }

        @Override
        public CheckResult check(SourceUnit unit) {
            String text = new String(unit.bytes(), StandardCharsets.UTF_8);
            return (
                text.contains("import java.util.*;")
                ? CheckResult.checked(List.of(new Finding("StarImportViolation", 3, 1, "star import", false)))
                : CheckResult.checked(List.of())
            );
        }
    }

    private static final class FakeChecker implements Checker {

        @Override
        public String id() {
            return "fake";
        }

        @Override
        public CheckResult check(SourceUnit unit) {
            return CheckResult.checked(List.of(new Finding("new-rule", 3, 2, "fake finding", true)));
        }
    }

    private static final class PairedIdentity implements Transformer {

        @Override
        public String id() {
            return "paired";
        }

        @Override
        public TransformResult transform(SourceUnit unit) {
            return TransformResult.unchanged(unit.bytes());
        }

        @Override
        public Optional<String> pairedChecker() {
            return Optional.of("fake");
        }
    }
}
