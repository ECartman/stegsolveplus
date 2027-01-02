/*
 *
 * Copyright © 2026-2027 Eduardo Vindas.
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 */
package com.aeongames.stegsolveplus.StegnoTools;

import com.aeongames.edi.utils.pojo.PropertyPojo;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Checks what the text boxes receive.
 */
class FileTextTest {

    @TempDir
    Path folder;

    private String readText(String bytes) throws IOException {
        var file = Files.write(folder.resolve("data.bin"), bytes.getBytes(StandardCharsets.ISO_8859_1));
        var received = new StringBuilder();
        PropertyPojo<String> text = PropertyPojo.newStringPojo();
        text.addPropertyListener((source, value) -> received.append(value));
        var reporter = new WrappedImage.ImageReporter();
        reporter.setStatusText(PropertyPojo.newStringPojo());
        reporter.setImageBinaryTextSingleByte(text);
        reporter.setImageBinaryTextWide(PropertyPojo.newStringPojo());
        new WrappedImage(file).loadImageText(reporter);
        return received.toString();
    }

    @Test
    void eachTextHasItsOwnLine() throws IOException {
        assertEquals("abc\nsame\nsame\nname\tvalue\n", readText("abc\0same\0same\0\u00FFname\tvalue"));
    }

    @Test
    void noTextIsLostInALargeFile() throws IOException {
        var data = new StringBuilder();
        var expected = new StringBuilder();
        for (int i = 0; i < 20_000; i++) {
            data.append(String.format("t%05d\0\0", i));
            expected.append(String.format("t%05d\n", i));
        }
        assertEquals(expected.toString(), readText(data.toString()));
    }
}
