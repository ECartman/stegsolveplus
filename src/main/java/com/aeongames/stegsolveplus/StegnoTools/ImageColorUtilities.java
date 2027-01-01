/* 
 *  Copyright © 2025-2026 Eduardo Vindas Cordoba.
 *  
 *  This Source Code Form is subject to the terms of the Mozilla Public
 *  License, v. 2.0. If a copy of the MPL was not distributed with this
 *  file, You can obtain one at https://mozilla.org/MPL/2.0/.
 * 
 */
package com.aeongames.stegsolveplus.StegnoTools;

import java.awt.Color;
import java.awt.Point;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferByte;

/**
 *
 * @author Eduardo Vindas
 */
public class ImageColorUtilities {

    /**
     * The maximum value of a single color channel: 0xFF or 255, the maximum
     * value of an unsigned byte.
     */
    static final int MAXUBYTE = 0xFF;
    /**
     * A mask to get the RGB value (without the ALPHA channel) from an integer.
     */
    static final int RGBMASK = 0x00FFFFFF;

    /**
     * The channels and their positions.
     */
    public static final int ALPHA = 0, RED = 1, GREEN = 2, BLUE = 3;

    /**
     * Converts a signed byte into its unsigned value. Unfortunately, it needs a
     * variable that uses much more memory.
     *
     * @param value the byte to convert
     * @return an integer with the unsigned value of the provided byte
     */
    public static int convertToUnsigned(byte value) {
        return Byte.toUnsignedInt(value);
    }

    /**
     * Returns the indexes of the ARGB channels in the order of the provided
     * type of image. For example, {@link BufferedImage#TYPE_INT_RGB} returns an
     * array with this order:
     * <pre>
     * {@code
     * ALPHA ->0  (no change)
     * RED   ->1  (no change)
     * GREEN ->2  (no change)
     * BLUE  ->3  (no change)
     * }
     * </pre>
     * In contrast, {@link BufferedImage#TYPE_4BYTE_ABGR} returns an array with
     * this order:
     * <pre>
     * {@code
     * ALPHA ->0  (no change)
     * BLUE  ->1  (the index of RED returns BLUE)
     * GREEN ->2  (no change)
     * RED   ->3  (the index of BLUE returns RED)
     * }
     * </pre>
     * NOT supported:
     * <pre>
     * {@link BufferedImage#TYPE_BYTE_GRAY}
     * {@link BufferedImage#TYPE_BYTE_BINARY}
     * {@link BufferedImage#TYPE_BYTE_INDEXED}
     * {@link BufferedImage#TYPE_USHORT_GRAY}
     * {@link BufferedImage#TYPE_USHORT_565_RGB}
     * {@link BufferedImage#TYPE_USHORT_555_RGB}
     * {@link BufferedImage#TYPE_CUSTOM}
     * </pre>
     *
     * @param type the type of the image.
     * @return an array that translates the ARGB channels to the order of the
     * type, or {@code null} if the type is not supported.
     *
     * @see BufferedImage#TYPE_INT_RGB
     * @see BufferedImage#TYPE_INT_ARGB
     * @see BufferedImage#TYPE_INT_ARGB_PRE
     * @see BufferedImage#TYPE_INT_BGR
     * @see BufferedImage#TYPE_3BYTE_BGR
     * @see BufferedImage#TYPE_4BYTE_ABGR
     * @see BufferedImage#TYPE_4BYTE_ABGR_PRE
     */
    public static int[] getColorOrder(int type) {
        int[] order = null;// The indexes A, R, G, B.
        switch (type) {
            case BufferedImage.TYPE_INT_RGB, BufferedImage.TYPE_INT_ARGB, BufferedImage.TYPE_INT_ARGB_PRE ->
                order = new int[]{ALPHA, RED, GREEN, BLUE};
            case BufferedImage.TYPE_INT_BGR, BufferedImage.TYPE_3BYTE_BGR, BufferedImage.TYPE_4BYTE_ABGR, BufferedImage.TYPE_4BYTE_ABGR_PRE ->
                order = new int[]{ALPHA, BLUE, GREEN, RED};//It is basically inverted, or in the opposite endianness.
        }
        //TODO: support other types.
        return order;
    }

