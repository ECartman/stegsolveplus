/* 
 *  Copyright © 2024-2026 Eduardo Vindas Cordoba.
 *  
 *  This Source Code Form is subject to the terms of the Mozilla Public
 *  License, v. 2.0. If a copy of the MPL was not distributed with this
 *  file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package com.aeongames.stegsolveplus.ui.datatransfer;

import com.aeongames.edi.utils.datatransfer.DataTransferException;
import com.aeongames.edi.utils.datatransfer.FlavorProcessor;
import com.aeongames.edi.utils.file.PropertiesHelper;
import com.aeongames.edi.utils.error.LoggingHelper;
import com.aeongames.edi.utils.threading.StopSignalProvider;
import java.awt.Image;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.Transferable;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.net.MalformedURLException;
import java.net.URI;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.logging.Level;
import java.util.regex.Pattern;
import javax.swing.ImageIcon;

/**
 * Finds an image in the data of a drag and drop, or of the clipboard, and sends
 * it to an {@link ImageInputListener}. The data can have files, links, text or
 * pixels.
 * <p>
 * In a drag and drop, all the data must be read before the drop ends. After
 * that, the other program can delete it. So this class reads the data in the
 * thread that calls it, and that is the thread of the window (EDT) for a drop.
 * The listener must load the image in another thread. The clipboard does not
 * have this limit, so {@link ClipboardReader} can be used from any thread.
 *
 * @author Eduardo Vindas
 * @version 1.5
 */
public class ImageTransferProcessor implements FlavorProcessor {

    /**
     * The name of the logger.
     */
    private static final String LOGGERNAME = "DataTransferLogger";
    /**
     * The flavors that this class can read. {@link #handleFlavor} opens the one
     * with the most complete data.
     * <p>
     * Known limitation: a program can offer the same image in several flavors,
     * and they can be different. For example, the pixels do not have the
     * metadata, and their colors can change. We use the first one that can be
     * read, and we do not compare it with the others. If it fails later, for
     * example in the download, we do not try the next one. Also, Java does not
     * keep the order in which the other program offers its flavors.
     */
    public static final DataFlavor[] SUPPORTED_FLAVORS = new DataFlavor[]{
        DataFlavor.javaFileListFlavor,
        new DataFlavor("application/x-java-url;class=java.net.URL", "URL Flavor"),
        new DataFlavor("text/uri-list;class=java.lang.String", "URI Flavor"),
        DataFlavor.stringFlavor,
        DataFlavor.imageFlavor
    };

    /**
     * The links that are in a text.
     *
     * @param list the links, at least one.
     */
    private record Links(List<URI> list) {

    }

    /**
     * Receives the images that are found.
     */
    private final ImageInputListener ImageListener;

    //<editor-fold defaultstate="collapsed" desc="Regex Property File">
    /**
     * The file that has the regular expressions.
     */
    private static final String RESOURCEPATH = "/com/aeongames/stegsolveplus/text/Regex.properties";
    private static final String WINDOWSPATHSETTING = "WindowsPathPattern";
    private static final String LINUXPATHSETTING = "LinuxPathPattern";
    private static final String URL_PATTERN_SETTING = "URLPattern";
    /**
     * The content of {@link #RESOURCEPATH}. Without it, this class cannot be
     * used.
     */
    private static final PropertiesHelper REGEX_RESOURCE;

    static {
        PropertiesHelper res = null;
        try {
            res = new PropertiesHelper(RESOURCEPATH, false, ImageTransferProcessor.class);
        } catch (IOException ex) {
            LoggingHelper.getLogger(LOGGERNAME).log(Level.SEVERE, "Unable to load the regular expressions. The program cannot continue", ex);
        }
        REGEX_RESOURCE = res;
    }
    //</editor-fold >

    //<editor-fold defaultstate="collapsed" desc="Patterns">
    /**
     * Finds the paths of Windows. The group 1 is the path.
     */
    public static final Pattern WINDOWS_PATTERN = Pattern.compile(REGEX_RESOURCE.getProperty(WINDOWSPATHSETTING));
    /**
     * Finds the paths of Linux, one for each line. The group 1 is the path.
     */
    public static final Pattern LINUX_PATTERN = Pattern.compile(REGEX_RESOURCE.getProperty(LINUXPATHSETTING));
    /**
     * Matches the links that we can open: http, https, ftp and file. The group
     * 1 ends after the name of the server, and the group 2 is the rest.
     */
    public static final Pattern URL_PATTERN = Pattern.compile(REGEX_RESOURCE.getProperty(URL_PATTERN_SETTING));
    //</editor-fold >

