// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.cli;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Checks the command's option, path, and status boundaries in process: what it refuses before reading a source, what
 * it reports when a file cannot be repaired or written, and that refused runs leave the sources unchanged.
 */
class CommandBoundaryTest {

    private static final String UNREPAIRED = "class T {\n    int value=1;\n}\n";

    private static final String REPAIRED = "class T {\n    int value = 1;\n}\n";

    @TempDir
    Path directory;

    @Test
    void printsTheHelpAndTheVersionUnderEachName() {
        for (String name : List.of("help", "--help", "-h")) {
            Run help = run(name);
            assertThat(help.status()).as(name).isEqualTo(Main.CLEAN);
            assertThat(help.out()).as(name).startsWith("Usage: 2pih4j ").contains("Commands:", "Exit status: 0");
        }
        for (String name : List.of("version", "--version")) {
            Run version = run(name);
            assertThat(version.status()).as(name).isEqualTo(Main.CLEAN);
            assertThat(version.out()).as(name).isEqualTo("2pih4j (development build)\n");
        }
    }

    @Test
    void givesEveryCommandItsHelpAndRefusesOptionsItDoesNotTake() {
        for (String command : List.of(
            "check", "repair", "format", "statistics", "init", "skill", "rules", "settings", "version"
        )) {
            Run help = run(command, "--help");
            assertThat(help.status()).as(command).isEqualTo(Main.CLEAN);
            assertThat(help.out()).as(command).startsWith("Usage: 2pih4j " + command);
        }
        Run helpForCheck = run("help", "check");
        assertThat(helpForCheck.status()).isEqualTo(Main.CLEAN);
        assertThat(helpForCheck.out()).startsWith("Usage: 2pih4j check").contains("--brief", "--compare");
        record Refused(List<String> arguments, String diagnostic) {}
        for (Refused refused : List.of(
            new Refused(List.of("version", "--does-not-exist"), "Unknown option: '--does-not-exist'"),
            new Refused(List.of("rules", "extra"), "Unmatched argument at index 1: 'extra'"),
            new Refused(List.of("statistics", "--brief", "Some.java"), "Unknown option: '--brief'"),
            new Refused(List.of("skill", "--report", "report.txt"), "Unknown option: '--report'"),
            new Refused(List.of("statistics", "--format=json", "Some.java"), "--format takes text or markdown")
        )) {
            Run result = run(refused.arguments().toArray(String[]::new));
            assertThat(result.status()).as(refused.arguments().toString()).isEqualTo(Main.USAGE);
            assertThat(result.err()).as(refused.arguments().toString()).contains(refused.diagnostic());
        }
    }

    @Test
    void readsArgumentsAfterTheEndOfOptionsAsPaths() {
        Run result = run("check", "--", "--not-an-option.java");
        assertThat(result.status()).isEqualTo(Main.USAGE);
        assertThat(result.err()).contains("--not-an-option.java").doesNotContain("Unknown option");
    }

    @Test
    void refusesIncompleteCommandsBeforeReadingAnySource() throws IOException {
        Path source = write("T.java", UNREPAIRED);
        Path after = Files.createDirectory(directory.resolve("after"));
        record Incorrect(List<String> arguments, String diagnostic) {}
        List<Incorrect> cases = List.of(
            new Incorrect(List.of("statistics"), "No files or directories given"),
            new Incorrect(List.of("skill", "--source=99", "--out", directory.resolve("skill").toString()), "99"),
            new Incorrect(List.of("init", "--out"), "Missing required parameter for option '--out'"),
            new Incorrect(List.of("init", "--to", "settings.yml"), "Unknown options: '--to', 'settings.yml'"),
            new Incorrect(List.of("check", "--before-tree", directory.toString()), "requires one after directory"),
            new Incorrect(
                List.of("check", "--before-tree", directory.toString(), after.toString(), after.toString()),
                "requires one after directory"
            ),
            new Incorrect(
                List.of("check", "--skip-rules=no-such-rule", source.toString()),
                (
                    "Unknown rule no-such-rule;"
                )
            ),
            new Incorrect(
                List.of("check", "--rules=first-missing,second-missing", source.toString()),
                "Unknown rules first-missing, second-missing;"
            ),
            new Incorrect(
                List.of("check", "--lines", directory.resolve("Missing.java") + ":1"), "No such source file"
            ),
            new Incorrect(
                List.of("repair", "--lines", source + ":1", "--full-change-percent=101"),
                "full-change-percent must be between 0 and 100: 101"
            ),
            new Incorrect(
                List.of("repair", "--lines", source + ":1", "--full-unchanged-percentile=0"),
                "full-unchanged-percentile must be between 1 and 100: 0"
            ),
            new Incorrect(
                List.of("repair", "--lines", source + ":1", "--full-unchanged-max=many"),
                "full-unchanged-max must be between 0 and"
            )
        );
        for (Incorrect item : cases) {
            Run result = run(item.arguments().toArray(String[]::new));
            assertThat(result.status()).as(item.arguments().toString()).isEqualTo(Main.USAGE);
            assertThat(result.err()).as(item.arguments().toString()).contains(item.diagnostic());
        }
        assertThat(Files.readString(source)).isEqualTo(UNREPAIRED);
        assertThat(directory.resolve("settings.yml")).doesNotExist();
        assertThat(directory.resolve("skill")).doesNotExist();
    }