    /**
     * Converts a color into a byte array with this order: 0 = red, 1 = green, 2
     * = blue.
     *
     * @param col the color to convert
     * @return a byte array with the colors, from 0 to 0xFF
     */
    public static byte[] getRGBArray(Color col) {
        byte[] rgbBytes = new byte[3];
        rgbBytes[0] = (byte) col.getRed();
        rgbBytes[1] = (byte) col.getGreen();
        rgbBytes[2] = (byte) col.getBlue();
        return rgbBytes;
    }

    /**
     * Reads the information of the image at the desired {@code index}, which is
     * the linear position in the image. This function calculates where {@code
     * bytesData} has the data of that pixel for the color channel {@code
     * channel}.
     *
     * @param type the type of the loaded image. It is important to know the
     * order of the bytes (little or big endian), and if it is RGB or BGR. <br>
     * Also look at <a
     * href="https://stackoverflow.com/questions/6524196/java-get-pixel-array-from-image">a
     * similar case on StackOverflow</a>
     * @param hasAlpha whether the image has an alpha byte (ARGB, ABGR)
     * @param byteData the data of the image
     * @param channel the color channel to read. It must be one of the
     * following:
     * <pre>
     * {@link ImageColorUtilities#ALPHA}
     * {@link ImageColorUtilities#RED}
     * {@link ImageColorUtilities#GREEN}
     * {@link ImageColorUtilities#BLUE}
     * </pre>
     *
     * @param index the linear position of the pixel
     * @return a value between 0 and 0xFF (255) with the intensity of the
     * channel at the provided index. It is a signed byte, so you need to call
     * {@link ImageColorUtilities#convertToUnsigned(byte)} or {@link
     * Byte#toUnsignedInt(byte)}
     * @throws IndexOutOfBoundsException if the channel is not one of the
     * following:
     * <pre>
     * {@link ImageColorUtilities#ALPHA}
     * {@link ImageColorUtilities#RED}
     * {@link ImageColorUtilities#GREEN}
     * {@link ImageColorUtilities#BLUE}
     * </pre>
     */
    static byte getColorPixelByte(int type, final boolean hasAlpha, final byte[] byteData, int channel, int index) {
        //This throws an exception if the channel is not found. That is intended, because
        //we want to fix that problem. See the TODO of getOrder.
        var order = getColorOrder(type);
        final int bytesPerPixel = hasAlpha ? 4 : 3;
        var convertedIndex = getRawIndexForImageIndex(bytesPerPixel, index);
        if (channel == order[ALPHA]) {
            return hasAlpha ? byteData[convertedIndex] : (byte) MAXUBYTE;//Full alpha (opaque) if it has no alpha.
        } else if (channel == order[RED]) {
            return byteData[convertedIndex + bytesPerPixel - 3];
        } else if (channel == order[GREEN]) {
            return byteData[convertedIndex + bytesPerPixel - 2];
        } else if (channel == order[BLUE]) {
            return byteData[convertedIndex + bytesPerPixel - 1];
        } else {
            throw new IndexOutOfBoundsException(String.format("Invalid channel %d", channel));
        }
    }

    /**
     * Calculates the {@link Point} (the X and Y position) of the provided
     * index, for an image of the provided width. The calculation is:<br>
     * <pre>
     * {@code
     *  Y_Axis = <the index> / Width
     *  X_Axis = <the index> % Width
     * }
     * </pre>
     * {@code Y_Axis} is how many complete rows are before the {@code
     * index}.<br>
     * {@code X_Axis} is the remainder, which is the column in the current
     * row.<br>
     *
     * @param width the width of the image
     * @param index the linear position of the point.
     * @return the position of the point
     */
    static Point getPointForIndex(final int width, final int index) {
        return new Point(index % width, index / width);
    }

