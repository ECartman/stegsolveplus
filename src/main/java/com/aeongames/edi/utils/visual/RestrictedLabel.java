/*
 *
 * Copyright © 2026 Eduardo Vindas.
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 */
package com.aeongames.edi.utils.visual;

import com.aeongames.edi.utils.text.LabelText;
import javax.swing.JLabel;

/**
 * A label that shows only the part of the text that fits, but it remembers all
 * of it. So a bind never writes the short text back.
 */
public class RestrictedLabel extends JLabel {

    private final int defaultWidth;
    private String longText;

    /**
     * @param defaultWidth the width to use while the label is not on the screen
     */
    public RestrictedLabel(int defaultWidth) {
        this.defaultWidth = defaultWidth;
        addComponentListener(new java.awt.event.ComponentAdapter() {
            @Override
            public void componentResized(java.awt.event.ComponentEvent evt) {
                setText(longText);
            }
        });
    }

    @Override
    public final void setText(String text) {
        longText = text;
        super.setText(LabelText.getTrimmedToComponentSize(text, this, defaultWidth));
    }

    @Override
    public String getText() {
        return longText;
    }
}
