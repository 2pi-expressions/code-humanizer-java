// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.engine.rules;

import com.sun.source.tree.MethodTree;
import com.sun.source.tree.Tree;
import com.twopiexpressions.humanizer.java.engine.Configuration;
import com.twopiexpressions.humanizer.java.engine.Layout;
import com.twopiexpressions.humanizer.java.engine.Rule;
import com.twopiexpressions.humanizer.java.engine.Violation;
import com.twopiexpressions.humanizer.java.syntax.Edit;
import com.twopiexpressions.humanizer.java.syntax.Element;
import com.twopiexpressions.humanizer.java.syntax.Token;
import com.twopiexpressions.humanizer.java.syntax.TokenKind;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/**
 * The content rules of slice E6. Repair leaves both to people: an empty
 * block needs words only its author can write, and respelling a literal changes its source.
 */
public final class Contents {

    /**
     * A block that is not a method's body holds code or at least a comment.
     */
    public static final String EMPTY_BLOCK = "empty-block";

    /**
     * A string or character literal spells control characters as escapes.
     */
    public static final String CONTROL_CHARACTER = "literal-control-character";

    /**
     * A long literal ends with an upper-case {@code L}.
     */
    public static final String LONG_SUFFIX = "long-suffix";

    /**
     * No semicolon stands where it ends nothing.
     */
    public static final String STRAY_SEMICOLON = "stray-semicolon";

    /**
     * A file ends with a line terminator, or does not, as configured.
     */
    public static final String FINAL_NEWLINE = "final-newline";

    /**
     * Not instantiable: static members only.
     */
    private Contents() {
        // Static members only.
    }

    /**
     * The rules, in order.
     *
     * @return the rules
     */
    public static List<Rule> rules() {
        return List.of(
            rule(EMPTY_BLOCK, Contents::emptyBlocks),
            rule(CONTROL_CHARACTER, Contents::controlCharacters),
            rule(LONG_SUFFIX, Contents::longSuffixes),
            rule(STRAY_SEMICOLON, Contents::straySemicolons),
            rule(FINAL_NEWLINE, Contents::finalNewline)
        );
    }

    /**
     * A block with nothing between its braces, not even a comment, is reported, so that it says why it is empty. A
     * method's body is exempt; a constructor's body, a lambda's, an initializer, and
     * the blocks of statements are not.
     *
     * @param layout the file's layout
     */
    private static List<Violation> emptyBlocks(Layout layout) {
        List<Violation> violations = new ArrayList<>();
        collect(layout, layout.model().root(), violations);
        return violations;
    }

    /**
     * Collects the empty-block findings of an element and of the elements inside it.
     *
     * @param layout the file's layout
     * @param element the element to look in
     * @param violations the violations to add to
     */
    private static void collect(Layout layout, Element element, List<Violation> violations) {
        if (element.kind() == Tree.Kind.BLOCK && needsComment(layout, element)) {
            Token close = layout.model().lastToken(element.tree());
            Token open = layout.closed(close).open();
            if (layout.model().previousSignificant(close) == open && nothingBetween(layout, open, close)) {
                violations.add(Violation.unrepairable(
                    layout,
                    EMPTY_BLOCK,
                    open.start(),
                    close.end(),
                    "An empty block holds at least a comment that says why it is empty"
                ));
            }
        }
        for (Element child : element.children()) {
            collect(layout, child, violations);
        }
    }

    /**
     * Whether an empty block needs a comment: a method's or a constructor's body only when the configuration says so,
     * every other block always.
     *
     * @param layout the file's layout
     * @param block the element
     */
    private static boolean needsComment(Layout layout, Element block) {
        if (block.parent().tree() instanceof MethodTree method) {
            Configuration.EmptyBody setting = (
                method.getName().contentEquals("<init>")
                ? layout.config().emptyConstructorBodies()
                : layout.config().emptyMethodBodies()
            );
            return setting == Configuration.EmptyBody.COMMENTED;
        }
        return true;
    }

