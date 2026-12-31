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
 * this class defines a Helper class that can be used to process Bytes or raw
 * data and process it into string. the fact that the data might or might not be
 * string is not important as it is intended to look for Strings on raw bytes.
 *
 * @author Eduardo Vindas Cordoba
 */
public class StringExtractor {

    /**
     * Reference to UTF Character set. {@link StandardCharsets#UTF_8}
     */
    public static final Charset UTF_8 = StandardCharsets.UTF_8;
    /**
     * Reference to UTF Character set. {@link StandardCharsets#UTF_16}
     */
    public static final Charset UTF_16 = StandardCharsets.UTF_16;
    /**
     * Reference to UTF Character set. {@link StandardCharsets#UTF_16BE}
     */
    public static final Charset UTF_16BE = StandardCharsets.UTF_16BE;
    /**
     * Reference to UTF Character set. {@link StandardCharsets#UTF_16LE}
     */
    public static final Charset UTF_16LE = StandardCharsets.UTF_16LE;
    /**
     * ASCII_PLUS is a character set that is compatible with ASCII and can be
     * used to encode ASCII And a selected set of characters more Reference to
     * UTF Character set. {@link StandardCharsets#ISO_8859_1}
     */
    public static final Charset ASCII_PLUS = StandardCharsets.ISO_8859_1;
    /**
     * Reference to UTF Character set. {@link StandardCharsets#US_ASCII}
     */
    public static final Charset ASCII = StandardCharsets.US_ASCII;
    /**
     * the default min length for strings.
     */
    public static final int DEF_MINLEN = 3;
    /**
     * this instance minimal length for a string
     */
    private final int MinLen;
    /**
     * this instance character set to use to look and convert raw data into
     * strings
     */
    private final Charset charset;
    /**
     * consider only Latin characters?
     */
    private boolean onlyLatinChars = false;
    /**
     * first character valid printable ASCII character
     */
    public static final int FIRST_LATIN_CHAR = 32;//0x20
    /**
     * last printable Character that is valid on the ASCII Table
     */
    public static final int LAST_LATIN_CHAR = 0x7e;

    /**
     * takes the place of the bytes that are not valid for the character set.
     */
    private static final String INVALID_DATA = "\uFFFD";
    /**
     * the amount of bytes to read each time.
     */
    private static final int BLOCK_SIZE = 4096;

    /**
     * creates a new instance of StringExtractor that will use the defined
     * character set and look for string that at least contains a certain amount
     * of characters.
     *
     * @param charSet the characters set to decode raw bytes into characters
     * @param minlen the minimal acceptable size for a string.
     */
    public StringExtractor(Charset charSet, int minlen, boolean onlyLatinChars) {
        charset = Objects.requireNonNullElse(charSet, StandardCharsets.UTF_8);
        MinLen = minlen;
        this.onlyLatinChars = onlyLatinChars;
    }

    /**
     * creates a new instance of StringExtractor that will use the defined
     * character set and look for string that at least contains
     * {@code DEF_MINLEN} of characters.
     *
     * @param charSet the characters set to decode raw bytes into characters
     */
    public StringExtractor(Charset charSet) {
        this(charSet, DEF_MINLEN, false);
    }

    /**
     * creates a new instance of StringExtractor that will use {@code UTF-8} and
     * look for string that at least contains {@code DEF_MINLEN} of characters.
     *
     * @param charSet the characters set to decode raw bytes into characters
     */
    public StringExtractor() {
        this(StandardCharsets.UTF_8);
    }

    /**
     * checks whenever or not the character provided is "printable" meaning that
     * is not a ISO Control Character (excluding new line and tab)
     *
     * @param ch the character to check
     * @param onlyLatin consider any character that is not within
     * {@code FIRST_LATIN_CHAR} and {@code LAST_LATIN_CHAR}
     * @return true if the character can be printed or is on the range. false
     * otherwise.
     */
    private static boolean isPrintable(char ch, boolean onlyLatin) {
        if (onlyLatin) {
            return (ch >= FIRST_LATIN_CHAR && ch <= LAST_LATIN_CHAR) || ch == '\n' || ch == '\r' || ch == '\t';
        }
        return !(Character.isISOControl(ch) && ch != '\n' && ch != '\r' && ch != '\t');
    }

    /**
     * looks for texts on the data and reports each one without its line end. a
     * text ends at a line end or at any data that is not printable.<br>
     * {@link StandardCharsets#UTF_16} does not tell the byte order. so for Latin
     * characters we look for both orders, at any position.
     *
     * @param bis the data to read, up to its end.
     * @param ReporterFunction receives each text.
     * @throws IOException if the data cannot be read.
     */
    public void readFromBuffer(BufferedInputStream bis, Consumer<String> ReporterFunction) throws IOException {
        if (onlyLatinChars && UTF_16.equals(charset)) {
            readWideText(bis, ReporterFunction);
            return;
        }
        //the decoder, the bytes and the text are kept between reads. as a text or
        //a character can start on one block and end on the next one.
        var decoder = charset.newDecoder()
                //invalid bytes are replaced and not ignored. as they need to end the text.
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
            decode(decoder, bytes, characters, false, text, ReporterFunction);
            bytes.compact();
        }
        bytes.flip();
        decode(decoder, bytes, characters, true, text, ReporterFunction);
        reportText(text, ReporterFunction);
    }

    private void decode(CharsetDecoder decoder, ByteBuffer bytes, CharBuffer characters, boolean isEnd, StringBuilder text, Consumer<String> ReporterFunction) {
        CoderResult result;
        do {
            result = decoder.decode(bytes, characters, isEnd);
            characters.flip();
            while (characters.hasRemaining()) {
                char c = characters.get();
                if (isPrintable(c, onlyLatinChars) && c != '\n' && c != '\r' && c != INVALID_DATA.charAt(0)) {
                    text.append(c);
                } else {
                    reportText(text, ReporterFunction);
                }
            }
            characters.clear();
        } while (result.isOverflow());
    }

    /**
     * on both byte orders a wide Latin text is a printable byte, a zero, a
     * printable byte, a zero and so on. we look for that. reading the data once
     * for each order would report the same text twice.
     */
    private void readWideText(BufferedInputStream bis, Consumer<String> ReporterFunction) throws IOException {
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
                    reportWideText(text, zeroBeforeText || previous == 0, ReporterFunction);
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
        reportWideText(text, zeroBeforeText || previous == 0, ReporterFunction);
    }

    /**
     * @param isComplete false if there is no zero before nor after the text.
     * then one of the characters at the ends is not part of it and does not
     * count for the minimal length.
     */
    private void reportWideText(StringBuilder text, boolean isComplete, Consumer<String> ReporterFunction) {
        if (!isComplete && text.length() <= MinLen) {
            text.setLength(0);
        }
        reportText(text, ReporterFunction);
    }

    /**
     * reports the text if it is long enough and clears the builder.
     */
    private void reportText(StringBuilder builder, Consumer<String> ReporterFunction) {
        var text = builder.toString();
        builder.setLength(0);
        if (text.strip().length() >= MinLen) {
            ReporterFunction.accept(text);
        }
    }
}
