// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.syntax;

import static com.twopiexpressions.humanizer.java.syntax.Pattern.alternatives;
import static com.twopiexpressions.humanizer.java.syntax.Pattern.anyChild;
import static com.twopiexpressions.humanizer.java.syntax.Pattern.child;
import static com.twopiexpressions.humanizer.java.syntax.Pattern.children;
import static com.twopiexpressions.humanizer.java.syntax.Pattern.choice;
import static com.twopiexpressions.humanizer.java.syntax.Pattern.keyword;
import static com.twopiexpressions.humanizer.java.syntax.Pattern.modifier;
import static com.twopiexpressions.humanizer.java.syntax.Pattern.name;
import static com.twopiexpressions.humanizer.java.syntax.Pattern.nothing;
import static com.twopiexpressions.humanizer.java.syntax.Pattern.operator;
import static com.twopiexpressions.humanizer.java.syntax.Pattern.optional;
import static com.twopiexpressions.humanizer.java.syntax.Pattern.ownedBy;
import static com.twopiexpressions.humanizer.java.syntax.Pattern.punctuation;
import static com.twopiexpressions.humanizer.java.syntax.Pattern.quirk;
import static com.twopiexpressions.humanizer.java.syntax.Pattern.repeat;
import static com.twopiexpressions.humanizer.java.syntax.Pattern.repeatOnce;
import static com.twopiexpressions.humanizer.java.syntax.Pattern.sequence;
import static com.twopiexpressions.humanizer.java.syntax.Pattern.when;

import com.sun.source.tree.AnnotationTree;
import com.sun.source.tree.ArrayAccessTree;
import com.sun.source.tree.ArrayTypeTree;
import com.sun.source.tree.AssertTree;
import com.sun.source.tree.AssignmentTree;
import com.sun.source.tree.BinaryTree;
import com.sun.source.tree.BreakTree;
import com.sun.source.tree.CatchTree;
import com.sun.source.tree.ClassTree;
import com.sun.source.tree.CompoundAssignmentTree;
import com.sun.source.tree.ConditionalExpressionTree;
import com.sun.source.tree.ContinueTree;
import com.sun.source.tree.DoWhileLoopTree;
import com.sun.source.tree.EnhancedForLoopTree;
import com.sun.source.tree.ExportsTree;
import com.sun.source.tree.ExpressionStatementTree;
import com.sun.source.tree.ForLoopTree;
import com.sun.source.tree.IdentifierTree;
import com.sun.source.tree.IfTree;
import com.sun.source.tree.ImportTree;
import com.sun.source.tree.IntersectionTypeTree;
import com.sun.source.tree.LabeledStatementTree;
import com.sun.source.tree.LambdaExpressionTree;
import com.sun.source.tree.MemberReferenceTree;
import com.sun.source.tree.MemberSelectTree;
import com.sun.source.tree.MethodInvocationTree;
import com.sun.source.tree.MethodTree;
import com.sun.source.tree.ModuleTree;
import com.sun.source.tree.NewArrayTree;
import com.sun.source.tree.NewClassTree;
import com.sun.source.tree.OpensTree;
import com.sun.source.tree.PackageTree;
import com.sun.source.tree.ParameterizedTypeTree;
import com.sun.source.tree.ParenthesizedTree;
import com.sun.source.tree.PrimitiveTypeTree;
import com.sun.source.tree.ProvidesTree;
import com.sun.source.tree.RequiresTree;
import com.sun.source.tree.ReturnTree;
import com.sun.source.tree.SwitchExpressionTree;
import com.sun.source.tree.SwitchTree;
import com.sun.source.tree.SynchronizedTree;
import com.sun.source.tree.ThrowTree;
import com.sun.source.tree.Tree;
import com.sun.source.tree.TryTree;
import com.sun.source.tree.TypeCastTree;
import com.sun.source.tree.TypeParameterTree;
import com.sun.source.tree.UnaryTree;
import com.sun.source.tree.UnionTypeTree;
import com.sun.source.tree.UsesTree;
import com.sun.source.tree.VariableTree;
import com.sun.source.tree.WhileLoopTree;
import com.sun.source.tree.WildcardTree;
import com.sun.source.tree.YieldTree;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;

/**
 * One grammar for each kind of element, following the Java Language Specification, with a named alternative for each
 * of javac's quirks. Grammars are keyed by the kind's name, because the engine targets Java 17 and some kinds are
 * newer; their accessors are reached by reflection.
 */
final class Grammars {

    /**
     * The grammar of each kind of element, by the name {@link GapParser} gives the kind.
     */
    private static final Map<String, Pattern> GRAMMARS = new HashMap<>();

    /**
     * The kinds of annotation elements, which may precede many other parts of a declaration or a type.
     */
    private static final Tree.Kind[] ANNOTATIONS = { Tree.Kind.ANNOTATION, Tree.Kind.TYPE_ANNOTATION };

    static {
        define();
    }

    /**
     * Not instantiable: static members only.
     */
    private Grammars() {
        // Static methods only.
    }

    /**
     * The grammar of a kind of element, or {@code null} for literals and kinds that never have gaps.
     *
     * @param kind a tree kind
     *
     * @return the grammar that names the role and owner of each token of the kind's gaps
     */
    static Pattern of(Tree.Kind kind) {
        return GRAMMARS.get(kind.name());
    }

    /**
     * Defines the grammar of every kind of element that has gaps, by the Java Language Specification's productions,
     * with the quirks of javac's trees as named alternatives.
     */
    private static void define() {
        defineFiles();
        defineDeclarations();
        defineStatements();
        defineSwitchesAndPatterns();
        defineExceptionsAndJumps();
        defineExpressions();
        defineOperators();
        defineTypes();
        defineModules();
    }