    /**
     * A long literal ends with {@code L}: a lower-case {@code l} is easily read as the digit one.
     *
     * @param layout the file's layout
     */
    private static List<Violation> longSuffixes(Layout layout) {
        List<Violation> violations = new ArrayList<>();
        for (Token token : layout.significant()) {
            if (
                token.kind() == TokenKind.LITERAL && token.owner().kind() == Tree.Kind.LONG_LITERAL
                && token.text().endsWith("l")
            ) {
                violations.add(Violation.repairable(
                    layout,
                    LONG_SUFFIX,
                    token.start(),
                    token.end(),
                    "A long literal ends with an upper-case 'L'",
                    List.of(
                        new Edit(token.start(), token.end(), token.text().substring(0, token.text().length() - 1) + "L")
                    )
                ));
            }
        }
        return violations;
    }

    /**
     * No semicolon stands where it ends nothing: an empty statement among the statements of a block or a {@code case},
     * a semicolon among the members of a type, or one between the declarations of a file. An empty statement that is a
     * body, as in {@code while (next());}, ends its statement and stays. So does the semicolon that ends enum
     * constants. Repair removes the semicolon and the spaces before it on its line, or its whole line when it stands
     * alone there.
     *
     * @param layout the file's layout
     */
    private static List<Violation> straySemicolons(Layout layout) {
        List<Violation> violations = new ArrayList<>();
        Layout.Line removed = null;
        for (Token token : layout.significant()) {
            if (!token.value().equals(";") || !isStray(token)) {
                continue;
            }
            Layout.Line line = layout.lineOf(token);
            if (line == removed) {
                continue;
            }
            if (onlyStraySemicolons(layout, line)) {
                removed = line;
                violations.add(Violation.repairable(
                    layout,
                    STRAY_SEMICOLON,
                    token.start(),
                    line.last().end(),
                    "A semicolon that ends nothing is removed",
                    List.of(new Edit(line.start(), line.end(), ""))
                ));
                continue;
            }
            int start = token.start();
            Token previous = layout.previous(token);
            if (previous != null && layout.lineOf(previous) == layout.lineOf(token)) {
                boolean comment = false;
                for (int k = previous.index() + 1; k < token.index(); k++) {
                    comment |= layout.model().tokens().get(k).kind().isComment();
                }
                if (!comment) {
                    start = previous.end();
                }
            }
            violations.add(Violation.repairable(
                layout,
                STRAY_SEMICOLON,
                token.start(),
                token.end(),
                "A semicolon that ends nothing is removed",
                List.of(new Edit(start, token.end(), ""))
            ));
        }
        return violations;
    }

    /**
     * Whether a line holds nothing but stray semicolons and spaces, and ends with a terminator, so that repair removes
     * the whole line rather than leave a blank one.
     *
     * @param layout the file's layout
     * @param line the line
     */
    private static boolean onlyStraySemicolons(Layout layout, Layout.Line line) {
        if (line.insideToken() || line.end() == line.contentEnd()) {
            return false;
        }
        for (int k = line.first().index(); k <= line.last().index(); k++) {
            Token token = layout.model().tokens().get(k);
            if (token.kind() == TokenKind.WHITESPACE) {
                continue;
            }
            if (!token.value().equals(";") || !isStray(token)) {
                return false;
            }
        }
        int after = line.last().end();
        return layout.text().substring(after, line.contentEnd()).isBlank() && layout.text().substring(
            line.start(), line.first().start()
        ).isBlank();
    }

    /**
     * Whether a semicolon ends nothing: an empty statement among statements, or a semicolon among the members of a type
     * or between the declarations of a file. The semicolon that ends an enum's constants is not stray.
     *
     * @param semicolon the semicolon
     *
     * @return whether it is stray
     */
    private static boolean isStray(Token semicolon) {
        Element owner = semicolon.owner();
        if (owner.kind() == Tree.Kind.EMPTY_STATEMENT) {
            Element parent = owner.parent();
            return (
                parent.kind() == Tree.Kind.BLOCK || parent.kind() == Tree.Kind.CASE
                || parent.kind() == Tree.Kind.COMPILATION_UNIT
            );
        }
        Tree.Kind kind = owner.kind();
        if (kind == Tree.Kind.COMPILATION_UNIT) {
            return true;
        }
        if (
            kind == Tree.Kind.CLASS || kind == Tree.Kind.INTERFACE || kind == Tree.Kind.RECORD
            || kind == Tree.Kind.ANNOTATION_TYPE
        ) {
            return true;
        }
        if (kind == Tree.Kind.ENUM) {
            // Only the first semicolon owned by the enum separates its constants from its members.
            return (
                owner.tokens().stream().filter(token -> token.value().equals(";")).findFirst().orElseThrow()
                != semicolon
            );
        }
        return false;
    }

