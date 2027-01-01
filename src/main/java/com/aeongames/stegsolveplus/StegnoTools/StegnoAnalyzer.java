/*
 *
 * Copyright © 2024,2026 Eduardo Vindas.
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package com.aeongames.stegsolveplus.StegnoTools;

import com.aeongames.edi.utils.data.Pair;
import com.aeongames.edi.utils.error.LoggingHelper;
import com.aeongames.edi.utils.visual.ImageUtils;
import com.aeongames.stegsolveplus.ui.InvestigationModel;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.channels.ClosedByInterruptException;
import java.net.URL;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.Future;
import java.util.concurrent.RecursiveTask;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.imageio.ImageIO;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;

/**
 * Loads an image, and creates the views that help to find hidden data in it.
 * The load and the analysis run in other threads, and they send the results to
 * the window.
 * <p>
 * It works with the complete image, not with a small copy. So a large image
 * needs more time and more memory.
 *
 * @author Eduardo Vindas
 */
public class StegnoAnalyzer {

    /**
     * The formats that Java can read.
     */
    public static final String ValidImagesFiles[] = ImageIO.getReaderFormatNames();

    /**
     * The views that always exist. The views of each bit are not in this list,
     * because some images do not have all of them.
     */
    public enum TransformAnalysis {
        OriginalImage("Original"),
        GreyMap("Gray Map"),
        GreyScale("Grayscale"),
        BluePixels("Blue Pixels"),
        GreenPixels("Green Pixels"),
        RedPixels("Red Pixels"),
        AlphaPixels("Alpha Pixels (blue = solid)"),
        FirstQuarterImage("Bits 0 and 1"),
        SecondQuarterImage("Bits 2 and 3"),
        ThirdQuarterImage("Bits 4 and 5"),
        FourthQuarterImage("Bits 6 and 7"),
        XorInversion("Inverted Bits"),
        InvertHue("Inverted Hue"),
        InvertHueBright("Inverted Hue and Brightness"),
        InvertSaturation("Inverted Saturation"),
        InvertBright("Inverted Brightness");
        /**
         * The title of the view.
         */
        public final String name;

        private TransformAnalysis(String name) {
            this.name = name;
        }
    }

    /**
     * The image to analyze, and its file or link.
     */
    private final WrappedImage imageHolder;
    /**
     * The name of an image that has no file and no link, or null.
     */
    private final String memoryName;
    /**
     * Creates the views. It is null until the image is loaded.
     */
    private CanvasContainer imageCache;
    /**
     * The only copy that the window shows. The calculations do not use it, so
     * the original stays safe even if this one is changed.
     */
    private volatile BufferedImage displayCopy;
    private static final Logger logger = LoggingHelper.getLogger("StegnoAnalyzer");
    private FileLoaderWorker loaderWorker;
    private TransformationWorker transformationWorker;
    /**
     * Sends the metadata, the text and the progress to the window.
     */
    private InvestigationModel linkPojo;

    /**
     * Creates the analysis of a file.
     *
     * @param file the image file.
     */
    public StegnoAnalyzer(Path file) {
        this(new WrappedImage(file), null);
    }

    /**
     * Creates the analysis of a link. It is downloaded in {@link #loadImageData}.
     *
     * @param address the link of the image.
     */
    public StegnoAnalyzer(URL address) {
        this(new WrappedImage(address), null);
    }

    /**
     * Creates the analysis of an image file that is only in memory.
     *
     * @param name the name to show for this image.
     * @param fileData the complete image file.
     */
    public StegnoAnalyzer(String name, byte[] fileData) {
        this(new WrappedImage(fileData), Objects.requireNonNull(name, "The name is null"));
    }

    /**
     * Creates the analysis of an image that has no file. There is no metadata
     * and no text in it.
     *
     * @param name the name to show for this image.
     * @param pixels the image.
     */
    public StegnoAnalyzer(String name, BufferedImage pixels) {
        this(new WrappedImage(pixels), Objects.requireNonNull(name, "The name is null"));
    }

    /**
     * Creates the analysis of any type of image.
     *
     * @param holder the image to analyze.
     * @param name the name to show, or null if the image has a file or a link.
     */
    private StegnoAnalyzer(WrappedImage holder, String name) {
        imageHolder = holder;
        memoryName = name;
        loaderWorker = new FileLoaderWorker();
        transformationWorker = new TransformationWorker();
    }

