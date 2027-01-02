/*
 *
 * Copyright © 2027 Eduardo Vindas.
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package com.aeongames.stegsolveplus.StegnoTools;

import java.awt.Transparency;
import java.awt.color.ColorSpace;
import java.awt.image.BufferedImage;
import java.awt.image.ComponentColorModel;
import java.awt.image.DataBuffer;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import com.aeongames.edi.utils.visual.ImageUtils;
import com.aeongames.stegsolveplus.ui.Footer;
import com.aeongames.stegsolveplus.ui.InvestigationModel;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The analysis creates small previews, and the complete views are created later
 * from all the pixels.
 */
@Timeout(60)
class LargeViewTest {

    private static final int WIDTH = 997, HEIGHT = 751;

    private static BufferedImage image(String type) {
        BufferedImage image;
        if (type.startsWith("16 bits")) {
            boolean alpha = type.endsWith("alpha");
            var model = new ComponentColorModel(ColorSpace.getInstance(ColorSpace.CS_sRGB), alpha, false,
                    alpha ? Transparency.TRANSLUCENT : Transparency.OPAQUE, DataBuffer.TYPE_USHORT);
            image = new BufferedImage(model, model.createCompatibleWritableRaster(WIDTH, HEIGHT), false, null);
        } else {
            image = new BufferedImage(WIDTH, HEIGHT, Integer.parseInt(type));
        }
        var raster = image.getRaster();
        var random = new Random(7);
        int values = 1 << raster.getSampleModel().getSampleSize(0);
        raster.setPixels(0, 0, WIDTH, HEIGHT, random.ints((long) WIDTH * HEIGHT * raster.getNumBands(), 0, values).toArray());
        return image;
    }

    private static StegnoAnalyzer load(BufferedImage image) throws Exception {
        var model = new InvestigationModel();
        model.setStatusBarTextPojo(new Footer().getStatusBarPojo());
        var analyzer = new StegnoAnalyzer("test", image);
        analyzer.setLinkingPojo(model);
        var loaded = new CompletableFuture<BufferedImage>();
        analyzer.loadImageData(loaded::complete);
        assertNotNull(loaded.get(20, TimeUnit.SECONDS));
        return analyzer;
    }

    private static Map<String, BufferedImage> getPreviews(StegnoAnalyzer analyzer) throws Exception {
        var finished = new CompletableFuture<Map<String, BufferedImage>>();
        analyzer.runTransformations(list -> {
            var previews = new LinkedHashMap<String, BufferedImage>();
            list.forEach(pair -> assertNull(previews.put(pair.left(), pair.right()), "each title is used once"));
            finished.complete(previews);
        });
        return finished.get(20, TimeUnit.SECONDS);
    }

    private static BufferedImage getLargeView(StegnoAnalyzer analyzer, String title) throws Exception {
        var view = new CompletableFuture<BufferedImage>();
        analyzer.createLargeView(title, view::complete, view::completeExceptionally);
        return view.get(20, TimeUnit.SECONDS);
    }

    @ParameterizedTest
    @ValueSource(strings = {"1", "2", "5", "6", "10", "13", "16 bits", "16 bits alpha"})
    void eachPreviewHasThePixelsOfItsLargeView(String type) throws Exception {
        var analyzer = load(image(type));
        var previews = getPreviews(analyzer);
        assertEquals(switch (type) {
            case "2", "6" -> 48;
            case "16 bits" -> 64;
            case "16 bits alpha" -> 80;
            default -> 40;
        }, previews.size());
        for (var preview : previews.entrySet()) {
            var large = getLargeView(analyzer, preview.getKey());
            assertEquals(WIDTH, large.getWidth());
            assertEquals(HEIGHT, large.getHeight());
            var expected = ImageUtils.createSmallCopy(large, 2560, 450);
            var small = preview.getValue();
            assertEquals(450, small.getHeight());
            assertArrayEquals(getColors(expected), getColors(small), preview.getKey());
        }
    }

    private static int[] getColors(BufferedImage image) {
        return image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth());
    }

    @Test
    void aSmallImageIsNotMadeSmaller() throws Exception {
        for (var preview : getPreviews(load(new BufferedImage(40, 30, BufferedImage.TYPE_INT_RGB))).values()) {
            assertEquals(40, preview.getWidth());
            assertEquals(30, preview.getHeight());
        }
    }

    @Test
    void aViewThatDoesNotExistIsAnError() throws Exception {
        var analyzer = load(new BufferedImage(40, 30, BufferedImage.TYPE_INT_RGB));
        assertThrows(IllegalArgumentException.class, () -> getLargeView(analyzer, "Alpha Bit 0"));
    }
}
