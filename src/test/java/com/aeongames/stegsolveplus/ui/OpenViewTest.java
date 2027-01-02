/*
 *
 * Copyright © 2027 Eduardo Vindas.
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package com.aeongames.stegsolveplus.ui;

import java.awt.image.BufferedImage;
import java.lang.ref.WeakReference;
import java.util.function.BooleanSupplier;
import javax.swing.JTabbedPane;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import static org.junit.jupiter.api.Assertions.*;

/**
 * A double click on a preview creates the complete view, and opens it in a tab.
 */
@Timeout(60)
class OpenViewTest {

    private static final int FIXED_TABS = 3;
    private InvestigationTab tab;
    private JTabbedPane tabs;

    @BeforeEach
    void loadAndAnalyze() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            tab = new InvestigationTab("test", new BufferedImage(1200, 900, BufferedImage.TYPE_3BYTE_BGR));
            tab.startLoad();
        });
        waitUntil(() -> !tab.isBusy());
        SwingUtilities.invokeAndWait(tab::startAnalysis);
        waitUntil(() -> !tab.isBusy());
        tabs = (JTabbedPane) field(tab, "analysisTabs");
    }

    private static Object field(Object owner, String name) throws Exception {
        var field = owner.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.get(owner);
    }

    private static void waitUntil(BooleanSupplier condition) throws Exception {
        for (int i = 0; i < 400 && !condition.getAsBoolean(); i++) {
            Thread.sleep(25);
        }
        SwingUtilities.invokeAndWait(() -> assertTrue(condition.getAsBoolean()));
    }

    private void open(String... titles) throws Exception {
        var method = InvestigationTab.class.getDeclaredMethod("openView", String.class);
        method.setAccessible(true);
        SwingUtilities.invokeAndWait(() -> {
            for (var title : titles) {
                assertDoesNotThrow(() -> method.invoke(tab, title));
            }
        });
    }

    private String footer() {
        return assertDoesNotThrow(() -> ((Footer) field(tab, "pFooter")).getStatusBarPojo().getValue());
    }

    @Test
    void eachViewHasOnlyOneTab() throws Exception {
        open("Blue Bit 0", "Blue Bit 0", "Inverted Bits");
        waitUntil(() -> tabs.getTabCount() == FIXED_TABS + 2);
        SwingUtilities.invokeAndWait(() -> tabs.setSelectedIndex(0));
        open("Blue Bit 0");
        SwingUtilities.invokeAndWait(() -> assertEquals("Blue Bit 0", tabs.getTitleAt(tabs.getSelectedIndex())));
        Thread.sleep(200);
        SwingUtilities.invokeAndWait(() -> assertEquals(FIXED_TABS + 2, tabs.getTabCount()));
    }

    @Test
    void theMemoryIsFreeAfterClosingTheView() throws Exception {
        open("Inverted Bits");
        waitUntil(() -> tabs.getTabCount() == FIXED_TABS + 1);
        var panel = tabs.getComponentAt(FIXED_TABS);
        var field = panel.getClass().getDeclaredField("renderImage");
        field.setAccessible(true);
        var image = new WeakReference<>((BufferedImage) field.get(panel));
        assertEquals(1200, image.get().getWidth());
        panel = null;
        SwingUtilities.invokeAndWait(() -> tabs.removeTabAt(FIXED_TABS));
        waitUntil(() -> {
            System.gc();
            return image.get() == null;
        });
    }

    @Test
    void anErrorShowsAMessageAndTheUserCanTryAgain() throws Exception {
        var analyst = field(tab, "analyst");
        var cache = analyst.getClass().getDeclaredField("imageCache");
        cache.setAccessible(true);
        var canvas = cache.get(analyst);
        cache.set(analyst, null); //The view needs it, so it fails.
        open("Inverted Bits");
        waitUntil(() -> footer().startsWith("Inverted Bits cannot be opened. NullPointerException"));
        cache.set(analyst, canvas);
        open("Inverted Bits");
        waitUntil(() -> footer().equals("Opened: Inverted Bits"));
    }

    @Test
    void nothingOpensAfterClosingTheImage() throws Exception {
        open("Inverted Bits");
        SwingUtilities.invokeAndWait(() -> tab.close(true));
        Thread.sleep(500);
        SwingUtilities.invokeAndWait(() -> assertTrue(tabs.getTabCount() <= FIXED_TABS + 1));
    }
}
