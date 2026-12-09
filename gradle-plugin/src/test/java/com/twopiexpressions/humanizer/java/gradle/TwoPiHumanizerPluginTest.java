// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.gradle;

import static org.assertj.core.api.Assertions.assertThat;

import com.twopiexpressions.humanizer.java.cli.ConfigFile;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import org.gradle.testkit.runner.BuildResult;
import org.gradle.testkit.runner.GradleRunner;
import org.gradle.testkit.runner.TaskOutcome;
import org.jacoco.core.data.ExecutionData;
import org.jacoco.core.tools.ExecFileLoader;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Runs whole Gradle builds that apply the plugin, as a project that uses it would.
 */
class TwoPiHumanizerPluginTest {

    private static final String UNREPAIRED = "package p;\n\nclass T {\n  int a;\n}\n";
    private static final String REPAIRED = "package p;\n\nclass T {\n    int a;\n}\n";

    @TempDir
    Path project;

    @Test
    void checkFailsWithExplainedFindingsAndRepairFixesThem() throws IOException {
        setUp("humanizer {\n    setting(\"max-line-length\", 100)\n}\n");
        Path source = project.resolve("src/main/java/p/T.java");

        BuildResult failed = runner("check").buildAndFail();

        assertThat(failed.task(":humanizerCheck").getOutcome()).isEqualTo(TaskOutcome.FAILED);
        assertThat(failed.getOutput()).contains(
            "src/main/java/p/T.java:4: warning: [block-indentation]",
            "why: ",
            "fix: ",
            "can be repaired with the humanizerRepair task"
        );
        assertThat(project.resolve("build/reports/humanizer/check.json")).exists();

        BuildResult repaired = runner("humanizerRepair").build();

        assertThat(repaired.task(":humanizerRepair").getOutcome()).isEqualTo(TaskOutcome.SUCCESS);
        assertThat(Files.readString(source)).isEqualTo(REPAIRED);
        assertThat(runner("humanizerCheck").build().task(":humanizerCheck").getOutcome()).isEqualTo(
            TaskOutcome.SUCCESS
        );
    }

    @Test
    void readsTheSettingsFileAndCanIgnoreFailures() throws IOException {
        setUp("humanizer {\n    ignoreFailures = true\n}\n");
        Files.writeString(project.resolve("humanizer.yaml"), "indent: 2\nmax-line-length: 100\n");

        BuildResult result = runner("humanizerCheck").build();

        assertThat(result.task(":humanizerCheck").getOutcome()).isEqualTo(TaskOutcome.SUCCESS);
        assertThat(Files.readString(project.resolve("build/reports/humanizer/check.txt"))).contains("0 findings");
    }

    @Test
    void rechecksExternalBaselinesAndReportsDeclinedFilesInJson() throws IOException {
        setUp("humanizer { ignoreFailures.set(true) }");
        Path source = Files.writeString(project.resolve("src/main/java/p/T.java"), UNREPAIRED);
        Path before = project.resolve("before/src/main/java/p/T.java");
        Files.createDirectories(before.getParent());
        Files.writeString(before, UNREPAIRED);
        String[] arguments = {
            "humanizerCheck", "--before-tree=before", "--full-on=never", "--format=json",
        };

        BuildResult initiallyClean = runner(arguments).build();
        assertThat(initiallyClean.getOutput()).contains("\"findings\":0", "\"declined\":0");
        assertThat(runner(arguments).build().task(":humanizerCheck").getOutcome()).isEqualTo(TaskOutcome.SUCCESS);

        Files.writeString(before, REPAIRED);
        Path first = Files.writeString(source.resolveSibling("Incomplete.java"), "package p; class Incomplete {");
        byte[] malformed = Files.readAllBytes(first);
        BuildResult singleDecline = runner(arguments).build();
        assertThat(singleDecline.getOutput()).contains("1 finding, 1 file not read", "Incomplete.java");

        Path second = Files.write(source.resolveSibling("InvalidEncoding.java"), new byte[] { (byte) 0xff });
        BuildResult twoDeclines = runner(arguments).build();
        assertThat(twoDeclines.getOutput()).contains("1 finding, 2 files not read", "InvalidEncoding.java");
        assertThat(Files.readAllBytes(first)).isEqualTo(malformed);
        assertThat(Files.readAllBytes(second)).containsExactly((byte) 0xff);
        assertThat(Files.readString(source)).isEqualTo(UNREPAIRED);
        assertThat(Files.readString(before)).isEqualTo(REPAIRED);

        Files.writeString(source, REPAIRED);
        assertThat(runner(arguments).build().getOutput()).contains("0 findings, 2 files not read");

        assertThat(runner("humanizerRepair", "--brief").build().getOutput())
        .contains("Incomplete.java", "InvalidEncoding.java", "2 not read");

        assertThat(Files.readAllBytes(first)).isEqualTo(malformed);
        assertThat(Files.readAllBytes(second)).containsExactly((byte) 0xff);
    }

