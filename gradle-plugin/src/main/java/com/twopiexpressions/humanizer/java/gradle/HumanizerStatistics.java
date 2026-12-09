// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.gradle;

import com.twopiexpressions.humanizer.java.engine.CodeStatistics;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import org.gradle.api.file.RegularFileProperty;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.Internal;
import org.gradle.api.tasks.TaskAction;
import org.gradle.api.tasks.options.Option;
import org.gradle.work.DisableCachingByDefault;

/**
 * Reports source widths with the module's effective check settings.
 */
@DisableCachingByDefault(because = "Prints statistics on every invocation")
public abstract class HumanizerStatistics extends HumanizerInspection {

    /**
     * Destination of the module's statistics report.
     */
    @Internal
    public abstract RegularFileProperty getReport();

    /**
     * Presentation of the report written to the console and file.
     */
    @Internal
    public abstract Property<CodeStatistics.Format> getReportFormat();

    /**
     * Selects the presentation of the statistics report.
     *
     * @param format the requested presentation
     */
    @Option(option = "format", description = "Statistics report format (text or markdown).")
    public void reportFormatOption(CodeStatistics.Format format) {
        getReportFormat().set(format);
    }

    /**
     * Measures the module or aggregates its Java subprojects through task dependencies.
     */
    @TaskAction
    public void measure() {
        if (!getJavaLauncher().isPresent()) {
            return;
        }
        var report = getReport().get();
        inspect("STATISTICS", report, getReportFormat().get());
        try {
            getLogger().lifecycle(Files.readString(report.getAsFile().toPath()).stripTrailing());
        } catch (IOException error) {
            // Defensive path: The worker has just written this report. A report removed or made unreadable before it
            // is printed fails the task as an I/O error.
            throw new UncheckedIOException(error);
        }
    }
}
