// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.cli;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.Provider;
import java.security.Security;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class PackagedCliTest {

    @TempDir Path workingTree;

    @Test
    void discoversWorkingFilesFromGitAndLeavesTheIndexAndIgnoredFilesUntouched() throws Exception {
        initializeGit();
        Path tracked = workingTree.resolve("Tracked.java");
        String original = "class Tracked {\n    int selected=1;\n    int existing=2;\n}\n";
        Files.writeString(tracked, original);
        assertThat(git("add", "--", "Tracked.java").status()).isZero();
        Files.writeString(tracked, original.replace("selected=1", "selected=3"));
        Files.writeString(workingTree.resolve("New.java"), "class New {\n    int fresh=1;\n}\n");
        Files.writeString(workingTree.resolve("Ignored.java"), "class Ignored {\n    int ignored=1;\n}\n");
        Files.writeString(workingTree.resolve(".gitignore"), "Ignored.java\n");

        ProcessResult result = cli("repair", "--changed=index", "--full-on=never", "--max-line-length=120");

        assertThat(result.status()).as(result.output()).isZero();
        assertThat(result.output()).contains("2 repaired, 0 findings left");
        assertThat(Files.readString(tracked)).isEqualTo(original.replace("selected=1", "selected = 3"));
        assertThat(Files.readString(workingTree.resolve("New.java"))).contains("int fresh = 1;");
        assertThat(Files.readString(workingTree.resolve("Ignored.java"))).contains("int ignored=1;");
        assertThat(git("show", ":Tracked.java").output()).isEqualTo(original);
    }

    @Test
    void usesAnEmptyHeadBeforeTheFirstCommitAndLeavesCleanTrackedFilesAloneAfterward() throws Exception {
        initializeGit();
        String name = "With Space.java";
        Path source = workingTree.resolve(name);
        String unformatted = "class Example {\n    int value=1;\n}\n";
        Files.writeString(source, unformatted);
        assertThat(git("add", "--", name).status()).isZero();

        ProcessResult unborn = cli("repair", "--changed=head", "--full-on=never", "--max-line-length=120");

        assertThat(unborn.status()).as(unborn.output()).isZero();
        assertThat(Files.readString(source)).contains("int value = 1;");
        commit("baseline");
        Files.writeString(source, unformatted);

        ProcessResult clean = cli("repair", "--changed=head", "--full-on=never", "--max-line-length=120");

        assertThat(clean.status()).as(clean.output()).isZero();
        assertThat(Files.readString(source)).isEqualTo(unformatted);
        assertThat(clean.output()).contains("0 repaired");
    }

    @Test
    void refusesAnUnmergedIndexEntryAndPreservesBothSourceAndIndex() throws Exception {
        initializeGit();
        Path source = workingTree.resolve("Example.java");
        String base = "class Example {\n    int value=1;\n}\n";
        Files.writeString(source, base);
        assertThat(git("add", "--", "Example.java").status()).isZero();
        commit("base");
        assertThat(git("branch", "coverage-other").status()).isZero();
        String current = base.replace("=1", "=2");
        Files.writeString(source, current);
        assertThat(git("add", "--", "Example.java").status()).isZero();
        commit("current");
        assertThat(git("checkout", "--quiet", "coverage-other").status()).isZero();
        Files.writeString(source, base.replace("=1", "=3"));
        assertThat(git("add", "--", "Example.java").status()).isZero();
        commit("other");
        assertThat(git("merge", "--no-edit", "@{-1}").status()).isEqualTo(1);
        ProcessResult before = git("ls-files", "--unmerged");
        assertThat(before.output()).contains("Example.java");
        Files.writeString(source, current);

        ProcessResult refused = cli("repair", "--changed=index", "--full-on=never", "Example.java");

        assertThat(refused.status()).as(refused.output()).isEqualTo(2);
        assertThat(refused.output()).contains("The Git index has unresolved entries", "Example.java");
        assertThat(Files.readString(source)).isEqualTo(current);
        assertThat(git("ls-files", "--unmerged")).isEqualTo(before);
    }

    @ParameterizedTest
    @ValueSource(strings = { "DefaultSwitch.java", "TryResources.java" })
    void repairsJava17CompilerBoundaryCases(String filename) throws Exception {
        Path samples = Path.of(System.getProperty("humanizer.runtimeSamples"));
        Path input = samples.resolve("input/java17-javac-boundaries").resolve(filename);
        Path expected = samples.resolve("expected/java17-javac-boundaries").resolve(filename);
        Path workingSource = Files.copy(input, workingTree.resolve(filename));

        final String rules = "--rules=whitespace-required,statement-per-line";
        ProcessResult repair = cli("repair", "--source-level=17", rules, filename);
        assertThat(repair.status()).as(repair.output()).isZero();
        assertThat(workingSource).hasSameBinaryContentAs(expected);

        ProcessResult check = cli("check", "--source-level=17", rules, filename);
        assertThat(check.status()).as(check.output()).isZero();
    }

    @Test
    void returnsProcessStatusForDiagnosticsAndUsageErrors() throws Exception {
        Files.writeString(workingTree.resolve("Broken.java"), "class Broken {\n");
        ProcessResult broken = cli("check", "Broken.java");
        assertThat(broken.status()).isEqualTo(3);
        assertThat(broken.output()).contains("Broken.java:1: error:", "1 not read");

        ProcessResult usage = cli("repair", "--changed=head");
        assertThat(usage.status()).isEqualTo(2);
        assertThat(usage.output()).contains("Git changed-line selection requires a worktree");
        assertThat(cli("version").output()).contains("2pih4j " + System.getProperty("humanizer.cliVersion"));
    }

    @Test
    void initializesSettingsAndInstallsGuidanceForTheSelectedJavaRules() throws Exception {
        ProcessResult initialized = cli("init");
        assertThat(initialized.status()).as(initialized.output()).isZero();
        Path config = workingTree.resolve("config/humanizer.yml");
        assertThat(Files.readString(config)).contains("max-line-length");

        String settings = """
            indent: tab
            source-level: 17
            check-overloads: off
            return-parentheses: off
            assignment-parentheses: off
            javadoc-tags: off
            """;
        Files.writeString(config, settings);
        Files.writeString(workingTree.resolve("T.java"), "class T {\n    int value=1;\n}\n");
        ProcessResult initializedAgain = cli("init");
        assertThat(initializedAgain.status()).as(initializedAgain.output()).isZero();
        assertThat(initializedAgain.output()).contains("using the existing settings file");
        assertThat(Files.readString(config)).isEqualTo(settings);

        ProcessResult installed = cli("skill", "T.java");
        assertThat(installed.status()).as(installed.output()).isZero();
        Path skill = workingTree.resolve(".agents/skills/humanizer-java/SKILL.md");
        String guidance = Files.readString(skill);

        assertThat(guidance).contains("Use one tab per indentation level", "source-level: 17", "max-line-length: auto")
        .doesNotContain(
            "- `javadoc-tags`", "- `overloads-together`", "- `return-parentheses`", "- `assignment-parentheses`"
        );

        assertThat(Files.readString(workingTree.resolve("AGENTS.md"))).contains(
            ".agents/skills/humanizer-java/SKILL.md"
        );

        ProcessResult empty = cli("skill", "--rules=javadoc-tags", "T.java");
        assertThat(empty.status()).as(empty.output()).isZero();
        assertThat(Files.readString(skill)).contains("The configured rule selection is empty.");
        assertThat(Files.readString(workingTree.resolve("T.java"))).contains("int value=1;");
    }

    @Test
    void stopsWhenTheRuntimeProvidesNoGitObjectHashAndLeavesTheWorktreeAlone() throws Exception {
        Assumptions.assumeTrue(
            System.getProperty("humanizer.cliExecutable") == null,
            "A native executable fixes its security providers when it is built"
        );
        initializeGit();
        Path source = workingTree.resolve("Example.java");
        String unformatted = "class Example {\n    int value=1;\n}\n";
        Files.writeString(source, unformatted);
        assertThat(git("add", "--", "Example.java").status()).isZero();
        commit("baseline");
        ProcessResult index = git("ls-files", "--stage");
        Path security = Files.writeString(workingTree.resolve("providers.security"), withoutSha1Providers());

        ProcessResult refused = cli(
            List.of("-Djava.security.properties=" + security),
            "repair",
            "--changed=head",
            "--full-on=never",
            "--max-line-length=120"
        );

        assertThat(refused.status()).as(refused.output()).isNotZero();
        assertThat(refused.output()).contains(
            "java.lang.IllegalStateException", "java.security.NoSuchAlgorithmException", "SHA-1"
        );
        assertThat(Files.readString(source)).isEqualTo(unformatted);
        assertThat(git("ls-files", "--stage")).isEqualTo(index);
    }

    /**
     * Security properties for the same runtime that replace each configured provider of SHA-1 digests with an absent
     * provider, so that the command's JVM has none. The configured list differs between JDK distributions.
     *
     * @return the properties, one replaced provider position per line
     */
    private static String withoutSha1Providers() {
        StringBuilder properties = new StringBuilder();
        for (int position = 1; Security.getProperty("security.provider." + position) != null; position++) {
            String name = Security.getProperty("security.provider." + position).strip().split("\\s+")[0];
            for (Provider provider : Security.getProviders()) {
                boolean named = provider.getName().equals(name) || provider.getClass().getName().equals(name);
                if (named && provider.getService("MessageDigest", "SHA-1") != null) {
                    properties.append("security.provider.").append(position).append("=HumanizerTestWithoutSha1\n");
                }
            }
        }
        assertThat(properties).as("the configured SHA-1 providers").isNotEmpty();
        return properties.toString();
    }

    private void initializeGit() throws IOException, InterruptedException {
        try {
            assertThat(git("--version").status()).isZero();
        } catch (IOException unavailable) {
            Assumptions.abort("Git executable unavailable: " + unavailable.getMessage());
        }
        ProcessResult initialized = git("init", "--quiet");
        assertThat(initialized.status()).as(initialized.output()).isZero();
        assertThat(git("config", "user.name", "Humanizer Test").status()).isZero();
        assertThat(git("config", "user.email", "humanizer@example.invalid").status()).isZero();
        assertThat(git("config", "core.autocrlf", "false").status()).isZero();
    }

    private void commit(String message) throws IOException, InterruptedException {
        ProcessResult result = git("commit", "--no-gpg-sign", "-m", message);
        assertThat(result.status()).as(result.output()).isZero();
    }

    private ProcessResult cli(String... arguments) throws IOException, InterruptedException {
        return cli(List.of(), arguments);
    }

    /**
     * Runs the packaged command: the native executable when {@code humanizer.cliExecutable} names one, and otherwise
     * the runnable jar on this JVM with assertions and the coverage agent.
     *
     * @param options system properties for the command, such as {@code -Dname=value}
     * @param arguments the command's arguments
     *
     * @return the exit status and the combined output
     *
     * @throws IOException when the command cannot be started or its output read
     * @throws InterruptedException when the wait for the command is interrupted
     */
    private ProcessResult cli(List<String> options, String... arguments) throws IOException, InterruptedException {
        List<String> command = new ArrayList<>();
        String executable = System.getProperty("humanizer.cliExecutable");
        if (executable != null) {
            command.add(executable);
            command.addAll(options);
        } else {
            Path launcher = Path.of(System.getProperty("java.home"), "bin", "java");
            command.addAll(List.of(launcher.toString(), "-ea", System.getProperty("humanizer.cliProcessAgent")));
            command.addAll(options);
            command.addAll(List.of("-jar", System.getProperty("humanizer.cliJar")));
        }
        command.addAll(List.of(arguments));
        return run(command);
    }

    private ProcessResult git(String... arguments) throws IOException, InterruptedException {
        List<String> command = new ArrayList<>(List.of("git"));
        command.addAll(List.of(arguments));
        return run(command);
    }

    private ProcessResult run(List<String> command) throws IOException, InterruptedException {
        Process process = new ProcessBuilder(command).directory(workingTree.toFile()).redirectErrorStream(true).start();
        try (var output = process.getInputStream()) {
            String text = new String(output.readAllBytes(), StandardCharsets.UTF_8);
            return new ProcessResult(process.waitFor(), text);
        } finally {
            process.destroy();
        }
    }

    private record ProcessResult(int status, String output) {
    }
}
