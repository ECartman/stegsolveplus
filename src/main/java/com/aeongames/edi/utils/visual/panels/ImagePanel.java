/*
 * Copyright © 2008-2012,2024,2026 Eduardo Vindas.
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
 * a JPanel that support to display a background image on the panel itself.
 *
 * @author Eduardo Vindas
 */
public class ImagePanel extends javax.swing.JPanel {

    /**
     * whenever or not we should smooth the Image scaling
     */
    private boolean SmothPaint = true;
    /**
     * the policy to use to resize and or print the image the default is Scale
     * Small Only
     */
    private ImageScaleComponents ScalePolicy = ImageScaleComponents.SCALE_SMALL_ONLY;
    /**
     * the default image location we use on our Image panel when none is
     * provided.
     */
    static final String DEF_LOGO = "/com/aeongames/stegsolveplus/ui/pexels-photo-7319068.jpeg";

    private static WeakReference<Image> DefaultImageLoaded;
    /**
     * the image to be show or process.
     */
    private Image OriginalImage = null;
    /**
     * the image to be show or process.
     */
    private Image RenderImage;
    /**
     * the image transparency level.
     */
    private float translucent = 1.0f;
    /**
     * if the Texture paint enabled. this 2 settings allow us to know if the
     * texture should be repeated on X and or on Y axis
     */
    private boolean repeat_X = true, repeat_Y = true;
    /**
     * minimal transparency
     */
    private static final float MIN_TRANSPARENCY = 0.20f;

    /**
     * the Image Panel is a normal Swing panel that just change the way it draws
     * the background instead of the silly and boring color will draw a image
     * whenever is required or wanted to be implemented.
     */
    public ImagePanel() {
        readDefault();
        set();
    }

    /**
     * the Image Panel is a normal Swing panel that just change the way it draws
     * the background instead of the silly and boring color will draw a image
     * whenever is required or wanted to be implemented.
     *
     * @param todisplay
     */
    public ImagePanel(Image todisplay) {
        if (todisplay != null) {
            RenderImage = forDrawing(todisplay);
        } else {
            readDefault();
        }
        set();
    }

    /**
     * the Image Panel is a normal Swing panel that just change the way it draws
     * the background instead of the silly and boring color will draw a image
     * whenever is required or wanted to be implemented.
     *
     * @param todisplay
     * @param alpha
     */
    public ImagePanel(Image todisplay, float alpha) {
        if (todisplay != null) {
            RenderImage = forDrawing(todisplay);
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
     * so the panel draws a copy with 8 bits, and the provided image does not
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
     * sets the dimensions for this panel according to the image.
     */
    private void set() {
        java.awt.Dimension size = new java.awt.Dimension(RenderImage.getWidth(this), RenderImage.getHeight(this));
        setSize(size);
    }

    /**
     * configures the image to be printed as transparency on the panel if
     * required, otherwise just set the image.
     */
    private void config() {
        if (Objects.isNull(RenderImage)) {
            return;//nothing to config
        }
        if (translucent < MIN_TRANSPARENCY || translucent >= 1.0f) {
            return;
        }
        BufferedImage BuffOrigin;
        if (RenderImage instanceof BufferedImage providedBuffIma) {
            BuffOrigin = providedBuffIma;
        } else {
            BuffOrigin = ImageUtils.toBufferedImage(RenderImage);
        }
        /*done with checks BuffOrigin COULD be null here but if so the code SHOULD puke that is OK here. */
        if (BuffOrigin.getType() != BufferedImage.TRANSLUCENT) {
            var TransparentAppliedBuffer = new BufferedImage(BuffOrigin.getWidth(), BuffOrigin.getHeight(), BufferedImage.TRANSLUCENT);
            Graphics2D g2 = TransparentAppliedBuffer.createGraphics();
            g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, translucent));
            g2.drawImage(BuffOrigin, null, 0, 0);
            // let go of all system resources in this Graphics  
            g2.dispose();
            OriginalImage = RenderImage;
            RenderImage = TransparentAppliedBuffer;
        }
    }

    static synchronized Image LoadDefault() {
        //Java can remove the image of a weak reference at any time.
        Image image = DefaultImageLoaded == null ? null : DefaultImageLoaded.get();
        if (image == null) {
            var res = ImagePanel.class.getResource(DEF_LOGO);
            try {
                image = ImageIO.read(res);
            } catch (IOException ex) {
                image = java.awt.Toolkit.getDefaultToolkit().getImage(res);
            }
            DefaultImageLoaded = new WeakReference<>(image);
        }
        return image;
    }

    /**
     * read and sets the default image for the panel.
     */
    private void readDefault() {
        RenderImage = LoadDefault();
    }

