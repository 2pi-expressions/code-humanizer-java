// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.engine;

import java.util.List;
import java.util.Objects;
import javax.lang.model.SourceVersion;

/**
 * The options of the formatting contract's configuration section. Instances are immutable; {@link #toBuilder()} and the
 * {@code with} methods give changed copies.
 */
public final class Configuration {

    /**
     * The value of {@link #maxLineLengthSetting()} when the limit is chosen from code statistics.
     */
    public static final int AUTOMATIC = 0;

    /**
     * Whether an opening brace may begin a line.
     */
    public enum OwnLine {
        /**
         * It may: a brace on its own line is a wrapped end of line.
         */
        ALLOWED,

        /**
         * It ends the line of the code that introduces it wherever it can: not where a comment lies between them, and
         * not where it begins an element of a list, such as a row of a multidimensional array initializer.
         */
        AVOIDED,
    }

    /**
     * What repair does with a line over the maximum length that the candidate breaks cannot make fit.
     */
    public enum Unfittable {
        /**
         * Report the line and leave it as it is.
         */
        UNCHANGED,

        /**
         * Also apply the candidate breaks that shorten it, and still report it.
         */
        IMPROVE,

        /**
         * As {@link #IMPROVE}, with breaks before opening delimiters as further candidates.
         */
        EXTREME,
    }

    /**
     * Which constant string expressions may be reflowed to fit the line width.
     */
    public enum LiteralReflow {
        /**
         * Keep existing literal spellings.
         */
        OFF,

        /**
         * Reflow a supported expression when its decoded value looks like prose.
         */
        AUTO,

        /**
         * Reflow any supported expression that can be made to fit.
         */
        ON,
    }

    /**
     * Which comments line-length repair may rewrap at spaces between words.
     */
    public enum CommentReflow {
        /**
         * Keep every comment's lines as written.
         */
        OFF,

        /**
         * Rewrap documentation prose, and block and line comments that read as prose.
         */
        AUTO,

        /**
         * Also rewrap block and line comments that the automatic mode does not recognize as prose. Code, structure,
         * and directives are still kept.
         */
        ON,
    }

    /**
     * How a blank line is written.
     */
    public enum BlankLines {
        /**
         * Indented as a line of code in its place would be.
         */
        INDENTED,

        /**
         * Empty, with no indentation.
         */
        EMPTY,
    }

    /**
     * Whether a space is written at a place where the contract leaves the choice to the configuration.
     */
    public enum Spacing {
        /**
         * A space is written.
         */
        REQUIRED,

        /**
         * No space is written.
         */
        FORBIDDEN,

        /**
         * Either is accepted, and repair leaves it as it is.
         */
        ANY,
    }

    /**
     * Whether an empty method or constructor body is accepted as written, or needs a comment that says why.
     */
    public enum EmptyBody {
        /**
         * An empty body is accepted.
         */
        ALLOWED,

        /**
         * An empty body holds at least a comment.
         */
        COMMENTED,
    }

    /**
     * The form of documentation comments, kept as written or converted on demand.
     */
    public enum JavadocForm {
        /**
         * Each documentation comment keeps its form.
         */
        KEPT,

        /**
         * Documentation comments are written as <code>/** ... *&#47;</code> blocks with HTML.
         */
        BLOCK,

        /**
         * Documentation comments are written as {@code ///} lines with Markdown, which Java 23 and later read.
         */
        MARKDOWN,
    }

    /**
     * How to choose between compact and expanded prose block tags.
     */
    public enum JavadocBlockTagLayout {
        /**
         * Accepts either layout and expands wrapped or overlong tags.
         */
        AUTO,

        /**
         * Uses compact layout whenever every tag fits on one line.
         */
        COMPACT,

        /**
         * Puts each tag's prose below its signature.
         */
        EXPANDED,
    }

    /**
     * Whether a list that Java lets end with a comma, an array initializer or a list of enum constants, does.
     */
    public enum TrailingCommas {
        /**
         * A list that takes one, an array initializer or enum constants, ends with a comma when its closing marker
         * begins its line, so that an element added after the last one changes no line but its own.
         */
        REQUIRED,

        /**
         * No list ends with a comma.
         */
        FORBIDDEN,

        /**
         * A list may end with a comma or not.
         */
        ANY,
    }

    /**
     * Whether the values of a key-value list, such as the arguments of {@code Map.of}, must be aligned when each pair
     * is on a line of its own.
     */
    public enum KeyValueAlignment {
        /**
         * Each pair is on a line of its own with the values aligned when every such line fits; otherwise each key and
         * each value is on a line of its own.
         */
        REQUIRED,

        /**
         * As {@link #REQUIRED}, and when aligned pairs do not fit but pairs without alignment do, each pair is on a
         * line of its own without alignment.
         */
        PREFERRED,
    }

    /**
     * Whether a file ends with a line terminator.
     */
    public enum FinalNewline {
        /**
         * It must.
         */
        FORCED,