    @Test
    void formatsOnlyTheLinesSelectedByGradleOptions() throws IOException {
        setUp("");
        Path source = project.resolve("src/main/java/p/T.java");
        Files.writeString(source, "package p;\n\nclass T {\n    int a  =  1;\n    int b  =  2;\n}\n");

        BuildResult result = runner(
            "humanizerRepair", "--reformat", "--full-on=never", "--lines=src/main/java/p/T.java:4"
        ).build();

        assertThat(result.task(":humanizerRepair").getOutcome()).isEqualTo(TaskOutcome.SUCCESS);
        assertThat(Files.readString(source)).contains("int a = 1;", "int b  =  2;");
    }

    @Test
    void repairsASeparateBaselineTreeAndPreservesTheExplicitSettingsFile() throws IOException {
        setUp("""
            humanizer {
                sourceLevel.set(17)
                encoding.set("UTF-8")
                rules.set(listOf("whitespace-required"))
                skipRules.set(listOf("line-comment-space"))
                configFile.set(layout.projectDirectory.file("team.yml"))
            }
            """);
        Path settings = Files.writeString(project.resolve("team.yml"), "max-line-length: 120\n");
        Path samples = Path.of(System.getProperty("humanizer.repoRoot")).resolve("samples");
        Path relative = Path.of("src/main/java/p/Status.java");
        Path source = project.resolve(relative);
        Path baseline = project.resolve("before").resolve(relative);
        Path expected = samples.resolve("expected/changed-lines/Status.java");
        Files.delete(project.resolve("src/main/java/p/T.java"));
        Files.createDirectories(baseline.getParent());
        Files.copy(samples.resolve("input/changed-lines/Status.java"), source);
        Files.copy(samples.resolve("baselines/changed-lines/Status.java"), baseline);
        byte[] originalBaseline = Files.readAllBytes(baseline);

        BuildResult result = runner(
            "humanizerInit", "humanizerRepair", "--changed=tree", "--before-tree=before", "--spillover=minimal",
            "--full-on=never", "--report-directory=reports", "--brief"
        ).build();

        assertThat(result.task(":humanizerRepair").getOutcome()).isEqualTo(TaskOutcome.SUCCESS);
        assertThat(Files.readAllBytes(source)).isEqualTo(Files.readAllBytes(expected));
        assertThat(Files.readAllBytes(baseline)).isEqualTo(originalBaseline);
        assertThat(Files.readString(settings)).isEqualTo("max-line-length: 120\n");
        assertThat(project.resolve("reports/repair.json")).isRegularFile();

        Path blocked = Files.writeString(project.resolve("blocked"), "sentinel\n");
        BuildResult failed = runner("humanizerCheck", "--report-directory=blocked").buildAndFail();
        assertThat(failed.getOutput()).contains(blocked.toString());
        assertThat(Files.readString(blocked)).isEqualTo("sentinel\n");
        assertThat(Files.readAllBytes(source)).isEqualTo(Files.readAllBytes(expected));
    }

