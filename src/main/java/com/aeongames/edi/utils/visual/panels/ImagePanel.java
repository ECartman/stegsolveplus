/*
 * Copyright © 2008-2012,2024,2026-2027 Eduardo Vindas.
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package com.aeongames.edi.utils.visual.panels;

import com.aeongames.edi.utils.visual.ImageScaleComponents;
import com.aeongames.edi.utils.visual.ImageUtils;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.awt.image.DataBuffer;
import java.awt.image.IndexColorModel;
import java.io.IOException;
import java.lang.ref.WeakReference;
import java.util.Objects;
import javax.imageio.ImageIO;

/**
 * A JPanel that can show an image as its background.
 *
 * @author Eduardo Vindas
 */
public class ImagePanel extends javax.swing.JPanel {

    /**
     * Whether the image is smoothed when it is scaled.
     */
    private boolean smoothPaint = true;
    /**
     * The policy to resize or paint the image. The default is to scale only to
     * a smaller size.
     */
    private ImageScaleComponents scalePolicy = ImageScaleComponents.SCALE_SMALL_ONLY;
    /**
     * The location of the default image, which is used when none is provided.
     */
    static final String DEF_LOGO = "/com/aeongames/stegsolveplus/ui/pexels-photo-7319068.jpeg";

    private static WeakReference<Image> defaultImageLoaded;
    /**
     * The image to show or process.
     */
    private Image originalImage = null;
    /**
     * The image to show or process.
     */
    private Image renderImage;
    /**
     * The transparency level of the image.
     */
    private float translucent = 1.0f;
    /**
     * If the texture is enabled, these 2 settings tell if it must be repeated
     * on the X axis or on the Y axis, or on both.
     */
    private boolean repeatX = true, repeatY = true;
    /**
     * The minimum transparency.
     */
    private static final float MIN_TRANSPARENCY = 0.20f;

    /**
     * An ImagePanel is a normal Swing panel that draws an image as its
     * background, instead of a boring color.
     */
    public ImagePanel() {
        readDefault();
        set();
    }

    /**
     * An ImagePanel is a normal Swing panel that draws an image as its
     * background, instead of a boring color.
     *
     * @param toDisplay the image to show
     */
    public ImagePanel(Image toDisplay) {
        if (toDisplay != null) {
            renderImage = forDrawing(toDisplay);
        } else {
            readDefault();
        }
        set();
    }

