/*
 *
 * Copyright © 2024,2026-2027 Eduardo Vindas.
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package com.aeongames.stegsolveplus.StegnoTools;

import com.aeongames.edi.utils.data.Pair;
import com.aeongames.edi.utils.error.LoggingHelper;
import com.aeongames.stegsolveplus.ui.InvestigationModel;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.channels.ClosedByInterruptException;
import java.net.URL;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import java.util.function.Function;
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
 * The analysis creates only small previews of the views. A complete view needs
 * much more memory, so it is created when the user opens it, see {@link
 * #createLargeView}.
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
        OriginalImage("Original", CanvasContainer::getImageCopy),
        GreyMap("Gray Map", CanvasContainer::getSymmetricPixels),
        GreyScale("Grayscale", CanvasContainer::getGrayScaleCopy),
        BluePixels("Blue Pixels", CanvasContainer::getBlueImage),
        GreenPixels("Green Pixels", CanvasContainer::getGreenImage),
        RedPixels("Red Pixels", CanvasContainer::getRedImage),
        AlphaPixels("Alpha Pixels (blue = solid)", CanvasContainer::getAlphaImage),
        FirstQuarterImage("Bits 0 and 1", canvas -> getTwoBits(canvas, 0)),
        SecondQuarterImage("Bits 2 and 3", canvas -> getTwoBits(canvas, 1)),
        ThirdQuarterImage("Bits 4 and 5", canvas -> getTwoBits(canvas, 2)),
        FourthQuarterImage("Bits 6 and 7", canvas -> getTwoBits(canvas, 3)),
        XorInversion("Inverted Bits", canvas -> canvas.mathOnPixels(pixel -> ~pixel)),
        InvertHue("Inverted Hue", canvas -> invertHSB(canvas, true, false, false)),
        InvertHueBright("Inverted Hue and Brightness", canvas -> invertHSB(canvas, true, false, true)),
        InvertSaturation("Inverted Saturation", canvas -> invertHSB(canvas, false, true, false)),
        InvertBright("Inverted Brightness", canvas -> invertHSB(canvas, false, false, true));
        /**
         * The title of the view.
         */
        public final String name;

        private final Function<CanvasContainer, BufferedImage> creator;

        private TransformAnalysis(String name, Function<CanvasContainer, BufferedImage> creator) {
            this.name = name;
            this.creator = creator;
        }
    }

    /**
     * A view of the image.
     *
     * @param title the title to show. Each view has a different one.
     * @param creator creates its picture. It is small or complete, and that
     * depends on the canvas.
     */
    private record View(String title, Function<CanvasContainer, BufferedImage> creator) {

    }

    /**
     * The size of the previews. They are drawn with about 300 pixels of height,
     * and a few more pixels make them look better on a large screen.
     */
    private static final int PREVIEW_WIDTH = 2560, PREVIEW_HEIGHT = 450;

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
     * the original stays safe even if this one is changed. It can have fewer
     * bits than the original.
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
            new Thread(() -> {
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
            }).start();
        } else {
            SwingUtilities.invokeLater(() -> callback.accept(false));
        }
    }

    /**
     * Creates the previews of all the views in other threads. It can only be used
     * once.
     *
     * @param callback called at the end, in the thread of the window. It gets the
     * title and the preview of each view, or null if there was an error or it was
     * cancelled. The list is cleared after the call.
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
     * Creates a complete view in another thread, from all the pixels of the
     * original image. Only one of the functions is called, in the thread of the
     * window.
     *
     * @param title the title of the view, as in {@link #runTransformations}.
     * @param onReady receives the picture. Nobody else keeps it, except the one of
     * the original image.
     * @param onError receives the error, for example if there is not enough
     * memory.
     * @throws IllegalArgumentException if there is no view with that title.
     */
    public void createLargeView(String title, Consumer<BufferedImage> onReady, Consumer<Throwable> onError) {
        var view = getViews().stream().filter(candidate -> candidate.title().equals(title)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("There is no view with the title " + title));
        new SwingWorker<BufferedImage, Void>() {
            @Override
            protected BufferedImage doInBackground() {
                //The window already has a copy of the original with all its pixels.
                return title.equals(TransformAnalysis.OriginalImage.name) ? displayCopy : view.creator().apply(imageCache);
            }

            @Override
            protected void done() {
                try {
                    onReady.accept(get());
                } catch (ExecutionException ex) {
                    logger.log(Level.SEVERE, "Error creating the view " + title, ex.getCause());
                    onError.accept(ex.getCause());
                } catch (InterruptedException ex) {
                    onError.accept(ex);
                }
            }
        }.execute();
    }

    /**
     * Returns all the views of this image, in the order in which they are shown.
     */
    private List<View> getViews() {
        var views = new ArrayList<View>(80);
        for (var view : TransformAnalysis.values()) {
            views.add(new View(view.name, view.creator));
        }
        addBitViews(views, "Blue Bit %d", ImageColorUtilities.BLUE, Color.BLUE, false);
        addBitViews(views, "Green Bit %d", ImageColorUtilities.GREEN, Color.GREEN, false);
        addBitViews(views, "Red Bit %d", ImageColorUtilities.RED, Color.RED, false);
        if (imageHolder.hasAlpha()) {
            addBitViews(views, "Alpha Bit %d", ImageColorUtilities.ALPHA, Color.BLACK, false);
        }
        if (!imageHolder.hasLowBits()) {
            return views;
        }
        if (imageHolder.isGray()) {
            //The three colors are equal.
            addBitViews(views, "Low Gray Bit %d (of 16 bits)", ImageColorUtilities.RED, Color.BLACK, true);
        } else {
            addBitViews(views, "Low Blue Bit %d (of 16 bits)", ImageColorUtilities.BLUE, Color.BLUE, true);
            addBitViews(views, "Low Green Bit %d (of 16 bits)", ImageColorUtilities.GREEN, Color.GREEN, true);
            addBitViews(views, "Low Red Bit %d (of 16 bits)", ImageColorUtilities.RED, Color.RED, true);
        }
        if (imageHolder.hasAlpha()) {
            addBitViews(views, "Low Alpha Bit %d (of 16 bits)", ImageColorUtilities.ALPHA, Color.BLACK, true);
        }
        return views;
    }

    /**
     * Adds one view for each of the 8 bits of a color.
     *
     * @param title the title of the views, with %d for the number of the bit.
     * The bit 0 is the lowest one.
     * @see CanvasContainer#getBitImages
     */
    private static void addBitViews(List<View> views, String title, int channel, Color fillColor, boolean useLowBits) {
        for (int i = 0; i < 8; i++) {
            final int bit = i;
            views.add(new View(String.format(title, bit), canvas -> canvas.getBitImages(channel, fillColor, useLowBits).get(bit)));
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
     * Creates an image with only two bits of each color. The bits are moved to
     * the highest position, so they can be seen.
     *
     * @param part which bits to use, from 0 (the two lowest bits) to 3 (the two
     * highest bits).
     * @return the image with the two bits.
     */
    private static BufferedImage getTwoBits(CanvasContainer canvas, int part) {
        //The same two bits of the three colors.
        final int mask = 0x010101 * (0b11 << part * 2);
        final int move = 6 - 2 * part;
        return canvas.mathOnPixels(pixel -> (pixel & mask) << move);
    }

    /**
     * Creates an image with the inverted hue, saturation or brightness.
     *
     * @return the image with the inverted values.
     * @see <a href="https://www.niwa.nu/2013/05/math-behind-colorspace-conversions-rgb-hsl/">The
     * math of the color conversions</a>
     * @see <a href="https://geraldbakker.nl/psnumbers/hsb-explained.html">The HSB
     * colors</a>
     */
    private static BufferedImage invertHSB(CanvasContainer canvas, boolean hue, boolean saturation, boolean brightness) {
        return canvas.mathOnPixels(pixel -> {
            var hsb = Color.RGBtoHSB(pixel >>> 16 & 0xFF, pixel >>> 8 & 0xFF, pixel & 0xFF, null);
            return Color.HSBtoRGB(hue ? (hsb[0] + 0.5f) % 1f : hsb[0],
                    saturation ? 1f - hsb[1] : hsb[1],
                    brightness ? 1f - hsb[2] : hsb[2]);
        });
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
                imageHolder.loadImage(this::publish, percent -> linkPojo.reportProgress(percent));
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
            displayCopy = imageHolder.getDisplayCopy();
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
     * Creates the previews of all the views. All of them use the same small copy
     * of the image, and it is not kept.
     */
    private class TransformationWorker extends SwingWorker<List<Pair<String, BufferedImage>>, Void> {

        private Consumer<List<Pair<String, BufferedImage>>> callBack;

        /**
         * Sets who receives the previews.
         *
         * @param callback see {@link StegnoAnalyzer#runTransformations}.
         */
        private void setCallback(Consumer<List<Pair<String, BufferedImage>>> callback) {
            this.callBack = callback;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        protected List<Pair<String, BufferedImage>> doInBackground() throws Exception {
            logger.log(Level.INFO, "Starting the analysis");
            final var canvas = imageCache.getSmallCanvas(PREVIEW_WIDTH, PREVIEW_HEIGHT);
            return getViews().parallelStream()
                    .filter(view -> !isCancelled())
                    .map(view -> new Pair<>(view.title(), view.creator().apply(canvas)))
                    .collect(Collectors.toCollection(ArrayList::new));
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
            if (results != null) {
                results.clear();
            }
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
            transformationWorker.cancel(true);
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
