/*
 *  Copyright © 2008-2026 Eduardo Vindas.
 *  
 *  This Source Code Form is subject to the terms of the Mozilla Public
 *  License, v. 2.0. If a copy of the MPL was not distributed with this
 *  file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package com.aeongames.edi.utils.visual.panels;

import java.awt.Color;
import java.awt.Graphics;
import javax.swing.JPanel;

/**
 *
 * @author Eduardo Vindas
 */
public class TranslucentPanel extends JPanel {

    public static final int DEFAULTARC = 0;
    public static final short DEFTRANSPARENCY = 200;
    public static final short MIN_ALPHA = 0, MAX_ALPHA = 0xFF;
    public static final Color DEFAULT_COLOR = new Color(219, 229, 241, DEFTRANSPARENCY); //r,g,b,alpha
    private int arcWidth = DEFAULTARC,
            arcHeight = DEFAULTARC;
    private short alphaIntensity = DEFTRANSPARENCY;
    private Color ColorOverride = DEFAULT_COLOR;

    public TranslucentPanel() {
        super();
        super.setOpaque(false);
        setColor(getBackground());
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Color temp = g.getColor();
        g.setColor(ColorOverride);
        g.fillRoundRect(0, 0, this.getWidth(), this.getHeight(), arcWidth, arcHeight);
        g.setColor(temp);
    }

    public void setuniformarc(int arc) {
        if (arc > 0) {
            arcWidth = arcHeight = arc;
        }
    }

    public void setPanelTransparency(short NewTransparency) {
        if (NewTransparency >= MIN_ALPHA && NewTransparency <= MAX_ALPHA) {
            alphaIntensity = NewTransparency;
            setColor(ColorOverride);
        }
        repaint();
    }

    public short getpanelAlpha() {
        return alphaIntensity;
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
            setPanelTransparency(MAX_ALPHA);
        } else {
            setPanelTransparency(MIN_ALPHA);
        }
    }

    @Override
    public void setBackground(Color bg) {
        super.setBackground(bg);
        if (bg != null) {
            setColor(bg);
        } else {
            setColor(DEFAULT_COLOR);
        }
    }

    public final void setColor(Color col) {
        setColor(col, false);
    }

    public final void setColor(Color col, boolean UseColorAlpha) {
        if (col != null) {
            if (alphaIntensity == 0xFF && col.getAlpha() == 0xFF) {
                ColorOverride = col;
            }
            if (!UseColorAlpha) {
                var colorvalue = 0x00FFFFFF & col.getRGB();//strip alpha if any
                colorvalue = ((alphaIntensity & 0xFF) << 24) | colorvalue;
                ColorOverride = new Color(colorvalue, true);
            } else if (UseColorAlpha) {
                ColorOverride = col;
                alphaIntensity = (short) ColorOverride.getAlpha();
            }
            this.repaint();
        }
    }
}
