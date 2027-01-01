/* 
 *  Copyright © 2025,2026 Eduardo Vindas Cordoba.
 *  
 *  This Source Code Form is subject to the terms of the Mozilla Public
 *  License, v. 2.0. If a copy of the MPL was not distributed with this
 *  file, You can obtain one at https://mozilla.org/MPL/2.0/.
 * 
 */
package com.aeongames.edi.utils.text;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.Charset;
import java.nio.charset.CharsetDecoder;
import java.nio.charset.CoderResult;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * This class looks for texts inside bytes or raw data. It does not matter if
 * the data is a text or not, because the class is made to look for texts in raw
 * bytes.
 *
 * @author Eduardo Vindas Cordoba
 */
public class StringExtractor {

    /**
     * Reference to the UTF-8 character set. {@link StandardCharsets#UTF_8}
     */
    public static final Charset UTF_8 = StandardCharsets.UTF_8;
    /**
     * Reference to the UTF-16 character set. {@link StandardCharsets#UTF_16}
     */
    public static final Charset UTF_16 = StandardCharsets.UTF_16;
    /**
     * Reference to the UTF-16BE character set. {@link
     * StandardCharsets#UTF_16BE}
     */
    public static final Charset UTF_16BE = StandardCharsets.UTF_16BE;
    /**
     * Reference to the UTF-16LE character set. {@link
     * StandardCharsets#UTF_16LE}
     */
    public static final Charset UTF_16LE = StandardCharsets.UTF_16LE;
    /**
     * ASCII_PLUS is a character set that is compatible with ASCII. It can
     * encode ASCII and some more characters. {@link
     * StandardCharsets#ISO_8859_1}
     */
    public static final Charset ASCII_PLUS = StandardCharsets.ISO_8859_1;
    /**
     * Reference to the ASCII character set. {@link StandardCharsets#US_ASCII}
     */
    public static final Charset ASCII = StandardCharsets.US_ASCII;
    /**
     * The default minimum length of a text.
     */
    public static final int DEF_MINLEN = 3;
    /**
     * The minimum length of a text for this instance.
     */
    private final int minLength;
    /**
     * The character set that this instance uses to convert the raw data into
     * texts.
     */
    private final Charset charset;
    /**
     * Whether to accept only Latin characters.
     */
    private boolean onlyLatinChars = false;
    /**
     * The first printable ASCII character.
     */
    public static final int FIRST_LATIN_CHAR = 32;//0x20
    /**
     * The last printable character of the ASCII table.
     */
    public static final int LAST_LATIN_CHAR = 0x7e;

    /**
     * It takes the place of the bytes that are not valid for the character set.
     */
    private static final String INVALID_DATA = "\uFFFD";
    /**
     * The number of bytes to read each time.
     */
    private static final int BLOCK_SIZE = 4096;

    /**
     * Creates a new instance that uses the provided character set, and looks
     * for texts with at least the provided number of characters.
     *
     * @param charSet the character set to convert the raw bytes into characters
     * @param minimumLength the minimum length of a text.
     */
    public StringExtractor(Charset charSet, int minimumLength, boolean onlyLatinChars) {
        charset = Objects.requireNonNullElse(charSet, StandardCharsets.UTF_8);
        minLength = minimumLength;
        this.onlyLatinChars = onlyLatinChars;
    }

    /**
     * Creates a new instance that uses the provided character set, and looks
     * for texts with at least {@code DEF_MINLEN} characters.
     *
     * @param charSet the character set to convert the raw bytes into characters
     */
    public StringExtractor(Charset charSet) {
        this(charSet, DEF_MINLEN, false);
    }

    /**
     * Creates a new instance that uses {@code UTF-8}, and looks for texts with
     * at least {@code DEF_MINLEN} characters.
     */
    public StringExtractor() {
        this(StandardCharsets.UTF_8);
    }

    /**
     * Checks if the provided character is "printable", which means that it is
     * not an ISO control character (except the new line and the tab).
     *
     * @param ch the character to check
     * @param onlyLatin true to accept only the characters between {@code
     * FIRST_LATIN_CHAR} and {@code LAST_LATIN_CHAR}
     * @return true if the character can be printed and it is in the range,
     * false otherwise.
     */
    private static boolean isPrintable(char ch, boolean onlyLatin) {
        if (onlyLatin) {
            return (ch >= FIRST_LATIN_CHAR && ch <= LAST_LATIN_CHAR) || ch == '\n' || ch == '\r' || ch == '\t';
        }
        return !(Character.isISOControl(ch) && ch != '\n' && ch != '\r' && ch != '\t');
    }

