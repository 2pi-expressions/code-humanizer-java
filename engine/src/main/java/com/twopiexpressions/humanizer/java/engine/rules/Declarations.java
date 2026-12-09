// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.engine.rules;

import com.sun.source.tree.AnnotatedTypeTree;
import com.sun.source.tree.ArrayTypeTree;
import com.sun.source.tree.BlockTree;
import com.sun.source.tree.CatchTree;
import com.sun.source.tree.ClassTree;
import com.sun.source.tree.CompilationUnitTree;
import com.sun.source.tree.ForLoopTree;
import com.sun.source.tree.ImportTree;
import com.sun.source.tree.LambdaExpressionTree;
import com.sun.source.tree.MemberSelectTree;
import com.sun.source.tree.MethodTree;
import com.sun.source.tree.Tree;
import com.sun.source.tree.VariableTree;
import com.sun.source.util.TreeScanner;
import com.twopiexpressions.humanizer.java.engine.Configuration;
import com.twopiexpressions.humanizer.java.engine.Layout;
import com.twopiexpressions.humanizer.java.engine.Rule;
import com.twopiexpressions.humanizer.java.engine.Violation;
import com.twopiexpressions.humanizer.java.syntax.Edit;
import com.twopiexpressions.humanizer.java.syntax.Element;
import com.twopiexpressions.humanizer.java.syntax.Role;
import com.twopiexpressions.humanizer.java.syntax.SourceModel;
import com.twopiexpressions.humanizer.java.syntax.Token;
import com.twopiexpressions.humanizer.java.syntax.TokenKind;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Function;

/**
 * The declaration rules of slice E6: the order of modifiers (guideline 12), and three rules that repair leaves to
 * people: one variable per declaration, a top-level type named after its file, and no star imports.
 */
public final class Declarations {

    /**
     * The modifiers of a run follow the customary order (guideline 12).
     */
    public static final String MODIFIER_ORDER = "modifier-order";

    /**
     * A declaration declares one variable.
     */
    public static final String SINGLE_DECLARATION = "single-declaration";

    /**
     * A top-level type is named after its file.
     */
    public static final String TYPE_NAME = "top-level-type-name";

    /**
     * An import names a type or a member, not everything in a package or type.
     */
    public static final String STAR_IMPORT = "star-import";

    /**
     * Overloads follow each other: no other member separates methods of the same name, or constructors.
     */
    public static final String OVERLOADS = "overloads-together";

    /**
     * Imports follow Google's order: static imports, then the others, each block in ASCII order of names.
     */
    public static final String IMPORT_ORDER = "import-order";

    /**
     * A blank line separates the last import from the first top-level type and its leading comments.
     */
    public static final String IMPORT_SEPARATION = "import-separation";

    /**
     * An annotation spread across lines shares neither its first nor its last line with other code.
     */
    public static final String ANNOTATION_LINE = "annotation-line";

    /**
     * Array brackets belong to the type, as in {@code String[] args}, not to the name.
     */
    public static final String ARRAY_TYPE_STYLE = "array-type-style";

    /**
     * The modifier productions of the Java Language Specification, merged.
     */
    static final List<String> ORDER = List.of(
        "public", "protected", "private", "abstract", "default", "static", "final", "sealed", "non-sealed", "transient",
        "volatile", "synchronized", "native", "strictfp"
    );

    /**
     * The modifiers of a module's {@code requires} (JLS §7.7.1).
     */
    static final List<String> REQUIRES_ORDER = List.of("transitive", "static");

    /**
     * Not instantiable: static members only.
     */
    private Declarations() {
        // Static members only.
    }

    /**
     * The rules, in order.
     *
     * @return the rules
     */
    public static List<Rule> rules() {
        return List.of(
            rule(MODIFIER_ORDER, Declarations::modifierOrder),
            rule(ANNOTATION_LINE, Declarations::annotationLines),
            rule(SINGLE_DECLARATION, Declarations::singleDeclaration),
            rule(ARRAY_TYPE_STYLE, Declarations::arrayTypeStyle),
            rule(TYPE_NAME, Declarations::typeName),
            rule(STAR_IMPORT, Declarations::starImports),
            rule(IMPORT_ORDER, Declarations::importOrder),
            rule(IMPORT_SEPARATION, Declarations::importSeparation),
            rule(OVERLOADS, Declarations::overloads)
        );
    }

    /**
     * Each contiguous run of modifiers follows the customary order. Annotations between modifiers end a run, and repair
     * never moves a modifier past an annotation. Repair swaps the modifiers' words and keeps the whitespace between
     * them; a run that holds a comment is reported and not repaired.
     *
     * @param layout the file's layout
     */
    private static List<Violation> modifierOrder(Layout layout) {
        List<Violation> violations = new ArrayList<>();
        List<Token> run = new ArrayList<>();
        for (Token token : layout.significant()) {
            if (isModifier(token)) {
                // Defensive decision: Keep adjacent runs from different owners independent.
                if (!run.isEmpty() && run.get(0).owner() != token.owner()) {
                    // Unreachable defensive path: Separate modifiers spans have intervening declaration syntax.
                    check(layout, run, violations);
                    run.clear();
                }
                run.add(token);
                continue;
            }
            check(layout, run, violations);
            run.clear();
        }
        check(layout, run, violations);
        return violations;
    }

