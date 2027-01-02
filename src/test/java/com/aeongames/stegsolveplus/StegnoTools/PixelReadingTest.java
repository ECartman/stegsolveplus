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

import java.awt.Color;
import java.awt.Transparency;
import java.awt.color.ColorSpace;
import java.awt.image.BufferedImage;
import java.awt.image.ComponentColorModel;
import java.awt.image.DataBuffer;
import java.awt.image.IndexColorModel;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Random;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Checks that the values read from an image are the values stored in it.
 */
class PixelReadingTest {

    private static final int[] COLORS = {ImageColorUtilities.RED, ImageColorUtilities.GREEN, ImageColorUtilities.BLUE};

    @TempDir
    Path folder;

    /**
     * Writes the image to a file, and loads it as the program does.
     */
    private WrappedImage load(BufferedImage image, String format) throws IOException {
        var file = folder.resolve("image." + format);
        assertTrue(ImageIO.write(image, format, file.toFile()));
        var wrapped = new WrappedImage(file);
        wrapped.loadImage(null);
        return wrapped;
    }

    private static BufferedImage gray8() {
        var image = new BufferedImage(16, 16, BufferedImage.TYPE_BYTE_GRAY);
        for (int i = 0; i < 256; i++) {
            image.getRaster().setSample(i % 16, i / 16, 0, i);
        }
        return image;
    }

    private static BufferedImage gray16() {
        var image = new BufferedImage(256, 256, BufferedImage.TYPE_USHORT_GRAY);
        for (int i = 0; i < 65536; i++) {
            image.getRaster().setSample(i % 256, i / 256, 0, i);
        }
        return image;
    }