    /**
     * The folder for our copies of temporary files, see {@link #PrepareFile}.
     * It is null if it cannot be created.
     */
    private final Path ANALYSIS_DIRECTORY;

    /**
     * Creates a processor, and its folder for temporary files.
     *
     * @param listener receives the images that are found.
     */
    public ImageTransferProcessor(ImageInputListener listener) {
        ANALYSIS_DIRECTORY = prepareTmpFolder();
        ImageListener = Objects.requireNonNull(listener, "The listener cannot be null");
    }

    /**
     * Creates the folder for the copies of temporary files. Java deletes it at
     * the end of the program.
     *
     * @return the folder, or null if it cannot be created.
     */
    private Path prepareTmpFolder() {
        Path tmp = null;
        try {
            tmp = Files.createTempDirectory("ImageAnalysis");
            tmp.toFile().deleteOnExit();
        } catch (IOException ex) {
            LoggingHelper.getLogger(ImageTransferProcessor.class.getName()).log(Level.SEVERE, "Unable to create the temporary folder", ex);
        }
        return tmp;
    }

    /**
     * Reads the data of one flavor. The errors are only written in the log.
     *
     * @param flav the flavor to read.
     * @param DropTransferable the data of the drop or of the clipboard.
     * @return the data, or null if it cannot be read.
     */
    private Object getTransferableData(DataFlavor flav, Transferable DropTransferable) {
        var log = LoggingHelper.getLogger(LOGGERNAME);
        Object ob = null;
        try {
            ob = DropTransferable.getTransferData(flav);
        } catch (UnsupportedFlavorException ex) {
            log.log(Level.SEVERE, "The flavor is not supported", ex);
        } catch (IOException ex) {
            log.log(Level.SEVERE, "Unable to read the data", ex);
        }
        if (ob == null) {
            log.log(Level.WARNING, "The data has no content");
        }
        return ob;
    }

    //<editor-fold defaultstate="collapsed" desc="File Related Functions">
    /**
     * Reads the list of files. It ignores the shortcuts to web pages (.url),
     * because they are not images.
     *
     * @param Flavor the flavor of the list of files.
     * @param DropTransferable the data of the drop or of the clipboard.
     * @return the files, or null if there are none.
     */
    private List<Path> preProcessFile(DataFlavor Flavor, Transferable DropTransferable) {
        var ob = getTransferableData(Flavor, DropTransferable);
        if (ob instanceof List<?> FileList) {
            List<Path> ValidFiles = new ArrayList<>(FileList.size());
            for (var objFile : FileList) {
                if (objFile instanceof File DndFile
                        && !DndFile.getName().matches("(?i).*\\.url")) {
                    var pathForFile = PrepareFile(DndFile);
                    ValidFiles.add(pathForFile);
                }
            }
            if (!ValidFiles.isEmpty()) {
                return ValidFiles;
            }
        }
        return null;
    }

    /**
     * Copies the file if it is in the temporary folder of the system, because
     * the other program can delete it or change it after the drop.
     * <p>
     * It can be slow, because it reads the disk or the network. But it must
     * finish before the drop ends, so it cannot run in another thread.
     *
     * @param Potentialfile the file to check.
     * @return the path of the copy, or the original path if a copy is not
     * needed or cannot be created.
     */
    private Path PrepareFile(File Potentialfile) {
        var log = LoggingHelper.getLogger(LOGGERNAME);
        var pathForFile = Potentialfile.toPath();
        if (!Potentialfile.exists() || !Potentialfile.canRead()) {
            return pathForFile;
        }
        if (ANALYSIS_DIRECTORY != null) {
            var tmpfolder = ANALYSIS_DIRECTORY.getParent();
            if (tmpfolder.equals(pathForFile.getParent())) {
                try {
                    var tmpcopy = Files.createTempFile(ANALYSIS_DIRECTORY, pathForFile.getFileName().toString(), null);
                    tmpcopy.toFile().deleteOnExit();
                    Files.copy(pathForFile, tmpcopy, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.COPY_ATTRIBUTES);
                    return tmpcopy;
                } catch (IOException ex) {
                    log.log(Level.SEVERE, "Unable to copy the temporary file", ex);
                }
            }
        }
        return pathForFile;
    }

