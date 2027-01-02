/* 
 *  Copyright © 2024,2027 Eduardo Vindas.
 *  
 *  This Source Code Form is subject to the terms of the Mozilla Public
 *  License, v. 2.0. If a copy of the MPL was not distributed with this
 *  file, You can obtain one at https://mozilla.org/MPL/2.0/.
 * 
 */
package com.aeongames.edi.utils.visual;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import java.awt.geom.Line2D;
import java.util.Objects;
import javax.swing.AbstractButton;
import javax.swing.JButton;

/**
 * A simple "close button". It draws a normal empty JButton and adds an "X",
 * which changes to the configured color (red by default) when the mouse is over
 * it.
 *
 * @author Eduardo V
 */
public class SimpleCloseButton extends JButton {

    /**
     * The colors of the "X", when it is idle and when the mouse is over it.
     */
    private Color xColor = null, xRolloverColor = null;
    protected static final float GAP = 3.3f;
    private final static MouseListener buttonMouseListener = new MouseAdapter() {
        @Override
        public void mouseEntered(MouseEvent e) {
            if (e.getComponent() instanceof AbstractButton button) {
                button.setBorderPainted(true);
            }
        }

        @Override
        public void mouseExited(MouseEvent e) {
            if (e.getComponent() instanceof AbstractButton button) {
                button.setBorderPainted(false);
            }
        }
    };

    /**
     * Creates a new SimpleCloseButton.
     */
    public SimpleCloseButton() {
        xColor = javax.swing.UIManager.getColor("Button.foreground");
        xRolloverColor = Color.RED;
        setContentAreaFilled(false);
        setBorderPainted(false);
        addMouseListener(buttonMouseListener);
        setRolloverEnabled(true);
    }

    /**
     * Changes the color of the "X" when it is drawn. If the provided value is
     * null, it uses the default color of the UIManager for "Button.foreground".
     *
     * @param newColor the new color, or null to use the default of the UI.
     */
    public void setXColor(Color newColor) {
        xColor = Objects.requireNonNullElse(newColor, javax.swing.UIManager.getColor("Button.foreground"));
    }

    /**
     * Changes the color of the "X" when the mouse is over it. If the provided
     * value is null, it uses the default color of the UIManager for
     * "Button.foreground".
     *
     * @param newRollColor the new color, or null to use the default of the UI.
     */
    public void setXRolloverColor(Color newRollColor) {
        xRolloverColor = Objects.requireNonNullElse(newRollColor, Color.RED);
    }

    //Paint the "X" after the rest of the button is drawn.
    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
//            Shift the image for pressed buttons (animate it slightly).
        if (getModel().isPressed()) {
            g2.setStroke(new BasicStroke(2));
            //g2.translate(1, 1);
        } else {
            g2.setStroke(new BasicStroke(3));
        }
        g2.setColor(xColor);
        if (getModel().isRollover()) {
            g2.setColor(xRolloverColor);
        }
        var init = 0f + GAP;
        var preferredSize = getWidth() - GAP;
        g2.draw(new Line2D.Float(init, init, preferredSize, preferredSize));
        g2.draw(new Line2D.Float(preferredSize, init, init, preferredSize));
        g2.dispose();

    }
}
