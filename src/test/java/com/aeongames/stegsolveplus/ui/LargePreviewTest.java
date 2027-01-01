/* 
 * Copyright © 2027 Eduardo Vindas.
 * 
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package com.aeongames.stegsolveplus.ui;

import java.awt.GridLayout;
import java.awt.image.BufferedImage;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * A large image needs the size of its thumbnail, so it waits for it.
 */
class LargePreviewTest {

    private final BufferedImage image = new BufferedImage(2400, 1800, BufferedImage.TYPE_INT_RGB);
    private ImagePreviewPanel preview;
    private JPanel grid;

    @BeforeEach
    void addToAnEmptyGrid() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            preview = new ImagePreviewPanel("Red", image);
            grid = new JPanel(new GridLayout(0, 3));
            grid.setSize(900, 300);
            grid.add(preview);
        });
    }

    private boolean isLoading() throws Exception {
        var loading = new boolean[1];
        SwingUtilities.invokeAndWait(() -> loading[0] = preview.getComponent(0).isVisible());
        return loading[0];
    }

    private boolean isShownSoon() throws Exception {
        for (int i = 0; i < 200 && isLoading(); i++) {
            Thread.sleep(25);
        }
        return !isLoading();
    }

    @Test
    void itWaitsWithoutASize() throws Exception {
        Thread.sleep(200);
        assertTrue(isLoading());
        assertSame(image, preview.getImage());
    }

    @Test
    void itAppearsWhenItHasASizeAlsoIfItDoesNotMove() throws Exception {
        SwingUtilities.invokeAndWait(grid::doLayout);
        assertEquals(0, preview.getX());
        assertEquals(0, preview.getY());
        assertTrue(isShownSoon());
        assertSame(image, preview.getImage());
        assertEquals(0, preview.getComponentListeners().length);
    }
}
