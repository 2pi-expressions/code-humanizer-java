// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.engine.rules;

import com.sun.source.doctree.BlockTagTree;
import com.sun.source.doctree.DocCommentTree;
import com.sun.source.doctree.DocTree;
import com.sun.source.doctree.EndElementTree;
import com.sun.source.doctree.ParamTree;
import com.sun.source.doctree.ProvidesTree;
import com.sun.source.doctree.ReferenceTree;
import com.sun.source.doctree.SeeTree;
import com.sun.source.doctree.SerialFieldTree;
import com.sun.source.doctree.SinceTree;
import com.sun.source.doctree.StartElementTree;
import com.sun.source.doctree.ThrowsTree;
import com.sun.source.doctree.UsesTree;
import com.sun.source.tree.ClassTree;
import com.sun.source.tree.MethodTree;
import com.sun.source.tree.ModuleTree;
import com.sun.source.tree.PackageTree;
import com.sun.source.tree.Tree;
import com.sun.source.tree.VariableTree;
import com.sun.source.util.DocSourcePositions;
import com.sun.source.util.TreePathScanner;
import com.twopiexpressions.humanizer.java.engine.Configuration.JavadocBlockTagLayout;
import com.twopiexpressions.humanizer.java.engine.Layout;
import com.twopiexpressions.humanizer.java.engine.Violation;
import com.twopiexpressions.humanizer.java.syntax.Edit;
import com.twopiexpressions.humanizer.java.syntax.SourceModel;
import com.twopiexpressions.humanizer.java.syntax.Token;
import com.twopiexpressions.humanizer.java.syntax.TokenKind;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Lays out prose block tags in traditional Javadoc. Javac identifies tags and their arguments.
 */
final class JavadocBlockTags {

    /**
     * Single-line HTML spans whose source text is retained as one unit.
     */
    private static final Pattern INLINE_HTML = Pattern.compile(
        "<(a|b|code|em|i|strong|sub|sup|u)(?:[ \\t]+[^<>]*?)?>.*?</\\1[ \\t]*>", Pattern.CASE_INSENSITIVE
    );

    /**
     * The original span, signature, and description of a prose tag.
     *
     * @param name the tag name
     * @param start the offset of its at sign
     * @param first the first physical line
     * @param last the last physical line
     * @param signature the tag name and any required arguments
     * @param words the prose units, with inline markup kept intact
     * @param aligned whether it already has the expanded shape
     */
    private record Tag(
        String name, int start, int first, int last, String signature, List<String> words, boolean aligned
    ) {

        /**
         * The signature and description on a single line.
         *
         * @return the compact tag without its margin
         */
        String compact() {
            return words.isEmpty() ? signature : signature + " " + String.join(" ", words);
        }
    }

    /**
     * Holds the rule's static entry point.
     */
    private JavadocBlockTags() {
    }

    /**
     * Checks documented declarations and records at most one layout finding per comment.
     *
     * @param layout the file's layout
     *
     * @return the block-tag layout findings
     */
    static List<Violation> check(Layout layout) {
        return check(layout, layout.model().docTrees().getSourcePositions());
    }

    /**
     * Checks tags using the documentation positions provided with the parsed tree.
     *
     * @param layout the file's layout
     * @param positions the provider for the documentation tree's source positions
     *
     * @return the block-tag layout findings
     */
    static List<Violation> check(Layout layout, DocSourcePositions positions) {
        SourceModel model = layout.model();
        if (model.tokens().stream().noneMatch(token -> token.kind() == TokenKind.DOC_COMMENT)) {
            return List.of();
        }
        List<Violation> violations = new ArrayList<>();
        Set<Token> checked = new HashSet<>();
        new TreePathScanner<Void, Void>() {
            @Override
            public Void visitClass(ClassTree tree, Void unused) {
                checkComment(tree);
                return super.visitClass(tree, unused);
            }

            @Override
            public Void visitMethod(MethodTree tree, Void unused) {
                checkComment(tree);
                return super.visitMethod(tree, unused);
            }

            @Override
            public Void visitVariable(VariableTree tree, Void unused) {
                if (getCurrentPath().getParentPath().getLeaf() instanceof ClassTree) {
                    checkComment(tree);
                }
                return super.visitVariable(tree, unused);
            }

            @Override
            public Void visitPackage(PackageTree tree, Void unused) {
                checkComment(tree);
                return super.visitPackage(tree, unused);
            }

            @Override
            public Void visitModule(ModuleTree tree, Void unused) {
                checkComment(tree);
                return super.visitModule(tree, unused);
            }

            /**
             * Checks an attached block whose source can be located without moving the comment.
             *
             * @param tree the documented declaration
             */
            private void checkComment(Tree tree) {
                if (model.element(tree) == null) {
                    return;
                }
                Token token = Javadoc.docComment(model, model.firstToken(tree));
                if (token == null || token.kind() != TokenKind.DOC_COMMENT || !checked.add(token)) {
                    return;
                }
                Layout.Line opening = layout.lineOf(token);
                if (opening.start() + opening.indentation().length() != token.start()) {
                    return;
                }
                DocCommentTree doc = model.docTrees().getDocCommentTree(getCurrentPath());
                if (doc != null && !doc.getBlockTags().isEmpty()) {
                    new Section(layout, token, doc, positions).check(violations);
                }
            }
        }.scan(model.unit(), null);
        return violations;
    }

