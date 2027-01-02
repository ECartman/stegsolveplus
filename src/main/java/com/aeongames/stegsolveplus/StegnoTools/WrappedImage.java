/* 
 *  Copyright © 2025-2027 Eduardo Vindas Cordoba.
 *  
 *  This Source Code Form is subject to the terms of the Mozilla Public
 *  License, v. 2.0. If a copy of the MPL was not distributed with this
 *  file, You can obtain one at https://mozilla.org/MPL/2.0/.
 * 
 */
package com.aeongames.stegsolveplus.StegnoTools;

import java.net.URL;
import java.awt.Color;
import java.awt.color.ColorSpace;
import java.awt.image.ColorModel;
import java.awt.image.IndexColorModel;
import java.awt.image.ComponentColorModel;
import java.util.Objects;
import java.awt.Dimension;
import java.nio.file.Path;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.ClosedByInterruptException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.event.IIOReadUpdateListener;
import java.util.logging.Level;
import java.nio.charset.Charset;
import java.awt.image.DataBuffer;
import com.drew.metadata.Metadata;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.io.BufferedInputStream;
import java.io.ByteArrayInputStream;
import java.awt.image.BufferedImage;
import com.aeongames.edi.utils.visual.ImageUtils;
import java.awt.image.DataBufferInt;
import java.awt.image.DataBufferByte;
import java.nio.file.StandardOpenOption;
import com.drew.imaging.FileType;
import com.drew.imaging.FileTypeDetector;
import com.drew.imaging.ImageMetadataReader;
import com.aeongames.edi.utils.pojo.PropertyPojo;
import com.drew.imaging.ImageProcessingException;
import com.aeongames.edi.utils.error.LoggingHelper;
import com.aeongames.edi.utils.web.LinkReader;
import com.aeongames.edi.utils.web.DownloadResult;
import com.aeongames.edi.utils.web.ProgressListener;
import com.aeongames.edi.utils.text.StringExtractor;
import java.nio.charset.StandardCharsets;

/**
 * This is a wrapper for a {@link BufferedImage}. A BufferedImage can be
 * changed, and we do not want to allow that. So this class loads the image from
 * one of several sources, keeps it with its metadata, and shares only values or
 * copies. It never gives the loaded image to others. If it is created from
 * another BufferedImage, it makes a copy.
 * <p>
 * To consider: we might want to separate the part that loads the image, so it
 * can be extended with dependency injection.
 *
 * @author Eduardo Vindas
 */
public final class WrappedImage {

    /**
     * The name that the servers receive when we download an image.
     */
    private static final String PROGRAM_NAME = "stegsolveplus";
    /**
     * This is the image that we use as the "original". All the calculations
     * read it, and none of them should write to it. This class does not provide
     * it, only copies of it. It is set only once, but not necessarily in the
     * constructor.
     */
    private BufferedImage originalImage;
    /**
     * The metadata of the image file.
     */
    private Metadata imageMetadata;
    /**
     * The array with the data of the {@link #originalImage}. BufferedImage uses
     * synchronization to change its state. We do not need that and it is slow,
     * so we keep a reference to the array. It is an Object because the array
     * can have bytes or integers, and we cannot assume either of them.
     */
    private Object imageDataReference = null;

    /**
     * The complete file of a link or of an encoded text. So the text comes from
     * the same data as the image, and the link is downloaded only once. It is
     * null if the source is a file, or if there are only pixels.
     */
    private byte[] fileData = null;
    /**
     * The first warning of Java about the data of the image, or null.
     */
    private String imageProblem;

    /**
     * The path of the image file.
     */
    private final Path pathSource;
    /**
     * The URL of the image.
     */
    private final URL urlSource;

    public static class ImageReporter {

        private PropertyPojo<String> statusText;
        private PropertyPojo<String> imageBinaryTextSingleByte;
        private PropertyPojo<String> imageBinaryTextWide;

        /**
         * @param statusText the new statusText
         */
        public void setStatusText(PropertyPojo<String> statusText) {
            this.statusText = statusText;
        }

