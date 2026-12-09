// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.syntax;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Shared helpers of the tests.
 */
final class Models {

    private Models() {
        // Static methods only.
    }

    /**
     * The repository root, passed by the Gradle test task.
     */
    static Path repoRoot() {
        String root = System.getProperty("humanizer.repoRoot");
        if (root == null) {
            throw new IllegalStateException("The system property humanizer.repoRoot is not set");
        }
        return Path.of(root);
    }

    /**
     * The model of a text, which must be read.
     *
     * @param text the source text
     *
     * @return the model
     */
    static SourceModel read(String text) {
        return read(text.getBytes(StandardCharsets.UTF_8), "T.java");
    }

    /**
     * The model of a file's bytes, which must be read.
     *
     * @param bytes the file's bytes
     * @param fileName the file name it is read under
     *
     * @return the model
     */
    static SourceModel read(byte[] bytes, String fileName) {
        Outcome outcome = Syntax.read(bytes, ReadOptions.of(fileName));
        if (outcome instanceof Outcome.Declined declined) {
            throw new AssertionError(fileName + " declined: " + declined.reason());
        }
        return ((Outcome.Read) outcome).model();
    }

    /**
     * The significant tokens of a text whose value is the given one, in order.
     *
     * @param model the text's model
     * @param value the token value to find
     *
     * @return the matching tokens
     */
    static List<Token> tokens(SourceModel model, String value) {
        return model.tokens().stream().filter(token -> !token.isTrivia() && token.value().equals(value)).collect(
            Collectors.toList()
        );
    }

    /**
     * The only significant token with a value.
     *
     * @param model the text's model
     * @param value the token value to find
     *
     * @return the token
     */
    static Token token(SourceModel model, String value) {
        List<Token> tokens = tokens(model, value);
        if (tokens.size() != 1) {
            throw new AssertionError(tokens.size() + " tokens '" + value + "'");
        }
        return tokens.get(0);
    }
}
