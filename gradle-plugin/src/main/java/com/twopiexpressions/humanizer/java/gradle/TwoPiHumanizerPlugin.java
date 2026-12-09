// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.gradle;

import com.twopiexpressions.humanizer.java.cli.ConfigFile;
import com.twopiexpressions.humanizer.java.engine.CodeStatistics;
import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalInt;
import org.apache.tools.ant.types.selectors.SelectorUtils;
import org.gradle.api.Plugin;
import org.gradle.api.Project;
import org.gradle.api.file.Directory;
import org.gradle.api.file.FileTree;
import org.gradle.api.file.RegularFile;
import org.gradle.api.plugins.JavaPluginExtension;
import org.gradle.api.provider.Provider;
import org.gradle.api.tasks.SourceSet;
import org.gradle.api.tasks.SourceSetContainer;
import org.gradle.api.tasks.TaskProvider;
import org.gradle.api.tasks.compile.JavaCompile;
import org.gradle.jvm.toolchain.JavaLanguageVersion;
import org.gradle.jvm.toolchain.JavaLauncher;
import org.gradle.jvm.toolchain.JavaToolchainService;

/**
 * The Gradle plugin {@code com.2pi-expressions.humanizer.java}: it checks and repairs the Java sources of a project
 * with the rules of the 2pi Code Humanizer, as the formatting contract defines them.
 *
 * <p>With the {@code java} plugin applied, it adds:
 * <ul>
 *   <li>{@code humanizerCheck}, which reports what does not follow the rules and fails the build if anything does; the
 *   {@code check} task depends on it;</li>
 *   <li>{@code humanizerRepair}, which repairs the sources in place and reports what is left;</li>
 *   <li>{@code humanizerSkill}, which installs or updates project agent guidance.</li>
 * </ul>
 * Both cover the Java sources of every source set in one run, so that the automatic maximum line length is chosen from
 * the whole project, and both are configured by the {@code humanizer} extension.
 */
public class TwoPiHumanizerPlugin implements Plugin<Project> {

    /**
     * The JDK version that reads every source level the engine knows, used when the JVM running Gradle is older.
     */
    private static final int DEFAULT_JDK = 25;

    /**
     * Creates the plugin; Gradle calls this.
     */
    public TwoPiHumanizerPlugin() {
        // Nothing to set up before apply.
    }

    @Override
    public void apply(Project project) {
        TwoPiHumanizerExtension extension = project.getExtensions().create("humanizer", TwoPiHumanizerExtension.class);
        extension.getConfigFile().convention(defaultConfigFile(project));
        extension.getIgnoreFailures().convention(false);
        Provider<List<String>> absent = project.provider(() -> null);
        extension.getRules().convention(absent);
        extension.getSkipRules().convention(absent);
        extension.getIncludeGenerated().convention(false);
        if (project == project.getRootProject()) {
            registerInfo(
                project, extension, "humanizerInit", "init", "Creates the shared settings template if absent."
            );
            registerInfo(project, extension, "humanizerRules", "rules", "Lists rules and their explanations.");
            registerInfo(project, extension, "humanizerSettings", "settings", "Lists accepted settings and values.");
            registerInfo(project, extension, "humanizerHelp", "help", "Lists 2pi Code Humanizer commands and options.");
            registerInfo(project, extension, "humanizerVersion", "version", "Prints the 2pi Code Humanizer version.");
        }
        TaskProvider<HumanizerStatistics> statistics = project.getTasks().register(
            "humanizerStatistics",
            HumanizerStatistics.class,
            task -> {
                task.setDescription("Reports physical and enforced line widths for Java projects.");
                task.setGroup("formatting");
                if (project == project.getRootProject()) {
                    task.dependsOn(project.provider(
                        () -> project.getPluginManager().hasPlugin("java") ? List.of()
                        : project.getSubprojects().stream().filter(
                            child -> child.getPluginManager().hasPlugin("java")
                            && child.getPluginManager().hasPlugin("com.2pi-expressions.humanizer.java")
                        )
                        .map(child -> child.getPath() + ":humanizerStatistics").toList()
                    ));
                }
            }
        );
        project.getPluginManager().withPlugin("java", plugin -> configure(project, extension, statistics));
    }

