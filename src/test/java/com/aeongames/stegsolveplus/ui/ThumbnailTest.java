/*
 *
 * Copyright © 2026 Eduardo Vindas.
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 */
package com.aeongames.stegsolveplus.ui;

import java.awt.Transparency;
import java.awt.color.ColorSpace;
import java.awt.image.AffineTransformOp;
import java.awt.image.BufferedImage;
import java.awt.image.ComponentColorModel;
import java.awt.image.DataBuffer;
import java.awt.image.IndexColorModel;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * checks that the thumbnails of large images have the same colors.
 */
class ThumbnailTest {

    private static void assertThumbnail(BufferedImage image) {
        var thumbnail = ImagePreviewPanel.scale(image, 0.5, AffineTransformOp.TYPE_NEAREST_NEIGHBOR);
        assertEquals(20, thumbnail.getWidth());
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
}