        /**
         * It may or may not.
         */
        ALLOWED,

        /**
         * It must not.
         */
        PROHIBITED,
    }

    /**
     * The configurable spaces. A space here is one or more spaces or tabs between two tokens on one line; a line break,
     * indentation, and comments are not spaces. Each place is just inside a pair of brackets, so an empty pair is never
     * judged, or after a cast.
     *
     * @param initializerBraces
     *     inside the braces of an array initializer: <code>{ 1, 2 }</code>
     *
     * @param blockBraces
     *     inside the braces of a body written on one line, a lambda's included: <code>{ run(); }</code>
     *
     * @param expressionParentheses
     *     inside parentheses that hold expressions: arguments, conditions, grouping, and the header of a {@code for}:
     *     {@code run( a, b )}
     *
     * @param declarationParentheses
     *     inside parentheses that hold declarations: parameters of methods, constructors, lambdas, and records, a
     *     {@code catch} parameter, and resources: {@code void run( int a )}
     *
     * @param annotationParentheses
     *     inside the parentheses of an annotation's arguments: {@code @A( "x" )}
     *
     * @param castParentheses
     *     inside the parentheses of a cast: {@code ( long ) value}
     *
     * @param angleBrackets
     *     inside the angle brackets of type arguments and type parameters: {@code List< String >}
     *
     * @param indexBrackets
     *     inside brackets that index an array or give a dimension: {@code values[ i ]}
     *
     * @param afterCast
     *     after the closing parenthesis of a cast: {@code (long) value}
     */
    public record Spaces(
        Spacing initializerBraces,
        Spacing blockBraces,
        Spacing expressionParentheses,
        Spacing declarationParentheses,
        Spacing annotationParentheses,
        Spacing castParentheses,
        Spacing angleBrackets,
        Spacing indexBrackets,
        Spacing afterCast
    ) {

        /**
         * Checks the values.
         */
        public Spaces {
            Objects.requireNonNull(initializerBraces, "initializerBraces");
            Objects.requireNonNull(blockBraces, "blockBraces");
            Objects.requireNonNull(expressionParentheses, "expressionParentheses");
            Objects.requireNonNull(declarationParentheses, "declarationParentheses");
            Objects.requireNonNull(annotationParentheses, "annotationParentheses");
            Objects.requireNonNull(castParentheses, "castParentheses");
            Objects.requireNonNull(angleBrackets, "angleBrackets");
            Objects.requireNonNull(indexBrackets, "indexBrackets");
            Objects.requireNonNull(afterCast, "afterCast");
        }

        /**
         * The defaults: spaces inside braces, of array initializers and of bodies on one line, and after a cast; none
         * inside parentheses, angle brackets, and index brackets.
         *
         * @return the default spaces
         */
        public static Spaces defaults() {
            return new Spaces(
                Spacing.REQUIRED,
                Spacing.REQUIRED,
                Spacing.FORBIDDEN,
                Spacing.FORBIDDEN,
                Spacing.FORBIDDEN,
                Spacing.FORBIDDEN,
                Spacing.FORBIDDEN,
                Spacing.FORBIDDEN,
                Spacing.REQUIRED
            );
        }

        /**
         * No configurable space judged: every place accepts either.
         *
         * @return spaces that accept anything
         */
        public static Spaces unjudged() {
            return new Spaces(
                Spacing.ANY,
                Spacing.ANY,
                Spacing.ANY,
                Spacing.ANY,
                Spacing.ANY,
                Spacing.ANY,
                Spacing.ANY,
                Spacing.ANY,
                Spacing.ANY
            );
        }
    }

    /**
     * One indentation unit: one tab or a number of spaces.
     *
     * @param tab whether the unit is one tab
     * @param spaces the number of spaces, or 0 for a tab
     */
    public record Indent(boolean tab, int spaces) {

        /**
         * Checks the unit.
         */
        public Indent {
            if (tab ? spaces != 0 : spaces < 1 || spaces > 8) {
                throw new IllegalArgumentException("An indentation unit is one tab or 1 to 8 spaces");
            }
        }

        /**
         * A number of spaces.
         *
         * @param spaces from 1 to 8
         *
         * @return the unit
         */
        public static Indent ofSpaces(int spaces) {
            return new Indent(false, spaces);
        }

        /**
         * One tab.
         *
         * @return the unit
         */
        public static Indent ofTab() {
            return new Indent(true, 0);
        }

        /**
         * The unit's text, to write as indentation.
         *
         * @return a tab or the spaces
         */
        public String text() {
            return tab ? "\t" : " ".repeat(spaces);
        }
    }

    private final Indent indent;
    private final int continuationUnits;
    private final int maxLineLength;
    private final OwnLine bodyBraceOwnLine;
    private final OwnLine initializerBraceOwnLine;
    private final Unfittable unfittable;
    private final LiteralReflow stringLiteralReflow;
    private final boolean stringLiteralTextBlocks;
    private final CommentReflow commentReflow;
    private final boolean numericAlignment;
    private final KeyValueAlignment keyValueAlignment;

