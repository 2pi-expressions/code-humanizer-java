// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.engine.rules;

import com.sun.source.tree.AnnotationTree;
import com.sun.source.tree.ClassTree;
import com.sun.source.tree.ExpressionTree;
import com.sun.source.tree.MethodTree;
import com.sun.source.tree.Tree;
import com.sun.source.tree.TypeParameterTree;
import com.sun.source.tree.VariableTree;
import com.sun.source.util.TreeScanner;
import com.twopiexpressions.humanizer.java.engine.Configuration;
import com.twopiexpressions.humanizer.java.engine.Layout;
import com.twopiexpressions.humanizer.java.engine.Rule;
import com.twopiexpressions.humanizer.java.engine.Violation;
import com.twopiexpressions.humanizer.java.syntax.Edit;
import com.twopiexpressions.humanizer.java.syntax.Role;
import com.twopiexpressions.humanizer.java.syntax.SourceModel;
import com.twopiexpressions.humanizer.java.syntax.Token;
import com.twopiexpressions.humanizer.java.syntax.TokenKind;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The rules of slice E8 for documentation comments: their shape, and the tags they owe their declaration.
 */
public final class Javadoc {

    /**
     * Documentation aligns with its declaration. A block comment also has its opening, margin, and closing lines.
     */
    public static final String SHAPE = "javadoc-shape";

    /**
     * A documentation comment names each parameter, type parameter, and declared exception with a tag.
     */
    public static final String TAGS = "javadoc-tags";

    /**
     * The layout and wrapping of prose block tags.
     */
    public static final String BLOCK_TAG_LAYOUT = "javadoc-block-tag-layout";

    /**
     * Documentation comments take the configured form, <code>/** *&#47;</code> with HTML or {@code ///} with Markdown.
     */
    public static final String FORM = "javadoc-form";

    /**
     * A {@code @param} tag and its name, or its type parameter in angle brackets.
     */
    private static final Pattern PARAM = Pattern.compile("^@param\\s+(<\\s*[\\w$]+\\s*>|[\\w$]+)");

    /**
     * A {@code @throws} or {@code @exception} tag and the exception it names.
     */
    private static final Pattern THROWS = Pattern.compile("^@(?:throws|exception)\\s+([\\w$.]+)");

    /**
     * Not instantiable: static members only.
     */
    private Javadoc() {
        // Static members only.
    }

    /**
     * The rules, in order.
     *
     * @return the rules
     */
    public static List<Rule> rules() {
        return List.of(
            rule(FORM, Javadoc::forms),
            rule(SHAPE, Javadoc::shapes),
            rule(BLOCK_TAG_LAYOUT, JavadocBlockTags::check),
            rule(TAGS, Javadoc::tags)
        );
    }

    /**
     * A documentation comment that begins its line aligns with the declaration it documents. A <code>/**</code>
     * comment also has its own lines: <code>/**</code> alone on the first, <code>*&#47;</code>
     * alone on the last, each one space deeper than the first, and between them each line begins with <code>*</code> at
     * that column. One-line comments, such as <code>/** The name. *&#47;</code>, are spread over three lines. The text
     * after each <code>*</code> stays as written, so preformatted content keeps its spacing; only the margin before it
     * is corrected. Blank lines at the start and the end of the text are dropped. A comment that follows code on its
     * line is not judged, nor is one without text. A line without {@code *} inside a {@code <pre>} section cannot be
     * given one without changing its content, so such a comment is reported and left alone.
     *
     * @param layout the file's layout
     */
    private static List<Violation> shapes(Layout layout) {
        SourceModel model = layout.model();
        String text = model.text();
        List<Violation> violations = new ArrayList<>();
        Map<Token, String> margins = declarationMargins(layout);
        for (Token token : model.tokens()) {
            if (model.sourceLevel() >= 23 && token.kind() == TokenKind.MARKDOWN_COMMENT && margins.containsKey(token)) {
                alignMarkdown(layout, token, margins.get(token), violations);
                continue;
            }
            if (token.kind() != TokenKind.DOC_COMMENT || token.end() - token.start() < 5) {
                continue;
            }
            Layout.Line line = layout.lineOf(token.start());
            String base = text.substring(line.start(), token.start());
            if (line.insideToken() || !base.isBlank()) {
                continue;
            }
            String comment = text.substring(token.start(), token.end());
            List<String> contents = contents(comment);
            if (contents == null) {
                violations.add(Violation.unrepairable(
                    layout,
                    SHAPE,
                    token.start(),
                    token.start() + 3,

                    "A line of a <pre> section has no '*', so the comment cannot be given its margin "
                    + "without changing its content"
                ));
                continue;
            }
            if (contents.isEmpty()) {
                continue;
            }
            String target = margins.getOrDefault(token, base);
            boolean misaligned = layout.width(base) != layout.width(target);
            String margin = misaligned ? target : base;
            String terminator = model.lineTerminatorAt(token.start());
            StringBuilder expected = new StringBuilder("/**").append(terminator);
            for (String content : contents) {
                expected.append(margin).append(" *").append(content).append(terminator);
            }
            expected.append(margin).append(" */");
            if (misaligned || !expected.toString().equals(comment)) {
                Edit edit = (
                    misaligned ? new Edit(line.start(), token.end(), margin + expected)
                    : new Edit(token.start(), token.end(), expected.toString())
                );
                String message = (
                    misaligned ? "A documentation comment aligns with its declaration"
                    : "A documentation comment spans lines: '/**' and '*/' on lines of their own, "
                    + "and '*' beginning each line between"
                );
                violations.add(
                    Violation.repairable(layout, SHAPE, token.start(), token.start() + 3, message, List.of(edit))
                );
            }
        }
        return violations;
    }

