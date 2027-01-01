/* 
 * Copyright © 2027 Eduardo Vindas.
 * 
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package com.aeongames.stegsolveplus.ui;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.Timer;

/**
 * Tells the user that the program is searching a drop or the clipboard. It is
 * visible only if the search is slow, because a message that appears and
 * disappears immediately is annoying.
 * <p>
 * Use it only in the thread of the window (EDT).
 */
final class SearchBar extends JPanel {

    /**
     * A search that is faster than this does not show the bar.
     */
    static final int DELAY_MILLIS = 300;
    private static final Color LINE_COLOR = new Color(95, 98, 110);

    private final JProgressBar progress = new JProgressBar();
    private final JLabel waiting = new JLabel();
    private final Timer delay;

    /**
     * Creates a bar that is not visible.
     */
    SearchBar() {
        super(new FlowLayout(FlowLayout.LEADING, 12, 7));
        setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, LINE_COLOR));
        progress.setPreferredSize(new Dimension(220, 14));
        add(new JLabel("Searching for images..."));
        add(progress);
        add(waiting);
        setVisible(false);
        delay = new Timer(DELAY_MILLIS, evt -> showBar(true));
        delay.setRepeats(false);
    }

    /**
     * Updates the bar. Call it each time that a search starts or ends.
     *
     * @param searches how many did not end yet. Only one of them works, and the
     * others wait for their turn.
     */
    void update(int searches) {
        waiting.setText(searches > 1 ? String.format("%d more waiting", searches - 1) : "");
        if (searches <= 0) {
            delay.stop();
            showBar(false);
        } else if (!isVisible() && !delay.isRunning()) {
            delay.start();
        }
    }

    private void showBar(boolean isShown) {
        //a hidden progress bar must not use the processor.
        progress.setIndeterminate(isShown);
        setVisible(isShown);
    }
}
