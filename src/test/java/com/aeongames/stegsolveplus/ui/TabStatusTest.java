/*
 * Copyright © 2027 Eduardo Vindas.
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package com.aeongames.stegsolveplus.ui;

import com.aeongames.stegsolveplus.ui.tabcomponents.JStegnoTabbedPane;
import com.aeongames.stegsolveplus.ui.tabcomponents.Tab;
import com.aeongames.stegsolveplus.ui.tabcomponents.TabClose;
import com.aeongames.stegsolveplus.ui.tabcomponents.TabStatus;
import java.awt.image.BufferedImage;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import javax.imageio.ImageIO;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.*;

class TabStatusTest {

    private static final class Pane extends JStegnoTabbedPane {

        void moveTab(int from, int to) {
            transferTab(from, to);
        }
    }

    @TempDir
    private Path folder;
    private final Pane pane = inWindow(Pane::new);

    private static <T> T inWindow(Callable<T> action) {
        var task = new FutureTask<>(action);
        SwingUtilities.invokeLater(task);
        return assertDoesNotThrow(() -> task.get());
    }

    private Path image(String name) throws Exception {
        var file = folder.resolve(name);
        assertTrue(ImageIO.write(new BufferedImage(40, 40, BufferedImage.TYPE_3BYTE_BGR), "png", file.toFile()));
        return file;
    }

    /**
     * Adds a tab, and checks that it shows that it is working.
     */
    private InvestigationTab add(Path file) {
        return inWindow(() -> {
            var tab = new InvestigationTab(file);
            pane.add(tab);
            tab.startLoad();
            assertSign(TabStatus.WORKING, pane.indexOfComponent(tab));
            return tab;
        });
    }

    private InvestigationTab addAndLoad(Path file) throws Exception {
        var tab = add(file);
        waitFor(tab);
        return tab;
    }

    private static void waitFor(InvestigationTab tab) throws InterruptedException {
        long limit = System.currentTimeMillis() + 20_000;
        while (inWindow(tab::isBusy) && System.currentTimeMillis() < limit) {
            Thread.sleep(20);
        }
        assertFalse(inWindow(tab::isBusy), "the tab is still busy");
    }

    private boolean isMoving() {
        return assertDoesNotThrow(() -> {
            var timer = JStegnoTabbedPane.class.getDeclaredField("signTimer");
            timer.setAccessible(true);
            return ((Timer) timer.get(pane)).isRunning();
        });
    }

    private static int[] paint(TabStatus status) {
        var image = new BufferedImage(status.getIconWidth(), status.getIconHeight(), BufferedImage.TYPE_INT_ARGB);
        var graphics = image.createGraphics();
        status.paintIcon(null, graphics, 0, 0);
        graphics.dispose();
        return image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth());
    }

    /**
     * Call it in the thread of the window.
     */
    private void assertSign(TabStatus expected, int index) {
        assertEquals(expected, ((Tab) pane.getComponentAt(index)).getStatus());
        assertEquals(expected, ((TabClose) pane.getTabComponentAt(index)).getIcon());
        boolean someWork = false;
        for (int i = 0; i < pane.getTabCount(); i++) {
            someWork |= ((Tab) pane.getComponentAt(i)).getStatus() == TabStatus.WORKING;
        }
        assertEquals(someWork, isMoving(), "the signs move only while a tab is working");
        assertTrue(pane.getToolTipTextAt(index).endsWith("(" + expected.getDescription() + ")"), pane.getToolTipTextAt(index));
    }

    private void checkSign(TabStatus expected, int index) {
        inWindow(() -> {
            assertSign(expected, index);
            return null;
        });
    }

    @Test
    void aGoodImageIsReadyAfterTheLoadAndAfterTheAnalysis() throws Exception {
        var tab = addAndLoad(image("good.png"));
        checkSign(TabStatus.READY, 0);
        inWindow(() -> {
            tab.startAnalysis();
            assertSign(TabStatus.WORKING, 0);
            return null;
        });
        waitFor(tab);
        checkSign(TabStatus.READY, 0);
    }

    @Test
    void aDamagedFileShowsTheErrorAlsoIfItsTabIsNotOpen() throws Exception {
        var wrong = add(Files.writeString(folder.resolve("text.png"), "only text"));
        var good = addAndLoad(image("good.png"));
        inWindow(() -> {
            pane.setSelectedComponent(good);
            return null;
        });
        waitFor(wrong);
        checkSign(TabStatus.ERROR, 0);
        checkSign(TabStatus.READY, 1);
    }

    @Test
    void aTextThatCannotBeReadIsAnError() throws Exception {
        var file = image("good.png");
        var tab = addAndLoad(file);
        Files.delete(file);
        inWindow(() -> {
            tab.analyzeText();
            return null;
        });
        waitFor(tab);
        checkSign(TabStatus.ERROR, 0);
        image("good.png");
        inWindow(() -> {
            tab.analyzeText();
            return null;
        });
        waitFor(tab);
        checkSign(TabStatus.READY, 0);
    }

    @Test
    void theSignMovesWithItsTab() throws Exception {
        addAndLoad(Files.writeString(folder.resolve("text.png"), "only text"));
        addAndLoad(image("good.png"));
        inWindow(() -> {
            pane.moveTab(0, 2);
            assertEquals("1.good.png", pane.getTitleAt(0));
            assertSign(TabStatus.READY, 0);
            assertSign(TabStatus.ERROR, 1);
            return null;
        });
    }

    @ParameterizedTest
    @CsvSource({
        "https://example.com/folder/photo.png, photo.png",
        "https://example.com/photo.png?size=large, photo.png",
        "https://example.com/folder/, example.com",
        "https://example.com, example.com"
    })
    void theTitleOfALinkIsTheNameOfTheFile(URI link, String title) {
        assertEquals(title, inWindow(() -> {
            var tab = new InvestigationTab(link.toURL());
            tab.setTabID(-1);
            return tab.getTitle();
        }));
    }

    @Test
    void onlyTheSignOfTheWorkTurns() throws Exception {
        for (var status : TabStatus.values()) {
            var before = paint(status);
            Thread.sleep(250);
            assertEquals(status != TabStatus.WORKING, Arrays.equals(before, paint(status)), status.name());
        }
    }

    @Test
    void theMovementStopsIfTheTabIsClosedWhileItWorks() throws Exception {
        var tab = addAndLoad(image("a.png"));
        inWindow(() -> {
            tab.setBusy();
            assertTrue(isMoving());
            pane.removeTabAt(0);
            assertFalse(isMoving());
            return null;
        });
    }

    @Test
    void aClosedTabDoesNotChangeTheOtherOnes() throws Exception {
        var closed = addAndLoad(image("a.png"));
        addAndLoad(Files.writeString(folder.resolve("text.png"), "only text"));
        inWindow(() -> {
            int before = closed.getPropertyChangeListeners(Tab.STATUS_PROPERTY).length;
            pane.removeTabAt(0);
            assertEquals(before - 1, closed.getPropertyChangeListeners(Tab.STATUS_PROPERTY).length);
            closed.setBusy();
            assertSign(TabStatus.ERROR, 0);
            return null;
        });
    }
}
