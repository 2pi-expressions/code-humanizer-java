// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.gradle;

import org.gradle.api.tasks.TaskAction;
import org.gradle.work.DisableCachingByDefault;

/**
 * Installs a skill using the check's settings, even in a project without Java sources yet.
 */
@DisableCachingByDefault(because = "Updates managed blocks in repository instructions")
public abstract class HumanizerSkill extends HumanizerInspection {

    /**
     * Installs or updates generated guidance.
     */
    @TaskAction
    public void install() {
        inspect("SKILL", null);
    }
}