    /**
     * Converts an index of the image into its position in a linear array. This
     * is necessary, for example, when a byte array contains all the data of the
     * image. If each pixel has 3 colors, we multiply the index by 3 to find the
     * value.
     *
     * @param bytesPerPosition the number of bytes of each position
     * @param index the index to find
     * @return the position in the linear array
     */
    static int getRawIndexForImageIndex(int bytesPerPosition, int index) {
        return bytesPerPosition * index;
    }

    /**
     * Reads the information of the image at the desired {@code index}, which is
     * the linear position in the image. This function calculates where {@code
     * bytesData} has the data of that pixel for the color channel {@code
     * channel}.
     *
     * @param type the type of the loaded image. It is important to know the
     * order of the bytes (little or big endian), and if it is RGB or BGR. <br>
     * Also look at <a
     * href="https://stackoverflow.com/questions/6524196/java-get-pixel-array-from-image">a
     * similar case on StackOverflow</a>
     * @param hasAlpha whether the image has an alpha byte (ARGB, ABGR)
     * @param intData the data of the image
     * @param channel the color channel to read. It must be one of the
     * following:
     * <pre>
     * {@link ImageColorUtilities#ALPHA}
     * {@link ImageColorUtilities#RED}
     * {@link ImageColorUtilities#GREEN}
     * {@link ImageColorUtilities#BLUE}
     * </pre>
     *
     * @param index the linear position of the pixel
     * @return a value between 0 and 0xFF (255) with the intensity of the
     * channel at the provided index.
     * @throws IndexOutOfBoundsException if the channel is not one of the
     * following:
     * <pre>
     * {@link ImageColorUtilities#ALPHA}
     * {@link ImageColorUtilities#RED}
     * {@link ImageColorUtilities#GREEN}
     * {@link ImageColorUtilities#BLUE}
     * </pre>
     */
    static int getColorPixelInt(int type, final boolean hasAlpha, final int[] intData, int channel, int index) {
        //This throws an exception if the channel is not found. That is intended, because
        //we want to fix that problem. See the TODO of getOrder.
        var translate = getColorOrder(type);
        if (channel == translate[ALPHA]) {
            return hasAlpha ? ((intData[index] >>> 24) & MAXUBYTE) : MAXUBYTE;//Full alpha (opaque) if it has no alpha.
        } else if (channel == translate[RED]) {
            return ((intData[index] >>> 16) & MAXUBYTE);
        } else if (channel == translate[GREEN]) {
            return ((intData[index] >>> 8) & MAXUBYTE);
        } else if (channel == translate[BLUE]) {
            return (intData[index] & MAXUBYTE);
        } else {
            throw new IndexOutOfBoundsException(String.format("Invalid channel %d", channel));
        }
    }

    /**
     * Draws a "gray map" of the provided source into the destination.
     *
     * @param sourceData an array that contains the data of the image to read
     * @param destBuffer the destination for the gray pixels that are found
     * @param fill the value to write in the result.
     */
    static void drawSymmetricGrayInt(final int[] sourceData, DataBufferByte destBuffer, byte fill) {
        var destData = destBuffer.getData();
        for (int srcIndex = 0; srcIndex < sourceData.length; srcIndex++) {
            var mid = ((sourceData[srcIndex] >>> 8) & MAXUBYTE);
            var same = ((sourceData[srcIndex] >>> 16) & MAXUBYTE) == mid
                    && (sourceData[srcIndex] & MAXUBYTE) == mid;
            if (same) {
                destData[srcIndex] = fill;
            }
        }
    }