    /**
     * A comment's tag section and its physical margin.
     */
    private static final class Section {

        private final Layout layout;
        private final Token comment;
        private final DocCommentTree doc;
        private final DocSourcePositions positions;
        private final String margin;
        private final String prefix;
        private final String bodyPrefix;
        private final int limit;

        /**
         * Uses the shaped comment's star margin for the tag lines.
         *
         * @param layout the file's layout
         * @param comment the comment token
         * @param doc javac's documentation tree
         * @param positions the provider for that tree's source positions
         */
        private Section(Layout layout, Token comment, DocCommentTree doc, DocSourcePositions positions) {
            this.layout = layout;
            this.comment = comment;
            this.doc = doc;
            this.positions = positions;
            this.margin = layout.lineOf(comment).indentation() + " *";
            this.prefix = margin + " ";
            this.bodyPrefix = prefix + " ".repeat(layout.config().unitWidth());
            this.limit = layout.config().maxLineLength();
        }

        /**
         * Checks spacing and wrapping, preserving tag lines that already follow the chosen layout.
         *
         * @param violations the findings to add to
         */
        private void check(List<Violation> violations) {
            List<Tag> tags = readTags();
            if (tags == null) {
                return;
            }
            Tag first = tags.get(0);
            if (preformattedBody()) {
                return;
            }
            int start = layout.line(first.first()).start();
            Tag last = tags.get(tags.size() - 1);
            int end = layout.line(last.last()).contentEnd();
            String eol = layout.model().lineTerminatorAt(start);
            if (!endsLinesWith(first, last, eol)) {
                return;
            }
            boolean expanded = expanded(tags);
            List<String> lines = laidOut(tags, expanded);
            if (lines == null) {
                return;
            }
            String replacement = String.join(eol, lines);
            if (!replacement.equals(layout.text().substring(start, end))) {
                String style = expanded ? "expanded" : "compact";
                String repaired = (
                    layout.text().substring(comment.start(), start) + replacement
                    + layout.text().substring(end, comment.end())
                );
                violations.add(Violation.repairable(
                    layout,
                    Javadoc.BLOCK_TAG_LAYOUT,
                    first.start(),
                    first.start() + first.name().length() + 1,
                    "Javadoc block tags use " + style + " layout",
                    List.of(new Edit(comment.start(), comment.end(), repaired))
                ));
            }
        }

        /**
         * Reads the comment's block tags, when every one is a supported prose tag and only blank margin lines
         * separate them.
         *
         * @return the tags in order, or {@code null} when the section is left as written
         */
        private List<Tag> readTags() {
            List<Tag> tags = new ArrayList<>();
            for (DocTree tree : doc.getBlockTags()) {
                Tag tag = read(tree);
                if (tag == null || !tags.isEmpty() && !blankMarginBetween(tags.get(tags.size() - 1), tag)) {
                    return null;
                }
                tags.add(tag);
            }
            return tags;
        }

        /**
         * Whether every line of the section ends with the same line terminator, which a replacement keeps.
         *
         * @param first the first tag
         * @param last the last tag
         * @param eol the first line's terminator
         *
         * @return whether the lines from the first tag to the last end with it
         */
        private boolean endsLinesWith(Tag first, Tag last, String eol) {
            for (int n = first.first(); n < last.last(); n++) {
                Layout.Line line = layout.line(n);
                if (!layout.text().substring(line.contentEnd(), line.end()).equals(eol)) {
                    return false;
                }
            }
            return true;
        }