    /**
     * Whether a token is a modifier keyword.
     *
     * @param token a token
     *
     * @return whether it is one
     */
    private static boolean isModifier(Token token) {
        Tree.Kind owner = token.owner().kind();
        if (owner == Tree.Kind.MODIFIERS) {
            // Defensive decision: A different token directly owned by modifiers must stay put.
            if (token.role() != Role.MODIFIER) {
                // Unreachable defensive path: Modifier keywords own this role and annotation tokens own child spans.
                return false;
            }
            return true;
        }
        return owner.name().equals("REQUIRES") && REQUIRES_ORDER.contains(token.value());
    }

    /**
     * Reports a run of modifiers out of the customary order, with the edit that orders it in place, keeping the run's
     * whitespace and line breaks.
     *
     * @param layout the file's layout
     * @param run the run of modifiers, in order
     * @param violations the violations to add to
     */
    private static void check(Layout layout, List<Token> run, List<Violation> violations) {
        if (run.size() < 2) {
            return;
        }
        List<String> order = run.get(0).owner().kind() == Tree.Kind.MODIFIERS ? ORDER : REQUIRES_ORDER;
        List<Token> sorted = new ArrayList<>(run);
        sorted.sort((a, b) -> Integer.compare(rank(order, a), rank(order, b)));
        if (sorted.equals(run)) {
            return;
        }
        Token first = run.get(0);
        Token last = run.get(run.size() - 1);
        String message = "Modifiers follow the customary order: " + String.join(
            " ", sorted.stream().map(Token::value).toList()
        );
        boolean comment = false;
        for (int k = first.index() + 1; k < last.index(); k++) {
            comment |= layout.model().tokens().get(k).kind().isComment();
        }
        if (comment || run.stream().anyMatch(token -> !token.text().equals(token.value()))) {
            violations.add(Violation.unrepairable(layout, MODIFIER_ORDER, first.start(), last.end(), message));
            return;
        }
        List<Edit> edits = new ArrayList<>();
        for (int i = 0; i < run.size(); i++) {
            if (run.get(i) != sorted.get(i)) {
                edits.add(new Edit(run.get(i).start(), run.get(i).end(), sorted.get(i).text()));
            }
        }
        violations.add(Violation.repairable(layout, MODIFIER_ORDER, first.start(), last.end(), message, edits));
    }

    /**
     * An annotation spread across lines shares neither its first line with code before it, such as other annotations,
     * nor its last line with code after it. Comments may share them. An annotation that is the value of another
     * annotation's argument is part of that list instead (guideline 4).
     *
     * @param layout the file's layout
     */
    private static List<Violation> annotationLines(Layout layout) {
        List<Violation> violations = new ArrayList<>();
        collectAnnotations(layout, layout.model().root(), false, violations);
        return violations;
    }

    /**
     * Collects the annotation-line findings of an element and of the elements inside it. An annotation that is the
     * value of another annotation is not judged.
     *
     * @param layout the file's layout
     * @param element the element to look in
     * @param nested whether the element lies inside an annotation
     * @param violations the violations to add to
     */
    private static void collectAnnotations(Layout layout, Element element, boolean nested, List<Violation> violations) {
        boolean annotation = element.kind() == Tree.Kind.ANNOTATION || element.kind() == Tree.Kind.TYPE_ANNOTATION;
        if (annotation && !nested) {
            Token first = layout.model().firstToken(element.tree());
            Token last = layout.model().lastToken(element.tree());
            if (layout.lineOf(first) != layout.lineOf(last)) {
                List<Edit> edits = new ArrayList<>();
                String terminator = layout.model().lineTerminatorAt(first.start());
                Token before = layout.previous(first);
                boolean sharesBefore = before != null && layout.lineOf(before) == layout.lineOf(first);
                if (sharesBefore) {
                    int at = Lists.breakAfter(layout, before, first);
                    if (at >= 0) {
                        edits.add(new Edit(at, first.start(), terminator + layout.lineOf(first).indentation()));
                    }
                }
                Token after = layout.next(last);
                // Invariant: An accepted annotation is part of a declaration, type or expression and has a later
                // significant token. If a partial parse allowed EOF here, the annotation could only share before.
                assert after != null : "A written annotation has a significant successor";
                boolean sharesAfter = layout.lineOf(after) == layout.lineOf(last);
                if (sharesAfter) {
                    int at = Lists.breakAfter(layout, last, after);
                    if (at >= 0) {
                        edits.add(new Edit(at, after.start(), terminator + layout.lineOf(first).indentation()));
                    }
                }
                if (sharesBefore || sharesAfter) {
                    String message = "An annotation spread across lines has its first and last lines to itself";
                    violations.add(
                        edits.isEmpty()
                        ? Violation.unrepairable(layout, ANNOTATION_LINE, first.start(), first.end(), message)
                        : Violation.repairable(layout, ANNOTATION_LINE, first.start(), first.end(), message, edits)
                    );
                }
            }
        }
        for (Element child : element.children()) {
            collectAnnotations(layout, child, nested || annotation, violations);
        }
    }

    /**
     * A modifier's place in the customary order.
     *
     * @param order the order
     * @param token the modifier
     *
     * @return its place
     */
    private static int rank(List<String> order, Token token) {
        int rank = order.indexOf(token.value());
        // Defensive decision: Give a newly admitted spelling a stable fallback rank.
        if (rank < 0) {
            // Unreachable defensive path: The ordinary and requires modifier productions admit these same tables.
            return order.size();
        }
        return rank;
    }