    /**
     * Exact, case-sensitive Java source names of additional methods whose arguments alternate keys and values.
     */
    private final List<String> keyValueMethods;

    private final boolean returnParentheses;
    private final boolean assignmentParentheses;
    private final TrailingCommas trailingCommas;
    private final int tabWidth;
    private final BlankLines blankLines;
    private final Spaces spaces;
    private final boolean splitDeclarations;
    private final EmptyBody emptyMethodBodies;
    private final EmptyBody emptyConstructorBodies;
    private final FinalNewline finalNewline;
    private final boolean mixedArrayDeclarations;
    private final int maxBlankLines;
    private final boolean javadocTags;
    private final boolean checkOverloads;
    private final boolean reorderOverloads;
    private final JavadocForm javadocForm;
    private final JavadocBlockTagLayout javadocBlockTagLayout;

    /**
     * Creates a configuration from a builder and checks that its values are in range.
     *
     * @param builder the builder
     */
    private Configuration(Builder builder) {
        this.indent = Objects.requireNonNull(builder.indent, "indent");
        this.continuationUnits = builder.continuationUnits;
        this.maxLineLength = builder.maxLineLength;
        this.bodyBraceOwnLine = Objects.requireNonNull(builder.bodyBraceOwnLine, "bodyBraceOwnLine");
        this.initializerBraceOwnLine = Objects.requireNonNull(
            builder.initializerBraceOwnLine, "initializerBraceOwnLine"
        );
        this.unfittable = Objects.requireNonNull(builder.unfittable, "unfittable");
        this.stringLiteralReflow = builder.stringLiteralReflow;
        this.stringLiteralTextBlocks = builder.stringLiteralTextBlocks;
        this.commentReflow = Objects.requireNonNull(builder.commentReflow, "commentReflow");
        this.numericAlignment = builder.numericAlignment;
        this.keyValueAlignment = Objects.requireNonNull(builder.keyValueAlignment, "keyValueAlignment");
        this.keyValueMethods = List.copyOf(builder.keyValueMethods);
        this.returnParentheses = builder.returnParentheses;
        this.assignmentParentheses = builder.assignmentParentheses;
        this.trailingCommas = Objects.requireNonNull(builder.trailingCommas, "trailingCommas");
        this.tabWidth = builder.tabWidth;
        this.blankLines = Objects.requireNonNull(builder.blankLines, "blankLines");
        this.spaces = Objects.requireNonNull(builder.spaces, "spaces");
        this.splitDeclarations = builder.splitDeclarations;
        this.emptyMethodBodies = Objects.requireNonNull(builder.emptyMethodBodies, "emptyMethodBodies");
        this.emptyConstructorBodies = Objects.requireNonNull(builder.emptyConstructorBodies, "emptyConstructorBodies");
        this.finalNewline = Objects.requireNonNull(builder.finalNewline, "finalNewline");
        this.mixedArrayDeclarations = builder.mixedArrayDeclarations;
        this.maxBlankLines = builder.maxBlankLines;
        this.javadocTags = builder.javadocTags;
        this.checkOverloads = builder.checkOverloads;
        this.reorderOverloads = builder.reorderOverloads;
        this.javadocForm = Objects.requireNonNull(builder.javadocForm, "javadocForm");
        this.javadocBlockTagLayout = Objects.requireNonNull(builder.javadocBlockTagLayout, "javadocBlockTagLayout");
        if (maxBlankLines < 1) {
            throw new IllegalArgumentException("At least one blank line in a row is allowed");
        }
        if (continuationUnits < 0 || continuationUnits > 2) {
            throw new IllegalArgumentException("Continuation indentation is 0, 1, or 2 units");
        }
        if (maxLineLength < 0 || tabWidth < 1) {
            throw new IllegalArgumentException(
                "The maximum line length is automatic or positive, and the tab width positive"
            );
        }
    }

    /**
     * The contract's defaults: four spaces, continuation indentation 0, an automatic maximum line length, opening
     * braces avoided on their own line, unfittable lines unchanged, numeric alignment on, a tab width of 4, indented
     * blank lines, the default spaces, declarations not split, empty method and constructor bodies allowed, a final
     * line terminator allowed, and no mixed array dimensions in one declaration.
     *
     * @return the default configuration
     */
    public static Configuration defaults() {
        return new Builder().build();
    }