        /**
         * Whether the section takes the expanded layout: always when it is configured, and in {@code auto} when a
         * tag spans lines or would not fit compactly.
         *
         * @param tags the tags
         *
         * @return whether to expand the section
         */
        private boolean expanded(List<Tag> tags) {
            JavadocBlockTagLayout mode = layout.config().javadocBlockTagLayout();
            return (
                mode == JavadocBlockTagLayout.EXPANDED
                || tags.stream().anyMatch(
                    tag -> layout.width(prefix + tag.compact()) > limit
                    || mode == JavadocBlockTagLayout.AUTO && tag.first() != tag.last()
                )
            );
        }

        /**
         * Lays out the tags: a blank margin line between groups, tags already in the chosen layout as written, and
         * the others rebuilt, with an expanded description wrapped one unit under its signature.
         *
         * @param tags the tags
         * @param expanded whether the section takes the expanded layout
         *
         * @return the section's lines, or {@code null} when a description cannot be wrapped
         */
        private List<String> laidOut(List<Tag> tags, boolean expanded) {
            List<String> lines = new ArrayList<>();
            for (int i = 0; i < tags.size(); i++) {
                Tag tag = tags.get(i);
                if (i > 0 && (expanded || !tags.get(i - 1).name().equals(tag.name()))) {
                    lines.add(margin);
                }
                if (
                    expanded ? tag.aligned() : tag.first() == tag.last() && layout.length(
                        layout.line(tag.first())
                    ) <= limit
                ) {
                    lines.add(
                        layout.text().substring(layout.line(tag.first()).start(), layout.line(tag.last()).contentEnd())
                    );
                } else if (expanded) {
                    lines.add(prefix + tag.signature());
                    if (!wrap(tag.words(), lines)) {
                        return null;
                    }
                } else {
                    lines.add(prefix + tag.compact());
                }
            }
            return lines;
        }

        /**
         * Reads a supported prose tag at its source positions. Paragraphs and structured descriptions are left intact.
         *
         * @param tree javac's block tag
         *
         * @return the tag, or null when its text cannot safely be reflowed
         */
        private Tag read(DocTree tree) {
            if (!(tree instanceof BlockTagTree block) || tree.getKind() == DocTree.Kind.UNKNOWN_BLOCK_TAG) {
                return null;
            }
            int start = start(tree);
            int end = end(tree);
            // Defensive decision: javac normally returns bounds inside this comment. Guard against inconsistent
            // reported coordinates.
            if (start < comment.start() || end <= start || end > comment.end()) {
                // Defensive path (expected): Malformed compiler offsets must preserve the original comment. The
                // position tests exercise this.
                return null;
            }
            Layout.Line first = layout.lineOf(start);
            Layout.Line last = layout.lineOf(end - 1);
            int signatureEnd = signatureEnd(tree, start + block.getTagName().length() + 1);
            int firstContent = first.start() + margin.length();
            if (
                // Defensive: Compiler offsets normally end in a physical line's content. An edit must not split its
                // terminator.
                signatureEnd <= start || signatureEnd > end || start < firstContent || end > last.contentEnd()
                || !hasMargin(first)
                || !layout.text().substring(firstContent, start).isBlank()
                || !layout.text().substring(end, last.contentEnd()).isBlank()
            ) {
                return null;
            }
            Layout.Line signatureLine = layout.lineOf(signatureEnd - 1);
            String signature = slice(start, signatureEnd);
            if (signature == null) {
                return null;
            }
            boolean aligned = (
                signatureLine.number() == first.number() && start == first.start() + prefix.length()
                && layout.text().startsWith(prefix, first.start())
            );
            List<String> description = new ArrayList<>();
            for (int n = signatureLine.number(); n <= last.number(); n++) {
                Layout.Line line = layout.line(n);
                if (!hasMargin(line)) {
                    return null;
                }
                int from = n == signatureLine.number() ? signatureEnd : line.start() + margin.length();
                String raw = layout.text().substring(from, Math.min(end, line.contentEnd()));
                if (n == signatureLine.number() && raw.isBlank()) {
                    continue;
                }
                List<String> words = words(raw);
                if (words == null || words.isEmpty()) {
                    return null;
                }
                int whitespace = raw.length() - raw.stripLeading().length();
                aligned &= (
                    n > signatureLine.number() && layout.width(margin + raw.substring(0, whitespace)) == layout.width(
                        bodyPrefix
                    )
                    && (
                        layout.length(line) <= limit || words.size() == 1 && layout.width(
                            bodyPrefix + words.get(0)
                        ) > limit
                    )
                );
                description.addAll(words);
            }
            return new Tag(block.getTagName(), start, first.number(), last.number(), signature, description, aligned);
        }

