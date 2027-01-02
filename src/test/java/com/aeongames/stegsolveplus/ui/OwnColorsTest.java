/*
 *
 * Copyright © 2026-2027 Eduardo Vindas.
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 */
package com.aeongames.stegsolveplus.ui;

import java.awt.Color;
import java.awt.Component;
import java.awt.image.BufferedImage;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.pushingpixels.radiance.theming.api.skin.RadianceNightShadeLookAndFeel;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The About window has a white panel. The look and feel must not mix its color
 * with the ones of the theme.
 */
class OwnColorsTest {

    private static final int WHITE = Color.WHITE.getRGB();

    @BeforeEach
    void useTheLookOfTheProgram() throws Exception {
        SwingUtilities.invokeAndWait(LafFunctions::initLaf);
        assertInstanceOf(RadianceNightShadeLookAndFeel.class, UIManager.getLookAndFeel());
    }

    @AfterEach
    void restoreTheLook() throws Exception {
        SwingUtilities.invokeAndWait(() -> assertDoesNotThrow(
                () -> UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName())));
    }

    private static BufferedImage paint(Component component) {
        component.setSize(200, 80);
        component.doLayout();
        var image = new BufferedImage(200, 80, BufferedImage.TYPE_INT_RGB);
        var graphics = image.createGraphics();
        component.paint(graphics);
        graphics.dispose();
        return image;
    }

    @Test
    void aWhitePanelIsPureWhite() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var panel = new JPanel();
            panel.setBackground(new Color(255, 255, 255));
            for (int color : paint(panel).getRGB(0, 0, 200, 80, null, 0, 200)) {
                assertEquals(Integer.toHexString(WHITE), Integer.toHexString(color));
            }
        });
    }
}