    /**
     * Configures the extension's defaults and registers the tasks, once the {@code java} plugin is applied.
     *
     * @param project the project
     * @param extension the {@code humanizer} extension
     * @param statistics the registered statistics task
     */
    private static void configure(
        Project project, TwoPiHumanizerExtension extension, TaskProvider<HumanizerStatistics> statistics
    ) {
        Provider<Integer> inferredSource = inferredSourceLevel(project);
        extension.getJavaLauncher().convention(javaLauncher(project, extension, inferredSource));
        String taskPrefix = project.getPath().equals(":") ? ":" : project.getPath() + ":";
        SourceSetContainer sourceSets = project.getExtensions().getByType(SourceSetContainer.class);
        extension.getSources().from(
            project.provider(() -> sourceTrees(project, sourceSets, extension.getIncludeGenerated().get()))
        );
        Provider<FileTree> sources = selectedSources(project, extension);
        // Respect generators already in the graph when their output is explicitly included.
        var generators = project.provider(
            () -> extension.getIncludeGenerated().get()
            ? sourceSets.stream().map(sourceSet -> sourceSet.getJava().getBuildDependencies()).toList() : List.of()
        );
        TaskProvider<HumanizerCheck> check = project.getTasks().register(
            "humanizerCheck",
            HumanizerCheck.class,
            task -> {
                task.setDescription("Checks the Java sources with the rules of the 2pi Code Humanizer.");
                task.setGroup("verification");
                configureTask(project, extension, sources, inferredSource, taskPrefix, task);
                task.mustRunAfter(generators);
                task.getIgnoreFailures().convention(extension.getIgnoreFailures());
                task.accountForComparisonInputs();
            }
        );
        TaskProvider<HumanizerRepair> repair = project.getTasks().register(
            "humanizerRepair",
            HumanizerRepair.class,
            task -> {
                task.setDescription("Repairs Java sources in place or writes a preview to a separate directory.");
                task.setGroup("formatting");
                configureTask(project, extension, sources, inferredSource, taskPrefix, task);
                task.mustRunAfter(generators);
                task.getOutputs().upToDateWhen(unused -> false);
            }
        );
        project.getTasks().register(
            "humanizerSkill",
            HumanizerSkill.class,
            task -> {
                task.setDescription(
                    "Installs or updates the 2pi Code Humanizer skill and repository agent instructions."
                );
                task.setGroup("formatting");
                configureInspection(project, check, taskPrefix, task);
                task.mustRunAfter(repair, generators);
            }
        );
        statistics.configure(task -> {
            configureInspection(project, check, taskPrefix, task);
            task.mustRunAfter(repair, generators);
            configureStatisticsReport(project, task);
        });
        check.configure(task -> task.mustRunAfter(repair));
        project.getTasks().named("check").configure(task -> task.dependsOn(check));
    }

    /**
     * The source level that the project's Java toolchain or, without one, its source compatibility declares.
     *
     * @param project the project
     *
     * @return the source level, read when a task needs it
     */
    private static Provider<Integer> inferredSourceLevel(Project project) {
        JavaPluginExtension java = project.getExtensions().getByType(JavaPluginExtension.class);
        SourceSetContainer sourceSets = project.getExtensions().getByType(SourceSetContainer.class);
        return project.provider(() -> {
            int declared = (
                java.getToolchain().getLanguageVersion().isPresent()
                ? java.getToolchain().getLanguageVersion().get().asInt()
                : Integer.parseInt(java.getSourceCompatibility().getMajorVersion())
            );
            // A compile task's --release narrows the language below the toolchain's or the project's level. A repair
            // must not use syntax that any of the source sets' compilers rejects, so the lowest level wins. Reading
            // only the release keeps the toolchain unresolved when no task narrows it.
            OptionalInt lowestRelease = (
                sourceSets.stream()
                .map(sourceSet -> project.getTasks().findByName(sourceSet.getCompileJavaTaskName()))
                .filter(JavaCompile.class::isInstance)
                .map(task -> ((JavaCompile) task).getOptions().getRelease())
                .filter(Provider::isPresent)
                .mapToInt(Provider::get)
                .min()
            );
            return lowestRelease.isPresent() ? Math.min(declared, lowestRelease.getAsInt()) : declared;
        });
    }