    /**
     * Maps each attached comment to the indentation of its declaration's first line, including an opening annotation.
     * For a Markdown comment the key is its final token. Declarations that start after other content on the same line
     * have no independent margin to match.
     *
     * @param layout the file's layout
     *
     * @return the margins of comments attached to types and members
     */
    private static Map<Token, String> declarationMargins(Layout layout) {
        SourceModel model = layout.model();
        Map<Token, String> margins = new HashMap<>();
        new TreeScanner<Void, Void>() {
            @Override
            public Void visitClass(ClassTree type, Void unused) {
                recordMargin(type);
                for (Tree member : type.getMembers()) {
                    if (member instanceof MethodTree || member instanceof VariableTree) {
                        recordMargin(member);
                    }
                }
                return super.visitClass(type, unused);
            }

            /**
             * Records the margin when the declaration and its documentation can be located in the source.
             *
             * @param declaration the type or member with documentation
             */
            private void recordMargin(Tree declaration) {
                if (model.element(declaration) == null) {
                    return;
                }
                Token first = model.firstToken(declaration);
                Layout.Line line = layout.lineOf(first);
                if (line.codeStarts() && first == line.first()) {
                    Token doc = docComment(model, first);
                    if (doc != null) {
                        margins.putIfAbsent(doc, line.indentation());
                    }
                }
            }
        }.scan(model.unit(), null);
        return margins;
    }

    /**
     * Aligns the consecutive Markdown comment lines while preserving everything after their slash prefixes.
     *
     * @param layout the file's layout
     * @param last the last token of the attached Markdown comment
     * @param margin the declaration's indentation
     * @param violations the findings to add to
     */
    private static void alignMarkdown(Layout layout, Token last, String margin, List<Violation> violations) {
        List<Edit> edits = new ArrayList<>();
        for (int n = layout.lineOf(last).number(); n > 0; n--) {
            Layout.Line line = layout.line(n);
            int start = line.start() + line.indentation().length();
            if (start >= line.contentEnd()) {
                break;
            }
            Token token = layout.model().tokenAt(start);
            if (token.kind() != TokenKind.MARKDOWN_COMMENT) {
                break;
            }
            // Defensive decision: Leave an interior comment anchor untouched if it has no prefix of its own.
            if (token.start() != start) {
                // Unreachable defensive path: The Markdown token starts at this line's first nonindentation character.
                break;
            }
            if (layout.width(margin) != layout.width(line.indentation())) {
                edits.add(new Edit(line.start(), start, margin));
            }
        }
        if (!edits.isEmpty()) {
            int start = edits.get(edits.size() - 1).end();
            violations.add(Violation.repairable(
                layout,
                SHAPE,
                start,
                start + 3,
                "A Markdown documentation comment aligns with its declaration",
                edits
            ));
        }
    }