    @Test
    void initializesAMissingCustomSettingsPathAndPreservesAConflictingDirectory() throws IOException {
        setUp("humanizer { configFile.set(layout.projectDirectory.file(\"config/team.yml\")) }");
        Path settings = project.resolve("config/team.yml");

        BuildResult initialized = runner("humanizerInit").build();

        assertThat(initialized.task(":humanizerInit").getOutcome()).isEqualTo(TaskOutcome.SUCCESS);
        assertThat(Files.readString(settings)).isEqualTo(ConfigFile.template());
        assertThat(project.resolve("humanizer.yml")).doesNotExist();

        Files.delete(settings);
        Files.createDirectory(settings);
        Path sentinel = Files.writeString(settings.resolve("keep.txt"), "keep\n");
        BuildResult blocked = runner("humanizerInit").buildAndFail();

        assertThat(blocked.getOutput()).contains(settings.toString());
        assertThat(Files.readString(sentinel)).isEqualTo("keep\n");
    }

    @Test
    void singleUseGradleBuildCompletesTheIsolatedWorkerLifecycle() throws IOException, InterruptedException {
        setUp("");
        Files.writeString(project.resolve("humanizer.yml"), "max-line-length: 120\n");
        Files.writeString(project.resolve("Before.txt"), REPAIRED);
        Files.writeString(
            project.resolve("src/main/java/p/Other.java"), "package p;\n\nclass Other {\n    int value;\n}\n"
        );
        Files.delete(project.resolve("build.gradle.kts"));
        Files.writeString(project.resolve("build.gradle"), """
            buildscript {
                dependencies {
                    classpath files(System.getenv('HUMANIZER_FIXTURE_CLASSPATH').split(
                        java.util.regex.Pattern.quote(File.pathSeparator)
                    ))
                }
            }
            apply plugin: 'java'
            apply plugin: 'com.2pi-expressions.humanizer.java'
            """);
        Properties metadata = new Properties();
        try (var source = getClass().getResourceAsStream("/plugin-under-test-metadata.properties")) {
            metadata.load(source);
        }
        Path repo = Path.of(System.getProperty("humanizer.repoRoot"));
        Path launcher = Path.of(System.getProperty("java.home"), "bin", "java");
        ProcessBuilder invocation = new ProcessBuilder(
            launcher.toString(),
            "-cp",
            repo.resolve("gradle/wrapper/gradle-wrapper.jar").toString(),
            "org.gradle.wrapper.GradleWrapperMain",
            "--offline",
            "--no-daemon",
            "--console=plain",
            "humanizerRepair",
            "--compare=Before.txt=src/main/java/p/T.java",
            "--full-on=never",
            "humanizerCheck",
            "humanizerStatistics",
            "humanizerSkill"
        ).directory(project.toFile()).redirectErrorStream(true);
        String classpath = metadata.getProperty("implementation-classpath");
        String recording = System.getProperty("humanizer.functionalCoverage");
        if (recording != null) {
            Path runtime = Path.of(System.getProperty("humanizer.workerCoverageRuntime"));
            classpath = WorkerCoverageFixture.instrument(project, classpath, Path.of(recording), runtime);
            invocation.environment().put("JAVA_TOOL_OPTIONS", "-ea:com.twopiexpressions.humanizer.java...");
        }
        invocation.environment().put("HUMANIZER_FIXTURE_CLASSPATH", classpath);
        Process build = invocation.start();
        try (var output = build.getInputStream()) {
            String report = new String(output.readAllBytes(), StandardCharsets.UTF_8);
            assertThat(build.waitFor()).as(report).isZero();
            assertThat(report).contains("1 repaired, 0 findings left", "2 files analyzed");
        } finally {
            build.destroy();
        }
        assertThat(Files.readString(project.resolve("src/main/java/p/T.java"))).isEqualTo(REPAIRED);
        assertThat(Files.readString(project.resolve("Before.txt"))).isEqualTo(REPAIRED);
        assertThat(project.resolve(".agents/skills/humanizer-java/SKILL.md")).isRegularFile();
        if (recording != null) {
            ExecFileLoader execution = new ExecFileLoader();
            execution.load(Path.of(recording).toFile());

            assertThat(execution.getExecutionDataStore().getContents().stream().filter(ExecutionData::hasHits))
            .extracting(ExecutionData::getName)
            .contains(WorkerCoverageFixture.WORKER, "com/twopiexpressions/humanizer/java/cli/Skill");
        }
    }

    @Test
    void rejectsAnUnknownSetting() throws IOException {
        setUp("humanizer {\n    setting(\"max-line-lenght\", 100)\n}\n");

        assertThat(runner("humanizerCheck").buildAndFail().getOutput()).contains("Unknown setting max-line-lenght");
    }