    /**
     * The JDK that runs the Humanizer: Gradle's own when it is new enough for both the Humanizer and the source
     * level, since javac reads source levels only up to its own version, and otherwise a toolchain of that version.
     *
     * @param project the project
     * @param extension the {@code humanizer} extension, whose source level wins over the inferred one
     * @param inferredSource the source level the project declares
     *
     * @return the launcher
     */
    private static Provider<JavaLauncher> javaLauncher(
        Project project, TwoPiHumanizerExtension extension, Provider<Integer> inferredSource
    ) {
        JavaToolchainService toolchains = project.getExtensions().getByType(JavaToolchainService.class);
        return extension.getSourceLevel().orElse(inferredSource).flatMap(level -> {
            int current = Runtime.version().feature();
            if (current >= Math.max(DEFAULT_JDK, level)) {
                return toolchains.launcherFor(spec -> {
                    // The current JVM meets the source requirement, so use Gradle's default toolchain selection.
                });
            }
            return toolchains.launcherFor(
                spec -> spec.getLanguageVersion().set(JavaLanguageVersion.of(Math.max(DEFAULT_JDK, level)))
            );
        });
    }

    /**
     * The Java files the tasks process: those of the extension's sources, without generated files under the build
     * directory unless the extension includes them, and without files that match an exclusion pattern.
     *
     * @param project the project
     * @param extension the {@code humanizer} extension
     *
     * @return the selected files, read when a task needs them
     */
    private static Provider<FileTree> selectedSources(Project project, TwoPiHumanizerExtension extension) {
        return project.provider(() -> {
            Path build = (
                project.getLayout().getBuildDirectory().get().getAsFile().toPath().toAbsolutePath().normalize()
            );
            Path base = project.getProjectDir().toPath().toAbsolutePath().normalize();
            boolean includeGenerated = extension.getIncludeGenerated().get();
            List<String> excludes = extension.getExcludes().get();
            return extension.getSources().getAsFileTree().matching(patterns -> {
                patterns.include("**/*.java");
                patterns.exclude(element -> {
                    Path file = element.getFile().toPath().toAbsolutePath().normalize();
                    if (!includeGenerated && file.startsWith(build)) {
                        return true;
                    }
                    // Defensive decision: A file-system root differs only on Windows, for a source on another drive
                    // than the project, which no relative pattern can name.
                    Path relativePath = base.getRoot().equals(file.getRoot()) ? base.relativize(file) : file;
                    String relative = relativePath.toString().replace(File.separatorChar, '/');
                    return excludes.stream().anyMatch(pattern -> SelectorUtils.matchPath(pattern, relative));
                });
            });
        });
    }

    /**
     * Writes the statistics report under {@code build/reports/humanizer}, as text unless Markdown is chosen.
     *
     * @param project the project
     * @param task the statistics task
     */
    private static void configureStatisticsReport(Project project, HumanizerStatistics task) {
        task.getReportFormat().convention(CodeStatistics.Format.TEXT);
        task.getReport().convention(
            project.getLayout().getBuildDirectory().file(task.getReportFormat().map(
                format -> "reports/humanizer/statistics."
                + (format == CodeStatistics.Format.MARKDOWN ? "md" : "txt")
            ))
        );
    }