    /**
     * A builder that starts from these options.
     *
     * @return the builder
     */
    public Builder toBuilder() {
        Builder builder = new Builder();
        builder.indent = indent;
        builder.continuationUnits = continuationUnits;
        builder.maxLineLength = maxLineLength;
        builder.bodyBraceOwnLine = bodyBraceOwnLine;
        builder.initializerBraceOwnLine = initializerBraceOwnLine;
        builder.unfittable = unfittable;
        builder.stringLiteralReflow = stringLiteralReflow;
        builder.stringLiteralTextBlocks = stringLiteralTextBlocks;
        builder.commentReflow = commentReflow;
        builder.numericAlignment = numericAlignment;
        builder.keyValueAlignment = keyValueAlignment;
        builder.keyValueMethods = keyValueMethods;
        builder.returnParentheses = returnParentheses;
        builder.assignmentParentheses = assignmentParentheses;
        builder.trailingCommas = trailingCommas;
        builder.tabWidth = tabWidth;
        builder.blankLines = blankLines;
        builder.spaces = spaces;
        builder.splitDeclarations = splitDeclarations;
        builder.emptyMethodBodies = emptyMethodBodies;
        builder.emptyConstructorBodies = emptyConstructorBodies;
        builder.finalNewline = finalNewline;
        builder.mixedArrayDeclarations = mixedArrayDeclarations;
        builder.maxBlankLines = maxBlankLines;
        builder.javadocTags = javadocTags;
        builder.checkOverloads = checkOverloads;
        builder.reorderOverloads = reorderOverloads;
        builder.javadocForm = javadocForm;
        builder.javadocBlockTagLayout = javadocBlockTagLayout;
        return builder;
    }

    /**
     * Builds a configuration, starting from the defaults.
     */
    public static final class Builder {

        private Indent indent = Indent.ofSpaces(4);
        private int continuationUnits;
        private int maxLineLength = AUTOMATIC;
        private OwnLine bodyBraceOwnLine = OwnLine.AVOIDED;
        private OwnLine initializerBraceOwnLine = OwnLine.AVOIDED;
        private Unfittable unfittable = Unfittable.UNCHANGED;
        private LiteralReflow stringLiteralReflow = LiteralReflow.AUTO;
        private boolean stringLiteralTextBlocks;
        private CommentReflow commentReflow = CommentReflow.AUTO;
        private boolean numericAlignment = true;
        private KeyValueAlignment keyValueAlignment = KeyValueAlignment.REQUIRED;

        /**
         * Stores extra selectors supplied by the consuming project.
         */
        private List<String> keyValueMethods = List.of();

        private boolean returnParentheses = true;
        private boolean assignmentParentheses = true;
        private TrailingCommas trailingCommas = TrailingCommas.REQUIRED;
        private int tabWidth = 4;
        private BlankLines blankLines = BlankLines.INDENTED;
        private Spaces spaces = Spaces.defaults();
        private boolean splitDeclarations;
        private EmptyBody emptyMethodBodies = EmptyBody.ALLOWED;
        private EmptyBody emptyConstructorBodies = EmptyBody.ALLOWED;
        private FinalNewline finalNewline = FinalNewline.ALLOWED;
        private boolean mixedArrayDeclarations;
        private int maxBlankLines = 1;
        private boolean javadocTags = true;
        private boolean checkOverloads = true;
        private boolean reorderOverloads;
        private JavadocForm javadocForm = JavadocForm.KEPT;
        private JavadocBlockTagLayout javadocBlockTagLayout = JavadocBlockTagLayout.AUTO;

        /**
         * Starts from the defaults.
         */
        public Builder() {
            // Defaults are in the field initializers.
        }

        /**
         * Sets the indentation unit.
         *
         * @param value the unit
         *
         * @return this builder
         */
        public Builder indent(Indent value) {
            this.indent = value;
            return this;
        }

        /**
         * Sets the continuation indentation.
         *
         * @param value 0, 1, or 2 units
         *
         * @return this builder
         */
        public Builder continuationUnits(int value) {
            this.continuationUnits = value;
            return this;
        }

        /**
         * Sets the maximum line length.
         *
         * @param value a number of columns, or {@link #AUTOMATIC}
         *
         * @return this builder
         */
        public Builder maxLineLength(int value) {
            this.maxLineLength = value;
            return this;
        }

        /**
         * Sets whether the opening brace of a body may begin a line.
         *
         * @param value the placement
         *
         * @return this builder
         */
        public Builder bodyBraceOwnLine(OwnLine value) {
            this.bodyBraceOwnLine = value;
            return this;
        }

        /**
         * Sets whether the opening brace of an array initializer may begin a line.
         *
         * @param value the placement
         *
         * @return this builder
         */
        public Builder initializerBraceOwnLine(OwnLine value) {
            this.initializerBraceOwnLine = value;
            return this;
        }

        /**
         * Sets what repair does with lines that cannot be made to fit.
         *
         * @param value the treatment
         *
         * @return this builder
         */
        public Builder unfittable(Unfittable value) {
            this.unfittable = value;
            return this;
        }

        /**
         * Allows overflow repair to rewrite constant string expressions while preserving their values.
         *
         * @param value whether reflow is allowed
         *
         * @return this builder
         */
        public Builder stringLiteralReflow(boolean value) {
            return stringLiteralReflow(value ? LiteralReflow.ON : LiteralReflow.OFF);
        }

