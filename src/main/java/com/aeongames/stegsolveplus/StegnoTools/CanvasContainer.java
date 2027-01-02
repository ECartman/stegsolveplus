/* 
 *  Copyright © 2024,2026-2027 Eduardo Vindas.
 *  
 *  This Source Code Form is subject to the terms of the Mozilla Public
 *  License, v. 2.0. If a copy of the MPL was not distributed with this
 *  file, You can obtain one at https://mozilla.org/MPL/2.0/.
 * 
 */
package com.aeongames.stegsolveplus.StegnoTools;

import java.awt.Color;
import java.util.Objects;
import java.io.IOException;
import java.util.List;
import java.util.stream.Stream;
import java.util.stream.IntStream;
import java.util.function.IntUnaryOperator;
import java.awt.image.BufferedImage;
import java.awt.image.DataBuffer;
import java.awt.image.IndexColorModel;
import java.awt.image.DataBufferByte;
import com.aeongames.edi.utils.visual.ImageUtils;

/**
 * This class creates new images from the original one ("developing" facets of
 * the image). The image itself is in {@link WrappedImage}, and we should
 * separate both classes more.
 * <p>
 * The image can come from a file, a link, a stream, or another image. This
 * class never changes the original and never gives a reference to it, because
 * it would be easy to edit. For a forensic analysis, it must stay as it is. If
 * you need the original image, you get a copy. Each transformation writes its
 * result into a new image.
 * <p>
 * Interesting reads:
 * http://www.eyemaginary.com/Compositing/EG06-Presentation.pdf
 * http://www.eyemaginary.com/Portfolio/index.html
 * https://cadik.posvete.cz/color_to_gray_evaluation/cadik08perceptualEvaluation-slides.pdf
 * <a
 * href="https://stackoverflow.com/questions/6524196/java-get-pixel-array-from-image">A
 * similar case on StackOverflow</a>
 *
 * @author Eduardo Vindas
 */
public class CanvasContainer {
    /**
     * The base image of all the combinations and calculations. A {@link
     * BufferedImage} can be changed. To avoid that, this image is final and
     * must NEVER leave this class. If a caller needs the "original", provide a
     * copy.
     */
    private final WrappedImage originalImageHolder;

    // <editor-fold defaultstate="collapsed" desc="Constructors">
    /**
     * Package-private constructor. Creates a new CanvasContainer for an
     * image that is already loaded.
     *
     * @param image the image to use. It cannot be null.
     * @throws IOException if the image could not be read.
     */
    CanvasContainer(WrappedImage image) throws IOException {
        originalImageHolder = Objects.requireNonNull(image, "The WrappedImage is null");
        check(originalImageHolder);
    }

    /**
     * Checks if an image is null. If it is, it throws a {@link
     * NullPointerException} wrapped in an {@link IOException}, because this is
     * an error while READING the file. The usual reason is that there was no
     * reader for the format of the file.
     *
     * @param image the reference to check
     * @throws IOException if the reference is null.
     */
    private void check(WrappedImage image) throws IOException {
        if (!image.isImageLoaded()) {
            StringBuilder b = new StringBuilder("The image cannot be read,");
            b.append("from the source: <");
            if (image.getFileSource() != null) {
                b.append(image.getFileSource().toString());
            } else {
                b.append(image.getURLSource().getPath());
            }
            b.append("> ");
            b.append("Either there is no reader for the format of the URL/file, or the URL/file is not an image.");
            throw new IOException(new NullPointerException(b.toString()));
        }
    }

    // </editor-fold>
    
    /**
     * Returns a canvas that creates small images, for the previews. Their pixels
     * are the same as in the complete images, but only some of them.
     *
     * @param maxWidth the maximum width of the images.
     * @param maxHeight the maximum height of the images.
     * @return the small canvas, or this one if the image already fits.
     * @throws IOException if the small copy cannot be created.
     */
    CanvasContainer getSmallCanvas(int maxWidth, int maxHeight) throws IOException {
        var small = originalImageHolder.getSmallCopy(maxWidth, maxHeight);
        return small == originalImageHolder ? this : new CanvasContainer(small);
    }

    /**
     * @return a new and exact copy of the image.
     */
    BufferedImage getImageCopy() {
        return originalImageHolder.getImageCopy();
    }

