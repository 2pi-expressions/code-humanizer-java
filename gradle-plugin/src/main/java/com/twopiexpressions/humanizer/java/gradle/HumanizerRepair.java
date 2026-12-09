// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.gradle;

import java.io.File;
import java.util.Properties;
import org.gradle.api.file.DirectoryProperty;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.Input;
import org.gradle.api.tasks.Optional;
import org.gradle.api.tasks.OutputDirectory;
import org.gradle.api.tasks.options.Option;
import org.gradle.work.DisableCachingByDefault;

/**
 * Repairs the sources in place: what repair can fix is fixed, and what is left is reported, with why each rule exists
 * and what to do, in {@code build/reports/humanizer/repair.txt}. It does not fail for findings left, since those need a
 * person; {@code humanizerCheck} reports them again. Files that javac cannot read are left unchanged.
 */
@DisableCachingByDefault(because = "It rewrites its own inputs, the sources")
public abstract class HumanizerRepair extends HumanizerTask {

    /**
     * Whether to normalize operator spacing and reflow eligible strings during repair.
     */
    @Input
    @Optional
    @Option(
        option = "reformat",
        description = (
            "Apply repairs, normalize operator spacing, and reflow eligible strings."
        )
    )
    public abstract Property<Boolean> getReformat();

    /**
     * When set, writes copies of the selected sources here.
     */
    @Optional
    @OutputDirectory
    public abstract DirectoryProperty getOutputDirectory();

    /**
     * Selects the destination for a repair preview.
     *
     * @param path the preview directory, relative to the Java project
     */
    @Option(option = "out", description = "Preview repairs in a separate directory.")
    public void outputDirectoryOption(String path) {
        getOutputDirectory().set(getProjectLocation().get().dir(path));
    }

    @Override
    protected void configureRepairOutput(HumanizerWork.Parameters parameters) {
        parameters.getOutputDirectory().set(getOutputDirectory());
    }

    @Override
    protected String mode() {
        return getReformat().getOrElse(false) ? "FORMAT" : "REPAIR";
    }

    @Override
    protected void finish(Properties summary, File report) {
        if (
            getReportFormat().get().equals("json") || count(summary, "findings") > 0 || count(
                summary, "declined"
            ) + count(
                summary, "failed"
            ) > 0
        ) {
            print(report);
        } else {
            getLogger().lifecycle(summary.getProperty("line"));
        }
    }
}