    @Test
    void subprojectRoutesToBuildSkillAndDiscoversItsOwnSettings() throws IOException {
        setUp("");
        Files.writeString(
            project.resolve("settings.gradle.kts"), "rootProject.name = \"sample\"\ninclude(\"library\")\n"
        );
        Files.createDirectories(project.resolve("config"));
        Files.writeString(project.resolve("config/humanizer.yml"), "indent: 2\n");
        Path module = project.resolve("library");
        Files.createDirectories(module.resolve("config"));
        Path config = module.resolve("config/humanizer.yml");
        Files.writeString(config, "indent: 6\nmax-line-length: 97\nrules: block-indentation\n");
        Files.writeString(module.resolve("build.gradle.kts"), """
            plugins {
                java
                id("com.2pi-expressions.humanizer.java")
            }
            humanizer {
                setting("continuation", 2)
            }
            tasks.named<com.twopiexpressions.humanizer.java.gradle.HumanizerCheck>("humanizerCheck") {
                setting("indent", 3)
            }
            """);
        Path agents = module.resolve("AGENTS.md");
        String existing = "# Existing instructions\r\n\r\nKeep this line.\r\n";
        Files.writeString(agents, existing);
        Path portable = project.resolve(".agents/skills/humanizer-java/SKILL.md");
        Path legacy = module.resolve(".agents/skills/humanizer-java/SKILL.md");
        Files.createDirectories(legacy.getParent());
        Files.writeString(legacy, "<!-- Generated by 2pih4j. Regenerate with the 2pi Code Humanizer. -->\n");

        assertThat(runner(":library:humanizerSkill").build().task(":library:humanizerCheck")).isNull();

        String generated = Files.readString(portable);
        String instructions = Files.readString(agents);
        assertThat(generated).contains(
            "`./gradlew :library:humanizerCheck`",
            "`humanizerSettings`",
            "`humanizerRules`",
            "--changed=head --full-on=never",
            "--reformat --changed=all",
            "AGENTS.md"
        ).doesNotContain("max-line-length: 97");
        assertThat(instructions).startsWith(existing).contains(
            "\r\n<!-- BEGIN 2PI CODE HUMANIZER -->\r\n",
            "../.agents/skills/humanizer-java/SKILL.md"
        );
        assertThat(Files.readString(module.resolve("CLAUDE.md"))).contains("../.agents/skills/humanizer-java/SKILL.md");
        assertThat(module.resolve("GEMINI.md")).exists();
        assertThat(legacy).doesNotExist();

        runner(":library:humanizerSkill").build();
        assertThat(Files.readString(agents)).isEqualTo(instructions);
        assertThat(Files.readString(portable)).isEqualTo(generated);

        Files.writeString(config, "max-line-length: 101\nrules: block-indentation\n");
        runner(":library:humanizerSkill").build();
        assertThat(Files.readString(agents)).isEqualTo(instructions);
        assertThat(Files.readString(portable)).isEqualTo(generated);
        Path file = module.resolve("src/main/java/p/T.java");
        Files.createDirectories(file.getParent());
        Files.writeString(file, UNREPAIRED);

        assertThat(runner(":library:humanizerCheck").buildAndFail().getOutput())
        .contains("library/src/main/java/p/T.java:4: warning: [block-indentation]");

        Files.writeString(portable, "Handwritten skill\n");
        assertThat(runner(":library:humanizerSkill").buildAndFail().getOutput()).contains(
            "Existing skill is not managed"
        );
        assertThat(Files.readString(portable)).isEqualTo("Handwritten skill\n");
    }

    @Test
    void skillTaskPreservesPublishedProviderLinks() throws IOException {
        setUp("");
        Path source = project.resolve("skills/humanizer-java/SKILL.md");
        Files.createDirectories(source.getParent());
        String contents = "---\nname: humanizer-java\ndescription: Project-owned instructions.\n---\n";
        Files.writeString(source, contents);
        for (String provider : List.of(".agents", ".claude")) {
            Path adapter = project.resolve(provider).resolve("skills/humanizer-java");
            Files.createDirectories(adapter.getParent());
            Files.createSymbolicLink(adapter, adapter.getParent().relativize(source.getParent()));
        }

        runner("humanizerSkill").build();

        assertThat(Files.readString(source)).isEqualTo(contents);
        assertThat(Files.isSymbolicLink(project.resolve(".agents/skills/humanizer-java"))).isTrue();
        assertThat(Files.isSymbolicLink(project.resolve(".claude/skills/humanizer-java"))).isTrue();
        assertThat(Files.readString(project.resolve("CLAUDE.md"))).contains(".claude/skills/humanizer-java/SKILL.md");
    }

