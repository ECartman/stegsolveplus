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
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.Random;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The bit images must have the correct colors, and 1 bit for each pixel.
 */
class BitImageTest {

    private static final int HEIGHT = 5;
    private static final Color[] FILL = {Color.BLACK, Color.RED, Color.GREEN, Color.BLUE};

    @TempDir
    Path folder;

    //The widths that are not a multiple of 8 end in the middle of a byte.
    @ParameterizedTest
    @CsvSource({"1,5", "7,5", "8,5", "9,5", "17,5", "9,6", "16,6", "17,6", "9,10", "17,13"})
    void eachBitHasItsColor(int width, int type) throws Exception {
        var source = new BufferedImage(width, HEIGHT, type);
        source.setRGB(0, 0, width, HEIGHT, new Random(7).ints(width * HEIGHT).toArray(), 0, width);
        var file = folder.resolve("source.png");
        assertTrue(ImageIO.write(source, "png", file.toFile()));
        var wrapped = new WrappedImage(file);
        wrapped.loadImage(null);
        var canvas = new CanvasContainer(wrapped);
        for (int channel = wrapped.hasAlpha() ? 0 : 1; channel < 4; channel++) {
            var images = canvas.getBitImages(channel, FILL[channel], false);
            for (int bit = 0; bit < 8; bit++) {
                var image = images.get(bit);
                assertEquals((width + 7) / 8 * HEIGHT, image.getRaster().getDataBuffer().getSize());
                for (int i = 0; i < width * HEIGHT; i++) {
                    boolean isSet = (PixelReader.getColor(wrapped, channel, i) >> bit & 1) == 1;
                    assertEquals(isSet ? FILL[channel].getRGB() : 0xFFFFFFFF, image.getRGB(i % width, i / width),
                            "channel " + channel + ", bit " + bit + ", pixel " + i);
                }
            }
        }
    }

    /**
     * A copied image can have any of these types. A file has only a few of them.
     */
    @ParameterizedTest
    @ValueSource(ints = {BufferedImage.TYPE_INT_RGB, BufferedImage.TYPE_INT_ARGB, BufferedImage.TYPE_INT_BGR,
        BufferedImage.TYPE_3BYTE_BGR, BufferedImage.TYPE_4BYTE_ABGR, BufferedImage.TYPE_USHORT_565_RGB,
        BufferedImage.TYPE_USHORT_555_RGB, BufferedImage.TYPE_BYTE_BINARY, BufferedImage.TYPE_BYTE_INDEXED})
    void theViewsHaveTheColorsOfTheImage(int type) throws Exception {
        final int width = 17;
        var source = new BufferedImage(width, HEIGHT, type);
        source.setRGB(0, 0, width, HEIGHT, new Random(7).ints(width * HEIGHT).toArray(), 0, width);
        source.setRGB(0, 0, 0xFF1F1F1F);
        var wrapped = new WrappedImage(source);
        wrapped.loadImage(text -> {
        });
        var canvas = new CanvasContainer(wrapped);
        for (int i = 0; i < width * HEIGHT; i++) {
            final int x = i % width, y = i / width;
            final int color = source.getRGB(x, y);
            assertEquals(color & 0xFF0000, canvas.getRedImage().getRGB(x, y) & 0xFFFFFF, "red");
            assertEquals(color & 0xFF00, canvas.getGreenImage().getRGB(x, y) & 0xFFFFFF, "green");
            assertEquals(color & 0xFF, canvas.getBlueImage().getRGB(x, y) & 0xFFFFFF, "blue");
            assertEquals(color >>> 24, canvas.getAlphaImage().getRGB(x, y) & 0xFFFFFF, "alpha, in blue");
            boolean isGray = (color >> 16 & 0xFF) == (color >> 8 & 0xFF) && (color >> 8 & 0xFF) == (color & 0xFF);
            assertEquals(isGray ? 0xFF000000 : 0xFFFFFFFF, canvas.getSymmetricPixels().getRGB(x, y), "gray map");
            assertEquals(~color & 0xFFFFFF, canvas.mathOnPixels(pixel -> ~pixel).getRGB(x, y) & 0xFFFFFF, "any function");
        }
    }
}
