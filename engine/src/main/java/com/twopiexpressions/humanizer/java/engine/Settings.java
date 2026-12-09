// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.engine;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BiConsumer;

/**
 * Builds a {@link Configuration} from settings named as the formatting contract names them, such as
 * {@code max-line-length=120} or {@code indent=tab}. It is the one place where the names of
 * {@code docs/formatting-contract.md} meet the engine, so that the command line, a configuration file, and the Gradle
 * plugin accept exactly the same settings with the same values.
 *
 * <p>Option words are case-insensitive. Method selectors preserve Java's case sensitivity. An unknown name or
 * unsupported setting value is an error that names the setting and its accepted values. This prevents a typo
 * from silently leaving the default in force.
 */
public final class Settings {

    /**
     * Identifies the setting whose values must preserve Java name case.
     */
    private static final String KEY_VALUE_METHODS = "key-value-methods";

    /**
     * Every setting, by the contract's name, in the order of the contract's table, with the values it takes and how it
     * sets a builder.
     */
    private static final Map<String, Setting> SETTINGS = new LinkedHashMap<>();

    static {
        define(
            "indent",
            "a number of spaces, or tab",
            (builder, value) -> builder.indent(
                value.equals("tab")
                ? Configuration.Indent.ofTab() : Configuration.Indent.ofSpaces(number(value))
            )
        );
        define("continuation", "0, 1, or 2", (builder, value) -> builder.continuationUnits(number(value)));
        define(
            "max-line-length",
            "a number, or auto",
            (builder, value) -> builder.maxLineLength(
                value.equals("auto")
                ? Configuration.AUTOMATIC : number(value)
            )
        );
        define(
            "body-brace-own-line",
            "allowed or avoided",
            (builder, value) -> builder.bodyBraceOwnLine(choice(Configuration.OwnLine.class, value))
        );
        define(
            "initializer-brace-own-line",
            "allowed or avoided",
            (builder, value) -> builder.initializerBraceOwnLine(choice(Configuration.OwnLine.class, value))
        );
        define(
            "unfittable",
            "unchanged, improve, or extreme",
            (builder, value) -> builder.unfittable(choice(Configuration.Unfittable.class, value))
        );
        define(
            "string-literal-reflow",
            "on, off, or auto",
            (builder, value) -> {
                if (value.equals("auto")) {
                    builder.stringLiteralReflow(Configuration.LiteralReflow.AUTO);
                } else {
                    builder.stringLiteralReflow(onOff(value));
                }
            }
        );
        define(
            "string-literal-text-blocks", "on or off", (builder, value) -> builder.stringLiteralTextBlocks(onOff(value))
        );
        define(
            "comment-reflow",
            "off, auto, or on",
            (builder, value) -> builder.commentReflow(choice(Configuration.CommentReflow.class, value))
        );
        define("numeric-alignment", "on or off", (builder, value) -> builder.numericAlignment(onOff(value)));
        define(
            "key-value-alignment",
            "required or preferred",
            (builder, value) -> builder.keyValueAlignment(choice(Configuration.KeyValueAlignment.class, value))
        );
        define(
            KEY_VALUE_METHODS,
            "comma-separated Java method selectors or an empty value",
            (builder, value) -> builder.keyValueMethods(
                value.isEmpty() ? List.of() : Arrays.stream(value.split(",", -1)).map(String::trim).toList()
            )
        );
        define(
            "trailing-commas",
            "required, forbidden, or any",
            (builder, value) -> builder.trailingCommas(choice(Configuration.TrailingCommas.class, value))
        );
        define(
            "assignment-parentheses",
            "on or off (wrap an assigned value that spans lines in parentheses, default on)",
            (builder, value) -> builder.assignmentParentheses(onOff(value))
        );
        define(
            "return-parentheses",
            "on or off (wrap a return expression that spans lines in parentheses, default on)",
            (builder, value) -> builder.returnParentheses(onOff(value))
        );
        define("tab-width", "a number of columns", (builder, value) -> builder.tabWidth(number(value)));
        define(
            "blank-lines",
            "indented or empty",
            (builder, value) -> builder.blankLines(choice(Configuration.BlankLines.class, value))
        );
        for (Space space : Space.values()) {
            define(
                space.name,
                "required, forbidden, or any",
                (builder, value) -> {
                // The settings reader applies these choices together as one spacing configuration.
                }
            );
        }
        define("split-declarations", "on or off", (builder, value) -> builder.splitDeclarations(onOff(value)));
        define(
            "mixed-array-declarations",
            "allowed or forbidden",
            (builder, value) -> builder.mixedArrayDeclarations(
                choice(AllowedForbidden.class, value) == AllowedForbidden.ALLOWED
            )
        );
        define(
            "empty-method-bodies",
            "allowed or commented",
            (builder, value) -> builder.emptyMethodBodies(choice(Configuration.EmptyBody.class, value))
        );
        define(
            "empty-constructor-bodies",
            "allowed or commented",
            (builder, value) -> builder.emptyConstructorBodies(choice(Configuration.EmptyBody.class, value))
        );
        define(
            "final-newline",
            "forced, allowed, or prohibited",
            (builder, value) -> builder.finalNewline(choice(Configuration.FinalNewline.class, value))
        );
        define("max-blank-lines", "a number, at least 1", (builder, value) -> builder.maxBlankLines(number(value)));
        define(
            "javadoc-tags",
            "on or off (require tags in existing Javadoc, default on)",
            (builder, value) -> builder.javadocTags(onOff(value))
        );
        define(
            "check-overloads",
            "on or off (diagnose separated overloads and constructors, default on)",
            (builder, value) -> builder.checkOverloads(onOff(value))
        );
        define(
            "reorder-overloads",
            "on or off (allow repair to move declarations when check-overloads is on, default off)",
            (builder, value) -> builder.reorderOverloads(onOff(value))
        );
        define(
            "javadoc-block-tag-layout",
            "auto, compact, or expanded",
            (builder, value) -> builder.javadocBlockTagLayout(choice(Configuration.JavadocBlockTagLayout.class, value))
        );
        define(
            "javadoc-form",
            "kept, block, or markdown",
            (builder, value) -> builder.javadocForm(choice(Configuration.JavadocForm.class, value))
        );
    }