    @Test
    void aggregateBuildFormatsMaintainedSourcesIndependentlyFromGenerators() throws IOException {
        Path fixture = Path.of(System.getProperty("humanizer.repoRoot"), "samples/gradle");
        try (var files = Files.walk(fixture)) {
            for (Path file : files.filter(Files::isRegularFile).toList()) {
                Path relative = fixture.relativize(file);
                if (relative.toString().replace('\\', '/').matches("^(?:.*/)?(?:build|\\.gradle)/.*$")) {
                    continue;
                }
                Path target = project.resolve(relative);
                Files.createDirectories(target.getParent());
                Files.copy(file, target);
            }
        }
        Files.writeString(
            project.resolve("settings.gradle.kts"), "rootProject.name = \"sample\"\ninclude(\"app\", \"library\")\n"
        );
        Path config = project.resolve("config/humanizer.yml");
        byte[] settings = Files.readAllBytes(config);
        Files.delete(config);

        assertThat(
            runner(
                "humanizerInit", "humanizerHelp", "humanizerSettings", "humanizerRules", "humanizerVersion"
            ).build().getOutput()
        )
        .contains("2pi Code Humanizer Gradle tasks", "check-overloads", "javadoc-tags", "2pih4j ");

        assertThat(config).exists();
        Files.write(config, settings);
        runner("humanizerInit", "humanizerSkill").build();
        Path library = project.resolve("library");
        Path skill = project.resolve(".agents/skills/humanizer-java/SKILL.md");
        byte[] guidance = Files.readAllBytes(skill);
        runner("humanizerInit", "humanizerSkill").build();
        assertThat(Files.readAllBytes(config)).isEqualTo(settings);
        assertThat(Files.readAllBytes(skill)).isEqualTo(guidance);

        Path generated = library.resolve("build/generated/identity/example/GeneratedIdentity.java");
        Path reports = library.resolve("build/reports/humanizer");
        BuildResult clean = runner(":humanizerStatistics", "humanizerCheck", "--configuration-cache").build();
        assertThat(clean.task(":library:generateIdentity")).isNull();
        assertThat(clean.task(":app:humanizerStatistics")).isNotNull();
        assertThat(clean.task(":library:humanizerStatistics")).isNotNull();
        assertThat(generated).doesNotExist();

        assertThat(Files.readString(reports.resolve("statistics.txt"))).startsWith("Line lengths\n\n")
        .contains("3 files analyzed, 0 declined, 3 selected", "Median")
        .doesNotContain("| Median |");

        assertThat(clean.getOutput()).contains("Line lengths", "3 files analyzed").doesNotContain("| Median |");
        assertThat(Files.readString(reports.resolve("check.json"))).contains("\"files\":3");
        BuildResult markdown = runner(":library:humanizerStatistics", "--format", "markdown").build();
        assertThat(markdown.task(":app:humanizerStatistics")).isNull();
        assertThat(markdown.getOutput()).contains("# Line lengths", "| Median |");

        assertThat(Files.readString(reports.resolve("statistics.md"))).startsWith("# Line lengths\n\n")
        .contains("3 files analyzed, 0 declined, 3 selected", "| Median |");

        runner("build", "--configuration-cache").build();
        byte[] identity = Files.readAllBytes(generated);
        Path example = library.resolve("src/examples/java/example/CountExample.java");
        String original = Files.readString(example);
        String unformatted = original.replace("    int", "  int");
        Files.writeString(example, unformatted);
        runner(":library:humanizerRepair", "--out", "build/preview", "--brief").build();
        assertThat(Files.readString(example)).isEqualTo(unformatted);
        assertThat(
            Files.readString(library.resolve("build/preview/library/src/examples/java/example/CountExample.java"))
        ).isEqualTo(
            original
        );
        runner(":library:humanizerRepair").build();
        assertThat(Files.readString(example)).isEqualTo(original);
        assertThat(runner(":library:humanizerRepair", "--format", "json").build().getOutput()).contains(
            "\"repaired\":0"
        );
        assertThat(Files.readAllBytes(generated)).isEqualTo(identity);

        Path build = library.resolve("build.gradle.kts");
        Files.writeString(
            build,
            Files.readString(
                build
            ) + "\nhumanizer {\n    includeGenerated.set(true)\n    exclude(\"src/examples/**\")\n}\n"
        );

        assertThat(
            runner(
                ":library:generateIdentity", ":library:humanizerCheck", "--format", "json"
            ).buildAndFail().getOutput()
        )
        .contains("GeneratedIdentity.java");

        runner(":library:humanizerRepair", "--out", "build/generated-preview", "--brief").build();
        assertThat(
            library.resolve("build/generated-preview/library/src/examples/java/example/CountExample.java")
        ).doesNotExist();
        assertThat(Files.readAllBytes(generated)).isEqualTo(identity);
    }

