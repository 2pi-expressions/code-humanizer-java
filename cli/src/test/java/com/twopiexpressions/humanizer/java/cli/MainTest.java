// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.cli;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;
import java.util.Set;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MainTest {

    private static final String UNREPAIRED = (
        "class T {\n    void m() {\n        if (ready)\n            go(); else stop();\n    }\n}\n"
    );

    private static final String TIDY = "class T {\n    void m() {\n        go();\n    }\n}\n";

    @TempDir
    Path directory;

    @Test
    void keepsAJavaHomeThatIsAlreadySet() {
        Properties properties = new Properties();
        properties.setProperty("java.home", "/opt/jdk");

        Main.provideJavaHome(properties, Optional.of("/usr/local/bin/2pih4j"));

        assertThat(properties.getProperty("java.home")).isEqualTo("/opt/jdk");
    }

    @Test
    void givesANativeExecutableItsOwnDirectoryAsJavaHome() {
        Properties properties = new Properties();

        Main.provideJavaHome(properties, Optional.of(directory.resolve("bin/2pih4j").toString()));

        assertThat(properties.getProperty("java.home")).isEqualTo(directory.resolve("bin").toString());
    }

    @Test
    void fallsBackToTheWorkingDirectoryWhenTheExecutableIsUnknown() {
        Properties properties = new Properties();

        Main.provideJavaHome(properties, Optional.empty());

        assertThat(properties.getProperty("java.home")).isEqualTo(".");
    }

    @Test
    void checksAndReportsWhyAndHow() throws IOException {
        Path file = write("src/p/T.java", "class T {\n  int a;\n}\n");

        Run run = run("check", "--max-line-length=120", directory.resolve("src").toString());

        assertThat(run.status()).isEqualTo(Main.FINDINGS);
        assertThat(run.out()).contains(
            "src/p/T.java:2: warning: [block-indentation]", "why: ", "fix: ", "2pih4j check: 1 file"
        );
        assertThat(Files.readString(file)).isEqualTo("class T {\n  int a;\n}\n");
    }

    @Test
    void checksOnlyTheChangedLineOfAReusableBaselinePair() throws IOException {
        Path samples = Path.of(System.getProperty("humanizer.repoRoot", "..")).resolve("samples");
        String name = "changed-lines/Status.java";
        Path original = samples.resolve("input").resolve(name);
        Path before = Files.copy(samples.resolve("baselines").resolve(name), directory.resolve("Before.java"));
        Path after = Files.copy(original, directory.resolve("Status.java"));

        Run check = run("check", "--full-on=never", "--compare", before.toString(), after.toString());

        assertThat(check.status()).isEqualTo(Main.FINDINGS);
        assertThat(check.out()).contains("Status.java:4: warning: [whitespace-required]").doesNotContain(
            "Status.java:5: warning"
        );
        assertThat(Files.readAllBytes(after)).isEqualTo(Files.readAllBytes(original));
    }

    @Test
    void repairsInPlace() throws IOException {
        Path file = write("T.java", "class T {\n  int a;\n}\n");

        Run run = run("repair", "--max-line-length=120", file.toString());

        assertThat(run.status()).isEqualTo(Main.CLEAN);
        assertThat(Files.readString(file)).isEqualTo("class T {\n    int a;\n}\n");
    }

    @Test
    void rejectsMalformedArgumentsBeforeOpeningTheSource() throws IOException {
        Path source = write("T.java", TIDY);
        record Incorrect(List<String> arguments, String diagnostic) {}
        List<Incorrect> cases = List.of(
            new Incorrect(List.of(), "Usage:"),
            new Incorrect(List.of(" unknown "), "Unmatched argument at index 0: ' unknown '"),
            new Incorrect(List.of("check"), "No files or directories given"),
            new Incorrect(List.of("check", "--config"), "Missing required parameter for option '--config'"),
            new Incorrect(List.of("check", "--set=indent"), "--set takes <name>=<value>"),
            new Incorrect(List.of("check", "--format=xml"), "--format takes text or json"),
            new Incorrect(
                List.of("check", "--compare=before"),
                (
                    "option '--compare' at index 0 (<file>) requires at least 2"
                )
            ),
            new Incorrect(List.of("check", "--out=temp", source.toString()), "Unknown option: '--out=temp'"),
            new Incorrect(List.of("check", "--before-tree=temp", source.toString()), "requires one after directory"),
            new Incorrect(List.of("check", "--changed=tree", source.toString()), "requires --before-tree"),
            new Incorrect(List.of("check", "--source=7", source.toString()), "must be at least 8"),
            new Incorrect(List.of("check", directory.resolve("Missing.java").toString()), "No such file or directory")
        );
        for (Incorrect item : cases) {
            Run result = run(item.arguments().toArray(String[]::new));
            assertThat(result.status()).as(item.arguments().toString()).isEqualTo(Main.USAGE);
            assertThat(result.err()).containsIgnoringCase(item.diagnostic());
        }
        assertThat(Files.readString(source)).isEqualTo(TIDY);
    }

    @Test
    void protectsSourcesWhenDistinctInputsWouldOverwriteOneOutput() throws IOException {
        Path first = write("first/T.java", UNREPAIRED);
        Path second = write("second/T.java", TIDY);
        Path destination = directory.resolve("preview");

        Run result = run("repair", "--out", destination.toString(), first.toString(), second.toString());

        assertThat(result.status()).isEqualTo(Main.USAGE);
        assertThat(result.err()).contains("Several inputs map to the same repair output");
        assertThat(destination).doesNotExist();
        assertThat(Files.readString(first)).isEqualTo(UNREPAIRED);
        assertThat(Files.readString(second)).isEqualTo(TIDY);
    }

    @Test
    void refusesARepairPreviewThatIsAHardLinkToAnInput() throws IOException {
        Path source = write("src/T.java", UNREPAIRED);
        Path preview = Files.createDirectory(directory.resolve("preview"));
        try {
            Files.createLink(preview.resolve("T.java"), source);
        } catch (IOException | UnsupportedOperationException unavailable) {
            Assumptions.abort("Hard links are unavailable: " + unavailable.getMessage());
        }

        Run result = run("repair", "--out", preview.toString(), source.toString());

        assertThat(result.status()).isEqualTo(Main.USAGE);
        assertThat(result.err()).contains("Repair output overlaps the input sources");
        assertThat(Files.readString(source)).isEqualTo(UNREPAIRED);
    }

    @Test
    void catchesReportAndSourceWriteFailuresAtTheCommandBoundary() throws IOException {
        Path source = write("input/T.java", UNREPAIRED);
        Path blocked = write("blocked", "sentinel");

        Run repair = run("repair", "--out", blocked.toString(), source.toString());
        Run report = run("check", "--report", source.getParent().toString(), source.toString());

        assertThat(repair.status()).isEqualTo(Main.USAGE);
        assertThat(repair.err()).contains(blocked.toString());
        assertThat(report.status()).isEqualTo(Main.USAGE);
        assertThat(report.err()).contains(source.getParent().toString());
        assertThat(Files.readString(source)).isEqualTo(UNREPAIRED);
        assertThat(Files.readString(blocked)).isEqualTo("sentinel");
    }

    @Test
    void rendersAStandaloneSkillWithTheEffectiveRulesAndSourceLevel() throws IOException {
        Path config = write("humanizer.yml", """
            indent: tab
            max-line-length: auto
            reorder-overloads: on
            javadoc-tags: off
            return-parentheses: off
            assignment-parentheses: off
            """);
        Path target = directory.resolve("skill");

        Run generated = run("skill", "--config", config.toString(), "--source=21", "--out", target.toString());
        assertThat(generated.status()).as(generated.err()).isEqualTo(Main.CLEAN);
        String skill = Files.readString(target.resolve("SKILL.md"));
        assertThat(skill).contains(
            "source-level: 21",
            "max-line-length: auto",
            "one tab",
            "recalculates this limit",
            "Repair may move declarations"
        );
        assertThat(skill.substring(skill.indexOf("## Enabled rules"))).doesNotContain(
            "`javadoc-tags`", "`return-parentheses`", "`assignment-parentheses`"
        );

        Run empty = run(
            "skill",
            "--config",
            config.toString(),
            "--rules=line-length",
            "--skip-rules=line-length",
            "--out",
            target.toString()
        );
        assertThat(empty.status()).as(empty.err()).isEqualTo(Main.CLEAN);
        assertThat(Files.readString(target.resolve("SKILL.md"))).contains("The configured rule selection is empty.");
    }

    @Test
    void runnerPreviewAndInPlaceRequestsAgreeOnTheDocumentedMemberRepair() throws IOException {
        Path samples = Path.of(System.getProperty("humanizer.repoRoot", "..")).resolve("samples");
        String name = "documented-members/Delivery.java";
        Path original = samples.resolve("input").resolve(name);
        Path expected = samples.resolve("expected").resolve(name);
        Path source = Files.copy(original, directory.resolve("Delivery.java"));
        Path preview = directory.resolve("preview");
        List<Runner.Input> inputs = Runner.collect(List.of(source), List.of());
        Map<String, String> settings = Map.of("blank-lines", "empty");
        Runner.Request previewRequest = new Runner.Request(
            Runner.Mode.REPAIR, inputs, settings, 0, StandardCharsets.UTF_8, Set.of(), Set.of(), preview
        );

        assertThat(Runner.run(previewRequest).changed()).isOne();
        assertThat(Files.readAllBytes(source)).isEqualTo(Files.readAllBytes(original));
        assertThat(Files.readAllBytes(preview.resolve("Delivery.java"))).isEqualTo(Files.readAllBytes(expected));
        assertThat(Runner.run(Runner.Request.of(Runner.Mode.REPAIR, inputs, settings)).changed()).isOne();
        assertThat(Files.readAllBytes(source)).isEqualTo(Files.readAllBytes(expected));
    }

    @Test
    void followsOriginalLineNumbersThroughRepairsAndPreservesOutsideBytes() throws IOException {
        String original = "class T {\r\n    int a=1; int b=2;\r\n    int untouched=3;\r\n}\r\n";
        Path file = write("T.java", original);
        String range = file + ":2";

        Run first = run("repair", "--max-line-length=120", "--full-on=never", "--lines", range);

        assertThat(first.status()).isEqualTo(Main.CLEAN);
        assertThat(Files.readString(file)).isEqualTo(
            "class T {\r\n    int a = 1;\r\n    int b = 2;\r\n    int untouched=3;\r\n}\r\n"
        );
    }

    @Test
    void strictModeReportsAnAtomicRepairThatMinimalSpilloverCanApply() throws IOException {
        String original = "class T {\n    int a = first +\n    second;\n    int untouched=3;\n}\n";
        Path file = write("T.java", original);
        String range = file + ":2";

        Run strict = run(
            "repair", "--max-line-length=120", "--full-on=never", "--rules=operator-line", "--lines", range
        );
        assertThat(strict.status()).isEqualTo(Main.FINDINGS);
        assertThat(strict.out()).contains("outside the selection");
        assertThat(Files.readString(file)).isEqualTo(original);

        Run minimal = run(
            "repair", "--max-line-length=120", "--full-on=never", "--rules=operator-line",
            "--spillover=minimal", "--lines", range
        );
        assertThat(minimal.status()).as(minimal.out()).isEqualTo(Main.CLEAN);
        assertThat(Files.readString(file)).isEqualTo(original.replace("first +\n    second", "first\n    + second"));
    }

    @Test
    void handlesExplicitPairsAndTreesAndLeavesTheBaselineAlone() throws IOException {
        String original = "class T {\n    int old=1;\n    int shared=2;\n}\n";
        String changed = original.replace("old", "fresh");
        String repaired = changed.replace("fresh=1", "fresh = 1");
        Path before = write("before/pkg/T.java", original);
        Path after = write("after/pkg/T.java", changed);

        assertThat(run("repair", "--full-on=never", "--compare", before.toString(), after.toString()).status())
        .isEqualTo(Main.CLEAN);

        assertThat(Files.readString(after)).isEqualTo(repaired);
        assertThat(Files.readString(before)).isEqualTo(original);

        Files.writeString(after, changed);
        assertThat(run(
            "repair",
            "--full-on=never",
            "--before-tree",
            directory.resolve("before").toString(),
            directory.resolve("after").toString()
        ).status()).isEqualTo(Main.CLEAN);
        assertThat(Files.readString(after)).isEqualTo(repaired);
    }

    @Test
    void gitHeadAndIndexSelectDifferentChangesWithoutUpdatingTheIndex() throws Exception {
        try {
            git("--version");
        } catch (IOException unavailable) {
            Assumptions.abort("Git is unavailable: " + unavailable.getMessage());
        }
        git("init", "--quiet");
        Path file = write("sub dir/T.java", "class T {\n    int first=1;\n    int second=2;\n}\n");
        git("add", "--", "sub dir/T.java");
        git(
            "-c",
            "user.name=Humanizer Test",
            "-c",
            "user.email=humanizer@example.invalid",
            "-c",
            "commit.gpgsign=false",
            "-c",
            "core.hooksPath=" + directory.resolve("no-hooks"),
            "commit",
            "--quiet",
            "-m",
            "baseline"
        );
        Files.writeString(file, "class T {\n    int first=3;\n    int second=2;\n}\n");
        git("add", "--", "sub dir/T.java");
        String index = git("show", ":sub dir/T.java");
        String working = index.replace("second=2", "second=4");
        Files.writeString(file, working);

        assertThat(run("repair", "--changed=index", "--full-on=never", file.toString()).status()).isEqualTo(Main.CLEAN);
        assertThat(Files.readString(file)).isEqualTo(working.replace("second=4", "second = 4"));
        assertThat(git("show", ":sub dir/T.java")).isEqualTo(index);

        assertThat(run("repair", "--changed=head", "--full-on=never", file.toString()).status()).isEqualTo(Main.CLEAN);
        assertThat(Files.readString(file)).isEqualTo(
            working.replace("first=3", "first = 3").replace("second=4", "second = 4")
        );
        assertThat(git("show", ":sub dir/T.java")).isEqualTo(index);
    }

    @Test
    void gitComparisonDiscoversRegularJavaFilesAndKeepsDeletedHeadEntries() throws Exception {
        try {
            git("--version");
        } catch (IOException unavailable) {
            Assumptions.abort("Git is unavailable: " + unavailable.getMessage());
        }
        git("init", "--quiet");
        var selection = new ChangeSelection(Map.of("changed", "index"), directory, List.of(), List.of());
        assertThat(selection.defaultPaths(directory)).isEmpty();

        Path tracked = write("Tracked.java", "class Tracked {}\n");
        Path link = directory.resolve("Linked.java");
        try {
            Files.createSymbolicLink(link, tracked.getFileName());
        } catch (IOException | UnsupportedOperationException unavailable) {
            Assumptions.abort("Symbolic links are unavailable: " + unavailable.getMessage());
        }
        write("NotJava.txt", "kept by Git but outside the Java collection\n");
        git("add", "--", "Tracked.java", "Linked.java", "NotJava.txt");
        var index = new ChangeSelection(Map.of("changed", "index"), directory, List.of(), List.of());
        assertThat(index.defaultPaths(directory)).containsExactly(tracked);
        assertThat(new GitBaseline(directory, "index").before(link)).isEmpty();

        git(
            "-c",
            "user.name=Humanizer Test",
            "-c",
            "user.email=humanizer@example.invalid",
            "-c",
            "commit.gpgsign=false",
            "-c",
            "core.hooksPath=" + directory.resolve("no-hooks"),
            "commit",
            "--quiet",
            "-m",
            "baseline"
        );
        git("rm", "--quiet", "--", "Tracked.java");
        GitBaseline head = new GitBaseline(directory, "head");
        assertThat(head.contains(tracked)).isTrue();
        assertThat(head.before(tracked)).isEqualTo("class Tracked {}\n".getBytes(StandardCharsets.UTF_8));
        assertThat(head.before(link)).isEmpty();
        assertThat(Files.isSymbolicLink(link)).isTrue();
    }

    @Test
    void refusesRepairWhenTheStagedBaselinePointsToAnAbsentBlob() throws Exception {
        try {
            git("--version");
        } catch (IOException unavailable) {
            Assumptions.abort("Git is unavailable: " + unavailable.getMessage());
        }
        git("init", "--quiet");
        Path samples = Path.of(System.getProperty("humanizer.repoRoot", "..")).resolve("samples");
        Path fixture = samples.resolve("input/changed-lines/Status.java");
        Path source = Files.copy(fixture, directory.resolve("Status.java"));
        int hashLength = git("hash-object", "Status.java").strip().length();
        String absentBlob = "0".repeat(hashLength - 1) + "1";
        git("update-index", "--add", "--cacheinfo", "100644," + absentBlob + ",Status.java");
        String baseline = git("ls-files", "--stage");

        Run failed = run("repair", "--changed=index", "--full-on=never", source.toString());

        assertThat(failed.status()).isEqualTo(Main.USAGE);
        assertThat(failed.err()).contains("Git cat-file failed");
        assertThat(Files.readAllBytes(source)).isEqualTo(Files.readAllBytes(fixture));
        assertThat(git("ls-files", "--stage")).isEqualTo(baseline);
    }

    @Test
    void skipsUnchangedSha256GitBlobsAndExplicitlyIgnoredWorkingFiles() throws Exception {
        try {
            git("--version");
        } catch (IOException unavailable) {
            Assumptions.abort("Git is unavailable: " + unavailable.getMessage());
        }
        git("init", "--quiet", "--object-format=sha256");
        Path samples = Path.of(System.getProperty("humanizer.repoRoot", "..")).resolve("samples/input");
        Path fixture = samples.resolve("documented-members/Delivery.java");
        Path staged = Files.copy(fixture, directory.resolve("Delivery.java"));
        Path ignored = Files.copy(fixture, directory.resolve("Ignored.java"));
        write(".gitignore", "Ignored.java\n");
        git("add", "--", "Delivery.java");

        Run outcome = run("repair", "--changed=index", "--full-on=never", staged.toString(), ignored.toString());

        assertThat(outcome.status()).as(outcome.err()).isEqualTo(Main.CLEAN);
        assertThat(outcome.out()).contains("0 files", "0 repaired");
        assertThat(Files.readAllBytes(staged)).isEqualTo(Files.readAllBytes(fixture));
        assertThat(Files.readAllBytes(ignored)).isEqualTo(Files.readAllBytes(fixture));
        assertThat(git("show", ":Delivery.java")).isEqualTo(Files.readString(fixture));
    }

    @Test
    void formatNormalizesOptionalOperatorSpacingOnlyOnSelectedLines() throws IOException {
        Path samples = Path.of(System.getProperty("humanizer.repoRoot", "..")).resolve("samples/format");
        Path input = samples.resolve("input/Schedule.java");
        String config = "--config=" + samples.resolve("humanizer.properties");
        Path file = Files.copy(input, directory.resolve("Schedule.java"));

        assertThat(run("repair", config, file.toString()).status()).isEqualTo(Main.CLEAN);
        assertThat(Files.readAllBytes(file)).isEqualTo(Files.readAllBytes(input));
        Run skipped = run("format", config, "--skip-rules=whitespace-required", file.toString());
        assertThat(skipped.status()).isEqualTo(Main.CLEAN);
        assertThat(Files.readAllBytes(file)).isEqualTo(Files.readAllBytes(input));
        assertThat(run("format", config, "--full-on=never", "--lines", file + ":2").status()).isEqualTo(Main.CLEAN);
        assertThat(Files.readAllBytes(file)).isEqualTo(
            Files.readAllBytes(samples.resolve("expected/selected/Schedule.java"))
        );
        Run formatted = run("format", config, file.toString());
        assertThat(formatted.status()).isEqualTo(Main.CLEAN);
        assertThat(formatted.out()).contains("2pih4j format: 1 file").doesNotContain("2pih4j repair:");
        assertThat(Files.readAllBytes(file)).isEqualTo(Files.readAllBytes(samples.resolve("expected/Schedule.java")));
        assertThat(run("format", config, file.toString()).status()).isEqualTo(Main.CLEAN);
        assertThat(Files.readAllBytes(file)).isEqualTo(Files.readAllBytes(samples.resolve("expected/Schedule.java")));
    }

    @Test
    void formatPacksAlreadySplitAndOverlongStringConcatenations() throws IOException {
        Path samples = Path.of(System.getProperty("humanizer.repoRoot", "..")).resolve("samples/format");
        Path input = samples.resolve("input/ExplanationFragments.java");
        byte[] original = Files.readAllBytes(input);
        byte[] expected = Files.readAllBytes(samples.resolve("expected/ExplanationFragments.java"));
        String config = "--config=" + samples.resolve("string-reflow.properties");
        Path file = Files.copy(input, directory.resolve(input.getFileName()));

        assertThat(run("repair", config, file.toString()).status()).isEqualTo(Main.CLEAN);
        assertThat(Files.readAllBytes(file)).isEqualTo(original);
        assertThat(run("format", config, "--skip-rules=line-length", file.toString()).status()).isEqualTo(Main.CLEAN);
        assertThat(Files.readAllBytes(file)).isEqualTo(original);
        assertThat(run("format", config, "--string-literal-reflow=off", file.toString()).status()).isEqualTo(
            Main.CLEAN
        );
        assertThat(Files.readAllBytes(file)).isEqualTo(original);
        Run scoped = run("format", config, "--full-on=never", "--lines", file + ":3");
        assertThat(scoped.status()).isEqualTo(Main.FINDINGS);
        assertThat(scoped.out()).contains("Reflow the constant string expression");
        assertThat(Files.readAllBytes(file)).isEqualTo(original);

        Run reformatted = run("format", config, file.toString());
        assertThat(reformatted.status()).as(reformatted.out()).isEqualTo(Main.CLEAN);
        assertThat(Files.readAllBytes(file)).isEqualTo(expected);
        assertThat(run("format", config, file.toString()).out()).contains("0 repaired");

        Files.write(file, original);
        Run automatic = run("format", config, "--string-literal-reflow=auto", file.toString());
        assertThat(automatic.status()).as(automatic.out()).isEqualTo(Main.CLEAN);
        assertThat(Files.readAllBytes(file)).isEqualTo(expected);

        String overlong = Files.readString(input).replace("\n        + ", " + ");
        Files.writeString(file, overlong);
        Run firstWrap = run("format", config, file.toString());
        assertThat(firstWrap.status()).as(firstWrap.out()).isEqualTo(Main.CLEAN);
        assertThat(Files.readAllBytes(file)).isEqualTo(expected);

        Files.write(file, original);
        String[] continued = {
            "format",
            config,
            "--continuation=1",
            "--rules=line-length,operator-line,block-indentation,closing-marker-indentation,continuation-indentation",
            file.toString(),
        };
        Run withContinuation = run(continued);
        assertThat(withContinuation.status()).as(withContinuation.out()).isEqualTo(Main.CLEAN);
        assertThat(Files.readAllBytes(file)).isEqualTo(
            Files.readAllBytes(samples.resolve("expected/continued/ExplanationFragments.java"))
        );
        assertThat(run(continued).out()).contains("0 repaired");
    }

    @Test
    void formatRespectsWidthAndTabsAroundRepackedStringFragments() throws IOException {
        Path samples = Path.of(System.getProperty("humanizer.repoRoot", "..")).resolve("samples/format");
        Path input = samples.resolve("input/ReflowBoundaries.java");
        Path file = Files.copy(input, directory.resolve(input.getFileName()));
        String config = "--config=" + samples.resolve("string-reflow.properties");

        Run formatted = run(
            "format", config, "--max-line-length=29", "--string-literal-text-blocks=on", file.toString()
        );
        assertThat(formatted.status()).as(formatted.out()).isEqualTo(Main.CLEAN);
        assertThat(Files.readAllBytes(file)).isEqualTo(
            Files.readAllBytes(samples.resolve("expected/ReflowBoundaries.java"))
        );
    }

    @Test
    void formatChoosesTextBlocksForEligibleValuesAndSourceLevels() throws IOException {
        Path samples = Path.of(System.getProperty("humanizer.repoRoot", "..")).resolve("samples/format");
        String name = "TextBlockReflow.java";
        String original = Files.readString(samples.resolve("input").resolve(name));
        Path expected = samples.resolve("expected");
        String textBlocks = Files.readString(expected.resolve(name));
        String config = "--config=" + samples.resolve("text-blocks.properties");
        Path file = directory.resolve(name);

        for (String eol : List.of("\n", "\r\n", "\r")) {
            Files.writeString(file, original.replace("\n", eol));
            Run formatted = run("format", config, file.toString());
            assertThat(formatted.status()).as(formatted.out()).isEqualTo(Main.CLEAN);
            assertThat(Files.readString(file)).isEqualTo(textBlocks.replace("\n", eol));
            assertThat(run("format", config, file.toString()).out()).contains("0 repaired");
        }

        for (String option : List.of("--source-level=14", "--string-literal-text-blocks=off")) {
            Files.writeString(file, original);
            Run quoted = run("format", config, option, file.toString());
            assertThat(quoted.status()).as(quoted.out()).isEqualTo(Main.CLEAN);
            assertThat(Files.readString(file)).isEqualTo(Files.readString(expected.resolve("quoted").resolve(name)));
        }

        Files.writeString(file, original);
        Run auto = run("format", config, "--string-literal-reflow=auto", file.toString());
        assertThat(auto.status()).as(auto.out()).isEqualTo(Main.CLEAN);
        assertThat(Files.readString(file)).isEqualTo(
            Files.readString(expected.resolve("automatic-text-blocks").resolve(name))
        );

        Files.writeString(file, original);
        Run repaired = run("repair", config, file.toString());
        assertThat(repaired.status()).as(repaired.out()).isEqualTo(Main.CLEAN);
        assertThat(Files.readString(file)).isEqualTo(
            Files.readString(expected.resolve("repaired-text-blocks").resolve(name))
        );
    }

    @Test
    void formatRetainsTheWidthsAndWhitespaceOfAnExistingTextBlock() throws IOException {
        Path samples = Path.of(System.getProperty("humanizer.repoRoot", "..")).resolve("samples/format");
        Path input = samples.resolve("input/ExistingTextBlocks.java");
        Path file = Files.copy(input, directory.resolve(input.getFileName()));
        String config = "--config=" + samples.resolve("text-blocks.properties");

        Run formatted = run("format", config, file.toString());
        assertThat(formatted.status()).as(formatted.out()).isEqualTo(Main.CLEAN);
        assertThat(formatted.out()).contains("0 repaired");
        assertThat(Files.readAllBytes(file)).isEqualTo(Files.readAllBytes(input));
    }

    @Test
    void reflowKeepsCommentsAndReportsUnfittableConcatenations() throws IOException {
        Path samples = Path.of(System.getProperty("humanizer.repoRoot", "..")).resolve("samples/format");
        String config = "--config=" + samples.resolve("string-reflow.properties");
        Map<String, String> fixtures = Map.of("on", "ProtectedReflow.java", "auto", "AutomaticReflowLimits.java");

        for (var fixture : fixtures.entrySet()) {
            Path input = samples.resolve("input").resolve(fixture.getValue());
            Path file = Files.copy(input, directory.resolve(input.getFileName()));
            for (String mode : List.of("format", "repair")) {
                Run result = run(
                    mode,
                    config,
                    "--max-line-length=40",
                    "--string-literal-text-blocks=on",
                    "--string-literal-reflow=" + fixture.getKey(),
                    file.toString()
                );
                assertThat(result.status()).as(result.out()).isEqualTo(Main.FINDINGS);
                assertThat(result.out()).contains("0 repaired", "[line-length]");
                assertThat(Files.readAllBytes(file)).isEqualTo(Files.readAllBytes(input));
            }
        }
    }

    private String git(String... arguments) throws Exception {
        List<String> command = new ArrayList<>(List.of("git", "-C", directory.toString()));
        command.addAll(List.of(arguments));
        Process process = new ProcessBuilder(command).redirectErrorStream(true).start();
        String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        assertThat(process.waitFor()).as(output).isZero();
        return output;
    }

    @Test
    void writesRepairsUnderAnotherDirectoryWithoutTouchingTheInputs() throws IOException {
        Path changed = write("in/a/T.java", "class T {\n  int a;\n}\n");
        Path unchanged = write("in/b/U.java", TIDY.replace("class T", "class U"));
        Path broken = write("in/c/V.java", "class V {\n");

        Run run = run(
            "repair",
            "--max-line-length=120",
            "--out",
            directory.resolve("out").toString(),
            directory.resolve("in").toString()
        );

        assertThat(run.status()).isEqualTo(Main.NOT_PROCESSED);
        assertThat(Files.readString(changed)).isEqualTo("class T {\n  int a;\n}\n");
        assertThat(Files.readString(directory.resolve("out/a/T.java"))).isEqualTo("class T {\n    int a;\n}\n");
        assertThat(Files.readString(directory.resolve("out/b/U.java"))).isEqualTo(Files.readString(unchanged));
        assertThat(Files.readString(directory.resolve("out/c/V.java"))).isEqualTo(Files.readString(broken));
        assertThat(run.out()).contains(
            "/c/V.java:1: error: reached end of file while parsing", "class V {\n         ^", "1 repaired", "1 not read"
        );
    }

    @Test
    void reportsInJsonWithTheExplanation() throws IOException {
        Path file = write("T.java", "class T {\n  int a;\n}\n");

        Run run = run("check", "--format", "json", "--max-line-length=120", file.toString());

        assertThat(run.out()).contains(
            "{\"type\":\"finding\",\"file\":\"" + file.toString().replace(
                '\\', '/'
            ) + "\",\"line\":2,\"column\":1,\"rule\":\"block-indentation\"",
            "\"repairable\":true,\"why\":\"Indentation shows nesting",
            "{\"type\":\"summary\",\"mode\":\"check\",\"files\":1"
        );
    }

    @Test
    void checkWritesTheSelectedDiagnosticToASeparateReport() throws IOException {
        String text = "class Selected {\n  int value=1;\n}\n";
        Path source = write("src/Selected.java", text);
        Path excluded = write("src/generated/Excluded.java", "class Excluded {\n  int value=2;\n}\n");
        write("src/.cache/Synthetic.java", "class Synthetic {\n  int value=3;\n}\n");
        Path report = directory.resolve("reports/text/check.txt");

        Run result = run(
            "check",
            "--brief",
            "--format",
            "text",
            "--source",
            "17",
            "--rules=block-indentation",
            "--exclude",
            "generated/**",
            "--report",
            report.toString(),
            source.getParent().toString()
        );

        assertThat(result.status()).isEqualTo(Main.FINDINGS);
        assertThat(result.out()).contains("1 file", "1 finding").doesNotContain("Selected.java:");

        assertThat(Files.readString(report)).contains("Selected.java:2: warning: [block-indentation]")
        .doesNotContain("why:", "fix:", "whitespace-required", "Excluded.java", "Synthetic.java");

        assertThat(Files.readString(source)).isEqualTo(text);
        assertThat(Files.readString(excluded)).contains("int value=2;");
    }

    @Test
    void statisticsReportsReadableFilesAndDeclinesSeparately() throws IOException {
        Path valid = write("Valid.java", TIDY.replace("class T", "class Valid"));
        Path malformed = write("Broken.java", "class Broken {\n");

        Run statistics = run("statistics", valid.toString(), malformed.toString());

        assertThat(statistics.status()).isEqualTo(Main.NOT_PROCESSED);

        assertThat(statistics.out()).startsWith("Line lengths\n\n")
        .contains("1 file analyzed, 1 declined, 2 selected", "Median", "Automatic limit:")
        .doesNotContain("# Line lengths", "| Median |", "|--:|");

        assertThat(Files.readString(malformed)).isEqualTo("class Broken {\n");
    }

    @Test
    void statisticsWritesMarkdownOnlyWhenRequested() throws IOException {
        Path source = write("Valid.java", TIDY.replace("class T", "class Valid"));
        Path report = directory.resolve("reports/statistics.md");
        Run standard = run("statistics", "--format=text", source.toString());
        Run markdown = run("statistics", "--format", "markdown", source.toString());
        Run saved = run("statistics", "--format=markdown", "--report", report.toString(), source.toString());

        assertThat(standard.status()).isEqualTo(Main.CLEAN);
        assertThat(standard.out()).startsWith("Line lengths\n\n");
        assertThat(markdown.status()).isEqualTo(Main.CLEAN);
        assertThat(markdown.out()).startsWith("# Line lengths\n\n").contains("| Median |", "|--:|");
        assertThat(saved.status()).isEqualTo(Main.CLEAN);
        assertThat(saved.out()).contains("2pih4j statistics:", report.toString()).doesNotContain("| Median |");
        assertThat(Files.readString(report)).isEqualTo(markdown.out());
        var embedded = Runner.statistics(Runner.collect(List.of(source), List.of()), RunSettings.parse(Map.of(), 0));
        assertThat(embedded.report("Line lengths")).startsWith("# Line lengths\n\n").contains("| Median |");

        Run unsupported = run("statistics", "--format=json", source.toString());
        assertThat(unsupported.status()).isEqualTo(Main.USAGE);
        assertThat(unsupported.err()).contains("--format takes text or markdown");
    }

    @Test
    void jsonRepairReportsRepairedRulesAndExactParseCoordinates() throws IOException {
        Path valid = write("Valid.java", "class Valid {\n    int a=1;\n}\n");
        Path malformed = write("Broken.java", "class Broken {\n");

        Run result = run("repair", "--format=json", valid.toString(), malformed.toString());

        assertThat(result.status()).isEqualTo(Main.NOT_PROCESSED);
        assertThat(result.out()).contains(
            "\"type\":\"repaired\"",
            "\"rules\":[\"whitespace-required\"]",
            "\"type\":\"declined\"",
            "\"line\":1,\"column\":15",
            "\"type\":\"summary\""
        );
        assertThat(Files.readString(valid)).contains("int a = 1;");
    }

    @Test
    void quotesReportPathsWithoutChangingUnicodeOrBreakingJsonLines() {
        String path = "A\tB\r\nC\\\"" + (char) 1 + "Ω.java";
        assertThat(Reports.quote(path)).isEqualTo("\"A\\tB\\r\\nC\\\\\\\"\\u0001Ω.java\"");
    }

    @Test
    void scopedRepairLeavesAnUndecodableFileUntouched() throws IOException {
        Path file = directory.resolve("Bad.java");
        byte[] malformedUtf8 = { (byte) 0xc3, 0x28 };
        Files.write(file, malformedUtf8);

        Run repair = run("repair", "--encoding=UTF-8", "--lines", file + ":1", "--full-on=never");

        assertThat(repair.status()).isEqualTo(Main.NOT_PROCESSED);
        assertThat(repair.out()).contains("1 not read");
        assertThat(Files.readAllBytes(file)).isEqualTo(malformedUtf8);
    }

    @Test
    void treeComparisonCoversNewFilesAndRejectsPreviewInsideTheBaseline() throws IOException {
        Path before = Files.createDirectory(directory.resolve("before"));
        Path after = write("after/New.java", "class New {\n    int a=1;\n}\n");
        String afterTree = after.getParent().toString();

        Run overlap = run("repair", "--before-tree", before.toString(), "--out", before.toString(), afterTree);
        assertThat(overlap.err()).contains("overlaps the baseline tree");
        assertThat(before.resolve("New.java")).doesNotExist();

        Run repaired = run("repair", "--before-tree", before.toString(), "--full-on=never", afterTree);
        assertThat(repaired.status()).isEqualTo(Main.CLEAN);
        assertThat(Files.readString(after)).contains("int a = 1;");
    }

    @Test
    void reportsInvalidExplicitSelectionsBeforeEditing() throws IOException {
        Path file = write("T.java", "class T {\n    int a=1;\n}\n");
        assertThat(run("repair", "--lines", file + ":4").err()).contains("Line range extends beyond");
        assertThat(run("repair", "--lines", file + ":0").err()).contains("line must be between");
        assertThat(run("repair", "--compare", file.toString(), file.toString()).err()).contains("distinct baseline");
        assertThat(Files.readString(file)).contains("int a=1;");
    }

    @Test
    void promotesExactlyAtTheChangedLinePercentage() throws IOException {
        String text = "class T {\n    int selected=1;\n    int untouched=2;\n}\n";
        Path source = write("T.java", text);
        String range = source + ":1-2";
        String strict = text.replace("selected=1", "selected = 1");

        Run below = run(
            "repair", "--lines", range, "--full-change-percent=51", "--full-unchanged-max=0",
            "--full-unchanged-percentile-max=0"
        );
        assertThat(below.status()).as(below.err()).isEqualTo(Main.CLEAN);
        assertThat(Files.readString(source)).isEqualTo(strict);

        Files.writeString(source, text);
        Run equal = run(
            "repair", "--lines", range, "--full-change-percent=50", "--full-unchanged-max=0",
            "--full-unchanged-percentile-max=0"
        );
        assertThat(equal.status()).as(equal.err()).isEqualTo(Main.CLEAN);
        assertThat(Files.readString(source)).isEqualTo(strict.replace("untouched=2", "untouched = 2"));
    }

    @Test
    void pairComparisonLeavesIdenticalInputsAndUndecodableBaselinesUntouched() throws IOException {
        String text = "class T {\n    int kept=1;\n}\n";
        Path before = write("before/T.java", text);
        Path after = write("after/T.java", text);

        Run identical = run("repair", "--compare", before.toString(), after.toString());
        assertThat(identical.status()).as(identical.err()).isEqualTo(Main.CLEAN);
        assertThat(Files.readString(after)).isEqualTo(text);

        byte[] malformed = { (byte) 0xc3, 0x28 };
        Files.write(before, malformed);
        Run refused = run("repair", "--encoding=UTF-8", "--compare", before.toString(), after.toString());
        assertThat(refused.status()).isEqualTo(Main.USAGE);
        assertThat(refused.err()).contains("Cannot decode baseline", "UTF-8");
        assertThat(Files.readAllBytes(before)).isEqualTo(malformed);
        assertThat(Files.readString(after)).isEqualTo(text);
    }

    @Test
    void readsSettingsFromAFileAndLetsTheCommandLineWin() throws IOException {
        Path file = write("T.java", "class T {\n  int a;\n}\n");
        Path config = write("humanizer.yaml", "# Two spaces.\nindent: 2\nmax-line-length: \"100\"\n");

        assertThat(run("check", "--config", config.toString(), file.toString()).status()).isEqualTo(Main.CLEAN);
        assertThat(
            run("check", "--config", config.toString(), "--set", "indent=4", file.toString()).status()
        ).isEqualTo(
            Main.FINDINGS
        );
    }

    @Test
    void selectsAndSkipsRules() throws IOException {
        Path file = write("T.java", UNREPAIRED);

        Run only = run("check", "--max-line-length=120", "--rules", "multiline-body-braces", file.toString());
        Run skipped = run(
            "check",
            "--max-line-length=120",
            "--skip-rules",
            "multiline-body-braces,continuation-keyword,statement-per-line",
            file.toString()
        );

        assertThat(only.out()).contains("multiline-body-braces").doesNotContain("statement-per-line");
        assertThat(skipped.out()).doesNotContain("multiline-body-braces");
    }

    @Test
    void rejectsWhatItDoesNotKnow() throws IOException {
        Path file = write("T.java", TIDY);

        assertThat(run("check", "--max-line-lenght=120", file.toString()).err()).contains(
            "Unknown option: '--max-line-lenght=120'"
        );
        assertThat(run("check", "--set", "indent=five", file.toString()).err()).contains(
            "The setting 'indent' takes a number of spaces, or tab"
        );
        assertThat(run("check", "--rules", "no-such-rule", file.toString()).status()).isEqualTo(Main.USAGE);
        assertThat(run("frobnicate", file.toString()).status()).isEqualTo(Main.USAGE);
    }

    @Test
    void listsTheRulesAndTheSettings() {
        assertThat(run("rules").out()).contains("opening-marker-line\n    Why: ", "javadoc-tags");
        assertThat(run("settings").out()).contains("max-line-length: a number, or auto");
    }

    @Test
    void readsSharedOptionsAndOverridesFileRuleSelection() throws IOException {
        Path file = write("T.java", UNREPAIRED.replace("go(); else stop();", "go(); else stop(); work();"));
        Path settings = write("config/humanizer.yml", "source-level: 17\nencoding: UTF-8\nrules: statement-per-line\n");
        assertThat(ConfigFile.findUp(file.getParent())).isEqualTo(settings);

        assertThat(run("check", "--config", settings.toString(), file.toString()).out())
        .contains("[statement-per-line]").doesNotContain("[multiline-body-braces]");

        assertThat(
            run("check", "--config", settings.toString(), "--rules", "multiline-body-braces", file.toString()).out()
        )
        .contains("[multiline-body-braces]").doesNotContain("[statement-per-line]");
    }

    @Test
    void initializesSettingsAndCreatesSkillWithoutJavaSources() throws IOException {
        Path file = directory.resolve("config/humanizer.yml");
        Path skill = directory.resolve("skill");
        assertThat(run("init", "--out", file.toString()).status()).isEqualTo(Main.CLEAN);
        assertThat(ConfigFile.read(file)).isEmpty();
        assertThat(run("init", "--out", file.toString()).status()).isEqualTo(Main.CLEAN);
        assertThat(run("skill", "--config", file.toString(), "--out", skill.toString()).status()).isEqualTo(Main.CLEAN);
        assertThat(Files.readString(skill.resolve("SKILL.md"))).contains(
            "indent: 4", "2pih4j check", "Before compiling"
        );
    }

    @Test
    void switchesOffTagsAndGroupingWhileStillRepairingJavadocShape() throws IOException {
        Path file = write("T.java", """
            class T {
                /** Returns the input. */
                int run(int value) { return value; }
                int other() { return 0; }
                int run() { return run(1); }
            }
            """);
        assertThat(run("check", "--max-line-length=120", "--check-overloads=on", file.toString()).out())
        .contains("[javadoc-tags]", "[overloads-together]");

        Run layout = run(
            "repair",
            "--max-line-length=120",
            "--javadoc-tags=off",
            "--check-overloads=off",
            "--reorder-overloads=on",
            file.toString()
        );
        assertThat(layout.out()).doesNotContain("[javadoc-tags]", "[overloads-together]");
        assertThat(Files.readString(file)).contains("/**\n", "* Returns the input.", "int other()").doesNotContain(
            "@param"
        );
        assertThat(Files.readString(file).indexOf("int other()")).isLessThan(
            Files.readString(file).indexOf("int run()")
        );
        assertThat(
            run("check", "--max-line-length=120", "--javadoc-tags=off", "--check-overloads=on", file.toString()).out()
        ).contains(
            "[overloads-together]"
        );

        assertThat(
            run(
                "repair",
                "--max-line-length=120",
                "--javadoc-tags=off",
                "--check-overloads=on",
                "--reorder-overloads=on",
                file.toString()
            ).out()
        )
        .doesNotContain("[overloads-together]");

        assertThat(Files.readString(file).indexOf("int run()")).isLessThan(
            Files.readString(file).indexOf("int other()")
        );
    }

    @Test
    void repairPreviewRejectsTargetsThatWouldOverwriteAnInput() throws IOException {
        Path source = write("src/T.java", "class T {\n  int n;\n}\n");
        Run result = run("repair", "--out", source.getParent().toString(), source.toString());
        assertThat(result.status()).isEqualTo(Main.USAGE);
        assertThat(result.err()).contains("Repair output overlaps the input sources");
        assertThat(Files.readString(source)).isEqualTo("class T {\n  int n;\n}\n");
    }

    private Path write(String name, String text) throws IOException {
        Path file = directory.resolve(name);
        Files.createDirectories(file.getParent());
        Files.writeString(file, text);
        return file;
    }

    private record Run(int status, String out, String err) {
    }

    private Run run(String... args) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ByteArrayOutputStream err = new ByteArrayOutputStream();
        int status = Main.run(
            args, new PrintStream(out, true, StandardCharsets.UTF_8), new PrintStream(err, true, StandardCharsets.UTF_8)
        );
        return new Run(status, out.toString(StandardCharsets.UTF_8), err.toString(StandardCharsets.UTF_8));
    }
}