    /**
     * On demand, documentation comments are converted to the configured form: {@code MARKDOWN} turns each
     * <code>/** *&#47;</code> comment that begins its line into {@code ///} lines, at source level 23 or later, where
     * they are documentation; {@code BLOCK} turns each run of {@code ///} lines into a <code>/** *&#47;</code> comment.
     * {@code KEPT}, the default, converts nothing. The text is converted by {@link JavadocConversion}.
     *
     * @param layout the file's layout
     */
    private static List<Violation> forms(Layout layout) {
        Configuration.JavadocForm form = layout.config().javadocForm();
        SourceModel model = layout.model();
        if (
            form == Configuration.JavadocForm.KEPT
            || form == Configuration.JavadocForm.MARKDOWN && model.sourceLevel() < 23
        ) {
            return List.of();
        }
        String text = model.text();
        List<Violation> violations = new ArrayList<>();
        List<Token> tokens = model.tokens();
        for (int i = 0; i < tokens.size(); i++) {
            Token token = tokens.get(i);
            Layout.Line line = layout.lineOf(token.start());
            String base = text.substring(line.start(), token.start());
            if (line.insideToken() || !base.isBlank()) {
                continue;
            }
            String terminator = model.lineTerminatorAt(token.start());
            if (
                form == Configuration.JavadocForm.MARKDOWN && token.kind() == TokenKind.DOC_COMMENT
                && token.end() - token.start() >= 5
            ) {
                Violation violation = toMarkdown(layout, token, base, terminator);
                if (violation != null) {
                    violations.add(violation);
                }
            } else if (form == Configuration.JavadocForm.BLOCK && token.kind() == TokenKind.MARKDOWN_COMMENT) {
                i = toBlock(layout, i, base, terminator, violations);
            }
        }
        return violations;
    }

    /**
     * Converts one <code>/** *&#47;</code> comment that begins its line into {@code ///} lines with Markdown.
     *
     * @param layout the file's layout
     * @param token the comment
     * @param base the indentation before the comment
     * @param terminator the line terminator of the comment's line
     *
     * @return the finding with its edit, or {@code null} when the comment has no text to convert
     */
    private static Violation toMarkdown(Layout layout, Token token, String base, String terminator) {
        List<String> contents = contents(layout.model().text().substring(token.start(), token.end()));
        if (contents == null || contents.isEmpty()) {
            return null;
        }
        List<String> markdown = JavadocConversion.toMarkdown(unmargined(contents));
        StringBuilder out = new StringBuilder();
        for (int k = 0; k < markdown.size(); k++) {
            out.append(k == 0 ? "" : terminator + base).append("///").append(
                markdown.get(k).isEmpty() ? "" : " " + markdown.get(k)
            );
        }
        return Violation.repairable(
            layout,
            FORM,
            token.start(),
            token.start() + 3,
            "Documentation comments are written as '///' lines with Markdown",
            List.of(new Edit(token.start(), token.end(), out.toString()))
        );
    }

    /**
     * Converts the run of {@code ///} lines that starts at a token into one <code>/** *&#47;</code> comment with
     * HTML. The run ends at a blank line or at a token other than whitespace. A run whose text would end a block
     * comment is reported without a repair.
     *
     * @param layout the file's layout
     * @param index the index of the run's first token
     * @param base the indentation before the run
     * @param terminator the line terminator of the run's first line
     * @param violations where the finding goes
     *
     * @return the index of the run's last {@code ///} line
     */
    private static int toBlock(Layout layout, int index, String base, String terminator, List<Violation> violations) {
        List<Token> tokens = layout.model().tokens();
        String text = layout.model().text();
        Token token = tokens.get(index);
        List<String> lines = new ArrayList<>();
        int last = index;
        boolean blockTerminator = false;
        for (int k = index; k < tokens.size(); k++) {
            Token next = tokens.get(k);
            if (next.kind() == TokenKind.MARKDOWN_COMMENT) {
                blockTerminator |= next.value().contains("*/");
                String body = text.substring(next.start() + 3, next.end());
                lines.add(body.startsWith(" ") ? body.substring(1) : body);
                last = k;
            } else if (
                next.kind() != TokenKind.WHITESPACE && next.kind() != TokenKind.LINE_TERMINATOR
                || next.kind() == TokenKind.LINE_TERMINATOR && k + 1 < tokens.size() && tokens.get(
                    k + 1
                ).kind() == TokenKind.LINE_TERMINATOR
            ) {
                break;
            }
        }
        if (blockTerminator) {
            violations.add(Violation.unrepairable(
                layout,
                FORM,
                token.start(),
                token.start() + 3,
                "This Markdown comment contains text that would end a block documentation comment"
            ));
            return last;
        }
        List<String> html = JavadocConversion.toHtml(lines);
        StringBuilder out = new StringBuilder("/**").append(terminator);
        for (String content : html) {
            out.append(base).append(" *").append(content.isEmpty() ? "" : " " + content).append(terminator);
        }
        out.append(base).append(" */");
        violations.add(Violation.repairable(
            layout,
            FORM,
            token.start(),
            token.start() + 3,
            "Documentation comments are written as '/** */' comments with HTML",
            List.of(new Edit(token.start(), tokens.get(last).end(), out.toString()))
        ));
        return last;
    }