    /**
     * A declaration declares one variable: {@code int a, b;} is reported at {@code b}. javac gives each variable of
     * such a declaration its own tree, sharing one modifiers tree, which is how they are recognized.
     *
     * <p>When the configuration splits declarations, repair gives each further variable a declaration of its own,
     * copying the text of the modifiers, annotations, and type. A comment between two variables stays with the variable
     * before it. A documentation comment before the declaration documents each of its variables, as javadoc shows
     * it, so each new declaration gets a copy. Not repaired: the initializer of a {@code for}; a declaration on one
     * line followed by a comment on that line, which may describe all its variables or only the last; and a
     * declaration whose copied text holds a comment.</p>
     *
     * @param layout the file's layout
     */
    private static List<Violation> singleDeclaration(Layout layout) {
        SourceModel model = layout.model();
        List<Violation> violations = new ArrayList<>();
        new TreeScanner<Void, Void>() {
            @Override
            public Void visitBlock(BlockTree block, Void unused) {
                check(block.getStatements());
                return super.visitBlock(block, unused);
            }

            @Override
            public Void visitClass(ClassTree type, Void unused) {
                check(type.getMembers());
                return super.visitClass(type, unused);
            }

            @Override
            public Void visitForLoop(ForLoopTree loop, Void unused) {
                check(loop.getInitializer(), false);
                return super.visitForLoop(loop, unused);
            }

            private void check(List<? extends Tree> trees) {
                check(trees, layout.config().splitDeclarations());
            }

            private void check(List<? extends Tree> trees, boolean split) {
                VariableTree head = null;
                for (int i = 1; i < trees.size(); i++) {
                    if (
                        trees.get(i) instanceof VariableTree variable && trees.get(
                            i - 1
                        ) instanceof VariableTree previous
                        && variable.getModifiers() == previous.getModifiers()
                    ) {
                        if (head == null || head.getModifiers() != variable.getModifiers()) {
                            head = previous;
                        }
                        Token name = nameToken(model, variable);
                        String message = "Each variable has a declaration of its own";
                        List<Edit> edits = split ? splitEdits(layout, head, variable, name) : null;
                        violations.add(
                            edits == null
                            ? Violation.unrepairable(layout, SINGLE_DECLARATION, name.start(), name.end(), message)
                            : Violation.repairable(layout, SINGLE_DECLARATION, name.start(), name.end(), message, edits)
                        );
                    }
                }
            }
        }.scan(model.unit(), null);
        return violations;
    }

    /**
     * The edit that ends the declaration before a further variable and begins its own: the comma becomes a semicolon,
     * and the variable's name is preceded by a copy of the text from the first variable's first token to its name.
     *
     * @param layout the file's layout
     * @param head the declaration's first variable
     * @param variable the variable
     * @param name the name
     */
    private static List<Edit> splitEdits(Layout layout, VariableTree head, VariableTree variable, Token name) {
        SourceModel model = layout.model();
        Token headFirst = model.firstToken(head);
        Token headName = nameToken(model, head);
        Token comma = layout.previous(name);
        // Defensive decision: The grammar supplies the previous comma. If the group model changes, refuse an unanchored
        // split.
        if (comma == null || !comma.value().equals(",")) {
            // Unreachable defensive path: The declarator grammar consumes a comma directly before each later name.
            return null;
        }
        for (int k = headFirst.index(); k < headName.index(); k++) {
            if (model.tokens().get(k).kind().isComment()) {
                return null;
            }
        }
        Layout.Line line = layout.lineOf(headFirst);
        Token end = model.lastToken(variable);
        while (!end.value().equals(";")) {
            end = layout.next(end);
            // Invariant: Every admitted split declaration has a semicolon. Supporting an incomplete group would
            // require stopping the terminator scan at EOF and leaving the boundary untouched.
            assert end != null : "A splittable declaration ends at a significant semicolon";
        }
        if (layout.lineOf(headFirst) == layout.lineOf(end)) {
            for (int k = end.index() + 1; k < model.tokens().size(); k++) {
                Token after = model.tokens().get(k);
                if (after.kind() == TokenKind.LINE_TERMINATOR) {
                    break;
                }
                if (after.kind().isComment()) {
                    return null;
                }
            }
        }
        String prefix = layout.text().substring(headFirst.start(), headName.start());
        StringBuilder between = new StringBuilder();
        boolean lineBreak = false;
        for (int k = comma.index() + 1; k < name.index(); k++) {
            Token trivia = model.tokens().get(k);
            lineBreak |= trivia.kind() == TokenKind.LINE_TERMINATOR;
            between.append(trivia.text());
        }
        String terminator = model.lineTerminatorAt(comma.start());
        String indentation = (
            lineBreak ? between.substring(between.lastIndexOf(terminator) + terminator.length()) : line.indentation()
        );
        // A documentation comment before the group documents each of its variables, as javadoc shows it, so each new
        // declaration gets a copy and keeps its documentation.
        Token doc = Javadoc.docComment(model, headFirst);
        String documentation = (
            doc == null
            ? ""
            : documentationCopy(layout, doc, indentation) + terminator + indentation
        );
        String replacement = (
            lineBreak
            ? ";" + between + documentation + prefix
            : ";" + between.toString().stripTrailing() + terminator + indentation + documentation + prefix
        );
        return List.of(new Edit(comma.start(), name.start(), replacement));
    }

