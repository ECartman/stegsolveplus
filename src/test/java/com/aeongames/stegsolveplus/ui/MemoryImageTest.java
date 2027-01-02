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

import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.function.Supplier;
import javax.imageio.ImageIO;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.text.JTextComponent;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Opens images that have no file and no link.
 */
@Timeout(30)
class MemoryImageTest {

    private static BufferedImage image() {
        var image = new BufferedImage(20, 10, BufferedImage.TYPE_INT_ARGB);
        image.setRGB(3, 4, 0x80123456);
        return image;
    }

    private static InvestigationTab open(Supplier<InvestigationTab> create) throws Exception {
        var tab = new InvestigationTab[1];
        SwingUtilities.invokeAndWait(() -> {
            tab[0] = create.get();
            tab[0].startLoad();
        });
        waitFor(tab[0]);
        return tab[0];
    }

    private static void waitFor(InvestigationTab tab) throws Exception {
        do {
            Thread.sleep(50);
        } while (tab.isBusy());
        SwingUtilities.invokeAndWait(() -> {
        });
    }

    private static Object field(InvestigationTab tab, String name) throws Exception {
        var field = InvestigationTab.class.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(tab);
    }

    private static String text(InvestigationTab tab, String name) throws Exception {
        for (int i = 0; i < 100 && ((JTextComponent) field(tab, name)).getText().isEmpty(); i++) {
            Thread.sleep(20);
        }
        return ((JTextComponent) field(tab, name)).getText();
    }

    private static String footer(InvestigationTab tab) throws Exception {
        return ((Footer) field(tab, "pFooter")).getStatusBarPojo().getValue();
    }

    private static BufferedImage shown(InvestigationTab tab) throws Exception {
        return (BufferedImage) ((ImagePreviewPanel) field(tab, "originalImage")).getImage();
    }

    @Test
    void pixelsHaveNoMetadataAndNoText() throws Exception {
        var tab = open(() -> new InvestigationTab("Image 1", image()));
        assertEquals(0x80123456, shown(tab).getRGB(3, 4));
        assertTrue(text(tab, "txtMetadata").startsWith("This image has only pixels"));
        SwingUtilities.invokeAndWait(tab::analyzeText);
        assertFalse(tab.isBusy());
        assertEquals("This image has only pixels. There is no text of a file to read.", footer(tab));
        assertNull(tab.getImageResource());
        assertEquals("This image has no file and no link to open.", footer(tab));
        SwingUtilities.invokeAndWait(tab::startAnalysis);
        waitFor(tab);
        assertEquals("The analysis finished: Image 1", footer(tab));
    }

    @Test
    void aFileInMemoryHasMetadataAndText() throws Exception {
        var out = new ByteArrayOutputStream();
        assertTrue(ImageIO.write(image(), "png", out));
        out.write("hidden message".getBytes(StandardCharsets.US_ASCII));
        var tab = open(() -> new InvestigationTab("Image 2", out.toByteArray()));
        assertEquals(0x80123456, shown(tab).getRGB(3, 4));
        assertTrue(text(tab, "txtMetadata").contains("Image Width"));
        SwingUtilities.invokeAndWait(tab::analyzeText);
        waitFor(tab);
        assertTrue(text(tab, "txtFileText01").contains("hidden message"));
        assertNull(tab.getImageResource());
    }

    @Test
    void dataThatIsNotAnImageShowsTheError() throws Exception {
        var tab = open(() -> new InvestigationTab("Image 3", "not an image".getBytes(StandardCharsets.US_ASCII)));
        assertTrue(footer(tab).startsWith("The analysis finished with errors. IOException: This is not an image"), footer(tab));
    }

    @Test
    void anotherFileOrLinkIsNotTheSameImage() throws Exception {
        var tab = open(() -> new InvestigationTab("Image 1", image()));
        assertFalse(tab.isAnalyzing(Path.of("Image 1")));
        assertFalse(tab.isAnalyzing(URI.create("https://example.com/Image").toURL()));
    }

    @Test
    void theReadOnlyBoxDoesNotStopTheShortcut() throws Exception {
        var tab = open(() -> new InvestigationTab("Image 1", image()));
        var box = (JTextComponent) field(tab, "txtMetadata");
        var action = box.getInputMap().get(KeyStroke.getKeyStroke(KeyEvent.VK_V, InputEvent.CTRL_DOWN_MASK));
        assertNull(box.getActionMap().get(action));
    }
}
