/* 
 *  Copyright © 2024,2026 Eduardo Vindas.
 *  
 *  This Source Code Form is subject to the terms of the Mozilla Public
 *  License, v. 2.0. If a copy of the MPL was not distributed with this
 *  file, You can obtain one at https://mozilla.org/MPL/2.0/.
 * 
 */
package com.aeongames.stegsolveplus.StegnoTools;

import java.awt.Color;
import java.util.Arrays;
import java.util.Objects;
import java.io.IOException;
import java.util.function.Function;
import java.awt.image.BufferedImage;
import java.awt.image.DataBuffer;
import java.awt.image.DataBufferInt;
import java.awt.image.IndexColorModel;
import java.awt.image.DataBufferByte;
import java.util.function.BiConsumer;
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
     * Returns a white BufferedImage with the same dimensions as the original.
     * It supports a limited set of image types:
     * <p>
     * Supported options:</p>
     * <ul>
     * <li>{@link java.awt.image.BufferedImage#TYPE_3BYTE_BGR} –
     * 3 bytes per pixel, BGR order</li>
     * <li>{@link java.awt.image.BufferedImage#TYPE_4BYTE_ABGR} –
     * 4 bytes per pixel, alpha + BGR order</li>
     * <li>{@link java.awt.image.BufferedImage#TYPE_4BYTE_ABGR_PRE} –
     * premultiplied alpha variant of {@code TYPE_4BYTE_ABGR}</li>
     * <li>{@link java.awt.image.BufferedImage#TYPE_INT_RGB} – 32‑bit integer
     * pixels, RGB color components</li>
     * <li>{@link java.awt.image.BufferedImage#TYPE_INT_ARGB} – 32‑bit integer
     * pixels, ARGB (with alpha)</li>
     * <li>{@link java.awt.image.BufferedImage#TYPE_INT_ARGB_PRE} –
     * premultiplied alpha variant of {@code TYPE_INT_ARGB}</li>
     * <li>{@link java.awt.image.BufferedImage#TYPE_INT_BGR} – 32‑bit integer
     * pixels, BGR color components</li>
     * <li>{@link java.awt.image.BufferedImage#TYPE_BYTE_GRAY} – 8‑bit grayscale
     * image</li>
     * </ul>
     *
     * @param typeRequired the type of image should be one of the supported types
     * otherwise the function will throw a exception.
     * @return a empty image of the desired type.
     *
     * @see BufferedImage#TYPE_3BYTE_BGR
     * @see BufferedImage#TYPE_4BYTE_ABGR
     * @see BufferedImage#TYPE_4BYTE_ABGR_PRE
     * @see BufferedImage#TYPE_INT_RGB
     * @see BufferedImage#TYPE_INT_ARGB
     * @see BufferedImage#TYPE_INT_ARGB_PRE
     * @see BufferedImage#TYPE_INT_BGR
     * @see BufferedImage#TYPE_BYTE_GRAY
     */
    private BufferedImage getSupportedEmptyCanvas(int typeRequired) {
        switch (typeRequired) {
            case BufferedImage.TYPE_3BYTE_BGR:
            case BufferedImage.TYPE_4BYTE_ABGR:
            case BufferedImage.TYPE_4BYTE_ABGR_PRE:
            case BufferedImage.TYPE_INT_RGB:
            case BufferedImage.TYPE_INT_ARGB:
            case BufferedImage.TYPE_INT_ARGB_PRE:
            case BufferedImage.TYPE_INT_BGR:
            case BufferedImage.TYPE_BYTE_GRAY:
                return ImageUtils.createEmptyCopy(originalImageHolder.getDimensions(), typeRequired);
            default:
                throw new UnsupportedOperationException(String.format("%s: %d", "This type of image is not supported", typeRequired));
        }
    }

    /**
     * Runs the provided "math" function on each pixel of the image, and returns
     * an image with the results.
     *
     * @param typeRequired the type of the result. The supported types are:
     * <pre>
     * {@link BufferedImage#TYPE_3BYTE_BGR}
     * {@link BufferedImage#TYPE_4BYTE_ABGR}
     * {@link BufferedImage#TYPE_4BYTE_ABGR_PRE}
     * {@link BufferedImage#TYPE_INT_RGB}
     * {@link BufferedImage#TYPE_INT_ARGB}
     * {@link BufferedImage#TYPE_INT_ARGB_PRE}
     * {@link BufferedImage#TYPE_INT_BGR}
     * {@link BufferedImage#TYPE_BYTE_GRAY}
     * </pre>
     *
     * @param mathFunction a {@link Function} that receives and returns an array
     * of {@link Short} values. The array has {@code 4} values in the order that
     * this class uses: {@link ImageColorUtilities#ALPHA}, {@link
     * ImageColorUtilities#RED}, {@link ImageColorUtilities#GREEN}, {@link
     * ImageColorUtilities#BLUE}. The result must have the same order (ARGB) and
     * size, with one exception: {@link BufferedImage#TYPE_BYTE_GRAY} accepts an
     * array with a single value.<br>
     * <strong>NOTE:</strong> this function always uses arrays with the ARGB
     * order, even if the type is BGR, because it handles the translation.
     * @return an image with the changes that the provided function made.
     *
     * TODO: this class uses a lot of memory for the transformations of big
     * images. We need to fix that.
     */
    public BufferedImage mathOnPixels(int typeRequired, Function<Short[], Short[]> mathFunction) {
        //Note: for a type that is not supported, we could use any other one, or throw an error.
        BufferedImage resultImage = getSupportedEmptyCanvas(typeRequired);
        var destinationBuffer = resultImage.getRaster().getDataBuffer();
        //TODO: move the loop and add this inside the case of the byte buffer.
        var translation = ImageColorUtilities.getColorOrder(typeRequired);
        var hasAlpha = resultImage.getAlphaRaster() != null;
        for (int i = 0; i < originalImageHolder.getTotalPixels(); i++) {
            var calculatedPixel = mathFunction.apply(originalImageHolder.getRGB(i));
            switch (destinationBuffer) {
                case DataBufferByte bytesData -> {
                    var byteData = bytesData.getData();//As an alternative, we can use bytesData.getSize() instead of the length, and call .getElem to get the value. But note that this adds the conversion from byte to int.
                    if (typeRequired == BufferedImage.TYPE_BYTE_GRAY) {
                        if (calculatedPixel.length == 1) {
                            byteData[i] = calculatedPixel[0].byteValue();
                        } else {
                            byteData[i] = calculatedPixel[ImageColorUtilities.RED].byteValue();
                        }
                    } else {
                        int bytesPerPixel = hasAlpha ? 4 : 3;
                        var convertedIndex = ImageColorUtilities.getRawIndexForImageIndex(bytesPerPixel, i);
                        final int jumpPerPixel = bytesPerPixel - 1;
                        byteData[convertedIndex] = calculatedPixel[translation[ImageColorUtilities.ALPHA]].byteValue();
                        byteData[convertedIndex + jumpPerPixel - 2] = calculatedPixel[translation[ImageColorUtilities.RED]].byteValue();
                        byteData[convertedIndex + jumpPerPixel - 1] = calculatedPixel[translation[ImageColorUtilities.GREEN]].byteValue();
                        byteData[convertedIndex + jumpPerPixel] = calculatedPixel[translation[ImageColorUtilities.BLUE]].byteValue();
                    }
                }
                case DataBufferInt integerData -> {
                    int resultValue;
                    //Gray scale. For a type that is not gray, just put the same value in the three channels.
                    if (calculatedPixel.length == 1) {
                        resultValue
                                = (hasAlpha ? 0xFF : 0)
                                | calculatedPixel[0] << 16
                                | calculatedPixel[0] << 8
                                | calculatedPixel[0];
                    } else {
                        //Ensure that we put the data in the correct order for the type, using the translation.
                        resultValue
                                = (hasAlpha ? calculatedPixel[translation[ImageColorUtilities.ALPHA]] << 24 : 0)
                                | calculatedPixel[translation[ImageColorUtilities.RED]] << 16
                                | calculatedPixel[translation[ImageColorUtilities.GREEN]] << 8
                                | calculatedPixel[translation[ImageColorUtilities.BLUE]];
                    }
                    //IntegerData.getData()[i]= resultvalue;
                    integerData.setElem(i, resultValue);
                }
                default -> {
                    var point = ImageColorUtilities.getPointForIndex(resultImage.getWidth(), i);
                    //This is slow, but it should not happen in this function. This code is mostly an example of
                    //how to do it if this were the case.
                    if (calculatedPixel.length == 1) {
                        resultImage.setRGB(point.x, point.y,
                                calculatedPixel[0] << 24
                                | calculatedPixel[0] << 16
                                | calculatedPixel[0] << 8
                                | calculatedPixel[0]
                        );
                    } else {
                        resultImage.setRGB(point.x, point.y,
                                calculatedPixel[ImageColorUtilities.ALPHA] << 24
                                | calculatedPixel[ImageColorUtilities.RED] << 16
                                | calculatedPixel[ImageColorUtilities.GREEN] << 8
                                | calculatedPixel[ImageColorUtilities.BLUE]
                        );
                    }
                }

            }
        }
        resultImage.flush();
        return resultImage;
    }

    public void mathOnPixelsByIndex(BiConsumer<Short[], Integer> mathConsumer) {
        for (int i = 0; i < originalImageHolder.getTotalPixels(); i++) {
            mathConsumer.accept(originalImageHolder.getRGB(i), i);
        }
    }

    BufferedImage getBlueForIndex(int index, Color fillColor) {
        return getColorForIndex(index, ImageColorUtilities.BLUE, fillColor);
    }

    BufferedImage getGreenForIndex(int index, Color fillColor) {
        return getColorForIndex(index, ImageColorUtilities.GREEN, fillColor);
    }

    BufferedImage getRedForIndex(int index, Color fillColor) {
        return getColorForIndex(index, ImageColorUtilities.RED, fillColor);
    }

    BufferedImage getAlphaForIndex(int index, Color fillColor) {
        return getColorForIndex(index, ImageColorUtilities.ALPHA, fillColor);
    }

    /**
     * Creates an image for one of the lower 8 bits of a 16-bit color. {@link
     * #getColorForIndex} does it for the upper 8 bits.
     *
     * @param index the bit, 0 is the lowest one.
     * @param channel the channel to read. For a gray image, the three colors
     * are the same.
     * @param fillColor the color for the pixels where the bit is set.
     * @return an image with the fillColor where the bit is set, and white where
     * it is not.
     */
    BufferedImage getLowColorForIndex(int index, int channel, Color fillColor) {
        checkValidChannel(index, channel);
        if (!originalImageHolder.hasLowBits() || (channel == ImageColorUtilities.ALPHA && !originalImageHolder.hasAlpha())) {
            throw new UnsupportedOperationException("The image does not have these bits");
        }
        return createBitImage(index, channel, fillColor, true);
    }

    /**
     * Checks if the index is a valid one.
     *
     * @param index the index to read
     * @param channel the channel to read.
     */
    private static void checkValidChannel(int index, int channel) {
        if (channel < 0 || channel > ImageColorUtilities.BLUE) {
            throw new ArrayIndexOutOfBoundsException("Invalid channel");
        }
        if (index < 0 || index >= 8) {
            throw new ArrayIndexOutOfBoundsException("The specified index (bit) is not present in the image");
        }
    }

    /**
     * Checks if the provided channel is alpha, and if the image has it. If the
     * image has no alpha, it returns an image filled with the alpha value 255
     * (in blue), because the image is fully opaque. In the other cases, it
     * returns null.
     *
     * @param channel the channel to check
     * @return a solid blue image, or null.
     */
    private BufferedImage getBaseImage(int channel) {
        if (channel == ImageColorUtilities.ALPHA && !originalImageHolder.hasAlpha()) {
            var image = ImageUtils.createEmptyCopy(originalImageHolder.getDimensions(), BufferedImage.TYPE_3BYTE_BGR);
            var data = ((DataBufferByte) image.getRaster().getDataBuffer()).getData();
            for (int i = 0; i < data.length; i += 3) {
                data[i] = (byte) ImageColorUtilities.MAXUBYTE;
            }
            return image;
        }
        return null;
    }

    /**
     * Creates an image for one bit of a channel. It has only two colors, so it
     * is stored with 1 bit for each pixel.
     *
     * @param index the bit, 0 is the lowest one.
     * @param channel the channel to read.
     * @param fillColor the color for the pixels where the bit is set.
     * @return an image with the fillColor where the bit is set, and white where
     * it is not.
     */
    BufferedImage getColorForIndex(int index, int channel, Color fillColor) {
        checkValidChannel(index, channel);
        var image = getBaseImage(channel);
        if (Objects.nonNull(image)) {
            return image;
        }
        return createBitImage(index, channel, fillColor, false);
    }

    private BufferedImage createBitImage(int index, int channel, Color fillColor, boolean isLowBit) {
        var size = originalImageHolder.getDimensions();
        var colors = new IndexColorModel(1, 2, new int[]{ImageColorUtilities.RGBMASK, fillColor.getRGB()}, 0, false, -1, DataBuffer.TYPE_BYTE);
        var image = new BufferedImage(size.width, size.height, BufferedImage.TYPE_BYTE_BINARY, colors);
        originalImageHolder.feedBufferWithBitForIndex((DataBufferByte) image.getRaster().getDataBuffer(), channel, index, isLowBit);
        return image;
    }

    /**
     * Creates an image that has the fill color in the pixels where red, green
     * and blue are equal. For example: black (all 0), white (all 1), or any
     * color with three equal values, like "1f1f1f". They are also known as
     * "gray bits", because R, G and B have the same value.
     *
     * @param fill the color for the pixels where the three values are equal.
     * @return an image with those pixels marked. We do not guarantee its type:
     * it can be {@link BufferedImage#TYPE_3BYTE_BGR}, {@link
     * BufferedImage#TYPE_INT_RGB} or any other one.
     * @see <a
     * href="https://web.stanford.edu/class/cs101/image-6-grayscale-adva.html">Grayscale
     * images</a>
     */
    public BufferedImage getSymmetricPixels(Color fill) {
        var image = ImageUtils.createEmptyCopy(originalImageHolder.getDimensions(), BufferedImage.TYPE_BYTE_GRAY);
        var destinationBuffer = (DataBufferByte) image.getRaster().getDataBuffer();
        /* Fill the image with the color of an empty "canvas". */
        Arrays.fill(destinationBuffer.getData(), (byte) 0xFF);
        originalImageHolder.feedBufferWithImageSymmetric(destinationBuffer, image.getType(), (image.getAlphaRaster() != null), fill);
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
        return getImageForChannel(false, ImageColorUtilities.BLUE);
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
        return getImageForChannel(false, ImageColorUtilities.ALPHA);
    }

    /**
     * Returns a copy of the original image that contains only the data of the
     * green channel.
     *
     * @return a BufferedImage with only the green channel. The image is RGB,
     * but it has only the green data.
     */
    public BufferedImage getGreenImage() {
        return getImageForChannel(false, ImageColorUtilities.GREEN);
    }

    /**
     * Returns a copy of the original image that contains only the data of the
     * red channel.
     *
     * @return a BufferedImage with only the red channel. The image is RGB, but
     * it has only the red data.
     */
    public BufferedImage getRedImage() {
        return getImageForChannel(false, ImageColorUtilities.RED);
    }

    /**
     * Creates a new BufferedImage with only the data of the specified channel.
     * The result can be in gray scale OR in color.
     *
     * @param grayImage true if the result must be in gray scale.
     * @param channel the channel to copy.
     * @return a BufferedImage with the information of a single channel.
     */
    BufferedImage getImageForChannel(boolean grayImage, int channel) {
        checkValidChannel(1, channel);
        var image = getBaseImage(channel);
         if (Objects.nonNull(image)) {
            return image;
        }
        image = ImageUtils.createEmptyCopy(originalImageHolder.getDimensions(), (grayImage ? BufferedImage.TYPE_BYTE_GRAY : BufferedImage.TYPE_3BYTE_BGR));
        var destinationBuffer = (DataBufferByte) image.getRaster().getDataBuffer();
        originalImageHolder.feedBufferWithImageChannel(image.getType(),destinationBuffer,channel);
        return image;
    }
    // </editor-fold>
}
