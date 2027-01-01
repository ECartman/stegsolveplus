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

import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import javax.swing.JLabel;
import javax.swing.JProgressBar;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

/**
 * While the image loads, the tab shows the same status as the footer.
 */
class LoadStatusTest {

    @TempDir
    private Path folder;

    private static <T> T field(Object owner, String name, Class<T> type) {
        try {
            var field = owner.getClass().getDeclaredField(name);
            field.setAccessible(true);
            return type.cast(field.get(owner));
        } catch (ReflectiveOperationException ex) {
            throw new AssertionError(ex);
        }
    }

    private static JLabel title(ImagePreviewPanel panel) {
        return field(panel, "jLabel1", JLabel.class);
    }

    private static JLabel status(ImagePreviewPanel panel) {
        return field(panel, "txtLoading", JLabel.class);
    }

    private static JProgressBar bar(ImagePreviewPanel panel) {
        return field(panel, "jProgressBar1", JProgressBar.class);
    }

    private static ImagePreviewPanel follow(Footer footer) {
        var panel = new ImagePreviewPanel();
        panel.followStatus(footer.getStatusBarPojo(), footer.getProgressPojo(), footer.getIndeterminatePojo());
        return panel;
    }

    @Test
    void itShowsTheTextAndThePercentOfTheFooter() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var footer = new Footer();
            var panel = follow(footer);
            assertEquals("Loading Image", title(panel).getText());

            footer.setFooterText("Downloading: 41%");
            footer.setProgress(41);
            assertEquals("Downloading: 41%", status(panel).getText());
            assertEquals(41, bar(panel).getValue());
            assertFalse(bar(panel).isIndeterminate());

            footer.setProgressIndeterminate();
            assertTrue(bar(panel).isIndeterminate());
        });
    }

    @Test
    void aLongTextIsNotCutInTheFooter() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var footer = new Footer();
            var panel = follow(footer);
            var longText = "Loading the link: https://example.com/" + "folder/".repeat(60);
            footer.setFooterText(longText);
            for (int width : new int[]{300, 120, 500}) {
                var label = status(panel);
                label.setSize(width, 40);
                for (var listener : label.getComponentListeners()) {
                    listener.componentResized(null);
                }
                assertEquals(longText, footer.getStatusBarPojo().getValue());
            }
        });
    }

    @Test
    void itStopsWhenTheImageIsReady() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var footer = new Footer();
            int before = footer.getStatusBarPojo().getListeners().size();
            var panel = follow(footer);
            panel.setImage(new BufferedImage(20, 20, BufferedImage.TYPE_INT_RGB), true);
            footer.setFooterText("Analyzing");
            assertNotEquals("Analyzing", status(panel).getText());
            assertEquals(before, footer.getStatusBarPojo().getListeners().size());
        });
    }

    private InvestigationTab load(Path file) throws Exception {
        var tab = new InvestigationTab[1];
        SwingUtilities.invokeAndWait(() -> {
            tab[0] = new InvestigationTab(file);
            tab[0].startLoad();
            assertTrue(bar(field(tab[0], "originalImage", ImagePreviewPanel.class)).isIndeterminate());
        });
        long limit = System.currentTimeMillis() + 10_000;
        while (tab[0].isBusy() && System.currentTimeMillis() < limit) {
            Thread.sleep(20);
        }
        return tab[0];
    }

    @Test
    void aFileWithAnErrorDoesNotLoadForever() throws Exception {
        var tab = load(Files.writeString(folder.resolve("text.png"), "only text"));
        SwingUtilities.invokeAndWait(() -> {
            var panel = field(tab, "originalImage", ImagePreviewPanel.class);
            assertEquals("The image could not be loaded", title(panel).getText());
            assertFalse(bar(panel).isVisible());
            assertFalse(bar(panel).isIndeterminate());
        });
    }

    @Test
    void aGoodFileShowsItsImage() throws Exception {
        var file = folder.resolve("good.png");
        assertTrue(ImageIO.write(new BufferedImage(40, 40, BufferedImage.TYPE_3BYTE_BGR), "png", file.toFile()));
        var tab = load(file);
        SwingUtilities.invokeAndWait(() -> assertNotNull(field(tab, "originalImage", ImagePreviewPanel.class).getImage()));
    }
}