        /**
         * Sets when overflow repair may rewrite constant string expressions.
         *
         * @param mode how candidates are selected for reflow
         *
         * @return this builder
         */
        public Builder stringLiteralReflow(LiteralReflow mode) {
            this.stringLiteralReflow = Objects.requireNonNull(mode, "mode");
            return this;
        }

        /**
         * Allows string reflow to prefer a text block when the original value and source level permit one.
         *
         * @param value whether to prefer text blocks
         *
         * @return this builder
         */
        public Builder stringLiteralTextBlocks(boolean value) {
            this.stringLiteralTextBlocks = value;
            return this;
        }

        /**
         * Sets which comments line-length repair may rewrap.
         *
         * @param mode how comments are selected for reflow
         *
         * @return this builder
         */
        public Builder commentReflow(CommentReflow mode) {
            this.commentReflow = mode;
            return this;
        }

        /**
         * Sets whether packed lists of numbers, and the numbers of a key-value list with a pair on each line, are
         * aligned.
         *
         * @param value whether they are
         *
         * @return this builder
         */
        public Builder numericAlignment(boolean value) {
            this.numericAlignment = value;
            return this;
        }

        /**
         * Sets the tab width.
         *
         * @param value the columns a tab advances to
         *
         * @return this builder
         */
        public Builder tabWidth(int value) {
            this.tabWidth = value;
            return this;
        }

        /**
         * Sets how blank lines are written.
         *
         * @param value indented or empty
         *
         * @return this builder
         */
        public Builder blankLines(BlankLines value) {
            this.blankLines = value;
            return this;
        }

        /**
         * Sets the configurable spaces.
         *
         * @param value the spaces
         *
         * @return this builder
         */
        public Builder spaces(Spaces value) {
            this.spaces = value;
            return this;
        }

        /**
         * Sets whether repair splits a declaration of several variables into one declaration per variable.
         *
         * @param value whether it does
         *
         * @return this builder
         */
        public Builder splitDeclarations(boolean value) {
            this.splitDeclarations = value;
            return this;
        }

        /**
         * Sets whether an empty method body is accepted or needs a comment.
         *
         * @param value the treatment
         *
         * @return this builder
         */
        public Builder emptyMethodBodies(EmptyBody value) {
            this.emptyMethodBodies = value;
            return this;
        }

        /**
         * Sets whether an empty constructor body is accepted or needs a comment.
         *
         * @param value the treatment
         *
         * @return this builder
         */
        public Builder emptyConstructorBodies(EmptyBody value) {
            this.emptyConstructorBodies = value;
            return this;
        }

        /**
         * Sets whether a file ends with a line terminator.
         *
         * @param value forced, allowed, or prohibited
         *
         * @return this builder
         */
        public Builder finalNewline(FinalNewline value) {
            this.finalNewline = value;
            return this;
        }

        /**
         * Sets whether one declaration may hold variables of different array dimensions, as in
         * {@code String[] a, b[];}.
         *
         * @param value whether it may
         *
         * @return this builder
         */
        public Builder mixedArrayDeclarations(boolean value) {
            this.mixedArrayDeclarations = value;
            return this;
        }

        /**
         * Sets the most blank lines allowed in a row, outside comments and text blocks.
         *
         * @param value one or more
         *
         * @return this builder
         */
        public Builder maxBlankLines(int value) {
            this.maxBlankLines = value;
            return this;
        }

        /**
         * Controls whether existing Javadoc must include all required tags.
         *
         * @param value whether it must
         *
         * @return this builder
         */
        public Builder javadocTags(boolean value) {
            this.javadocTags = value;
            return this;
        }

        /**
         * Controls whether separated overloads and constructors are diagnosed.
         *
         * @param value whether they are
         *
         * @return this builder
         */
        public Builder checkOverloads(boolean value) {
            this.checkOverloads = value;
            return this;
        }

        /**
         * Sets whether repair may move a type's members so that overloaded methods and constructors follow each other.
         *
         * @param value whether it may
         *
         * @return this builder
         */
        public Builder reorderOverloads(boolean value) {
            this.reorderOverloads = value;
            return this;
        }

        /**
         * Sets the form of documentation comments.
         *
         * @param value the form
         *
         * @return this builder
         */
        public Builder javadocForm(JavadocForm value) {
            this.javadocForm = value;
            return this;
        }

        /**
         * Sets whether the values of a key-value list with a pair on each line must be aligned.
         *
         * @param value the alignment
         *
         * @return this builder
         */
        public Builder keyValueAlignment(KeyValueAlignment value) {
            this.keyValueAlignment = value;
            return this;
        }

        /**
         * Sets the project-specific selectors to recognize as key-value calls.
         *
         * @param selectors case-sensitive names such as {@code log.with} or {@code Settings.of}
         *
         * @return this builder
         *
         * @throws IllegalArgumentException if a selector is not a Java name
         */
        public Builder keyValueMethods(List<String> selectors) {
            for (final String selector : selectors) {
                if (!SourceVersion.isName(selector)) {
                    throw new IllegalArgumentException("Invalid key-value method selector: " + selector);
                }
            }
            this.keyValueMethods = List.copyOf(selectors);
            return this;
        }