        /**
         * @param imageBinaryTextSingleByte the new imageBinaryTextSingleByte
         */
        public void setImageBinaryTextSingleByte(PropertyPojo<String> imageBinaryTextSingleByte) {
            this.imageBinaryTextSingleByte = imageBinaryTextSingleByte;
        }

        /**
         * @param imageBinaryTextWide the new imageBinaryTextWide
         */
        public void setImageBinaryTextWide(PropertyPojo<String> imageBinaryTextWide) {
            this.imageBinaryTextWide = imageBinaryTextWide;
        }

    }

    // <editor-fold defaultstate="collapsed" desc="Constructors">
    /**
     * Package-private constructor. Creates a new WrappedImage that can load the
     * image from the source.
     *
     * @param source the path of the file. It cannot be null.
     */
    WrappedImage(Path source) {
        pathSource = Objects.requireNonNull(source, "The path is null");
        urlSource = null;
        imageMetadata = null;
    }

    /**
     * Package-private constructor. Creates a new WrappedImage that can load the
     * image from the source.
     *
     * @param source the URL of the file. It cannot be null.
     */
    WrappedImage(URL source) {
        urlSource = Objects.requireNonNull(source, "The URL is null");
        pathSource = null;
        imageMetadata = null;
    }

    /**
     * @param source the complete image file, for example a decoded text. It is
     * not copied.
     */
    WrappedImage(byte[] source) {
        fileData = Objects.requireNonNull(source, "The data is null");
        urlSource = null;
        pathSource = null;
        imageMetadata = null;
    }

    /**
     * Package-private constructor. Creates a new WrappedImage from another
     * image. To keep control of the data, we do not use the provided image. We
     * make a clone of it, and use the clone as our internal image. Note for the
     * caller: if the provided image is no longer needed, please flush it.
     *
     * @param sourceToClone a {@link BufferedImage} that is copied for the
     * analysis. The caller must dispose of the original, if required.
     */
    WrappedImage(final BufferedImage sourceToClone) {
        originalImage = getCloneOfImage(Objects.requireNonNull(sourceToClone, "The source image is null"));
        urlSource = null;
        pathSource = null;
        imageMetadata = null;
    }

    // </editor-fold>
    /**
     * Creates a copy of the provided BufferedImage. The caller is responsible
     * for the original image.
     *
     * @param original the image to copy.
     * @return a copy of the BufferedImage.
     */
    private static BufferedImage getCloneOfImage(BufferedImage original) {
        //The image is not painted on a new one, because that changes the colors that are not in the
        //default palette, and the ones of the transparent pixels.
        var model = original.getColorModel();
        var raster = original.getRaster().createCompatibleWritableRaster(original.getWidth(), original.getHeight());
        original.copyData(raster);
        var clone = new BufferedImage(model, raster, model.isAlphaPremultiplied(), null);
        return clone;
    }

    /**
     * Tells if the image is loaded.
     *
     * @return true if it is loaded
     */
    public boolean isImageLoaded() {
        return Objects.nonNull(originalImage);
    }

    /**
     * @return a new and exact copy. Changes to it do not affect the original.
     */
    public BufferedImage getImageCopy() {
        Objects.requireNonNull(originalImage, "The image is not loaded yet");
        return getCloneOfImage(originalImage);
    }

    /**
     * Creates a copy only to show it in the window. It looks the same, but it
     * can have fewer bits than the original, because that is faster to draw.
     *
     * @return the copy. Changes to it do not affect the original.
     */
    BufferedImage getDisplayCopy() {
        Objects.requireNonNull(originalImage, "The image is not loaded yet");
        var copy = ImageUtils.forDrawing(originalImage);
        return copy == originalImage ? getCloneOfImage(originalImage) : copy;
    }

    /**
     * Creates a smaller copy, for the previews.
     *
     * @param maxWidth the maximum width of the copy.
     * @param maxHeight the maximum height of the copy.
     * @return the copy, or this same object if the image already fits.
     * @throws IOException if the copy cannot be used.
     */
    WrappedImage getSmallCopy(int maxWidth, int maxHeight) throws IOException {
        var copy = ImageUtils.createSmallCopy(originalImage, maxWidth, maxHeight);
        if (copy == originalImage) {
            return this;
        }
        var small = new WrappedImage(copy);
        small.loadImage(null);
        return small;
    }