    private static BufferedImage random(BufferedImage image) {
        var random = new Random(7);
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                image.setRGB(x, y, random.nextInt());
            }
        }
        return image;
    }

    private static BufferedImage palette() {
        var random = new Random(3);
        byte[] red = new byte[256], green = new byte[256], blue = new byte[256];
        random.nextBytes(red);
        random.nextBytes(green);
        random.nextBytes(blue);
        var image = new BufferedImage(20, 15, BufferedImage.TYPE_BYTE_INDEXED, new IndexColorModel(8, 256, red, green, blue));
        for (int i = 0; i < 300; i++) {
            image.getRaster().setSample(i % 20, i / 20, 0, random.nextInt(256));
        }
        return image;
    }

    /**
     * Checks the single values, the channel images and the bit images.
     */
    private static void assertGray(WrappedImage wrapped, int[] expected) throws IOException {
        var canvas = new CanvasContainer(wrapped);
        int width = (int) wrapped.getDimensions().getWidth();
        for (int channel : COLORS) {
            var channelImage = canvas.getImageForChannel(channel);
            int band = channel == ImageColorUtilities.RED ? 0 : channel == ImageColorUtilities.GREEN ? 1 : 2;
            for (int i = 0; i < expected.length; i++) {
                assertEquals(expected[i], PixelReader.getColor(wrapped, channel, i), "value of pixel " + i);
                assertEquals(expected[i], channelImage.getRaster().getSample(i % width, i / width, band), "channel image, pixel " + i);
            }
            assertBits(canvas, channel, expected);
        }
    }

    private static void assertBits(CanvasContainer canvas, int channel, int[] expected) {
        var images = canvas.getBitImages(channel, Color.BLACK, false);
        for (int bit = 0; bit < 8; bit++) {
            var image = images.get(bit);
            for (int i = 0; i < expected.length; i++) {
                boolean black = (image.getRGB(i % image.getWidth(), i / image.getWidth()) & 0xFFFFFF) == 0;
                assertEquals((expected[i] >>> bit & 1) == 1, black, "bit " + bit + " of pixel " + i);
            }
        }
    }

    @Test
    void gray8bitValuesAreNotChanged() throws IOException {
        var expected = new int[256];
        for (int i = 0; i < 256; i++) {
            expected[i] = i;
        }
        assertGray(load(gray8(), "png"), expected);
    }

    @Test
    void grayJpegValuesAreNotChanged() throws IOException {
        var wrapped = load(gray8(), "jpg");
        var decoded = ImageIO.read(folder.resolve("image.jpg").toFile());
        assertEquals(BufferedImage.TYPE_BYTE_GRAY, decoded.getType());
        assertGray(wrapped, decoded.getRaster().getSamples(0, 0, 16, 16, 0, (int[]) null));
    }

    @Test
    void gray16bitUsesTheUpper8Bits() throws IOException {
        var expected = new int[65536];
        for (int i = 0; i < expected.length; i++) {
            expected[i] = i >>> 8;
        }
        assertGray(load(gray16(), "png"), expected);
    }

    @Test
    void gray16bitShowsTheLower8Bits() throws IOException {
        var wrapped = load(gray16(), "png");
        assertTrue(wrapped.hasLowBits());
        var canvas = new CanvasContainer(wrapped);
        var images = canvas.getBitImages(ImageColorUtilities.RED, Color.BLACK, true);
        for (int bit = 0; bit < 8; bit++) {
            var image = images.get(bit);
            for (int i = 0; i < 65536; i++) {
                boolean black = (image.getRGB(i % 256, i / 256) & 0xFFFFFF) == 0;
                assertEquals((i >>> bit & 1) == 1, black, "bit " + bit + " of value " + i);
            }
        }
        assertFalse(load(gray8(), "png").hasLowBits());
        assertFalse(load(palette(), "png").hasLowBits());
    }

    @Test
    void grayWithAlphaKeepsBothValues() throws IOException {
        var model = new ComponentColorModel(ColorSpace.getInstance(ColorSpace.CS_GRAY), true, false,
                Transparency.TRANSLUCENT, DataBuffer.TYPE_BYTE);
        var image = new BufferedImage(model, model.createCompatibleWritableRaster(16, 16), false, null);
        var expected = new int[256];
        for (int i = 0; i < 256; i++) {
            expected[i] = i;
            image.getRaster().setSample(i % 16, i / 16, 0, i);
            image.getRaster().setSample(i % 16, i / 16, 1, 255 - i);
        }
        var wrapped = load(image, "png");
        assertGray(wrapped, expected);
        for (int i = 0; i < 256; i++) {
            assertEquals(255 - i, PixelReader.getColor(wrapped, ImageColorUtilities.ALPHA, i));
        }
    }

    @ParameterizedTest
    @CsvSource({"rgb,png", "rgb,bmp", "rgb,jpg", "rgba,png", "palette,png", "palette,gif", "blackwhite,png"})
    void otherImagesKeepTheirColors(String kind, String format) throws IOException {
        var source = switch (kind) {
            case "rgb" -> random(new BufferedImage(20, 15, BufferedImage.TYPE_3BYTE_BGR));
            case "rgba" -> random(new BufferedImage(20, 15, BufferedImage.TYPE_4BYTE_ABGR));
            case "blackwhite" -> random(new BufferedImage(20, 15, BufferedImage.TYPE_BYTE_BINARY));
            default -> palette();
        };
        var wrapped = load(source, format);
        var decoded = ImageIO.read(folder.resolve("image." + format).toFile());
        var canvas = new CanvasContainer(wrapped);
        var argb = decoded.getRGB(0, 0, 20, 15, null, 0, 20);
        for (int channel : COLORS) {
            int shift = channel == ImageColorUtilities.RED ? 16 : channel == ImageColorUtilities.GREEN ? 8 : 0;
            var expected = new int[argb.length];
            for (int i = 0; i < argb.length; i++) {
                expected[i] = argb[i] >>> shift & 0xFF;
                assertEquals(expected[i], PixelReader.getColor(wrapped, channel, i), "pixel " + i);
            }
            assertBits(canvas, channel, expected);
        }
    }
}
