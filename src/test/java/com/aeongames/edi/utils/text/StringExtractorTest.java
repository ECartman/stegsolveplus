/*
 *
 * Copyright © 2026 Eduardo Vindas.
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 */
package com.aeongames.edi.utils.text;

import java.io.BufferedInputStream;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * checks that the texts found are the texts that the data contains.
 */
class StringExtractorTest {

    private static List<String> extract(Charset charset, byte[] data) throws IOException {
        var found = new ArrayList<String>();
        new StringExtractor(charset, 3, true).readFromBuffer(new BufferedInputStream(new ByteArrayInputStream(data)), found::add);
        return found;
    }

    /**
     * each character of the text is written as one byte.
     */
    private static List<String> extract(String bytes) throws IOException {
        return extract(StandardCharsets.UTF_8, bytes.getBytes(StandardCharsets.ISO_8859_1));
    }

    @Test
    void unprintableBytesEndTheText() throws IOException {
        assertEquals(List.of("abc", "def"), extract("abc\0\u0001def\0x\0"));
    }

    @Test
    void invalidBytesEndTheText() throws IOException {
        assertEquals(List.of("abc", "def"), extract("abc\u00FFdef"));
        assertEquals(List.of("abc", "def"), extract("abc\u00C3def"));
    }

    @Test
    void charactersThatAreNotLatinEndTheText() throws IOException {
        assertEquals(List.of("abc", "def"), extract(StandardCharsets.UTF_8, "abc\u00F1def".getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    void tabsStayInTheText() throws IOException {
        assertEquals(List.of("name\tvalue"), extract("\0name\tvalue\0"));
    }

    @Test
    void linesAreSeparateTexts() throws IOException {
        assertEquals(List.of("one", "two", "three", "four"), extract("one\ntwo\r\nthree\rfour"));
    }

    @Test
    void shortPiecesAreNotJoined() throws IOException {
        assertEquals(List.of(), extract("ab\0cd\0 e \0   \0"));
    }

    @Test
    void equalTextsAreReportedEachTime() throws IOException {
        assertEquals(List.of("same", "same"), extract("same\0same\0"));
    }

    @Test
    void wideTextsAreSeparated() throws IOException {
        assertEquals(List.of("abc", "def"), extract(StandardCharsets.UTF_16, "abc\0\u4E2Ddef".getBytes(StandardCharsets.UTF_16BE)));
    }
}
