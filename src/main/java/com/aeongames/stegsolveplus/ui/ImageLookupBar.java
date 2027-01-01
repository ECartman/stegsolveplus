/* 
 * Copyright © 2027 Eduardo Vindas.
 * 
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package com.aeongames.stegsolveplus.ui;

import com.aeongames.edi.utils.visual.RestrictedLabel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.Timer;

/**
 * Tells the user that the program is looking for images in a drop or in the
 * clipboard. It is visible only if that is slow, because a message that appears
 * and disappears immediately is annoying.
 * <p>
 * It ends before the tabs open. Each tab shows the status of its own download.
 * <p>
 * Use it only in the thread of the window (EDT).
 */
final class ImageLookupBar extends JPanel {

    /**
     * A search that is faster than this does not show the bar.
     */
    static final int DELAY_MILLIS = 300;
    private static final Color LINE_COLOR = new Color(95, 98, 110);
    /**
     * The important part is first, because the end is cut in a small window.
     */
    private static final String MESSAGE = "Looking for images to open... This can take a while with a long text or a network folder.";

    private final JProgressBar progress = new JProgressBar();
    private final JLabel waiting = new JLabel();
    private final Timer delay;

    /**
     * Creates a bar that is not visible.
     */
    ImageLookupBar() {
        super(new BorderLayout(12, 0));
        setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, LINE_COLOR),
                BorderFactory.createEmptyBorder(7, 12, 7, 12)));
        progress.setPreferredSize(new Dimension(120, 14));
        var message = new RestrictedLabel(500);
        message.setText(MESSAGE);
        message.setToolTipText(MESSAGE);
        add(progress, BorderLayout.LINE_START);
        add(message, BorderLayout.CENTER);
        add(waiting, BorderLayout.LINE_END);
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