    /**
     * The source of a documentation comment, a <code>/** *&#47;</code> comment or a run of {@code ///} lines,
     * re-indented from its own line's indentation to another.
     *
     * @param layout the file's layout
     * @param doc the documentation comment, the last line of a {@code ///} run
     * @param indentation the indentation of the declaration the copy precedes
     *
     * @return the comment's source, without a trailing line terminator
     */
    private static String documentationCopy(Layout layout, Token doc, String indentation) {
        SourceModel model = layout.model();
        Token first = doc;
        if (doc.kind() == TokenKind.MARKDOWN_COMMENT) {
            // The run continues over its lines' indentation and terminators, and ends at a blank line or other code. A
            // field's documentation follows the opening brace of its class, so the walk ends before the file's start.
            int terminators = 0;
            for (int k = doc.index() - 1; terminators < 2; k--) {
                Token token = model.tokens().get(k);
                if (token.kind() == TokenKind.MARKDOWN_COMMENT) {
                    first = token;
                    terminators = 0;
                } else if (token.kind() == TokenKind.LINE_TERMINATOR) {
                    terminators++;
                } else if (token.kind() != TokenKind.WHITESPACE) {
                    break;
                }
            }
        }
        String terminator = model.lineTerminatorAt(first.start());
        String original = layout.lineOf(first).indentation();
        return layout.text().substring(first.start(), doc.end()).replace(
            terminator + original, terminator + indentation
        );
    }

    /**
     * Array brackets belong to the type: {@code String[] args}, not {@code String args[]}. When every variable of a
     * declaration has the same brackets after its name, repair moves them to the shared type: {@code int a[], b[]}
     * becomes {@code int[] a, b}. Variables of different dimensions in one declaration, as in {@code String[] a, b[]},
     * are allowed only when the configuration allows them; otherwise repair splits the declaration, and each part then
     * gets its brackets moved. Brackets with an annotation or a comment between them are reported and left alone.
     *
     * @param layout the file's layout
     */
    private static List<Violation> arrayTypeStyle(Layout layout) {
        DeclarationScanner scanner = new DeclarationScanner(layout);
        scanner.scan(layout.model().unit(), null);
        scanner.violations.sort((a, b) -> Integer.compare(a.finding().start(), b.finding().start()));
        return scanner.violations;
    }

    /**
     * Visits every variable declaration for {@link #arrayTypeStyle}: the declarations of blocks, types, and
     * {@code for} initializers, whose variables can share one type, and parameters, which each declare one.
     */
    private static final class DeclarationScanner extends TreeScanner<Void, Void> {

        /**
         * The file's layout.
         */
        private final Layout layout;

        /**
         * The findings so far.
         */
        private final List<Violation> violations = new ArrayList<>();

        /**
         * Prepares a scan of one file.
         *
         * @param layout the file's layout
         */
        DeclarationScanner(Layout layout) {
            this.layout = layout;
        }

        @Override
        public Void visitBlock(BlockTree block, Void unused) {
            group(block.getStatements(), true);
            return super.visitBlock(block, unused);
        }

        @Override
        public Void visitClass(ClassTree type, Void unused) {
            group(type.getMembers(), true);
            return super.visitClass(type, unused);
        }

        @Override
        public Void visitForLoop(ForLoopTree loop, Void unused) {
            group(loop.getInitializer(), false);
            return super.visitForLoop(loop, unused);
        }

        @Override
        public Void visitMethod(MethodTree method, Void unused) {
            for (VariableTree parameter : method.getParameters()) {
                checkGroup(layout, List.of(parameter), false, violations);
            }
            return super.visitMethod(method, unused);
        }

        @Override
        public Void visitLambdaExpression(LambdaExpressionTree lambda, Void unused) {
            for (VariableTree parameter : lambda.getParameters()) {
                checkGroup(layout, List.of(parameter), false, violations);
            }
            return super.visitLambdaExpression(lambda, unused);
        }

        @Override
        public Void visitCatch(CatchTree handler, Void unused) {
            checkGroup(layout, List.of(handler.getParameter()), false, violations);
            return super.visitCatch(handler, unused);
        }

        /**
         * Checks each declaration among a sequence of statements or members. javac gives the variables of one
         * declaration the same modifiers tree, which tells where a declaration ends.
         *
         * @param trees the statements or members
         * @param splittable whether a declaration may be split into several
         */
        private void group(List<? extends Tree> trees, boolean splittable) {
            List<VariableTree> current = new ArrayList<>();
            for (Tree tree : trees) {
                if (
                    tree instanceof VariableTree variable && !current.isEmpty() && current.get(
                        0
                    ).getModifiers() == variable.getModifiers()
                ) {
                    current.add(variable);
                    continue;
                }
                if (!current.isEmpty()) {
                    checkGroup(layout, current, splittable, violations);
                }
                current.clear();
                if (tree instanceof VariableTree variable) {
                    current.add(variable);
                }
            }
            if (!current.isEmpty()) {
                checkGroup(layout, current, splittable, violations);
            }
        }
    }