    /**
     * The configurable spaces, in the order of the components of {@link Configuration.Spaces}.
     */
    private enum Space {
        /**
         * Inside the braces of an array initializer.
         */
        INITIALIZER_BRACES("space-in-initializer-braces"),

        /**
         * Inside the braces of a body written on one line.
         */
        BLOCK_BRACES("space-in-block-braces"),

        /**
         * Inside parentheses that hold expressions.
         */
        EXPRESSION_PARENTHESES("space-in-expression-parentheses"),

        /**
         * Inside parentheses that hold declarations.
         */
        DECLARATION_PARENTHESES("space-in-declaration-parentheses"),

        /**
         * Inside the parentheses of an annotation's arguments.
         */
        ANNOTATION_PARENTHESES("space-in-annotation-parentheses"),

        /**
         * Inside the parentheses of a cast.
         */
        CAST_PARENTHESES("space-in-cast-parentheses"),

        /**
         * Inside angle brackets.
         */
        ANGLE_BRACKETS("space-in-angle-brackets"),

        /**
         * Inside the brackets of an index or a dimension.
         */
        INDEX_BRACKETS("space-in-index-brackets"),

        /**
         * After the closing parenthesis of a cast.
         */
        AFTER_CAST("space-after-cast");

        private final String name;

        /**
         * Creates a place.
         *
         * @param name the contract's name of its setting
         */
        Space(String name) {
            this.name = name;
        }
    }

    /**
     * The two values of a setting that allows or forbids something.
     */
    private enum AllowedForbidden {
        /**
         * It is allowed.
         */
        ALLOWED,

        /**
         * It is forbidden.
         */
        FORBIDDEN,
    }