    /**
     * Compilation units, and the package and import declarations at their start.
     */
    private static void defineFiles() {
        put("COMPILATION_UNIT", repeat(choice(anyChild(), punctuation(";"))));
        put(
            "PACKAGE",
            sequence(
                children(e -> tree(e, PackageTree.class).getAnnotations(), nothing()),
                keyword("package"),
                child(e -> tree(e, PackageTree.class).getPackageName()),
                punctuation(";")
            )
        );
        put(
            "IMPORT",
            sequence(
                keyword("import"),
                optional(choice(keyword("static"), keyword("module"))),
                child(e -> tree(e, ImportTree.class).getQualifiedIdentifier()),
                punctuation(";")
            )
        );
    }

    /**
     * Modifiers, and the declarations of types, methods, and variables.
     */
    private static void defineDeclarations() {
        put(
            "MODIFIERS",
            sequence(
                repeat(choice(modifier(), anyChild(ANNOTATIONS))),
                optional(
                    quirk(
                        "@interface",
                        when(Grammars::modifiersOfAnnotationType, ownedBy(Element::parent, punctuation("@")))
                    )
                )
            )
        );
        Pattern type = classDeclaration();
        for (String kind : List.of("CLASS", "INTERFACE", "ENUM", "RECORD", "ANNOTATION_TYPE")) {
            put(kind, type);
        }
        put("METHOD", method());
        put("VARIABLE", variable());
    }

    /**
     * Blocks, and the statements that neither select among cases nor transfer control: expression statements,
     * {@code if}, loops, labels, {@code synchronized}, {@code assert}, and the empty statement.
     */
    private static void defineStatements() {
        put("BLOCK", sequence(optional(keyword("static")), punctuation("{"), repeat(anyChild()), punctuation("}")));
        put(
            "EXPRESSION_STATEMENT",
            sequence(child(e -> tree(e, ExpressionStatementTree.class).getExpression()), optional(punctuation(";")))
        );
        put(
            "IF",
            sequence(
                keyword("if"),
                child(e -> tree(e, IfTree.class).getCondition()),
                child(e -> tree(e, IfTree.class).getThenStatement()),
                optional(sequence(keyword("else"), child(e -> tree(e, IfTree.class).getElseStatement())))
            )
        );
        put(
            "WHILE_LOOP",
            sequence(
                keyword("while"),
                child(e -> tree(e, WhileLoopTree.class).getCondition()),
                child(e -> tree(e, WhileLoopTree.class).getStatement())
            )
        );
        put(
            "DO_WHILE_LOOP",
            sequence(
                keyword("do"),
                child(e -> tree(e, DoWhileLoopTree.class).getStatement()),
                keyword("while"),
                child(e -> tree(e, DoWhileLoopTree.class).getCondition()),
                punctuation(";")
            )
        );
        put(
            "FOR_LOOP",
            sequence(
                keyword("for"),
                punctuation("("),
                children(e -> tree(e, ForLoopTree.class).getInitializer(), punctuation(",")),
                punctuation(";"),
                child(e -> tree(e, ForLoopTree.class).getCondition()),
                punctuation(";"),
                children(e -> tree(e, ForLoopTree.class).getUpdate(), punctuation(",")),
                punctuation(")"),
                child(e -> tree(e, ForLoopTree.class).getStatement())
            )
        );
        put(
            "ENHANCED_FOR_LOOP",
            sequence(
                keyword("for"),
                punctuation("("),
                child(e -> tree(e, EnhancedForLoopTree.class).getVariable()),
                punctuation(":"),
                child(e -> tree(e, EnhancedForLoopTree.class).getExpression()),
                punctuation(")"),
                child(e -> tree(e, EnhancedForLoopTree.class).getStatement())
            )
        );
        put(
            "LABELED_STATEMENT",
            sequence(
                name(e -> tree(e, LabeledStatementTree.class).getLabel().toString()),
                punctuation(":"),
                child(e -> tree(e, LabeledStatementTree.class).getStatement())
            )
        );
        put(
            "SYNCHRONIZED",
            sequence(
                keyword("synchronized"),
                child(e -> tree(e, SynchronizedTree.class).getExpression()),
                child(e -> tree(e, SynchronizedTree.class).getBlock())
            )
        );
        put(
            "ASSERT",
            sequence(
                keyword("assert"),
                child(e -> tree(e, AssertTree.class).getCondition()),
                optional(sequence(punctuation(":"), child(e -> tree(e, AssertTree.class).getDetail()))),
                punctuation(";")
            )
        );
        put("EMPTY_STATEMENT", punctuation(";"));
    }

    /**
     * Switch statements and expressions, their cases and labels, and the patterns that a case or {@code instanceof}
     * can match.
     */
    private static void defineSwitchesAndPatterns() {
        put(
            "SWITCH",
            sequence(
                keyword("switch"),
                child(e -> tree(e, SwitchTree.class).getExpression()),
                punctuation("{"),
                repeat(anyChild(Tree.Kind.CASE)),
                punctuation("}")
            )
        );
        put(
            "SWITCH_EXPRESSION",
            sequence(
                keyword("switch"),
                child(e -> tree(e, SwitchExpressionTree.class).getExpression()),
                punctuation("{"),
                repeat(anyChild(Tree.Kind.CASE)),
                punctuation("}")
            )
        );
        // javac 17–18 report the default label through CaseTree but omit it from the tree scanner.
        Map<String, Pattern> unscannedLabels = Map.of(
            "DEFAULT_CASE_LABEL", quirk("unscanned default case label", keyword("default"))
        );
        put(
            "CASE",
            sequence(
                optional(keyword("case")),
                children(
                    e -> reflectList(e.tree(), "getLabels"),
                    punctuation(","),
                    label -> unscannedLabels.get(label.getKind().name())
                ),
                optional(sequence(keyword("when"), child(e -> reflectTree(e.tree(), "getGuard")))),
                choice(
                    sequence(punctuation(":"), repeat(anyChild())),
                    sequence(punctuation("->"), anyChild(), optional(punctuation(";")))
                )
            )
        );
        put("DEFAULT_CASE_LABEL", keyword("default"));
        put("CONSTANT_CASE_LABEL", anyChild());
        put("PATTERN_CASE_LABEL", anyChild());
        put("BINDING_PATTERN", anyChild(Tree.Kind.VARIABLE));
        Pattern unnamedPattern = keyword("_");
        put(
            "DECONSTRUCTION_PATTERN",
            sequence(
                child(e -> reflectTree(e.tree(), "getDeconstructor")),
                punctuation("("),
                children(
                    e -> reflectList(e.tree(), "getNestedPatterns"),
                    punctuation(","),
                    member -> member.getKind().name().equals("ANY_PATTERN") ? unnamedPattern : null
                ),
                punctuation(")")
            )
        );
        put("ANY_PATTERN", unnamedPattern);
    }

