/*
 *
 * Copyright © 2027 Eduardo Vindas.
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 */
package com.aeongames.stegsolveplus.ui.datatransfer;

import java.io.IOException;
import java.io.Reader;
import java.util.regex.Pattern;

/**
 * The text of a drop or of the clipboard, with a limit for its length. It does
 * not change after it is created, so another thread can search it.
 */
final class LimitedText {

    /**
     * The maximum number of characters to search.
     */
    static final int MAX_LENGTH = 1_000_000;
    /**
     * How far back to look for the end of a line or of a word, when the text is
     * cut. A path of Windows cannot be longer than this.
     */
    private static final int MAX_WORD = 0x7FFF;
    /**
     * What a text must have to be worth a search: a link, the image of a web
     * page, or a path.
     */
    private static final Pattern SIGNS = Pattern.compile("(?i)(?:https?|ftp)://|file:|<img\\s|"
            + (ImageTransferProcessor.IS_WINDOWS ? "[a-z]:[\\\\/]|\\\\\\\\" : "(?m:^\"?/)"));

    /**
     * The text to search. It is complete only if it was not cut.
     */
    private final String text;
    private final boolean isCut;
    /**
     * The complete text if it starts like an image that is written as Base64,
     * or null.
     */
    private final String base64;
    private final boolean hasSigns;

    private LimitedText(String start, String base64, boolean isCut) {
        text = isCut ? removeLastWord(start) : start;
        this.base64 = base64;
        this.isCut = isCut;
        hasSigns = base64 != null || SIGNS.matcher(text).find();
    }

    /**
     * Reads a text that is already in the memory.
     *
     * @param text the complete text.
     * @return the text with its limit.
     */
    static LimitedText of(String text) {
        boolean isCut = text.length() > MAX_LENGTH;
        var start = isCut ? text.substring(0, MAX_LENGTH) : text;
        return new LimitedText(start, Base64Image.isStart(start) ? text : null, isCut);
    }

    /**
     * Reads only the start of a text. It reads the rest only if it is an image
     * that is written as Base64.
     *
     * @param reader the text. It is not closed.
     * @return the text with its limit.
     * @throws IOException if the text cannot be read.
     */
    static LimitedText of(Reader reader) throws IOException {
        var content = new StringBuilder();
        var buffer = new char[8192];
        boolean isImage = false;
        for (int count; (count = reader.read(buffer)) >= 0;) {
            content.append(buffer, 0, count);
            if (!isImage && content.length() > MAX_LENGTH) {
                isImage = Base64Image.isStart(content.substring(0, MAX_LENGTH));
                if (!isImage) {
                    break;
                }
            }
        }
        return of(content.toString());
    }

    /**
     * The last word of a cut text is not complete, and the start of a link is a
     * different link. So it removes the last line, or the last word if the line
     * is very long.
     */
    private static String removeLastWord(String text) {
        int first = Math.max(0, text.length() - MAX_WORD);
        int end = Math.max(text.lastIndexOf('\n'), text.lastIndexOf('\r'));
        if (end < first) {
            end = text.length() - 1;
            while (end >= first && !Character.isWhitespace(text.charAt(end))) {
                end--;
            }
        }
        return end < first ? text : text.substring(0, end);
    }

    /**
     * Returns the text to search.
     *
     * @return the text, or only its start if it is longer than {@link
     * #MAX_LENGTH}.
     */
    String getText() {
        return text;
    }

    /**
     * Tells if {@link #getText()} is not complete.
     *
     * @return true if the limit left something out.
     */
    boolean isCut() {
        return isCut;
    }

    /**
     * Returns the complete text of a possible image.
     *
     * @return the text, without a limit, or null if it does not start like an
     * image that is written as Base64.
     */
    String getBase64() {
        return base64;
    }

    /**
     * The fast check. A sign does not mean that there is an image, for example
     * the file of a path may not exist.
     *
     * @return false if it is not possible to find anything in this text.
     */
    boolean hasSigns() {
        return hasSigns;
    }
}