    /**
     * How a setting is described and applied.
     *
     * @param values the values it takes, in words, for error messages and listings
     * @param apply how a value sets a builder
     */
    private record Setting(String values, BiConsumer<Configuration.Builder, String> apply) {
    }

    /**
     * Not instantiable: static members only.
     */
    private Settings() {
        // Static members only.
    }

    /**
     * The names of all settings, in the order of the contract's table, each with the values it takes.
     *
     * @return a map from each name to a description of its values
     */
    public static Map<String, String> names() {
        Map<String, String> names = new LinkedHashMap<>();
        SETTINGS.forEach((name, setting) -> names.put(name, setting.values()));
        return Collections.unmodifiableMap(names);
    }

    /**
     * The settings of a configuration, by the contract's names, each written as a settings file would write it. It is
     * the inverse of {@link #configuration(Map)}: reading these settings gives the same configuration back.
     *
     * @param config the configuration
     *
     * @return each setting's value, in the order of the contract's table
     */
    public static Map<String, String> values(Configuration config) {
        Map<String, String> values = new LinkedHashMap<>();
        values.put("indent", config.indent().tab() ? "tab" : Integer.toString(config.indent().spaces()));
        values.put("continuation", Integer.toString(config.continuationUnits()));
        values.put(
            "max-line-length", config.isAutomaticLineLength() ? "auto" : Integer.toString(config.maxLineLength())
        );
        values.put("body-brace-own-line", word(config.bodyBraceOwnLine()));
        values.put("initializer-brace-own-line", word(config.initializerBraceOwnLine()));
        values.put("unfittable", word(config.unfittable()));
        values.put("string-literal-reflow", word(config.stringLiteralReflowMode()));
        values.put("string-literal-text-blocks", config.stringLiteralTextBlocks() ? "on" : "off");
        values.put("comment-reflow", word(config.commentReflow()));
        values.put("numeric-alignment", config.numericAlignment() ? "on" : "off");
        values.put("key-value-alignment", word(config.keyValueAlignment()));
        values.put(KEY_VALUE_METHODS, String.join(",", config.keyValueMethods()));
        values.put("trailing-commas", word(config.trailingCommas()));
        values.put("assignment-parentheses", config.assignmentParentheses() ? "on" : "off");
        values.put("return-parentheses", config.returnParentheses() ? "on" : "off");
        values.put("tab-width", Integer.toString(config.tabWidth()));
        values.put("blank-lines", word(config.blankLines()));
        Configuration.Spacing[] spaces = spacings(config.spaces());
        for (Space space : Space.values()) {
            values.put(space.name, word(spaces[space.ordinal()]));
        }
        values.put("split-declarations", config.splitDeclarations() ? "on" : "off");
        values.put("mixed-array-declarations", config.mixedArrayDeclarations() ? "allowed" : "forbidden");
        values.put("empty-method-bodies", word(config.emptyMethodBodies()));
        values.put("empty-constructor-bodies", word(config.emptyConstructorBodies()));
        values.put("final-newline", word(config.finalNewline()));
        values.put("max-blank-lines", Integer.toString(config.maxBlankLines()));
        values.put("javadoc-tags", config.javadocTags() ? "on" : "off");
        values.put("check-overloads", config.checkOverloads() ? "on" : "off");
        values.put("reorder-overloads", config.reorderOverloads() ? "on" : "off");
        values.put("javadoc-block-tag-layout", word(config.javadocBlockTagLayout()));
        values.put("javadoc-form", word(config.javadocForm()));
        return values;
    }

    /**
     * An enum constant as a setting's word: lower case, with underscores as hyphens.
     *
     * @param constant the constant
     *
     * @return the word
     */
    private static String word(Enum<?> constant) {
        return constant.name().toLowerCase(Locale.ROOT).replace('_', '-');
    }