    /**
     * @return a copy of the image in gray colors.
     */
    BufferedImage getGrayScaleCopy() {
        return originalImageHolder.getGrayScaleCopy();
    }

    /**
     * Receives the pixels of a row.
     */
    @FunctionalInterface
    private interface RowConsumer {

        /**
         * @param y the row.
         * @param pixels the colors of the row, see {@link WrappedImage#readRow}.
         * The function can change this array.
         */
        void accept(int y, int[] pixels);
    }

    /**
     * Reads all the rows of the image, in several threads at the same time. So
     * the function must write only in its own row.
     *
     * @param useLowBits see {@link WrappedImage#readRow}.
     * @param rowFunction receives each row.
     */
    private void forEachRow(boolean useLowBits, RowConsumer rowFunction) {
        var size = originalImageHolder.getDimensions();
        IntStream.range(0, size.height).parallel().forEach(y -> {
            var pixels = new int[size.width];
            originalImageHolder.readRow(y, pixels, useLowBits);
            rowFunction.accept(y, pixels);
        });
    }

    /**
     * Creates an image where each pixel is the result of a function.
     *
     * @param mathFunction receives the color of a pixel, with 8 bits for alpha,
     * red, green and blue, where blue is the lowest one. It returns the new
     * color. Its alpha is not used, because the result has no transparency.
     * @return the image with the results, with 3 bytes for each pixel.
     */
    public BufferedImage mathOnPixels(IntUnaryOperator mathFunction) {
        var image = createColorCanvas();
        var data = getData(image);
        forEachRow(false, (y, pixels) -> {
            for (int x = 0; x < pixels.length; x++) {
                pixels[x] = mathFunction.applyAsInt(pixels[x]);
            }
            writeRow(data, y, pixels);
        });
        return image;
    }

    /**
     * Creates an image for {@link #writeRow}. It has no transparency, because
     * that needs more memory.
     */
    private BufferedImage createColorCanvas() {
        return ImageUtils.createEmptyCopy(originalImageHolder.getDimensions(), BufferedImage.TYPE_3BYTE_BGR);
    }

    /**
     * Writes a complete row of an image of {@link #createColorCanvas()}.
     *
     * @param data the data of the image.
     * @param y the row to write.
     * @param pixels the colors. The alpha is not used.
     */
    private static void writeRow(byte[] data, int y, int[] pixels) {
        int position = y * pixels.length * 3;
        for (int pixel : pixels) {
            data[position++] = (byte) pixel;
            data[position++] = (byte) (pixel >>> 8);
            data[position++] = (byte) (pixel >>> 16);
        }
    }

    /**
     * Returns the position of the lowest bit of a channel in a pixel of {@link
     * WrappedImage#readRow}.
     */
    private static int getShift(int channel) {
        return 8 * (ImageColorUtilities.BLUE - channel);
    }

    /**
     * Creates one image for each of the 8 bits of a channel. The image is read
     * only once for all of them.
     *
     * @param channel the channel to read. For a gray image, the three colors
     * are the same.
     * @param fillColor the color for the pixels where the bit is set. The other
     * ones are white.
     * @param useLowBits false for the 8 bits of a normal color, or for the upper
     * 8 bits of a 16-bit color. True for the lower 8 bits of a 16-bit color.
     * @return the 8 images. The first one is for the lowest bit.
     * @throws UnsupportedOperationException if the image does not have these
     * bits.
     */
    List<BufferedImage> getBitImages(int channel, Color fillColor, boolean useLowBits) {
        if ((useLowBits && !originalImageHolder.hasLowBits()) || (channel == ImageColorUtilities.ALPHA && !originalImageHolder.hasAlpha())) {
            throw new UnsupportedOperationException("The image does not have these bits");
        }
        var images = Stream.generate(() -> createTwoColorCanvas(fillColor)).limit(8).toList();
        var bits = images.stream().map(CanvasContainer::getData).toArray(byte[][]::new);
        final int shift = getShift(channel);
        forEachRow(useLowBits, (y, pixels) -> {
            final int rowStart = y * getRowBytes(pixels.length);
            for (int x = 0; x < pixels.length; x++) {
                int value = pixels[x] >>> shift;
                for (int bit = 0; bit < 8; bit++) {
                    bits[bit][rowStart + x / 8] |= (byte) ((value >>> bit & 1) << (7 - x % 8));
                }
            }
        });
        return images;
    }