    /**
     * Returns a copy of the image in gray scale.
     *
     * @return a gray scale image.
     */
    public BufferedImage getGrayScaleCopy() {
        var dim = getDimensions();
        var transform = new BufferedImage((int) dim.getWidth(), (int) dim.getHeight(), BufferedImage.TYPE_BYTE_GRAY);
        var g = transform.createGraphics();
        g.drawImage(originalImage, 0, 0, null);
        g.dispose();
        return transform;
    }

    public void loadImage(Consumer<String> reporterFunction) throws IOException {
        loadImage(reporterFunction, (percent) -> {
        });
    }

    /**
     * Loads the image from its source.
     *
     * @param reporterFunction receives the text of the current step.
     * @param progressFunction receives the percentage of the download, or -1 if
     * the server does not send the size. A file does not report it.
     * @throws IOException if the image cannot be read.
     */
    public void loadImage(Consumer<String> reporterFunction, IntConsumer progressFunction) throws IOException {
        if (reporterFunction == null) {
            reporterFunction = (t) -> {
            };
        }
        if (Objects.nonNull(originalImage)) {
            //The image was provided or is already set.
        } else if (Objects.nonNull(pathSource)) {
            handleFileSource(reporterFunction);
        } else if (Objects.nonNull(urlSource)) {
            handleURLSource(reporterFunction, progressFunction);
        } else {
            reporterFunction.accept(String.format("The size of the image file is %d bytes", fileData.length));
            readImage(fileData, reporterFunction);
        }
        reporterFunction.accept("Setting the color buffers");
        setupDataBuffer();
        reporterFunction.accept(Objects.isNull(imageProblem) ? "Finished processing the image."
                : String.format("Warning: the image is damaged or not complete (%s)", imageProblem));
    }

    public void loadImageText(ImageReporter reporterObject) throws IOException {
        Objects.requireNonNull(reporterObject);
        if (Objects.nonNull(pathSource)) {
            handleFileTextSource(reporterObject);
        } else if (hasFile()) {
            handleMemoryTextSource(reporterObject);
        }
    }

    /**
     * Reads the metadata of the image, and creates the BufferedImage with the
     * color data. Both need to read the data from the start, so each one gets
     * its own stream.
     *
     * @param data the complete file.
     * @throws IOException if there is an error reading the image.
     */
    private void readImage(byte[] data, Consumer<String> reporterFunction) throws IOException {
        try {
            reporterFunction.accept("Reading the image metadata");
            imageMetadata = ImageMetadataReader.readMetadata(new ByteArrayInputStream(data), data.length);
        } catch (ImageProcessingException metaErr) {
            LoggingHelper.getLogger("ReadOnlyBuffImage").log(Level.SEVERE, "Unable to read the metadata of the image", metaErr);
        } catch (IOException | RuntimeException metaErr) {
            //The file is damaged, but the pixels can still be fine.
            imageProblem = describe(metaErr);
            LoggingHelper.getLogger("ReadOnlyBuffImage").log(Level.SEVERE, "Unable to read the metadata of the image", metaErr);
        }
        reporterFunction.accept("Reading the pixels of the image");
        try {
            originalImage = readPixels(data);
        } catch (IOException ex) {
            if (isIncompleteWebP(data)) {
                //Its reader never gives a part of the image, so a second try would only need time.
                throw new IOException("The end of the WebP file is missing, so it cannot be shown", ex);
            }
            originalImage = recoverPixels(data);
            if (Objects.isNull(originalImage)) {
                throw ex;
            }
            if (Objects.isNull(imageProblem)) {
                imageProblem = describe(ex);
            }
            LoggingHelper.getLogger("ReadOnlyBuffImage").log(Level.WARNING, "The image is damaged, only a part of it was read", ex);
        }
        if (Objects.isNull(originalImage)) {
            //Java does not send an error if it does not know the format.
            throw new IOException(unsupportedMessage(data));
        }
        if (Objects.isNull(imageProblem) && isIncompleteWebP(data)) {
            imageProblem = "the end of the file is missing";
        }
    }

