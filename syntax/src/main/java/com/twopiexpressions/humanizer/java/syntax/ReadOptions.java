// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.syntax;

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.OptionalInt;

/**
 * How to read one file.
 *
 * @param fileName the file's name, used in javac's diagnostics
 * @param charset the file's charset
 * @param sourceLevel the Java source level, or empty to use the running JDK's
 */
public record ReadOptions(String fileName, Charset charset, OptionalInt sourceLevel) {

    /**
     * Checks the components.
     */
    public ReadOptions {
        Objects.requireNonNull(fileName, "fileName");
        Objects.requireNonNull(charset, "charset");
        Objects.requireNonNull(sourceLevel, "sourceLevel");
    }

    /**
     * Options for a UTF-8 file without a source level.
     *
     * @param fileName the file's name
     *
     * @return the options
     */
    public static ReadOptions of(String fileName) {
        return new ReadOptions(fileName, StandardCharsets.UTF_8, OptionalInt.empty());
    }

    /**
     * The same options with a source level.
     *
     * @param level the Java source level
     *
     * @return the options
     */
    public ReadOptions withSourceLevel(int level) {
        return new ReadOptions(fileName, charset, OptionalInt.of(level));
    }

    /**
     * The same options with a charset.
     *
     * @param newCharset the file's charset
     *
     * @return the options
     */
    public ReadOptions withCharset(Charset newCharset) {
        return new ReadOptions(fileName, newCharset, sourceLevel);
    }
}
