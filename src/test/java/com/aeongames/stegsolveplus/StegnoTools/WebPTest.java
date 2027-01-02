/*
 *
 * Copyright © 2027 Eduardo Vindas.
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 */
package com.aeongames.stegsolveplus.StegnoTools;

import java.awt.color.ColorSpace;
import java.awt.color.ICC_Profile;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Java cannot write WebP, so the images were created with ffmpeg. The ones
 * without loss have the colors of {@link #color(int, int)}.
 */
class WebPTest {

    private static final int WIDTH = 40;
    private static final int HEIGHT = 30;
    private static final int HEADER = 12;
    @TempDir
    private Path folder;

    private static byte[] resource(String name) throws IOException {
        try (var stream = WebPTest.class.getResourceAsStream(name)) {
            return stream.readAllBytes();
        }
    }

    private static int color(int x, int y) {
        return ((x * 31 + y * 17) & 255) << 16 | ((x * 7 ^ y * 13) & 255) << 8 | ((x * y + 5) & 255);
    }

    private BufferedImage load(byte[] data, List<String> texts) throws IOException {
        var image = new WrappedImage(Files.write(folder.resolve("image.webp"), data));
        image.loadImage(texts::add);
        return image.getImageCopy();
    }

    private BufferedImage loadWithoutWarnings(byte[] data) throws IOException {
        var texts = new ArrayList<String>();
        var image = load(data, texts);
        assertFalse(texts.getLast().startsWith("Warning"), texts::toString);
        assertEquals(WIDTH, image.getWidth());
        assertEquals(HEIGHT, image.getHeight());
        return image;
    }

    private static void assertColors(BufferedImage image, boolean transparent) {
        for (int y = 0; y < HEIGHT; y++) {
            for (int x = 0; x < WIDTH; x++) {
                int expected = (transparent ? 1 + x * 6 : 255) << 24 | color(x, y);
                assertEquals(Integer.toHexString(expected), Integer.toHexString(image.getRGB(x, y)), x + "," + y);
            }
        }
    }

    private static void addPart(ByteArrayOutputStream target, String name, byte[] data) {
        target.writeBytes(name.getBytes(StandardCharsets.US_ASCII));
        target.writeBytes(number(data.length));
        target.writeBytes(data);
        if (data.length % 2 == 1) {
            target.write(0);
        }
    }

    private static byte[] number(int value) {
        return ByteBuffer.allocate(Integer.BYTES).order(ByteOrder.LITTLE_ENDIAN).putInt(value).array();
    }

    private static byte[] addColorProfile(byte[] webp, boolean transparent) {
        byte[] header = new byte[10];
        header[0] = (byte) (transparent ? 0x30 : 0x20);
        header[4] = WIDTH - 1;
        header[7] = HEIGHT - 1;
        var parts = new ByteArrayOutputStream();
        parts.writeBytes("WEBP".getBytes(StandardCharsets.US_ASCII));
        addPart(parts, "VP8X", header);
        addPart(parts, "ICCP", ICC_Profile.getInstance(ColorSpace.CS_LINEAR_RGB).getData());
        parts.writeBytes(Arrays.copyOfRange(webp, HEADER, webp.length));
        var result = new ByteArrayOutputStream();
        result.writeBytes("RIFF".getBytes(StandardCharsets.US_ASCII));
        result.writeBytes(number(parts.size()));
        result.writeBytes(parts.toByteArray());
        return result.toByteArray();
    }

    @Test
    void theColorsAreExact() throws IOException {
        assertColors(loadWithoutWarnings(resource("colors.webp")), false);
        assertColors(loadWithoutWarnings(resource("transparency.webp")), true);
    }

    @Test
    void aColorProfileDoesNotChangeTheColors() throws IOException {
        var image = loadWithoutWarnings(addColorProfile(resource("colors.webp"), false));
        assertColors(image, false);
        assertEquals(BufferedImage.TYPE_3BYTE_BGR, image.getType());
        assertColors(loadWithoutWarnings(addColorProfile(resource("transparency.webp"), true)), true);
    }

    @Test
    void anImageWithLoss() throws IOException {
        var image = loadWithoutWarnings(resource("lossy.webp"));
        assertTrue((image.getRGB(5, 15) >> 16 & 255) > 150, "the left side is red");
        assertTrue((image.getRGB(35, 15) & 255) > 150, "the right side is blue");
    }

    @Test
    void theFirstPictureOfAnAnimation() throws IOException {
        var image = loadWithoutWarnings(resource("animation.webp"));
        assertTrue((image.getRGB(5, 15) >> 16 & 255) > 150, "the left side is red");
    }

    @Test
    @Timeout(20)
    void aFileThatIsNotCompleteHasAWarningOrAnError() throws IOException {
        int opened = 0;
        for (var name : List.of("colors.webp", "transparency.webp", "lossy.webp")) {
            byte[] data = resource(name);
            for (int length = 50; length < data.length - 1; length += 7) {
                var texts = new ArrayList<String>();
                try {
                    load(Arrays.copyOf(data, length), texts);
                    opened++;
                    assertTrue(texts.getLast().startsWith("Warning"), name + " " + length + texts);
                } catch (IOException expected) {
                    assertEquals("The end of the WebP file is missing, so it cannot be shown", expected.getMessage());
                }
            }
        }
        assertTrue(opened > 0);
    }

    @Test
    void dataAfterTheEndIsNotAProblem() throws IOException {
        byte[] data = resource("colors.webp");
        assertColors(loadWithoutWarnings(Arrays.copyOf(data, data.length + 100)), false);
    }
}
