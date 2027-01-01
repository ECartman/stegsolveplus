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
     * Package-private constructor. Creates a new CanvasContainer that loads the
     * image from the source.
     *
     * @param Source the path of the file. It cannot be null.
     * @throws IOException if the file cannot be loaded.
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
     * @param TypeRequired the type of image should be one of the supported types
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
    private BufferedImage getSupportedEmptyCanvas(int TypeRequired) {
        switch (TypeRequired) {
            case BufferedImage.TYPE_3BYTE_BGR:
            case BufferedImage.TYPE_4BYTE_ABGR:
            case BufferedImage.TYPE_4BYTE_ABGR_PRE:
            case BufferedImage.TYPE_INT_RGB:
            case BufferedImage.TYPE_INT_ARGB:
            case BufferedImage.TYPE_INT_ARGB_PRE:
            case BufferedImage.TYPE_INT_BGR:
            case BufferedImage.TYPE_BYTE_GRAY:
                return ImageUtils.createBIemptyCopy(originalImageHolder.getDimensions(), TypeRequired);
            default:
                throw new UnsupportedOperationException(String.format("%s: %d", "This type of image is not supported", TypeRequired));
        }
    }

    /**
     * Runs the provided "math" function on each pixel of the image, and returns
     * an image with the results.
     *
     * @param TypeRequired the type of the result. The supported types are:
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
     * @param MathFunction a {@link Function} that receives and returns an array
     * of {@link Short} values. The array has {@code 4} values in the order that
     * this class uses: {@link CanvasContainer#ALPHA}, {@link
     * CanvasContainer#RED}, {@link CanvasContainer#GREEN}, {@link
     * CanvasContainer#BLUE}. The result must have the same order (ARGB) and
     * size, with one exception: {@link BufferedImage#TYPE_BYTE_GRAY} accepts an
     * array with a single value.<br>
     * <strong>NOTE:</strong> this function always uses arrays with the ARGB
     * order, even if the type is BGR, because it handles the translation.
     * @return an image with the changes that the provided function made.
     *
     * TODO: this class uses a lot of memory for the transformations of big
     * images. We need to fix that.
     */
    public BufferedImage MathOnPixels(int TypeRequired, Function<Short[], Short[]> MathFunction) {
        //Note: for a type that is not supported, we could use any other one, or throw an error.
        BufferedImage ResultImage = getSupportedEmptyCanvas(TypeRequired);
        var Destinationdatabuffer = ResultImage.getRaster().getDataBuffer();
        //TODO: move the loop and add this inside the case of the byte buffer.
        var Translation = ImageColorUtilities.getColorOrder(TypeRequired);
        var hasAlpha = ResultImage.getAlphaRaster() != null;
        for (int i = 0; i < originalImageHolder.getTotalPixels(); i++) {
            var CalculatedPixel = MathFunction.apply(originalImageHolder.getRGB(i));
            switch (Destinationdatabuffer) {
                case DataBufferByte bytesData -> {
                    var byteData = bytesData.getData();//As an alternative, we can use bytesData.getSize() instead of the length, and call .getElem to get the value. But note that this adds the conversion from byte to int.
                    if (TypeRequired == BufferedImage.TYPE_BYTE_GRAY) {
                        if (CalculatedPixel.length == 1) {
                            byteData[i] = CalculatedPixel[0].byteValue();
                        } else {
                            byteData[i] = CalculatedPixel[ImageColorUtilities.RED].byteValue();
                        }
                    } else {
                        int BytesPerPixel = hasAlpha ? 4 : 3;
                        var ConvertedIndex = ImageColorUtilities.getRawIndexForImageIndex(BytesPerPixel, i);
                        final int jumpPerPixel = BytesPerPixel - 1;
                        byteData[ConvertedIndex] = CalculatedPixel[Translation[ImageColorUtilities.ALPHA]].byteValue();
                        byteData[ConvertedIndex + jumpPerPixel - 2] = CalculatedPixel[Translation[ImageColorUtilities.RED]].byteValue();
                        byteData[ConvertedIndex + jumpPerPixel - 1] = CalculatedPixel[Translation[ImageColorUtilities.GREEN]].byteValue();
                        byteData[ConvertedIndex + jumpPerPixel] = CalculatedPixel[Translation[ImageColorUtilities.BLUE]].byteValue();
                    }
                }
                case DataBufferInt IntegerData -> {
                    int resultvalue;
                    //Gray scale. For a type that is not gray, just put the same value in the three channels.
                    if (CalculatedPixel.length == 1) {
                        resultvalue
                                = (hasAlpha ? 0xFF : 0)
                                | CalculatedPixel[0] << 16
                                | CalculatedPixel[0] << 8
                                | CalculatedPixel[0];
                    } else {
                        //Ensure that we put the data in the correct order for the type, using the translation.
                        resultvalue
                                = (hasAlpha ? CalculatedPixel[Translation[ImageColorUtilities.ALPHA]] << 24 : 0)
                                | CalculatedPixel[Translation[ImageColorUtilities.RED]] << 16
                                | CalculatedPixel[Translation[ImageColorUtilities.GREEN]] << 8
                                | CalculatedPixel[Translation[ImageColorUtilities.BLUE]];
                    }
                    //IntegerData.getData()[i]= resultvalue;
                    IntegerData.setElem(i, resultvalue);
                }
                default -> {
                    var point = ImageColorUtilities.getPointForIndex(ResultImage.getWidth(), i);
                    //This is slow, but it should not happen in this function. This code is mostly an example of
                    //how to do it if this were the case.
                    if (CalculatedPixel.length == 1) {
                        ResultImage.setRGB(point.x, point.y,
                                CalculatedPixel[0] << 24
                                | CalculatedPixel[0] << 16
                                | CalculatedPixel[0] << 8
                                | CalculatedPixel[0]
                        );
                    } else {
                        ResultImage.setRGB(point.x, point.y,
                                CalculatedPixel[ImageColorUtilities.ALPHA] << 24
                                | CalculatedPixel[ImageColorUtilities.RED] << 16
                                | CalculatedPixel[ImageColorUtilities.GREEN] << 8
                                | CalculatedPixel[ImageColorUtilities.BLUE]
                        );
                    }
                }

            }
        }
        ResultImage.flush();
        return ResultImage;
    }

    public void MathOnPixelsbyIndex(BiConsumer<Short[], Integer> MathConsumer) {
        for (int i = 0; i < originalImageHolder.getTotalPixels(); i++) {
            MathConsumer.accept(originalImageHolder.getRGB(i), i);
        }
    }

    BufferedImage getBlueForIndex(int Index, Color FillColor) {
        return getColorForIndex(Index, ImageColorUtilities.BLUE, FillColor);
    }

    BufferedImage getGreenForIndex(int Index, Color FillColor) {
        return getColorForIndex(Index, ImageColorUtilities.GREEN, FillColor);
    }

    BufferedImage getRedForIndex(int Index, Color FillColor) {
        return getColorForIndex(Index, ImageColorUtilities.RED, FillColor);
    }

    BufferedImage getAlphaForIndex(int Index, Color FillColor) {
        return getColorForIndex(Index, ImageColorUtilities.ALPHA, FillColor);
    }

    /**
     * Creates an image for one of the lower 8 bits of a 16-bit gray image.
     *
     * @param Index the bit, 0 is the lowest one.
     * @return a black and white image. It is black where the bit is set.
     */
    BufferedImage getLowGrayForIndex(int Index) {
        checkValidChannel(Index, ImageColorUtilities.RED);
        var image = ImageUtils.createBIemptyCopy(originalImageHolder.getDimensions(), BufferedImage.TYPE_BYTE_BINARY);
        for (int i = 0; i < originalImageHolder.getTotalPixels(); i++) {
            var pos = ImageColorUtilities.getPointForIndex(image.getWidth(), i);
            var bit = (originalImageHolder.getLowGrayBits(i) >>> Index) & 0b1;
            image.getRaster().setSample(pos.x, pos.y, 0, 1 - bit);
        }
        return image;
    }

    /**
     * Checks if the index is a valid one.
     *
     * @param Index the index to read
     * @param Channel the channel to read.
     */
    private static void checkValidChannel(int Index, int Channel) {
        if (Channel < 0 || Channel > ImageColorUtilities.BLUE) {
            throw new ArrayIndexOutOfBoundsException("Invalid channel");
        }
        if (Index < 0 || Index >= 8) {
            throw new ArrayIndexOutOfBoundsException("The specified index (bit) is not present in the image");
        }
    }

    /**
     * Checks if the provided channel is alpha, and if the image has it. If the
     * image has no alpha, it returns an image filled with the alpha value 255
     * (in blue), because the image is fully opaque. In the other cases, it
     * returns null.
     *
     * @param Channel the channel to check
     * @return a solid blue image, or null.
     */
    private BufferedImage getBaseImage(int Channel) {
        if (Channel == ImageColorUtilities.ALPHA && !originalImageHolder.hasAlpha()) {
            var image = ImageUtils.createBIemptyCopy(originalImageHolder.getDimensions(), BufferedImage.TYPE_3BYTE_BGR);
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
     * @param Index the bit, 0 is the lowest one.
     * @param Channel the channel to read.
     * @param FillColor the color for the pixels where the bit is set.
     * @return an image with the FillColor where the bit is set, and white where
     * it is not.
     */
    BufferedImage getColorForIndex(int Index, int Channel, Color FillColor) {
        checkValidChannel(Index, Channel);
        var image = getBaseImage(Channel);
        if (Objects.nonNull(image)) {
            return image;
        }
        var size = originalImageHolder.getDimensions();
        var colors = new IndexColorModel(1, 2, new int[]{ImageColorUtilities.RGBMASK, FillColor.getRGB()}, 0, false, -1, DataBuffer.TYPE_BYTE);
        image = new BufferedImage(size.width, size.height, BufferedImage.TYPE_BYTE_BINARY, colors);
        originalImageHolder.feedBufferWithBitForIndex((DataBufferByte) image.getRaster().getDataBuffer(), Channel, Index);
        return image;
    }

    /**
     * Creates an image that has the fill color in the pixels where red, green
     * and blue are equal. For example: black (all 0), white (all 1), or any
     * color with three equal values, like "1f1f1f". They are also known as
     * "gray bits", because R, G and B have the same value.
     *
     * @param Fill the color for the pixels where the three values are equal.
     * @return an image with those pixels marked. We do not guarantee its type:
     * it can be {@link BufferedImage#TYPE_3BYTE_BGR}, {@link
     * BufferedImage#TYPE_INT_RGB} or any other one.
     * @see <a
     * href="https://web.stanford.edu/class/cs101/image-6-grayscale-adva.html">Grayscale
     * images</a>
     */
    public BufferedImage getSymmetricPixels(Color Fill) {
        var image = ImageUtils.createBIemptyCopy(originalImageHolder.getDimensions(), BufferedImage.TYPE_BYTE_GRAY);
        var Destinationdatabuffer = (DataBufferByte) image.getRaster().getDataBuffer();
        /* Fill the image with the color of an empty "canvas". */
        Arrays.fill(Destinationdatabuffer.getData(), (byte) 0xFF);
        originalImageHolder.feedBufferWithImageSymmetric(Destinationdatabuffer, image.getType(), (image.getAlphaRaster() != null), Fill);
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
     * @param GrayImage true if the result must be in gray scale.
     * @param Channel the channel to copy.
     * @return a BufferedImage with the information of a single channel.
     */
    BufferedImage getImageForChannel(boolean GrayImage, int Channel) {
        checkValidChannel(1, Channel);
        var image = getBaseImage(Channel);
         if (Objects.nonNull(image)) {
            return image;
        }
        image = ImageUtils.createBIemptyCopy(originalImageHolder.getDimensions(), (GrayImage ? BufferedImage.TYPE_BYTE_GRAY : BufferedImage.TYPE_3BYTE_BGR));
        var Destinationdatabuffer = (DataBufferByte) image.getRaster().getDataBuffer();
        originalImageHolder.feedBufferWithImageChannel(image.getType(),Destinationdatabuffer,Channel);
        return image;
    }
    // </editor-fold>
}
