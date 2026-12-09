// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.syntax;

import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Objects;

/**
 * A file's text, decoded strictly, with what is needed to encode it again.
 *
 * @param text the decoded text, without a byte order mark
 * @param bom whether the bytes began with a UTF-8 byte order mark
 * @param charset the charset of the bytes
 */
public record SourceText(String text, boolean bom, Charset charset) {

    /**
     * The UTF-8 byte order mark, kept when present so that a file is written back byte for byte.
     */
    private static final byte[] UTF8_BOM = { (byte) 0xEF, (byte) 0xBB, (byte) 0xBF };

    /**
     * Checks the components.
     */
    public SourceText {
        Objects.requireNonNull(text, "text");
        Objects.requireNonNull(charset, "charset");
    }

    /**
     * Decodes bytes. A UTF-8 byte order mark is kept outside the text.
     *
     * @param bytes the file's bytes
     * @param charset the file's charset
     *
     * @return the decoded text
     *
     * @throws CharacterCodingException when the bytes are not valid in the charset, or would not be restored exactly
     */
    public static SourceText decode(byte[] bytes, Charset charset) throws CharacterCodingException {
        boolean bom = charset.equals(StandardCharsets.UTF_8) && startsWithBom(bytes);
        int offset = bom ? UTF8_BOM.length : 0;
        String text = (
            charset.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
            .decode(ByteBuffer.wrap(bytes, offset, bytes.length - offset))
            .toString()
        );
        SourceText source = new SourceText(text, bom, charset);

        if (!Arrays.equals(source.encode(text), bytes)) {
            throw new CharacterCodingException();
        }
        return source;
    }

    /**
     * Encodes a text with this source's charset, after the byte order mark when this source had one.
     *
     * @param newText the text to encode
     *
     * @return the bytes
     *
     * @throws IllegalArgumentException when the charset cannot encode the text
     */
    public byte[] encode(String newText) {
        ByteBuffer encoded;

        try {
            encoded = (
                charset.newEncoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .encode(CharBuffer.wrap(newText))
            );
        } catch (CharacterCodingException e) {
            throw new IllegalArgumentException("The text cannot be encoded in " + charset.name(), e);
        }
        int prefix = bom ? UTF8_BOM.length : 0;
        byte[] result = new byte[prefix + encoded.remaining()];

        if (bom) {
            System.arraycopy(UTF8_BOM, 0, result, 0, prefix);
        }
        encoded.get(result, prefix, encoded.remaining());
        return result;
    }

    /**
     * Whether bytes begin with the UTF-8 byte order mark.
     *
     * @param bytes the bytes
     *
     * @return whether they do
     */
    private static boolean startsWithBom(byte[] bytes) {
        return bytes.length >= UTF8_BOM.length && bytes[0] == UTF8_BOM[0] && bytes[1] == UTF8_BOM[1] && bytes[
            2
        ] == UTF8_BOM[
            2
        ];
    }
}
