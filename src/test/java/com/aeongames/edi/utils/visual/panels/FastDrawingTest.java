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

import java.awt.image.BufferedImage;
import java.awt.image.DataBuffer;
import java.awt.image.IndexColorModel;
import java.util.Random;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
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
}