    /**
     * Checks the array brackets of one declaration's variables, which share their type.
     *
     * @param layout the file's layout
     * @param group the variables of one declaration
     * @param splittable whether this context permits separate declarations
     * @param violations the violations to add to
     */
    private static void checkGroup(
        Layout layout, List<VariableTree> group, boolean splittable, List<Violation> violations
    ) {
        SourceModel model = layout.model();
        List<Token> names = new ArrayList<>();
        List<Token[]> brackets = new ArrayList<>();
        int dimensions = -1;
        boolean mixed = false;
        boolean blocked = false;
        for (VariableTree variable : group) {
            if (model.element(variable) == null) {
                return;
            }
            Token name = nameToken(model, variable);
            names.add(name);
            Token[] after = bracketsAfter(layout, name);
            brackets.add(after);
            int count = after == null ? 0 : after.length / 2;
            if (after == null ? hasBracketsAfter(layout, name) : hasAnnotatedDimension(variable.getType())) {
                blocked = true;
            }
            if (dimensions < 0) {
                dimensions = count;
            } else if (dimensions != count) {
                mixed = true;
            }
        }
        if (mixed) {
            if (!layout.config().mixedArrayDeclarations()) {
                violations.add(mixedDimensions(layout, group, names, splittable));
            }
            return;
        }
        if (dimensions <= 0 && !blocked) {
            return;
        }
        Token first = names.get(0);
        String message = "Array brackets belong to the type, not to the name";
        Token typeEnd = layout.previous(first);
        if (blocked) {
            violations.add(Violation.unrepairable(layout, ARRAY_TYPE_STYLE, first.start(), first.end(), message));
            return;
        }
        // Invariant: A variable with a written dimension has a preceding type. If absent, report without inserting
        // brackets.
        assert typeEnd != null : "A written array declaration has a type before the name";
        List<Edit> edits = new ArrayList<>();
        edits.add(Edit.insert(typeEnd.end(), "[]".repeat(dimensions)));
        for (int i = 0; i < names.size(); i++) {
            Token[] after = brackets.get(i);
            edits.add(new Edit(names.get(i).end(), after[after.length - 1].end(), ""));
        }
        violations.add(Violation.repairable(layout, ARRAY_TYPE_STYLE, first.start(), first.end(), message, edits));
    }

    /**
     * Reports a declaration whose variables have different array dimensions. Where declarations can be split, repair
     * gives each later variable a declaration of its own.
     *
     * @param layout the file's layout
     * @param group the variables of one declaration
     * @param names their name tokens
     * @param splittable whether this context permits separate declarations
     *
     * @return the finding, repairable when every variable can be split off
     */
    private static Violation mixedDimensions(
        Layout layout, List<VariableTree> group, List<Token> names, boolean splittable
    ) {
        Token second = names.get(1);
        String message = "The variables of one declaration have the same array dimensions";
        List<Edit> edits = new ArrayList<>();
        if (splittable) {
            for (int i = 1; i < group.size(); i++) {
                List<Edit> split = splitEdits(layout, group.get(0), group.get(i), names.get(i));
                if (split == null) {
                    edits.clear();
                    break;
                }
                edits.addAll(split);
            }
        }
        return (
            edits.isEmpty()
            ? Violation.unrepairable(layout, ARRAY_TYPE_STYLE, second.start(), second.end(), message)
            : Violation.repairable(layout, ARRAY_TYPE_STYLE, second.start(), second.end(), message, edits)
        );
    }

    /**
     * Whether moving a declarator's brackets could change which array level an annotation applies to.
     * Java places a declarator's dimensions before those written with the type.
     *
     * @param type the type of the declaration
     */
    private static boolean hasAnnotatedDimension(Tree type) {
        while (type instanceof ArrayTypeTree array) {
            type = array.getType();
        }
        return type instanceof AnnotatedTypeTree annotated && annotated.getUnderlyingType() instanceof ArrayTypeTree;
    }

    /**
     * The pairs of brackets right after a name, as {@code [}, {@code ]} tokens in turn, with only spaces between them
     * and the name, or {@code null} when there are none or something else lies between them.
     *
     * @param layout the file's layout
     * @param name the name
     */
    private static Token[] bracketsAfter(Layout layout, Token name) {
        List<Token> found = new ArrayList<>();
        Token previous = name;
        for (Token token = layout.next(name);; token = layout.next(token)) {
            // Invariant: A written declarator has a boundary after its name and each dimension. A partial sequence
            // could only keep the dimensions already found.
            assert token != null : "A declarator has a following significant token";
            if (!token.value().equals("[")) {
                break;
            }
            Token close = layout.next(token);
            // Defensive decision: Refuse to move malformed brackets.
            if (close == null || !close.value().equals("]")) {
                // Unreachable defensive path: The written dimension production consumes an empty bracket pair.
                return null;
            }
            if (!onlySpaces(layout, previous, token) || !onlySpaces(layout, token, close)) {
                return null;
            }
            found.add(token);
            found.add(close);
            previous = close;
            token = close;
        }
        return found.isEmpty() ? null : found.toArray(new Token[0]);
    }

    /**
     * Whether brackets or an annotation of a dimension follow a name, in any form.
     *
     * @param layout the file's layout
     * @param name the name
     */
    private static boolean hasBracketsAfter(Layout layout, Token name) {
        Token next = layout.next(name);
        // Invariant: A written declarator has a successor. Without one it could not have a following dimension.
        assert next != null : "A declared name is followed by a significant boundary";
        if (next.value().equals("[")) {
            return true;
        }
        if (!next.value().equals("@")) {
            return false;
        }
        // Defensive decision: A declaration modifier is not a dimension annotation.
        if (next.owner().kind() == Tree.Kind.MODIFIERS) {
            // Unreachable defensive path: The dimension's at sign belongs to the annotation's own child span.
            return false;
        }
        return true;
    }

    /**
     * Whether only spaces lie between two tokens.
     *
     * @param layout the file's layout
     * @param from the token before
     * @param to the token after
     *
     * @return whether only spaces, or nothing, lie between
     */
    private static boolean onlySpaces(Layout layout, Token from, Token to) {
        for (int k = from.index() + 1; k < to.index(); k++) {
            if (layout.model().tokens().get(k).kind() != TokenKind.WHITESPACE) {
                return false;
            }
        }
        return true;
    }

