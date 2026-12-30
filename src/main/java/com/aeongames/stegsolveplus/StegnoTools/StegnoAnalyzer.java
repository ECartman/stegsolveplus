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
 * this class is a background worker that conducts and waits for the underline
 * Color transformations are done. some of the underline transformations needs
 * to be enhanced as some of them are a bit slow(due they transform 100% of the
 * image. we should implement a way to transform "thumbnails" also there are a
 * few that work similar (for example. getting the blue pixels are pulled and
 * showed. but at this same point the process could also pull the independent
 * bits & so on.
 *
 * generally speaking this is fine for images that are less than 2k resolution
 * but for big images takes several seconds to minutes..
 *
 * NOTE: Once done is called and the results are read and used. the List is
 * cleared and thus calling get again the result object would be empty.
 *
 * TODO: load image from URL should be easy to add. but require changes on the
 * UI to support it.
 *
 * @author Eduardo Vindas
 */
public class StegnoAnalyzer {

    public static final String ValidImagesFiles[] = ImageIO.getReaderFormatNames();

    public enum TransformAnalysis {
        OriginalImage("Original"),
        GreyMap("Grey Map"),
        GreyScale("Grey Scale"),
        BluePixels("Blue Pixels"),
        GreenPixels("Green Pixels"),
        RedPixels("Red Pixels"),
        AlphaPixels("Alpha Pixels (blue = solid)"),
        FirstForthImage("Image of the bit 1 and 2"),
        SecondForthImage("Image of the bit 3 and 4"),
        ThirdForthImage("Image of the bit 5 and 6"),
        ForthForthImage("Image of the bit 7 and 8"),
        XorInversion("inverted Bits Image"),
        InvertHue("Inverted Hue"),
        InvertHueBright("Inverted Hue and Brightness"),
        InvertSaturation("Inverted Saturation"),
        InvertBright("Inverted Brightness");
        public final String Name;

        private TransformAnalysis(String name) {
            this.Name = name;
        }
    }

    /**
     * the source file to read and or check data from.
     */
    private final WrappedImage Imageholder;
    /**
     * the name of an image that has no file and no link, or null.
     */
    private final String MemoryName;
    private CanvasContainer ImageCache;
    /**
     * the only copy that the window shows. the calculations do not use it. so
     * the original stays safe even if this one is changed.
     */
    private volatile BufferedImage DisplayCopy;
    private static final Logger loger = LoggingHelper.getLogger("StegnoAnalyzer");
    private FileLoaderWorker LoaderWorker;
    private TransformationWorker TransformationWorker;
    private InvestigationModel LinkPojo;

    public StegnoAnalyzer(Path File) {
        this(new WrappedImage(File), null);
    }

    public StegnoAnalyzer(URL Address) {
        this(new WrappedImage(Address), null);
    }

    /**
     * @param Name the name to show for this image.
     * @param FileData the complete image file.
     */
    public StegnoAnalyzer(String Name, byte[] FileData) {
        this(new WrappedImage(FileData), Objects.requireNonNull(Name, "the name is null"));
    }

    /**
     * @param Name the name to show for this image.
     * @param Pixels the image. there is no metadata and no text in it.
     */
    public StegnoAnalyzer(String Name, BufferedImage Pixels) {
        this(new WrappedImage(Pixels), Objects.requireNonNull(Name, "the name is null"));
    }

    private StegnoAnalyzer(WrappedImage Holder, String Name) {
        Imageholder = Holder;
        MemoryName = Name;
        LoaderWorker = new FileLoaderWorker();
        TransformationWorker = new TransformationWorker();
    }

    public void setLinkingPojo(InvestigationModel LinkingPojo) {
        LinkPojo = Objects.requireNonNull(LinkingPojo, "Objects cannot be null");
    }

    public void LoadImageData(Consumer<BufferedImage> Callback) {
        LoaderWorker.SetCallback(Callback);
        LoaderWorker.execute();
    }

    /**
     * @return true if the image is loaded and it can be analyzed.
     */
    public boolean isImageReady() {
        return isLoadFinished() && ImageCache != null;
    }

    /**
     * @return true if the load ended, also if it ended with an error.
     */
    public boolean isLoadFinished() {
        return LoaderWorker.isDone();
    }

    /**
     * searches the text of the file in another thread.
     *
     * @param callback always called at the end, in the thread of the window.
     * true if the search was completed, false if there was an error.
     */
    public void RunTextAnalisys(final Consumer<Boolean> callback) {
        if (Imageholder.isImageLoaded()) {
            final var reportWrapper = new WrappedImage.ImageReporter();
            reportWrapper.setImageBinaryTextSingleByte(LinkPojo.getSingleByteTextPojo());
            reportWrapper.setImageBinaryTextWide(LinkPojo.getWideTextPojo());
            reportWrapper.setStatusText(LinkPojo.getstatusPojo());
            new Thread() {
                @Override
                public void run() {
                    boolean completed = false;
                    try {
                        Imageholder.LoadImageText(reportWrapper);
                        completed = true;
                    } catch (IOException | RuntimeException | OutOfMemoryError ex) {
                        loger.log(Level.SEVERE, "Error reading the text of the file", ex);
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

    public void RunTransformations(Consumer<List<Pair<String, BufferedImage>>> callback) {
        if (ImageCache != null) {
            TransformationWorker.setCallback(callback);
            TransformationWorker.execute();
        } else {
            throw new NullPointerException("Image is not yet loaded");
        }
    }

    /**
     * @return false if the image has only pixels, without the data of a file.
     */
    public boolean hasFileData() {
        return Imageholder.hasFile();
    }

    /**
     * @return true if the image has a file or a link that can be opened again.
     */
    public boolean hasLocation() {
        return MemoryName == null;
    }

    public Path getFilePath() {
        return Imageholder.getFileSource();
    }

    public String getAnalysisSource() {
        if (Imageholder.getFileSource() != null) {
            return Imageholder.getFileSource().toString();
        } else if (!hasLocation()) {
            return MemoryName;
        } else {
            return Imageholder.getURLSource().toString();
        }
    }

    public String getSourceName() {
        if (Imageholder.getFileSource() != null) {
            return Imageholder.getFileSource().getFileName().toString().strip();
        } else if (!hasLocation()) {
            return MemoryName;
        } else {
            return Imageholder.getURLSource().getPath();
        }
    }

    /**
     * Create a Buffer Image that contains pixels with the FillColor where the
     * specific pixel data r=g=b. for example. if a pixel color is all 0 (black)
     * or White (all 1) or any color that for all color the data is the same for
     * example. "1f1f1f" and so on. Highlights just the pixels for which r=g=b
     * (this is also known as "gray bits" because all R G B are the same value)
     *
     * @see
     * {@link https://web.stanford.edu/class/cs101/image-6-grayscale-adva.html}
     *
     */
    private BufferedImage TranformSymetricPixels(Color FillColor) {
        return ImageCache.getSymetricPixels(FillColor);
    }

    private BufferedImage getGrayScaleCopy() {
        if (Imageholder.isImageLoaded()) {
            return Imageholder.getGrayScaleCopy();
        }
        return null;
    }

    /**
     * @return the copy of the image to show. or null if it is not yet loaded.
     */
    protected BufferedImage getUnEditedCopy() {
        return DisplayCopy;
    }

    private BufferedImage Forthofbyte(int part) {
        var base = 0b11 << part * 2;
        var move = 6 - 2 * part;
        //i think MathOnPixels is a bit slow due loops. we could work on a better one
        //that works on less loops the current one. is slow due several iterations 
        //on changes to code that is itended to run once not on a loop
        return ImageCache.MathOnPixels(BufferedImage.TYPE_4BYTE_ABGR, ARGB -> {
            var results = new Short[4];
            results[ImageColorUtilities.ALPHA] = ImageColorUtilities.MAXUBYTE;
            results[ImageColorUtilities.RED] = (short) ((ARGB[ImageColorUtilities.RED] & base) << move);
            results[ImageColorUtilities.GREEN] = (short) ((ARGB[ImageColorUtilities.GREEN] & base) << move);
            results[ImageColorUtilities.BLUE] = (short) ((ARGB[ImageColorUtilities.BLUE] & base) << move);
            return results;
        });
    }

    /**
     * Inverts the color of the image using HSV Rotation. <br>
     * <a href="https://www.niwa.nu/2013/05/math-behind-colorspace-conversions-rgb-hsl/">Source
     * 1</a>
     * <a href="https://geraldbakker.nl/psnumbers/hsb-explained.html">Source
     * 2</a>
     *
     * @return a instance of BufferImage with the inverted HUE colors.
     */
    private void getHSVInversions(List<Pair<String, BufferedImage>> storage) {
        //inverted hue 
        var transform = ImageUtils.createBIemptyCopy(Imageholder.getDimensions());
        //iverted hue and Brightness 
        var transform2 = ImageUtils.createBIemptyCopy(Imageholder.getDimensions());
        //inverted saturation
        var transform3 = ImageUtils.createBIemptyCopy(Imageholder.getDimensions());
        //inverted brightness only.
        var transform4 = ImageUtils.createBIemptyCopy(Imageholder.getDimensions());

        ImageCache.MathOnPixelsbyIndex((RGB, Index) -> {
            float[] HSV = new float[3];
            Color.RGBtoHSB(
                    RGB[ImageColorUtilities.RED],
                    RGB[ImageColorUtilities.GREEN],
                    RGB[ImageColorUtilities.BLUE],
                    HSV);
            var invertedHue = (HSV[0] + 0.5f) % 1f;
            var invertedbright = 1f - HSV[2];
            var InvertedColor = Color.HSBtoRGB(invertedHue, HSV[1], HSV[2]);
            transform.getRaster().getDataBuffer().setElem(Index, InvertedColor);
            InvertedColor = Color.HSBtoRGB(invertedHue, HSV[1], invertedbright);
            transform2.getRaster().getDataBuffer().setElem(Index, InvertedColor);
            InvertedColor = Color.HSBtoRGB(HSV[0], 1f - HSV[1], HSV[2]);
            transform3.getRaster().getDataBuffer().setElem(Index, InvertedColor);
            InvertedColor = Color.HSBtoRGB(HSV[0], HSV[1], invertedbright);
            transform4.getRaster().getDataBuffer().setElem(Index, InvertedColor);
        });
        var e = new Pair<>(TransformAnalysis.InvertHue.Name, transform);
        storage.add(e);
        e = new Pair<>(TransformAnalysis.InvertHueBright.Name, transform2);
        storage.add(e);
        e = new Pair<>(TransformAnalysis.InvertSaturation.Name, transform3);
        storage.add(e);
        e = new Pair<>(TransformAnalysis.InvertBright.Name, transform4);
        storage.add(e);
    }

    /**
     * Inverts the RGB color of the image.
     *
     * @return a instance of BufferImage with the inverted color data
     */
    private BufferedImage inversionRGB() {
        return ImageCache.MathOnPixels(BufferedImage.TYPE_4BYTE_ABGR, ARGB -> {
            var results = new Short[4];
            results[ImageColorUtilities.ALPHA] = ImageColorUtilities.MAXUBYTE;
            results[ImageColorUtilities.RED] = (short) (ARGB[ImageColorUtilities.RED] ^ ImageColorUtilities.RGBMASK);
            results[ImageColorUtilities.GREEN] = (short) (ARGB[ImageColorUtilities.GREEN] ^ ImageColorUtilities.RGBMASK);
            results[ImageColorUtilities.BLUE] = (short) (ARGB[ImageColorUtilities.BLUE] ^ ImageColorUtilities.RGBMASK);
            return results;
        });
    }

    private List<Pair<String, BufferedImage>> getImagePerBitOnBlueChannel(List<Pair<String, BufferedImage>> storage) {
        storage = storage == null ? new ArrayList<>(8) : storage;
        for (int index = 0; index < 8; index++) {
            storage.add(new Pair<>(String.format("Blue Bit at the %d bit", index), ImageCache.getBlueForIndex(index, Color.BLUE)));
        }
        return storage;
    }

    private List<Pair<String, BufferedImage>> getImagePerBitOnGreenChannel(List<Pair<String, BufferedImage>> storage) {
        storage = storage == null ? new ArrayList<>(8) : storage;
        for (int index = 0; index < 8; index++) {
            storage.add(new Pair<>(String.format("Green Bit at the %d bit", index), ImageCache.getGreenForIndex(index, Color.GREEN)));
        }
        return storage;
    }

    private List<Pair<String, BufferedImage>> getImagePerBitOnRedChannel(List<Pair<String, BufferedImage>> storage) {
        storage = storage == null ? new ArrayList<>(8) : storage;
        for (int index = 0; index < 8; index++) {
            storage.add(new Pair<>(String.format("Red Bit at the %d bit", index), ImageCache.getRedForIndex(index, Color.RED)));
        }
        return storage;
    }

    private List<Pair<String, BufferedImage>> getImagePerBitOnAlphaChannel(List<Pair<String, BufferedImage>> storage) {
        storage = storage == null ? new ArrayList<>(8) : storage;
        if (Imageholder.hasAlpha()) {
            for (int index = 0; index < 8; index++) {
                storage.add(new Pair<>(String.format("Alpha Bit at the %d bit", index), ImageCache.getAlphaForIndex(index, Color.BLACK)));
            }
        }
        return storage;
    }

    private List<Pair<String, BufferedImage>> getImagePerLowGrayBit(List<Pair<String, BufferedImage>> storage) {
        storage = storage == null ? new ArrayList<>(8) : storage;
        if (Imageholder.hasLowGrayBits()) {
            for (int index = 0; index < 8; index++) {
                storage.add(new Pair<>(String.format("Low Gray Bit at the %d bit (of 16)", index), ImageCache.getLowGrayForIndex(index)));
            }
        }
        return storage;
    }

    private class FileLoaderWorker extends SwingWorker<BufferedImage, String> {

        private Consumer<BufferedImage> Callback;

        @Override
        protected BufferedImage doInBackground() throws Exception {
            String Stage;
            try {
                if (Imageholder.getFileSource() != null) {
                    Stage = (String.format("Loading the file %s", Imageholder.getFileSource().getFileName().toString()));
                } else if (!hasLocation()) {
                    Stage = String.format("Loading %s", MemoryName);
                } else {
                    Stage = String.format("Loading the link %s", Imageholder.getURLSource().getPath());
                }
                publish(Stage);
                Imageholder.LoadImage((t) -> publish(t), (percent) -> LinkPojo.ReportProgress(percent));
                if (isCancelled()) {
                    return null;
                }
                if (hasFileData()) {
                    LinkPojo.ReportMetadata(Imageholder.getMetadataCopy());
                } else {
                    LinkPojo.ReportOnlyPixels();
                }
                ImageCache = new CanvasContainer(Imageholder);
            } catch (ClosedByInterruptException ex) {
                //the tab was closed. there is nothing to report to the window.
                loger.log(Level.INFO, "The load was interrupted, the tab was closed", ex);
                throw ex;
            } catch (IOException ex) {
                Stage = String.format("Unable to load the image for analysis due to an error: %s", ex.getMessage());
                publish(Stage);
                loger.log(Level.SEVERE, "Error Loading the underline Image from the provided Source", ex);
                throw ex;//rethow so the Future class traps the error at the setException
            }
            DisplayCopy = Imageholder.getImageCopy();
            return DisplayCopy;
        }

        @Override
        protected void process(List<String> chunks) {
            if (Objects.nonNull(LinkPojo)) {
                LinkPojo.ReportStatus(chunks);
            }
        }

        @Override
        protected void done() {
            BufferedImage results = null;
            try {
                results = get();
            } catch (CancellationException ex) {
                //the tab was closed. an error here can also stop the end of other tabs.
                loger.log(Level.INFO, "The load of the image was cancelled");
            } catch (InterruptedException | ExecutionException ex) {
                loger.log(Level.SEVERE, "Error loading the image", ex);
            }
            if (Objects.nonNull(LinkPojo) && Objects.nonNull(Imageholder.getURLSource())) {
                LinkPojo.ReportProgress(0);
            }
            if (Callback != null) {
                Callback.accept(results);
            }
        }

        private void SetCallback(Consumer<BufferedImage> Callback) {
            this.Callback = Callback;
        }

    }

    private class TransformationWorker extends SwingWorker<List<Pair<String, BufferedImage>>, Pair<String, BufferedImage>> {

        private final ConcurrentLinkedDeque<RecursiveTask<Pair<String, BufferedImage>>> stack;
        private final ConcurrentLinkedDeque<RecursiveTask<List<Pair<String, BufferedImage>>>> stackListResult;
        private Consumer<List<Pair<String, BufferedImage>>> callBack;

        private TransformationWorker() {
            stack = new ConcurrentLinkedDeque<>();
            stackListResult = new ConcurrentLinkedDeque<>();
        }

        public void setCallback(Consumer<List<Pair<String, BufferedImage>>> callback) {
            this.callBack = callback;
        }

        @Override
        protected List<Pair<String, BufferedImage>> doInBackground() throws Exception {
            if (ImageCache == null) {
                throw new NullPointerException("Image is not yet loadead");
            }
            var Stage = "The image is loaded. Starting the analysis.";
            loger.log(Level.INFO, Stage);
            return RunTrasFormations(Stage);
        }

        private void bookandStartTask(ConcurrentLinkedDeque<RecursiveTask<Pair<String, BufferedImage>>> stack, RecursiveTask<Pair<String, BufferedImage>> recursiveTask) {
            if (isCancelled()) {
                return;
            }
            var Pool = ForkJoinPool.commonPool();
            stack.push(recursiveTask);
            //recursiveTask.fork();
            Pool.submit(recursiveTask);
        }

        private void bookandStartListTask(ConcurrentLinkedDeque<RecursiveTask<List<Pair<String, BufferedImage>>>> stack, RecursiveTask<List<Pair<String, BufferedImage>>> recursiveTask) {
            if (isCancelled()) {
                return;
            }
            var Pool = ForkJoinPool.commonPool();
            stack.push(recursiveTask);
            //recursiveTask.fork();
            Pool.submit(recursiveTask);
        }

        @Override
        protected void process(List<Pair<String, BufferedImage>> chunks) {
            callBack.accept(chunks);
        }

        @Override
        protected void done() {
            List<Pair<String, BufferedImage>> results = null;
            loger.log(Level.INFO, "StegnoAnalysis Done, Calling back");
            try {
                results = get();
            } catch (CancellationException | InterruptedException ex) {
                loger.log(Level.SEVERE, "Task was Cancelled. or interrupted.", ex);
            } catch (ExecutionException ex) {
                //TODO add a callback if error.
                loger.log(Level.SEVERE, "an error happend during execution", ex.getCause());
            }
            callBack.accept(results);
            if (results != null && !results.isEmpty()) {
                results.clear();
            }
        }

        protected List<Pair<String, BufferedImage>> RunTrasFormations(String Stage) {
            var list = new ArrayList<Pair<String, BufferedImage>>(20);
            /**
             * *****************************************************
             */
            loger.log(Level.INFO, "Schelduling Tasks");
            bookandStartListTask(stackListResult, new RecursiveTask<List<Pair<String, BufferedImage>>>() {
                @Override
                protected List<Pair<String, BufferedImage>> compute() {
                    loger.log(Level.INFO, "Start getHSVInversions Task");
                    var list = new ArrayList<Pair<String, BufferedImage>>(4);
                    getHSVInversions(list);
                    for (Pair<String, BufferedImage> pair : list) {
                        publish(pair);
                    }
                    loger.log(Level.INFO, "Task: getHSVInversions, Done");
                    return list;
                }
            });
            bookandStartListTask(stackListResult, new RecursiveTask<List<Pair<String, BufferedImage>>>() {
                @Override
                protected List<Pair<String, BufferedImage>> compute() {
                    loger.log(Level.INFO, "Start getImagePerBitOnBlueChannel Task");
                    var list = getImagePerBitOnBlueChannel(null);
                    for (var e : list) {
                        publish(e);
                    }
                    loger.log(Level.INFO, "Task: getImagePerBitOnBlueChannel, Done");
                    return list;
                }
            });
            bookandStartListTask(stackListResult, new RecursiveTask<List<Pair<String, BufferedImage>>>() {
                @Override
                protected List<Pair<String, BufferedImage>> compute() {
                    loger.log(Level.INFO, "Start getImagePerBitOnGreenChannel Task");
                    var list = getImagePerBitOnGreenChannel(null);
                    for (var e : list) {
                        publish(e);
                    }
                    loger.log(Level.INFO, "Task: getImagePerBitOnGreenChannel, Done");
                    return list;
                }
            });
            bookandStartListTask(stackListResult, new RecursiveTask<List<Pair<String, BufferedImage>>>() {
                @Override
                protected List<Pair<String, BufferedImage>> compute() {
                    loger.log(Level.INFO, "Start getImagePerBitOnRedChannel Task");
                    var list = getImagePerBitOnRedChannel(null);
                    for (var e : list) {
                        publish(e);
                    }
                    loger.log(Level.INFO, "Task: getImagePerBitOnRedChannel, Done");
                    return list;
                }
            });
            bookandStartListTask(stackListResult, new RecursiveTask<List<Pair<String, BufferedImage>>>() {
                @Override
                protected List<Pair<String, BufferedImage>> compute() {
                    loger.log(Level.INFO, "Start getImagePerBitOnAlphaChannel Task");
                    var list = getImagePerBitOnAlphaChannel(null);
                    for (var e : list) {
                        publish(e);
                    }
                    loger.log(Level.INFO, "Task: getImagePerBitOnAlphaChannel, Done");
                    return list;
                }
            });
            bookandStartListTask(stackListResult, new RecursiveTask<List<Pair<String, BufferedImage>>>() {
                @Override
                protected List<Pair<String, BufferedImage>> compute() {
                    loger.log(Level.INFO, "Start getImagePerLowGrayBit Task");
                    var list = getImagePerLowGrayBit(null);
                    for (var e : list) {
                        publish(e);
                    }
                    loger.log(Level.INFO, "Task: getImagePerLowGrayBit, Done");
                    return list;
                }
            });
            bookandStartTask(stack, new RecursiveTask<Pair<String, BufferedImage>>() {
                @Override
                protected Pair<String, BufferedImage> compute() {
                    var created = new Pair<>(TransformAnalysis.OriginalImage.Name, getUnEditedCopy());
                    publish(created);
                    loger.log(Level.INFO, "Task: Copy Original, Done");
                    return created;
                }
            });
            bookandStartTask(stack, new RecursiveTask<Pair<String, BufferedImage>>() {
                @Override
                protected Pair<String, BufferedImage> compute() {
                    var created = new Pair<>(TransformAnalysis.GreyMap.Name, TranformSymetricPixels(Color.BLACK));
                    publish(created);
                    loger.log(Level.INFO, "Task: GreyMask, Done");
                    return created;
                }
            });
            bookandStartTask(stack, new RecursiveTask<Pair<String, BufferedImage>>() {
                @Override
                protected Pair<String, BufferedImage> compute() {
                    var created = new Pair<>(TransformAnalysis.GreyScale.Name, getGrayScaleCopy());
                    publish(created);
                    loger.log(Level.INFO, "Task: GreyScale, Done");
                    return created;
                }
            });
            bookandStartTask(stack, new RecursiveTask<Pair<String, BufferedImage>>() {
                @Override
                protected Pair<String, BufferedImage> compute() {
                    loger.log(Level.INFO, "Start FirstForthImage Task");
                    var created = new Pair<>(TransformAnalysis.FirstForthImage.Name, Forthofbyte(0));
                    publish(created);
                    loger.log(Level.INFO, "Task: FirstForthImage, Done");
                    return created;
                }
            });
            bookandStartTask(stack, new RecursiveTask<Pair<String, BufferedImage>>() {
                @Override
                protected Pair<String, BufferedImage> compute() {
                    loger.log(Level.INFO, "Start SecondForthImage Task");
                    var created = new Pair<>(TransformAnalysis.SecondForthImage.Name, Forthofbyte(1));
                    publish(created);
                    loger.log(Level.INFO, "Task: SecondForthImage, Done");
                    return created;
                }
            });
            bookandStartTask(stack, new RecursiveTask<Pair<String, BufferedImage>>() {
                @Override
                protected Pair<String, BufferedImage> compute() {
                    loger.log(Level.INFO, "Start ThirdForthImage Task");
                    var created = new Pair<>(TransformAnalysis.ThirdForthImage.Name, Forthofbyte(2));
                    loger.log(Level.INFO, "Task: ThirdForthImage, Done");
                    publish(created);
                    return created;
                }
            });
            bookandStartTask(stack, new RecursiveTask<Pair<String, BufferedImage>>() {
                @Override
                protected Pair<String, BufferedImage> compute() {
                    loger.log(Level.INFO, "Start ForthForthImage Task");
                    var created = new Pair<>(TransformAnalysis.ForthForthImage.Name, Forthofbyte(3));
                    publish(created);
                    loger.log(Level.INFO, "Task: ForthForthImage, Done");
                    return created;
                }
            });
            bookandStartTask(stack, new RecursiveTask<Pair<String, BufferedImage>>() {
                @Override
                protected Pair<String, BufferedImage> compute() {
                    loger.log(Level.INFO, "Start XorInversion Task");
                    var created = new Pair<>(TransformAnalysis.XorInversion.Name, inversionRGB());
                    publish(created);
                    loger.log(Level.INFO, "Task: XorInversion, Done");
                    return created;
                }
            });
            bookandStartTask(stack, new RecursiveTask<Pair<String, BufferedImage>>() {
                @Override
                protected Pair<String, BufferedImage> compute() {
                    loger.log(Level.INFO, "Start BluePixels Task");
                    var created = new Pair<>(TransformAnalysis.BluePixels.Name, ImageCache.getBlueImage());
                    publish(created);
                    loger.log(Level.INFO, "Task: BluePixels, Done");
                    return created;
                }
            });
            bookandStartTask(stack, new RecursiveTask<Pair<String, BufferedImage>>() {
                @Override
                protected Pair<String, BufferedImage> compute() {
                    loger.log(Level.INFO, "Start GreenPixels Task");
                    var created = new Pair<>(TransformAnalysis.GreenPixels.Name, ImageCache.getGreenImage());
                    publish(created);
                    loger.log(Level.INFO, "Task: GreenPixels, Done");
                    return created;
                }
            });
            bookandStartTask(stack, new RecursiveTask<Pair<String, BufferedImage>>() {
                @Override
                protected Pair<String, BufferedImage> compute() {
                    loger.log(Level.INFO, "Start RedPixels Task");
                    var created = new Pair<>(TransformAnalysis.RedPixels.Name, ImageCache.getRedImage());
                    publish(created);
                    loger.log(Level.INFO, "Task: RedPixels, Done");
                    return created;
                }
            });
            bookandStartTask(stack, new RecursiveTask<Pair<String, BufferedImage>>() {
                @Override
                protected Pair<String, BufferedImage> compute() {
                    loger.log(Level.INFO, "Start AlphaPixels Task");
                    var created = new Pair<>(TransformAnalysis.AlphaPixels.Name, ImageCache.getAlphaImage());
                    publish(created);
                    loger.log(Level.INFO, "Task: AlphaPixels, Done");
                    return created;
                }
            });
            loger.log(Level.INFO, "Joining Tasks");
            while (!stack.isEmpty() && !isCancelled()) {
                var poped = stack.pop();
                list.add(poped.join());
            }
            while (!stackListResult.isEmpty() && !isCancelled()) {
                var poped = stackListResult.pop();
                list.addAll(poped.join());
            }
            if (isCancelled()) {
                while (!stack.isEmpty()) {
                    stack.pop().cancel(true);
                }
                while (!stackListResult.isEmpty()) {
                    stackListResult.pop().cancel(true);
                }
            }
            loger.log(Level.INFO, "done");
            System.gc();
            return list;
        }

        public synchronized void stopAnalysis() {
            stack.forEach((t) -> {
                t.cancel(true);//this does not interrupt... thus the underline thread might still stuck. 
                //and the functions on canvas are not aware they are paralelized. (by design) 
            });
            stackListResult.forEach((t) -> {
                t.cancel(true);
            });
            cancel(true);
        }

    }

    public void stopAnalysis() {
        if (LoaderWorker != null && !LoaderWorker.isCancelled() && !LoaderWorker.isDone()) {
            LoaderWorker.cancel(true);
        }
        if (TransformationWorker != null) {
            TransformationWorker.stopAnalysis();
        }
    }

    public boolean isDone() {
        boolean isdone = true;
        if (LoaderWorker != null) {
            isdone = LoaderWorker.isDone();
        }
        if (isdone && TransformationWorker != null) {
            isdone = isdone && TransformationWorker.isDone();
        }
        return isdone;
    }

    public boolean isCancelled() {
        boolean iscancel = false;
        if (LoaderWorker != null) {
            iscancel = LoaderWorker.isCancelled();
        }
        if (iscancel) {
            return iscancel;
        }
        if (TransformationWorker != null) {
            return TransformationWorker.isCancelled();
        }
        return iscancel;
    }

    /**
     * @return the error of the load or of the analysis, or null if there is
     * none.
     */
    public Throwable exceptionNow() {
        //exceptionNow of a worker that did not fail throws another exception.
        if (LoaderWorker.state() == Future.State.FAILED) {
            return LoaderWorker.exceptionNow();
        }
        return TransformationWorker.state() == Future.State.FAILED ? TransformationWorker.exceptionNow() : null;
    }

    public static List<String> getAnalysisTransformationNames() {
        var list = new ArrayList<String>(TransformAnalysis.values().length);
        for (var ordered : TransformAnalysis.values()) {
            list.add(ordered.Name);
        }
        return list;
    }

}