        /**
         * Locates a signature's last argument using javac's positions.
         *
         * @param tree the tag
         * @param headerEnd the offset just after the name of the tag
         *
         * @return the exclusive end of the signature, or -1 for an unsupported signature
         */
        private int signatureEnd(DocTree tree, int headerEnd) {
            if (tree instanceof ParamTree param) {
                int end = end(param.getName());
                // Defensive: The parameter name normally ends after the tag header. Validate it before inspecting its
                // closing angle.
                if (param.isTypeParameter() && end >= headerEnd) {
                    while (
                        // Defensive: javac reports the angle directly after the name. Other offsets must be bounded
                        // while scanning space.
                        end < comment.end() && (layout.text().charAt(end) == ' ' || layout.text().charAt(end) == '\t')
                    ) {
                        end++;
                    }
                    // Defensive: The closing angle normally has a source coordinate. An invalid or translated angle
                    // must not be rewritten.
                    return end < comment.end() && layout.text().charAt(end) == '>' ? end + 1 : -1;
                }
                return end;
            }
            if (tree instanceof ThrowsTree thrown) {
                return end(thrown.getExceptionName());
            }
            if (tree instanceof UsesTree uses) {
                return end(uses.getServiceType());
            }
            if (tree instanceof ProvidesTree provides) {
                return end(provides.getServiceType());
            }
            if (tree instanceof SerialFieldTree field) {
                return end(field.getType());
            }
            if (tree instanceof SeeTree see) {
                // Defensive decision: An empty reference list from a different provider cannot anchor a signature.
                if (see.getReference().isEmpty()) {
                    // Unreachable defensive path: javac emits an erroneous tag for an empty @see.
                    return -1;
                }
                return see.getReference().get(0) instanceof ReferenceTree reference ? end(reference) : -1;
            }
            if (tree instanceof SinceTree since && !since.getBody().isEmpty()) {
                int at = start(since.getBody().get(0));
                // Defensive decision: The since body normally starts inside this tag. A misplaced position cannot
                // anchor the edit.
                if (at < headerEnd || at >= comment.end()) {
                    // Defensive path (expected): The position test supplies missing and out-of-bounds body offsets.
                    return -1;
                }
                int bound = layout.lineOf(at).contentEnd();
                while (at < bound && !Character.isWhitespace(layout.text().charAt(at))) {
                    at++;
                }
                return at;
            }
            return headerEnd;
        }

        /**
         * Reads a signature across comment margins, keeping spacing inside each source line.
         *
         * @param start the first signature character
         * @param end the exclusive end
         *
         * @return the signature flattened to a single line, or null for a nonstandard margin
         */
        private String slice(int start, int end) {
            Layout.Line first = layout.lineOf(start);
            Layout.Line last = layout.lineOf(end - 1);
            List<String> parts = new ArrayList<>();
            for (int n = first.number(); n <= last.number(); n++) {
                Layout.Line line = layout.line(n);
                if (!hasMargin(line)) {
                    return null;
                }
                int from = n == first.number() ? start : line.start() + margin.length();
                parts.add(layout.text().substring(from, Math.min(end, line.contentEnd())).strip());
            }
            return String.join(" ", parts);
        }

        /**
         * Wraps prose at unit boundaries. A word beginning with an at sign must not become a new block tag.
         *
         * @param words the description units
         * @param lines the formatted lines
         *
         * @return whether wrapping preserved the tag syntax
         */
        private boolean wrap(List<String> words, List<String> lines) {
            String line = bodyPrefix;
            for (String word : words) {
                if (line.length() > bodyPrefix.length() && layout.width(line + " " + word) > limit) {
                    lines.add(line);
                    line = bodyPrefix;
                }
                if (line.length() == bodyPrefix.length() && word.startsWith("@")) {
                    return false;
                }
                line += (line.length() == bodyPrefix.length() ? "" : " ") + word;
            }
            if (line.length() > bodyPrefix.length()) {
                lines.add(line);
            }
            return true;
        }

