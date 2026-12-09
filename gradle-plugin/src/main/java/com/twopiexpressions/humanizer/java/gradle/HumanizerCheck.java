// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.gradle;

import java.io.File;
import java.util.Properties;
import org.gradle.api.GradleException;
import org.gradle.api.file.RegularFile;
import org.gradle.api.provider.Property;
import org.gradle.api.provider.Provider;
import org.gradle.api.tasks.CacheableTask;
import org.gradle.api.tasks.Input;
import org.gradle.api.tasks.OutputFile;

/**
 * Checks the sources and fails the build when they do not follow the rules, unless failures are ignored. It changes no
 * source. Its report, {@code build/reports/humanizer/check.txt}, gives each finding with why the rule exists and what
 * to do; {@code check.json} gives the same for tools and agents. The plugin makes {@code check} depend on it.
 */
@CacheableTask
public abstract class HumanizerCheck extends HumanizerTask {

    /**
     * Enables caching when the declared input snapshot is sufficient.
     */
    void accountForComparisonInputs() {
        getOutputs().upToDateWhen(task -> !((HumanizerCheck) task).usesExternalBaseline());
        getOutputs().doNotCacheIf(
            "The comparison baseline is outside the declared source snapshot",
            task -> ((HumanizerCheck) task).usesExternalBaseline()
        );
    }

    /**
     * Whether findings are reported without failing the build.
     *
     * @return whether failures are ignored
     */
    @Input
    public abstract Property<Boolean> getIgnoreFailures();

    /**
     * The text report, for the build cache and up-to-date checks.
     *
     * @return the report
     */
    @OutputFile
    public Provider<RegularFile> getTextReport() {
        return getReportDirectory().file("check.txt");
    }

    /**
     * The JSON report.
     *
     * @return the report
     */
    @OutputFile
    public Provider<RegularFile> getJsonReport() {
        return getReportDirectory().file("check.json");
    }

    @Override
    protected String mode() {
        return "CHECK";
    }

    @Override
    protected void finish(Properties summary, File report) {
        int findings = count(summary, "findings");
        int notRead = count(summary, "declined") + count(summary, "failed");
        if (findings == 0 && notRead == 0) {
            if (getReportFormat().get().equals("json")) {
                print(report);
            } else {
                getLogger().info(summary.getProperty("line"));
            }
            return;
        }
        print(report);
        String message = (
            "2pi Code Humanizer: " + findings + (findings == 1 ? " finding" : " findings")
            + (
                notRead > 0 ? ", " + notRead + (notRead == 1 ? " file not read" : " files not read") : ""
            ) + ". " + count(
                summary, "repairable"
            )
            + " can be repaired with the humanizerRepair task. See " + report.toURI()
        );
        if (getIgnoreFailures().get()) {
            getLogger().warn(message);
        } else {
            throw new GradleException(message);
        }
    }
}
