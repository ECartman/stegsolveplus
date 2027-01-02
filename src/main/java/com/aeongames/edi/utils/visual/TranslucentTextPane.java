/*
 *  Copyright © 2008-2027 Eduardo Vindas.
 *  
 *  This Source Code Form is subject to the terms of the Mozilla Public
 *  License, v. 2.0. If a copy of the MPL was not distributed with this
 *  file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package com.aeongames.edi.utils.visual;

import java.awt.Color;
import java.awt.Graphics;
import javax.swing.JTextPane;

/**
 *
 * @author  Eduardo Vindas
 */
public class TranslucentTextPane extends JTextPane{
  
    public static final int DEFAULTARC = 0;
    public static final int DEFTRANSPARENCY = 200;
    private int arcWidth = DEFAULTARC, arcHeight = DEFAULTARC;
    private int transparency = DEFTRANSPARENCY;

    public TranslucentTextPane() {
        super();
        super.setOpaque(false);
        setcolor(getBackground());
    }

    @Override
    protected void paintComponent(Graphics g) {
        Color temp = g.getColor();
        var ppColor = new Color(temp.getRGB()|DEFTRANSPARENCY<<24, true);
        g.setColor(ppColor);
        g.fillRoundRect(0, 0, this.getWidth(), this.getHeight(), arcWidth, arcHeight);
        g.setColor(temp);
        temp = null;
        super.paintComponent(g);
//        g.dispose();
    }

    public void setUniformArc(int arc) {
        if (arc > 0) {
            arcWidth = arcHeight = arc;
        }
    }

    public void setPanelTransparency(int newTransparency) {
        if (newTransparency >= 0 && newTransparency <= 255) {
            transparency = newTransparency;
        }
        repaint();
    }

    public int getPanelAlpha() {
        return transparency;
    }

    /**
     * @param arcWidth the new arcWidth
     */
    public void setArcWidth(int arcWidth) {
        if (arcWidth > 0) {
            this.arcWidth = arcWidth;
        }
    }

    /**
     * @param arcHeight the new arcHeight
     */
    public void setArcHeight(int arcHeight) {
        if (arcHeight > 0) {
            this.arcHeight = arcHeight;
        }
    }

    /**
     * In the original implementation, this only changes a flag. Here, it makes
     * the panel completely opaque or completely transparent with the internal
     * alpha level. So it does not call the parent implementation, but the
     * result looks the same.
     *
     * @param isOpaque true for opaque, false for transparent
     */
    @Override
    public void setOpaque(boolean isOpaque) {
        if (isOpaque) {
            setPanelTransparency(255);
        } else {
            setPanelTransparency(0);
        }
    }

    public final void setcolor(Color col) {
        super.setBackground(col);
        this.repaint();
    }  
}
