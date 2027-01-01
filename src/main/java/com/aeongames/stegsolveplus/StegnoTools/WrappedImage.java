/* 
 *  Copyright © 2025,2026 Eduardo Vindas Cordoba.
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
import java.awt.image.ComponentColorModel;
import java.util.Objects;
import java.awt.Dimension;
import java.nio.file.Path;
import java.io.IOException;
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
    private Metadata Imagemetadata;
    /**
     * The array with the data of the {@link #originalImage}. BufferedImage uses
     * synchronization to change its state. We do not need that and it is slow,
     * so we keep a reference to the array. It is an Object because the array
     * can have bytes or integers, and we cannot assume either of them.
     */
    private Object ImageDataReference = null;

    /**
     * The complete file of a link or of an encoded text. So the text comes from
     * the same data as the image, and the link is downloaded only once. It is
     * null if the source is a file, or if there are only pixels.
     */
    private byte[] FileData = null;
    /**
     * The first warning of Java about the data of the image, or null.
     */
    private String ImageProblem;

    /**
     * The path of the image file.
     */
    private final Path PathSource;
    /**
     * The URL of the image.
     */
    private final URL UrlSource;

    public static class ImageReporter {

        private PropertyPojo<String> StatusText;
        private PropertyPojo<String> ImageBinaryTextSingleByte;
        private PropertyPojo<String> ImageBinaryTextWide;

        /**
         * @param StatusText the new StatusText
         */
        public void setStatusText(PropertyPojo<String> StatusText) {
            this.StatusText = StatusText;
        }

        /**
         * @param ImageBinaryTextSingleByte the new ImageBinaryTextSingleByte
         */
        public void setImageBinaryTextSingleByte(PropertyPojo<String> ImageBinaryTextSingleByte) {
            this.ImageBinaryTextSingleByte = ImageBinaryTextSingleByte;
        }

        /**
         * @param ImageBinaryTextWide the new ImageBinaryTextWide
         */
        public void setImageBinaryTextWide(PropertyPojo<String> ImageBinaryTextWide) {
            this.ImageBinaryTextWide = ImageBinaryTextWide;
        }

    }

    // <editor-fold defaultstate="collapsed" desc="Constructors">
    /**
     * Package-private constructor. Creates a new WrappedImage that loads the
     * image from the source.
     *
     * @param Source the path of the file. It cannot be null.
     * @throws IOException if the file cannot be loaded.
     */
    WrappedImage(Path Source) {
        PathSource = Objects.requireNonNull(Source, "The path is null");
        UrlSource = null;
        Imagemetadata = null;
    }

    /**
     * Package-private constructor. Creates a new WrappedImage that loads the
     * image from the source.
     *
     * @param Source the URL of the file. It cannot be null.
     */
    WrappedImage(URL Source) {
        UrlSource = Objects.requireNonNull(Source, "The URL is null");
        PathSource = null;
        Imagemetadata = null;
    }

    /**
     * @param Source the complete image file, for example a decoded text. It is
     * not copied.
     */
    WrappedImage(byte[] Source) {
        FileData = Objects.requireNonNull(Source, "The data is null");
        UrlSource = null;
        PathSource = null;
        Imagemetadata = null;
    }

    /**
     * Package-private constructor. Creates a new WrappedImage from another
     * image. To keep control of the data, we do not use the provided image. We
     * make a clone of it, and use the clone as our internal image. Note for the
     * caller: if the provided image is no longer needed, please flush it.
     *
     * @param SourceToClone a {@link BufferedImage} that is copied for the
     * analysis. The caller must dispose of the original, if required.
     */
    WrappedImage(final BufferedImage SourceToClone) {
        originalImage = getCloneofImage(Objects.requireNonNull(SourceToClone, "The source image is null"));
        UrlSource = null;
        PathSource = null;
        Imagemetadata = null;
    }

    // </editor-fold>
    /**
     * Creates a copy of the provided BufferedImage. The caller is responsible
     * for the original image.
     *
     * @param original the image to copy.
     * @return a copy of the BufferedImage.
     */
    private static BufferedImage getCloneofImage(BufferedImage original) {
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
        return getCloneofImage(originalImage);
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

    public void LoadImage(Consumer<String> ReporterFunction) throws IOException {
        LoadImage(ReporterFunction, (percent) -> {
        });
    }

    /**
     * Loads the image from its source.
     *
     * @param ReporterFunction receives the text of the current step.
     * @param ProgressFunction receives the percentage of the download, or -1 if
     * the server does not send the size. A file does not report it.
     * @throws IOException if the image cannot be read.
     */
    public void LoadImage(Consumer<String> ReporterFunction, IntConsumer ProgressFunction) throws IOException {
        if (ReporterFunction == null) {
            ReporterFunction = (t) -> {
            };
        }
        if (Objects.nonNull(originalImage)) {
            //The image was provided or is already set.
        } else if (Objects.nonNull(PathSource)) {
            handleFileSource(ReporterFunction);
        } else if (Objects.nonNull(UrlSource)) {
            handleURLSource(ReporterFunction, ProgressFunction);
        } else {
            ReporterFunction.accept(String.format("The size of the image file is %d bytes", FileData.length));
            ReadImage(FileData, ReporterFunction);
        }
        ReporterFunction.accept("Setting the color buffers");
        setupDataBuffer();
        ReporterFunction.accept(Objects.isNull(ImageProblem) ? "Finished processing the image."
                : String.format("Warning: the image is damaged or not complete (%s)", ImageProblem));
    }

    public void LoadImageText(ImageReporter ReporterObject) throws IOException {
        Objects.requireNonNull(ReporterObject);
        if (Objects.nonNull(PathSource)) {
            handleFiletextSource(ReporterObject);
        } else if (hasFile()) {
            handleMemorytextSource(ReporterObject);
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
    private void ReadImage(byte[] data, Consumer<String> ReporterFunction) throws IOException {
        try {
            ReporterFunction.accept("Reading the image metadata");
            Imagemetadata = ImageMetadataReader.readMetadata(new ByteArrayInputStream(data), data.length);
        } catch (ImageProcessingException MetaErr) {
            LoggingHelper.getLogger("ReadOnlyBuffImage").log(Level.SEVERE, "Unable to read the metadata of the image", MetaErr);
        } catch (IOException | RuntimeException MetaErr) {
            //The file is damaged, but the pixels can still be fine.
            ImageProblem = describe(MetaErr);
            LoggingHelper.getLogger("ReadOnlyBuffImage").log(Level.SEVERE, "Unable to read the metadata of the image", MetaErr);
        }
        ReporterFunction.accept("Reading the pixels of the image");
        try {
            originalImage = readPixels(data);
        } catch (IOException ex) {
            originalImage = recoverPixels(data);
            if (Objects.isNull(originalImage)) {
                throw ex;
            }
            if (Objects.isNull(ImageProblem)) {
                ImageProblem = describe(ex);
            }
            LoggingHelper.getLogger("ReadOnlyBuffImage").log(Level.WARNING, "The image is damaged, only a part of it was read", ex);
        }
        if (Objects.isNull(originalImage)) {
            //Java does not send an error if it does not know the format.
            throw new IOException(unsupportedMessage(data));
        }
    }

    private static String unsupportedMessage(byte[] data) {
        var type = FileType.Unknown;
        try {
            type = FileTypeDetector.detectFileType(new ByteArrayInputStream(data));
        } catch (IOException ex) {
            //It is too short to know what it is.
        }
        return String.format("%s. The supported formats are PNG, JPG, GIF, BMP and TIFF.", type == FileType.Unknown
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
        try (var stream = ImageIO.createImageInputStream(new ByteArrayInputStream(data))) {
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
        try (var stream = ImageIO.createImageInputStream(new ByteArrayInputStream(data))) {
            var readers = ImageIO.getImageReaders(stream);
            if (!readers.hasNext()) {
                return null;
            }
            var reader = readers.next();
            try {
                reader.addIIOReadWarningListener((source, warning) -> {
                    if (Objects.isNull(ImageProblem)) {
                        ImageProblem = warning;
                    }
                });
                reader.setInput(stream, true, true);
                return reader.read(0, reader.getDefaultReadParam());
            } finally {
                reader.dispose();
            }
        }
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
     * @param filesize the size of the data to read from the stream
     * @throws IOException if there is an error reading the image.
     */
    private void ReadImageText(BufferedInputStream bis, int filesize, ImageReporter ReporterObject) throws IOException {
        //Set the mark to go back in the buffer.
        bis.mark((int) filesize + 1);
        ReporterObject.StatusText.setValue("Reading the text from the bytes of the file.");
        ReadStringfrom(ReporterObject.ImageBinaryTextSingleByte, MIN_STRING, StandardCharsets.UTF_8, bis, true);
        ReporterObject.StatusText.setValue("Resetting the stream");
        bis.reset();
        ReadStringfrom(ReporterObject.ImageBinaryTextWide, MIN_STRING, StandardCharsets.UTF_16, bis, true);
        bis.reset(); // Reset to the beginning for ImageIO.
    }

    private void ReadStringfrom(PropertyPojo<String> reporter, int MinStringLength, Charset Encoding, BufferedInputStream bis, boolean onlyLatin) throws IOException {
        StringExtractor ext = new StringExtractor(Encoding, MinStringLength, onlyLatin);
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
        if (ImageDataReference != null || !FastReadSupported(originalImage.getType())) {
            return;
        }
        var databuffer = originalImage.getRaster().getDataBuffer();
        switch (databuffer) {
            case DataBufferByte bytesData ->
                ImageDataReference = bytesData.getData();
            case DataBufferInt IntegerData ->
                ImageDataReference = IntegerData.getData();
            default ->
                ImageDataReference = null;
        }
    }

    private static boolean FastReadSupported(int type) {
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
        return Imagemetadata;
    }

    // <editor-fold defaultstate="collapsed" desc="Source Handlers"> 
    private static IOException missingFile(NoSuchFileException ex) {
        return new IOException(String.format("The file does not exist: %s", ex.getFile()), ex);
    }

    private void handleFileSource(Consumer<String> ReporterFunction) throws IOException {
        try {
            var data = Files.readAllBytes(PathSource);
            ReporterFunction.accept(String.format("The size of the file is %d bytes", data.length));
            ReadImage(data, ReporterFunction);
        } catch (NoSuchFileException ex) {
            throw missingFile(ex);
        } catch (IOException ex) {
            ReporterFunction.accept("Failed to read the file.");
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

    private void handleURLSource(Consumer<String> ReporterFunction, IntConsumer ProgressFunction) throws IOException {
        var downloadReporter = new DownloadReporter(ReporterFunction, ProgressFunction);
        try {
            ReporterFunction.accept(String.format("Connecting to %s", UrlSource.getHost()));
            ProgressFunction.accept(-1);
            FileData = new LinkReader(PROGRAM_NAME).read(UrlSource, downloadReporter);
            ReadImage(FileData, ReporterFunction);
        } catch (ClosedByInterruptException ex) {
            //The tab was closed. It is not an error of the link.
            LoggingHelper.getLogger("ReadOnlyBuffImage").log(Level.INFO, downloadReporter.endText, ex);
            throw ex;
        } catch (IOException ex) {
            LoggingHelper.getLogger("ReadOnlyBuffImage").log(Level.SEVERE, "Unable to download or read the data", ex);
            throw ex;
        }
    }

    private void handleFiletextSource(ImageReporter ReporterObject) throws IOException {
        //We assume that the file exists and is valid.
        int filesize = 8192;
        try {
            filesize = (int) Files.size(PathSource);
            ReporterObject.StatusText.setValue(String.format("The size of the file is %d bytes", filesize));
        } catch (IOException ex) {
            ReporterObject.StatusText.setValue("Failed to read the size of the file.");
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
        try (var bis = new BufferedInputStream(Files.newInputStream(PathSource, StandardOpenOption.READ), filesize)) {
            ReadImageText(bis, filesize, ReporterObject);
        } catch (NoSuchFileException ex) {
            ReporterObject.StatusText.setValue("The file does not exist.");
            throw missingFile(ex);
        } catch (IOException ex) {
            ReporterObject.StatusText.setValue("Failed to read the file.");
            LoggingHelper.getLogger("ReadOnlyBuffImage").log(Level.SEVERE, "Error reading the image file", ex);
            throw ex;
        }
    }

    private void handleMemorytextSource(ImageReporter ReporterObject) throws IOException {
        Objects.requireNonNull(FileData, "The image is not loaded yet");
        try (var bis = new BufferedInputStream(new ByteArrayInputStream(FileData))) {
            ReadImageText(bis, FileData.length, ReporterObject);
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

    /**
     * Returns the total number of pixels of this image.
     *
     * @return the total number of pixels of the original image.
     */
    public int getTotalPixels() {
        return originalImage.getWidth() * originalImage.getHeight();
    }

    // </editor-fold>
    // <editor-fold defaultstate="collapsed" desc="Color Functions">
    /**
     * Reads the color at the specified position, as an integer between 0 and
     * 0xFF (255). It is safe to cast it to a short, or to use it as an unsigned
     * byte. (But remember that Java has no unsigned types, so a byte uses two's
     * complement.)
     *
     * @param Channel the color channel. It must be one of the following:
     * <pre>
     * {@link ImageColorUtilities#ALPHA}
     * {@link ImageColorUtilities#RED}
     * {@link ImageColorUtilities#GREEN}
     * {@link ImageColorUtilities#BLUE}
     * </pre>
     *
     * @param LinearPosition the position of the pixel, from the first pixel to
     * the last one of the image.
     * @return the color, as an integer between 0 and 0xFF (255).
     */
    public int getColor(int Channel, int LinearPosition) {
        if (Channel == ImageColorUtilities.ALPHA && !hasAlpha()) {
            return ImageColorUtilities.MAXUBYTE;//The image is fully opaque.
        }
        int readvalue;
        switch (ImageDataReference) {
            case byte[] bytesData ->
                readvalue = ImageColorUtilities.convertToUnsigned(ImageColorUtilities.getColorPixelByte(originalImage.getType(), hasAlpha(), bytesData, Channel, LinearPosition));
            case int[] IntegerData ->
                readvalue = ImageColorUtilities.getColorPixelInt(originalImage.getType(), hasAlpha(), IntegerData, Channel, LinearPosition);
            case null, default -> {
                var pos = ImageColorUtilities.getPointForIndex(originalImage.getWidth(), LinearPosition);
                readvalue = getColorDefaultMethod(Channel, pos.x, pos.y);
            }
        }
        return readvalue;
    }

    private int getColorDefaultMethod(int Channel, int x, int y) {
        return readColor(originalImage, Channel, x, y);
    }

    /**
     * Reads the color of a pixel. {@link ColorModel#getRed(Object)} applies the
     * sRGB curve to gray images, and that changes the bits. So for gray images
     * we read the value that is stored in the raster.
     */
    private static int readColor(BufferedImage image, int Channel, int x, int y) {
        var model = image.getColorModel();
        if (is16Bit(model) && model instanceof ComponentColorModel) {
            //The color model rounds the value, and that changes the bits too.
            int band = Channel == ImageColorUtilities.ALPHA ? model.getNumColorComponents()
                    : isGray(model) ? 0 : Channel - ImageColorUtilities.RED;
            return image.getRaster().getSample(x, y, band) >>> 8;
        }
        if (Channel != ImageColorUtilities.ALPHA && isGray(model)) {
            return image.getRaster().getSample(x, y, 0);
        }
        var data = image.getRaster().getDataElements(x, y, null);
        return switch (Channel) {
            case ImageColorUtilities.ALPHA ->
                model.getAlpha(data);
            case ImageColorUtilities.RED ->
                model.getRed(data);
            case ImageColorUtilities.GREEN ->
                model.getGreen(data);
            case ImageColorUtilities.BLUE ->
                model.getBlue(data);
            default ->
                throw new IndexOutOfBoundsException(String.format("Invalid channel %d", Channel));
        };
    }

    private static boolean isGray(ColorModel model) {
        return model.getColorSpace().getType() == ColorSpace.TYPE_GRAY;
    }

    private static boolean is16Bit(ColorModel model) {
        return model.getComponentSize(0) == 16;
    }

    /**
     * The color functions return only the upper 8 bits of each color.
     *
     * @return true if this is a gray image that also has 8 lower bits.
     */
    public boolean hasLowGrayBits() {
        return isGray(originalImage.getColorModel()) && is16Bit(originalImage.getColorModel());
    }

    /**
     * @param LinearPosition the position of the pixel, from the first pixel to
     * the last one of the image.
     * @return the lower 8 bits of the pixel of a 16-bit gray image.
     */
    int getLowGrayBits(int LinearPosition) {
        var pos = ImageColorUtilities.getPointForIndex(originalImage.getWidth(), LinearPosition);
        return originalImage.getRaster().getSample(pos.x, pos.y, 0) & ImageColorUtilities.MAXUBYTE;
    }

    /**
     * Returns the ARGB data of the desired position.
     *
     * @param LinearPosition the position of the pixel, from the first pixel to
     * the last one of the image.
     * @return an array that contains the ARGB data, in the order that this
     * class defines (ARGB).
     * @see ImageColorUtilities#ALPHA
     * @see ImageColorUtilities#RED
     * @see ImageColorUtilities#GREEN
     * @see ImageColorUtilities#BLUE
     */
    public Short[] getRGB(int LinearPosition) {
        if (LinearPosition < 0 && LinearPosition > getTotalPixels()) {
            throw new ArrayIndexOutOfBoundsException("The specified index is not present in the image");
        }
        var result = new Short[4];
        result[ImageColorUtilities.BLUE] = (short) getBlue(LinearPosition);
        result[ImageColorUtilities.GREEN] = (short) getGreen(LinearPosition);
        result[ImageColorUtilities.RED] = (short) getRed(LinearPosition);
        result[ImageColorUtilities.ALPHA] = (short) getAlpha(LinearPosition);
        return result;
    }

    /**
     * Returns the "intensity" of the alpha of a pixel. If the image has no
     * alpha, the pixel is fully opaque.
     *
     * @param LinearPosition the position of the pixel, from the first pixel to
     * the last one of the image.
     * @return the intensity of the alpha channel, or 0xFF if there is none
     * (fully opaque).
     */
    public int getAlpha(int LinearPosition) {
        if (!hasAlpha()) {
            return ImageColorUtilities.MAXUBYTE;//The image is fully opaque.
        }
        return getColor(ImageColorUtilities.ALPHA, LinearPosition);
    }

    public int getRed(int LinearPosition) {
        return getColor(ImageColorUtilities.RED, LinearPosition);
    }

    public int getGreen(int LinearPosition) {
        return getColor(ImageColorUtilities.GREEN, LinearPosition);
    }

    public int getBlue(int LinearPosition) {
        return getColor(ImageColorUtilities.BLUE, LinearPosition);
    }

    // </editor-fold>
    /**
     * Returns the path of the file that was used (or will be used) to load the
     * image.
     *
     * @return the path, or null if this image does not come from a file.
     */
    public Path getFileSource() {
        return PathSource;
    }

    /**
     * Returns the {@code URL} that was used (or will be used) to load the
     * image.
     *
     * @return the {@code URL}, or null if this image does not come from a link.
     */
    public URL getURLSource() {
        return UrlSource;
    }

    /**
     * @return false if there are only pixels. Then there is no metadata, and no
     * text to search.
     */
    boolean hasFile() {
        return Objects.nonNull(PathSource) || Objects.nonNull(UrlSource) || Objects.nonNull(FileData);
    }

    void feedBufferWithImageChannel(int type, DataBufferByte Destinationdatabuffer, int Channel) {
        //NOTE: the alpha channel becomes visible in the blue or red channel (if the image is not
        //gray).
        switch (ImageDataReference) {
            case byte[] bytesData ->
                cloneChannelBytes(originalImage.getType(), type, hasAlpha(), false, bytesData, Destinationdatabuffer, Channel);
            case int[] IntegerData ->
                cloneChannelInt(originalImage.getType(), type, hasAlpha(), false, IntegerData, Destinationdatabuffer, Channel);
            case null, default -> {
                cloneChannelDefault(Channel, originalImage, getTotalPixels(), type, Destinationdatabuffer.getData());
            }
        }
    }

    void feedBufferWithImageSymmetric(DataBufferByte Destinationdatabuffer, int type, boolean DestAlpha, Color Fill) {
        switch (ImageDataReference) {
            case byte[] bytesData -> {
                ImageColorUtilities.DrawSymmetricBytes(originalImage.getType(), type, hasAlpha(), DestAlpha, bytesData, Destinationdatabuffer, Fill);
            }
            case int[] IntegerData ->
                ImageColorUtilities.DrawSymmetricInt(originalImage.getType(), type, DestAlpha, IntegerData, Destinationdatabuffer, Fill);
            case null, default -> {
                var rgbfill = ImageColorUtilities.getRGBArray(Fill);
                var Destdata = Destinationdatabuffer.getData();
                for (int i = 0; i < getTotalPixels(); i++) {//Should we do the loop once we know the type of the buffer, and avoid 1 calculation?
                    var pos = ImageColorUtilities.getPointForIndex(originalImage.getWidth(), i);
                    var data = originalImage.getRaster().getDataElements(pos.x, pos.y, null);
                    var green = originalImage.getColorModel().getGreen(data);
                    var same
                            = originalImage.getColorModel().getRed(data) == green
                            && green == originalImage.getColorModel().getBlue(data);
                    if (same) {
                        var baseindex = i;//getRawIndexForImageIndex(3, i);
                        Destdata[baseindex] = rgbfill[2];
                        //Destdata[baseindex + 1] = rgbfill[1];
                        //Destdata[baseindex + 2] = rgbfill[0];
                    }
                }
            }

        }
    }

    /**
     * Copies one bit of a channel to an image that has 1 bit for each pixel.
     *
     * @param destination the data of the new image. All its bits must be 0.
     * @param Channel the channel to read.
     * @param Index the bit to copy, 0 is the lowest one.
     */
    void feedBufferWithBitForIndex(DataBufferByte destination, int Channel, int Index) {
        final int width = originalImage.getWidth();
        //Each byte has 8 pixels, and each row starts in a new byte.
        final int rowBytes = (width + 7) / 8;
        final var bits = destination.getData();
        for (int i = 0; i < getTotalPixels(); i++) {
            final int x = i % width;
            final int y = i / width;
            int value = switch (ImageDataReference) {
                case byte[] bytesData ->
                    ImageColorUtilities.convertToUnsigned(ImageColorUtilities.getColorPixelByte(getType(), hasAlpha(), bytesData, Channel, i));
                case int[] IntegerData ->
                    ImageColorUtilities.getColorPixelInt(getType(), hasAlpha(), IntegerData, Channel, i);
                case null, default ->
                    getColorDefaultMethod(Channel, x, y);
            };
            if (((value >>> Index) & 0b1) != 0) {
                bits[y * rowBytes + x / 8] |= (byte) (0x80 >>> (x % 8));
            }
        }
    }

    // <editor-fold defaultstate="collapsed" desc="Clone Channels"> 
    /**
     * <strong>This function should not be called from a loop if several threads
     * use the same {@link DataBufferByte}. That object is synchronized, so it
     * would be slow.</strong>
     *
     * @param SourceType the type of the source image
     * @param DestinationType the type of the destination image
     * @param hasAlpha true if the source has alpha
     * @param destHasAlpha true if the destination has alpha
     * @param SrcBuffer the source
     * @param Destinationdatabuffer the destination
     * @param Channel the channel to copy
     */
    private static void cloneChannelBytes(int SourceType, int DestinationType, boolean hasAlpha, boolean destHasAlpha, byte[] SrcBuffer, DataBufferByte Destinationdatabuffer, int Channel) {
        //Navigation of the source.
        int srcBytesPerPixel = hasAlpha ? 4 : 3;
        int jumpPerPixel = srcBytesPerPixel - 1;
        var destData = Destinationdatabuffer.getData();
        var srcTranslatedChannel = ImageColorUtilities.getColorTranslation(SourceType, Channel);
        //Navigation of the destination.
        int destBytesPerPixel;
        if (DestinationType == BufferedImage.TYPE_BYTE_GRAY) {
            destBytesPerPixel = 1;
        } else {
            destBytesPerPixel = destHasAlpha ? 4 : 3;
        }
        var destTranslatedChannel = ImageColorUtilities.getColorTranslation(DestinationType, Channel);
        if (hasAlpha && destHasAlpha && Channel == ImageColorUtilities.ALPHA) {
            destTranslatedChannel++; //Make the alpha visible if there is an alpha channel. If there is none, this calculation is not required.
        }
        for (int Sourceindex = 0, destindex = 0; Sourceindex + jumpPerPixel < SrcBuffer.length; Sourceindex += srcBytesPerPixel, destindex += destBytesPerPixel) {
            destData[destindex + destTranslatedChannel] = SrcBuffer[Sourceindex + srcTranslatedChannel];
        }
    }

    /**
     * <strong>This function should not be called from a loop if several threads
     * use the same {@link DataBufferByte}. That object is synchronized, so it
     * would be slow.</strong>
     *
     * @param SourceType the type of the source image
     * @param DestinationType the type of the destination image
     * @param hasAlpha true if the source has alpha
     * @param destHasAlpha true if the destination has alpha
     * @param IntegersData the source
     * @param Destinationdatabuffer the destination
     * @param Channel the channel to copy
     */
    private static void cloneChannelInt(int SourceType, int DestinationType, boolean hasAlpha, boolean destHasAlpha, int[] SrcData, DataBufferByte Destinationdatabuffer, int Channel) {
        int destBytesPerPixel;
        if (DestinationType == BufferedImage.TYPE_BYTE_GRAY) {
            destBytesPerPixel = 1;
        } else {
            destBytesPerPixel = destHasAlpha ? 4 : 3;
        }
        var DestbyteData = Destinationdatabuffer.getData();
        var destTranslatedChannel = ImageColorUtilities.getColorTranslation(DestinationType, Channel);

        var srcTranslatedChannel = ImageColorUtilities.getColorTranslation(SourceType, Channel);

        var shift = 0;
        if (hasAlpha && !destHasAlpha && Channel == ImageColorUtilities.ALPHA) {
            // Leave the shift as 0, to make the alpha visible in the blue or red channel.
        } else {
            shift = 8 * (3 - srcTranslatedChannel);
        }
        for (int Sourceindex = 0, destindex = 0; Sourceindex < SrcData.length; Sourceindex++, destindex += destBytesPerPixel) {
            DestbyteData[destindex + destTranslatedChannel] = (byte) ((SrcData[Sourceindex] >>> shift) & ImageColorUtilities.MAXUBYTE);
        }
    }

    private static void cloneChannelDefault(int Channel, BufferedImage srcimg, int totalpixels, int DestType, byte[] Destdata) {
        for (int i = 0; i < totalpixels; i++) {
            var pos = ImageColorUtilities.getPointForIndex(srcimg.getWidth(), i);
            var baseindex = DestType != BufferedImage.TYPE_BYTE_GRAY ? ImageColorUtilities.getRawIndexForImageIndex(3, i) : i;
            switch (Channel) {
                case ImageColorUtilities.ALPHA -> {//Maybe check hasAlphaChannel?
                    Destdata[baseindex] = (byte) readColor(srcimg, Channel, pos.x, pos.y);
                }
                case ImageColorUtilities.RED -> {
                    Destdata[baseindex + (DestType == BufferedImage.TYPE_BYTE_GRAY ? 0 : 2)]
                            = (byte) readColor(srcimg, Channel, pos.x, pos.y);
                }
                case ImageColorUtilities.GREEN ->
                    Destdata[baseindex + (DestType == BufferedImage.TYPE_BYTE_GRAY ? 0 : 1)]
                            = (byte) readColor(srcimg, Channel, pos.x, pos.y);
                case ImageColorUtilities.BLUE -> {
                    Destdata[baseindex]
                            = (byte) readColor(srcimg, Channel, pos.x, pos.y);
                }
            }
        }
    }

    //</editor-fold>
}
