/*
 *
 * Copyright © 2026-2027 Eduardo Vindas.
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 */
package com.aeongames.edi.utils.visual;

import java.awt.Transparency;
import java.awt.color.ColorSpace;
import java.awt.image.BufferedImage;
import java.awt.image.ComponentColorModel;
import java.awt.image.DataBuffer;
import java.awt.image.IndexColorModel;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The small copies must have the same type and the same colors as the image.
 */
class SmallCopyTest {

    private static void assertThumbnail(BufferedImage image) {
        var thumbnail = ImageUtils.createSmallCopy(image, 20, 30);
        assertEquals(20, thumbnail.getWidth());
        assertEquals(20, thumbnail.getHeight());
        assertSame(image.getColorModel(), thumbnail.getColorModel());
        assertEquals(image.getType(), thumbnail.getType());
        for (int y = 2; y < 18; y++) {
            for (int x = 2; x < 18; x++) {
                assertEquals(Integer.toHexString(image.getRGB(x * 2, y * 2)), Integer.toHexString(thumbnail.getRGB(x, y)));
            }
        }
    }

    @Test
    void paletteImagesKeepTheirColors() {
        byte[] red = {(byte) 0xB5}, green = {0x34}, blue = {0x2B};
        assertThumbnail(new BufferedImage(40, 40, BufferedImage.TYPE_BYTE_INDEXED, new IndexColorModel(8, 1, red, green, blue)));
    }

    @Test
    void imagesOfUnknownTypeHaveAThumbnail() {
        var model = new ComponentColorModel(ColorSpace.getInstance(ColorSpace.CS_sRGB), false, false,
                Transparency.OPAQUE, DataBuffer.TYPE_USHORT);
        var image = new BufferedImage(model, model.createCompatibleWritableRaster(40, 40), false, null);
        for (int i = 0; i < 1600; i++) {
            image.getRaster().setPixel(i % 40, i / 40, new int[]{0xB5B5, 0x3434, 0x2B2B});
        }
        assertThumbnail(image);
    }

    @Test
    void anImageThatFitsIsNotCopied() {
        var image = new BufferedImage(40, 40, BufferedImage.TYPE_INT_RGB);
        assertSame(image, ImageUtils.createSmallCopy(image, 40, 50));
    }

    @Test
    void aVeryLongImageHasAtLeastOnePixel() {
        for (var image : new BufferedImage[]{new BufferedImage(5000, 3, BufferedImage.TYPE_INT_RGB), new BufferedImage(3, 5000, BufferedImage.TYPE_INT_RGB)}) {
            for (int i = 0; i < 15000; i++) {
                image.setRGB(i % image.getWidth(), i / image.getWidth(), 0xFF123456);
            }
            var copy = ImageUtils.createSmallCopy(image, 100, 100);
            assertEquals(101, copy.getWidth() + copy.getHeight());
            assertEquals(0xFF123456, copy.getRGB(0, 0));
            assertEquals(0xFF123456, copy.getRGB(copy.getWidth() - 1, copy.getHeight() - 1));
        }
    }

    /**
     * Java cannot scale these images.
     */
    @Test
    void imagesWith32BitsHaveACopy() {
        for (int type : new int[]{DataBuffer.TYPE_INT, DataBuffer.TYPE_FLOAT}) {
            var model = new ComponentColorModel(ColorSpace.getInstance(ColorSpace.CS_sRGB), true, false, Transparency.TRANSLUCENT, type);
            var image = new BufferedImage(model, model.createCompatibleWritableRaster(40, 40), false, null);
            for (int i = 0; i < 1600; i++) {
                image.getRaster().setSample(i % 40, i / 40, 0, i / 40);
            }
            var copy = ImageUtils.createSmallCopy(image, 20, 20);
            for (int i = 0; i < 400; i++) {
                assertEquals(i / 20 * 2, copy.getRaster().getSample(i % 20, i / 20, 0));
            }
        }
    }
}