    /**
     * The name of a variable that shares its declaration: the first significant token of its own span.
     *
     * @param model the file's source model
     * @param variable the variable
     */
    private static Token nameToken(SourceModel model, VariableTree variable) {
        String name = variable.getName().toString();
        if (name.isEmpty()) {
            name = "_";
        }
        // Defensive decision: A name absent from its token index needs the original first-token fallback.
        for (Token token : model.element(variable).tokens()) {
            if (token.value().equals(name)) {
                return token;
            }
        }
        // Unreachable defensive path: Each admitted variable grammar gives the variable its written name token.
        return model.firstToken(variable);
    }

    /**
     * A top-level type is named after its file, when the file's name is known and is a Java file's.
     *
     * @param layout the file's layout
     */
    private static List<Violation> typeName(Layout layout) {
        SourceModel model = layout.model();
        String expected = unitName(model.unit());
        if (expected == null) {
            return List.of();
        }
        List<Violation> violations = new ArrayList<>();
        for (Tree declaration : model.unit().getTypeDecls()) {
            if (declaration instanceof ClassTree type && !type.getSimpleName().contentEquals(expected)) {
                Token first = model.firstToken(type);
                violations.add(Violation.unrepairable(
                    layout,
                    TYPE_NAME,
                    first.start(),
                    first.end(),
                    "A top-level type not named after its file, '" + expected + "', belongs in a file of its own"
                ));
            }
        }
        return violations;
    }

    /**
     * The file's name without {@code .java}, or {@code null} when it is not a Java identifier's file.
     *
     * @param unit the file's tree
     */
    static String unitName(CompilationUnitTree unit) {
        String name = unit.getSourceFile().getName().replace('\\', '/');
        name = name.substring(name.lastIndexOf('/') + 1);
        if (!name.endsWith(".java")) {
            return null;
        }
        name = name.substring(0, name.length() - ".java".length());
        if (
            name.isEmpty() || !Character.isJavaIdentifierStart(name.charAt(0)) || !name.chars().allMatch(
                Character::isJavaIdentifierPart
            )
        ) {
            return null;
        }
        return name;
    }

    /**
     * Imports follow the order of Google's Java style: all static imports in one block, then all other imports in
     * another, separated by one blank line when both exist, with no other blank lines among them, and within each
     * block in ASCII order of the imported names. Repair rewrites the imports in that order, each as written. Imports
     * with a comment or anything else between them are reported and left alone, since a comment's place among them
     * may be meaningful. When the first import shares a line with the end of a multiline token, subsequent imports
     * start at the top-level margin. A file with module imports is not judged: the style does not place them.
     *
     * @param layout the file's layout
     */
    private static List<Violation> importOrder(Layout layout) {
        SourceModel model = layout.model();
        List<? extends ImportTree> imports = model.unit().getImports();
        if (imports.isEmpty()) {
            return List.of();
        }
        List<ImportEntry> entries = importEntries(layout, imports);
        if (entries == null) {
            return List.of();
        }
        Token start = model.firstToken(imports.get(0));
        Token end = model.lastToken(imports.get(imports.size() - 1));
        String expected = orderedImports(layout, entries, start);
        if (model.text().substring(start.start(), end.end()).equals(expected)) {
            return List.of();
        }
        String message = (
            "Imports are ordered: static imports first, then the others, each block in ASCII order of names, "
            + "with one blank line between the blocks and none elsewhere"
        );
        return List.of(
            separated(model, imports, start, end)
            ? Violation.unrepairable(layout, IMPORT_ORDER, start.start(), end.end(), message)
            : Violation.repairable(
                layout,
                IMPORT_ORDER,
                start.start(),
                end.end(),
                message,
                List.of(new Edit(start.start(), end.end(), expected))
            )
        );
    }

    /**
     * One import as {@link #importOrder} orders it.
     *
     * @param statik whether it is a static import
     * @param name the imported name
     * @param text the import as written, from {@code import} to its semicolon
     */
    private record ImportEntry(boolean statik, String name, String text) {
    }

    /**
     * Reads each import with its name and text.
     *
     * @param layout
     *     the file's layout
     *
     * @param imports
     *     the file's imports
     *
     * @return
     *     the entries in their written order, or {@code null} when the file has a module import, which the style does
     *     not place
     */
    private static List<ImportEntry> importEntries(Layout layout, List<? extends ImportTree> imports) {
        SourceModel model = layout.model();
        List<ImportEntry> entries = new ArrayList<>();
        for (ImportTree declaration : imports) {
            // Defensive decision: Written imports are indexed. If a new compiler omits one, do not reorder the
            // remaining block.
            if (model.element(declaration) == null) {
                // Unreachable defensive path: Gap parsing cannot consume a written import without its indexed span.
                return null;
            }
            Token first = model.firstToken(declaration);
            Token second = layout.next(first);
            // Invariant: An accepted import has a target after its keyword. A partial import would have to be left
            // out of the ordering pass.
            assert second != null : "A written import has a target";
            if (second.value().equals("module")) {
                Token third = layout.next(second);
                // Invariant: The module spelling starts a qualified name or a module import. If this changed,
                // the ordering pass would have to decline the incomplete import.
                assert third != null : "A module spelling in an import has a significant successor";
                // Invariant: Java requires a module name or a qualified type after this token. A bare import would need
                // its own rule.
                assert !third.value().equals(";") : "An accepted import cannot end immediately after module";
                if (!third.value().equals(".")) {
                    return null;
                }
            }
            Token last = model.lastToken(declaration);
            entries.add(new ImportEntry(
                declaration.isStatic(),
                declaration.getQualifiedIdentifier().toString(),
                model.text().substring(first.start(), last.end())
            ));
        }
        return entries;
    }

