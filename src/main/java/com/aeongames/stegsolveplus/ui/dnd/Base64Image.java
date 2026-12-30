/*
 *
 * Copyright © 2026 Eduardo Vindas.
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 */
package com.aeongames.stegsolveplus.ui.dnd;

import com.drew.imaging.FileType;
import com.drew.imaging.FileTypeDetector;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Base64;
import java.util.regex.Pattern;

/**
 * reads an image that is written as text, for example
 * data:image/png;base64,iVBORw0...
 */
final class Base64Image {

    private static final Pattern HEADER = Pattern.compile("(?i)data:image/[^,]{1,200};base64\\s*");
    /**
     * a normal word can also be valid Base64. an image is always longer.
     */
    private static final int MIN_LENGTH = 40;
    private static final Pattern START = Pattern.compile("[A-Za-z0-9+/\\r\\n]{" + MIN_LENGTH + "}");

    private Base64Image() {
    }

    /**
     * the bytes are not changed, so the metadata and the text of the file stay.
     *
     * @param text the text to read, with or without the header.
     * @return the bytes of the image file, or null if the text is not an image.
     */
    static byte[] decode(String text) {
        text = text.strip();
        int comma = text.indexOf(',');
        if (comma > 0 && HEADER.matcher(text).region(0, comma).matches()) {
            return decodeBytes(text.substring(comma + 1).replaceAll("\\s+", ""));
        }
        if (!START.matcher(text).lookingAt()) {
            return null;
        }
        var data = decodeBytes(text.replaceAll("[\\r\\n]+", ""));
        return data != null && isKnownFile(data) ? data : null;
    }

    private static byte[] decodeBytes(String text) {
        try {
            var data = Base64.getDecoder().decode(text);
            return data.length == 0 ? null : data;
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private static boolean isKnownFile(byte[] data) {
        try {
            return FileTypeDetector.detectFileType(new ByteArrayInputStream(data)) != FileType.Unknown;
        } catch (IOException ex) {
            return false;
        }
    }
}