    /**
     * Connects the analysis with the window. It must be called before the image
     * is loaded.
     *
     * @param linkingPojo receives the metadata, the text and the progress.
     */
    public void setLinkingPojo(InvestigationModel linkingPojo) {
        linkPojo = Objects.requireNonNull(linkingPojo, "The model cannot be null");
    }

    /**
     * Loads the image in another thread. It can only be used once.
     *
     * @param callback called at the end, in the thread of the window. It gets the
     * image to show, or null if there was an error or the load was cancelled.
     */
    public void loadImageData(Consumer<BufferedImage> callback) {
        loaderWorker.setCallback(callback);
        loaderWorker.execute();
    }

    /**
     * Tells if the analysis can start.
     *
     * @return true if the image is loaded and it can be analyzed.
     */
    public boolean isImageReady() {
        return isLoadFinished() && imageCache != null;
    }

    /**
     * Tells if the load ended.
     *
     * @return true if the load ended, even if it ended with an error.
     */
    public boolean isLoadFinished() {
        return loaderWorker.isDone();
    }

    /**
     * Searches the text of the file in another thread.
     *
     * @param callback always called at the end, in the thread of the window.
     * It gets true if the search was completed, and false if there was an error.
     */
    public void runTextAnalysis(final Consumer<Boolean> callback) {
        if (imageHolder.isImageLoaded()) {
            final var reportWrapper = new WrappedImage.ImageReporter();
            reportWrapper.setImageBinaryTextSingleByte(linkPojo.getSingleByteTextPojo());
            reportWrapper.setImageBinaryTextWide(linkPojo.getWideTextPojo());
            reportWrapper.setStatusText(linkPojo.getStatusPojo());
            new Thread() {
                @Override
                public void run() {
                    boolean completed = false;
                    try {
                        imageHolder.loadImageText(reportWrapper);
                        completed = true;
                    } catch (IOException | RuntimeException | OutOfMemoryError ex) {
                        logger.log(Level.SEVERE, "Error reading the text of the file", ex);
                    } finally {
                        final boolean result = completed;
                        SwingUtilities.invokeLater(() -> callback.accept(result));
                    }
                }
            }.start();
        } else {
            SwingUtilities.invokeLater(() -> callback.accept(false));
        }
    }

    /**
     * Creates all the views in other threads. It can only be used once.
     *
     * @param callback called in the thread of the window: each time that some
     * views are ready, and at the end with all of them, or with null if there was
     * an error or it was cancelled. The list is cleared after the last call.
     * @throws NullPointerException if the image is not loaded yet.
     */
    public void runTransformations(Consumer<List<Pair<String, BufferedImage>>> callback) {
        if (imageCache != null) {
            transformationWorker.setCallback(callback);
            transformationWorker.execute();
        } else {
            throw new NullPointerException("The image is not loaded yet");
        }
    }

    /**
     * Tells if there is a file where we can search metadata and text.
     *
     * @return false if the image has only pixels, without the data of a file.
     */
    public boolean hasFileData() {
        return imageHolder.hasFile();
    }

    /**
     * Tells if the original image can be opened again.
     *
     * @return true if the image has a file or a link that can be opened again.
     */
    public boolean hasLocation() {
        return memoryName == null;
    }

    /**
     * Returns the file of the image.
     *
     * @return the file, or null if the image does not come from a file.
     */
    public Path getFilePath() {
        return imageHolder.getFileSource();
    }

    /**
     * Returns the complete path, the complete link, or the name of an image that
     * has none of them.
     *
     * @return the text that identifies the source of the image.
     */
    public String getAnalysisSource() {
        if (imageHolder.getFileSource() != null) {
            return imageHolder.getFileSource().toString();
        } else if (!hasLocation()) {
            return memoryName;
        } else {
            return imageHolder.getURLSource().toString();
        }
    }

    /**
     * Returns a short name to show to the user.
     *
     * @return the name of the file, the path of the link without the server, or
     * the name of an image that has none of them.
     */
    public String getSourceName() {
        if (imageHolder.getFileSource() != null) {
            return imageHolder.getFileSource().getFileName().toString().strip();
        } else if (!hasLocation()) {
            return memoryName;
        } else {
            return imageHolder.getURLSource().getPath();
        }
    }

