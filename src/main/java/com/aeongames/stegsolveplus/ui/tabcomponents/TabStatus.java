/*
 * Copyright © 2027 Eduardo Vindas.
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package com.aeongames.stegsolveplus.ui.tabcomponents;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import javax.swing.Icon;

/**
 * The status of a tab. Each one is also the sign for the title of the tab. The
 * signs have different shapes, so they do not depend only on the color.
 */
public enum TabStatus implements Icon {
    /**
     * It loads or analyzes something. The sign is an open blue circle
     * that turns. The pane must paint it again to show the movement.
     */
    WORKING("Working", new Color(0x5AA9FF)) {
        @Override
        void paintSign(Graphics2D g2) {
            //The time gives the position, so all the signs turn together, also if a paint is late.
            long millis = System.nanoTime() / 1_000_000 % TURN_MILLIS;
            g2.draw(new Arc2D.Float(2, 2, 10, 10, 90 - 360f * millis / TURN_MILLIS, 270, Arc2D.OPEN));
        }
    },
    /**
     * The work ended well. The sign is a green check mark.
     */
    READY("Ready", new Color(0x4CC38A)) {
        @Override
        void paintSign(Graphics2D g2) {
            var check = new Path2D.Float();
            check.moveTo(2, 7.5);
            check.lineTo(5.5, 11);
            check.lineTo(12, 3.5);
            g2.draw(check);
        }
    },
    /**
     * There was an error. The sign is a red circle with an exclamation mark.
     */
    ERROR("There was an error", new Color(0xE5484D)) {
        @Override
        void paintSign(Graphics2D g2) {
            g2.fill(new Ellipse2D.Float(0.5f, 0.5f, 13, 13));
            g2.setColor(Color.WHITE);
            g2.fill(new Ellipse2D.Float(6, 9.5f, 2, 2));
            g2.fillRect(6, 3, 2, 5);
        }
    };

    private static final int SIGN_SIZE = 14;
    /**
     * How long a complete turn of the sign takes.
     */
    private static final int TURN_MILLIS = 1000;
    /**
     * The space between the sign and the title.
     */
    private static final int GAP = 4;

    private final String description;
    private final Color color;

    private TabStatus(String description, Color color) {
        this.description = description;
        this.color = color;
    }

    /**
     * Draws the sign, from the position 0,0 to {@link #SIGN_SIZE}.
     *
     * @param g2 it already has the color of the status.
     */
    abstract void paintSign(Graphics2D g2);

    /**
     * Returns the text that explains the sign to the user.
     *
     * @return a short text, for example "Ready".
     */
    public String getDescription() {
        return description;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void paintIcon(Component c, Graphics g, int x, int y) {
        var g2 = (Graphics2D) g.create();
        g2.translate(x, y);
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g2.setStroke(new BasicStroke(2, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.setColor(color);
        paintSign(g2);
        g2.dispose();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public int getIconWidth() {
        return SIGN_SIZE + GAP;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public int getIconHeight() {
        return SIGN_SIZE;
    }
}