    /**
     * The configuration that the defaults and the given settings make. Later settings of the same name do not occur,
     * since the settings are a map; a caller that merges sources, such as a file and the command line, puts the one
     * that wins last.
     *
     * @param settings the settings by name; names and values are trimmed, and values are case-insensitive
     *
     * @return the configuration, whose maximum line length may still be {@link Configuration#AUTOMATIC}
     *
     * @throws IllegalArgumentException when a name is unknown or a value is not one the setting takes, naming both
     */
    public static Configuration configuration(Map<String, String> settings) {
        Configuration.Builder builder = Configuration.defaults().toBuilder();
        Configuration.Spacing[] spaces = spacings(Configuration.Spaces.defaults());
        List<String> unknown = new ArrayList<>();
        for (Map.Entry<String, String> entry : settings.entrySet()) {
            String name = entry.getKey().trim();
            final String rawValue = entry.getValue().trim();
            final String value = name.equals(KEY_VALUE_METHODS) ? rawValue : rawValue.toLowerCase(Locale.ROOT);
            Setting setting = SETTINGS.get(name);
            if (setting == null) {
                unknown.add(name);
                continue;
            }
            try {
                setting.apply().accept(builder, value);
                for (Space space : Space.values()) {
                    if (space.name.equals(name)) {
                        spaces[space.ordinal()] = choice(Configuration.Spacing.class, value);
                    }
                }
            } catch (IllegalArgumentException e) {
                throw new IllegalArgumentException(
                    "The setting '" + name + "' takes " + setting.values() + ", not '" + entry.getValue().trim() + "'",
                    e
                );
            }
        }
        if (!unknown.isEmpty()) {
            throw new IllegalArgumentException(
                "Unknown setting" + (unknown.size() == 1 ? " " : "s ") + String.join(", ", unknown)
                + "; the settings are " + String.join(", ", SETTINGS.keySet())
            );
        }
        builder.spaces(
            new Configuration.Spaces(
                spaces[0], spaces[1], spaces[2], spaces[3], spaces[4], spaces[5], spaces[6], spaces[7], spaces[8]
            )
        );
        try {
            return builder.build();
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("The settings do not make a valid configuration: " + e.getMessage(), e);
        }
    }

    /**
     * The spacing of each configurable place, in the order of {@link Space}, to change one by one.
     *
     * @param spaces the spaces
     *
     * @return their spacings
     */
    private static Configuration.Spacing[] spacings(Configuration.Spaces spaces) {
        return new Configuration.Spacing[] {
            spaces.initializerBraces(),
            spaces.blockBraces(),
            spaces.expressionParentheses(),
            spaces.declarationParentheses(),
            spaces.annotationParentheses(),
            spaces.castParentheses(),
            spaces.angleBrackets(),
            spaces.indexBrackets(),
            spaces.afterCast(),
        };
    }

    /**
     * Records a setting.
     *
     * @param name the contract's name
     * @param values the values it takes, in words
     * @param apply how a value sets a builder
     */
    private static void define(String name, String values, BiConsumer<Configuration.Builder, String> apply) {
        SETTINGS.put(name, new Setting(values, apply));
    }

    /**
     * A setting's number.
     *
     * @param value the value
     *
     * @return the number
     */
    private static int number(String value) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("not a number", e);
        }
    }

    /**
     * A setting's {@code on} or {@code off}, also written {@code true} or {@code false}, or {@code yes} or {@code no}.
     *
     * @param value the value
     *
     * @return whether it is on
     */
    private static boolean onOff(String value) {
        return switch (value) {
            case "on", "true", "yes" -> true;
            case "off", "false", "no" -> false;
            default -> throw new IllegalArgumentException("not on or off");
        };
    }

    /**
     * A setting's word as an enum constant: upper case, with hyphens as underscores.
     *
     * @param <E> the enum
     * @param type the enum
     * @param value the value
     *
     * @return the constant
     */
    private static <E extends Enum<E>> E choice(Class<E> type, String value) {
        return Enum.valueOf(type, value.toUpperCase(Locale.ROOT).replace('-', '_'));
    }
}