    /**
     * The statements that handle exceptions or end abruptly: {@code try} with its catches, {@code throw},
     * {@code return}, {@code yield}, {@code break}, and {@code continue}.
     */
    private static void defineExceptionsAndJumps() {
        put(
            "TRY",
            sequence(
                keyword("try"),
                optional(sequence(
                    punctuation("("),
                    children(e -> tree(e, TryTree.class).getResources(), optional(punctuation(";"))),
                    optional(punctuation(";")),
                    punctuation(")")
                )),
                child(e -> tree(e, TryTree.class).getBlock()),
                children(e -> tree(e, TryTree.class).getCatches(), nothing()),
                optional(sequence(keyword("finally"), child(e -> tree(e, TryTree.class).getFinallyBlock())))
            )
        );
        put(
            "CATCH",
            sequence(
                keyword("catch"),
                punctuation("("),
                child(e -> tree(e, CatchTree.class).getParameter()),
                punctuation(")"),
                child(e -> tree(e, CatchTree.class).getBlock())
            )
        );
        put(
            "RETURN",
            sequence(keyword("return"), child(e -> tree(e, ReturnTree.class).getExpression()), punctuation(";"))
        );
        put(
            "THROW", sequence(keyword("throw"), child(e -> tree(e, ThrowTree.class).getExpression()), punctuation(";"))
        );
        put("YIELD", sequence(keyword("yield"), child(e -> tree(e, YieldTree.class).getValue()), punctuation(";")));
        put(
            "BREAK",
            sequence(
                keyword("break"), optional(name(e -> label(tree(e, BreakTree.class).getLabel()))), punctuation(";")
            )
        );
        put(
            "CONTINUE",
            sequence(
                keyword("continue"),
                optional(name(e -> label(tree(e, ContinueTree.class).getLabel()))),
                punctuation(";")
            )
        );
    }

    /**
     * Expressions other than unary, binary, and compound-assignment operations, which
     * {@link #defineOperators()} adds.
     */
    private static void defineExpressions() {
        put(
            "IDENTIFIER",
            sequence(
                name(e -> tree(e, IdentifierTree.class).getName().toString()),
                typeEnd()
            )
        );
        put("MEMBER_SELECT", memberSelect());
        put(
            "METHOD_INVOCATION",
            sequence(
                child(e -> tree(e, MethodInvocationTree.class).getMethodSelect()),
                punctuation("("),
                children(e -> tree(e, MethodInvocationTree.class).getArguments(), punctuation(",")),
                punctuation(")")
            )
        );
        put("NEW_CLASS", newClass());
        put("NEW_ARRAY", newArray());
        put(
            "LAMBDA_EXPRESSION",
            sequence(
                choice(
                    sequence(
                        punctuation("("),
                        children(e -> tree(e, LambdaExpressionTree.class).getParameters(), punctuation(",")),
                        punctuation(")")
                    ),
                    children(e -> tree(e, LambdaExpressionTree.class).getParameters(), nothing())
                ),
                punctuation("->"),
                child(e -> tree(e, LambdaExpressionTree.class).getBody())
            )
        );
        put(
            "MEMBER_REFERENCE",
            sequence(
                child(e -> tree(e, MemberReferenceTree.class).getQualifierExpression()),
                punctuation("::"),
                optional(typeArguments(e -> tree(e, MemberReferenceTree.class).getTypeArguments())),
                name(e -> referenceName(tree(e, MemberReferenceTree.class)))
            )
        );
        put(
            "CONDITIONAL_EXPRESSION",
            sequence(
                child(e -> tree(e, ConditionalExpressionTree.class).getCondition()),
                operator("?"),
                child(e -> tree(e, ConditionalExpressionTree.class).getTrueExpression()),
                operator(":"),
                child(e -> tree(e, ConditionalExpressionTree.class).getFalseExpression())
            )
        );
        put("INSTANCE_OF", sequence(anyChild(), keyword("instanceof"), optional(keyword("final")), anyChild()));
        put(
            "TYPE_CAST",
            sequence(
                optional(punctuation("(")),
                child(e -> tree(e, TypeCastTree.class).getType()),
                punctuation(")"),
                child(e -> tree(e, TypeCastTree.class).getExpression())
            )
        );
        put(
            "PARENTHESIZED",
            sequence(
                punctuation("("),
                child(e -> tree(e, ParenthesizedTree.class).getExpression()),
                punctuation(")")
            )
        );
        put(
            "ARRAY_ACCESS",
            sequence(
                child(e -> tree(e, ArrayAccessTree.class).getExpression()),
                punctuation("["),
                child(e -> tree(e, ArrayAccessTree.class).getIndex()),
                punctuation("]")
            )
        );
        put(
            "ASSIGNMENT",
            sequence(
                child(e -> tree(e, AssignmentTree.class).getVariable()),
                operator("="),
                child(e -> tree(e, AssignmentTree.class).getExpression())
            )
        );
    }