        /**
         * Sets whether a {@code return} statement's expression that spans lines is wrapped in parentheses, so that
         * {@code return (} ends its first line and {@code );} begins its last.
         *
         * @param value whether it is
         *
         * @return this builder
         */
        public Builder returnParentheses(boolean value) {
            this.returnParentheses = value;
            return this;
        }

        /**
         * Sets whether an assigned value that spans lines is wrapped in parentheses, {@code = (} ending its first line.
         *
         * @param value whether it is
         *
         * @return this builder
         */
        public Builder assignmentParentheses(boolean value) {
            this.assignmentParentheses = value;
            return this;
        }

        /**
         * Sets whether lists that take a trailing comma, array initializers and enum constants, end with one.
         *
         * @param value the choice
         *
         * @return this builder
         */
        public Builder trailingCommas(TrailingCommas value) {
            this.trailingCommas = value;
            return this;
        }

        /**
         * Selects the prose layout for Javadoc block tags.
         *
         * @param value the layout preference
         *
         * @return this builder
         */
        public Builder javadocBlockTagLayout(JavadocBlockTagLayout value) {
            this.javadocBlockTagLayout = value;
            return this;
        }

        /**
         * Builds the configuration.
         *
         * @return the configuration
         */
        public Configuration build() {
            return new Configuration(this);
        }
    }

    /**
     * The same options with another indentation unit and continuation indentation.
     *
     * @param newIndent the indentation unit
     * @param newContinuationUnits the continuation indentation in units
     *
     * @return the configuration
     */
    public Configuration withIndentation(Indent newIndent, int newContinuationUnits) {
        return toBuilder().indent(newIndent).continuationUnits(newContinuationUnits).build();
    }

    /**
     * The same options with another maximum line length.
     *
     * @param length the maximum line length, or {@link #AUTOMATIC}
     *
     * @return the configuration
     */
    public Configuration withMaxLineLength(int length) {
        return toBuilder().maxLineLength(length).build();
    }

    /**
     * The same options with the automatic maximum line length resolved: unchanged when the limit is a number.
     *
     * @param automaticLimit the limit that code statistics chose
     *
     * @return the configuration
     */
    public Configuration resolved(int automaticLimit) {
        return isAutomaticLineLength() ? withMaxLineLength(automaticLimit) : this;
    }

    /**
     * The same options with another placement of opening braces, for bodies and array initializers alike.
     *
     * @param placement whether an opening brace may begin a line
     *
     * @return the configuration
     */
    public Configuration withOpeningBraceOwnLine(OwnLine placement) {
        return toBuilder().bodyBraceOwnLine(placement).initializerBraceOwnLine(placement).build();
    }

    /**
     * The same options with another treatment of unfittable lines.
     *
     * @param newUnfittable what repair does with them
     *
     * @return the configuration
     */
    public Configuration withUnfittable(Unfittable newUnfittable) {
        return toBuilder().unfittable(newUnfittable).build();
    }

    /**
     * The same options with numeric alignment on or off.
     *
     * @param alignment whether packed lists of numbers are aligned
     *
     * @return the configuration
     */
    public Configuration withNumericAlignment(boolean alignment) {
        return toBuilder().numericAlignment(alignment).build();
    }

    /**
     * The same options with other configurable spaces.
     *
     * @param newSpaces the spaces
     *
     * @return the configuration
     */
    public Configuration withSpaces(Spaces newSpaces) {
        return toBuilder().spaces(newSpaces).build();
    }

    /**
     * The same options with blank lines written another way.
     *
     * @param newBlankLines indented or empty
     *
     * @return the configuration
     */
    public Configuration withBlankLines(BlankLines newBlankLines) {
        return toBuilder().blankLines(newBlankLines).build();
    }

    /**
     * The same options with declarations of several variables split or not.
     *
     * @param split whether repair splits them
     *
     * @return the configuration
     */
    public Configuration withSplitDeclarations(boolean split) {
        return toBuilder().splitDeclarations(split).build();
    }

    /**
     * The indentation unit.
     *
     * @return the unit
     */
    public Indent indent() {
        return indent;
    }

    /**
     * The continuation indentation.
     *
     * @return 0, 1, or 2 units
     */
    public int continuationUnits() {
        return continuationUnits;
    }

    /**
     * Whether the maximum line length is still to be chosen from code statistics.
     *
     * @return whether it is automatic
     */
    public boolean isAutomaticLineLength() {
        return maxLineLength == AUTOMATIC;
    }

    /**
     * The maximum line length as set: a number of columns, or {@link #AUTOMATIC}.
     *
     * @return the setting
     */
    public int maxLineLengthSetting() {
        return maxLineLength;
    }