        /**
         * Whether a preformatted HTML section is still open in the introductory documentation.
         *
         * @return whether the block tags start within preformatted text
         */
        private boolean preformattedBody() {
            boolean open = false;
            for (DocTree part : doc.getFullBody()) {
                if (part instanceof StartElementTree element && element.getName().toString().equalsIgnoreCase("pre")) {
                    open = true;
                } else if (
                    part instanceof EndElementTree element && element.getName().toString().equalsIgnoreCase("pre")
                ) {
                    open = false;
                }
            }
            return open;
        }

        /**
         * Checks that the gap can be replaced with a layout separator.
         *
         * @param previous the tag before the gap
         * @param next the tag after the gap
         *
         * @return whether only blank comment lines separate the tags
         */
        private boolean blankMarginBetween(Tag previous, Tag next) {
            // Defensive decision: Parsed tags normally arrive on separate lines in order. Refuse rewriting an
            // overlapping or reversed gap.
            if (previous.last() >= next.first()) {
                // Unreachable defensive path: Each accepted tag ends before another tag's start on a later line.
                return false;
            }
            for (int n = previous.last() + 1; n < next.first(); n++) {
                Layout.Line line = layout.line(n);
                if (
                    !hasMargin(line) || !layout.text().substring(
                        line.start() + margin.length(), line.contentEnd()
                    ).isBlank()
                ) {
                    return false;
                }
            }
            return true;
        }

        /**
         * Checks that the source line has the expected comment margin.
         *
         * @param line the source line
         *
         * @return whether the margin is on the line
         */
        private boolean hasMargin(Layout.Line line) {
            return line.start() + margin.length() <= line.contentEnd() && layout.text().startsWith(
                margin, line.start()
            );
        }

        /**
         * Locates the start of a documentation node in the original source.
         *
         * @param tree the documentation node
         *
         * @return the start offset, or -1 when unavailable
         */
        private int start(DocTree tree) {
            return (int) positions.getStartPosition(layout.model().unit(), doc, tree);
        }

        /**
         * Locates the end of a documentation node in the original source.
         *
         * @param tree the documentation node
         *
         * @return the exclusive end offset, or -1 when unavailable
         */
        private int end(DocTree tree) {
            return (int) positions.getEndPosition(layout.model().unit(), doc, tree);
        }
    }

    /**
     * Splits prose at spaces outside inline tags and HTML spans. Markup spanning physical lines stays as written.
     *
     * @param text the prose on one physical line
     *
     * @return the prose units, or null for unsupported markup
     */
    private static List<String> words(String text) {
        List<String> words = new ArrayList<>();
        for (int at = 0; at < text.length();) {
            if (horizontalSpace(text.charAt(at))) {
                at++;
                continue;
            }
            int start = at;
            while (at < text.length() && !horizontalSpace(text.charAt(at))) {
                if (text.startsWith("{@", at)) {
                    at = inlineTagEnd(text, at);
                    if (at < 0) {
                        return null;
                    }
                } else if (text.charAt(at) == '<') {
                    var matcher = INLINE_HTML.matcher(text).region(at, text.length());
                    if (!matcher.lookingAt()) {
                        return null;
                    }
                    at = matcher.end();
                } else {
                    at++;
                }
            }
            words.add(text.substring(start, at));
        }
        return words;
    }

    /**
     * Finds the closing brace of an inline tag, counting balanced braces inside code.
     *
     * @param text the physical line
     * @param start the first brace of the tag
     *
     * @return the offset after the closing brace, or -1 for an incomplete tag
     */
    private static int inlineTagEnd(String text, int start) {
        int depth = 0;
        for (int i = start; i < text.length(); i++) {
            if (text.charAt(i) == '{') {
                depth++;
            } else if (text.charAt(i) == '}' && --depth == 0) {
                return i + 1;
            }
        }
        return -1;
    }

    /**
     * Checks for whitespace that can separate HTML prose on a physical Java source line.
     *
     * @param c the character
     *
     * @return whether it is a space or tab
     */
    private static boolean horizontalSpace(char c) {
        return c == ' ' || c == '\t';
    }
}
