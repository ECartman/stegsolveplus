/*
 *  Copyright © 2024-2026 Eduardo Vindas.
 *  
 *  This Source Code Form is subject to the terms of the Mozilla Public
 *  License, v. 2.0. If a copy of the MPL was not distributed with this
 *  file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package com.aeongames.edi.utils.visual.panels;

import com.aeongames.edi.utils.visual.ImageScaleComponents;
import com.aeongames.edi.utils.visual.ImageUtils;
import java.awt.AlphaComposite;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.Paint;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.TexturePaint;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.Objects;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.imageio.ImageIO;

/**
 * A panel that draws an image over a background with levels of transparency. So
 * this panel can show an image while it is completely opaque, completely
 * transparent, or anything in between. It can also be painted as a "round
 * rectangle".
 *
 * @author Eduardo Vindas
 */
public class TranslucentImagedPanel extends TranslucentPanel {

    /**
     * The policy to resize or paint the image. The default is to scale only to
     * a smaller size.
     */
    private ImageScaleComponents ScalePolicy = ImageScaleComponents.SCALE_SMALL_ONLY;
    /**
     * The location of the default image, which is used when none is provided.
     */
    static final String DEF_LOGO = ImagePanel.DEF_LOGO;
    /**
     * The image to show or process.
     */
    private Image OriginalImage = null;
    /**
     * The image to show or process.
     */
    private Image RenderImage;
    /**
     * The transparency level of the image.
     */
    private float translucent = 1.0f;
    /**
     * If the texture is enabled, these 2 settings tell if it must be repeated
     * on the X axis or on the Y axis, or on both.
     */
    private boolean repeat_X = true, repeat_Y = true;
    /**
     * The minimum transparency.
     */
    private static final float MIN_TRANSPARENCY = 0f;

    /**
     * A TranslucentImagedPanel is a normal Swing panel with different levels of
     * transparency. It can also draw an image as its background, instead of a
     * boring color.
     */
    public TranslucentImagedPanel() {
        readDefault();
        set();
    }

    /**
     * A TranslucentImagedPanel is a normal Swing panel with different levels of
     * transparency. It can also draw an image as its background, instead of a
     * boring color.
     *
     * @param todisplay the image to draw over the color of the panel
     */
    public TranslucentImagedPanel(Image todisplay) {
        if (todisplay != null) {
            RenderImage = todisplay;
        } else {
            readDefault();
        }
        set();
    }

    /**
     * A TranslucentImagedPanel is a normal Swing panel with different levels of
     * transparency. It can also draw an image as its background, instead of a
     * boring color.
     *
     * @param todisplay the image to draw over the color of the panel
     * @param alpha a value between {@link #MIN_TRANSPARENCY} and {@code 1.0f}
     */
    public TranslucentImagedPanel(Image todisplay, float alpha) {
        if (todisplay != null) {
            RenderImage = todisplay;
        } else {
            readDefault();
        }
        if (alpha >= MIN_TRANSPARENCY && alpha < 1.0f) {
            translucent = alpha;
            config();
        }
        set();
    }

    /**
     * Sets the dimensions of this panel to the ones of the image.
     */
    private void set() {
        java.awt.Dimension size = new java.awt.Dimension(RenderImage.getWidth(this), RenderImage.getHeight(this));
        setSize(size);
    }

    /**
     * Prepares the image with transparency if it is required. If not, it only
     * sets the image.
     */
    private void config() {
        if (Objects.isNull(RenderImage)) {
            return;//There is nothing to prepare.
        }
        if (translucent < MIN_TRANSPARENCY || translucent > 1.0f) {
            return;
        }
        if(translucent == 1.0f && OriginalImage !=null){
            RenderImage = OriginalImage;
            return;
        }
        BufferedImage BuffOrigin;
        if (RenderImage instanceof BufferedImage providedBuffIma) {
            BuffOrigin = providedBuffIma;
        } else {
            BuffOrigin = ImageUtils.toBufferedImage(RenderImage);
        }
        /*
         * The checks are done. BuffOrigin COULD be null here. Then the code
         * SHOULD fail, and that is OK.
         */
        if (BuffOrigin.getType() != BufferedImage.TRANSLUCENT) {
            var TransparentAppliedBuffer = new BufferedImage(BuffOrigin.getWidth(), BuffOrigin.getHeight(), BufferedImage.TRANSLUCENT);
            Graphics2D g2 = TransparentAppliedBuffer.createGraphics();
            g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, translucent));
            g2.drawImage(BuffOrigin, null, 0, 0);
            // Let go of all the system resources of this Graphics.
            g2.dispose();
            OriginalImage = RenderImage;
            RenderImage = TransparentAppliedBuffer;
        }
    }

    /**
     * Reads and sets the default image of the panel.
     */
    private void readDefault() {
        try {
            this.RenderImage = ImageIO.read(this.getClass().getResource(DEF_LOGO));
        } catch (IOException ex) {
            try {
                this.RenderImage = java.awt.Toolkit.getDefaultToolkit().getImage(this.getClass().getResource(DEF_LOGO));
            } catch (Exception sub) {
                Logger.getLogger(TranslucentImagedPanel.class.getName()).log(Level.SEVERE, null, sub);
            }
        }
    }

    /**
     * Sets the policy to resize the background image. The accepted values
     * are:<br>
     * {@link ImageScaleComponents#SCALE_ALWAYS} <br>
     * {@link ImageScaleComponents#SCALE_USE_ALL_SPACE} <br>
     * {@link ImageScaleComponents#SCALE_SMALL_ONLY} <br>
     * {@link ImageScaleComponents#NO_SCALABLE_TEXTURE}
     *
     * @param policy the policy to use.
     * @throws IllegalArgumentException if the value is not valid
     */
    public void setBackgroundPolicy(ImageScaleComponents policy) {
        Objects.requireNonNull(policy, "Invalid policy");
        ScalePolicy = policy;
    }

    /**
     * Changes the image of the panel.
     *
     * @param todisplay the image to show
     * @return true if the image was changed. If it is the same as before, it
     * returns false.
     */
    public final boolean changeImage(Image todisplay) {
        boolean result = false;
        if (todisplay == null) {
            OriginalImage = null;
            readDefault();
        } else {
            if ((OriginalImage != null && OriginalImage != todisplay)
                    || RenderImage != todisplay) {
                RenderImage = todisplay;
                OriginalImage = null;
                config();
            }
            result = true;
        }
        repaint();
        return result;
    }

    public final void setImageTransparency(float transparency) {
        if (transparency >= MIN_TRANSPARENCY && transparency <= 1.0f) {
            translucent = transparency;
            config();
            repaint();
        }
    }

    /**
     * Returns the alpha level of the image that is painted on this panel.
     *
     * @return the alpha level of the image.
     */
    public final float getImageAlphaLevel() {
        return translucent;
    }

    /**
     * Returns the default background of an image panel, which is the logo.
     */
    protected final void returnToDefault() {
        readDefault();
        OriginalImage = null;
        translucent = 1.0f;
        repaint();
    }

    /**
     * Returns the current policy.
     *
     * @return the current policy
     */
    public final ImageScaleComponents getBackgroundScalePolicy() {
        return ScalePolicy;
    }

    public final void setRepeatX(boolean repeat) {
        repeat_X = repeat;
    }

    public final void setRepeatY(boolean repeat) {
        repeat_Y = repeat;
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        //We should add an option for this, instead of always applying it.
        if (g instanceof Graphics2D g2d) {
            g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON);
            g2d.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                    RenderingHints.VALUE_INTERPOLATION_BILINEAR);
