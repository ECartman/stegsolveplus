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
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import javax.imageio.ImageIO;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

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

    /**
     * Call it in the thread of the window.
     */
    private void assertSign(TabStatus expected, int index) {
        assertEquals(expected, ((Tab) pane.getComponentAt(index)).getStatus());
        assertEquals(expected, ((TabClose) pane.getTabComponentAt(index)).getIcon());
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
