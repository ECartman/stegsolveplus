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
import java.awt.Color;
import java.awt.Transparency;
import java.awt.color.ColorSpace;
import java.awt.image.BufferedImage;
import java.awt.image.ComponentColorModel;
import java.awt.image.DataBuffer;
import java.awt.image.IndexColorModel;
import java.nio.file.Path;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Checks that the source image is loaded as it is in the file, that its copies
 * are exact, and that nothing can change it.
 */
class SourceImageTest {

    private static final int WIDTH = 60, HEIGHT = 40;

    @TempDir
    Path folder;

    private static BufferedImage create(String kind) {
        var image = switch (kind) {
            case "rgb" -> new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_3BYTE_BGR);
            case "rgba" -> new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_4BYTE_ABGR);
            case "gray" -> new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_BYTE_GRAY);
            case "gray16" -> new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_USHORT_GRAY);
            case "palette" -> palette();
            case "rgb16" -> component(ColorSpace.CS_sRGB, false, DataBuffer.TYPE_USHORT);
            case "rgba16" -> component(ColorSpace.CS_sRGB, true, DataBuffer.TYPE_USHORT);
            case "grayalpha" -> component(ColorSpace.CS_GRAY, true, DataBuffer.TYPE_BYTE);
            case "grayalpha16" -> component(ColorSpace.CS_GRAY, true, DataBuffer.TYPE_USHORT);
            default -> throw new IllegalArgumentException(kind);
        };
        var random = new Random(11);
        var raster = image.getRaster();
        for (int band = 0; band < raster.getNumBands(); band++) {
            for (int i = 0; i < WIDTH * HEIGHT; i++) {
                raster.setSample(i % WIDTH, i / WIDTH, band, random.nextInt(1 << raster.getSampleModel().getSampleSize(band)));
            }
        }
        if (image.getAlphaRaster() != null) {
            //Fully transparent pixels can have a hidden color.
            for (int x = 0; x < WIDTH; x++) {
                image.getAlphaRaster().setSample(x, 0, 0, 0);
            }
        }
        return image;
    }

    private static BufferedImage palette() {
        var colors = new byte[3][256];
        var random = new Random(3);
        for (var color : colors) {
            random.nextBytes(color);
        }
        return new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_BYTE_INDEXED,
                new IndexColorModel(8, 256, colors[0], colors[1], colors[2]));
    }

    private static BufferedImage component(int space, boolean alpha, int dataType) {
        var model = new ComponentColorModel(ColorSpace.getInstance(space), alpha, false,
                alpha ? Transparency.TRANSLUCENT : Transparency.OPAQUE, dataType);
        return new BufferedImage(model, model.createCompatibleWritableRaster(WIDTH, HEIGHT), false, null);
    }

    private Path save(BufferedImage image, String format) throws Exception {
        var file = folder.resolve("image." + format);
        assertTrue(ImageIO.write(image, format, file.toFile()));
        return file;
    }

    private static int[] data(BufferedImage image) {
        return image.getRaster().getPixels(0, 0, image.getWidth(), image.getHeight(), (int[]) null);
    }

    private static int[] colors(BufferedImage image) {
        return image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth());
    }

    private static void assertExact(BufferedImage expected, BufferedImage actual) {
        assertNotSame(expected, actual);
        assertArrayEquals(data(expected), data(actual), "data");
        assertArrayEquals(colors(expected), colors(actual), "colors");
    }

    @ParameterizedTest
    @ValueSource(strings = {"rgb", "rgba", "gray", "gray16", "palette", "rgb16", "rgba16", "grayalpha", "grayalpha16"})
    void copiesAreExactAndIndependent(String kind) throws Exception {
        var file = save(create(kind), "png");
        var expected = ImageIO.read(file.toFile());
        var wrapped = new WrappedImage(file);
        wrapped.loadImage(null);
        var copy = wrapped.getImageCopy();
        assertExact(expected, copy);
        //Damage the copy in all the ways that a BufferedImage allows.
        copy.getRaster().setPixels(0, 0, WIDTH, HEIGHT, new int[data(copy).length]);
        var graphics = copy.createGraphics();
        graphics.setColor(Color.RED);
        graphics.fillRect(0, 0, WIDTH, HEIGHT);
        graphics.dispose();
        assertExact(expected, wrapped.getImageCopy());
    }

    @ParameterizedTest
    @ValueSource(strings = {"rgb16", "rgba16", "grayalpha16"})
    void colorsOf16BitsUseTheUpper8Bits(String kind) throws Exception {
        var file = save(create(kind), "png");
        var raster = ImageIO.read(file.toFile()).getRaster();
        var wrapped = new WrappedImage(file);
        wrapped.loadImage(null);
        boolean isGray = kind.startsWith("gray");
        int[] channels = {ImageColorUtilities.RED, ImageColorUtilities.GREEN, ImageColorUtilities.BLUE};
        for (int i = 0; i < WIDTH * HEIGHT; i++) {
            for (int band = 0; band < 3; band++) {
                assertEquals(raster.getSample(i % WIDTH, i / WIDTH, isGray ? 0 : band) >>> 8, PixelReader.getColor(wrapped, channels[band], i),
                        "color " + band + " of pixel " + i);
            }
            if (wrapped.hasAlpha()) {
                assertEquals(raster.getSample(i % WIDTH, i / WIDTH, raster.getNumBands() - 1) >>> 8, PixelReader.getColor(wrapped, ImageColorUtilities.ALPHA, i), "alpha of pixel " + i);
            }
        }
    }

    /**
     * Each bit of the file must be in its own view, and only there.
     */
    @ParameterizedTest
    @ValueSource(strings = {"gray16", "rgb16", "rgba16", "grayalpha16"})
    void allThe16BitsHaveAView(String kind) throws Exception {
        for (var format : new String[]{"png", "tiff"}) {
            var file = save(create(kind), format);
            var raster = ImageIO.read(file.toFile()).getRaster();
            var views = analyze(file);
            boolean isGray = kind.startsWith("gray");
            var names = isGray ? new String[]{"Gray", "Alpha"} : new String[]{"Red", "Green", "Blue", "Alpha"};
            for (int band = 0; band < raster.getNumBands(); band++) {
                for (int bit = 0; bit < 16; bit++) {
                    var title = bit < 8 ? "Low %s Bit %d (of 16 bits)".formatted(names[band], bit)
                            : "%s Bit %d".formatted(isGray && band == 0 ? "Red" : names[band], bit - 8);
                    var view = views.get(title);
                    assertNotNull(view, title);
                    for (int i = 0; i < WIDTH * HEIGHT; i++) {
                        boolean isSet = (view.getRGB(i % WIDTH, i / WIDTH) & 0xFFFFFF) != 0xFFFFFF;
                        assertEquals((raster.getSample(i % WIDTH, i / WIDTH, band) >>> bit & 1) == 1, isSet, title + ", pixel " + i);
                    }
                }
            }
            assertEquals(raster.getNumBands() * 8, views.keySet().stream().filter(title -> title.startsWith("Low ")).count());
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"rgb", "rgba", "gray", "palette", "grayalpha"})
    void imagesOf8BitsHaveNoLowBits(String kind) throws Exception {
        var file = save(create(kind), "png");
        assertTrue(analyze(file).keySet().stream().noneMatch(title -> title.startsWith("Low ")));
        var wrapped = new WrappedImage(file);
        wrapped.loadImage(null);
        var canvas = new CanvasContainer(wrapped);
        assertThrows(UnsupportedOperationException.class, () -> canvas.getBitImages(ImageColorUtilities.RED, Color.RED, true));
    }

    /**
     * A TIFF can have 32 bits for each color, or decimal numbers.
     */
    @ParameterizedTest
    @CsvSource({"GRAY,false,INT", "GRAY,true,INT", "GRAY,true,FLOAT", "RGB,false,INT", "RGB,true,INT", "RGB,true,FLOAT"})
    void rareTypesCreateAllTheViews(String color, boolean alpha, String data) throws Exception {
        var image = component(color.equals("GRAY") ? ColorSpace.CS_GRAY : ColorSpace.CS_sRGB, alpha,
                data.equals("INT") ? DataBuffer.TYPE_INT : DataBuffer.TYPE_FLOAT);
        image.getRaster().setSample(1, 1, 0, 1);
        assertEquals(alpha ? 48 : 40, analyze(new StegnoAnalyzer("rare", image)).size());
    }

    private static Map<String, BufferedImage> analyze(Path file) throws Exception {
        return analyze(new StegnoAnalyzer(file));
    }

    /**
     * Creates all the views, as the program does.
     */
    private static Map<String, BufferedImage> analyze(StegnoAnalyzer analyzer) throws Exception {
        var model = new InvestigationModel();
        model.setStatusBarTextPojo(new Footer().getStatusBarPojo());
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
        return results;
    }

    @ParameterizedTest
    @ValueSource(ints = {8, 20, 100})
    void tiffImagesAreLoaded(int size) throws Exception {
        for (int type : new int[]{BufferedImage.TYPE_BYTE_GRAY, BufferedImage.TYPE_3BYTE_BGR, BufferedImage.TYPE_BYTE_BINARY}) {
            var file = save(new BufferedImage(size, size, type), "tiff");
            var wrapped = new WrappedImage(file);
            wrapped.loadImage(null);
            assertExact(ImageIO.read(file.toFile()), wrapped.getImageCopy());
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"rgb", "rgba", "gray16", "palette", "rgb16", "grayalpha"})
    void theAnalysisDoesNotChangeTheSource(String kind) throws Exception {
        var file = save(create(kind), "png");
        var model = new InvestigationModel();
        model.setStatusBarTextPojo(new Footer().getStatusBarPojo());
        var analyzer = new StegnoAnalyzer(file);
        analyzer.setLinkingPojo(model);
        var shown = new BufferedImage[1];
        var loaded = new CountDownLatch(1);
        analyzer.loadImageData(image -> {
            shown[0] = image;
            loaded.countDown();
        });
        assertTrue(loaded.await(20, TimeUnit.SECONDS));
        assertNotNull(shown[0], "the image was not loaded");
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

        var field = StegnoAnalyzer.class.getDeclaredField("imageHolder");
        field.setAccessible(true);
        var holder = (WrappedImage) field.get(analyzer);
        field = WrappedImage.class.getDeclaredField("originalImage");
        field.setAccessible(true);
        var source = (BufferedImage) field.get(holder);
        assertExact(ImageIO.read(file.toFile()), source);
        //The window uses one complete copy for both places, and never the source.
        var opened = new CompletableFuture<BufferedImage>();
        analyzer.createLargeView("Original", opened::complete, opened::completeExceptionally);
        assertSame(shown[0], opened.get(20, TimeUnit.SECONDS));
        for (var result : results.entrySet()) {
            assertNotSame(source, result.getValue(), result.getKey());
            assertNotSame(source.getRaster().getDataBuffer(), result.getValue().getRaster().getDataBuffer(), result.getKey());
        }
    }
}