    /**
     * Looks for texts in the data, and reports each one without its line end. A
     * text ends at a line end or at any data that is not printable.<br>
     * {@link StandardCharsets#UTF_16} does not tell the byte order. So for
     * Latin characters we look for both orders, at any position.
     *
     * @param bis the data to read, up to its end.
     * @param reporterFunction receives each text.
     * @throws IOException if the data cannot be read.
     */
    public void readFromBuffer(BufferedInputStream bis, Consumer<String> reporterFunction) throws IOException {
        if (onlyLatinChars && UTF_16.equals(charset)) {
            readWideText(bis, reporterFunction);
            return;
        }
        //The decoder, the bytes and the text are kept between reads, because a text or a character
        //can start in one block and end in the next one.
        var decoder = charset.newDecoder()
                //Invalid bytes are replaced and not ignored, because they must end the text.
                .onMalformedInput(CodingErrorAction.REPLACE)
                .onUnmappableCharacter(CodingErrorAction.REPLACE)
                .replaceWith(INVALID_DATA);
        var bytes = ByteBuffer.allocate(BLOCK_SIZE);
        var characters = CharBuffer.allocate(BLOCK_SIZE);
        var text = new StringBuilder();
        int bytesRead;
        while ((bytesRead = bis.read(bytes.array(), bytes.position(), bytes.remaining())) != -1) {
            bytes.position(bytes.position() + bytesRead);
            bytes.flip();
            decode(decoder, bytes, characters, false, text, reporterFunction);
            bytes.compact();
        }
        bytes.flip();
        decode(decoder, bytes, characters, true, text, reporterFunction);
        reportText(text, reporterFunction);
    }

    private void decode(CharsetDecoder decoder, ByteBuffer bytes, CharBuffer characters, boolean isEnd, StringBuilder text, Consumer<String> reporterFunction) {
        CoderResult result;
        do {
            result = decoder.decode(bytes, characters, isEnd);
            characters.flip();
            while (characters.hasRemaining()) {
                char c = characters.get();
                if (isPrintable(c, onlyLatinChars) && c != '\n' && c != '\r' && c != INVALID_DATA.charAt(0)) {
                    text.append(c);
                } else {
                    reportText(text, reporterFunction);
                }
            }
            characters.clear();
        } while (result.isOverflow());
    }

    /**
     * In both byte orders, a wide Latin text is a printable byte, a zero, a
     * printable byte, a zero and so on. We look for that. Reading the data once
     * for each order would report the same text twice.
     */
    private void readWideText(BufferedInputStream bis, Consumer<String> reporterFunction) throws IOException {
        var block = new byte[BLOCK_SIZE];
        var text = new StringBuilder();
        boolean zeroBeforeText = false;
        int previous = -1;
        int bytesRead;
        while ((bytesRead = bis.read(block)) != -1) {
            for (int i = 0; i < bytesRead; i++) {
                int current = block[i] & 0xFF;
                boolean isText = current != '\n' && current != '\r' && isPrintable((char) current, true);
                boolean continues = previous == 0 ? isText : current == 0;
                if (!continues) {
                    reportWideText(text, zeroBeforeText || previous == 0, reporterFunction);
                }
                if (isText) {
                    if (text.isEmpty()) {
                        zeroBeforeText = previous == 0;
                    }
                    text.append((char) current);
                }
                previous = current;
            }
        }
        reportWideText(text, zeroBeforeText || previous == 0, reporterFunction);
    }

    /**
     * @param isComplete false if there is no zero before or after the text.
     * Then one of the characters at the ends is not part of it, and does not
     * count for the minimum length.
     */
    private void reportWideText(StringBuilder text, boolean isComplete, Consumer<String> reporterFunction) {
        if (!isComplete && text.length() <= minLength) {
            text.setLength(0);
        }
        reportText(text, reporterFunction);
    }

    /**
     * Reports the text if it is long enough, and clears the builder.
     */
    private void reportText(StringBuilder builder, Consumer<String> reporterFunction) {
        var text = builder.toString();
        builder.setLength(0);
        if (text.strip().length() >= minLength) {
            reporterFunction.accept(text);
        }
    }
}