    /**
     * Marks the pixels where red, green and blue have the same value, for
     * example 1f1f1f. They are also known as gray pixels.
     *
     * @param fillColor the color for the marked pixels.
     * @return the image with the marked pixels.
     * @see <a href="https://web.stanford.edu/class/cs101/image-6-grayscale-adva.html">Grayscale images</a>
     */
    private BufferedImage transformSymmetricPixels(Color fillColor) {
        return imageCache.getSymmetricPixels(fillColor);
    }

    /**
     * Creates a copy of the image in gray colors.
     *
     * @return the copy, or null if the image is not loaded yet.
     */
    private BufferedImage getGrayScaleCopy() {
        if (imageHolder.isImageLoaded()) {
            return imageHolder.getGrayScaleCopy();
        }
        return null;
    }

    /**
     * Returns the copy of the image that the window shows.
     *
     * @return the copy, or null if the image is not loaded yet.
     */
    protected BufferedImage getUnEditedCopy() {
        return displayCopy;
    }

    /**
     * Creates an image with only two bits of each color. The bits are moved to
     * the highest position, so they can be seen.
     *
     * @param part which bits to use, from 0 (the two lowest bits) to 3 (the two
     * highest bits).
     * @return the image with the two bits.
     */
    private BufferedImage quarterOfByte(int part) {
        var base = 0b11 << part * 2;
        var move = 6 - 2 * part;
        //this runs once for each pixel, so it can be slow.
        return imageCache.mathOnPixels(BufferedImage.TYPE_4BYTE_ABGR, argb -> {
            var results = new Short[4];
            results[ImageColorUtilities.ALPHA] = ImageColorUtilities.MAXUBYTE;
            results[ImageColorUtilities.RED] = (short) ((argb[ImageColorUtilities.RED] & base) << move);
            results[ImageColorUtilities.GREEN] = (short) ((argb[ImageColorUtilities.GREEN] & base) << move);
            results[ImageColorUtilities.BLUE] = (short) ((argb[ImageColorUtilities.BLUE] & base) << move);
            return results;
        });
    }

    /**
     * Creates the images with the inverted hue, saturation and brightness.
     *
     * @param storage the list where the four images are added.
     * @see <a href="https://www.niwa.nu/2013/05/math-behind-colorspace-conversions-rgb-hsl/">The
     * math of the color conversions</a>
     * @see <a href="https://geraldbakker.nl/psnumbers/hsb-explained.html">The HSB
     * colors</a>
     */
    private void getHSVInversions(List<Pair<String, BufferedImage>> storage) {
        //inverted hue
        var transform = ImageUtils.createEmptyCopy(imageHolder.getDimensions());
        //inverted hue and brightness
        var transform2 = ImageUtils.createEmptyCopy(imageHolder.getDimensions());
        //inverted saturation
        var transform3 = ImageUtils.createEmptyCopy(imageHolder.getDimensions());
        //inverted brightness
        var transform4 = ImageUtils.createEmptyCopy(imageHolder.getDimensions());

        imageCache.mathOnPixelsByIndex((rgb, index) -> {
            float[] hsv = new float[3];
            Color.RGBtoHSB(
                    rgb[ImageColorUtilities.RED],
                    rgb[ImageColorUtilities.GREEN],
                    rgb[ImageColorUtilities.BLUE],
                    hsv);
            var invertedHue = (hsv[0] + 0.5f) % 1f;
            var invertedBrightness = 1f - hsv[2];
            var invertedColor = Color.HSBtoRGB(invertedHue, hsv[1], hsv[2]);
            transform.getRaster().getDataBuffer().setElem(index, invertedColor);
            invertedColor = Color.HSBtoRGB(invertedHue, hsv[1], invertedBrightness);
            transform2.getRaster().getDataBuffer().setElem(index, invertedColor);
            invertedColor = Color.HSBtoRGB(hsv[0], 1f - hsv[1], hsv[2]);
            transform3.getRaster().getDataBuffer().setElem(index, invertedColor);
            invertedColor = Color.HSBtoRGB(hsv[0], hsv[1], invertedBrightness);
            transform4.getRaster().getDataBuffer().setElem(index, invertedColor);
        });
        var e = new Pair<>(TransformAnalysis.InvertHue.name, transform);
        storage.add(e);
        e = new Pair<>(TransformAnalysis.InvertHueBright.name, transform2);
        storage.add(e);
        e = new Pair<>(TransformAnalysis.InvertSaturation.name, transform3);
        storage.add(e);
        e = new Pair<>(TransformAnalysis.InvertBright.name, transform4);
        storage.add(e);
    }

