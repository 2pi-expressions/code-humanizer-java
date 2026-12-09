// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.syntax;

import com.sun.source.tree.Tree;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * A grammar pattern over an element's items: its significant gap tokens and its child elements, in text order.
 * Patterns are parsing expressions: choices are ordered, repetition is greedy, and roles are recorded while matching,
 * undone when an alternative fails, and applied when the whole element matches.
 */
abstract class Pattern {

    /**
     * The modifier keywords, which a modifiers element holds in its gaps.
     */
    static final Set<String> MODIFIERS = Set.of(
        "public", "protected", "private", "static", "final", "abstract", "native", "synchronized", "transient",
        "volatile", "strictfp", "default", "sealed", "non-sealed"
    );

    /**
     * Matches at a position.
     *
     * @param m the match state of the element
     * @param position the item position to start at
     *
     * @return the position after the match, or -1
     * @return the position after the match, or -1 when it does not match
     */
    abstract int match(Match m, int position);

    /**
     * A token with this translated value, given a role.
     *
     * @param value the translated token text to match
     * @param role the role a matching token gets
     *
     * @return the pattern
     */
    static Pattern token(String value, Role role) {
        return new Pattern() {
            @Override
            int match(Match m, int position) {
                Token token = m.token(position);
                if (token == null || !token.value().equals(value)) {
                    return -1;
                }
                m.assign(token, role);
                return position + 1;
            }
        };
    }

    /**
     * A keyword of the element.
     *
     * @param value the keyword's text
     *
     * @return the pattern
     */
    static Pattern keyword(String value) {
        return token(value, Role.KEYWORD);
    }

    /**
     * An operator.
     *
     * @param value the operator's text
     *
     * @return the pattern
     */
    static Pattern operator(String value) {
        return token(value, Role.OPERATOR);
    }

    /**
     * A bracket, separator, terminator, or other punctuation, with the role its text implies.
     *
     * @param value the punctuation's text
     *
     * @return the pattern
     */
    static Pattern punctuation(String value) {
        return token(value, roleOf(value));
    }

    /**
     * Any modifier keyword.
     */
    static Pattern modifier() {
        return new Pattern() {
            @Override
            int match(Match m, int position) {
                Token token = m.token(position);
                if (token == null || !MODIFIERS.contains(token.value())) {
                    return -1;
                }
                m.assign(token, Role.MODIFIER);
                return position + 1;
            }
        };
    }

    /**
     * The name javac records without a position for the element, or for the current owner. An empty expected name
     * matches {@code _}. When a quirk has already given the owner its name, this matches nothing.
     *
     * @param expected the name the element holds
     *
     * @return the pattern
     */
    static Pattern name(Function<Element, String> expected) {
        return new Pattern() {
            @Override
            int match(Match m, int position) {
                String name = expected.apply(m.element());
                if (name == null) {
                    return -1;
                }
                Token token = m.token(position);
                if (token != null && (token.value().equals(name) || name.isEmpty() && token.value().equals("_"))) {
                    m.assign(token, Role.NAME);
                    return position + 1;
                }
                return m.owner().nameClaimed() ? position : -1;
            }
        };
    }

    /**
     * The child element of a tree. It matches nothing when the tree is null or has no text, or when its element is
     * nested in another element because of a quirk.
     *
     * @param tree the child's tree, from the element
     *
     * @return the pattern
     */
    static Pattern child(Function<Element, ? extends Tree> tree) {
        return new Pattern() {
            @Override
            int match(Match m, int position) {
                Tree target = tree.apply(m.element());
                if (target == null) {
                    return position;
                }
                Element element = m.elements().get(target);
                if (element == null || element.parent() != m.element()) {
                    return position;
                }
                return m.item(position) == element ? position + 1 : -1;
            }
        };
    }

    /**
     * The child elements of a list of trees, with a separator between those that are children of this element.
     * Members without text, or nested in another element, are skipped.
     *
     * @param trees the children's trees, from the element
     * @param separator what separates two children
     *
     * @return the pattern
     */
    static Pattern children(Function<Element, ? extends List<? extends Tree>> trees, Pattern separator) {
        return children(trees, separator, member -> null);
    }

    /**
     * Matches list members in tree order, allowing a token pattern for known members without a usable span.
     * Members nested in another element are skipped.
     *
     * @param trees the children's trees, from the element
     * @param separator what separates two children
     * @param unpositioned the pattern for a member without an element, or null to skip that member
     *
     * @return the pattern
     */
    static Pattern children(
        Function<Element, ? extends List<? extends Tree>> trees,
        Pattern separator,
        Function<Tree, Pattern> unpositioned
    ) {
        return new Pattern() {
            @Override
            int match(Match m, int position) {
                List<? extends Tree> members = trees.apply(m.element());
                int current = position;
                boolean first = true;
                for (Tree member : members) {
                    Element element = m.elements().get(member);
                    Pattern tokens = element == null ? unpositioned.apply(member) : null;
                    if (tokens == null && (element == null || element.parent() != m.element())) {
                        continue;
                    }
                    if (!first) {
                        current = separator.match(m, current);
                        if (current < 0) {
                            return -1;
                        }
                    }
                    if (tokens != null) {
                        current = tokens.match(m, current);
                    } else if (m.item(current) == element) {
                        current++;
                    } else {
                        return -1;
                    }
                    if (current < 0) {
                        return -1;
                    }
                    first = false;
                }
                return current;
            }
        };
    }