    @Test
    void combinesRepeatedRuleSelections() throws IOException {
        Path source = write(
            "T.java",
            (
                "class T {\n" +
                "    void m() {\n" +
                "        if (ready)\n" +
                "            go();\n" +
                "        go(); stop();\n" +
                "    }\n" +
                "}\n"
            )
        );

        Run selected = run(
            "check",
            "--max-line-length=120",
            "--rules=multiline-body-braces",
            "--rules",
            "statement-per-line",
            source.toString()
        );

        assertThat(selected.status()).isEqualTo(Main.FINDINGS);
        assertThat(selected.out()).contains("[multiline-body-braces]", "[statement-per-line]").doesNotContain(
            "[continuation-keyword]"
        );

        Run skipped = run(
            "check",
            "--max-line-length=120",
            "--skip-rules=multiline-body-braces",
            "--skip-rules",
            "statement-per-line",
            source.toString()
        );

        assertThat(skipped.out()).doesNotContain("[multiline-body-braces]", "[statement-per-line]");
    }

    @Test
    void reportsARepairFailureWithItsOwnStatusAndKeepsTheFile() throws IOException {
        Path fixture = Path.of(
            System.getProperty("humanizer.repoRoot"), "cli/src/test/fixtures/repair-cycles/AdjacentInitializers.java"
        );
        byte[] original = ("﻿" + Files.readString(fixture).replace("\n", "\r\n")).getBytes(StandardCharsets.UTF_8);
        Path file = Files.write(directory.resolve(fixture.getFileName()), original);

        Run repair = run("repair", "--max-line-length=120", file.toString());

        assertThat(repair.status()).isEqualTo(Main.NOT_PROCESSED);
        assertThat(repair.out()).contains("error: [repair] repair failed", "1 failed").doesNotContain("not read");
        assertThat(Files.readAllBytes(file)).isEqualTo(original);
    }

    @Test
    void reportsAReportPathWithoutAParentAsAWriteFailure() throws IOException {
        Path source = write("T.java", UNREPAIRED);
        Path root = directory.getRoot();

        Run check = run("check", "--max-line-length=120", "--report", root.toString(), source.toString());

        assertThat(check.status()).isEqualTo(Main.USAGE);
        assertThat(check.err()).startsWith("2pih4j: ").contains(root.toString());
        assertThat(Files.readString(source)).isEqualTo(UNREPAIRED);
    }

    @Test
    void selectsImplicitInputsInsideTheWorkingDirectoryAndAppliesExcludes() throws IOException {
        Path working = Path.of("").toAbsolutePath().normalize();
        Path scratch = Files.createDirectories(working.resolve("build/tmp/command-boundary"));
        Path tree = Files.createTempDirectory(scratch, "implicit-");
        try {
            Path source = Files.writeString(tree.resolve("T.java"), UNREPAIRED);
            String relative = working.relativize(source).toString().replace('\\', '/');

            Run selected = run(
                "check", "--max-line-length=120", "--exclude", "**/Other.java", "--lines", relative + ":2"
            );
            assertThat(selected.status()).as(selected.err()).isEqualTo(Main.FINDINGS);
            assertThat(selected.out()).contains(relative + ":2: warning: [whitespace-required]");

            Run excluded = run("check", "--max-line-length=120", "--exclude", "**/T.java", "--lines", relative + ":2");
            assertThat(excluded.status()).isEqualTo(Main.USAGE);
            assertThat(excluded.err()).contains("Line range is outside the selected inputs");
            assertThat(Files.readString(source)).isEqualTo(UNREPAIRED);
        } finally {
            delete(tree);
        }
    }

