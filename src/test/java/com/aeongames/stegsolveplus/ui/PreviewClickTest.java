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

import java.awt.Component;
import java.awt.Container;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * a double click on a preview opens its image, but only if it is loaded.
 */
class PreviewClickTest {

    private static void doubleClick(Component component) {
        var event = new MouseEvent(component, MouseEvent.MOUSE_CLICKED, 0, 0, 5, 5, 2, false);
        for (var listener : component.getMouseListeners()) {
            listener.mouseClicked(event);
        }
        if (component instanceof Container container) {
            for (var child : container.getComponents()) {
                doubleClick(child);
            }
        }
    }

    private static List<Object> openedAfterDoubleClick(ImagePreviewPanel preview) {
        var opened = new ArrayList<Object>();
        preview.addPropertyChangeListener(ImagePreviewPanel.THUMB_CLICK_EVENT, event -> opened.add(event.getNewValue()));
        doubleClick(preview);
        return opened;
    }

    @Test
    void nothingOpensWhileItLoads() throws Exception {
        SwingUtilities.invokeAndWait(() -> assertEquals(List.of(), openedAfterDoubleClick(new ImagePreviewPanel("Red"))));
    }

    @Test
    void theLoadedImageOpens() throws Exception {
        var image = new BufferedImage(20, 20, BufferedImage.TYPE_INT_RGB);
        SwingUtilities.invokeAndWait(() -> assertTrue(openedAfterDoubleClick(new ImagePreviewPanel("Red", image)).contains(image)));
    }
}
