/* 
 * Copyright © 2027 Eduardo Vindas.
 * 
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package com.aeongames.stegsolveplus.ui;

import java.awt.Component;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import javax.swing.JLabel;
import javax.swing.JProgressBar;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Checks when the user can see that the program is looking for images.
 */
class ImageLookupBarTest {

    private static final int AFTER_DELAY = ImageLookupBar.DELAY_MILLIS + 250;
    private final ImageLookupBar bar = inWindow(ImageLookupBar::new);

    private static <T> T inWindow(Callable<T> action) {
        var task = new FutureTask<>(action);
        SwingUtilities.invokeLater(task);
        return assertDoesNotThrow(() -> task.get());
    }

    private void update(int searches) {
        inWindow(() -> {
            bar.update(searches);
            return null;
        });
    }

    private boolean isShown() {
        return inWindow(bar::isVisible);
    }

    private <T extends Component> List<T> find(Class<T> type) {
        return Arrays.stream(bar.getComponents()).filter(type::isInstance).map(type::cast).toList();
    }

    private String waitingText() {
        return inWindow(() -> find(JLabel.class).getLast().getText());
    }

    private boolean isMoving() {
        return inWindow(() -> find(JProgressBar.class).getFirst().isIndeterminate());
    }

    @Test
    void aSlowSearchShowsTheBarUntilItEnds() throws Exception {
        assertFalse(isShown());
        update(1);
        assertFalse(isShown());
        Thread.sleep(AFTER_DELAY);
        assertTrue(isShown());
        assertTrue(isMoving());
        assertEquals("", waitingText());
        update(0);
        assertFalse(isShown());
        assertFalse(isMoving());
    }

    @Test
    void aFastSearchNeverShowsTheBar() throws Exception {
        update(1);
        update(0);
        Thread.sleep(AFTER_DELAY);
        assertFalse(isShown());
        assertFalse(isMoving());
    }

    @Test
    void itTellsHowManyWait() throws Exception {
        update(1);
        update(2);
        update(3);
        Thread.sleep(AFTER_DELAY);
        assertTrue(isShown());
        assertEquals("2 more waiting", waitingText());
        update(2);
        assertTrue(isShown());
        assertEquals("1 more waiting", waitingText());
        update(1);
        assertTrue(isShown());
        assertEquals("", waitingText());
        update(0);
        assertFalse(isShown());
    }

    @Test
    void theNextSearchStartsTheDelayAgain() throws Exception {
        update(1);
        Thread.sleep(AFTER_DELAY);
        update(0);
        update(1);
        assertFalse(isShown());
        Thread.sleep(AFTER_DELAY);
        assertTrue(isShown());
        update(0);
    }

    @Test
    void onlyTheMessageIsCutInASmallWindow() {
        update(3);
        for (int width : new int[]{350, 1000}) {
            inWindow(() -> {
                bar.setSize(width, bar.getPreferredSize().height);
                bar.doLayout();
                return null;
            });
            var progress = find(JProgressBar.class).getFirst();
            var message = find(JLabel.class).getFirst();
            var waiting = find(JLabel.class).getLast();
            assertEquals(progress.getPreferredSize().width, progress.getWidth());
            assertEquals(waiting.getPreferredSize().width, waiting.getWidth());
            assertTrue(progress.getX() + progress.getWidth() < message.getX());
            assertTrue(message.getWidth() > 50);
            assertTrue(message.getX() + message.getWidth() < waiting.getX());
            assertTrue(waiting.getX() + waiting.getWidth() < width);
        }
        update(0);
    }
}