    /**
     * The WebP reader does not always notice that the end is missing. Then it
     * fills the rest of the image with colors that are not real. The file
     * starts with its own size, so we can notice it here.
     */
    private static boolean isIncompleteWebP(byte[] data) {
        if (data.length < 12 || !"RIFF".equals(new String(data, 0, 4, StandardCharsets.US_ASCII))
                || !"WEBP".equals(new String(data, 8, 4, StandardCharsets.US_ASCII))) {
            return false;
        }
        long size = Integer.toUnsignedLong(ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN).getInt(4));
        return data.length < size + 8;
    }

    private static String unsupportedMessage(byte[] data) {
        var type = FileType.Unknown;
        try {
            type = FileTypeDetector.detectFileType(new ByteArrayInputStream(data));
        } catch (IOException ex) {
            //It is too short to know what it is.
        }
        return String.format("%s. The supported formats are PNG, JPG, GIF, BMP, TIFF and WebP.", type == FileType.Unknown
                ? "This is not an image, or its format is not known" : String.format("The format %s is not supported", type.getName()));
    }

    private static String describe(Exception ex) {
        return Objects.requireNonNullElse(ex.getMessage(), "the data ends too early");
    }

    /**
     * Reads the part of a damaged image that comes before the damage. The rest
     * of the image stays empty.
     *
     * @return the image, or null if no part of it can be read.
     */
    private static BufferedImage recoverPixels(byte[] data) {
        try (var stream = new ArrayImageInputStream(data)) {
            var reader = ImageIO.getImageReaders(stream).next();
            var counter = new UpdateCounter();
            BufferedImage result = null;
            try {
                reader.addIIOReadUpdateListener(counter);
                reader.setInput(stream, true, true);
                result = reader.getImageTypes(0).next().createBufferedImage(reader.getWidth(0), reader.getHeight(0));
                var parameters = reader.getDefaultReadParam();
                parameters.setDestination(result);
                reader.read(0, parameters);
            } catch (IOException expected) {
                //This is the damage. What was read before it is already in the result.
            } finally {
                reader.dispose();
            }
            return counter.updates > 0 ? result : null;
        } catch (IOException | RuntimeException ex) {
            return null;
        }
    }

    /**
     * Counts how many times the reader wrote pixels.
     */
    private static final class UpdateCounter implements IIOReadUpdateListener {

        private int updates = 0;

        @Override
        public void imageUpdate(ImageReader source, BufferedImage image, int minX, int minY, int width, int height, int periodX, int periodY, int[] bands) {
            updates++;
        }

        @Override
        public void passStarted(ImageReader source, BufferedImage image, int pass, int minPass, int maxPass, int minX, int minY, int periodX, int periodY, int[] bands) {
        }

        @Override
        public void passComplete(ImageReader source, BufferedImage image) {
        }

        @Override
        public void thumbnailPassStarted(ImageReader source, BufferedImage image, int pass, int minPass, int maxPass, int minX, int minY, int periodX, int periodY, int[] bands) {
        }

        @Override
        public void thumbnailUpdate(ImageReader source, BufferedImage image, int minX, int minY, int width, int height, int periodX, int periodY, int[] bands) {
        }

        @Override
        public void thumbnailPassComplete(ImageReader source, BufferedImage image) {
        }
    }

    /**
     * The same as {@link ImageIO#read(java.io.InputStream)}, but it keeps the
     * first warning. Java opens a JPG that is not complete, and only sends a
     * warning.
     */
    private BufferedImage readPixels(byte[] data) throws IOException {
        try (var stream = new ArrayImageInputStream(data)) {
            var readers = ImageIO.getImageReaders(stream);
            if (!readers.hasNext()) {
                return null;
            }
            var reader = readers.next();
            try {
                reader.addIIOReadWarningListener((source, warning) -> {
                    if (Objects.isNull(imageProblem)) {
                        imageProblem = warning;
                    }
                });
                reader.setInput(stream, true, true);
                return readOwnColors(reader);
            } finally {
                reader.dispose();
            }
        }
    }

    /**
     * Reads the image with the colors that are in the file. The WebP reader
     * converts them if the image has a color profile, and that would destroy
     * the data hidden in the lowest bits. Java ignores the profile of a PNG, so
     * here we do the same.
     */
    private static BufferedImage readOwnColors(ImageReader reader) throws IOException {
        var parameters = reader.getDefaultReadParam();
        var fileType = "webp".equalsIgnoreCase(reader.getFormatName()) ? reader.getRawImageType(0) : null;
        if (Objects.isNull(fileType) || fileType.getColorModel().getColorSpace().isCS_sRGB()) {
            return reader.read(0, parameters);
        }
        parameters.setDestinationType(fileType);
        var image = reader.read(0, parameters);
        var result = new BufferedImage(image.getWidth(), image.getHeight(),
                image.getColorModel().hasAlpha() ? BufferedImage.TYPE_4BYTE_ABGR : BufferedImage.TYPE_3BYTE_BGR);
        result.getRaster().setRect(image.getRaster());
        return result;
    }

    private final int MIN_STRING = 3;
    /**
     * The number of characters to collect before the text box is updated.
     */
    private static final int TEXT_GROUP_SIZE = 8192;

    /**
     * Reads the text inside the data of the image.
     *
     * @param bis the stream of the image
     * @param fileSize the size of the data to read from the stream
     * @throws IOException if there is an error reading the image.
     */
    private void readImageText(BufferedInputStream bis, int fileSize, ImageReporter reporterObject) throws IOException {
        //Set the mark to go back in the buffer.
        bis.mark((int) fileSize + 1);
        reporterObject.statusText.setValue("Reading the text from the bytes of the file.");
        readStringFrom(reporterObject.imageBinaryTextSingleByte, MIN_STRING, StandardCharsets.UTF_8, bis, true);
        reporterObject.statusText.setValue("Reading the text with 2 bytes for each character.");
        bis.reset();
        readStringFrom(reporterObject.imageBinaryTextWide, MIN_STRING, StandardCharsets.UTF_16, bis, true);
        bis.reset(); // Reset to the beginning for ImageIO.
    }

    private void readStringFrom(PropertyPojo<String> reporter, int minStringLength, Charset encoding, BufferedInputStream bis, boolean onlyLatin) throws IOException {
        StringExtractor ext = new StringExtractor(encoding, minStringLength, onlyLatin);
        //A file can contain thousands of small texts, so we send them in groups.
        var pending = new StringBuilder();
        ext.readFromBuffer(bis, (t) -> {
            pending.append(t).append('\n');
            if (pending.length() >= TEXT_GROUP_SIZE) {
                reporter.setValue(pending.toString());
                pending.setLength(0);
            }
        });
        if (!pending.isEmpty()) {
            reporter.setValue(pending.toString());
        }
    }

    /**
     * Gets the DataBuffer of the image, and keeps its array for the functions
     * that read the colors.
     */
    private void setupDataBuffer() {
        //Java prepares the color model the first time that it is used, and that fails if several threads
        //do it together. So it is used here once.
        originalImage.getRGB(0, 0);
        if (imageDataReference != null || !fastReadSupported(originalImage.getType())) {
            return;
        }
        var dataBuffer = originalImage.getRaster().getDataBuffer();
        switch (dataBuffer) {
            case DataBufferByte bytesData ->
                imageDataReference = bytesData.getData();
            case DataBufferInt integerData ->
                imageDataReference = integerData.getData();
            default ->
                imageDataReference = null;
        }
    }

    private static boolean fastReadSupported(int type) {
        switch (type) {
            case BufferedImage.TYPE_INT_RGB, BufferedImage.TYPE_INT_ARGB, BufferedImage.TYPE_INT_ARGB_PRE, BufferedImage.TYPE_INT_BGR, BufferedImage.TYPE_3BYTE_BGR, BufferedImage.TYPE_4BYTE_ABGR, BufferedImage.TYPE_4BYTE_ABGR_PRE -> {
                return true;
            }
        }
        return false;
    }

    /**
     * Returns the metadata of the image. TODO: return a copy of the data
     * instead.
     *
     * @return the metadata of the image.
     */
    public Metadata getMetadataCopy() {
        return imageMetadata;
    }

    // <editor-fold defaultstate="collapsed" desc="Source Handlers"> 
    private static IOException missingFile(NoSuchFileException ex) {
        return new IOException(String.format("The file does not exist: %s", ex.getFile()), ex);
    }

    private void handleFileSource(Consumer<String> reporterFunction) throws IOException {
        try {
            var data = Files.readAllBytes(pathSource);
            reporterFunction.accept(String.format("The size of the file is %d bytes", data.length));
            readImage(data, reporterFunction);
        } catch (NoSuchFileException ex) {
            throw missingFile(ex);
        } catch (IOException ex) {
            reporterFunction.accept("Failed to read the file.");
            LoggingHelper.getLogger("ReadOnlyBuffImage").log(Level.SEVERE, "Error reading the image file", ex);
            throw ex;
        }
    }

    private static String readableSize(long bytes) {
        return bytes < 1024 * 1024 ? String.format("%d KB", (bytes + 1023) / 1024) : String.format("%.1f MB", bytes / (1024.0 * 1024.0));
    }

    /**
     * Sends the progress to the window, but only when it looks different. At
     * the end, it sends how the download ended.
     */
    private static final class DownloadReporter implements ProgressListener {

        private final Consumer<String> textReporter;
        private final IntConsumer percentReporter;
        private long downloaded = 0;
        private String state = "";
        private String endText = "";

        private DownloadReporter(Consumer<String> textReporter, IntConsumer percentReporter) {
            this.textReporter = textReporter;
            this.percentReporter = percentReporter;
        }

        @Override
        public void progress(long downloaded, long total) {
            this.downloaded = downloaded;
            int percent = total > 0 ? (int) (downloaded * 100 / total) : -1;
            var newState = percent < 0 ? readableSize(downloaded)
                    : String.format("%s of %s (%d%%)", readableSize(downloaded), readableSize(total), percent);
            if (!newState.equals(state)) {
                state = newState;
                textReporter.accept("Downloading: " + state);
                percentReporter.accept(percent);
            }
        }

        @Override
        public void finished(DownloadResult result) {
            endText = switch (result.getStatus()) {
                case COMPLETED ->
                    String.format("Downloaded %d bytes", downloaded);
                case CANCELLED ->
                    state.isEmpty() ? "Download cancelled before the server answered" : "Download cancelled at " + state;
                case FAILED ->
                    String.format("Download failed, %s: %s", result.getError().getClass().getSimpleName(), result.getError().getMessage());
            };
            textReporter.accept(endText);
        }
    }

    private void handleURLSource(Consumer<String> reporterFunction, IntConsumer progressFunction) throws IOException {
        var downloadReporter = new DownloadReporter(reporterFunction, progressFunction);
        try {
            reporterFunction.accept(String.format("Connecting to %s", urlSource.getHost()));
            progressFunction.accept(-1);
            fileData = new LinkReader(PROGRAM_NAME).read(urlSource, downloadReporter);
            readImage(fileData, reporterFunction);
        } catch (ClosedByInterruptException ex) {
            //The tab was closed. It is not an error of the link.
            LoggingHelper.getLogger("ReadOnlyBuffImage").log(Level.INFO, downloadReporter.endText, ex);
            throw ex;
        } catch (IOException ex) {
            LoggingHelper.getLogger("ReadOnlyBuffImage").log(Level.SEVERE, "Unable to download or read the data", ex);
            throw ex;
        }
    }

    private void handleFileTextSource(ImageReporter reporterObject) throws IOException {
        //We assume that the file exists and is valid.
        int fileSize = 8192;
        try {
            fileSize = (int) Files.size(pathSource);
            reporterObject.statusText.setValue(String.format("The size of the file is %d bytes", fileSize));
        } catch (IOException ex) {
            reporterObject.statusText.setValue("Failed to read the size of the file.");
            LoggingHelper.getLogger("ReadOnlyBuffImage").log(Level.SEVERE, "Unable to read the size of the file", ex);
        }
        /*
         * We cannot process both the metadata and the image in a single pass
         * through the stream with the standard Java APIs or the
         * `metadata-extractor` library. Both `ImageIO.read()` and
         * `ImageMetadataReader.readMetadata()` need to parse the image file
         * independently, and both expect to start at the beginning of the
         * stream. To work around this limitation, we buffer the whole file. So
         * we read the file from the disk only once, but we process its data
         * several times.
         */
        try (var bis = new BufferedInputStream(Files.newInputStream(pathSource, StandardOpenOption.READ), fileSize)) {
            readImageText(bis, fileSize, reporterObject);
        } catch (NoSuchFileException ex) {
            reporterObject.statusText.setValue("The file does not exist.");
            throw missingFile(ex);
        } catch (IOException ex) {
            reporterObject.statusText.setValue("Failed to read the file.");
            LoggingHelper.getLogger("ReadOnlyBuffImage").log(Level.SEVERE, "Error reading the image file", ex);
            throw ex;
        }
    }

    private void handleMemoryTextSource(ImageReporter reporterObject) throws IOException {
        Objects.requireNonNull(fileData, "The image is not loaded yet");
        try (var bis = new BufferedInputStream(new ByteArrayInputStream(fileData))) {
            readImageText(bis, fileData.length, reporterObject);
        }
    }

    // </editor-fold>
    // <editor-fold defaultstate="collapsed" desc="image properties"> 
    /**
     * Returns the dimensions of the original image.
     *
     * @return the dimensions of the original image, or 0 if the image is not
     * set.
     */
    public Dimension getDimensions() {
        if (Objects.isNull(originalImage)) {
            return new Dimension();
        }
        return new Dimension(originalImage.getWidth(), originalImage.getHeight());
    }

    /**
     * Tells if the image has an alpha channel.
     *
     * @return true if this image has alpha, false otherwise.
     */
    public boolean hasAlpha() {
        if (Objects.isNull(originalImage)) {
            return false;
        }
        return originalImage.getColorModel().hasAlpha();
    }

    /**
     * Returns the type of the BufferedImage.
     *
     * @return the type of the BufferedImage.
     * @throws NullPointerException if the image is not set.
     */
    public int getType() {
        return originalImage.getType();
    }

    // </editor-fold>
    // <editor-fold defaultstate="collapsed" desc="Color Functions">
    private static boolean isGray(ColorModel model) {
        return model.getColorSpace().getType() == ColorSpace.TYPE_GRAY;
    }

    /**
     * Tells if the colors have 16 bits.
     *
     * @return true if each color of this image also has 8 lower bits.
     */
    public boolean hasLowBits() {
        return hasLowBits(originalImage.getColorModel());
    }

    private static boolean hasLowBits(ColorModel model) {
        return model instanceof ComponentColorModel && model.getTransferType() == DataBuffer.TYPE_USHORT && model.getComponentSize(0) == 16;
    }

    /**
     * Tells if this is a gray image, where red, green and blue are the same
     * value.
     *
     * @return true if the image is gray, with or without alpha.
     */
    public boolean isGray() {
        return isGray(originalImage.getColorModel());
    }

    /**
     * Reads a complete row. This is much faster than reading the pixels one by
     * one. Several threads can use it at the same time.
     *
     * @param y the row to read.
     * @param pixels receives the colors, with 8 bits each: alpha, red, green and
     * blue, where blue is the lowest one. It needs one position for each pixel
     * of the row.
     * @param useLowBits false for the upper 8 bits of each color, which are all of
     * them in most images. True for the lower 8 bits of a 16-bit color, only if
     * {@link #hasLowBits()} is true.
     */
    void readRow(int y, int[] pixels, boolean useLowBits) {
        final int width = originalImage.getWidth();
        switch (imageDataReference) {
            case byte[] bytesData -> {
                final boolean hasAlpha = hasAlpha();
                int position = y * width * (hasAlpha ? 4 : 3);
                for (int x = 0; x < width; x++) {
                    int alpha = hasAlpha ? bytesData[position++] : ImageColorUtilities.MAXUBYTE;
                    pixels[x] = alpha << 24 | (bytesData[position] & 0xFF) | (bytesData[position + 1] & 0xFF) << 8 | (bytesData[position + 2] & 0xFF) << 16;
                    position += 3;
                }
            }
            case int[] integerData -> {
                final boolean isBGR = getType() == BufferedImage.TYPE_INT_BGR;
                final int solid = hasAlpha() ? 0 : ~ImageColorUtilities.RGBMASK;
                for (int x = 0, position = y * width; x < width; x++, position++) {
                    //Without the alpha byte, the reverse of BGR has the colors one byte too high.
                    pixels[x] = solid | (isBGR ? Integer.reverseBytes(integerData[position]) >>> 8 : integerData[position]);
                }
            }
            case null, default ->
                readRowOfOtherType(y, pixels, useLowBits);
        }
    }

    private static int readSample(Object samples, int position, int shift) {
        return (samples instanceof short[] values ? values[position] >>> shift : ((byte[]) samples)[position]) & 0xFF;
    }

    /**
     * {@link ColorModel#getRed(Object)} applies the sRGB curve to gray images, and
     * it rounds the colors of 16 bits. Both change the bits. So for them this uses
     * the values that are stored in the raster.
     */
    private void readRowOfOtherType(int y, int[] pixels, boolean useLowBits) {
        final int width = originalImage.getWidth();
        final var model = originalImage.getColorModel();
        if (model instanceof IndexColorModel palette) {
            originalImage.getRaster().getSamples(0, y, width, 1, 0, pixels);
            for (int x = 0; x < width; x++) {
                pixels[x] = palette.getRGB(pixels[x]);
            }
        } else if (hasLowBits(model) || (isGray(model) && model.getTransferType() == DataBuffer.TYPE_BYTE)) {
            //getPixels does the same, but it is much slower.
            final var samples = originalImage.getRaster().getDataElements(0, y, width, 1, null);
            final int bands = originalImage.getRaster().getNumBands();
            final int shift = hasLowBits(model) && !useLowBits ? 8 : 0;
            final int green = isGray(model) ? 0 : 1;
            final int alpha = model.hasAlpha() ? model.getNumColorComponents() : -1;
            for (int x = 0, position = 0; x < width; x++, position += bands) {
                int solid = alpha < 0 ? ImageColorUtilities.MAXUBYTE : readSample(samples, position + alpha, shift);
                pixels[x] = solid << 24
                        | readSample(samples, position, shift) << 16
                        | readSample(samples, position + green, shift) << 8
                        | readSample(samples, position + 2 * green, shift);
            }
        } else {
            //The types that are not common.
            for (int x = 0; x < width; x++) {
                var data = originalImage.getRaster().getDataElements(x, y, null);
                if (isGray(model)) {
                    int gray = originalImage.getRaster().getSample(x, y, 0) & 0xFF;
                    pixels[x] = model.getAlpha(data) << 24 | gray << 16 | gray << 8 | gray;
                } else {
                    pixels[x] = model.getRGB(data);
                }
            }
        }
    }

    // </editor-fold>
    /**
     * Returns the path of the file that was used (or will be used) to load the
     * image.
     *
     * @return the path, or null if this image does not come from a file.
     */
    public Path getFileSource() {
        return pathSource;
    }

    /**
     * Returns the {@code URL} that was used (or will be used) to load the
     * image.
     *
     * @return the {@code URL}, or null if this image does not come from a link.
     */
    public URL getURLSource() {
        return urlSource;
    }

    /**
     * @return false if there are only pixels. Then there is no metadata, and no
     * text to search.
     */
    boolean hasFile() {
        return Objects.nonNull(pathSource) || Objects.nonNull(urlSource) || Objects.nonNull(fileData);
    }

}