    //</editor-fold>
    //<editor-fold defaultstate="collapsed" desc="Process URL/URI">
    /**
     * Reads the link object.
     *
     * @param flavor the flavor of the link object.
     * @param DropTransferable the data of the drop or of the clipboard.
     * @return the link, or null if there is none or it is not valid.
     */
    private URL preProcessURL(DataFlavor flavor, Transferable DropTransferable) {
        var ob = getTransferableData(flavor, DropTransferable);
        URL linkreturn = null;
        switch (ob) {
            case URL linkUrl ->
                linkreturn = linkUrl;
            case URI linkURI -> {
                try {
                    linkreturn = linkURI.toURL();
                } catch (MalformedURLException e) {
                    LoggingHelper.getLogger(LOGGERNAME).log(Level.WARNING, "The link is not valid", e);
                }
            }
            default -> {
                String tmp = Objects.isNull(ob) ? "nothing" : ob.getClass().getName();
                LoggingHelper.getLogger(LOGGERNAME).log(Level.WARNING, "The data is not a link. Its type is: {0}", tmp);
            }
        }
        return linkreturn;
    }

    /**
     * Reads the list of links. It has one link for each line, and the lines that
     * start with # are comments.
     *
     * @param flavor the flavor of the list of links.
     * @param DropTransferable the data of the drop or of the clipboard.
     * @return the valid links, each one only once. Empty if there are none.
     */
    private List<URI> preProcessURI(DataFlavor flavor, Transferable DropTransferable) {
        if (!(getTransferableData(flavor, DropTransferable) instanceof String list)) {
            return List.of();
        }
        return list.lines().filter(line -> !line.startsWith("#")).flatMap(line -> TextResolver.toLinks(line).stream()).distinct().toList();
    }
    //</editor-fold>

    //<editor-fold defaultstate="collapsed" desc="ProcessFlavor">
    /**
     * {@inheritDoc}
     * <p>
     * It checks all the flavors of {@link #SUPPORTED_FLAVORS}, not only the one of the
     * parameter, and it opens the source with the most complete data. From the
     * most to the least complete:
     * <ol>
     * <li>The files.</li>
     * <li>A path, or the link of a file: it is the same file.</li>
     * <li>An image written as Base64: it has all the bytes of its file.</li>
     * <li>The web links: the site can change the image, and the download can
     * fail. A list with several links is before a single link.</li>
     * <li>The pixels: there is no metadata and no text.</li>
     * </ol>
     */
    @Override
    public boolean handleFlavor(DataFlavor flavor, StopSignalProvider stopProvider, Transferable transferData) throws DataTransferException {
        if (transferData.isDataFlavorSupported(DataFlavor.javaFileListFlavor)) {
            List<Path> fileList = preProcessFile(DataFlavor.javaFileListFlavor, transferData);
            if (fileList != null) {
                publishFiles(fileList);
                return true;
            }
        }
        //there can be no files, or only shortcuts to web pages. then we check the links and the text.
        URL link = transferData.isDataFlavorSupported(SUPPORTED_FLAVORS[1]) ? preProcessURL(SUPPORTED_FLAVORS[1], transferData) : null;
        //the link of the other program can have invalid characters.
        URI validLink = link == null ? null : TextResolver.toLink(link.toString());
        List<URI> links = transferData.isDataFlavorSupported(SUPPORTED_FLAVORS[2]) ? preProcessURI(SUPPORTED_FLAVORS[2], transferData) : List.of();
        Object text = transferData.isDataFlavorSupported(SUPPORTED_FLAVORS[3]) ? preProcessText(SUPPORTED_FLAVORS[3], transferData) : null;

        var files = findFiles(validLink, links, text);
        if (!files.isEmpty()) {
            publishFiles(files);
        } else if (text instanceof byte[] file) {
            ImageListener.HandleImageFile(file);
        } else if (links.size() > 1) {
            publishLinks(links);
        } else if (validLink != null) {
            publishURI(validLink);
        } else if (link != null) {
            publishURL(link);
        } else if (!links.isEmpty()) {
            publishLinks(links);
        } else if (text instanceof Links textLinks) {
            publishLinks(textLinks.list());
        } else if (publishPixels(transferData)) {
            return true;
        } else if (text instanceof String unknown) {
            //the listener tells the user that it cannot be opened.
            publishTextData(unknown);
        } else {
            LoggingHelper.getLogger(LOGGERNAME).log(Level.INFO, "The data has nothing that can be opened");
            return false;
        }
        return true;
    }

    /**
     * Finds the files in the links and in the text. It uses the first of them
     * that has files.
     *
     * @param link the link object, or null.
     * @param links the list of links.
     * @param text the result of {@link #preProcessText}.
     * @return the files. Empty if there are none.
     */
    private static List<Path> findFiles(URI link, List<URI> links, Object text) {
        var file = link == null ? null : TextResolver.toFile(link);
        if (file != null) {
            return List.of(file);
        }
        var files = findFiles(links);
        if (!files.isEmpty()) {
            return files;
        }
        if (text instanceof Links textLinks) {
            return findFiles(textLinks.list());
        }
        return text instanceof List<?> paths ? paths.stream().map(Path.class::cast).toList() : List.of();
    }

