/*
 * Copyright 2008-2011,2024-2027 Eduardo Vindas
 * 
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
 /* Created on Oct 9, 2010 */
package com.aeongames.edi.utils.visual;

import java.awt.*;
import java.awt.geom.AffineTransform;
import java.awt.image.AffineTransformOp;
import java.awt.image.BufferedImage;
import java.awt.image.IndexColorModel;
import java.awt.image.DataBuffer;
import java.awt.image.ColorModel;
import java.awt.image.ImagingOpException;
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
    public static BufferedImage createEmptyCopy(Dimension dim) {
        return createEmptyCopy(dim,BufferedImage.TYPE_INT_ARGB);
    }

    /**
     * Creates a new BufferedImage that supports RGB (NO ALPHA), with the same
     * dimensions as the original image.
     *
     * @return a new BufferedImage that supports RGB, but without an alpha
     * channel
     */
    public static BufferedImage createEmptyRgbCopy(Dimension dim) {
        return createEmptyCopy(dim,BufferedImage.TYPE_INT_RGB);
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
     * @see java.awt.color.ColorSpace
     * @see BufferedImage#TYPE_INT_RGB
     * @see BufferedImage#TYPE_INT_ARGB
     * @see BufferedImage#TYPE_INT_ARGB_PRE
     * @see BufferedImage#TYPE_INT_BGR
     * @see BufferedImage#TYPE_3BYTE_BGR
     * @see BufferedImage#TYPE_4BYTE_ABGR
     * @see BufferedImage#TYPE_4BYTE_ABGR_PRE
     * @see BufferedImage#TYPE_BYTE_GRAY
     * @see BufferedImage#TYPE_USHORT_GRAY
     * @see BufferedImage#TYPE_BYTE_BINARY
     * @see BufferedImage#TYPE_BYTE_INDEXED
     * @see BufferedImage#TYPE_USHORT_565_RGB
     * @see BufferedImage#TYPE_USHORT_555_RGB
     */
    public static BufferedImage createEmptyCopy(Dimension dim, int type) {
        return new BufferedImage((int) dim.getWidth(), (int) dim.getHeight(), type);
    }
    // </editor-fold>

    /**
     * Some images are very slow to draw: the ones with less than 8 bits for
     * each pixel, the ones with 16 bits for each color, and the ones that are
     * not in a standard format of Java. For them, this creates a copy that is
     * fast, and that looks the same on the screen.
     * <p>
     * Use the copy only to draw: it has 8 bits for each color, so it can lose
     * data of the image.
     *
     * @param image the image to draw. It does not change.
     * @return the copy, or the same image if it is already fast.
     */
    public static BufferedImage forDrawing(BufferedImage image) {
        return switch (image.getType()) {
            case BufferedImage.TYPE_BYTE_BINARY ->
                copyWithByteIndexes(image);
            case BufferedImage.TYPE_USHORT_GRAY ->
                paintCopy(image, BufferedImage.TYPE_BYTE_GRAY);
            case BufferedImage.TYPE_CUSTOM, BufferedImage.TYPE_USHORT_565_RGB, BufferedImage.TYPE_USHORT_555_RGB ->
                paintCopy(image, image.getColorModel().hasAlpha() ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_3BYTE_BGR);
            default ->
                image;
        };
    }

    private static BufferedImage paintCopy(BufferedImage image, int type) {
        var copy = new BufferedImage(image.getWidth(), image.getHeight(), type);
        var graphics = copy.createGraphics();
        graphics.setComposite(AlphaComposite.Src);
        graphics.drawImage(image, 0, 0, null);
        graphics.dispose();
        return copy;
    }

    private static BufferedImage copyWithByteIndexes(BufferedImage image) {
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
     * Creates a smaller copy that fits in a "box", without changing its aspect
     * ratio. It has the same type and the same colors as the image, because it
     * takes some of the pixels and never mixes them.
     *
     * @param image the image to copy. It does not change.
     * @param maxWidth the maximum width of the copy.
     * @param maxHeight the maximum height of the copy.
     * @return the copy, or the same image if it already fits.
     */
    public static BufferedImage createSmallCopy(BufferedImage image, int maxWidth, int maxHeight) {
        double scale = determineImageScale(image.getWidth(), image.getHeight(), maxWidth, maxHeight);
        if (scale >= 1) {
            return image;
        }
        int width = Math.max(1, (int) (image.getWidth() * scale));
        int height = Math.max(1, (int) (image.getHeight() * scale));
        var raster = image.getRaster().createCompatibleWritableRaster(width, height);
        var copy = new BufferedImage(image.getColorModel(), raster, image.isAlphaPremultiplied(), null);
        //With only one pixel, the scale of the other side points outside of the image.
        var transform = AffineTransform.getScaleInstance(width == 1 ? 1.0 / image.getWidth() : scale,
                height == 1 ? 1.0 / image.getHeight() : scale);
        try {
            new AffineTransformOp(transform, AffineTransformOp.TYPE_NEAREST_NEIGHBOR).filter(image, copy);
        } catch (ImagingOpException ex) {
            //Java cannot do it for the images with 32 bits or decimal numbers.
            Object pixel = null;
            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) {
                    pixel = image.getRaster().getDataElements((int) ((long) x * image.getWidth() / width),
                            (int) ((long) y * image.getHeight() / height), pixel);
                    raster.setDataElements(x, y, pixel);
                }
            }
        }
        return copy;
    }

    /**
     * Calculates the size and the position to show an image inside a "box"
     * without changing its aspect ratio. We use the smallest scale, so the
     * complete image fits in the box.
     *
     * @param width the width of the container where the image will be placed
     * @param height the height of the container where the image will be placed
     * @param toResize the image for which we calculate the ratio
     * @return an array of integers with these values: 0 = the width to use, 1 =
     * the height to use, 2 = the horizontal position of the image, 3 = the
     * vertical position of the image.
     */
    public static int[] keepRatioForSize(int width, int height, Image toResize) {
        double scale = determineImageScale(toResize.getWidth(null), toResize.getHeight(null), width, height);
        var widthToUse = (int) (toResize.getWidth(null) * scale);
        var heightToUse = (int) (toResize.getHeight(null) * scale);
        widthToUse = (widthToUse < 1) ? 1 : widthToUse;
        heightToUse = (heightToUse < 1) ? 1 : heightToUse;
        var positionForW = width / 2 - widthToUse / 2;
        var positionForH = height / 2 - heightToUse / 2;
        return new int[]{widthToUse, heightToUse, positionForW, positionForH};
    }

    /**
     * Calculates the scale of the image. It returns the smallest of the two
     * scales.
     */
    private static double determineImageScale(int sourceWidth, int sourceHeight, int targetWidth, int targetHeight) {
        double scaleX = (double) targetWidth / sourceWidth;
        double scaleY = (double) targetHeight / sourceHeight;
        return Math.min(scaleX, scaleY);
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
        BufferedImage bufferedImage = null;
        int transparency = (hasAlpha)
                ? Transparency.BITMASK
                : Transparency.OPAQUE;
        try {
            GraphicsEnvironment ge = GraphicsEnvironment.getLocalGraphicsEnvironment();
            // Create the BufferedImage.
            GraphicsDevice gs = ge.getDefaultScreenDevice();
            GraphicsConfiguration gc = gs.getDefaultConfiguration();
            bufferedImage = gc.createCompatibleImage(
                    image.getWidth(null),
                    image.getHeight(null),
                    transparency);
        } catch (HeadlessException e) {
            // The system does not have a screen.
        }

        if (bufferedImage == null) {
            // Create a BufferedImage with the default color model.
            var type = (hasAlpha) ? BufferedImage.TYPE_INT_ARGB
                    : BufferedImage.TYPE_INT_RGB;
            bufferedImage = new BufferedImage(image.getWidth(null), image.getHeight(null), type);
        }
        // Copy the image to the BufferedImage.
        Graphics g = bufferedImage.getGraphics();
        g.drawImage(image, 0, 0, null);
        g.dispose();
        return bufferedImage;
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
        BufferedImage bufferedImage = toBufferedImage(image);
        if (releaseOg) {
            image.flush();
        }
        return bufferedImage;
    }

    /**
     * Creates a <strong>copy</strong> of the image with the desired dimensions,
     * using the provided hint to resize it.
     *
     * @param source the image to copy.
     * @param width the desired width
     * @param height the desired height
     * @param optionalHint an optional hint for the resize.
     * @return a resized copy of the image.
     */
    public static ImageIcon scaleImageIcon(ImageIcon source, int width, int height, Integer optionalHint) {
        Image image = source.getImage();
        var hintValue = Optional.ofNullable(optionalHint);
        int hint;
        if (hintValue.isPresent()) {
            hint = hintValue.get();
        } else {
            hint = java.awt.Image.SCALE_SMOOTH;
        }
        Image newImage = image.getScaledInstance(width, height, hint); // Scale it the smooth way.
        return new ImageIcon(newImage);
    }

    /**
     * Creates a copy of the image with the desired dimensions.
     *
     * @param source the image to copy.
     * @param width the desired width
     * @param height the desired height
     * @return a resized copy of the image.
     */
    public static ImageIcon scaleImageIcon(ImageIcon source, int width, int height) {
        return scaleImageIcon(source, width, height, null);
    }

    /**
     * Creates a copy of the image with the desired dimensions, using the
     * provided hint to resize it.
     *
     * @param source the image to copy.
     * @param width the desired width
     * @param height the desired height
     * @param hint the hint for the resize.
     * @return a resized copy of the image.
     */
    public static ImageIcon scaleImageIcon(ImageIcon source, int width, int height, int hint) {
        return scaleImageIcon(source, width, height, Integer.valueOf(hint));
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