    /**
     * An ImagePanel is a normal Swing panel that draws an image as its
     * background, instead of a boring color.
     *
     * @param toDisplay the image to show
     * @param alpha the transparency level of the image
     */
    public ImagePanel(Image toDisplay, float alpha) {
        if (toDisplay != null) {
            renderImage = forDrawing(toDisplay);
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
     * Java draws the images with less than 8 bits for each pixel very slowly.
     * So the panel draws a copy with 8 bits, and the provided image does not
     * change.
     *
     * @return the copy, or the same image if it is fast to draw.
     */
    static Image forDrawing(Image source) {
        if (!(source instanceof BufferedImage image) || image.getType() != BufferedImage.TYPE_BYTE_BINARY) {
            return source;
        }
        var model = (IndexColorModel) image.getColorModel();
        var colors = new int[model.getMapSize()];
        model.getRGBs(colors);
        var copyModel = new IndexColorModel(8, colors.length, colors, 0, model.hasAlpha(), -1, DataBuffer.TYPE_BYTE);
        var copy = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_BYTE_INDEXED, copyModel);
        int[] row = null;
        for (int y = 0; y < image.getHeight(); y++) {
            row = image.getRaster().getPixels(0, y, image.getWidth(), 1, row);
            copy.getRaster().setPixels(0, y, image.getWidth(), 1, row);
        }
        return copy;
    }

    /**
     * Sets the dimensions of this panel to the ones of the image.
     */
    private void set() {
        java.awt.Dimension size = new java.awt.Dimension(renderImage.getWidth(this), renderImage.getHeight(this));
        setSize(size);
    }

    /**
     * Prepares the image with transparency if it is required. If not, it only
     * sets the image.
     */
    private void config() {
        if (Objects.isNull(renderImage)) {
            return;//There is nothing to prepare.
        }
        if (translucent < MIN_TRANSPARENCY || translucent >= 1.0f) {
            return;
        }
        BufferedImage buffOrigin;
        if (renderImage instanceof BufferedImage providedImage) {
            buffOrigin = providedImage;
        } else {
            buffOrigin = ImageUtils.toBufferedImage(renderImage);
        }
        /*
         * The checks are done. buffOrigin COULD be null here. Then the code
         * SHOULD fail, and that is OK.
         */
        if (buffOrigin.getType() != BufferedImage.TRANSLUCENT) {
            var transparentAppliedBuffer = new BufferedImage(buffOrigin.getWidth(), buffOrigin.getHeight(), BufferedImage.TRANSLUCENT);
            Graphics2D g2 = transparentAppliedBuffer.createGraphics();
            g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, translucent));
            g2.drawImage(buffOrigin, null, 0, 0);
            // Let go of all the system resources of this Graphics.
            g2.dispose();
            originalImage = renderImage;
            renderImage = transparentAppliedBuffer;
        }
    }

    /**
     * Returns the default image of the panels. It is kept in memory only while
     * somebody uses it.
     *
     * @return the image, which is the same one for all the panels.
     */
    public static synchronized Image loadDefault() {
        //Java can remove the image of a weak reference at any time.
        Image image = defaultImageLoaded == null ? null : defaultImageLoaded.get();
        if (image == null) {
            var res = ImagePanel.class.getResource(DEF_LOGO);
            try {
                image = ImageIO.read(res);
            } catch (IOException ex) {
                image = java.awt.Toolkit.getDefaultToolkit().getImage(res);
            }
            defaultImageLoaded = new WeakReference<>(image);
        }
        return image;
    }

    /**
     * Reads and sets the default image of the panel.
     */
    private void readDefault() {
        renderImage = loadDefault();
    }

    /**
     * Sets the policy to resize the background image. The accepted values are
     * SCALE_ALWAYS, SCALE_USE_ALL_SPACE and SCALE_SMALL_ONLY.
     *
     * @param policy the policy to use.
     * @throws IllegalArgumentException if the value is not valid
     */
    public void setBackgroundPolicy(ImageScaleComponents policy) {
        Objects.requireNonNull(policy, "Invalid policy");
        scalePolicy = policy;
    }

    public final boolean setImage(Image img) {
        return changeImage(img);
    }

    /**
     * Changes the image of the panel.
     *
     * @param toDisplay the image to show
     * @return true if the image was changed. If it is the same as before, it
     * returns false.
     */
    public final boolean changeImage(Image toDisplay) {
        boolean result = false;
        if (toDisplay == null) {
            if (Objects.nonNull(originalImage) && defaultImageLoaded.get() != originalImage) {
                originalImage.flush();
            }
            originalImage = null;
            readDefault();
        } else {
            if ((Objects.nonNull(originalImage) && originalImage != toDisplay)
                    || renderImage != toDisplay) {
                if (Objects.nonNull(renderImage) && defaultImageLoaded.get() != renderImage) {
                    renderImage.flush();
                }
                renderImage = forDrawing(toDisplay);
                if (Objects.nonNull(originalImage) && defaultImageLoaded.get() != originalImage) {
                    originalImage.flush();
                }
                originalImage = null;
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
        if (Objects.nonNull(originalImage) && originalImage != defaultImageLoaded.get()) {
            originalImage.flush();
        }
        originalImage = null;
        translucent = 1.0f;
        repaint();
    }

    /**
     * Returns the current policy.
     *
     * @return the current policy
     */
    public final ImageScaleComponents getBackgroundScalePolicy() {
        return scalePolicy;
    }

    public final void setRepeatX(boolean repeat) {
        repeatX = repeat;
    }

    public final void setRepeatY(boolean repeat) {
        repeatY = repeat;
    }

    public final void smoothWhenScale(boolean smooth) {
        smoothPaint = smooth;
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        if (g instanceof Graphics2D g2d) {
            if (smoothPaint) {
                g2d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                g2d.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
                g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
//          g2d.setRenderingHint(RenderingHints.KEY_RENDERING,
//                RenderingHints.VALUE_RENDER_QUALITY);
            } else {
                g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                        RenderingHints.VALUE_ANTIALIAS_OFF);
                g2d.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                        RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
            }
        }
        switch (scalePolicy) {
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
        if (renderImage.getWidth(null) > -1 && renderImage.getWidth(null) < getWidth() && renderImage.getHeight(null) < getHeight()) {
            int width = (getWidth() / 2) - renderImage.getWidth(null) / 2;
            int height = (getHeight() / 2) - renderImage.getHeight(null) / 2;
            g.drawImage(renderImage, width, height, renderImage.getWidth(null), renderImage.getHeight(null), this);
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
        int[] size = ImageUtils.keepRatioForSize(getWidth(), getHeight(), renderImage);
        g.drawImage(renderImage, size[2], size[3], size[0], size[1], this);
    }

    /**
     * Paints the image with the complete size of the PANEL. It does not keep
     * the aspect ratio, and it fills the whole panel.
     */
    private void paintDefault(Graphics g) {
        g.drawImage(renderImage, 0, 0, getWidth(), getHeight(), this);
    }

    /**
     * Draws the image over the whole panel, because we want a panel with a
     * texture.
     *
     * @param g the graphics to paint on
     */
    private void paintsTexture(Graphics g) {
        if (!(renderImage instanceof BufferedImage)) {
            originalImage = ImageUtils.toBufferedImage(renderImage);
            renderImage = originalImage;
        }
        Paint tempPaint = ((Graphics2D) g).getPaint();
        TexturePaint textPaint = new TexturePaint((BufferedImage) renderImage, new Rectangle(0, 0, ((BufferedImage) renderImage).getWidth(), ((BufferedImage) renderImage).getHeight()));
        ((Graphics2D) g).setPaint(textPaint);
        int xLimit = getWidth();
        if (!repeatX) {
            xLimit = ((BufferedImage) renderImage).getWidth();
        }
        int yLimit = getHeight();
        if (!repeatY) {
            yLimit = ((BufferedImage) renderImage).getHeight();
        }
        ((Graphics2D) g).fillRect(0, 0, xLimit, yLimit);
        ((Graphics2D) g).setPaint(tempPaint);
    }

    /**
     * Returns the dimensions of the image. They are calculated each time that
     * this method is called.
     *
     * @return the dimensions of the image that is painted.
     */
    public Dimension getImageSize() {
        if (renderImage != null) {
            return new Dimension(renderImage.getWidth(null) == -1 ? 0 : renderImage.getWidth(null),
                    renderImage.getHeight(null) == -1 ? 0 : renderImage.getHeight(null));
        } else {
            return new Dimension();
        }
    }
}