    /**
     * Inverts all the bits of red, green and blue. The result has no
     * transparency.
     *
     * @return the image with the inverted colors.
     */
    private BufferedImage inversionRGB() {
        return imageCache.mathOnPixels(BufferedImage.TYPE_4BYTE_ABGR, argb -> {
            var results = new Short[4];
            results[ImageColorUtilities.ALPHA] = ImageColorUtilities.MAXUBYTE;
            results[ImageColorUtilities.RED] = (short) (argb[ImageColorUtilities.RED] ^ ImageColorUtilities.RGBMASK);
            results[ImageColorUtilities.GREEN] = (short) (argb[ImageColorUtilities.GREEN] ^ ImageColorUtilities.RGBMASK);
            results[ImageColorUtilities.BLUE] = (short) (argb[ImageColorUtilities.BLUE] ^ ImageColorUtilities.RGBMASK);
            return results;
        });
    }

    /**
     * Creates one image for each bit of the blue color.
     *
     * @param storage the list for the images. If it is null, it creates one.
     * @return the list with the images. The bit 0 is the lowest one.
     */
    private List<Pair<String, BufferedImage>> getImagePerBitOnBlueChannel(List<Pair<String, BufferedImage>> storage) {
        storage = storage == null ? new ArrayList<>(8) : storage;
        for (int index = 0; index < 8; index++) {
            storage.add(new Pair<>(String.format("Blue Bit %d", index), imageCache.getBlueForIndex(index, Color.BLUE)));
        }
        return storage;
    }

    /**
     * Creates one image for each bit of the green color.
     *
     * @param storage the list for the images. If it is null, it creates one.
     * @return the list with the images. The bit 0 is the lowest one.
     */
    private List<Pair<String, BufferedImage>> getImagePerBitOnGreenChannel(List<Pair<String, BufferedImage>> storage) {
        storage = storage == null ? new ArrayList<>(8) : storage;
        for (int index = 0; index < 8; index++) {
            storage.add(new Pair<>(String.format("Green Bit %d", index), imageCache.getGreenForIndex(index, Color.GREEN)));
        }
        return storage;
    }

    /**
     * Creates one image for each bit of the red color.
     *
     * @param storage the list for the images. If it is null, it creates one.
     * @return the list with the images. The bit 0 is the lowest one.
     */
    private List<Pair<String, BufferedImage>> getImagePerBitOnRedChannel(List<Pair<String, BufferedImage>> storage) {
        storage = storage == null ? new ArrayList<>(8) : storage;
        for (int index = 0; index < 8; index++) {
            storage.add(new Pair<>(String.format("Red Bit %d", index), imageCache.getRedForIndex(index, Color.RED)));
        }
        return storage;
    }

    /**
     * Creates one image for each bit of the transparency.
     *
     * @param storage the list for the images. If it is null, it creates one.
     * @return the list. Nothing is added if the image has no transparency.
     */
    private List<Pair<String, BufferedImage>> getImagePerBitOnAlphaChannel(List<Pair<String, BufferedImage>> storage) {
        storage = storage == null ? new ArrayList<>(8) : storage;
        if (imageHolder.hasAlpha()) {
            for (int index = 0; index < 8; index++) {
                storage.add(new Pair<>(String.format("Alpha Bit %d", index), imageCache.getAlphaForIndex(index, Color.BLACK)));
            }
        }
        return storage;
    }

    /**
     * Creates one image for each of the 8 lowest bits of a 16-bit gray image.
     *
     * @param storage the list for the images. If it is null, it creates one.
     * @return the list. Nothing is added if the image is of another type.
     */
    private List<Pair<String, BufferedImage>> getImagePerLowGrayBit(List<Pair<String, BufferedImage>> storage) {
        storage = storage == null ? new ArrayList<>(8) : storage;
        if (imageHolder.hasLowGrayBits()) {
            for (int index = 0; index < 8; index++) {
                storage.add(new Pair<>(String.format("Low Gray Bit %d (of 16 bits)", index), imageCache.getLowGrayForIndex(index)));
            }
        }
        return storage;
    }

    /**
     * Loads the image in another thread. It also sends the metadata and the
     * progress to the window.
     */
    private class FileLoaderWorker extends SwingWorker<BufferedImage, String> {

        private Consumer<BufferedImage> callback;