    @Test
    void reportsZeroFilesWhenTheSharedSelectorExcludesEverything() throws IOException {
        setUp("humanizer { exclude(\"**/*.java\") }\n");
        runner("humanizerCheck", "humanizerStatistics").build();
        Path reports = project.resolve("build/reports/humanizer");
        assertThat(Files.readString(reports.resolve("check.json"))).contains("\"files\":0");
        assertThat(Files.readString(reports.resolve("statistics.txt"))).contains(
            "0 files analyzed, 0 declined, 0 selected"
        );
    }

    @Test
    void repairPrintsTheFindingsItLeavesAndTasksRejectAnUnknownReportFormat() throws IOException {
        setUp("humanizer {\n    setting(\"max-line-length\", 100)\n}\n");
        Path source = project.resolve("src/main/java/p/T.java");
        Files.writeString(
            source,
            (
                "package p;\n" +
                "\n" +
                "class T {\n" +
                "  /**\n" +
                "   * Runs.\n" +
                "   */\n" +
                "  void run(int times) {\n" +
                "  }\n" +
                "}\n"
            )
        );

        BuildResult repaired = runner("humanizerRepair").build();

        assertThat(repaired.task(":humanizerRepair").getOutcome()).isEqualTo(TaskOutcome.SUCCESS);
        assertThat(repaired.getOutput()).contains("warning: [javadoc-tags]", "1 repaired, 1 finding left");
        assertThat(Files.readString(source)).contains("\n    void run(int times) {\n");

        BuildResult rejected = runner("humanizerCheck", "--format=xml").buildAndFail();

        assertThat(rejected.task(":humanizerCheck").getOutcome()).isEqualTo(TaskOutcome.FAILED);
        assertThat(rejected.getOutput()).contains("2pi Code Humanizer report format must be text or json");
    }

    @Test
    void printsALongReportUpToItsBoundAndNamesTheFileForTheRest() throws IOException {
        setUp("humanizer {\n    setting(\"max-line-length\", 100)\n    ignoreFailures = true\n}\n");
        StringBuilder fields = new StringBuilder("package p;\n\nclass T {\n");
        for (int i = 0; i < 100; i++) {
            fields.append("    int field").append(i).append("=").append(i).append(";\n");
        }
        Files.writeString(project.resolve("src/main/java/p/T.java"), fields.append("}\n").toString());

        BuildResult result = runner("humanizerCheck").build();

        Path report = project.resolve("build/reports/humanizer/check.txt");
        int lines = Files.readAllLines(report).size();
        assertThat(lines).isGreaterThan(400);
        assertThat(result.getOutput()).contains("... " + (lines - 400) + " more lines in " + report).doesNotContain(
            "2pih4j check: 1 file"
        );
    }