    // <editor-fold defaultstate="collapsed" desc="DrawnSymetric (grey-ish)pixels">
    /**
     * <strong>This function should not be called from a loop if several threads
     * use the same {@link DataBufferByte}. That object is synchronized, so it
     * would be slow.</strong>
     *
     * @param type the type of the source image
     * @param destType the type of the destination image
     * @param srcHasAlpha true if the source has alpha
     * @param destHasAlpha true if the destination has alpha
     * @param srcBuffer the source
     * @param destBuffer the destination
     * @param fill the color for the gray pixels
     */
    static void drawSymmetricBytes(int type, int destType, boolean srcHasAlpha, boolean destHasAlpha, byte[] srcBuffer, DataBufferByte destBuffer, Color fill) {
        drawSymmetricBytes(type, destType, srcHasAlpha, destHasAlpha, srcBuffer, destBuffer, getRGBArray(fill));
    }

    static void drawSymmetricGrayBytes(boolean srcHasAlpha, byte[] sourceData, DataBufferByte destBuffer, byte fill) {
        final int firstBytesPerPixel = srcHasAlpha ? 4 : 3;
        final int jumpPerPixel = firstBytesPerPixel - 1;
        var destData = destBuffer.getData();
        for (int srcIndex = 0, secondPixel = 0; srcIndex + jumpPerPixel < sourceData.length; srcIndex += firstBytesPerPixel, secondPixel++) {
            var same = sourceData[srcIndex + jumpPerPixel] == sourceData[srcIndex + jumpPerPixel - 1]
                    && sourceData[srcIndex + jumpPerPixel - 1] == sourceData[srcIndex + jumpPerPixel - 2];
            if (same) {
                destData[secondPixel] = fill;
            }
        }
    }

    /**
     * <strong>This function should not be called from a loop if several threads
     * use the same {@link DataBufferByte}. That object is synchronized, so it
     * would be slow.</strong>
     *
     * @param type the type of the source image
     * @param destType the type of the destination image
     * @param srcHasAlpha true if the source has alpha
     * @param destHasAlpha true if the destination has alpha
     * @param sourceData the source
     * @param destBuffer the destination
     * @param rgbFill the color for the gray pixels
     */
    static void drawSymmetricBytes(int type, int destType, boolean srcHasAlpha, boolean destHasAlpha, byte[] sourceData, DataBufferByte destBuffer, byte[] rgbFill) {
        if (destType == BufferedImage.TYPE_BYTE_GRAY) {
            var fillIntensity = Math.min(Math.min(rgbFill[0], rgbFill[1]), rgbFill[2]);
            drawSymmetricGrayBytes(srcHasAlpha, sourceData, destBuffer, (byte) fillIntensity);
            return;
        }
        final int firstBytesPerPixel = srcHasAlpha ? 4 : 3;
        final int secondBytesPerPixel = destHasAlpha ? 4 : 3;
        final int jumpPerPixel = firstBytesPerPixel - 1;
        var destData = destBuffer.getData();
        var secondTranslationOrder = getColorOrder(destType);
        for (int srcIndex = 0, secondIndex = 0; srcIndex + jumpPerPixel < sourceData.length; srcIndex += firstBytesPerPixel, secondIndex += secondBytesPerPixel) {
            var same = sourceData[srcIndex + jumpPerPixel] == sourceData[srcIndex + jumpPerPixel - 1]
                    && sourceData[srcIndex + jumpPerPixel] == sourceData[srcIndex + jumpPerPixel - 2];
            if (same) {
                //Put this pixel as the color.
                destData[secondIndex + secondBytesPerPixel - 3] = rgbFill[secondTranslationOrder[RED] - 1];//We use -1 because this has no alpha index, so red is 0 instead of 1.
                destData[secondIndex + secondBytesPerPixel - 2] = rgbFill[secondTranslationOrder[GREEN] - 1];
                destData[secondIndex + secondBytesPerPixel - 1] = rgbFill[secondTranslationOrder[BLUE] - 1];
            }
        }
    }