        /**
         * {@inheritDoc}
         */
        @Override
        protected BufferedImage doInBackground() throws Exception {
            String stage;
            try {
                if (imageHolder.getFileSource() != null) {
                    stage = (String.format("Loading the file %s", imageHolder.getFileSource().getFileName().toString()));
                } else if (!hasLocation()) {
                    stage = String.format("Loading %s", memoryName);
                } else {
                    stage = String.format("Loading the link %s", imageHolder.getURLSource().getPath());
                }
                publish(stage);
                imageHolder.loadImage((t) -> publish(t), (percent) -> linkPojo.reportProgress(percent));
                if (isCancelled()) {
                    return null;
                }
                if (hasFileData()) {
                    linkPojo.reportMetadata(imageHolder.getMetadataCopy());
                } else {
                    linkPojo.reportOnlyPixels();
                }
                imageCache = new CanvasContainer(imageHolder);
            } catch (ClosedByInterruptException ex) {
                //the tab was closed. There is nothing to report to the window.
                logger.log(Level.INFO, "The load was interrupted because the tab was closed", ex);
                throw ex;
            } catch (IOException ex) {
                stage = String.format("The image cannot be loaded: %s", ex.getMessage());
                publish(stage);
                logger.log(Level.SEVERE, "Error reading the image from its source", ex);
                throw ex;//the worker keeps this error, see exceptionNow.
            }
            displayCopy = imageHolder.getImageCopy();
            return displayCopy;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        protected void process(List<String> chunks) {
            if (Objects.nonNull(linkPojo)) {
                linkPojo.reportStatus(chunks);
            }
        }

        /**
         * {@inheritDoc}
         */
        @Override
        protected void done() {
            BufferedImage results = null;
            try {
                results = get();
            } catch (CancellationException ex) {
                //the tab was closed. An error here can also stop the end of other tabs.
                logger.log(Level.INFO, "The load of the image was cancelled");
            } catch (InterruptedException | ExecutionException ex) {
                logger.log(Level.SEVERE, "Error loading the image", ex);
            }
            if (Objects.nonNull(linkPojo) && Objects.nonNull(imageHolder.getURLSource())) {
                linkPojo.reportProgress(0);
            }
            if (callback != null) {
                callback.accept(results);
            }
        }

        /**
         * Sets who receives the image.
         *
         * @param callback called at the end, in the thread of the window.
         */
        private void setCallback(Consumer<BufferedImage> callback) {
            this.callback = callback;
        }

    }

    /**
     * Creates all the views. Each group of views is a task that runs in the
     * threads of the {@link ForkJoinPool}, and its result is sent to the window as
     * soon as it is ready.
     */
    private class TransformationWorker extends SwingWorker<List<Pair<String, BufferedImage>>, Pair<String, BufferedImage>> {

        /**
         * The tasks that create one view.
         */
        private final ConcurrentLinkedDeque<RecursiveTask<Pair<String, BufferedImage>>> stack;
        /**
         * The tasks that create several views.
         */
        private final ConcurrentLinkedDeque<RecursiveTask<List<Pair<String, BufferedImage>>>> stackListResult;
        private Consumer<List<Pair<String, BufferedImage>>> callBack;

        /**
         * Creates the worker, without any task.
         */
        private TransformationWorker() {
            stack = new ConcurrentLinkedDeque<>();
            stackListResult = new ConcurrentLinkedDeque<>();
        }