    @Test
    void checkRunsAgainForComparisonsAndGitSelections() throws IOException, InterruptedException {
        setUp("humanizer {\n    setting(\"max-line-length\", 100)\n    ignoreFailures = true\n}\n");
        Files.writeString(project.resolve("Before.txt"), REPAIRED);
        String[] comparison = { "humanizerCheck", "--compare=Before.txt=src/main/java/p/T.java", "--full-on=never" };

        assertThat(runner(comparison).build().task(":humanizerCheck").getOutcome()).isEqualTo(TaskOutcome.SUCCESS);
        assertThat(runner(comparison).build().task(":humanizerCheck").getOutcome()).isEqualTo(TaskOutcome.SUCCESS);

        try {
            git("--version");
        } catch (IOException unavailable) {
            Assumptions.abort("Git is unavailable: " + unavailable.getMessage());
        }
        Path source = project.resolve("src/main/java/p/T.java");
        Files.writeString(source, REPAIRED);
        assertThat(git("init", "--quiet")).isZero();
        assertThat(git("add", "--", "src/main/java/p/T.java")).isZero();
        Files.writeString(source, UNREPAIRED);
        String[] index = { "humanizerCheck", "--changed=index", "--full-on=never" };

        BuildResult first = runner(index).build();
        assertThat(first.task(":humanizerCheck").getOutcome()).isEqualTo(TaskOutcome.SUCCESS);
        assertThat(first.getOutput()).contains("src/main/java/p/T.java:4: warning: [block-indentation]");
        assertThat(runner(index).build().task(":humanizerCheck").getOutcome()).isEqualTo(TaskOutcome.SUCCESS);
        assertThat(Files.readString(project.resolve("src/main/java/p/T.java"))).isEqualTo(UNREPAIRED);
    }

    @Test
    void aggregatesStatisticsOnlyFromJavaSubprojectsThatApplyThePlugin() throws IOException {
        setUp("");
        Files.writeString(
            project.resolve("settings.gradle.kts"),
            "rootProject.name = \"sample\"\ninclude(\"app\", \"docs\", \"tools\")\n"
        );
        Files.writeString(
            project.resolve("build.gradle.kts"),
            (
                "plugins {\n" +
                "    id(\"com.2pi-expressions.humanizer.java\")\n" +
                "}\n"
            )
        );
        Files.createDirectories(project.resolve("docs"));
        Files.writeString(project.resolve("docs/build.gradle.kts"), "");
        Files.createDirectories(project.resolve("tools"));
        Files.writeString(project.resolve("tools/build.gradle.kts"), "plugins {\n    java\n}\n");
        Path app = project.resolve("app/src/main/java/p/T.java");
        Files.createDirectories(app.getParent());
        Files.move(project.resolve("src/main/java/p/T.java"), app);
        Files.writeString(
            project.resolve("app/build.gradle.kts"),
            "plugins {\n    java\n    id(\"com.2pi-expressions.humanizer.java\")\n}\n"
        );

        BuildResult result = runner(":humanizerStatistics").build();

        assertThat(result.task(":app:humanizerStatistics").getOutcome()).isEqualTo(TaskOutcome.SUCCESS);
        assertThat(result.task(":docs:humanizerStatistics")).isNull();
        assertThat(result.task(":tools:humanizerStatistics")).isNull();
        assertThat(result.getOutput()).contains("1 file analyzed, 0 declined, 1 selected.");
    }

    @Test
    void readsAtTheToolchainLevelAndRequestsANewerToolchainForAHigherLevel() throws IOException {
        setUp("""
            java {
                toolchain {
                    languageVersion = JavaLanguageVersion.of(17)
                }
            }
            humanizer {
                ignoreFailures = true
            }
            """);
        Path source = Files.writeString(project.resolve("src/main/java/p/Shapes.java"), """
            package p;

            class Shapes {
                int size(Object shape) {
                    return switch (shape) {
                        case Integer value when value > 0 -> value;
                        default -> 0;
                    };
                }
            }
            """);

        BuildResult toolchain = runner("humanizerCheck").build();

        assertThat(toolchain.getOutput()).contains("Shapes.java", "1 not read");
        Path build = project.resolve("build.gradle.kts");
        Files.writeString(build, Files.readString(build) + "humanizer {\n    sourceLevel.set(99)\n}\n");

        BuildResult newer = runner("humanizerCheck").buildAndFail();

        assertThat(newer.getOutput()).contains("languageVersion=99");
        assertThat(Files.readString(source)).contains("case Integer value when value > 0 -> value;");
    }

