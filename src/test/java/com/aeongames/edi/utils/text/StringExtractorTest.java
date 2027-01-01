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
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Checks that the texts found are the texts that the data contains.
 */
class StringExtractorTest {

    private static List<String> extract(Charset charset, byte[] data) throws IOException {
        var found = new ArrayList<String>();
        new StringExtractor(charset, 3, true).readFromBuffer(new BufferedInputStream(new ByteArrayInputStream(data)), found::add);
        return found;
    }

    /**
     * Each character of the text is written as one byte.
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
        assertEquals(List.of("abc", "def"), extract(StandardCharsets.UTF_16, "abc\0\u0102def".getBytes(StandardCharsets.UTF_16BE)));
    }

    /**
     * The file is read in blocks of 4096 bytes.
     */
    @Test
    void textsAreNotCutWhereABlockEnds() throws IOException {
        for (int before = 4096 - 17; before <= 4097; before++) {
            var data = "\0".repeat(before) + "secret-password\0";
            assertEquals(List.of("secret-password"), extract(data), "text at byte " + before);
        }
    }

    @Test
    void longTextsStayInOnePiece() throws IOException {
        var text = "0123456789".repeat(2_000);
        assertEquals(List.of(text, "end"), extract(text + "\0end"));
    }

    @Test
    void textsAreNotJoinedWhereABlockEnds() throws IOException {
        var first = "a".repeat(4096);
        assertEquals(List.of(first, "def"), extract(first + "\0def"));
        assertEquals(List.of("a".repeat(4095), "def"), extract("a".repeat(4095) + "\0def"));
    }

    @Test
    void wideTextsAreNotCut() throws IOException {
        var text = "\0".repeat(2_040) + "secret-password";
        assertEquals(List.of("secret-password"), extract(StandardCharsets.UTF_16, text.getBytes(StandardCharsets.UTF_16BE)));
    }

    @Test
    void charactersOfSeveralBytesAreNotCut() throws IOException {
        var text = "a".repeat(4_095) + "\u00F1and\u00FA";
        var found = new ArrayList<String>();
        new StringExtractor(StandardCharsets.UTF_8, 3, false)
                .readFromBuffer(new BufferedInputStream(new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8))), found::add);
        assertEquals(List.of(text), found);
    }

    /**
     * A connection can return less data than requested.
     */
    @Test
    void smallReadsDoNotCutTheText() throws IOException {
        var data = "secret-password\0next".getBytes(StandardCharsets.UTF_16BE);
        var slow = new BufferedInputStream(new ByteArrayInputStream(data)) {
            @Override
            public synchronized int read(byte[] buffer, int offset, int length) throws IOException {
                return super.read(buffer, offset, Math.min(length, 3));
            }
        };
        var found = new ArrayList<String>();
        new StringExtractor(StandardCharsets.UTF_16, 3, true).readFromBuffer(slow, found::add);
        assertEquals(List.of("secret-password", "next"), found);
    }

    /**
     * Wide text can use two byte orders and can start at any position.
     */
    @Test
    void wideTextsAreFoundInBothByteOrders() throws IOException {
        for (var order : List.of(StandardCharsets.UTF_16LE, StandardCharsets.UTF_16BE)) {
            for (int before = 0; before < 4; before++) {
                var data = new ByteArrayOutputStream();
                data.writeBytes("\u0001".repeat(before).getBytes(StandardCharsets.ISO_8859_1));
                data.writeBytes("hidden\0two words\0".getBytes(order));
                assertEquals(List.of("hidden", "two words"), extract(StandardCharsets.UTF_16, data.toByteArray()),
                        order + " after " + before + " bytes");
            }
        }
    }

    @Test
    void wideLinesAndTabsWorkAsInNormalText() throws IOException {
        for (var order : List.of(StandardCharsets.UTF_16LE, StandardCharsets.UTF_16BE)) {
            assertEquals(List.of("one", "two", "name\tvalue"),
                    extract(StandardCharsets.UTF_16, "one\r\ntwo\nname\tvalue".getBytes(order)), order.name());
        }
    }

    @Test
    void wideTextsAreNotCutInBothByteOrders() throws IOException {
        for (var order : List.of(StandardCharsets.UTF_16LE, StandardCharsets.UTF_16BE)) {
            for (int before = 4_060; before <= 4_097; before++) {
                var data = new ByteArrayOutputStream();
                data.writeBytes(new byte[before]);
                data.writeBytes("secret-password\0".getBytes(order));
                assertEquals(List.of("secret-password"), extract(StandardCharsets.UTF_16, data.toByteArray()),
                        order + " at byte " + before);
            }
        }
    }

    @Test
    void normalTextIsNotWideText() throws IOException {
        assertEquals(List.of(), extract(StandardCharsets.UTF_16, "normal text\0ab\0c\0\0 a\0b".getBytes(StandardCharsets.ISO_8859_1)));
    }
}