        /**
         * Sets who receives the views.
         *
         * @param callback see {@link StegnoAnalyzer#runTransformations}.
         */
        public void setCallback(Consumer<List<Pair<String, BufferedImage>>> callback) {
            this.callBack = callback;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        protected List<Pair<String, BufferedImage>> doInBackground() throws Exception {
            if (imageCache == null) {
                throw new NullPointerException("The image is not loaded yet");
            }
            var stage = "The image is loaded. Starting the analysis.";
            logger.log(Level.INFO, stage);
            return runTransformationTasks(stage);
        }

        /**
         * Starts a task that creates one view, if the analysis is not cancelled.
         *
         * @param stack the list where the task is added, to wait for it later.
         * @param recursiveTask the task to start.
         */
        private void bookandStartTask(ConcurrentLinkedDeque<RecursiveTask<Pair<String, BufferedImage>>> stack, RecursiveTask<Pair<String, BufferedImage>> recursiveTask) {
            if (isCancelled()) {
                return;
            }
            var pool = ForkJoinPool.commonPool();
            stack.push(recursiveTask);
            pool.submit(recursiveTask);
        }

        /**
         * Starts a task that creates several views, if the analysis is not
         * cancelled.
         *
         * @param stack the list where the task is added, to wait for it later.
         * @param recursiveTask the task to start.
         */
        private void bookandStartListTask(ConcurrentLinkedDeque<RecursiveTask<List<Pair<String, BufferedImage>>>> stack, RecursiveTask<List<Pair<String, BufferedImage>>> recursiveTask) {
            if (isCancelled()) {
                return;
            }
            var pool = ForkJoinPool.commonPool();
            stack.push(recursiveTask);
            pool.submit(recursiveTask);
        }

        /**
         * {@inheritDoc}
         */
        @Override
        protected void process(List<Pair<String, BufferedImage>> chunks) {
            callBack.accept(chunks);
        }

        /**
         * {@inheritDoc}
         */
        @Override
        protected void done() {
            List<Pair<String, BufferedImage>> results = null;
            logger.log(Level.INFO, "The analysis ended. Sending the results");
            try {
                results = get();
            } catch (CancellationException | InterruptedException ex) {
                logger.log(Level.SEVERE, "The analysis was cancelled or interrupted", ex);
            } catch (ExecutionException ex) {
                //the callback gets null, and it shows the error of exceptionNow.
                logger.log(Level.SEVERE, "Error during the analysis", ex.getCause());
            }
            callBack.accept(results);
            if (results != null && !results.isEmpty()) {
                results.clear();
            }
        }

        /**
         * Starts all the tasks, and waits until they end.
         *
         * @param stage not used.
         * @return all the views. It is not complete if the analysis is cancelled.
         */
        protected List<Pair<String, BufferedImage>> runTransformationTasks(String stage) {
            var list = new ArrayList<Pair<String, BufferedImage>>(20);
            logger.log(Level.INFO, "Scheduling the tasks");
            bookandStartListTask(stackListResult, new RecursiveTask<List<Pair<String, BufferedImage>>>() {
                @Override
                protected List<Pair<String, BufferedImage>> compute() {
                    logger.log(Level.INFO, "Start getHSVInversions Task");
                    var list = new ArrayList<Pair<String, BufferedImage>>(4);
                    getHSVInversions(list);
                    for (Pair<String, BufferedImage> pair : list) {
                        publish(pair);
                    }
                    logger.log(Level.INFO, "Task: getHSVInversions, Done");
                    return list;
                }
            });
            bookandStartListTask(stackListResult, new RecursiveTask<List<Pair<String, BufferedImage>>>() {
                @Override
                protected List<Pair<String, BufferedImage>> compute() {
                    logger.log(Level.INFO, "Start getImagePerBitOnBlueChannel Task");
                    var list = getImagePerBitOnBlueChannel(null);
                    for (var e : list) {
                        publish(e);
                    }
                    logger.log(Level.INFO, "Task: getImagePerBitOnBlueChannel, Done");
                    return list;
                }
            });
            bookandStartListTask(stackListResult, new RecursiveTask<List<Pair<String, BufferedImage>>>() {
                @Override
                protected List<Pair<String, BufferedImage>> compute() {
                    logger.log(Level.INFO, "Start getImagePerBitOnGreenChannel Task");
                    var list = getImagePerBitOnGreenChannel(null);
                    for (var e : list) {
                        publish(e);
                    }
                    logger.log(Level.INFO, "Task: getImagePerBitOnGreenChannel, Done");
                    return list;
                }
            });
            bookandStartListTask(stackListResult, new RecursiveTask<List<Pair<String, BufferedImage>>>() {
                @Override
                protected List<Pair<String, BufferedImage>> compute() {
                    logger.log(Level.INFO, "Start getImagePerBitOnRedChannel Task");
                    var list = getImagePerBitOnRedChannel(null);
                    for (var e : list) {
                        publish(e);
                    }
                    logger.log(Level.INFO, "Task: getImagePerBitOnRedChannel, Done");
                    return list;
                }
            });
            bookandStartListTask(stackListResult, new RecursiveTask<List<Pair<String, BufferedImage>>>() {
                @Override
                protected List<Pair<String, BufferedImage>> compute() {
                    logger.log(Level.INFO, "Start getImagePerBitOnAlphaChannel Task");
                    var list = getImagePerBitOnAlphaChannel(null);
                    for (var e : list) {
                        publish(e);
                    }
                    logger.log(Level.INFO, "Task: getImagePerBitOnAlphaChannel, Done");
                    return list;
                }
            });
            bookandStartListTask(stackListResult, new RecursiveTask<List<Pair<String, BufferedImage>>>() {
                @Override
                protected List<Pair<String, BufferedImage>> compute() {
                    logger.log(Level.INFO, "Start getImagePerLowGrayBit Task");
                    var list = getImagePerLowGrayBit(null);
                    for (var e : list) {
                        publish(e);
                    }
                    logger.log(Level.INFO, "Task: getImagePerLowGrayBit, Done");
                    return list;
                }
            });
            bookandStartTask(stack, new RecursiveTask<Pair<String, BufferedImage>>() {
                @Override
                protected Pair<String, BufferedImage> compute() {
                    var created = new Pair<>(TransformAnalysis.OriginalImage.name, getUnEditedCopy());
                    publish(created);
                    logger.log(Level.INFO, "Task: OriginalImage, Done");
                    return created;
                }
            });
            bookandStartTask(stack, new RecursiveTask<Pair<String, BufferedImage>>() {
                @Override
                protected Pair<String, BufferedImage> compute() {
                    var created = new Pair<>(TransformAnalysis.GreyMap.name, transformSymmetricPixels(Color.BLACK));
                    publish(created);
                    logger.log(Level.INFO, "Task: GreyMap, Done");
                    return created;
                }
            });
            bookandStartTask(stack, new RecursiveTask<Pair<String, BufferedImage>>() {
                @Override
                protected Pair<String, BufferedImage> compute() {
                    var created = new Pair<>(TransformAnalysis.GreyScale.name, getGrayScaleCopy());
                    publish(created);
                    logger.log(Level.INFO, "Task: GreyScale, Done");
                    return created;
                }
            });
            bookandStartTask(stack, new RecursiveTask<Pair<String, BufferedImage>>() {
                @Override
                protected Pair<String, BufferedImage> compute() {
                    logger.log(Level.INFO, "Start FirstQuarterImage Task");
                    var created = new Pair<>(TransformAnalysis.FirstQuarterImage.name, quarterOfByte(0));
                    publish(created);
                    logger.log(Level.INFO, "Task: FirstQuarterImage, Done");
                    return created;
                }
            });
            bookandStartTask(stack, new RecursiveTask<Pair<String, BufferedImage>>() {
                @Override
                protected Pair<String, BufferedImage> compute() {
                    logger.log(Level.INFO, "Start SecondQuarterImage Task");
                    var created = new Pair<>(TransformAnalysis.SecondQuarterImage.name, quarterOfByte(1));
                    publish(created);
                    logger.log(Level.INFO, "Task: SecondQuarterImage, Done");
                    return created;
                }
            });
            bookandStartTask(stack, new RecursiveTask<Pair<String, BufferedImage>>() {
                @Override
                protected Pair<String, BufferedImage> compute() {
                    logger.log(Level.INFO, "Start ThirdQuarterImage Task");
                    var created = new Pair<>(TransformAnalysis.ThirdQuarterImage.name, quarterOfByte(2));
                    logger.log(Level.INFO, "Task: ThirdQuarterImage, Done");
                    publish(created);
                    return created;
                }
            });
            bookandStartTask(stack, new RecursiveTask<Pair<String, BufferedImage>>() {
                @Override
                protected Pair<String, BufferedImage> compute() {
                    logger.log(Level.INFO, "Start FourthQuarterImage Task");
                    var created = new Pair<>(TransformAnalysis.FourthQuarterImage.name, quarterOfByte(3));
                    publish(created);
                    logger.log(Level.INFO, "Task: FourthQuarterImage, Done");
                    return created;
                }
            });
            bookandStartTask(stack, new RecursiveTask<Pair<String, BufferedImage>>() {
                @Override
                protected Pair<String, BufferedImage> compute() {
                    logger.log(Level.INFO, "Start XorInversion Task");
                    var created = new Pair<>(TransformAnalysis.XorInversion.name, inversionRGB());
                    publish(created);
                    logger.log(Level.INFO, "Task: XorInversion, Done");
                    return created;
                }
            });
            bookandStartTask(stack, new RecursiveTask<Pair<String, BufferedImage>>() {
                @Override
                protected Pair<String, BufferedImage> compute() {
                    logger.log(Level.INFO, "Start BluePixels Task");
                    var created = new Pair<>(TransformAnalysis.BluePixels.name, imageCache.getBlueImage());
                    publish(created);
                    logger.log(Level.INFO, "Task: BluePixels, Done");
                    return created;
                }
            });
            bookandStartTask(stack, new RecursiveTask<Pair<String, BufferedImage>>() {
                @Override
                protected Pair<String, BufferedImage> compute() {
                    logger.log(Level.INFO, "Start GreenPixels Task");
                    var created = new Pair<>(TransformAnalysis.GreenPixels.name, imageCache.getGreenImage());
                    publish(created);
                    logger.log(Level.INFO, "Task: GreenPixels, Done");
                    return created;
                }
            });
            bookandStartTask(stack, new RecursiveTask<Pair<String, BufferedImage>>() {
                @Override
                protected Pair<String, BufferedImage> compute() {
                    logger.log(Level.INFO, "Start RedPixels Task");
                    var created = new Pair<>(TransformAnalysis.RedPixels.name, imageCache.getRedImage());
                    publish(created);
                    logger.log(Level.INFO, "Task: RedPixels, Done");
                    return created;
                }
            });
            bookandStartTask(stack, new RecursiveTask<Pair<String, BufferedImage>>() {
                @Override
                protected Pair<String, BufferedImage> compute() {
                    logger.log(Level.INFO, "Start AlphaPixels Task");
                    var created = new Pair<>(TransformAnalysis.AlphaPixels.name, imageCache.getAlphaImage());
                    publish(created);
                    logger.log(Level.INFO, "Task: AlphaPixels, Done");
                    return created;
                }
            });
            logger.log(Level.INFO, "Waiting for the tasks");
            while (!stack.isEmpty() && !isCancelled()) {
                var popped = stack.pop();
                list.add(popped.join());
            }
            while (!stackListResult.isEmpty() && !isCancelled()) {
                var popped = stackListResult.pop();
                list.addAll(popped.join());
            }
            if (isCancelled()) {
                while (!stack.isEmpty()) {
                    stack.pop().cancel(true);
                }
                while (!stackListResult.isEmpty()) {
                    stackListResult.pop().cancel(true);
                }
            }
            logger.log(Level.INFO, "All the tasks ended");
            System.gc();
            return list;
        }

        /**
         * Cancels the analysis. The tasks that have not started yet will not
         * run. But a task that is already running continues until it ends, and
         * its result is not used.
         */
        public synchronized void stopAnalysis() {
            stack.forEach((t) -> {
                t.cancel(true);
            });
            stackListResult.forEach((t) -> {
                t.cancel(true);
            });
            cancel(true);
        }

    }