    /**
     * The lines of a comment's text without the one space that follows each {@code *}.
     *
     * @param contents the text of each line
     */
    private static List<String> unmargined(List<String> contents) {
        List<String> lines = new ArrayList<>();
        for (String content : contents) {
            lines.add(content.startsWith(" ") ? content.substring(1) : content);
        }
        return lines;
    }

    /**
     * The text of each line of a <code>/**</code> comment, as it follows the asterisks of its margin, all of which
     * Javadoc strips: empty for an empty line, otherwise beginning with a space unless preformatted text begins right
     * after the asterisks. Blank lines at the start and the end are dropped. {@code null} when a line inside a
     * {@code <pre>} section has no {@code *}.
     *
     * @param comment the comment
     */
    private static List<String> contents(String comment) {
        String inner = comment.substring(3, comment.length() - 2);
        String[] raw = inner.split("\r\n|\r|\n", -1);
        List<String> contents = new ArrayList<>();
        boolean pre = false;
        for (int i = 0; i < raw.length; i++) {
            String line = raw[i];
            String content;
            if (i == 0) {
                String first = line.strip();
                content = stripAsterisks(raw.length == 1 ? stripTrailingAsterisks(first) : first);
                content = content.isEmpty() ? "" : " " + content;
            } else {
                String rest = line.stripLeading();
                if (i == raw.length - 1) {
                    rest = stripTrailingAsterisks(rest.stripTrailing());
                }
                if (rest.startsWith("*")) {
                    int stars = 0;
                    while (stars < rest.length() && rest.charAt(stars) == '*') {
                        stars++;
                    }
                    content = rest.substring(stars);
                    if (!pre && !content.isEmpty() && !Character.isWhitespace(content.charAt(0))) {
                        content = " " + content;
                    }
                } else if (rest.isEmpty()) {
                    content = "";
                } else if (pre) {
                    return null;
                } else {
                    content = " " + rest;
                }
            }
            content = content.stripTrailing();
            contents.add(content);
            int open = content.lastIndexOf("<pre");
            int close = content.lastIndexOf("</pre>");
            if (open >= 0 || close >= 0) {
                pre = open > close;
            }
        }
        while (!contents.isEmpty() && contents.get(0).isBlank()) {
            contents.remove(0);
        }
        while (!contents.isEmpty() && contents.get(contents.size() - 1).isBlank()) {
            contents.remove(contents.size() - 1);
        }
        return contents;
    }

    /**
     * Text without the asterisks that begin it, as on a comment's first line after {@code /**}.
     *
     * @param text the text
     *
     * @return the text without leading asterisks, stripped
     */
    private static String stripAsterisks(String text) {
        int k = 0;
        while (k < text.length() && text.charAt(k) == '*') {
            k++;
        }
        return text.substring(k).strip();
    }

    /**
     * Text without the asterisks that end it before the comment's end, as a decorative row of asterisks does.
     *
     * @param text the text
     *
     * @return the text without trailing asterisks, stripped
     */
    private static String stripTrailingAsterisks(String text) {
        int k = text.length();
        while (k > 1 && text.charAt(k - 1) == '*') {
            k--;
        }
        return text.substring(0, k).stripTrailing();
    }

    /**
     * A documentation comment of a method, constructor, class, interface, or record has a {@code @param} tag for each
     * parameter, record component, and type parameter, and a {@code @throws} or {@code @exception} tag for each
     * exception the declaration's {@code throws} clause names, whatever the declaration's visibility. Repair cannot write
     * what a parameter means, so each missing tag is reported for a person to add. A method marked {@code @Override}, or
     * whose comment uses {@code {@inheritDoc}}, inherits its tags and is not judged; nor is a declaration without a
     * documentation comment.
     */
    private static List<Violation> tags(Layout layout) {
        if (!layout.config().javadocTags()) {
            return List.of();
        }
        SourceModel model = layout.model();
        List<Violation> violations = new ArrayList<>();
        new TreeScanner<Void, Void>() {
            @Override
            public Void visitMethod(MethodTree method, Void unused) {
                List<String> names = new ArrayList<>();
                for (VariableTree parameter : method.getParameters()) {
                    names.add(parameter.getName().toString());
                }
                if (!overrides(method) && !isCompactConstructor(model, method)) {
                    check(layout, method, names, method.getTypeParameters(), method.getThrows(), violations);
                }
                return super.visitMethod(method, unused);
            }

            @Override
            public Void visitClass(ClassTree type, Void unused) {
                List<String> names = type.getKind() == Tree.Kind.RECORD ? recordComponents(layout, type) : List.of();
                check(layout, type, names, type.getTypeParameters(), List.of(), violations);
                return super.visitClass(type, unused);
            }
        }.scan(model.unit(), null);
        violations.sort((a, b) -> Integer.compare(a.finding().start(), b.finding().start()));
        return violations;
    }