    @Test
    void readsADuplicatedInputOnceAndRefusesAnAliasBeforeWritingAnything() throws IOException {
        Path source = write("src/T.java", UNREPAIRED);
        Run duplicate = run("check", "--max-line-length=120", source.toString(), source.toString());
        assertThat(duplicate.out()).contains("2pih4j check: 1 file,");
        Run repeated = run("repair", "--max-line-length=120", source.toString(), source.toString());
        assertThat(repeated.status()).as(repeated.err()).isEqualTo(Main.CLEAN);
        assertThat(Files.readString(source)).isEqualTo(REPAIRED);
        Files.writeString(source, UNREPAIRED);

        Path alias = directory.resolve("src/Alias.java");
        try {
            Files.createSymbolicLink(alias, source.getFileName());
        } catch (IOException | UnsupportedOperationException unavailable) {
            Assumptions.abort("Symbolic links are unavailable: " + unavailable.getMessage());
        }
        Run aliased = run("repair", "--max-line-length=120", source.toString(), alias.toString());

        assertThat(aliased.status()).isEqualTo(Main.USAGE);
        assertThat(aliased.err()).contains("Two inputs are the same file: ").contains(alias.toString());
        assertThat(Files.readString(source)).isEqualTo(UNREPAIRED);
        assertThat(Files.isSymbolicLink(alias)).isTrue();
    }

    @Test
    void refusesAReportThatWouldOverwriteAFileOfTheRun() throws IOException {
        Path source = write("Kept.java", UNREPAIRED);
        Path settings = write("config/humanizer.yml", "max-line-length: 120\n");
        Path hardLink = directory.resolve("report-link.txt");
        Files.createLink(hardLink, source);
        Path preview = directory.resolve("preview");
        record Overwrite(List<String> arguments, Path endangered) {}
        List<Overwrite> cases = List.of(
            new Overwrite(List.of("check", "--report", source.toString(), source.toString()), source),
            new Overwrite(List.of("check", "--report", hardLink.toString(), source.toString()), source),
            new Overwrite(List.of("statistics", "--report", source.toString(), source.toString()), source),
            new Overwrite(
                List.of("check", "--config", settings.toString(), "--report", settings.toString(), source.toString()),
                settings
            ),
            new Overwrite(
                List.of(
                    "repair",
                    "--out",
                    preview.toString(),
                    "--report",
                    preview.resolve("Kept.java").toString(),
                    source.toString()
                ),
                source
            )
        );
        for (Overwrite item : cases) {
            byte[] before = Files.readAllBytes(item.endangered());
            Run result = run(item.arguments().toArray(String[]::new));
            assertThat(result.status()).as(item.arguments().toString()).isEqualTo(Main.USAGE);
            assertThat(result.err()).as(item.arguments().toString()).contains("The report would overwrite");
            assertThat(Files.readAllBytes(item.endangered())).as(item.arguments().toString()).isEqualTo(before);
        }
        assertThat(preview).doesNotExist();

        Path before = write("Before.java", UNREPAIRED);
        Run baseline = run(
            "check",
            "--max-line-length=120",
            "--compare",
            before.toString(),
            source.toString(),
            "--report",
            before.toString()
        );
        assertThat(baseline.status()).isEqualTo(Main.USAGE);
        assertThat(baseline.err()).contains("The report would overwrite");
        assertThat(Files.readString(before)).isEqualTo(UNREPAIRED);

        Path report = write("report.txt", "an earlier report\n");
        Run separate = run("check", "--max-line-length=120", "--report", report.toString(), source.toString());
        assertThat(separate.status()).isEqualTo(Main.FINDINGS);
        assertThat(Files.readString(report)).contains("Kept.java").doesNotContain("an earlier report");
        assertThat(Files.readString(source)).isEqualTo(UNREPAIRED);

        Path fresh = directory.resolve("fresh-preview");
        Run previewed = run(
            "repair",
            "--max-line-length=120",
            "--out",
            fresh.toString(),
            "--report",
            report.toString(),
            source.toString()
        );
        assertThat(previewed.err()).isEmpty();
        assertThat(previewed.out()).contains("2pih4j repair: 1 file,");
        assertThat(fresh.resolve("Kept.java")).exists();
        assertThat(Files.readString(source)).isEqualTo(UNREPAIRED);
    }

    @Test
    void leavesAFileOutsideATreeThatALinkInTheTreeNames() throws IOException {
        Path sibling = write("Sibling.java", UNREPAIRED);
        Path tree = Files.createDirectories(directory.resolve("sub"));
        try {
            Files.createSymbolicLink(tree.resolve("Link.java"), Path.of("../Sibling.java"));
        } catch (IOException | UnsupportedOperationException unavailable) {
            Assumptions.abort("Symbolic links are unavailable: " + unavailable.getMessage());
        }
        Path inside = write("sub/Inside.java", UNREPAIRED);

        Run repair = run("repair", "--max-line-length=120", tree.toString());

        assertThat(repair.err()).isEmpty();
        assertThat(repair.out()).contains("2pih4j repair: 1 file,");
        assertThat(Files.readString(inside)).isEqualTo(REPAIRED);
        assertThat(Files.readString(sibling)).isEqualTo(UNREPAIRED);
    }