    /**
     * Stops the load and the analysis, for example because the tab was closed.
     */
    public void stopAnalysis() {
        if (loaderWorker != null && !loaderWorker.isCancelled() && !loaderWorker.isDone()) {
            loaderWorker.cancel(true);
        }
        if (transformationWorker != null) {
            transformationWorker.stopAnalysis();
        }
    }

    /**
     * Tells if all the work ended.
     *
     * @return true if the load and the analysis ended, even with an error.
     * False if the analysis has not started yet.
     */
    public boolean isDone() {
        boolean isDone = true;
        if (loaderWorker != null) {
            isDone = loaderWorker.isDone();
        }
        if (isDone && transformationWorker != null) {
            isDone = isDone && transformationWorker.isDone();
        }
        return isDone;
    }

    /**
     * Tells if the work was cancelled.
     *
     * @return true if the load or the analysis was cancelled.
     */
    public boolean isCancelled() {
        boolean isCancelled = false;
        if (loaderWorker != null) {
            isCancelled = loaderWorker.isCancelled();
        }
        if (isCancelled) {
            return isCancelled;
        }
        if (transformationWorker != null) {
            return transformationWorker.isCancelled();
        }
        return isCancelled;
    }

    /**
     * Returns the error that stopped the work.
     *
     * @return the error of the load or of the analysis, or null if there is
     * none.
     */
    public Throwable exceptionNow() {
        //exceptionNow of a worker that did not fail throws another exception.
        if (loaderWorker.state() == Future.State.FAILED) {
            return loaderWorker.exceptionNow();
        }
        return transformationWorker.state() == Future.State.FAILED ? transformationWorker.exceptionNow() : null;
    }

    /**
     * Returns the titles of the views that always exist.
     *
     * @return the titles, in the order in which they are shown.
     */
    public static List<String> getAnalysisTransformationNames() {
        var list = new ArrayList<String>(TransformAnalysis.values().length);
        for (var ordered : TransformAnalysis.values()) {
            list.add(ordered.name);
        }
        return list;
    }

}