    /**
     * Reports each tag that a declaration's documentation comment owes but lacks.
     *
     * @param layout the file's layout
     * @param declaration the declaration
     * @param parameters the names of its parameters or record components
     * @param typeParameters its type parameters
     * @param thrown the exceptions its {@code throws} clause names
     * @param violations the violations to add to
     */
    private static void check(
        Layout layout,
        Tree declaration,
        List<String> parameters,
        List<? extends TypeParameterTree> typeParameters,
        List<? extends ExpressionTree> thrown,
        List<Violation> violations
    ) {
        SourceModel model = layout.model();
        if (model.element(declaration) == null) {
            return;
        }
        Token doc = docComment(model, model.firstToken(declaration));
        if (doc == null) {
            return;
        }
        String text = docText(model, doc);
        if (text.isBlank() || text.contains("{@inheritDoc}")) {
            return;
        }
        Set<String> params = new LinkedHashSet<>();
        Set<String> exceptions = new LinkedHashSet<>();
        for (String line : text.split("\n")) {
            String stripped = line.strip();
            Matcher param = PARAM.matcher(stripped);
            if (param.find()) {
                params.add(param.group(1).replaceAll("\\s", ""));
            }
            Matcher exception = THROWS.matcher(stripped);
            if (exception.find()) {
                exceptions.add(simpleName(exception.group(1)));
            }
        }
        List<String> missing = new ArrayList<>();
        for (String name : parameters) {
            if (!params.contains(name)) {
                missing.add("@param " + name);
            }
        }
        for (TypeParameterTree typeParameter : typeParameters) {
            String name = "<" + typeParameter.getName() + ">";
            if (!params.contains(name)) {
                missing.add("@param " + name);
            }
        }
        for (ExpressionTree exception : thrown) {
            String name = simpleName(exception.toString().replaceAll("<.*", ""));
            if (!exceptions.contains(name)) {
                missing.add("@throws " + name);
            }
        }
        for (String tag : missing) {
            violations.add(Violation.unrepairable(
                layout,
                TAGS,
                doc.start(),
                doc.start() + Math.min(3, doc.end() - doc.start()),
                "The documentation comment has no '" + tag + "' tag"
            ));
        }
    }

    /**
     * Whether a method is a record's compact canonical constructor, whose parameters javac makes from the record's
     * components without source of their own. Javadoc documents those parameters from the record's own {@code @param}
     * tags, so the constructor owes none.
     *
     * @param model the file
     * @param method a method
     *
     * @return whether it is a compact constructor
     */
    private static boolean isCompactConstructor(SourceModel model, MethodTree method) {
        return (
            method.getReturnType() == null && !method.getParameters().isEmpty()
            && method.getParameters().stream().allMatch(parameter -> model.element(parameter) == null)
        );
    }

    /**
     * The simple name of a type, as a {@code @throws} tag may write it.
     *
     * @param name a simple or qualified name
     *
     * @return the simple name
     */
    private static String simpleName(String name) {
        int dot = name.lastIndexOf('.');
        return dot < 0 ? name : name.substring(dot + 1);
    }

    /**
     * Whether a method is marked {@code @Override}, and so inherits its documentation's tags.
     *
     * @param method the method
     *
     * @return whether it overrides
     */
    private static boolean overrides(MethodTree method) {
        for (AnnotationTree annotation : method.getModifiers().getAnnotations()) {
            String name = annotation.getAnnotationType().toString();
            if (name.equals("Override") || name.equals("java.lang.Override")) {
                return true;
            }
        }
        return false;
    }