    /**
     * Writes the imports in order: static imports first, then the others, each block sorted by name, one import per
     * line at the first import's indentation, with one blank line between the blocks.
     *
     * @param layout the file's layout
     * @param entries the imports
     * @param start the first import's first token
     *
     * @return the ordered imports, from the first one's {@code import} to the last one's semicolon
     */
    private static String orderedImports(Layout layout, List<ImportEntry> entries, Token start) {
        Layout.Line firstLine = layout.lineOf(start);
        String indentation = firstLine.insideToken() ? "" : firstLine.indentation();
        String terminator = layout.model().lineTerminatorAt(start.start());
        String blank = layout.config().blankLines() == Configuration.BlankLines.INDENTED ? indentation : "";
        List<ImportEntry> sorted = new ArrayList<>(entries);
        sorted.sort(Comparator.comparing((ImportEntry entry) -> !entry.statik()).thenComparing(ImportEntry::name));
        StringBuilder expected = new StringBuilder();
        for (int i = 0; i < sorted.size(); i++) {
            if (i > 0) {
                expected.append(terminator);
                if (sorted.get(i - 1).statik() && !sorted.get(i).statik()) {
                    expected.append(blank).append(terminator);
                }
                expected.append(indentation);
            }
            expected.append(sorted.get(i).text());
        }
        return expected.toString();
    }

    /**
     * Whether a comment or anything other than the imports and whitespace lies among them, so that reordering could
     * move it.
     *
     * @param model the file's source model
     * @param imports the file's imports
     * @param start the first import's first token
     * @param end the last import's last token
     *
     * @return whether the imports are separated
     */
    private static boolean separated(
        SourceModel model, List<? extends ImportTree> imports, Token start, Token end
    ) {
        boolean blocked = false;
        for (int k = start.index(); k <= end.index(); k++) {
            Token token = model.tokens().get(k);
            blocked |= token.kind().isComment() || !token.kind().isTrivia() && !inImport(token, imports, model);
        }
        return blocked;
    }

    /**
     * Separates the import block from the first type. A trailing import comment stays with the import, while
     * the type's leading comments and annotations stay with the type.
     *
     * @param layout the file's layout
     *
     * @return the finding when the import block and first type are unseparated
     */
    private static List<Violation> importSeparation(Layout layout) {
        SourceModel model = layout.model();
        List<? extends ImportTree> imports = model.unit().getImports();
        if (imports.isEmpty()) {
            return List.of();
        }
        ImportTree lastImport = imports.get(imports.size() - 1);
        // Defensive decision: The parser positions the last written import. Without that boundary do not separate the
        // type.
        if (model.element(lastImport) == null) {
            // Unreachable defensive path: Gap parsing cannot consume the final written import without its indexed span.
            return List.of();
        }
        for (Tree type : model.unit().getTypeDecls()) {
            if (type instanceof ClassTree && model.element(type) != null) {
                return separateType(layout, model.lastToken(lastImport), model.firstToken(type));
            }
        }
        return List.of();
    }

    /**
     * Inserts a line before a type's first line, or splits the whitespace when the final import and type share a line.
     *
     * @param layout the file's layout
     * @param lastImport the last token of the last import
     * @param firstType the first token of the first type
     *
     * @return the separation finding, if needed
     */
    private static List<Violation> separateType(Layout layout, Token lastImport, Token firstType) {
        SourceModel model = layout.model();
        int importLine = model.line(lastImport.end() - 1);
        Token leading = Blocks.leadingComment(layout, firstType);
        Token doc = Javadoc.docComment(model, firstType);
        // Invariant: The backward lookup stops at the significant import terminator. A wider lookup would have to check
        // the boundary.
        assert doc == null || doc.index() > lastImport.index() : "Type documentation follows the final import";
        if (
            doc != null && doc.kind() == TokenKind.DOC_COMMENT && doc.index() < leading.index()
            && layout.lineOf(doc).number() == importLine
        ) {
            leading = doc;
        }
        Layout.Line line = layout.lineOf(leading);
        if (Blocks.blankBetween(layout, importLine, line.number())) {
            return List.of();
        }
        String message = "A blank line separates the imports from the first top-level type and its leading comments";
        String terminator = model.lineTerminatorAt(
            line.end() == line.contentEnd() && line.number() > 1
            ? layout.line(line.number() - 1).start() : line.start()
        );
        Edit edit;
        if (!line.insideToken() && line.start() + line.indentation().length() == leading.start()) {
            edit = Edit.insert(line.start(), terminator);
        } else if (layout.text().substring(lastImport.end(), leading.start()).isBlank()) {
            edit = new Edit(lastImport.end(), leading.start(), terminator + terminator + line.indentation());
        } else {
            return List.of(Violation.unrepairable(layout, IMPORT_SEPARATION, leading.start(), leading.end(), message));
        }
        return List.of(
            Violation.repairable(layout, IMPORT_SEPARATION, leading.start(), leading.end(), message, List.of(edit))
        );
    }

