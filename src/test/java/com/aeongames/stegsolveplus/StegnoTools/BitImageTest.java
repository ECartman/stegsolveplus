/*
 *
 * Copyright © 2026 Eduardo Vindas.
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
        wrapped.LoadImage(null);
        var canvas = new CanvasContainer(wrapped);
        for (int channel = wrapped.hasAlpha() ? 0 : 1; channel < 4; channel++) {
            for (int bit = 0; bit < 8; bit++) {
                var image = canvas.getColorForIndex(bit, channel, FILL[channel]);
                assertEquals((width + 7) / 8 * HEIGHT, image.getRaster().getDataBuffer().getSize());
                for (int i = 0; i < width * HEIGHT; i++) {
                    boolean isSet = (wrapped.getRGB(i)[channel] >> bit & 1) == 1;
                    assertEquals(isSet ? FILL[channel].getRGB() : 0xFFFFFFFF, image.getRGB(i % width, i / width),
                            "channel " + channel + ", bit " + bit + ", pixel " + i);
                }
            }
        }
    }
}