    /**
     * <strong>This function should not be called from a loop if several threads
     * use the same {@link DataBufferByte}. That object is synchronized, so it
     * would be slow.</strong>
     *
     * @param type the type of the source image
     * @param destType the type of the destination image
     * @param destHasAlpha true if the destination has alpha
     * @param srcBuffer the source
     * @param destBuffer the destination
     * @param fill the color for the gray pixels
     */
    static void drawSymmetricInt(int type, int destType, boolean destHasAlpha, int[] srcBuffer, DataBufferByte destBuffer, Color fill) {
        drawSymmetricInt(type, destType, destHasAlpha, srcBuffer, destBuffer, getRGBArray(fill));
    }

    /**
     * <strong>This function should not be called from a loop if several threads
     * use the same {@link DataBufferByte}. That object is synchronized, so it
     * would be slow.</strong>
     *
     * @param type the type of the source image
     * @param destType the type of the destination image
     * @param destHasAlpha true if the destination has alpha
     * @param sourceData the source
     * @param destBuffer the destination
     * @param rgbFill the color for the gray pixels
     */
    static void drawSymmetricInt(int type, int destType, boolean destHasAlpha, int[] sourceData, DataBufferByte destBuffer, byte[] rgbFill) {
        if (destType == BufferedImage.TYPE_BYTE_GRAY) {
            var fillIntensity = Math.min(Math.min(rgbFill[0], rgbFill[1]), rgbFill[2]);
            drawSymmetricGrayInt(sourceData, destBuffer, (byte) fillIntensity);
            return;
        }
        final int secondBytesPerPixel = destHasAlpha ? 4 : 3;
        var destData = destBuffer.getData();
        var secondTranslationOrder = getColorOrder(destType);
        for (int srcIndex = 0, secondIndex = 0; srcIndex < sourceData.length; srcIndex++, secondIndex += secondBytesPerPixel) {
            var mid = ((sourceData[srcIndex] >>> 8) & MAXUBYTE);
            var same = ((sourceData[srcIndex] >>> 16) & MAXUBYTE) == mid
                    && (sourceData[srcIndex] & MAXUBYTE) == mid;
            if (same) {
                //Put this pixel as the color.
                destData[secondIndex + secondBytesPerPixel - 3] = rgbFill[secondTranslationOrder[1] - 1];//We use -1 because this has no alpha index, so red is 0 instead of 1.
                destData[secondIndex + secondBytesPerPixel - 2] = rgbFill[secondTranslationOrder[2] - 1];
                destData[secondIndex + secondBytesPerPixel - 1] = rgbFill[secondTranslationOrder[3] - 1];
            }
        }
    }

    /**
     * Translates one order into another, for example RGB into BGR. It is used
     * to move the pixels to the resulting image.
     *
     * @param type the type of image to translate.
     * @param channel the channel to translate
     * @return the channel to use for the provided channel in the specified
     * type.
     */
    static int getColorTranslation(int type, int channel) {
        switch (type) {
            default -> {
                return channel;
            }
            case BufferedImage.TYPE_INT_RGB, BufferedImage.TYPE_INT_ARGB, BufferedImage.TYPE_INT_ARGB_PRE -> {
                return channel;//No translation is required.
            }
            case BufferedImage.TYPE_INT_BGR, BufferedImage.TYPE_4BYTE_ABGR, BufferedImage.TYPE_4BYTE_ABGR_PRE -> {
                switch (channel) {
                    case ALPHA:
                        return 0;
                    default:
                    case BLUE:
                        return 1;
                    case GREEN:
                        return 2;
                    case RED:
                        return 3;
                }
            }
            case BufferedImage.TYPE_3BYTE_BGR -> {
                switch (channel) {
                    default:
                    case BLUE:
                        return 0;
                    case GREEN:
                        return 1;
                    case RED:
                        return 2;
                }
            }
            case BufferedImage.TYPE_BYTE_GRAY -> {
                return 0;
            }
        }
    }

}