    @Test
    void refusesRepairOutputsThatAreOneFile() throws IOException {
        Path one = write("One.java", "class One {\n}\n");
        Path two = write("Two.java", "class Two {\n}\n");
        Path out = Files.createDirectories(directory.resolve("out"));
        Path first = Files.writeString(out.resolve("One.java"), "");
        Files.createLink(out.resolve("Two.java"), first);

        Run repair = run("repair", "--max-line-length=120", "--out", out.toString(), one.toString(), two.toString());

        assertThat(repair.status()).isEqualTo(Main.USAGE);
        assertThat(repair.err()).contains("Two repair outputs are the same file");
        assertThat(Files.readString(first)).isEmpty();
    }

    @Test
    void changedLineRepairRefusesToWriteThroughASymbolicLink() throws IOException {
        Path source = write("T.java", UNREPAIRED);
        Path link = directory.resolve("Link.java");
        try {
            Files.createSymbolicLink(link, source.getFileName());
        } catch (IOException | UnsupportedOperationException unavailable) {
            Assumptions.abort("Symbolic links are unavailable: " + unavailable.getMessage());
        }

        Run repair = run("repair", "--max-line-length=120", "--full-on=never", "--lines", link + ":2");

        assertThat(repair.status()).isEqualTo(Main.USAGE);
        assertThat(repair.err()).contains("Changed-line repair requires a regular working file: " + link);
        assertThat(Files.readString(source)).isEqualTo(UNREPAIRED);
    }

    @Test
    void previewOutputMustStayInsideItsDirectoryAndMayReplaceAnEarlierPreview() throws IOException {
        Path source = write("src/nested/T.java", UNREPAIRED);
        Path preview = directory.resolve("preview");
        var escaping = new Runner.Input(source, source.getParent().resolve("deeper"));
        var request = new Runner.Request(
            Runner.Mode.REPAIR,
            List.of(escaping),
            Map.of("max-line-length", "120"),
            0,
            StandardCharsets.UTF_8,
            Set.of(),
            Set.of(),
            preview
        );

        assertThatThrownBy(() -> Runner.run(request))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("Repair output overlaps the input sources: " + directory.toRealPath().resolve("T.java"));

        assertThat(preview).doesNotExist();

        for (int pass = 0; pass < 2; pass++) {
            Run repaired = run("repair", "--max-line-length=120", "--out", preview.toString(), source.toString());
            assertThat(repaired.status()).as(repaired.err()).isEqualTo(Main.CLEAN);
            assertThat(Files.readString(preview.resolve("T.java"))).isEqualTo(REPAIRED);
        }
        assertThat(Files.readString(source)).isEqualTo(UNREPAIRED);
    }

    @Test
    void skillResolvesAFixedLimitOrMeasuresOnlyTheReadableSources() throws IOException {
        Path readable = write("src/T.java", UNREPAIRED);
        Path broken = write("src/Broken.java", "class Broken {\n");
        Path fixed = directory.resolve("fixed");
        Path measured = directory.resolve("measured");

        Run explicit = run(
            "skill", "--max-line-length=100", "--out", fixed.toString(), readable.toString(), broken.toString()
        );
        Run automatic = run(
            "skill", "--max-line-length=auto", "--out", measured.toString(), readable.toString(), broken.toString()
        );

        assertThat(explicit.status()).as(explicit.err()).isEqualTo(Main.CLEAN);

        assertThat(Files.readString(fixed.resolve("SKILL.md"))).contains("Aim for 100 columns.", "max-line-length: 100")
        .doesNotContain("recalculates this limit");

        assertThat(automatic.status()).as(automatic.err()).isEqualTo(Main.CLEAN);
        assertThat(Files.readString(measured.resolve("SKILL.md"))).contains(
            "recalculates this limit", "max-line-length: auto"
        );
        assertThat(Files.readString(broken)).isEqualTo("class Broken {\n");
    }

    private Path write(String name, String text) throws IOException {
        Path file = directory.resolve(name);
        Files.createDirectories(file.getParent());
        Files.writeString(file, text);
        return file;
    }

    private static void delete(Path tree) throws IOException {
        try (Stream<Path> walk = Files.walk(tree)) {
            for (Path path : walk.sorted(Comparator.reverseOrder()).toList()) {
                Files.delete(path);
            }
        }
    }

    private record Run(int status, String out, String err) {
    }

    private static Run run(String... args) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ByteArrayOutputStream err = new ByteArrayOutputStream();
        int status = Main.run(
            args, new PrintStream(out, true, StandardCharsets.UTF_8), new PrintStream(err, true, StandardCharsets.UTF_8)
        );
        return new Run(status, out.toString(StandardCharsets.UTF_8), err.toString(StandardCharsets.UTF_8));
    }
}