    /**
     * Types, the annotations that can qualify them, type parameters, and wildcards.
     */
    private static void defineTypes() {
        put(
            "PRIMITIVE_TYPE",
            sequence(
                keyword(e -> tree(e, PrimitiveTypeTree.class).getPrimitiveTypeKind().name().toLowerCase(Locale.ROOT)),
                typeEnd()
            )
        );
        put("ARRAY_TYPE", arrayType());
        put(
            "PARAMETERIZED_TYPE",
            sequence(
                child(e -> tree(e, ParameterizedTypeTree.class).getType()),
                punctuation("<"),
                children(e -> tree(e, ParameterizedTypeTree.class).getTypeArguments(), punctuation(",")),
                punctuation(">"),
                typeEnd()
            )
        );
        put("ANNOTATED_TYPE", repeatOnce(anyChild()));
        Pattern annotation = sequence(
            punctuation("@"),
            child(e -> tree(e, AnnotationTree.class).getAnnotationType()),
            optional(sequence(
                punctuation("("),
                children(e -> tree(e, AnnotationTree.class).getArguments(), punctuation(",")),
                punctuation(")")
            ))
        );
        put("ANNOTATION", annotation);
        put("TYPE_ANNOTATION", annotation);
        put(
            "TYPE_PARAMETER",
            sequence(
                repeat(anyChild(ANNOTATIONS)),
                name(e -> tree(e, TypeParameterTree.class).getName().toString()),
                optional(
                    sequence(
                        keyword("extends"),
                        children(e -> tree(e, TypeParameterTree.class).getBounds(), punctuation("&"))
                    )
                )
            )
        );
        put("UNBOUNDED_WILDCARD", punctuation("?"));
        put(
            "EXTENDS_WILDCARD",
            sequence(punctuation("?"), keyword("extends"), child(e -> tree(e, WildcardTree.class).getBound()))
        );
        put(
            "SUPER_WILDCARD",
            sequence(punctuation("?"), keyword("super"), child(e -> tree(e, WildcardTree.class).getBound()))
        );
        put("UNION_TYPE", children(e -> tree(e, UnionTypeTree.class).getTypeAlternatives(), punctuation("|")));
        put(
            "INTERSECTION_TYPE",
            sequence(
                optional(
                    quirk(
                        "intersection cast",
                        when(e -> parentKind(e, Tree.Kind.TYPE_CAST), ownedBy(Element::parent, punctuation("(")))
                    )
                ),
                children(e -> tree(e, IntersectionTypeTree.class).getBounds(), punctuation("&"))
            )
        );
    }

    /**
     * Module declarations and their directives.
     */
    private static void defineModules() {
        put(
            "MODULE",
            sequence(
                children(e -> tree(e, ModuleTree.class).getAnnotations(), nothing()),
                optional(keyword("open")),
                keyword("module"),
                child(e -> tree(e, ModuleTree.class).getName()),
                punctuation("{"),
                repeat(anyChild()),
                punctuation("}")
            )
        );
        put(
            "REQUIRES",
            sequence(
                keyword("requires"),
                repeat(choice(keyword("transitive"), keyword("static"))),
                child(e -> tree(e, RequiresTree.class).getModuleName()),
                punctuation(";")
            )
        );
        put(
            "EXPORTS",
            sequence(
                keyword("exports"),
                child(e -> tree(e, ExportsTree.class).getPackageName()),
                optional(
                    sequence(
                        keyword("to"), children(e -> tree(e, ExportsTree.class).getModuleNames(), punctuation(","))
                    )
                ),
                punctuation(";")
            )
        );
        put(
            "OPENS",
            sequence(
                keyword("opens"),
                child(e -> tree(e, OpensTree.class).getPackageName()),
                optional(
                    sequence(keyword("to"), children(e -> tree(e, OpensTree.class).getModuleNames(), punctuation(",")))
                ),
                punctuation(";")
            )
        );
        put("USES", sequence(keyword("uses"), child(e -> tree(e, UsesTree.class).getServiceName()), punctuation(";")));
        put(
            "PROVIDES",
            sequence(
                keyword("provides"),
                child(e -> tree(e, ProvidesTree.class).getServiceName()),
                keyword("with"),
                children(e -> tree(e, ProvidesTree.class).getImplementationNames(), punctuation(",")),
                punctuation(";")
            )
        );
    }

    /**
     * Classes, interfaces, enums, records, annotation types, anonymous class bodies, and enum constant bodies.
     */
    private static Pattern classDeclaration() {
        Pattern members = repeat(choice(anyChild(), punctuation(";")));
        Pattern constants = sequence(
            optional(
                sequence(anyChild(Tree.Kind.VARIABLE), repeat(sequence(punctuation(","), anyChild(Tree.Kind.VARIABLE))))
            ),
            optional(punctuation(",")),
            optional(punctuation(";"))
        );
        Pattern body = sequence(
            punctuation("{"),
            optional(when(e -> e.kind() == Tree.Kind.ENUM, constants)),
            members,
            punctuation("}")
        );
        Pattern plainBody = sequence(punctuation("{"), members, punctuation("}"));
        Pattern header = sequence(
            child(e -> tree(e, ClassTree.class).getModifiers()),
            classKeyword(),
            name(e -> tree(e, ClassTree.class).getSimpleName().toString()),
            optional(typeArguments(e -> tree(e, ClassTree.class).getTypeParameters())),
            optional(when(
                e -> e.kind() == Tree.Kind.RECORD,
                sequence(
                    punctuation("("),
                    optional(
                        sequence(
                            anyChild(Tree.Kind.VARIABLE),
                            repeat(sequence(punctuation(","), anyChild(Tree.Kind.VARIABLE)))
                        )
                    ),
                    punctuation(")")
                )
            )),
            optional(sequence(
                keyword("extends"),
                choice(
                    when(
                        e -> e.kind() == Tree.Kind.INTERFACE,
                        children(e -> tree(e, ClassTree.class).getImplementsClause(), punctuation(","))
                    ),
                    child(e -> tree(e, ClassTree.class).getExtendsClause())
                )
            )),
            optional(
                sequence(
                    keyword("implements"),
                    children(e -> tree(e, ClassTree.class).getImplementsClause(), punctuation(","))
                )
            ),
            optional(
                sequence(
                    keyword("permits"), children(e -> tree(e, ClassTree.class).getPermitsClause(), punctuation(","))
                )
            )
        );
        return alternatives(
            quirk(
                "enum constant",
                when(
                    Grammars::isConstantBody,
                    sequence(
                        ownedBy(Element::parent, name(e -> tree(e.parent(), VariableTree.class).getName().toString())),
                        child(e -> tree(e.parent(), VariableTree.class).getInitializer())
                    )
                )
            ),
            when(e -> tree(e, ClassTree.class).getSimpleName().length() == 0, plainBody),
            sequence(header, body)
        );
    }

