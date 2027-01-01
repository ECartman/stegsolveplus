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

import com.aeongames.stegsolveplus.ui.Footer;
import com.aeongames.stegsolveplus.ui.InvestigationModel;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Checks the four images that invert the hue, the saturation or the brightness.
 */
class InvertedColorsTest {

    /**
     * Orange, red, green, blue, yellow, gray, black and white.
     */
    private static final int[] SOURCE = {0xC86432, 0xE53935, 0x43A047, 0x1E88E5, 0xFDD835, 0x808080, 0x000000, 0xFFFFFF};
    private static final Map<String, BufferedImage> RESULTS = new HashMap<>();

    @TempDir
    static Path folder;

    /**
     * Runs the complete analysis as the program does.
     */
    @BeforeAll
    static void analyze() throws Exception {
        var image = new BufferedImage(SOURCE.length, 1, BufferedImage.TYPE_3BYTE_BGR);
        for (int x = 0; x < SOURCE.length; x++) {
            image.setRGB(x, 0, SOURCE[x]);
        }
        var file = folder.resolve("colors.png");
        ImageIO.write(image, "png", file.toFile());
        var model = new InvestigationModel();
        model.setStatusBarTextPojo(new Footer().getStatusBarPojo());
        var analyzer = new StegnoAnalyzer(file);
        analyzer.setLinkingPojo(model);
        var loaded = new CountDownLatch(1);
        analyzer.LoadImageData(original -> loaded.countDown());
        assertTrue(loaded.await(20, TimeUnit.SECONDS), "the image was not loaded");
        var finished = new CountDownLatch(4);
        analyzer.RunTransformations(list -> {
            if (list != null) {
                for (var pair : list) {
                    if (pair.getLeft().startsWith("Inverted ") && RESULTS.put(pair.getLeft(), pair.getRight()) == null) {
                        finished.countDown();
                    }
                }
            }
        });
        assertTrue(finished.await(20, TimeUnit.SECONDS), "the analysis did not finish");
    }

    private static void assertColors(String name, int... expected) {
        var image = RESULTS.get(name);
        for (int x = 0; x < SOURCE.length; x++) {
            int color = image.getRGB(x, 0) & 0xFFFFFF;
            assertEquals(String.format("%06X", expected[x]), String.format("%06X", color),
                    String.format("%s of %06X", name, SOURCE[x]));
        }
    }

    @Test
    void invertedSaturationKeepsTheHue() {
        assertColors("Inverted Saturation", 0xC8A796, 0xE5B1B0, 0x5DA060, 0xC7D7E5, 0xFDF3C8, 0x800000, 0x000000, 0xFF0000);
    }

    @Test
    void invertedBrightnessKeepsTheHue() {
        assertColors("Inverted Brightness", 0x371B0E, 0x1A0606, 0x285F2A, 0x030F1A, 0x020200, 0x7F7F7F, 0xFFFFFF, 0x000000);
    }

    @Test
    void invertedHueChangesOnlyTheHue() {
        assertColors("Inverted Hue", 0x3296C8, 0x35E1E5, 0xA0439C, 0xE57B1E, 0x355AFD, 0x808080, 0x000000, 0xFFFFFF);
    }

    @Test
    void invertedHueAndBrightnessKeepsTheSaturation() {
        assertColors("Inverted Hue and Brightness", 0x0E2937, 0x061A1A, 0x5F285D, 0x1A0E03, 0x000102, 0x7F7F7F, 0xFFFFFF, 0x000000);
    }
}