    /**
     * Any child element, of the given kinds when any are given.
     *
     * @param kinds the kinds a child may have; any kind when none are given
     *
     * @return the pattern
     */
    static Pattern anyChild(Tree.Kind... kinds) {
        Set<Tree.Kind> accepted = kinds.length == 0 ? EnumSet.allOf(Tree.Kind.class) : EnumSet.copyOf(
            Arrays.asList(kinds)
        );
        return new Pattern() {
            @Override
            int match(Match m, int position) {
                Object item = m.item(position);
                return item instanceof Element && accepted.contains(((Element) item).kind()) ? position + 1 : -1;
            }
        };
    }

    /**
     * The end of the element's items.
     */
    static Pattern end() {
        return new Pattern() {
            @Override
            int match(Match m, int position) {
                return position == m.size() ? position : -1;
            }
        };
    }

    /**
     * Whole-element alternatives: the first that consumes all of the element's items.
     *
     * @param alternatives the alternatives
     *
     * @return the pattern
     */
    static Pattern alternatives(Pattern... alternatives) {
        Pattern[] complete = new Pattern[alternatives.length];
        for (int i = 0; i < alternatives.length; i++) {
            complete[i] = sequence(alternatives[i], end());
        }
        return choice(complete);
    }

    /**
     * A keyword whose text depends on the element.
     *
     * @param value the keyword's text, from the element
     *
     * @return the pattern
     */
    static Pattern keyword(Function<Element, String> value) {
        return new Pattern() {
            @Override
            int match(Match m, int position) {
                return token(value.apply(m.element()), Role.KEYWORD).match(m, position);
            }
        };
    }

    /**
     * Nothing: matches without consuming an item.
     */
    static Pattern nothing() {
        return sequence();
    }

    /**
     * The part at least once, greedily.
     *
     * @param part the part
     *
     * @return the pattern
     */
    static Pattern repeatOnce(Pattern part) {
        return sequence(part, repeat(part));
    }

    /**
     * All parts in order.
     *
     * @param parts the parts
     *
     * @return the pattern
     */
    static Pattern sequence(Pattern... parts) {
        return new Pattern() {
            @Override
            int match(Match m, int position) {
                int current = position;
                for (Pattern part : parts) {
                    current = part.match(m, current);
                    if (current < 0) {
                        return -1;
                    }
                }
                return current;
            }
        };
    }

    /**
     * The part, or nothing.
     *
     * @param part the part
     *
     * @return the pattern
     */
    static Pattern optional(Pattern part) {
        return new Pattern() {
            @Override
            int match(Match m, int position) {
                int mark = m.mark();
                int end = part.match(m, position);
                if (end < 0) {
                    m.reset(mark);
                    return position;
                }
                return end;
            }
        };
    }

    /**
     * The part as often as it matches, greedily.
     *
     * @param part the part
     *
     * @return the pattern
     */
    static Pattern repeat(Pattern part) {
        return new Pattern() {
            @Override
            int match(Match m, int position) {
                int current = position;
                while (true) {
                    int mark = m.mark();
                    int end = part.match(m, current);
                    if (end <= current) {
                        m.reset(mark);
                        return current;
                    }
                    current = end;
                }
            }
        };
    }

    /**
     * The first alternative that matches.
     *
     * @param alternatives the alternatives
     *
     * @return the pattern
     */
    static Pattern choice(Pattern... alternatives) {
        return new Pattern() {
            @Override
            int match(Match m, int position) {
                for (Pattern alternative : alternatives) {
                    int mark = m.mark();
                    int end = alternative.match(m, position);
                    if (end >= 0) {
                        return end;
                    }
                    m.reset(mark);
                }
                return -1;
            }
        };
    }

    /**
     * The part, only when the element satisfies a condition.
     *
     * @param condition the condition
     * @param part the part
     *
     * @return the pattern
     */
    static Pattern when(Predicate<Element> condition, Pattern part) {
        return new Pattern() {
            @Override
            int match(Match m, int position) {
                return condition.test(m.element()) ? part.match(m, position) : -1;
            }
        };
    }

    /**
     * An alternative for one of javac's quirks, counted when the element matches through it.
     *
     * @param name the quirk's name, as the quirk table and the counts call it
     * @param alternative the pattern that matches the quirk
     *
     * @return the pattern
     */
    static Pattern quirk(String name, Pattern alternative) {
        return new Pattern() {
            @Override
            int match(Match m, int position) {
                int end = alternative.match(m, position);
                if (end >= 0) {
                    m.quirk(name);
                }
                return end;
            }
        };
    }