    /**
     * The keyword of a type declaration: {@code class}, {@code interface}, {@code enum}, {@code record}, or
     * {@code @interface}, which javac records only as the tree's kind.
     *
     * @return the pattern
     */
    private static Pattern classKeyword() {
        return new Pattern() {
            @Override
            int match(Match m, int position) {
                switch (m.element().kind()) {
                    case CLASS:
                        return keyword("class").match(m, position);
                    case INTERFACE:
                        return keyword("interface").match(m, position);
                    case ENUM:
                        return keyword("enum").match(m, position);
                    case ANNOTATION_TYPE:
                        return sequence(optional(punctuation("@")), keyword("interface")).match(m, position);
                    default:
                        return keyword("record").match(m, position);
                }
            }
        };
    }

    /**
     * The grammar of a method or constructor declaration, whose name javac records without a position.
     *
     * @return the pattern
     */
    private static Pattern method() {
        Pattern typeParameters = optional(typeArguments(e -> tree(e, MethodTree.class).getTypeParameters()));
        Pattern annotationsAfterTypeParameters = optional(
            quirk("annotation after type parameters", repeatOnce(anyChild(ANNOTATIONS)))
        );
        Pattern parameters = sequence(
            punctuation("("),
            children(Grammars::receiverAndParameters, punctuation(",")),
            punctuation(")")
        );
        Pattern tail = sequence(
            optional(
                sequence(keyword("throws"), children(e -> tree(e, MethodTree.class).getThrows(), punctuation(",")))
            ),
            optional(sequence(keyword("default"), child(e -> tree(e, MethodTree.class).getDefaultValue()))),
            choice(punctuation(";"), child(e -> tree(e, MethodTree.class).getBody()))
        );
        Pattern start = sequence(
            child(e -> tree(e, MethodTree.class).getModifiers()),
            typeParameters,
            annotationsAfterTypeParameters,
            child(e -> tree(e, MethodTree.class).getReturnType()),
            name(Grammars::methodName)
        );
        return alternatives(
            sequence(start, parameters, tail),
            sequence(start, when(Grammars::isCompactConstructor, nothing()), tail),
            sequence(start, when(Element::nameClaimed, nothing()), tail)
        );
    }

    /**
     * The grammar of a variable declaration, which covers fields, locals, parameters, resources, and enum constants,
     * each with its own quirks.
     *
     * @return the pattern
     */
    private static Pattern variable() {
        Pattern initializer = optional(
            sequence(operator("="), child(e -> tree(e, VariableTree.class).getInitializer()))
        );
        Pattern end = optional(choice(punctuation(";"), punctuation(",")));
        Pattern modifiers = child(e -> tree(e, VariableTree.class).getModifiers());
        Pattern name = name(e -> tree(e, VariableTree.class).getName().toString());
        return alternatives(
            quirk(
                "enum constant",
                when(
                    Grammars::isEnumConstant,
                    sequence(
                        modifiers,
                        name,
                        optional(choice(
                            anyChild(Tree.Kind.ENUM, Tree.Kind.CLASS),
                            sequence(punctuation("("), punctuation(")")),
                            child(e -> tree(e, VariableTree.class).getInitializer())
                        ))
                    )
                )
            ),
            quirk("several variables", sequence(anyChild(Tree.Kind.VARIABLE), name, initializer, end)),
            when(
                e -> tree(e, VariableTree.class).getNameExpression() != null,
                sequence(
                    modifiers,
                    child(e -> tree(e, VariableTree.class).getType()),
                    child(e -> tree(e, VariableTree.class).getNameExpression()),
                    end
                )
            ),
            sequence(modifiers, keyword("var"), name, initializer, end),
            sequence(modifiers, child(e -> tree(e, VariableTree.class).getType()), name, initializer, end)
        );
    }

    /**
     * The grammar of a member select, {@code a.b}, including the qualified {@code this} and {@code super} and the
     * {@code class} literal.
     *
     * @return the pattern
     */
    private static Pattern memberSelect() {
        Pattern expression = child(e -> tree(e, MemberSelectTree.class).getExpression());
        Pattern name = name(e -> tree(e, MemberSelectTree.class).getIdentifier().toString());
        return alternatives(
            sequence(expression, punctuation("."), name, typeEnd()),
            quirk(
                "explicit type arguments of a call",
                when(
                    e -> parentKind(e, Tree.Kind.METHOD_INVOCATION),
                    sequence(
                        expression,
                        punctuation("."),
                        ownedBy(
                            Element::parent,
                            typeArguments(e -> tree(e.parent(), MethodInvocationTree.class).getTypeArguments())
                        ),
                        name
                    )
                )
            ),
            quirk(
                "type annotation in a qualified type",
                sequence(expression, punctuation("."), repeatOnce(anyChild(ANNOTATIONS)), name, typeEnd())
            )
        );
    }

