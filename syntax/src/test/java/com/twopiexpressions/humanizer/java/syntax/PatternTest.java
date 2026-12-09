// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.syntax;

import static com.twopiexpressions.humanizer.java.syntax.Pattern.children;
import static com.twopiexpressions.humanizer.java.syntax.Pattern.choice;
import static com.twopiexpressions.humanizer.java.syntax.Pattern.keyword;
import static com.twopiexpressions.humanizer.java.syntax.Pattern.name;
import static com.twopiexpressions.humanizer.java.syntax.Pattern.ownedBy;
import static com.twopiexpressions.humanizer.java.syntax.Pattern.punctuation;
import static com.twopiexpressions.humanizer.java.syntax.Pattern.repeat;
import static com.twopiexpressions.humanizer.java.syntax.Pattern.sequence;
import static com.twopiexpressions.humanizer.java.syntax.Pattern.token;
import static org.assertj.core.api.Assertions.assertThat;

import com.sun.source.tree.ClassTree;
import com.sun.source.tree.Tree;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import org.junit.jupiter.api.Test;

class PatternTest {

    private final List<? extends Tree> members = members();
    private final Element element = new Element(members.get(0), 0, 100, 0);

    @Test
    void matchesSequencesRepetitionsAndChoices() {
        List<Object> items = tokens("a", "b", "b", "c");
        Pattern.Match m = new Pattern.Match(element, items, Map.of());
        Pattern pattern = sequence(
            token("a", Role.KEYWORD),
            repeat(token("b", Role.OPERATOR)),
            choice(token("x", Role.NAME), token("c", Role.PUNCTUATION))
        );

        assertThat(pattern.match(m, 0)).isEqualTo(4);
        m.apply(new HashMap<>());

        assertThat(items).extracting(item -> ((Token) item).role())
        .containsExactly(Role.KEYWORD, Role.OPERATOR, Role.OPERATOR, Role.PUNCTUATION);
    }

    @Test
    void undoesTheRolesOfAFailedAlternative() {
        List<Object> items = tokens("a", "b");
        Pattern.Match m = new Pattern.Match(element, items, Map.of());
        Pattern pattern = choice(
            sequence(token("a", Role.KEYWORD), token("x", Role.NAME)),
            sequence(token("a", Role.OPERATOR), token("b", Role.OPERATOR))
        );

        assertThat(pattern.match(m, 0)).isEqualTo(2);
        m.apply(new HashMap<>());
        assertThat(((Token) items.get(0)).role()).isEqualTo(Role.OPERATOR);
    }

    @Test
    void matchesAClaimedNameWithoutAToken() {
        Pattern.Match m = new Pattern.Match(element, tokens("x"), Map.of());

        assertThat(name(e -> "n").match(m, 0)).isEqualTo(-1);
        element.claimName();
        assertThat(name(e -> "n").match(m, 0)).isZero();
    }

    @Test
    void recognizesOnlyAnUnderscoreForAnUnnamedDeclaration() {
        Pattern.Match unnamed = new Pattern.Match(element, tokens("_"), Map.of());
        Pattern.Match named = new Pattern.Match(element, tokens("ordinary"), Map.of());
        Pattern.Match missing = new Pattern.Match(element, List.of(), Map.of());

        assertThat(name(e -> "").match(unnamed, 0)).isEqualTo(1);
        assertThat(name(e -> "").match(named, 0)).isNegative();
        assertThat(name(e -> "").match(missing, 0)).isNegative();
        assertThat(name(e -> null).match(named, 0)).isNegative();
    }

    @Test
    void matchesChildrenWithSeparatorsAndSkipsMembersNestedElsewhere() {
        Element first = child(members.get(1), element);
        Element second = child(members.get(2), element);
        Element nested = child(members.get(3), second);
        Map<Tree, Element> elements = new IdentityHashMap<>();
        elements.put(first.tree(), first);
        elements.put(second.tree(), second);
        elements.put(nested.tree(), nested);
        List<Object> items = new ArrayList<>(List.of(first));
        items.addAll(tokens(","));
        items.add(second);
        Pattern.Match m = new Pattern.Match(element, items, elements);

        Pattern pattern = children(e -> members.subList(1, 4), punctuation(","));
        assertThat(pattern.match(m, 0)).isEqualTo(3);
        assertThat(pattern.match(new Pattern.Match(element, List.of(first, second), elements), 0)).isNegative();
        assertThat(pattern.match(new Pattern.Match(element, List.of(second), elements), 0)).isNegative();
        elements.remove(nested.tree());
        assertThat(pattern.match(new Pattern.Match(element, items, elements), 0)).isEqualTo(3);
    }

    @Test
    void refusesAnUnpositionedChildWhenItsExpectedTokenIsMissing() {
        Pattern pattern = children(e -> List.of(members.get(1)), punctuation(","), missing -> keyword("_"));
        Pattern.Match match = new Pattern.Match(element, tokens("other"), Map.of());

        assertThat(pattern.match(match, 0)).isNegative();
    }

    @Test
    void givesTokensToAnotherOwner() {
        Element other = new Element(members.get(1), 0, 1, 1);
        List<Object> items = tokens("a");
        Pattern.Match m = new Pattern.Match(element, items, Map.of());

        assertThat(ownedBy(e -> other, token("a", Role.NAME)).match(m, 0)).isEqualTo(1);
        m.apply(new HashMap<>());
        assertThat(((Token) items.get(0)).owner()).isSameAs(other);
        assertThat(other.nameClaimed()).isTrue();
    }

    private static Element child(Tree tree, Element parent) {
        Element child = new Element(tree, 0, 1, 1);
        child.parent(parent);
        return child;
    }

    private static List<Object> tokens(String... values) {
        List<Object> tokens = new ArrayList<>();
        int offset = 0;
        for (String value : values) {
            tokens.add(new Token(TokenKind.IDENTIFIER, offset, offset + value.length(), value, value));
            offset += value.length();
        }
        return tokens;
    }

    /**
     * A class and its three fields, as distinct trees.
     */
    private static List<? extends Tree> members() {
        JavacReader.Parsed parsed = JavacReader.parse(
            "class T { int a; int b; int c; }", "T.java", OptionalInt.empty()
        );
        ClassTree type = (ClassTree) parsed.unit().getTypeDecls().get(0);
        List<Tree> trees = new ArrayList<>();
        trees.add(type);
        trees.addAll(type.getMembers());
        return trees;
    }
}
