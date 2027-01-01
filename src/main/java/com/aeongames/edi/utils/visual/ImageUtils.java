/*
 * Copyright 2008-2011,2024-2025 Eduardo Vindas
 * 
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
 /* Created on Oct 9, 2010 */
package com.aeongames.edi.utils.visual;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.awt.image.ColorModel;
import java.awt.image.PixelGrabber;
import java.util.Objects;
import java.util.Optional;
import javax.swing.ImageIcon;

/**
 *
 * @author Eduardo Vindas / cartman
 */
public class ImageUtils {

    // <editor-fold defaultstate="collapsed" desc="create empty image"> 
    /**
     * Creates a new BufferedImage that supports ARGB, with the same dimensions
     * as the original image, but with <strong>NO CONTENT</strong>.
     *
     * @return a new BufferedImage that supports ARGB (RGB + alpha)
     */
    public static BufferedImage createBIemptyCopy(Dimension dim) {
        return createBIemptyCopy(dim,BufferedImage.TYPE_INT_ARGB);
    }

    /**
     * Creates a new BufferedImage that supports RGB (NO ALPHA), with the same
     * dimensions as the original image.
     *
     * @return a new BufferedImage that supports RGB, but without an alpha
     * channel
     */
    public static BufferedImage createBINoAlphaemptyCopy(Dimension dim) {
        return createBIemptyCopy(dim,BufferedImage.TYPE_INT_RGB);
    }

    /**
     * Creates a new BufferedImage of the provided type (for example RGB, or
     * TYPE_BYTE_GRAY for gray scale) with the same dimensions as the original,
     * but with no content.
     *
     * @param type the type to use.
     * @return a new BufferedImage with the same dimensions as the original
     * @throws NullPointerException if the original image is null (it failed to
     * load)
     * @see ColorSpace
     * @see #TYPE_INT_RGB
     * @see #TYPE_INT_ARGB
     * @see #TYPE_INT_ARGB_PRE
     * @see #TYPE_INT_BGR
     * @see #TYPE_3BYTE_BGR
     * @see #TYPE_4BYTE_ABGR
     * @see #TYPE_4BYTE_ABGR_PRE
     * @see #TYPE_BYTE_GRAY
     * @see #TYPE_USHORT_GRAY
     * @see #TYPE_BYTE_BINARY
     * @see #TYPE_BYTE_INDEXED
     * @see #TYPE_USHORT_565_RGB
     * @see #TYPE_USHORT_555_RGB
     */
    public static BufferedImage createBIemptyCopy(Dimension dim, int type) {
        return new BufferedImage((int) dim.getWidth(), (int) dim.getHeight(), type);
    }
    // </editor-fold>

    /**
     * Calculates the size and the position to show an image inside a "box"
     * without changing its aspect ratio. We use the smallest scale, so the
     * complete image fits in the box.
     *
     * @param width the width of the container where the image will be placed
     * @param height the height of the container where the image will be placed
     * @param to_resize the image for which we calculate the ratio
     * @return an array of integers with these values: 0 = the width to use, 1 =
     * the height to use, 2 = the horizontal position of the image, 3 = the
     * vertical position of the image.
     */
    public static int[] keep_ratio_for_size(int width, int height, Image to_resize) {
        double scale = determineImageScale(to_resize.getWidth(null), to_resize.getHeight(null), width, height);
        var WidthToUse = (int) (to_resize.getWidth(null) * scale);
        var HeightToUse = (int) (to_resize.getHeight(null) * scale);
        WidthToUse = (WidthToUse < 1) ? 1 : WidthToUse;
        HeightToUse = (HeightToUse < 1) ? 1 : HeightToUse;
        var PositionForW = width / 2 - WidthToUse / 2;
        var PositionForH = height / 2 - HeightToUse / 2;
        return new int[]{WidthToUse, HeightToUse, PositionForW, PositionForH};
    }

    /**
     * Calculates the scale of the image. It returns the smallest of the two
     * scales.
     */
    private static double determineImageScale(int sourceWidth, int sourceHeight, int targetWidth, int targetHeight) {
        double scalex = (double) targetWidth / sourceWidth;
        double scaley = (double) targetHeight / sourceHeight;
        return Math.min(scalex, scaley);
    }

