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

import java.io.Reader;
import java.io.StringReader;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Checks the limit of a text, and its fast check.
 */
class LimitedTextTest {

    @ParameterizedTest
    @ValueSource(strings = {"see https://a.com", "HTTP://a.com", "ftp://a.com/x", "file:///x.png", "<IMG src=x>", "data:image/png;base64,AAAA"})
    void aTextWithASign(String text) {
        assertTrue(LimitedText.of(text).hasSigns());
    }

    @Test
    @EnabledOnOs(OS.WINDOWS)
    void thePathsOfWindows() {
        for (var path : new String[]{"C:\\x.png", "see d:/x.png", "\\\\server\\x.png", "\\\\?\\C:\\x.png"}) {
            assertTrue(LimitedText.of(path).hasSigns(), path);
        }
    }

    @Test
    @EnabledOnOs(OS.LINUX)
    void thePathsOfLinux() {
        assertTrue(LimitedText.of("hello\n/home/x.png").hasSigns());
        assertTrue(LimitedText.of("\"/home/x.png\"").hasSigns());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "Hello, how are you?", "12:30", "a/b", "www.a.com", "https", "<p>x</p>",
        "QUJDREVGR0hJSktMTU5PUFFSU1RVVldYWVphYmNkZWZnaGlqa2xtbm9w"})
    void aTextWithoutSigns(String text) {
        assertFalse(LimitedText.of(text).hasSigns());
    }

    @Test
    void theExactLimitIsNotCut() throws Exception {
        var text = "a".repeat(LimitedText.MAX_LENGTH);
        for (var limited : new LimitedText[]{LimitedText.of(text), LimitedText.of(new StringReader(text))}) {
            assertFalse(limited.isCut());
            assertEquals(text, limited.getText());
        }
        for (var limited : new LimitedText[]{LimitedText.of(text + "b"), LimitedText.of(new StringReader(text + "b"))}) {
            assertTrue(limited.isCut());
            assertEquals(text, limited.getText());
        }
    }

    @Test
    void aCutTextDoesNotHaveHalfOfALink() {
        var start = "a".repeat(LimitedText.MAX_LENGTH - 10);
        assertEquals(start, LimitedText.of(start + "\nhttps://a.com/my photo.png").getText());
        assertEquals(start, LimitedText.of(start + " https://a.com/x.png").getText());
    }

    @Test
    void onlyTheStartIsRead() throws Exception {
        var total = new AtomicLong();
        var endless = new Reader() {
            @Override
            public int read(char[] buffer, int start, int length) {
                java.util.Arrays.fill(buffer, start, start + length, 'a');
                total.addAndGet(length);
                return length;
            }

            @Override
            public void close() {
            }
        };
        assertTrue(LimitedText.of(endless).isCut());
        assertTrue(total.get() < LimitedText.MAX_LENGTH + 10_000, total::toString);
    }

    @Test
    void anImageIsReadCompletely() throws Exception {
        var text = "data:image/png;base64," + "A".repeat(2 * LimitedText.MAX_LENGTH);
        assertEquals(text, LimitedText.of(new StringReader(text)).getBase64());
        assertNull(LimitedText.of("hello").getBase64());
    }
}
