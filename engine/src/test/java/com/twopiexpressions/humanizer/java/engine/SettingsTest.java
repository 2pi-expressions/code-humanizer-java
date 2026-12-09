// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.engine;

import static java.util.Map.entry;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class SettingsTest {

    @Test
    void rejectsMalformedSelectorsThroughTheConfigurationBuilder() {
        Configuration.Builder builder = Configuration.defaults().toBuilder();
        builder.keyValueMethods(List.of("context.merge"));

        assertThatThrownBy(() -> builder.keyValueMethods(List.of("context.merge", "context..collect")))
        .isInstanceOf(IllegalArgumentException.class).hasMessageEndingWith("context..collect");

        assertThat(builder.build().keyValueMethods()).containsExactly("context.merge");
    }

    @Test
    void everySettingRoundTripsAndChangesConfigurationIdentity() {
        Configuration defaults = Configuration.defaults();
        Map<String, String> original = Settings.values(defaults);
        Map<String, String> alternatives = Map.ofEntries(
            entry("indent", "tab"),
            entry("continuation", "2"),
            entry("max-line-length", "100"),
            entry("body-brace-own-line", "allowed"),
            entry("initializer-brace-own-line", "allowed"),
            entry("unfittable", "improve"),
            entry("string-literal-reflow", "on"),
            entry("string-literal-text-blocks", "on"),
            entry("comment-reflow", "off"),
            entry("numeric-alignment", "off"),
            entry("key-value-alignment", "preferred"),
            entry("key-value-methods", "Example.create"),
            entry("trailing-commas", "forbidden"),
            entry("assignment-parentheses", "off"),
            entry("return-parentheses", "off"),
            entry("tab-width", "8"),
            entry("blank-lines", "empty"),
            entry("space-in-initializer-braces", "any"),
            entry("space-in-block-braces", "any"),
            entry("space-in-expression-parentheses", "any"),
            entry("space-in-declaration-parentheses", "any"),
            entry("space-in-annotation-parentheses", "any"),
            entry("space-in-cast-parentheses", "any"),
            entry("space-in-angle-brackets", "any"),
            entry("space-in-index-brackets", "any"),
            entry("space-after-cast", "any"),
            entry("split-declarations", "on"),
            entry("mixed-array-declarations", "allowed"),
            entry("empty-method-bodies", "commented"),
            entry("empty-constructor-bodies", "commented"),
            entry("final-newline", "forced"),
            entry("max-blank-lines", "2"),
            entry("javadoc-tags", "off"),
            entry("check-overloads", "off"),
            entry("reorder-overloads", "on"),
            entry("javadoc-block-tag-layout", "expanded"),
            entry("javadoc-form", "markdown")
        );

        assertThat(alternatives.keySet()).containsExactlyInAnyOrderElementsOf(original.keySet());
        assertThat(Settings.configuration(original)).isEqualTo(defaults).hasSameHashCodeAs(defaults);
        assertThat(defaults).isNotEqualTo(original);
        for (var setting : alternatives.entrySet()) {
            Configuration changed = Settings.configuration(Map.of(setting.getKey(), setting.getValue()));
            Map<String, String> rendered = Settings.values(changed);

            assertThat(rendered).containsEntry(setting.getKey(), setting.getValue());
            assertThat(changed).as(setting.getKey()).isNotEqualTo(defaults);
            assertThat(Settings.configuration(rendered)).isEqualTo(changed).hasSameHashCodeAs(changed);
        }
    }

    @Test
    void preservesAutomaticStringReflowInConfigurationCopies() {
        Configuration auto = Settings.configuration(Map.of("string-literal-reflow", "auto"));
        var on = auto.toBuilder().stringLiteralReflow(true).build();
        var off = auto.toBuilder().stringLiteralReflow(false).build();

        assertThat(auto.stringLiteralReflow()).isTrue();
        assertThat(auto.stringLiteralReflowMode()).isEqualTo(Configuration.LiteralReflow.AUTO);
        assertThat(Settings.values(auto.resolved(94))).containsEntry("string-literal-reflow", "auto");
        assertThat(Settings.configuration(Settings.values(auto))).isEqualTo(auto).hasSameHashCodeAs(auto);
        assertThat(auto).isNotEqualTo(on).isNotEqualTo(off);
        assertThat(on.stringLiteralReflowMode()).isEqualTo(Configuration.LiteralReflow.ON);
        assertThat(off.stringLiteralReflowMode()).isEqualTo(Configuration.LiteralReflow.OFF);
        for (String enabled : List.of("on", "true", "yes")) {
            assertThat(Settings.configuration(Map.of("string-literal-reflow", enabled))).isEqualTo(on);
        }
        for (String disabled : List.of("off", "false", "no")) {
            assertThat(Settings.configuration(Map.of("string-literal-reflow", disabled))).isEqualTo(off);
        }
        assertThatThrownBy(() -> Settings.configuration(Map.of("string-literal-reflow", "probably")))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContainingAll("string-literal-reflow", "on, off, or auto");
    }

    @Test
    void resolvesAutomaticLimitsAndPreservesExplicitLimits() {
        Configuration automatic = Configuration.defaults();
        Configuration explicit = Settings.configuration(Map.of("max-line-length", "120"));

        assertThat(automatic.resolved(120)).isEqualTo(explicit);
        assertThat(explicit.resolved(80)).isSameAs(explicit);
        assertThat(automatic.maxLineLengthSetting()).isZero();
        assertThat(explicit.maxLineLengthSetting()).isEqualTo(120);
        assertThat(automatic.toString()).contains("maxLineLength=automatic");
        assertThat(explicit.toString()).contains("maxLineLength=120");
        assertThatThrownBy(automatic::maxLineLength).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void attributesBadValuesAndUnknownNamesToTheirSettings() {
        assertThatThrownBy(() -> Settings.configuration(Map.of("assignment-parentheses", "perhaps")))
        .isInstanceOf(IllegalArgumentException.class).hasMessageContainingAll("assignment-parentheses", "perhaps");

        assertThatThrownBy(() -> Settings.configuration(Map.of("indent", "wide")))
        .isInstanceOf(IllegalArgumentException.class).hasMessageContainingAll("indent", "wide");

        assertThatThrownBy(() -> Settings.configuration(Map.of("unknown-a", "1")))
        .isInstanceOf(IllegalArgumentException.class).hasMessageStartingWith("Unknown setting unknown-a;");

        assertThatThrownBy(() -> Settings.configuration(Map.of("unknown-a", "1", "unknown-b", "2")))
        .isInstanceOf(IllegalArgumentException.class).hasMessageContainingAll(
            "Unknown settings", "unknown-a", "unknown-b"
        );

        assertThatThrownBy(() -> Settings.configuration(Map.of("tab-width", "0")))
        .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("tab width positive");
    }

    @Test
    void rejectsLayoutSettingsThatCannotProduceAValidConfiguration() {
        for (var invalid : Map.of(
            "continuation", "3", "max-line-length", "-1", "max-blank-lines", "0"
        ).entrySet()) {
            assertThatThrownBy(() -> Settings.configuration(Map.of(invalid.getKey(), invalid.getValue())))
            .as(invalid.getKey()).isInstanceOf(IllegalArgumentException.class);
        }

        assertThatThrownBy(() -> Configuration.defaults().toBuilder().continuationUnits(-1).build())
        .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Continuation indentation");

        assertThatThrownBy(() -> Configuration.defaults().toBuilder().maxLineLength(-1).build())
        .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("maximum line length");

        assertThatThrownBy(() -> Configuration.defaults().toBuilder().maxBlankLines(0).build())
        .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("At least one blank line");
    }

    @Test
    void rendersValidIndentUnitsAndRejectsWidthsOutsideTheContract() {
        assertThat(Configuration.Indent.ofTab().text()).isEqualTo("\t");
        assertThat(Configuration.Indent.ofSpaces(1).text()).isEqualTo(" ");
        assertThat(Configuration.Indent.ofSpaces(8).text()).isEqualTo("        ");
        assertThatThrownBy(() -> new Configuration.Indent(true, 1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Configuration.Indent.ofSpaces(0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Configuration.Indent.ofSpaces(9)).isInstanceOf(IllegalArgumentException.class);
    }
}