    /**
     * What may follow a type or name because of quirks: annotations of varargs, which javac puts inside the type's
     * span, and the {@code ;} after an existing variable used as a resource.
     */
    private static Pattern typeEnd() {
        return optional(choice(
            quirk("type annotation on varargs", repeatOnce(anyChild(ANNOTATIONS))),
            quirk(
                "existing variable as a resource",
                when(e -> parentKind(e, Tree.Kind.TRY), ownedBy(Element::parent, punctuation(";")))
            )
        ));
    }

    /**
     * The grammar of a class instance creation, with or without an outer instance, type arguments, and a body.
     *
     * @return the pattern
     */
    private static Pattern newClass() {
        Pattern arguments = sequence(
            punctuation("("),
            children(e -> tree(e, NewClassTree.class).getArguments(), punctuation(",")),
            punctuation(")")
        );
        Pattern body = child(e -> tree(e, NewClassTree.class).getClassBody());
        return alternatives(
            quirk(
                "enum constant",
                when(
                    Grammars::isConstantNew,
                    sequence(
                        optional(arguments),
                        optional(ownedBy(
                            e -> e.find(tree(e, NewClassTree.class).getClassBody()),
                            sequence(
                                punctuation("{"),
                                repeat(choice(anyChild(), punctuation(";"))),
                                punctuation("}")
                            )
                        ))
                    )
                )
            ),
            sequence(
                optional(sequence(child(e -> tree(e, NewClassTree.class).getEnclosingExpression()), punctuation("."))),
                keyword("new"),
                optional(typeArguments(e -> tree(e, NewClassTree.class).getTypeArguments())),
                child(e -> tree(e, NewClassTree.class).getIdentifier()),
                arguments,
                body
            )
        );
    }

    /**
     * The grammar of an array creation, with dimensions, an initializer, or both.
     *
     * @return the pattern
     */
    private static Pattern newArray() {
        Pattern annotations = repeat(anyChild(ANNOTATIONS));
        Pattern initializer = sequence(
            punctuation("{"),
            children(e -> tree(e, NewArrayTree.class).getInitializers(), punctuation(",")),
            optional(punctuation(",")),
            punctuation("}")
        );
        return alternatives(
            sequence(
                keyword("new"),
                child(e -> tree(e, NewArrayTree.class).getType()),
                repeat(sequence(annotations, punctuation("["), anyChild(), punctuation("]"))),
                repeat(sequence(annotations, punctuation("["), punctuation("]"))),
                optional(initializer)
            ),
            initializer
        );
    }

    /**
     * The grammar of an array type, which javac also uses for brackets written after a variable's name.
     *
     * @return the pattern
     */
    private static Pattern arrayType() {
        Pattern brackets = repeat(choice(anyChild(ANNOTATIONS), sequence(punctuation("["), punctuation("]"))));
        Pattern postfixDimensions = repeatOnce(
            sequence(repeat(anyChild(ANNOTATIONS)), punctuation("["), punctuation("]"))
        );
        Pattern elementType = child(e -> tree(e, ArrayTypeTree.class).getType());
        return alternatives(
            sequence(elementType, brackets, optional(punctuation("..."))),
            quirk(
                "brackets after a name",
                when(
                    e -> declarationOf(e) != null,
                    sequence(
                        elementType,
                        ownedBy(
                            Grammars::declarationOf,
                            sequence(
                                name(e -> declarationName(declarationOf(e))),
                                optional(sequence(
                                    punctuation("("),
                                    children(e -> receiverAndParameters(declarationOf(e)), punctuation(",")),
                                    punctuation(")")
                                ))
                            )
                        ),
                        postfixDimensions
                    )
                )
            ),
            quirk(
                "brackets after a later variable's name",
                when(
                    e -> declarationOf(e) != null,
                    sequence(
                        anyChild(Tree.Kind.VARIABLE),
                        ownedBy(Grammars::declarationOf, name(e -> declarationName(declarationOf(e)))),
                        postfixDimensions
                    )
                )
            ),
            quirk(
                "further empty dimension",
                when(
                    e -> newArrayOf(e) != null,
                    sequence(
                        elementType,
                        ownedBy(
                            Grammars::newArrayOf,
                            repeatOnce(
                                sequence(repeat(anyChild(ANNOTATIONS)), punctuation("["), anyChild(), punctuation("]"))
                            )
                        ),
                        brackets
                    )
                )
            )
        );
    }