    /**
     * Whether a token lies within an import declaration.
     *
     * @param token the token
     * @param imports the file's imports
     * @param model the file's source model
     *
     * @return whether it does
     */
    private static boolean inImport(Token token, List<? extends ImportTree> imports, SourceModel model) {
        for (ImportTree declaration : imports) {
            if (
                token.start() >= model.firstToken(declaration).start() && token.end() <= model.lastToken(
                    declaration
                ).end()
            ) {
                return true;
            }
        }
        return false;
    }

    /**
     * The overloads of a method, methods of the same name in one type, follow each other, and so do a type's
     * constructors: no other member separates them. Members may otherwise be in any logical order. Repair moves an
     * overload that is apart from the others to follow the last of the overloads before it, with its comments and
     * annotations, only when the configuration allows reordering; otherwise the finding is left for a person, who may
     * prefer to move the others.
     *
     * @param layout the file's layout
     */
    private static List<Violation> overloads(Layout layout) {
        if (!layout.config().checkOverloads()) {
            return List.of();
        }
        SourceModel model = layout.model();
        List<Violation> violations = new ArrayList<>();
        new TreeScanner<Void, Void>() {
            @Override
            public Void visitClass(ClassTree type, Void unused) {
                java.util.Map<String, Integer> lastIndex = new java.util.HashMap<>();
                java.util.Map<String, Tree> lastMember = new java.util.HashMap<>();
                int writtenIndex = -1;
                for (Tree member : type.getMembers()) {
                    // Defensive decision: Omit a generated member from both adjacency and overload grouping.
                    if (model.element(member) == null) {
                        // Unreachable defensive path: javac adds generated members only after this parse phase.
                        continue;
                    }
                    writtenIndex++;
                    if (!(member instanceof MethodTree method)) {
                        continue;
                    }
                    String name = method.getReturnType() == null ? "<init>" : method.getName().toString();
                    Integer previous = lastIndex.get(name);
                    if (previous != null && previous != writtenIndex - 1) {
                        Token first = model.firstToken(member);
                        String what = name.equals("<init>") ? "constructors" : "overloads of '" + name + "'";
                        String message = (
                            "The " + what + " follow each other; other members separate this one from the one before"
                        );
                        List<Edit> edits = layout.config().reorderOverloads() ? move(
                            layout, member, lastMember.get(name)
                        ) : null;
                        violations.add(
                            edits == null
                            ? Violation.unrepairable(layout, OVERLOADS, first.start(), first.end(), message)
                            : Violation.repairable(layout, OVERLOADS, first.start(), first.end(), message, edits)
                        );
                    }
                    lastIndex.put(name, writtenIndex);
                    lastMember.put(name, member);
                }
                return super.visitClass(type, unused);
            }
        }.scan(model.unit(), null);
        violations.sort((a, b) -> Integer.compare(a.finding().start(), b.finding().start()));
        return violations;
    }

    /**
     * The edits that move a member, from the first line of its leading comments to the end of its last line, to follow
     * another member's last line, after a blank line. {@code null} when either does not have lines of its own.
     *
     * @param layout the file's layout
     * @param member the member
     * @param after the member to follow
     */
    private static List<Edit> move(Layout layout, Tree member, Tree after) {
        SourceModel model = layout.model();
        Token first = Blocks.leadingComment(layout, model.firstToken(member));
        Layout.Line firstLine = layout.lineOf(first);
        Layout.Line lastLine = layout.lineOf(model.lastToken(member));
        Layout.Line afterLine = layout.lineOf(model.lastToken(after));
        if (
            firstLine.insideToken() || firstLine.start() + firstLine.indentation().length() != first.start()
            || lastLine.last() != model.lastToken(member) || afterLine.last() != model.lastToken(
                after
            )
        ) {
            return null;
        }
        // Invariant: These ordered members occupy separate lines. Without an earlier terminator the insertion would
        // need to stop.
        assert afterLine.end() > afterLine.contentEnd() : "A preceding overload on its own line has a terminator";
        String moved = model.text().substring(firstLine.start(), lastLine.end());
        if (lastLine.end() == lastLine.contentEnd()) {
            return null;
        }
        int removeFrom = firstLine.start();
        // Invariant: The earlier overload precedes this member and its comments. At line one there would be no blank
        // line to take.
        assert firstLine.number() > 1 : "The later overload has a preceding line";
        if (layout.line(firstLine.number() - 1).isBlank(layout.text())) {
            removeFrom = layout.line(firstLine.number() - 1).start();
        }
        String terminator = model.lineTerminatorAt(firstLine.start());
        return List.of(
            Edit.insert(afterLine.end(), terminator + moved),
            new Edit(removeFrom, lastLine.end(), "")
        );
    }

    /**
     * No star imports. Repair would need the classpath to know which names a star brings in.
     *
     * @param layout the file's layout
     */
    private static List<Violation> starImports(Layout layout) {
        SourceModel model = layout.model();
        List<Violation> violations = new ArrayList<>();
        for (ImportTree declaration : model.unit().getImports()) {
            if (
                declaration.getQualifiedIdentifier() instanceof MemberSelectTree select
                && select.getIdentifier().contentEquals("*")
            ) {
                Token first = model.firstToken(declaration);
                violations.add(Violation.unrepairable(
                    layout,
                    STAR_IMPORT,
                    first.start(),
                    model.lastToken(declaration).end(),
                    "An import names what it imports; star imports are not allowed"
                ));
            }
        }
        return violations;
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
