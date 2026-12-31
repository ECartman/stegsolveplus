/*
 *  Copyright © 2008-2026 Eduardo Vindas.
 *  
 *  This Source Code Form is subject to the terms of the Mozilla Public
 *  License, v. 2.0. If a copy of the MPL was not distributed with this
 *  file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package com.aeongames.edi.utils.visual;

import java.awt.Color;
import java.awt.Graphics;
import javax.swing.JTextArea;

/**
 *
 * @author  Eduardo Vindas<cartman AeonGames.com>
 */
public class TranslucentTextArea extends JTextArea {

    public static final int DEFAULTARC = 0;
    public static final int DEFTRANSPARENCY = 200;
    public static final Color DEFCOL = new Color(219, 229, 241, DEFTRANSPARENCY); //r,g,b,alpha
    private int arcWidth = DEFAULTARC, arcHeight = DEFAULTARC;
    private Color ppColor = DEFCOL;
    private int transparency = DEFTRANSPARENCY;

    public TranslucentTextArea() {
        super();
        super.setOpaque(false);
        setcolor(getBackground());
    }

    @Override
    protected void paintComponent(Graphics g) {
        Color temp = g.getColor();
        g.setColor(ppColor);
        g.fillRoundRect(0, 0, this.getWidth(), this.getHeight(), arcWidth, arcHeight);
        g.setColor(temp);
        temp = null;
        super.paintComponent(g);
//        g.dispose();
    }

    public void setuniformarc(int arc) {
        if (arc > 0) {
            arcWidth = arcHeight = arc;
        }
    }

    public void setPanelTransparency(int NewTransparency) {
        if (NewTransparency >= 0 && NewTransparency <= 255) {
            transparency = NewTransparency;
            setcolor(ppColor);
        }
        repaint();
    }

    public int getpanelAlpha() {
        return transparency;
    }

    /**
     * @param arcWidth the arcWidth to set
     */
    public void setArcWidth(int arcWidth) {
        if (arcWidth > 0) {
            this.arcWidth = arcWidth;
        }
    }

    /**
     * @param arcHeight the arcHeight to set
     */
    public void setArcHeight(int arcHeight) {
        if (arcHeight > 0) {
            this.arcHeight = arcHeight;
        }
    }

    /**
     * unlike the original implementation on this case if you set opaque or not
     * will result in either begin completely opaque or complete transparent on
     * the internal alpha level. so it will not call the parent implementation.
     * however the result will appear to be the same
     *
     * @param isOpaque
     */
    @Override
    public void setOpaque(boolean isOpaque) {
        if (isOpaque) {
            setPanelTransparency(255);
        } else {
            setPanelTransparency(0);
        }
    }

    @Override
    public void setBackground(Color bg) {
        super.setBackground(bg);
        if (bg != null) {
            setcolor(bg);
        } else {
            setcolor(DEFCOL);
        }
    }

    public final void setcolor(Color col) {
        if (col != null) {
            int r = col.getRed();
            int g = col.getGreen();
            int b = col.getBlue();
            ppColor = new Color(r, g, b, transparency);
        }
        this.repaint();
    }
}
