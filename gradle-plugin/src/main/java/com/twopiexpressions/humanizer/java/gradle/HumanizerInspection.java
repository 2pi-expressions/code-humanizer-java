// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.gradle;

import com.twopiexpressions.humanizer.java.engine.CodeStatistics;
import javax.inject.Inject;
import org.gradle.api.DefaultTask;
import org.gradle.api.file.ConfigurableFileCollection;
import org.gradle.api.file.DirectoryProperty;
import org.gradle.api.file.RegularFileProperty;
import org.gradle.api.provider.MapProperty;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.Internal;
import org.gradle.jvm.toolchain.JavaLauncher;
import org.gradle.work.DisableCachingByDefault;
import org.gradle.workers.WorkerExecutor;

/**
 * Runs source inspection with the check's settings, even when no Java sources exist yet.
 */
@DisableCachingByDefault(because = "Each concrete task decides how to publish its result")
public abstract class HumanizerInspection extends DefaultTask {

    @Internal
    public abstract DirectoryProperty getProjectDirectory();

    @Internal
    public abstract DirectoryProperty getRootDirectory();

    @Internal
    public abstract RegularFileProperty getConfigFile();

    @Internal
    public abstract MapProperty<String, String> getOverrides();

    @Internal
    public abstract Property<Integer> getSourceLevel();

    @Internal
    public abstract ConfigurableFileCollection getFiles();

    @Internal
    public abstract Property<JavaLauncher> getJavaLauncher();

    @Internal
    public abstract Property<String> getTaskPrefix();

    @Inject
    protected abstract WorkerExecutor getWorkerExecutor();

    protected void inspect(String mode, org.gradle.api.file.RegularFile report) {
        inspect(mode, report, CodeStatistics.Format.TEXT);
    }

    protected void inspect(String mode, org.gradle.api.file.RegularFile report, CodeStatistics.Format format) {
        var queue = HumanizerTask.workerQueue(getWorkerExecutor(), getJavaLauncher().get());
        queue.submit(
            HumanizerWork.class,
            parameters -> {
                parameters.getMode().set(mode);
                parameters.getRoot().set(getRootDirectory());
                parameters.getProjectDirectory().set(getProjectDirectory());
                parameters.getConfigFile().set(getConfigFile());
                parameters.getSettings().set(getOverrides());
                parameters.getSourceLevel().set(getSourceLevel());
                parameters.getFiles().from(getFiles().getFiles());
                parameters.getTaskPrefix().set(getTaskPrefix());
                if (report != null) {
                    parameters.getTextReport().set(report);
                    parameters.getStatisticsFormat().set(format);
                }
            }
        );
        queue.await();
    }
}