    /**
     * sets the policy for resize the background image acceptable parameters
     * SCALE_ALWAYS SCALE_USE_ALL_SPACE SCALE_SMALL_ONLY
     *
     * @param policy the policy to use.
     * @throws IllegalArgumentException if a invalid parameter is sent
     */
    public void SetBackgroundPolicy(ImageScaleComponents policy) {
        Objects.requireNonNull(policy, "Invalid Policy");
        ScalePolicy = policy;
    }

    public final boolean setImage(Image img) {
        return changeImage(img);
    }

    /**
     * this method changes the image of the panel.
     *
     * @param todisplay the image to display
     * @return either true or false determine whenever or not the change were
     * successful or not if the image is the same as before this will return
     * false.
     */
    public final boolean changeImage(Image todisplay) {
        boolean result = false;
        if (todisplay == null) {
            if (Objects.nonNull(OriginalImage) && DefaultImageLoaded.get() != OriginalImage) {
                OriginalImage.flush();
            }
            OriginalImage = null;
            readDefault();
        } else {
            if ((Objects.nonNull(OriginalImage) && OriginalImage != todisplay)
                    || RenderImage != todisplay) {
                if (Objects.nonNull(RenderImage) && DefaultImageLoaded.get() != RenderImage) {
                    RenderImage.flush();
                }
                RenderImage = forDrawing(todisplay);
                if (Objects.nonNull(OriginalImage) && DefaultImageLoaded.get() != OriginalImage) {
                    OriginalImage.flush();
                }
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
     * returns the alpha Level of the Image that is printed on this panel.
     *
     * @return Alpha Level of the image Begin printed on this panel.
     */
    public final float getImageAlphaLevel() {
        return translucent;
    }

    /**
     * returns the default background for a image panel that is the Logo image.
     */
    protected final void returntodefault() {
        readDefault();
        if (Objects.nonNull(OriginalImage) && OriginalImage != DefaultImageLoaded.get()) {
            OriginalImage.flush();
        }
        OriginalImage = null;
        translucent = 1.0f;
        repaint();
    }

    /**
     * returns the current policy
     *
     * @return current policy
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

    public final void SmoothWhenScale(boolean smoth) {
        SmothPaint = smoth;
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        if (g instanceof Graphics2D g2d) {
            if (SmothPaint) {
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
            default:/*do the same as SCALE_SMALL_ONLY by default*/
            case SCALE_SMALL_ONLY:
                //meh lets set paint to size as default if somthing is wrong...
                paintToSize(g);
                break;
        }
    }

    /**
     * paints the image from size 1x1 to the image actual size that of course we
     * will respect the image ratio so the image will be show as it should with
     * not forced size also will center the image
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
     * paints the image from size 1x1 to whatever is possible without error (yet
     * unknown to me) use with caution also if the image is expanded to much
     * might eventually look... stretch... it respect the image ratio BTW
     */
    private void paintRespectRatio(Graphics g) {
        //ok now we want to keep the image ratio so lets try the new aproach
        int[] size = ImageUtils.keep_ratio_for_size(getWidth(), getHeight(), RenderImage);
        g.drawImage(RenderImage, size[2], size[3], size[0], size[1], this);
    }

    /**
     * sets the image on the panel but stretch to the PANEL size so this will
     * not respect the ratio will fill the hold panel.
     */
    private void paintDefault(Graphics g) {
        g.drawImage(RenderImage, 0, 0, getWidth(), getHeight(), this);
    }

    /**
     * draws the image all over the Panel as we want a textured Panel.
     *
     * @param g
     */
    private void paintsTexture(Graphics g) {
        if (!(RenderImage instanceof BufferedImage)) {
            OriginalImage = ImageUtils.toBufferedImage(RenderImage);
            RenderImage = OriginalImage;
        }
        Paint tempPaint = ((Graphics2D) g).getPaint();
        TexturePaint textpaint = new TexturePaint((BufferedImage) RenderImage, new Rectangle(0, 0, ((BufferedImage) RenderImage).getWidth(), ((BufferedImage) RenderImage).getHeight()));
        ((Graphics2D) g).setPaint(textpaint);
        int Xupto = getWidth();
        if (!repeat_X) {
            Xupto = ((BufferedImage) RenderImage).getWidth();
        }
        int yupto = getHeight();
        if (!repeat_Y) {
            yupto = ((BufferedImage) RenderImage).getHeight();
        }
        ((Graphics2D) g).fillRect(0, 0, Xupto, yupto);
        ((Graphics2D) g).setPaint(tempPaint);
    }

    /**
     * provides the image Dimension. the Dimensions are generated each time this
     * method is called.
     *
     * @return returns the Dimension of the underline image that is being
     * rendered.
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
