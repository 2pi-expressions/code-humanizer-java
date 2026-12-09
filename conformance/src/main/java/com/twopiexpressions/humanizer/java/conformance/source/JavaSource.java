// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.conformance.source;

import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;

/**
 * A source file's text without its UTF-8 byte order mark, and whether it had one.
 *
 * @param bom whether the bytes started with a byte order mark
 * @param text the decoded text after the byte order mark
 */
public record JavaSource(boolean bom, String text) {

    /**
     * The UTF-8 byte order mark.
     */
    private static final byte[] BOM = { (byte) 0xEF, (byte) 0xBB, (byte) 0xBF };

    /**
     * Decodes UTF-8 bytes. Malformed input is replaced; check {@link #isValidUtf8} first where it matters.
     *
     * @param bytes the file's bytes
     */
    public static JavaSource decode(byte[] bytes) {
        boolean bom = hasBom(bytes);
        int offset = bom ? BOM.length : 0;
        return new JavaSource(bom, new String(bytes, offset, bytes.length - offset, StandardCharsets.UTF_8));
    }

    /**
     * Encodes the text as UTF-8, with the byte order mark if this source had one.
     */
    public byte[] encode() {
        byte[] body = text.getBytes(StandardCharsets.UTF_8);

        if (!bom) {
            return body;
        }
        byte[] bytes = new byte[BOM.length + body.length];
        System.arraycopy(BOM, 0, bytes, 0, BOM.length);
        System.arraycopy(body, 0, bytes, BOM.length, body.length);
        return bytes;
    }

    /**
     * The same source with other text.
     *
     * @param newText the new text
     */
    public JavaSource withText(String newText) {
        return new JavaSource(bom, newText);
    }

    /**
     * Whether bytes start with a UTF-8 byte order mark.
     *
     * @param bytes the file's bytes
     */
    public static boolean hasBom(byte[] bytes) {
        return bytes.length >= BOM.length && bytes[0] == BOM[0] && bytes[1] == BOM[1] && bytes[2] == BOM[2];
    }

    /**
     * Whether bytes are well-formed UTF-8.
     *
     * @param bytes the file's bytes
     */
    public static boolean isValidUtf8(byte[] bytes) {
        try {
            StandardCharsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
            .decode(ByteBuffer.wrap(bytes));

            return true;
        } catch (CharacterCodingException e) {
            return false;
        }
    }
}
