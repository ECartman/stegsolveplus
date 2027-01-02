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

import com.aeongames.stegsolveplus.ui.Footer;
import com.aeongames.stegsolveplus.ui.InvestigationModel;
import java.awt.Transparency;
import java.awt.color.ColorSpace;
import java.awt.image.BufferedImage;
import java.awt.image.ComponentColorModel;
import java.awt.image.DataBuffer;
import java.awt.image.IndexColorModel;
import java.nio.file.Path;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Checks that the alpha is shown in blue, from 0 (transparent) to 255 (solid).
 */
class AlphaPixelsTest {

    private static final int WIDTH = 256, HEIGHT = 4;

    @TempDir
    Path folder;

    private WrappedImage load(BufferedImage image) throws Exception {
        var wrapped = new WrappedImage(save(image));
        wrapped.loadImage(null);
        return wrapped;
    }

    private Path save(BufferedImage image) throws Exception {
        var file = folder.resolve("image.png");
        assertTrue(ImageIO.write(image, "png", file.toFile()));
        return file;
    }

    /**
     * The alpha of each pixel is the same as its x position.
     */
    private static BufferedImage withAlpha(String kind) {
        var image = switch (kind) {
            case "rgba" -> new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_4BYTE_ABGR);
            case "palette" -> palette();
            case "rgba16" -> component(ColorSpace.CS_sRGB, DataBuffer.TYPE_USHORT);
            case "grayalpha" -> component(ColorSpace.CS_GRAY, DataBuffer.TYPE_BYTE);
            case "grayalpha16" -> component(ColorSpace.CS_GRAY, DataBuffer.TYPE_USHORT);
            default -> throw new IllegalArgumentException(kind);
        };
        var raster = image.getRaster();
        int scale = raster.getDataBuffer().getDataType() == DataBuffer.TYPE_USHORT ? 257 : 1;
        for (int i = 0; i < WIDTH * HEIGHT; i++) {
            raster.setSample(i % WIDTH, i / WIDTH, raster.getNumBands() - 1, (i % WIDTH) * scale);
        }
        return image;
    }

    private static BufferedImage palette() {
        var values = new byte[256];
        for (int i = 0; i < values.length; i++) {
            values[i] = (byte) i;
        }
        return new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_BYTE_INDEXED,
                new IndexColorModel(8, 256, values, new byte[256], new byte[256], values));
    }

    private static BufferedImage component(int space, int dataType) {
        var model = new ComponentColorModel(ColorSpace.getInstance(space), true, false, Transparency.TRANSLUCENT, dataType);
        return new BufferedImage(model, model.createCompatibleWritableRaster(WIDTH, HEIGHT), false, null);
    }

    @ParameterizedTest
    @ValueSource(ints = {BufferedImage.TYPE_3BYTE_BGR, BufferedImage.TYPE_BYTE_GRAY, BufferedImage.TYPE_USHORT_GRAY, BufferedImage.TYPE_BYTE_INDEXED})
    void imagesWithoutTransparencyAreSolid(int type) throws Exception {
        var wrapped = load(new BufferedImage(WIDTH, HEIGHT, type));
        assertFalse(wrapped.hasAlpha());
        var result = new CanvasContainer(wrapped).getAlphaImage();
        for (int i = 0; i < WIDTH * HEIGHT; i++) {
            assertEquals(0xFF0000FF, result.getRGB(i % WIDTH, i / WIDTH));
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"rgba", "palette", "rgba16", "grayalpha", "grayalpha16"})
    void theAlphaIsShownInBlue(String kind) throws Exception {
        var wrapped = load(withAlpha(kind));
        assertEquals(kind.equals("palette"), wrapped.getType() == BufferedImage.TYPE_BYTE_INDEXED);
        assertTrue(wrapped.hasAlpha());
        var result = new CanvasContainer(wrapped).getAlphaImage();
        for (int i = 0; i < WIDTH * HEIGHT; i++) {
            assertEquals(i % WIDTH, PixelReader.getColor(wrapped, ImageColorUtilities.ALPHA, i));
            assertEquals(0xFF000000 | i % WIDTH, result.getRGB(i % WIDTH, i / WIDTH));
        }
    }

    @Test
    void paletteImagesHaveTheBitsOfTheAlpha() throws Exception {
        var model = new InvestigationModel();
        model.setStatusBarTextPojo(new Footer().getStatusBarPojo());
        var analyzer = new StegnoAnalyzer(save(withAlpha("palette")));
        analyzer.setLinkingPojo(model);
        var loaded = new CountDownLatch(1);
        analyzer.loadImageData(image -> loaded.countDown());
        assertTrue(loaded.await(20, TimeUnit.SECONDS));
        Map<String, BufferedImage> results = new ConcurrentHashMap<>();
        var finished = new CountDownLatch(1);
        analyzer.runTransformations(list -> {
            if (list != null) {
                list.forEach(pair -> results.put(pair.left(), pair.right()));
            }
            if (analyzer.isDone()) {
                finished.countDown();
            }
        });
        assertTrue(finished.await(20, TimeUnit.SECONDS));
        assertEquals(8, results.keySet().stream().filter(name -> name.startsWith("Alpha Bit")).count());
        //The title says what the color means, so nobody thinks that it is the color of the image.
        assertTrue(results.containsKey("Alpha Pixels (blue = solid)"));
    }
}
