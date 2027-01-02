/*
 *
 * Copyright © 2008-2027 Eduardo Vindas.
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package com.aeongames.edi.utils.visual.tabs;

import com.aeongames.edi.utils.visual.panels.ImagePanel;
import com.aeongames.edi.utils.visual.ImageScaleComponents;
import com.aeongames.edi.utils.visual.ImageUtils;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.RenderingHints;
import java.util.Objects;

/**
 * A component that lets the user switch between a group of components by
 * clicking on a tab with a given title and/or icon. See <a
 * href="https://docs.oracle.com/javase/tutorial/uiswing/components/tabbedpane.html">How
 * to Use Tabbed Panes</a>.
 * <br>
 * This version extends a normal {@link javax.swing.JTabbedPane}, and it shows an image when
 * the pane has no tabs.
 *
 * @author Eduardo V
 * @see javax.swing.JTabbedPane
 */
public class JImageTabPane extends javax.swing.JTabbedPane {

    //<editor-fold defaultstate="collapsed" desc="Variables">
    /**
     * The policy to resize or paint the image. The default is to scale only to
     * a smaller size.
     */
    private ImageScaleComponents scalePolicy = ImageScaleComponents.SCALE_SMALL_ONLY;
    /**
     * The image to show or process.
     */
    private Image img;
    //</editor-fold>

    //<editor-fold defaultstate="collapsed" desc="Constructors">
    /**
     * Creates a new JImageTabPane with the default logo. It also sets the
     * layout policy of the tabs to {@link
     * javax.swing.JTabbedPane#SCROLL_TAB_LAYOUT}.
     */
    public JImageTabPane() {
        super();
        img = ImagePanel.loadDefault();
        setSize(new Dimension(img.getWidth(null), img.getHeight(null)));
        this.setTabLayoutPolicy(javax.swing.JTabbedPane.SCROLL_TAB_LAYOUT);
    }

    /**
     * Creates a new JImageTabPane with the provided image. If the image is
     * null, it uses the default one. It also sets the layout policy of the tabs
     * to {@link javax.swing.JTabbedPane#SCROLL_TAB_LAYOUT}.
     *
     * @param toDisplay the {@link java.awt.Image} to show on the pane
     */
    public JImageTabPane(Image toDisplay) {
        super();
        img = toDisplay != null ? toDisplay : ImagePanel.loadDefault();
        setSize(new Dimension(img.getWidth(null), img.getHeight(null)));
        this.setTabLayoutPolicy(javax.swing.JTabbedPane.SCROLL_TAB_LAYOUT);
    }
    //</editor-fold>

    /**
     * {@inheritDoc}
     */
    @Override
    public void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g;
        var tmp = new RenderingHints(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        tmp.put(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BICUBIC);
//      tmp.put(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g2.setRenderingHints(tmp);
        if (this.getTabCount() == 0) {
            switch (scalePolicy) {
                case SCALE_ALWAYS:
                    paintRespectRatio(g);
                    break;
                case SCALE_USE_ALL_SPACE:
                    paintDefault(g);
                    break;
                default:
                case SCALE_SMALL_ONLY:
                    paintToSize(g);
                    break;
            }
        } else {
            setBackground(getBackground());
        }
    }

    /**
     * Sets the policy to resize the background image. It must be one of the
     * {@link ImageScaleComponents} values.
     *
     * @param policy the policy to use.
     * @throws NullPointerException if the parameter is null.
     * @see ImageScaleComponents
     */
    public void setBackgroundPolicy(ImageScaleComponents policy) {
        Objects.requireNonNull(policy, "Invalid policy");
        scalePolicy = policy;
    }

    /**
     * Returns the current policy.
     *
     * @return the scale policy
     */
    public ImageScaleComponents getBackgroundScalePolicy() {
        return scalePolicy;
    }

    /**
     * Changes the image to paint.
     *
     * @param toDisplay the image to show
     */
    protected void changeImage(Image toDisplay) {
        if (toDisplay != null) {
            this.img = toDisplay;
        }
    }

    /**
     * Paints the image in any size from 1x1 to its real size. We keep the
     * aspect ratio, so the image looks as it should. It is also centered.
     */
    private void paintToSize(Graphics g) {
        if (img.getWidth(null) > -1 && img.getWidth(null) < this.getWidth() && img.getHeight(null) < this.getHeight()) {
            int width = (this.getWidth() / 2) - img.getWidth(null) / 2;
            int height = (this.getHeight() / 2) - img.getHeight(null) / 2;
            g.drawImage(img, width, height, img.getWidth(null), img.getHeight(null), null);
        } else {
            paintRespectRatio(g);
        }
    }

    /**
     * Paints the image in any size from 1x1 to the largest that is possible.
     * Use it with caution: if the image is made too large, it may look
     * stretched. It keeps the aspect ratio.
     */
    private void paintRespectRatio(Graphics g) {
        //Keep the aspect ratio of the image.
        int[] size = ImageUtils.keepRatioForSize(this.getWidth(), this.getHeight(), img);
        g.drawImage(img, size[2], size[3], size[0], size[1], null);
    }

    /**
     * Paints the image with the complete size of the PANEL. It does not keep
     * the aspect ratio, and it fills the whole panel.
     */
    private void paintDefault(Graphics g) {
        g.drawImage(img, 0, 0, this.getWidth(), this.getHeight(), null);
    }
}
