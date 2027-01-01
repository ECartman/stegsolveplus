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
import java.awt.Cursor;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * A double click on a preview opens its image, but only if it is loaded.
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

    private static boolean showsHand(Component component) {
        if (component.isCursorSet() && component.getCursor().getType() == Cursor.HAND_CURSOR) {
            return true;
        }
        if (component instanceof Container container) {
            for (var child : container.getComponents()) {
                if (child.isVisible() && showsHand(child)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static List<Object> openedAfterDoubleClick(ImagePreviewPanel preview) {
        var opened = new ArrayList<Object>();
        preview.addDoubleClickListener(click -> opened.add(click.getRight()));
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

    @Test
    void theHandIsShownOnlyIfTheClickWorks() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var image = new BufferedImage(20, 20, BufferedImage.TYPE_INT_RGB);
            var preview = new ImagePreviewPanel("Red");
            preview.SetImage(image, true);
            assertFalse(showsHand(preview), "nobody listens");

            preview = new ImagePreviewPanel("Red");
            assertTrue(preview.addDoubleClickListener(click -> {
            }));
            assertFalse(showsHand(preview), "it is loading");
            preview.SetImage(image, true);
            assertTrue(showsHand(preview), "it can be opened");
        });
    }
}