    /**
     * Converts an image into a BufferedImage. If the image is already a
     * BufferedImage, it returns the same one (it does not create a copy!).
     *
     * @param image the image to convert
     * @return the same image if it is a BufferedImage, a new BufferedImage with
     * the same content if it is not, or null if the image is null.
     */
    public static BufferedImage toBufferedImage(Image image) {
        if (Objects.isNull(image)) {
            return null;
        } else if (image instanceof BufferedImage buff) {
            return buff;
        }
        // This code ensures that all the pixels of the image are loaded.
        if (image.getWidth(null) < 0) {
            MediaTracker tracker = new MediaTracker(new Canvas());
            tracker.addImage(image, 0);
            try {
                tracker.waitForID(0);
            } catch (InterruptedException e) {
            }
        }
        // Determine if the image or its pixels have alpha.
        boolean hasAlpha = hasAlpha(image);
        BufferedImage bimage = null;
        int transparency = (hasAlpha)
                ? Transparency.BITMASK
                : Transparency.OPAQUE;
        try {
            GraphicsEnvironment ge = GraphicsEnvironment.getLocalGraphicsEnvironment();
            // Create the BufferedImage.
            GraphicsDevice gs = ge.getDefaultScreenDevice();
            GraphicsConfiguration gc = gs.getDefaultConfiguration();
            bimage = gc.createCompatibleImage(
                    image.getWidth(null),
                    image.getHeight(null),
                    transparency);
        } catch (HeadlessException e) {
            // The system does not have a screen.
        }

        if (bimage == null) {
            // Create a BufferedImage with the default color model.
            var type = (hasAlpha) ? BufferedImage.TYPE_INT_ARGB
                    : BufferedImage.TYPE_INT_RGB;
            bimage = new BufferedImage(image.getWidth(null), image.getHeight(null), type);
        }
        // Copy the image to the BufferedImage.
        Graphics g = bimage.getGraphics();
        g.drawImage(image, 0, 0, null);
        g.dispose();
        return bimage;
    }

    /**
     * Converts an image into a BufferedImage. If the image is already a
     * BufferedImage, it returns the same one (it does not create a copy!).
     *
     * @param image the image to convert
     * @param releaseOg true to release the original image (if it is not null
     * and not a BufferedImage)
     * @return the same image if it is a BufferedImage, a new BufferedImage with
     * the same content if it is not, or null if the image is null.
     */
    public static BufferedImage toBufferedImage(Image image, boolean releaseOg) {
        if (Objects.isNull(image)) {
            return null;
        } else if (image instanceof BufferedImage buff) {
            return buff;
        }
        BufferedImage bimage = toBufferedImage(image);
        if (releaseOg) {
            image.flush();
        }
        return bimage;
    }

    /**
     * Creates a <strong>copy</strong> of the image with the desired dimensions,
     * using the provided hint to resize it.
     *
     * @param source the image to copy.
     * @param width the desired width
     * @param height the desired height
     * @param OptionalHint an optional hint for the resize.
     * @return a resized copy of the image.
     */
    public static ImageIcon ScaleImageIcon(ImageIcon source, int width, int height, Integer OptionalHint) {
        Image image = source.getImage();
        var opthint = Optional.ofNullable(OptionalHint);
        int hint;
        if (opthint.isPresent()) {
            hint = opthint.get();
        } else {
            hint = java.awt.Image.SCALE_SMOOTH;
        }
        Image newimg = image.getScaledInstance(width, height, hint); // Scale it the smooth way.
        return new ImageIcon(newimg);
    }

    /**
     * Creates a copy of the image with the desired dimensions.
     *
     * @param source the image to copy.
     * @param width the desired width
     * @param height the desired height
     * @return a resized copy of the image.
     */
    public static ImageIcon ScaleImageIcon(ImageIcon source, int width, int height) {
        return ScaleImageIcon(source, width, height, null);
    }

    /**
     * Creates a copy of the image with the desired dimensions, using the
     * provided hint to resize it.
     *
     * @param source the image to copy.
     * @param width the desired width
     * @param height the desired height
     * @param Hint the hint for the resize.
     * @return a resized copy of the image.
     */
    public static ImageIcon ScaleImageIcon(ImageIcon source, int width, int height, int Hint) {
        return ScaleImageIcon(source, width, height, Integer.valueOf(Hint));
    }

    /**
     * Checks if the provided image has or supports an alpha channel. If it is a
     * BufferedImage, the answer comes from its color model. If not, we try to
     * get the color model from a pixel (with a PixelGrabber).
     *
     * @param image the image to check
     * @return true if the image supports alpha
     */
    public static boolean hasAlpha(Image image) {
        if (image instanceof BufferedImage buff) {
            return buff.getColorModel().hasAlpha();
        }
        PixelGrabber pg = new PixelGrabber(image, 0, 0, 1, 1, false);
        try {
            pg.grabPixels(1000);
        } catch (InterruptedException e) {
        }
        ColorModel cm = pg.getColorModel();
        if (cm != null) {
            return cm.hasAlpha();
        }
        return false;
    }
}