//            g2d.setRenderingHint(RenderingHints.KEY_RENDERING,
//                RenderingHints.VALUE_RENDER_QUALITY);
        }
        switch (ScalePolicy) {
            case SCALE_ALWAYS:
                paintRespectRatio(g);
                break;
            case SCALE_USE_ALL_SPACE:
                paintDefault(g);
                break;
            case NO_SCALABLE_TEXTURE:
                paintsTexture(g);
                break;
            default:/* Do the same as SCALE_SMALL_ONLY by default. */
            case SCALE_SMALL_ONLY:
                //Use the default if something is wrong.
                paintToSize(g);
                break;
        }
    }

    /**
     * Paints the image in any size from 1x1 to its real size. We keep the
     * aspect ratio, so the image looks as it should. It is also centered.
     */
    private void paintToSize(Graphics g) {
        if (RenderImage.getWidth(null) > -1 && RenderImage.getWidth(null) < getWidth() && RenderImage.getHeight(null) < getHeight()) {
            int Width = (getWidth() / 2) - RenderImage.getWidth(null) / 2;
            int Height = (getHeight() / 2) - RenderImage.getHeight(null) / 2;
            g.drawImage(RenderImage, Width, Height, RenderImage.getWidth(null), RenderImage.getHeight(null), this);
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
        int[] size = ImageUtils.keep_ratio_for_size(getWidth(), getHeight(), RenderImage);
        g.drawImage(RenderImage, size[2], size[3], size[0], size[1], this);
    }

    /**
     * Paints the image with the complete size of the PANEL. It does not keep
     * the aspect ratio, and it fills the whole panel.
     */
    private void paintDefault(Graphics g) {
        g.drawImage(RenderImage, 0, 0, getWidth(), getHeight(), this);
    }

    /**
     * Draws the image over the whole panel, because we want a panel with a
     * texture.
     *
     * @param g the graphics to paint on
     */
    private void paintsTexture(Graphics g) {
        if (!(RenderImage instanceof BufferedImage)) {
            OriginalImage = ImageUtils.toBufferedImage(RenderImage);
            RenderImage = OriginalImage;
        }
        Paint tempPaint = ((Graphics2D) g).getPaint();
        TexturePaint textpaint = new TexturePaint((BufferedImage) RenderImage, new Rectangle(0, 0, ((BufferedImage) RenderImage).getWidth(), ((BufferedImage) RenderImage).getHeight()));
        if (g instanceof Graphics2D g2d) {
            g2d.setPaint(textpaint);
        }
        int Xupto = getWidth();
        if (!repeat_X) {
            Xupto = ((BufferedImage) RenderImage).getWidth();
        }
        int yupto = getHeight();
        if (!repeat_Y) {
            yupto = ((BufferedImage) RenderImage).getHeight();
        }
        if (g instanceof Graphics2D g2d) {
            g2d.fillRect(0, 0, Xupto, yupto);
            g2d.setPaint(tempPaint);
        }
    }

    /**
     * Returns the dimensions of the image. They are calculated each time that
     * this method is called.
     *
     * @return the dimensions of the image.
     */
    public Dimension getImageSize() {
        if (RenderImage != null) {
            return new Dimension(RenderImage.getWidth(null) == -1 ? 0 : RenderImage.getWidth(null),
                    RenderImage.getHeight(null) == -1 ? 0 : RenderImage.getHeight(null));
        } else {
            return new Dimension();
        }
    }
}