    /**
     * Creates a white image with only two colors, so it is stored with 1 bit for
     * each pixel. Each byte has 8 pixels, and the first one is the highest bit.
     *
     * @param fillColor the color for the pixels where the bit is 1.
     */
    private BufferedImage createTwoColorCanvas(Color fillColor) {
        var size = originalImageHolder.getDimensions();
        var colors = new IndexColorModel(1, 2, new int[]{ImageColorUtilities.RGBMASK, fillColor.getRGB()}, 0, false, -1, DataBuffer.TYPE_BYTE);
        return new BufferedImage(size.width, size.height, BufferedImage.TYPE_BYTE_BINARY, colors);
    }

    /**
     * Returns the size of a row of {@link #createTwoColorCanvas}. Each row starts
     * in a new byte.
     */
    private static int getRowBytes(int width) {
        return (width + 7) / 8;
    }

    /**
     * Returns the data of an image that stores its pixels in bytes.
     */
    private static byte[] getData(BufferedImage image) {
        return ((DataBufferByte) image.getRaster().getDataBuffer()).getData();
    }

    /**
     * Creates an image that is black in the pixels where red, green and blue
     * are equal. For example: black (all 0), white (all 1), or any color with
     * three equal values, like "1f1f1f". They are also known as "gray bits",
     * because R, G and B have the same value.
     *
     * @return an image with those pixels in black, and the other ones in white.
     * @see <a
     * href="https://web.stanford.edu/class/cs101/image-6-grayscale-adva.html">Grayscale
     * images</a>
     */
    public BufferedImage getSymmetricPixels() {
        var image = createTwoColorCanvas(Color.BLACK);
        var bits = getData(image);
        forEachRow(false, (y, pixels) -> {
            final int rowStart = y * getRowBytes(pixels.length);
            for (int x = 0; x < pixels.length; x++) {
                //Blue and green are equal to green and red.
                if ((pixels[x] & 0xFFFF) == (pixels[x] >>> 8 & 0xFFFF)) {
                    bits[rowStart + x / 8] |= (byte) (0x80 >>> x % 8);
                }
            }
        });
        return image;
    }

    // <editor-fold defaultstate="collapsed" desc="Image For channel">
    /**
     * Returns a copy of the original image that contains only the data of the
     * blue channel.
     *
     * @return a BufferedImage with only the blue channel. The image is RGB, but
     * it has only the blue data.
     */
    public BufferedImage getBlueImage() {
        return getImageForChannel(ImageColorUtilities.BLUE);
    }

    /**
     * Returns a copy of the original image that contains only the data of the
     * alpha channel (in a visible format).
     *
     * @return a BufferedImage with only the alpha channel. The image is RGB,
     * and it shows the alpha as blue, from 0 (black, transparent) to 255 (blue,
     * solid).
     */
    public BufferedImage getAlphaImage() {
        return getImageForChannel(ImageColorUtilities.ALPHA);
    }

    /**
     * Returns a copy of the original image that contains only the data of the
     * green channel.
     *
     * @return a BufferedImage with only the green channel. The image is RGB,
     * but it has only the green data.
     */
    public BufferedImage getGreenImage() {
        return getImageForChannel(ImageColorUtilities.GREEN);
    }

    /**
     * Returns a copy of the original image that contains only the data of the
     * red channel.
     *
     * @return a BufferedImage with only the red channel. The image is RGB, but
     * it has only the red data.
     */
    public BufferedImage getRedImage() {
        return getImageForChannel(ImageColorUtilities.RED);
    }

    /**
     * Creates an image with only the data of a channel. The alpha has no color,
     * so it is shown in blue. Without alpha, all of it is solid (255).
     *
     * @param channel the channel to copy.
     * @return an image with the information of a single channel.
     */
    BufferedImage getImageForChannel(int channel) {
        if (channel == ImageColorUtilities.ALPHA) {
            return mathOnPixels(pixel -> pixel >>> 24);
        }
        final int mask = ImageColorUtilities.MAXUBYTE << getShift(channel);
        return mathOnPixels(pixel -> pixel & mask);
    }
    // </editor-fold>
}