    /**
     * A file ends with a line terminator when the configuration forces it, and without one when it prohibits it.
     *
     * @param layout the file's layout
     */
    private static List<Violation> finalNewline(Layout layout) {
        Configuration.FinalNewline setting = layout.config().finalNewline();
        String text = layout.text();
        if (setting == Configuration.FinalNewline.ALLOWED || text.isEmpty()) {
            return List.of();
        }
        boolean ends = text.endsWith("\n") || text.endsWith("\r");
        if (setting == Configuration.FinalNewline.FORCED && !ends) {
            return List.of(Violation.repairable(
                layout,
                FINAL_NEWLINE,
                text.length(),
                text.length(),
                "A file ends with a line terminator",
                List.of(Edit.insert(text.length(), layout.model().lineTerminatorAt(0)))
            ));
        }
        if (setting == Configuration.FinalNewline.PROHIBITED && ends) {
            int start = text.length() - (text.endsWith("\r\n") ? 2 : 1);
            return List.of(Violation.repairable(
                layout,
                FINAL_NEWLINE,
                start,
                text.length(),
                "A file does not end with a line terminator",
                List.of(new Edit(start, text.length(), ""))
            ));
        }
        return List.of();
    }

    /**
     * Whether nothing, not even a comment, lies between two braces.
     *
     * @param layout the file's layout
     * @param open the opening brace
     * @param close the closing brace
     *
     * @return whether they enclose nothing
     */
    private static boolean nothingBetween(Layout layout, Token open, Token close) {
        for (int k = open.index() + 1; k < close.index(); k++) {
            if (layout.model().tokens().get(k).kind().isComment()) {
                return false;
            }
        }
        return true;
    }

    /**
     * A control character written as itself in a string or character literal, such as a tab, is reported.
     *
     * @param layout the file's layout
     */
    private static List<Violation> controlCharacters(Layout layout) {
        List<Violation> violations = new ArrayList<>();
        for (Token token : layout.significant()) {
            if (
                token.kind() != TokenKind.LITERAL || token.isTextBlock()
                || !(token.text().startsWith("\"") || token.text().startsWith("'"))
            ) {
                continue;
            }
            String text = token.text();
            for (int i = 0; i < text.length(); i++) {
                char c = text.charAt(i);
                if (c < ' ') {
                    violations.add(Violation.unrepairable(
                        layout,
                        CONTROL_CHARACTER,
                        token.start(),
                        token.end(),
                        "A literal spells control characters as escapes: " + escape(c)
                    ));
                    break;
                }
            }
        }
        return violations;
    }

    /**
     * The escape sequence that spells a control character in a literal.
     *
     * @param c the character
     *
     * @return the escape: {@code \t} and its like, or a Unicode escape of four hexadecimal digits
     */
    static String escape(char c) {
        return switch (c) {
            case '\t' -> "\\t";
            case '\b' -> "\\b";
            case '\f' -> "\\f";
            default -> String.format("\\u%04x", (int) c);
        };
    }

    /**
     * A rule from its identifier and its check.
     *
     * @param id the rule's identifier
     * @param check what the rule reports in a file
     *
     * @return the rule
     */
    private static Rule rule(String id, Function<Layout, List<Violation>> check) {
        return new Rule() {
            @Override
            public String id() {
                return id;
            }

            @Override
            public List<Violation> check(Layout layout) {
                return check.apply(layout);
            }
        };
    }
}