    /**
     * Gives a task the sources of every source set and the extension's settings.
     *
     * @param project the project
     * @param extension the {@code humanizer} extension
     * @param sources the project's shared source selection
     * @param inferredSource the fallback source level
     * @param taskPrefix the project's qualified task path prefix
     * @param task the task
     */
    private static void configureTask(
        Project project,
        TwoPiHumanizerExtension extension,
        Provider<FileTree> sources,
        Provider<Integer> inferredSource,
        String taskPrefix,
        HumanizerTask task
    ) {
        task.source(sources);
        task.include("**/*.java");
        task.getProjectLocation().set(project.getLayout().getProjectDirectory());
        task.getReportFormat().convention("text");
        task.getBrief().convention(false);
        task.getConfigFile().convention(extension.getConfigFile());
        task.getProjectSettings().convention(project.provider(extension::overrides));
        task.getInferredSourceLevel().convention(inferredSource);
        Provider<List<String>> absent = project.provider(() -> null);
        task.getRules().convention(absent);
        task.getSkipRules().convention(absent);
        task.getJavaLauncher().convention(extension.getJavaLauncher());
        task.getRootDirectory().convention(project.getRootProject().getLayout().getProjectDirectory());
        task.getRepairTaskPath().convention(taskPrefix + "humanizerRepair");
        task.getReportDirectory().convention(project.getLayout().getBuildDirectory().dir("reports/humanizer"));
    }

    private static void registerInfo(
        Project project, TwoPiHumanizerExtension extension, String name, String command, String description
    ) {
        project.getTasks().register(
            name,
            HumanizerInfo.class,
            task -> {
                task.setGroup("formatting");
                task.setDescription(description);
                task.getCommand().set(command);
                task.getProjectLocation().set(project.getLayout().getProjectDirectory());
                task.getConfigFile().convention(extension.getConfigFile());
            }
        );
    }

    private static void configureInspection(
        Project project, TaskProvider<HumanizerCheck> check, String prefix, HumanizerInspection task
    ) {
        task.getProjectDirectory().set(project.getLayout().getProjectDirectory());
        task.getRootDirectory().set(project.getRootProject().getLayout().getProjectDirectory());
        // Inspect the check's configuration without executing it.
        task.getConfigFile().set(
            project.getLayout().file(project.provider(() -> check.get().getConfigFile().getAsFile().getOrNull()))
        );
        task.getOverrides().set(project.provider(() -> check.get().overrides()));
        task.getSourceLevel().set(project.provider(() -> check.get().getInferredSourceLevel().get()));
        task.getFiles().from(project.provider(() -> check.get().getSource()));
        task.getJavaLauncher().set(project.provider(() -> check.get().getJavaLauncher().get()));
        task.getTaskPrefix().set(prefix);
    }

    private static List<FileTree> sourceTrees(
        Project project, SourceSetContainer sourceSets, boolean includeGenerated
    ) {
        Path build = project.getLayout().getBuildDirectory().get().getAsFile().toPath().toAbsolutePath().normalize();
        List<FileTree> trees = new ArrayList<>();
        for (SourceSet sourceSet : sourceSets) {
            var java = sourceSet.getJava();
            // Scan existing files without inheriting source-generating task dependencies.
            for (var directory : java.getSrcDirTrees()) {
                if (includeGenerated || !directory.getDir().toPath().toAbsolutePath().normalize().startsWith(build)) {
                    trees.add(
                        project.fileTree(directory.getDir()).matching(directory.getPatterns()).matching(
                            java.getFilter()
                        )
                    );
                }
            }
        }
        return trees;
    }

    /**
     * The first default settings file in the project's directory, then in the root project's.
     *
     * @param project the project
     */
    private static Provider<RegularFile> defaultConfigFile(Project project) {
        Directory current = project.getLayout().getProjectDirectory();
        Path root = project.getRootDir().toPath();
        return project.provider(() -> {
            Path found = ConfigFile.find(current.getAsFile().toPath());
            if (found == null && !current.getAsFile().toPath().equals(root)) {
                found = ConfigFile.find(root);
            }
            return found == null ? null : current.file(found.toAbsolutePath().toString());
        });
    }
}