    /**
     * Defines the grammar of every unary, binary, and compound assignment operator kind by its symbol.
     */
    private static void defineOperators() {
        Map<String, String> binary = new HashMap<>();
        binary.put("MULTIPLY", "*");
        binary.put("DIVIDE", "/");
        binary.put("REMAINDER", "%");
        binary.put("PLUS", "+");
        binary.put("MINUS", "-");
        binary.put("LEFT_SHIFT", "<<");
        binary.put("RIGHT_SHIFT", ">>");
        binary.put("UNSIGNED_RIGHT_SHIFT", ">>>");
        binary.put("LESS_THAN", "<");
        binary.put("GREATER_THAN", ">");
        binary.put("LESS_THAN_EQUAL", "<=");
        binary.put("GREATER_THAN_EQUAL", ">=");
        binary.put("EQUAL_TO", "==");
        binary.put("NOT_EQUAL_TO", "!=");
        binary.put("AND", "&");
        binary.put("XOR", "^");
        binary.put("OR", "|");
        binary.put("CONDITIONAL_AND", "&&");
        binary.put("CONDITIONAL_OR", "||");
        binary.forEach((kind, text) -> put(
            kind,
            sequence(
                child(e -> tree(e, BinaryTree.class).getLeftOperand()),
                operator(text),
                child(e -> tree(e, BinaryTree.class).getRightOperand())
            )
        ));
        Map<String, String> compound = new HashMap<>();
        for (Map.Entry<String, String> entry : binary.entrySet()) {
            if (
                !entry.getKey().startsWith("CONDITIONAL") && !entry.getKey().contains(
                    "THAN"
                ) && !entry.getKey().contains(
                    "EQUAL"
                )
            ) {
                compound.put(entry.getKey() + "_ASSIGNMENT", entry.getValue() + "=");
            }
        }
        compound.forEach((kind, text) -> put(
            kind,
            sequence(
                child(e -> tree(e, CompoundAssignmentTree.class).getVariable()),
                operator(text),
                child(e -> tree(e, CompoundAssignmentTree.class).getExpression())
            )
        ));
        Map<String, String> prefix = Map.of(
            "PREFIX_INCREMENT",   "++",
            "PREFIX_DECREMENT",   "--",
            "UNARY_PLUS",         "+",
            "UNARY_MINUS",        "-",
            "BITWISE_COMPLEMENT", "~",
            "LOGICAL_COMPLEMENT", "!"
        );
        prefix.forEach(
            (kind, text) -> put(kind, sequence(operator(text), child(e -> tree(e, UnaryTree.class).getExpression())))
        );
        Map<String, String> postfix = Map.of("POSTFIX_INCREMENT", "++", "POSTFIX_DECREMENT", "--");
        postfix.forEach(
            (kind, text) -> put(kind, sequence(child(e -> tree(e, UnaryTree.class).getExpression()), operator(text)))
        );
    }

    /**
     * {@code < {arguments ','} >}, with the arguments of the element.
     *
     * @param arguments the type arguments of an element
     *
     * @return the pattern
     */
    private static Pattern typeArguments(Function<Element, ? extends List<? extends Tree>> arguments) {
        return sequence(punctuation("<"), children(arguments, punctuation(",")), punctuation(">"));
    }

    /**
     * An element's tree as the type its kind implies.
     *
     * @param <T> the tree type
     * @param element an element
     * @param type the tree type
     *
     * @return the tree
     */
    private static <T extends Tree> T tree(Element element, Class<T> type) {
        return type.cast(element.tree());
    }

    /**
     * Records the grammar of a kind.
     *
     * @param kind the kind's grammar name
     * @param pattern its grammar
     */
    private static void put(String kind, Pattern pattern) {
        GRAMMARS.put(kind, pattern);
    }

    /**
     * Whether a non-root element's parent is of a kind.
     *
     * @param element an element
     * @param kind a kind
     *
     * @return whether the parent has that kind
     */
    private static boolean parentKind(Element element, Tree.Kind kind) {
        return element.parent().kind() == kind;
    }

    /**
     * Whether a modifiers element belongs to an annotation type, whose {@code @interface} javac puts among the
     * modifiers.
     *
     * @param element a modifiers element
     *
     * @return whether its parent is an annotation type declaration
     */
    private static boolean modifiersOfAnnotationType(Element element) {
        return (
            parentKind(element, Tree.Kind.ANNOTATION_TYPE)
            && tree(element.parent(), ClassTree.class).getModifiers() == element.tree()
        );
    }

    /**
     * Whether a class element is the body of an enum constant, which javac starts at the constant's name.
     *
     * @param element a class element
     *
     * @return whether it is an enum constant's body
     */
    private static boolean isConstantBody(Element element) {
        if (!parentKind(element, Tree.Kind.VARIABLE)) {
            return false;
        }
        Tree initializer = tree(element.parent(), VariableTree.class).getInitializer();
        return initializer instanceof NewClassTree && ((NewClassTree) initializer).getClassBody() == element.tree();
    }

    /**
     * Whether a new-class element is the one javac adds to an enum constant.
     *
     * @param element a new-class element
     *
     * @return whether javac added it for an enum constant
     */
    private static boolean isConstantNew(Element element) {
        for (Element up = element.parent(); up != null && up.kind() != Tree.Kind.ENUM; up = up.parent()) {
            if (up.kind() == Tree.Kind.VARIABLE) {
                return isEnumConstant(up) && tree(up, VariableTree.class).getInitializer() == element.tree();
            }
        }
        Element constant = element.parent();
        // Invariant: Spans.nest parents every new-class element before grammar matching. An orphan would need to
        // decline matching.
        assert constant != null : "A new-class element has a parent after span nesting";
        return (
            constant.parent() != null && constant.parent().kind() == Tree.Kind.VARIABLE
            && isEnumConstant(constant.parent()) && tree(
                constant.parent(), VariableTree.class
            ).getInitializer() == element.tree()
        );
    }

    /**
     * Whether a variable element is an enum constant: javac gives it a new expression and a type without text.
     *
     * @param element a variable element
     *
     * @return whether it is an enum constant
     */
    private static boolean isEnumConstant(Element element) {
        VariableTree variable = tree(element, VariableTree.class);
        return (
            variable.getInitializer() instanceof NewClassTree && element.find(variable.getType()) == null
            && enclosingKind(element) == Tree.Kind.ENUM
        );
    }

    /**
     * The kind of a non-root element's parent.
     *
     * @param element an element
     *
     * @return the kind
     */
    private static Tree.Kind enclosingKind(Element element) {
        return element.parent().kind();
    }

    /**
     * Whether a method element is a record's compact canonical constructor, whose parameters have no source.
     *
     * @param element a method element
     *
     * @return whether it is a compact constructor
     */
    static boolean isCompactConstructor(Element element) {
        MethodTree method = tree(element, MethodTree.class);
        return (
            method.getName().contentEquals("<init>") && enclosingKind(element) == Tree.Kind.RECORD
            && method.getParameters().stream().allMatch(parameter -> element.find(parameter) == null)
        );
    }