    /**
     * The part, whose tokens belong to another element, such as the element's parent.
     *
     * @param owner the element that owns the part's tokens, from the matched element
     * @param part the part
     *
     * @return the pattern
     */
    static Pattern ownedBy(Function<Element, Element> owner, Pattern part) {
        return new Pattern() {
            @Override
            int match(Match m, int position) {
                Element target = owner.apply(m.element());
                if (target == null) {
                    return -1;
                }
                Element previous = m.pushOwner(target);
                try {
                    return part.match(m, position);
                } finally {
                    m.popOwner(previous);
                }
            }
        };
    }

    /**
     * The role of a keyword-like token by its text: a modifier or another keyword.
     *
     * @param value the token's text
     *
     * @return its role
     */
    static Role roleOf(String value) {
        switch (value) {
            case "(":
            case "[":
            case "{":
            case "<":
                return Role.OPEN;
            case ")":
            case "]":
            case "}":
            case ">":
                return Role.CLOSE;
            case ",":
                return Role.SEPARATOR;
            case ";":
                return Role.TERMINATOR;
            default:
                return Role.PUNCTUATION;
        }
    }

    /**
     * The state of matching one element's items.
     */
    static final class Match {

        /**
         * A role given to a token, or a quirk used; recorded until the element matches.
         */
        private static final class Assignment {
            /**
             * The token that matched.
             */
            final Token token;

            /**
             * The role it gets.
             */
            final Role role;

            /**
             * The element it belongs to.
             */
            final Element owner;

            /**
             * The quirk whose alternative matched it, or {@code null}.
             */
            final String quirk;

            /**
             * Records that a pattern matched a token.
             *
             * @param token the token
             * @param role the role it gets
             * @param owner the element it belongs to
             * @param quirk the quirk whose alternative matched, or {@code null}
             */
            Assignment(Token token, Role role, Element owner, String quirk) {
                this.token = token;
                this.role = role;
                this.owner = owner;
                this.quirk = quirk;
            }
        }

        private final Element element;
        private final List<Object> items;
        private final Map<Tree, Element> elements;
        private final List<Assignment> assignments = new ArrayList<>();
        private Element owner;

        /**
         * Starts matching an element's items.
         *
         * @param element the element whose gaps are matched
         * @param items its significant tokens and child elements, in order
         * @param elements every element of the file, by tree
         */
        Match(Element element, List<Object> items, Map<Tree, Element> elements) {
            this.element = element;
            this.items = items;
            this.elements = elements;
            this.owner = element;
        }

        /**
         * The element being matched.
         *
         * @return the element
         */
        Element element() {
            return element;
        }

        /**
         * The element that owns the tokens matched now: the element itself, or another while an owned part matches.
         *
         * @return the owner
         */
        Element owner() {
            return owner;
        }

        /**
         * Every element of the file, by tree, for patterns that name a child by its tree.
         *
         * @return the elements
         */
        Map<Tree, Element> elements() {
            return elements;
        }

        /**
         * The number of items.
         *
         * @return the count
         */
        int size() {
            return items.size();
        }

        /**
         * The item at a position: a token or a child element.
         *
         * @param position the position
         *
         * @return the item
         */
        Object item(int position) {
            return position < items.size() ? items.get(position) : null;
        }

        /**
         * The token at a position, if the item there is a token.
         *
         * @param position the position
         *
         * @return the token, or {@code null}
         */
        Token token(int position) {
            Object item = item(position);
            return item instanceof Token ? (Token) item : null;
        }

        /**
         * Gives a token its role, owned by the current owner; applied only when the whole element matches.
         *
         * @param token the token
         * @param role its role
         */
        void assign(Token token, Role role) {
            assignments.add(new Assignment(token, role, owner, null));
        }

        /**
         * Records that a quirk's alternative matched, to count it when the whole element matches.
         *
         * @param name the quirk's name
         */
        void quirk(String name) {
            assignments.add(new Assignment(null, null, null, name));
        }

        /**
         * The current state, to return to when an alternative fails.
         *
         * @return the mark
         */
        int mark() {
            return assignments.size();
        }

        /**
         * Returns to a state that {@link #mark()} recorded, dropping what was assigned since.
         *
         * @param mark the mark
         */
        void reset(int mark) {
            assignments.subList(mark, assignments.size()).clear();
        }

        /**
         * Makes another element the owner of the tokens matched next.
         *
         * @param newOwner the new owner
         *
         * @return the previous owner, for {@link #popOwner}
         */
        Element pushOwner(Element newOwner) {
            Element previous = owner;
            owner = newOwner;
            return previous;
        }

        /**
         * Restores the owner that {@link #pushOwner} replaced.
         *
         * @param previous the previous owner
         */
        void popOwner(Element previous) {
            owner = previous;
        }

        /**
         * Applies the recorded roles and owners, and counts the quirks used.
         *
         * @param quirkUses the count of each quirk's uses, to add to
         */
        void apply(Map<String, Integer> quirkUses) {
            for (Assignment assignment : assignments) {
                if (assignment.quirk != null) {
                    quirkUses.merge(assignment.quirk, 1, Integer::sum);
                    continue;
                }
                assignment.token.role(assignment.role);
                assignment.token.owner(assignment.owner);
                if (assignment.role == Role.NAME && assignment.owner != element) {
                    assignment.owner.claimName();
                }
            }
        }
    }
}
