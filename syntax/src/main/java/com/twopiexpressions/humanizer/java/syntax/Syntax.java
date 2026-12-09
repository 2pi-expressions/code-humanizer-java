// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.syntax;

import java.nio.charset.CharacterCodingException;
import java.util.Map;
import java.util.TreeMap;

/**
 * Reads files into the gap layer's model.
 */
public final class Syntax {

    /**
     * Not instantiable: static members only.
     */
    private Syntax() {
        // Static methods only.
    }

    /**
     * Reads a file. It is declined when its bytes are not valid in its charset, when javac rejects it, or when a
     * self-check of the gap layer fails.
     *
     * @param bytes the file's bytes
     * @param options how to read it
     *
     * @return the model, or the reason the file is declined
     */
    public static Outcome read(byte[] bytes, ReadOptions options) {
        SourceText source;
        try {
            source = SourceText.decode(bytes, options.charset());
        } catch (CharacterCodingException e) {
            return new Outcome.Declined("not valid " + options.charset().name());
        }
        return read(source, options);
    }

    /**
     * Reads decoded text, after the bytes were decoded; the entry point for edits, which produce new text.
     *
     * @param source the text
     * @param options how to read it
     *
     * @return the model, or why the file is declined
     */
    static Outcome read(SourceText source, ReadOptions options) {
        JavacReader.Parsed parsed = JavacReader.parse(source.text(), options.fileName(), options.sourceLevel());
        return buildModel(source, options, parsed);
    }

    /**
     * Interprets the compiler result and translates a source-model disagreement into a diagnostic.
     *
     * @param source the text the compiler parsed
     * @param options the source options used to parse it
     * @param parsed the compiler result
     *
     * @return the model or the decline with a source diagnostic
     */
    static Outcome buildModel(SourceText source, ReadOptions options, JavacReader.Parsed parsed) {
        if (!parsed.errors().isEmpty()) {
            Outcome.Diagnostic error = parsed.errors().get(0);
            return new Outcome.Declined("javac: " + error.line() + ": " + error.message(), error);
        }
        String text = source.text();
        try {
            Spans.Built built = Spans.build(text, parsed.unit(), parsed.positions());
            Map<String, Integer> quirkUses = new TreeMap<>();
            GapParser.parse(built, quirkUses);
            return new Outcome.Read(
                new SourceModel(source, options.withSourceLevel(parsed.level()), parsed, built, quirkUses)
            );
        } catch (LayerDefect defect) {
            String message = "layer defect: " + defect.check() + ": " + defect.getMessage();
            Outcome.Diagnostic error = diagnostic(text, defect.offset(), message);
            return new Outcome.Declined(
                "layer defect: " + defect.check() + " at line " + error.line() + ": " + defect.getMessage(),
                error
            );
        }
    }

    /**
     * Maps a raw source offset to the physical line and caret column used in reports.
     *
     * @param text the source text
     * @param offset the UTF-16 offset in the text; values outside it are clamped to its bounds
     * @param message what is wrong there
     *
     * @return the positioned diagnostic
     */
    static Outcome.Diagnostic diagnostic(String text, int offset, String message) {
        int position = Math.max(0, Math.min(offset, text.length()));
        int[] starts = SourceModel.lineStarts(text);
        int line = SourceModel.lineOf(starts, position);
        int start = starts[line - 1];
        int end = line < starts.length ? starts[line] : text.length();
        while (end > start && (text.charAt(end - 1) == '\n' || text.charAt(end - 1) == '\r')) {
            end--;
        }
        return new Outcome.Diagnostic(line, position - start + 1, text.substring(start, end), message);
    }
}