    private static List<Path> findFiles(List<URI> links) {
        return links.stream().map(TextResolver::toFile).filter(Objects::nonNull).toList();
    }
    //</editor-fold>

    /**
     * Reads the text, and finds what it has.
     *
     * @param flavor the flavor of the text.
     * @param DropTransferable the data of the drop or of the clipboard.
     * @return one of these:
     * <ul>
     * <li>{@code byte[]}: the file of an image that is written as Base64.</li>
     * <li>{@link Links}: a link, a list of links, or the images of a web
     * page.</li>
     * <li>{@code List<Path>}: the files that exist.</li>
     * <li>{@link String}: the same text, if it is none of the others.</li>
     * <li>null: the text cannot be read.</li>
     * </ul>
     */
    private Object preProcessText(DataFlavor flavor, Transferable DropTransferable) {
        var ob = getTransferableData(flavor, DropTransferable);
        if (ob == null) {
            return null;
        }
        if (ob instanceof String Data) {
            var image = Base64Image.decode(Data);
            if (image != null) {
                return image;
            }
            Data = Data.strip();
            var link = TextResolver.toLink(Data);
            if (link != null) {
                return new Links(List.of(link));
            }
            var iswin = System.getProperty("os.name", "generic").toLowerCase().strip().contains("window");
            //TODO: test the paths on Linux with a real drop and a real clipboard.
            var fileList = TextResolver.toFiles(Data,
                    iswin ? WINDOWS_PATTERN : LINUX_PATTERN,
                    iswin ? 0x7FFF : 0xFF);
            if (!fileList.isEmpty()) {
                return fileList;
            }
            var links = TextResolver.toImageLinks(Data);
            if (links.isEmpty()) {
                links = TextResolver.toLinks(Data);
            }
            if (!links.isEmpty()) {
                return new Links(links);
            }
            LoggingHelper.getLogger(LOGGERNAME).log(Level.WARNING, "The text is not a link, an image or a file that exists");
            return Data;
        }
        return null;
    }

    /**
     * Sends the pixels to the listener. An image that is not a
     * {@link BufferedImage} can still be loading. So it waits for all the
     * pixels and copies them, before the other program can delete them.
     *
     * @param transferData the data of the drop or of the clipboard.
     * @return true if there was an image.
     */
    private boolean publishPixels(Transferable transferData) {
        if (!transferData.isDataFlavorSupported(DataFlavor.imageFlavor)
                || !(getTransferableData(DataFlavor.imageFlavor, transferData) instanceof Image image)) {
            return false;
        }
        if (image instanceof BufferedImage pixels) {
            ImageListener.HandlePixels(pixels);
            return true;
        }
        //ImageIcon waits until the image is complete.
        var loaded = new ImageIcon(image);
        if (loaded.getIconWidth() <= 0 || loaded.getIconHeight() <= 0) {
            return false;
        }
        var pixels = new BufferedImage(loaded.getIconWidth(), loaded.getIconHeight(), BufferedImage.TYPE_INT_ARGB);
        var graphics = pixels.createGraphics();
        graphics.drawImage(loaded.getImage(), 0, 0, null);
        graphics.dispose();
        ImageListener.HandlePixels(pixels);
        return true;
    }

    /**
     * Sends the files to the listener.
     *
     * @param fileList the files to open.
     */
    private void publishFiles(final List<Path> fileList) {
        ImageListener.HandleFileList(fileList);
    }

    /**
     * Sends a link that {@link TextResolver} cannot read to the listener.
     *
     * @param FileLink the link to open.
     */
    private void publishURL(final URL FileLink) {
        ImageListener.HandleURL(FileLink);
    }

    /**
     * Sends a link to the listener.
     *
     * @param FileLink the link to open.
     */
    private void publishURI(final URI FileLink) {
        ImageListener.HandleURI(FileLink);
    }

    /**
     * Sends one or more links to the listener.
     *
     * @param links the links to open, at least one.
     */
    private void publishLinks(List<URI> links) {
        if (links.size() == 1) {
            publishURI(links.getFirst());
        } else {
            ImageListener.HandleLinks(links);
        }
    }

    /**
     * Sends a text that is not an image, a link or a file to the listener.
     *
     * @param data the text.
     */
    private void publishTextData(final String data) {
        ImageListener.HandleTextData(data);
    }

}