    /**
     * The name a method declaration holds in its gaps: its own name, or for a constructor, the name of its class.
     *
     * @param element a method element
     *
     * @return the name
     */
    private static String methodName(Element element) {
        MethodTree method = tree(element, MethodTree.class);
        if (!method.getName().contentEquals("<init>")) {
            return method.getName().toString();
        }
        for (Element up = element.parent(); up != null; up = up.parent()) {
            if (up.tree() instanceof ClassTree) {
                return ((ClassTree) up.tree()).getSimpleName().toString();
            }
        }
        return "";
    }

    /**
     * The variable or method whose name an array type holds when brackets follow the name, or {@code null}.
     *
     * @param element an array type element
     *
     * @return the declaration, or {@code null}
     */
    private static Element declarationOf(Element element) {
        Element up = element.parent();
        while (up.kind() == Tree.Kind.ARRAY_TYPE || up.kind() == Tree.Kind.ANNOTATED_TYPE) {
            up = up.parent();
        }
        if (
            up.kind() == Tree.Kind.VARIABLE && tree(up, VariableTree.class).getType() != null
            && contains(element, up.find(tree(up, VariableTree.class).getType()))
        ) {
            return up;
        }
        if (up.kind() == Tree.Kind.METHOD && contains(element, up.find(tree(up, MethodTree.class).getReturnType()))) {
            return up;
        }
        return null;
    }

    /**
     * The array creation whose dimensions an array type holds, through annotated types, or {@code null}.
     *
     * @param element an array type element
     *
     * @return the array creation, or {@code null}
     */
    private static Element newArrayOf(Element element) {
        Element up = element.parent();
        while (up.kind() == Tree.Kind.ANNOTATED_TYPE || up.kind() == Tree.Kind.ARRAY_TYPE) {
            up = up.parent();
        }
        return up.kind() == Tree.Kind.NEW_ARRAY ? up : null;
    }

    /**
     * Whether an element lies inside another or is it.
     *
     * @param outer the element that may be inside
     * @param inner the element that may contain it
     *
     * @return whether {@code inner} is {@code outer} or one of its ancestors
     */
    private static boolean contains(Element outer, Element inner) {
        for (Element up = outer; up != null; up = up.parent()) {
            if (up == inner) {
                return true;
            }
        }
        return false;
    }

    /**
     * The name of a variable or method declaration.
     *
     * @param declaration the declaration's element
     *
     * @return its name
     */
    private static String declarationName(Element declaration) {
        return (
            declaration.kind() == Tree.Kind.VARIABLE
            ? tree(declaration, VariableTree.class).getName().toString()
            : methodName(declaration)
        );
    }

    /**
     * A method's receiver parameter, if any, followed by its parameters, in source order.
     *
     * @param element a method element
     *
     * @return the trees
     */
    private static List<Tree> receiverAndParameters(Element element) {
        MethodTree method = tree(element, MethodTree.class);
        List<Tree> result = new ArrayList<>();
        if (method.getReceiverParameter() != null) {
            result.add(method.getReceiverParameter());
        }
        result.addAll(method.getParameters());
        return result;
    }

    /**
     * The name a member reference holds after its {@code ::}: the method's name, or {@code new}.
     *
     * @param reference the reference
     *
     * @return the name
     */
    private static String referenceName(MemberReferenceTree reference) {
        return reference.getName().contentEquals("<init>") ? "new" : reference.getName().toString();
    }

    /**
     * A label's text.
     *
     * @param label the label, or {@code null}
     *
     * @return its text, or {@code null}
     */
    private static String label(CharSequence label) {
        return label == null ? null : label.toString();
    }

    /**
     * A tree from an accessor newer than Java 17, or {@code null}.
     *
     * @param tree a tree
     * @param accessor the name of the accessor method
     *
     * @return the tree the accessor returns, or {@code null}
     */
    static Tree reflectTree(Tree tree, String accessor) {
        Object value = reflect(tree, accessor);
        return value instanceof Tree ? (Tree) value : null;
    }

    /**
     * A list of trees from an accessor newer than Java 17, or an empty list.
     *
     * @param tree a tree
     * @param accessor the name of the accessor method
     *
     * @return the trees the accessor returns
     */
    static List<? extends Tree> reflectList(Tree tree, String accessor) {
        Object value = reflect(tree, accessor);
        if (!(value instanceof List)) {
            return List.of();
        }
        List<Tree> trees = new ArrayList<>();
        for (Object member : (List<?>) value) {
            trees.add((Tree) member);
        }
        return trees;
    }

    /**
     * Calls an accessor of the {@code com.sun.source.tree} interface that a tree implements, if the running JDK has it,
     * so that the layer reads newer syntax on a newer JDK while compiling against Java 17.
     *
     * @param tree the tree
     * @param accessor the accessor's name
     *
     * @return what the accessor returns, or {@code null} when the JDK has no such accessor
     */
    private static Object reflect(Tree tree, String accessor) {
        for (Class<?> type = tree.getClass(); type != null; type = type.getSuperclass()) {
            for (Class<?> api : type.getInterfaces()) {
                if (!api.getPackageName().equals("com.sun.source.tree")) {
                    continue;
                }
                try {
                    Method method = api.getMethod(accessor);
                    return method.invoke(tree);
                } catch (NoSuchMethodException e) {
                    // Try the next interface.
                } catch (IllegalAccessException | InvocationTargetException e) {
                    // Defensive path: javac exposes working tree accessors. Another provider may fail the call.
                    throw new IllegalStateException("Cannot read " + accessor + " of a " + tree.getKind(), e);
                }
            }
        }
        return null;
    }
}