    /**
     * The maximum line length.
     *
     * @return the number of columns
     *
     * @throws IllegalStateException when the limit is automatic and not yet resolved with {@link #resolved(int)}
     */
    public int maxLineLength() {
        if (isAutomaticLineLength()) {
            throw new IllegalStateException(
                "The automatic maximum line length is chosen from the statistics of all the "
                + "source files first; see CodeStatistics.automaticLimit and Configuration.resolved"
            );
        }
        return maxLineLength;
    }

    /**
     * Whether the opening brace of a body may begin a line.
     *
     * @return the placement
     */
    public OwnLine bodyBraceOwnLine() {
        return bodyBraceOwnLine;
    }

    /**
     * Whether the opening brace of an array initializer may begin a line.
     *
     * @return the placement
     */
    public OwnLine initializerBraceOwnLine() {
        return initializerBraceOwnLine;
    }

    /**
     * What repair does with lines that cannot be made to fit.
     *
     * @return the treatment
     */
    public Unfittable unfittable() {
        return unfittable;
    }

    /**
     * Whether line-length repair may reflow string literals and supported constant concatenations.
     *
     * @return whether reflow is enabled
     */
    public boolean stringLiteralReflow() {
        return stringLiteralReflow != LiteralReflow.OFF;
    }

    /**
     * Which constant string expressions are eligible for reflow.
     *
     * @return the configured candidate selection
     */
    public LiteralReflow stringLiteralReflowMode() {
        return stringLiteralReflow;
    }

    /**
     * Whether string reflow may write a new text block.
     *
     * @return whether text blocks are preferred
     */
    public boolean stringLiteralTextBlocks() {
        return stringLiteralTextBlocks;
    }

    /**
     * Which comments line-length repair may rewrap at spaces between words.
     *
     * @return the configured comment selection
     */
    public CommentReflow commentReflow() {
        return commentReflow;
    }

    /**
     * Whether packed lists of numbers are aligned in columns, and the numbers of a key-value list with a pair on each
     * line on their decimal points, or on the right for integers.
     *
     * @return whether they are
     */
    public boolean numericAlignment() {
        return numericAlignment;
    }

    /**
     * The columns a tab advances to when measuring a line.
     *
     * @return the tab width
     */
    public int tabWidth() {
        return tabWidth;
    }

    /**
     * How blank lines are written.
     *
     * @return indented or empty
     */
    public BlankLines blankLines() {
        return blankLines;
    }

    /**
     * The configurable spaces.
     *
     * @return the spaces
     */
    public Spaces spaces() {
        return spaces;
    }

    /**
     * Whether repair splits a declaration of several variables into one declaration per variable.
     *
     * @return whether it does
     */
    public boolean splitDeclarations() {
        return splitDeclarations;
    }

    /**
     * Whether an empty method body is accepted or needs a comment.
     *
     * @return the treatment
     */
    public EmptyBody emptyMethodBodies() {
        return emptyMethodBodies;
    }

    /**
     * Whether an empty constructor body is accepted or needs a comment.
     *
     * @return the treatment
     */
    public EmptyBody emptyConstructorBodies() {
        return emptyConstructorBodies;
    }

    /**
     * Whether a file ends with a line terminator.
     *
     * @return forced, allowed, or prohibited
     */
    public FinalNewline finalNewline() {
        return finalNewline;
    }

    /**
     * Whether one declaration may hold variables of different array dimensions, as in {@code String[] a, b[];}.
     *
     * @return whether it may
     */
    public boolean mixedArrayDeclarations() {
        return mixedArrayDeclarations;
    }

    /**
     * The most blank lines allowed in a row, outside comments and text blocks.
     *
     * @return one or more
     */
    public int maxBlankLines() {
        return maxBlankLines;
    }

    /**
     * Whether existing Javadoc must include all required tags.
     */
    public boolean javadocTags() {
        return javadocTags;
    }

    /**
     * Whether separated overloads and constructors are diagnosed.
     */
    public boolean checkOverloads() {
        return checkOverloads;
    }

    /**
     * Whether repair may move a type's members so that overloaded methods and constructors follow each other.
     *
     * @return whether it may
     */
    public boolean reorderOverloads() {
        return reorderOverloads;
    }

    /**
     * The form of documentation comments.
     *
     * @return the form
     */
    public JavadocForm javadocForm() {
        return javadocForm;
    }

    /**
     * The layout preference for prose block tags in Javadoc.
     *
     * @return the layout preference
     */
    public JavadocBlockTagLayout javadocBlockTagLayout() {
        return javadocBlockTagLayout;
    }

    /**
     * Whether the values of a key-value list with a pair on each line must be aligned.
     *
     * @return the alignment
     */
    public KeyValueAlignment keyValueAlignment() {
        return keyValueAlignment;
    }

    /**
     * Gives the project's additional case-sensitive selectors for calls that alternate keys and values.
     *
     * @return immutable selectors in configuration order
     */
    public List<String> keyValueMethods() {
        return keyValueMethods;
    }