    /**
     * The names of a record's components, read from the header after the record's own name token. The component names
     * are those before each comma and the closing parenthesis, at the header's own level.
     *
     * @param layout the file's layout
     * @param record the record
     */
    private static List<String> recordComponents(Layout layout, ClassTree record) {
        var element = layout.model().element(record);
        // Defensive decision: javac positions written records. A missing record span cannot supply component
        // documentation names.
        if (element == null) {
            // Unreachable defensive path: Gap parsing could not consume the written record without an indexed span.
            return List.of();
        }
        Token token = (
            element.tokens().stream().filter(part -> part.role() == Role.NAME)
            .findFirst().map(layout::next).orElse(null)
        );
        List<String> names = new ArrayList<>();
        // Defensive decision: A record without a header lead cannot supply component names.
        if (token == null) {
            // Unreachable defensive path: The record name is followed by type parameters or its mandatory header.
            return names;
        }
        if (token.value().equals("<")) {
            Layout.Block parameters = layout.opened(token);
            // Defensive decision: A partial type parameter list cannot locate the record header.
            if (parameters == null) {
                // Unreachable defensive path: Layout pairs the type parameter delimiters recognized by the grammar.
                return names;
            }
            token = layout.next(parameters.close());
        }
        // Defensive decision: A record header is present and paired in accepted source. Without it there are no
        // verified component names.
        if (token == null || !token.value().equals("(") || layout.opened(token) == null) {
            // Unreachable defensive path: The record grammar requires paired parentheses after optional type parameters.
            return names;
        }
        Token close = layout.opened(token).close();
        Token previous = null;
        for (Token next = layout.next(token); next != close; next = layout.next(next)) {
            // Defensive decision: Stop safely if a changed header cannot be traversed.
            if (next == null) {
                // Unreachable defensive path: The header closer is later in the same significant token sequence.
                return names;
            }
            if (layout.opened(next) != null) {
                previous = layout.opened(next).close();
                next = previous;
                continue;
            }
            if (next.value().equals(",")) {
                // Defensive decision: Do not infer a name from an incomplete component.
                if (previous == null || previous.kind() != TokenKind.IDENTIFIER) {
                    // Unreachable defensive path: Before each header separator, the record grammar consumes a name.
                    previous = next;
                    continue;
                }
                names.add(previous.value());
            }
            previous = next;
        }
        if (previous == null) {
            return names;
        }
        // Defensive decision: An unexpected token must not become a component name.
        if (previous.kind() != TokenKind.IDENTIFIER) {
            // Unreachable defensive path: A nonempty record header ends with its final component's identifier.
            return names;
        }
        names.add(previous.value());
        return names;
    }

    /**
     * The documentation comment of a declaration: the last <code>/**</code> comment, or run of {@code ///} lines, before its first
     * token with only whitespace and other comments between, as javac takes it.
     *
     * @param model the file's source model
     * @param first the first token
     */
    static Token docComment(SourceModel model, Token first) {
        for (int k = first.index() - 1; k >= 0; k--) {
            Token token = model.tokens().get(k);
            if (
                token.kind() == TokenKind.DOC_COMMENT && token.end() - token.start() >= 5
                || token.kind() == TokenKind.MARKDOWN_COMMENT
            ) {
                return token;
            }
            if (!token.kind().isTrivia()) {
                return null;
            }
        }
        return null;
    }

    /**
     * The text of a documentation comment without its markers: for {@code ///} lines, the whole run the token ends.
     *
     * @param model the file's source model
     * @param doc the documentation comment
     */
    private static String docText(SourceModel model, Token doc) {
        if (doc.kind() == TokenKind.DOC_COMMENT) {
            // Invariant: docComment already checks the token length. A shorter comment would need to return an empty
            // body.
            assert doc.end() - doc.start() >= 5 : "The selected block documentation comment has both delimiters";
            StringBuilder text = new StringBuilder();
            String body = model.text().substring(doc.start() + 3, doc.end() - 2);
            for (String line : body.split("\r\n|\r|\n")) {
                String rest = line.stripLeading();
                text.append(rest.startsWith("*") ? rest.substring(1) : rest).append('\n');
            }
            return text.toString();
        }
        List<String> lines = new ArrayList<>();
        for (int k = doc.index(); k >= 0; k--) {
            Token token = model.tokens().get(k);
            if (token.kind() == TokenKind.MARKDOWN_COMMENT) {
                lines.add(0, model.text().substring(token.start() + 3, token.end()));
            } else if (token.kind() != TokenKind.WHITESPACE && token.kind() != TokenKind.LINE_TERMINATOR) {
                break;
            }
        }
        return String.join("\n", lines) + "\n";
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
