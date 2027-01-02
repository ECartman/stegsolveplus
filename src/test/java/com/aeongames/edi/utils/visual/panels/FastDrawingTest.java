/*
 *
 * Copyright © 2026-2027 Eduardo Vindas.
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 */
package com.aeongames.edi.utils.visual.panels;

import com.aeongames.edi.utils.visual.ImageUtils;
import java.awt.Color;
import java.awt.RenderingHints;
import java.awt.Transparency;
import java.awt.color.ColorSpace;
import java.awt.image.BufferedImage;
import java.awt.image.ComponentColorModel;
import java.awt.image.DataBuffer;
import java.awt.image.IndexColorModel;
import java.util.Random;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The copy for the window must look the same as the image.
 */
class FastDrawingTest {

    @ParameterizedTest
    @ValueSource(ints = {1, 2, 4})
    void theCopyHasTheSameColors(int bits) {
        var random = new Random(3);
        //The colors can be transparent too.
        var model = new IndexColorModel(bits, 1 << bits, random.ints(1 << bits).toArray(), 0, true, -1, DataBuffer.TYPE_BYTE);
        var image = new BufferedImage(13, 5, BufferedImage.TYPE_BYTE_BINARY, model);
        for (int i = 0; i < 13 * 5; i++) {
            image.getRaster().setSample(i % 13, i / 13, 0, random.nextInt(1 << bits));
        }
        var copy = (BufferedImage) ImagePanel.forDrawing(image);
        assertEquals(BufferedImage.TYPE_BYTE_INDEXED, copy.getType());
        assertArrayEquals(image.getRGB(0, 0, 13, 5, null, 0, 13), copy.getRGB(0, 0, 13, 5, null, 0, 13));
    }

    @Test
    void theOtherImagesAreNotCopied() {
        var image = new BufferedImage(4, 4, BufferedImage.TYPE_INT_RGB);
        assertSame(image, ImagePanel.forDrawing(image));
    }

    private static BufferedImage create(String name) {
        int dataType = name.endsWith("16") ? DataBuffer.TYPE_USHORT : name.endsWith("32") ? DataBuffer.TYPE_INT : DataBuffer.TYPE_BYTE;
        boolean gray = name.startsWith("gray");
        boolean alpha = name.contains("alpha");
        BufferedImage image;
        if (name.equals("gray16")) {
            image = new BufferedImage(90, 70, BufferedImage.TYPE_USHORT_GRAY);
        } else if (name.equals("565")) {
            image = new BufferedImage(90, 70, BufferedImage.TYPE_USHORT_565_RGB);
        } else {
            var model = new ComponentColorModel(ColorSpace.getInstance(gray ? ColorSpace.CS_GRAY : ColorSpace.CS_sRGB),
                    alpha, false, alpha ? Transparency.TRANSLUCENT : Transparency.OPAQUE, dataType);
            image = new BufferedImage(model, model.createCompatibleWritableRaster(90, 70), false, null);
        }
        var random = new Random(4);
        var data = image.getRaster().getDataBuffer();
        for (int i = 0; i < data.getSize(); i++) {
            data.setElem(i, random.nextInt());
        }
        return image;
    }

    private static int[] draw(BufferedImage image, int width, int height) {
        var screen = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        var graphics = screen.createGraphics();
        graphics.setColor(Color.ORANGE);
        graphics.fillRect(0, 0, width, height);
        graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        graphics.drawImage(image, 0, 0, width, height, null);
        graphics.dispose();
        return screen.getRGB(0, 0, width, height, null, 0, width);
    }

    @ParameterizedTest
    @CsvSource({"rgb16, 5", "rgbalpha16, 2", "gray16, 10", "grayalpha8, 2", "grayalpha16, 2", "rgb32, 5", "565, 5"})
    void theSlowFormatsLookTheSame(String name, int expectedType) {
        var image = create(name);
        var before = image.getRaster().getPixels(0, 0, 90, 70, (int[]) null);
        var copy = ImageUtils.forDrawing(image);
        assertEquals(expectedType, copy.getType());
        assertArrayEquals(draw(image, 90, 70), draw(copy, 90, 70));
        assertArrayEquals(draw(image, 41, 33), draw(copy, 41, 33), "smaller");
        assertArrayEquals(before, image.getRaster().getPixels(0, 0, 90, 70, (int[]) null), "the image does not change");
    }
}