    /**
     * Whether a {@code return} statement's expression that spans lines is wrapped in parentheses, with
     * {@code return (} ending its first line and {@code );} beginning its last. The parentheses group the whole
     * expression, so they cannot change how it is evaluated. On by default.
     *
     * @return whether it is
     */
    public boolean returnParentheses() {
        return returnParentheses;
    }

    /**
     * Whether an assigned value that spans lines, a variable's initializer or an assignment statement's right side, is
     * wrapped in parentheses, {@code = (} ending its first line and {@code );} beginning its last. On by default.
     *
     * @return whether it is
     */
    public boolean assignmentParentheses() {
        return assignmentParentheses;
    }

    /**
     * Whether lists that take a trailing comma, array initializers and enum constants, end with one: required when
     * their closing marker begins its line, by default, forbidden, or either.
     *
     * @return the choice
     */
    public TrailingCommas trailingCommas() {
        return trailingCommas;
    }

    /**
     * The width of one indentation unit in columns.
     *
     * @return the number of spaces, or the tab width for a tab
     */
    public int unitWidth() {
        return indent.tab() ? tabWidth : indent.spaces();
    }

    @Override
    public boolean equals(Object other) {
        return (
            other instanceof Configuration that && indent.equals(
                that.indent
            ) && continuationUnits == that.continuationUnits
            && maxLineLength == that.maxLineLength && bodyBraceOwnLine == that.bodyBraceOwnLine
            && initializerBraceOwnLine == that.initializerBraceOwnLine && unfittable == that.unfittable
            && stringLiteralReflow == that.stringLiteralReflow
            && stringLiteralTextBlocks == that.stringLiteralTextBlocks && commentReflow == that.commentReflow
            && numericAlignment == that.numericAlignment && keyValueAlignment == that.keyValueAlignment
            && keyValueMethods.equals(that.keyValueMethods)
            && returnParentheses == that.returnParentheses && assignmentParentheses == that.assignmentParentheses
            && trailingCommas == that.trailingCommas && tabWidth == that.tabWidth && blankLines == that.blankLines
            && spaces.equals(that.spaces) && splitDeclarations == that.splitDeclarations
            && emptyMethodBodies == that.emptyMethodBodies && emptyConstructorBodies == that.emptyConstructorBodies
            && finalNewline == that.finalNewline && mixedArrayDeclarations == that.mixedArrayDeclarations
            && maxBlankLines == that.maxBlankLines && javadocTags == that.javadocTags
            && checkOverloads == that.checkOverloads
            && reorderOverloads == that.reorderOverloads && javadocForm == that.javadocForm
            && javadocBlockTagLayout == that.javadocBlockTagLayout
        );
    }

    @Override
    public int hashCode() {
        return Objects.hash(
            indent, continuationUnits, maxLineLength, bodyBraceOwnLine, initializerBraceOwnLine, unfittable,
            stringLiteralReflow, stringLiteralTextBlocks, commentReflow,
            numericAlignment, keyValueAlignment, keyValueMethods, returnParentheses, assignmentParentheses,
            trailingCommas, tabWidth, blankLines, spaces, splitDeclarations, emptyMethodBodies, emptyConstructorBodies,
            finalNewline, mixedArrayDeclarations, maxBlankLines, javadocTags, checkOverloads, reorderOverloads,
            javadocForm, javadocBlockTagLayout
        );
    }

    @Override
    public String toString() {
        return (
            "Configuration[indent=" + indent + ", continuationUnits=" + continuationUnits + ", maxLineLength="
            + (isAutomaticLineLength() ? "automatic" : Integer.toString(maxLineLength)) + ", bodyBraceOwnLine="
            + bodyBraceOwnLine + ", initializerBraceOwnLine=" + initializerBraceOwnLine + ", unfittable=" + unfittable
            + ", stringLiteralReflow=" + stringLiteralReflow
            + ", stringLiteralTextBlocks=" + stringLiteralTextBlocks + ", commentReflow=" + commentReflow
            + ", numericAlignment=" + numericAlignment + ", keyValueAlignment=" + keyValueAlignment
            + ", keyValueMethods=" + keyValueMethods
            + ", returnParentheses=" + returnParentheses + ", assignmentParentheses=" + assignmentParentheses
            + ", trailingCommas=" + trailingCommas + ", tabWidth=" + tabWidth + ", blankLines=" + blankLines
            + ", spaces=" + spaces + ", splitDeclarations=" + splitDeclarations + ", emptyMethodBodies="
            + emptyMethodBodies
            + ", emptyConstructorBodies=" + emptyConstructorBodies + ", finalNewline=" + finalNewline
            + ", mixedArrayDeclarations="
            + mixedArrayDeclarations + ", maxBlankLines=" + maxBlankLines + ", javadocTags=" + javadocTags
            + ", checkOverloads=" + checkOverloads
            + ", reorderOverloads=" + reorderOverloads
            + ", javadocForm=" + javadocForm + ", javadocBlockTagLayout=" + javadocBlockTagLayout + "]"
        );
    }
}
