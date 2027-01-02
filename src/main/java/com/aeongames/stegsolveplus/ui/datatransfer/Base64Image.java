/*
 *
 * Copyright © 2026-2027 Eduardo Vindas.
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 */
package com.aeongames.stegsolveplus.ui.datatransfer;

import com.drew.imaging.FileType;
import com.drew.imaging.FileTypeDetector;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Base64;
import java.util.regex.Pattern;

/**
 * Reads an image that is written as text, for example
 * data:image/png;base64,iVBORw0...
 */
final class Base64Image {

    private static final Pattern HEADER = Pattern.compile("(?i)data:image/[^,]{1,200};base64\\s*,");
    /**
     * A normal word can also be valid Base64. An image is always longer.
     */
    private static final int MIN_LENGTH = 40;
    private static final Pattern START = Pattern.compile("[A-Za-z0-9+/\\r\\n]{" + MIN_LENGTH + "}");

    /**
     * The characters that can be between the data.
     */
    private static final String SPACES = " \t\n\u000B\f\r";
    private static final String LINE_BREAKS = "\r\n";

    /**
     * How many characters are enough to know the type of the file.
     */
    private static final int START_LENGTH = 4096;

    private Base64Image() {
    }

    /**
     * Checks only the start of a text, so it is fast. The rest can still be
     * wrong, and then {@link #decode} returns null.
     *
     * @param text the text, or only its first part.
     * @return true if it starts like an image that is written as Base64.
     */
    static boolean isStart(String text) {
        text = text.strip();
        if (HEADER.matcher(text).lookingAt()) {
            return true;
        }
        if (!START.matcher(text).lookingAt()) {
            return false;
        }
        var start = new StringBuilder(START_LENGTH);
        for (int index = 0; index < text.length() && start.length() < START_LENGTH; index++) {
            if (!isIgnored(text.charAt(index), LINE_BREAKS)) {
                start.append(text.charAt(index));
            }
        }
        //Each group of 4 characters can be read without the next one.
        start.setLength(start.length() / 4 * 4);
        var data = decodeBytes(start.toString(), 0, LINE_BREAKS);
        return data != null && isKnownFile(data);
    }

    /**
     * The bytes are not changed, so the metadata and the text of the file stay.
     *
     * @param text the text to read, with or without the header.
     * @return the bytes of the image file, or null if the text is not an image.
     */
    static byte[] decode(String text) {
        text = text.strip();
        var header = HEADER.matcher(text);
        if (header.lookingAt()) {
            return decodeBytes(text, header.end(), SPACES);
        }
        if (!START.matcher(text).lookingAt()) {
            return null;
        }
        var data = decodeBytes(text, 0, LINE_BREAKS);
        return data != null && isKnownFile(data) ? data : null;
    }

    /**
     * Decodes the text. The data can be large, so it makes only one copy of it.
     *
     * @param text the text to decode.
     * @param start the position of the first character of the data.
     * @param ignored the characters to skip.
     * @return the bytes, or null if the text is not valid or it is empty.
     */
    private static byte[] decodeBytes(String text, int start, String ignored) {
        int length = 0;
        for (int index = start; index < text.length(); index++) {
            if (!isIgnored(text.charAt(index), ignored)) {
                length++;
            }
        }
        var encoded = new byte[length];
        int position = 0;
        for (int index = start; index < text.length(); index++) {
            char letter = text.charAt(index);
            if (!isIgnored(letter, ignored)) {
                //The decoder rejects the '?'.
                encoded[position++] = (byte) (letter < 128 ? letter : '?');
            }
        }
        try {
            var data = Base64.getDecoder().decode(encoded);
            return data.length == 0 ? null : data;
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private static boolean isIgnored(char letter, String ignored) {
        //The first check is only for speed. The ignored characters are never after the space.
        return letter <= ' ' && ignored.indexOf(letter) >= 0;
    }

    private static boolean isKnownFile(byte[] data) {
        try {
            return FileTypeDetector.detectFileType(new ByteArrayInputStream(data)) != FileType.Unknown;
        } catch (IOException ex) {
            return false;
        }
    }
}
