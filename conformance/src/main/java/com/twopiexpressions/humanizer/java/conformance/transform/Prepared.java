// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.conformance.transform;

import com.twopiexpressions.humanizer.java.conformance.corpus.SourceUnit;
import com.twopiexpressions.humanizer.java.conformance.source.JavaLexer;
import com.twopiexpressions.humanizer.java.conformance.source.JavaSource;
import com.twopiexpressions.humanizer.java.conformance.source.Javac;
import com.twopiexpressions.humanizer.java.conformance.source.Lexed;
import com.twopiexpressions.humanizer.java.conformance.source.ParsedSource;
import java.util.Optional;

/**
 * A source prepared for a harness transform: decoded, parsed by javac, and lexed.
 *
 * @param bytes the original bytes
 * @param source the decoded source
 * @param parsed the javac parse
 * @param lexed the lexer's comments and literals
 */
public record Prepared(byte[] bytes, JavaSource source, ParsedSource parsed, Lexed lexed) {

    /**
     * Prepares a unit, or returns empty when it is not UTF-8 or javac cannot parse it.
     *
     * @param unit the corpus file
     */
    public static Optional<Prepared> of(SourceUnit unit) {
        if (!JavaSource.isValidUtf8(unit.bytes())) {
            return Optional.empty();
        }
        JavaSource source = JavaSource.decode(unit.bytes());
        ParsedSource parsed = Javac.parse(source.text(), unit.sourceLevel(), unit.fileName());

        if (!parsed.parsed()) {
            return Optional.empty();
        }
        return Optional.of(new Prepared(unit.bytes(), source, parsed, JavaLexer.lex(source.text())));
    }

    /**
     * The decoded text.
     */
    public String text() {
        return source.text();
    }

    /**
     * The result of replacing the text.
     *
     * @param newText the new text
     */
    public TransformResult result(String newText) {
        if (newText.equals(source.text())) {
            return TransformResult.unchanged(bytes);
        }
        return TransformResult.changed(source.withText(newText).encode());
    }
}