    @Test
    void repairsOnlyWithSyntaxThatTheCompilerReleaseAccepts() throws IOException {
        String textBlocks = """
            humanizer {
                setting("max-line-length", 72)
                setting("string-literal-reflow", "on")
                setting("string-literal-text-blocks", "on")
            }
            """;
        String source = """
            package p;

            class T {
                static final String MESSAGE = "Keep the current settings.\\n"
                    + "You can resume this operation tomorrow.\\n";
            }
            """;
        for (boolean release8 : new boolean[] { true, false }) {
            setUp(
                textBlocks + (
                    release8 ? "tasks.withType<JavaCompile>().configureEach {\n    options.release.set(8)\n}\n" : ""
                )
            );
            Path file = Files.writeString(project.resolve("src/main/java/p/T.java"), source);

            runner("humanizerRepair", "--reformat").build();
            BuildResult compiled = runner("compileJava").build();

            assertThat(compiled.task(":compileJava").getOutcome()).isEqualTo(TaskOutcome.SUCCESS);
            if (release8) {
                assertThat(Files.readString(file)).as("Java 8 has no text blocks").doesNotContain("\"\"\"");
            } else {
                assertThat(Files.readString(file)).as("the toolchain's level allows them").contains("\"\"\"");
            }
        }
    }

    @Test
    void excludesBuildOutputBelowASourceDirectoryRootedAtTheProject() throws IOException {
        setUp("""
            sourceSets {
                main {
                    java.setSrcDirs(listOf("."))
                }
            }
            humanizer {
                setting("max-line-length", 100)
            }
            """);
        Files.writeString(project.resolve("src/main/java/p/T.java"), REPAIRED);
        Path generated = project.resolve("build/generated/p/Generated.java");
        Files.createDirectories(generated.getParent());
        Files.writeString(generated, UNREPAIRED.replace("class T", "class Generated"));

        BuildResult result = runner("humanizerCheck", "--format=json").build();

        assertThat(result.task(":humanizerCheck").getOutcome()).isEqualTo(TaskOutcome.SUCCESS);
        assertThat(result.getOutput()).contains("\"files\":1", "\"findings\":0").doesNotContain("Generated.java");
        assertThat(Files.readString(generated)).isEqualTo(UNREPAIRED.replace("class T", "class Generated"));
    }

    private int git(String... arguments) throws IOException, InterruptedException {
        List<String> command = new ArrayList<>(List.of("git", "-C", project.toString()));
        command.addAll(List.of(arguments));
        Process process = new ProcessBuilder(command).redirectErrorStream(true).start();
        try (var output = process.getInputStream()) {
            output.readAllBytes();
            return process.waitFor();
        } finally {
            process.destroy();
        }
    }

    private void setUp(String configuration) throws IOException {
        Files.writeString(project.resolve("settings.gradle.kts"), "rootProject.name = \"sample\"\n");
        Files.writeString(project.resolve("gradle.properties"), "org.gradle.java.installations.auto-download=false\n");
        Files.writeString(
            project.resolve("build.gradle.kts"),
            "plugins {\n    java\n    id(\"com.2pi-expressions.humanizer.java\")\n}\n\n" + configuration
        );
        Path source = project.resolve("src/main/java/p/T.java");
        Files.createDirectories(source.getParent());
        Files.writeString(source, UNREPAIRED);
    }

    private GradleRunner runner(String... tasks) {
        List<String> arguments = new ArrayList<>(List.of(tasks));
        arguments.addAll(List.of("--offline", "--stacktrace"));
        String recording = System.getProperty("humanizer.functionalCoverage");
        if (recording != null) {
            // A daemon started without the inherited agent cannot serve this invocation.
            arguments.add("-Dorg.gradle.jvmargs=\"-Dhumanizer.functionalCoverage=" + recording + "\"");
            arguments.addAll(List.of(
                "--init-script",
                Path.of(
                    System.getProperty("humanizer.repoRoot"),
                    "gradle-plugin",
                    "src",
                    "test",
                    "fixtures",
                    "dump-coverage.init.gradle"
                ).toString()
            ));
        }
        return (
            GradleRunner.create()
            .withProjectDir(project.toFile())
            .withPluginClasspath()
            .withArguments(arguments)
        );
    }
}
