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
import java.io.Reader;
import java.net.MalformedURLException;
import java.net.URI;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.locks.ReentrantLock;
import java.util.logging.Level;
import java.util.regex.Pattern;
import javax.swing.ImageIcon;
import javax.swing.SwingWorker;

/**
 * Finds the images in the data of a drag and drop, or of the clipboard, and
 * sends them to an {@link ImageInputListener}. The data can have files, links,
 * text or pixels.
 * <p>
 * It works in two steps, and the caller chooses the thread of each one:
 * <ol>
 * <li>{@link #read} copies what we need. For a drop it must run in the thread
 * of the window (EDT), because the other program can delete the data when the
 * drop ends.</li>
 * <li>{@link #search} finds what to open. It can be slow, so for a drop it runs
 * in another thread. {@link ClipboardReader} is already in another thread, and
 * it uses the same one for both steps.</li>
 * </ol>
 *
 * @author Eduardo Vindas
 * @version 2.0
 */
public class ImageTransferProcessor implements FlavorProcessor {

    /**
     * The name of the logger.
     */
    static final String LOGGERNAME = "DataTransferLogger";
    /**
     * True on Windows. It decides how the paths of a text are written.
     */
    static final boolean IS_WINDOWS = System.getProperty("os.name", "generic").toLowerCase().contains("window");
    /**
     * The flavors that this class can read. {@link #search} opens the one with
     * the most complete data.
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

    private static final DataFlavor LINK_FLAVOR = SUPPORTED_FLAVORS[1];
    private static final DataFlavor LINK_LIST_FLAVOR = SUPPORTED_FLAVORS[2];
    /**
     * The same text as {@link DataFlavor#stringFlavor}, but we can read only its
     * start. Not all the programs offer it.
     */
    private static final DataFlavor TEXT_READER_FLAVOR = new DataFlavor("text/plain;class=java.io.Reader", "Text Reader Flavor");

    /**
     * Everything that is not a normal letter, number or symbol. Java can also
     * write a '?' in place of a special letter.
     */
    private static final Pattern NOT_COMPARED = Pattern.compile("[^!-~]+|\\?+");

    /**
     * With more links than this, the user must accept before they are opened.
     */
    public static final int MANY_LINKS = 10;
    /**
     * The maximum number of web links to open at the same time.
     */
    static final int MAX_LINKS = 100;

    /**
     * Receives the images that are found.
     */
    private final ImageInputListener imageListener;
    /**
     * Only one search works at the same time. The next one waits for its turn,
     * even if one comes from a drop and the other one from the clipboard. The
     * thread of the window (EDT) must never wait for it.
     */
    private final ReentrantLock searchLock = new ReentrantLock(true);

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
            res = new PropertiesHelper(() -> ImageTransferProcessor.class.getResourceAsStream(RESOURCEPATH), false);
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
    static final Pattern WINDOWS_PATTERN = Pattern.compile(REGEX_RESOURCE.getProperty(WINDOWSPATHSETTING));
    /**
     * Finds the paths of Linux, one for each line. The group 1 is the path.
     */
    static final Pattern LINUX_PATTERN = Pattern.compile(REGEX_RESOURCE.getProperty(LINUXPATHSETTING));
    /**
     * Matches the links that we can open: http, https, ftp and file. The group
     * 1 ends after the name of the server, and the group 2 is the rest.
     */
    static final Pattern URL_PATTERN = Pattern.compile(REGEX_RESOURCE.getProperty(URL_PATTERN_SETTING));
    //</editor-fold >

    /**
     * The folder for our copies of temporary files, see {@link #prepareFile}.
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
        imageListener = Objects.requireNonNull(listener, "The listener cannot be null");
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
     * Reads the data of one flavor. The errors are only written in the log, so
     * a flavor that fails does not stop the others. For example, Java offers
     * the text of another Java program as a link, even if it is not one.
     *
     * @param flav the flavor to read.
     * @param dropTransferable the data of the drop or of the clipboard.
     * @return the data, or null if it cannot be read.
     */
    private Object getTransferableData(DataFlavor flav, Transferable dropTransferable) {
        var log = LoggingHelper.getLogger(LOGGERNAME);
        Object ob = null;
        try {
            ob = dropTransferable.getTransferData(flav);
        } catch (UnsupportedFlavorException ex) {
            log.log(Level.SEVERE, "The flavor is not supported", ex);
        } catch (MalformedURLException ex) {
            log.log(Level.INFO, "The link object is not a link: {0}", ex.getMessage());
            return null;
        } catch (IOException | RuntimeException ex) {
            log.log(Level.WARNING, "Unable to read the data as " + flav.getHumanPresentableName(), ex);
            return null;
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
     * @param flavor the flavor of the list of files.
     * @param dropTransferable the data of the drop or of the clipboard.
     * @return the files. Empty if there are none.
     */
    private List<Path> preProcessFile(DataFlavor flavor, Transferable dropTransferable) {
        var ob = getTransferableData(flavor, dropTransferable);
        if (ob instanceof List<?> fileList) {
            List<Path> validFiles = new ArrayList<>(fileList.size());
            for (var objFile : fileList) {
                if (objFile instanceof File dndFile
                        && !dndFile.getName().matches("(?i).*\\.url")) {
                    var pathForFile = prepareFile(dndFile);
                    validFiles.add(pathForFile);
                }
            }
            return List.copyOf(validFiles);
        }
        return List.of();
    }

    /**
     * Copies the file if it is in the temporary folder of the system, because
     * the other program can delete it or change it after the drop.
     * <p>
     * It can be slow, because it reads the disk or the network. But it must
     * finish before the drop ends, so it cannot run in another thread.
     *
     * @param potentialFile the file to check.
     * @return the path of the copy, or the original path if a copy is not
     * needed or cannot be created.
     */
    private Path prepareFile(File potentialFile) {
        var log = LoggingHelper.getLogger(LOGGERNAME);
        var pathForFile = potentialFile.toPath();
        if (!potentialFile.exists() || !potentialFile.canRead()) {
            return pathForFile;
        }
        if (ANALYSIS_DIRECTORY != null) {
            var temporaryFolder = ANALYSIS_DIRECTORY.getParent();
            if (temporaryFolder.equals(pathForFile.getParent())) {
                try {
                    var temporaryCopy = Files.createTempFile(ANALYSIS_DIRECTORY, pathForFile.getFileName().toString(), null);
                    temporaryCopy.toFile().deleteOnExit();
                    Files.copy(pathForFile, temporaryCopy, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.COPY_ATTRIBUTES);
                    return temporaryCopy;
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
     * @param dropTransferable the data of the drop or of the clipboard.
     * @return the link, or null if there is none or it is not valid.
     */
    private URL preProcessURL(DataFlavor flavor, Transferable dropTransferable) {
        var ob = getTransferableData(flavor, dropTransferable);
        URL linkResult = null;
        switch (ob) {
            case URL linkUrl ->
                linkResult = linkUrl;
            case URI linkURI -> {
                try {
                    linkResult = linkURI.toURL();
                } catch (MalformedURLException e) {
                    LoggingHelper.getLogger(LOGGERNAME).log(Level.WARNING, "The link is not valid", e);
                }
            }
            case null -> {
                //The log already has the reason.
            }
            default ->
                LoggingHelper.getLogger(LOGGERNAME).log(Level.WARNING, "The data is not a link. Its type is: {0}", ob.getClass().getName());
        }
        return linkResult;
    }

    //</editor-fold>

    //<editor-fold defaultstate="collapsed" desc="Step 1: read">
    /**
     * {@inheritDoc}
     * <p>
     * It reads the drop in the thread that calls it. If there is a text to
     * search, it continues in another thread and returns immediately. If not,
     * the result is ready before it returns.
     *
     * @return false if it is already known that there is nothing to open.
     */
    @Override
    public boolean handleFlavor(DataFlavor flavor, StopSignalProvider stopProvider, Transferable transferData) throws DataTransferException {
        startSearch();
        TransferContent content;
        try {
            content = read(transferData);
        } catch (RuntimeException | Error ex) {
            publish(toFailure(ex));
            return false;
        }
        if (content.needsSearch()) {
            new SwingWorker<Void, Void>() {
                @Override
                protected Void doInBackground() {
                    searchAndPublish(content);
                    return null;
                }
            }.execute();
            return true;
        }
        var result = trySearch(content);
        publish(result);
        return !(result instanceof SearchResult.Nothing);
    }

    /**
     * Copies everything that the search needs. It checks the flavors of {@link
     * #SUPPORTED_FLAVORS}, and it does not search the text.
     *
     * @param transferData the data of the drop or of the clipboard.
     * @return the copy.
     */
    TransferContent read(Transferable transferData) {
        if (transferData.isDataFlavorSupported(DataFlavor.javaFileListFlavor)) {
            var files = preProcessFile(DataFlavor.javaFileListFlavor, transferData);
            if (!files.isEmpty()) {
                return new TransferContent(files, null, null, null, null);
            }
        }
        //There can be no files, or only shortcuts to web pages. Then we check the links and the
        //text.
        var link = transferData.isDataFlavorSupported(LINK_FLAVOR) ? preProcessURL(LINK_FLAVOR, transferData) : null;
        var linkList = transferData.isDataFlavorSupported(LINK_LIST_FLAVOR)
                && getTransferableData(LINK_LIST_FLAVOR, transferData) instanceof String list ? LimitedText.of(list) : null;
        var text = readText(transferData);
        //It can be a normal text that Java also offers as a link. Then only the text has the
        //correct rules.
        if (link != null && isSameText(link.toString(), text)) {
            link = null;
        }
        if (linkList != null && isSameText(linkList.getText(), text)) {
            linkList = null;
        }
        //A link is always better than the pixels. Without it, we do not know yet if they are
        //needed.
        var pixels = link == null ? readPixels(transferData) : null;
        return new TransferContent(List.of(), link, linkList, text, pixels);
    }

    /**
     * Compares a link with the text. The spaces, the ends of the lines and the
     * special letters can be different, because each flavor is converted in its
     * own way.
     *
     * @param link the link object, or the list of links.
     * @param text the text, or null.
     * @return true if both are the same.
     */
    private static boolean isSameText(String link, LimitedText text) {
        return text != null && NOT_COMPARED.matcher(link).replaceAll("").equals(NOT_COMPARED.matcher(text.getText()).replaceAll(""));
    }

    /**
     * Reads the text. If it is possible, it reads only its start.
     *
     * @param transferData the data of the drop or of the clipboard.
     * @return the text, or null if there is none or it cannot be read.
     */
    private LimitedText readText(Transferable transferData) {
        if (transferData.isDataFlavorSupported(TEXT_READER_FLAVOR)
                && getTransferableData(TEXT_READER_FLAVOR, transferData) instanceof Reader source) {
            try (source) {
                return LimitedText.of(source);
            } catch (IOException ex) {
                LoggingHelper.getLogger(LOGGERNAME).log(Level.WARNING, "Unable to read the start of the text. It will be read completely", ex);
            }
        }
        return transferData.isDataFlavorSupported(DataFlavor.stringFlavor)
                && getTransferableData(DataFlavor.stringFlavor, transferData) instanceof String text ? LimitedText.of(text) : null;
    }

    /**
     * Reads the pixels. An image that is not a {@link BufferedImage} can still
     * be loading. So it waits for all the pixels and copies them, before the
     * other program can delete them.
     *
     * @param transferData the data of the drop or of the clipboard.
     * @return the image, or null if there is none.
     */
    private BufferedImage readPixels(Transferable transferData) {
        if (!transferData.isDataFlavorSupported(DataFlavor.imageFlavor)
                || !(getTransferableData(DataFlavor.imageFlavor, transferData) instanceof Image image)) {
            return null;
        }
        if (image instanceof BufferedImage pixels) {
            return pixels;
        }
        //ImageIcon waits until the image is complete.
        var loaded = new ImageIcon(image);
        if (loaded.getIconWidth() <= 0 || loaded.getIconHeight() <= 0) {
            return null;
        }
        var pixels = new BufferedImage(loaded.getIconWidth(), loaded.getIconHeight(), BufferedImage.TYPE_INT_ARGB);
        var graphics = pixels.createGraphics();
        graphics.drawImage(loaded.getImage(), 0, 0, null);
        graphics.dispose();
        return pixels;
    }
    //</editor-fold>

    //<editor-fold defaultstate="collapsed" desc="Step 2: search">
    /**
     * Finds what to open. It only searches: it does not create threads and it
     * does not call the listener. It opens the source with the most complete
     * data. From the most to the least complete:
     * <ol>
     * <li>The files.</li>
     * <li>A path, or the link of a file: it is the same file.</li>
     * <li>An image written as Base64: it has all the bytes of its file.</li>
     * <li>The web links: the site can change the image, and the download can
     * fail. A list with several links is before a single link.</li>
     * <li>The pixels: there is no metadata and no text.</li>
     * <li>The links of a sentence that may not be images. The user must accept
     * them first.</li>
     * </ol>
     *
     * @param content the data of the drop or of the clipboard.
     * @return what to open, or the reason if there is nothing.
     */
    SearchResult search(TransferContent content) {
        if (!content.files().isEmpty()) {
            return new SearchResult.Files(content.files(), Set.of());
        }
        //The link of the other program can have invalid characters.
        var link = content.link() == null ? null : TextResolver.toLink(content.link().toString());
        var file = link == null ? null : TextResolver.toFile(link);
        if (file != null) {
            return new SearchResult.Files(List.of(file), Set.of());
        }
        var list = content.linkList() == null ? List.<URI>of() : findListLinks(content.linkList());
        var listLimits = limitsOf(content.linkList());
        var listFiles = findFiles(list);
        if (!listFiles.isEmpty()) {
            return new SearchResult.Files(listFiles, listLimits);
        }
        var text = searchText(content.text(), content.pixels());
        if (text instanceof SearchResult.Files || text instanceof SearchResult.ImageFile) {
            return text;
        }
        if (list.size() > 1 || link == null && content.link() == null && !list.isEmpty()) {
            return toResult(TextResolver.toURLs(list), true, listLimits);
        }
        if (content.link() != null) {
            return toResult(link == null ? List.of(content.link()) : TextResolver.toURLs(List.of(link)), true, Set.of());
        }
        if (text instanceof SearchResult.Nothing && content.pixels() != null) {
            return new SearchResult.Pixels(content.pixels());
        }
        return text;
    }

    /**
     * Finds what a text has.
     *
     * @param content the text, or null.
     * @param pixels the copied image, or null. It is better than the links that
     * may not be images.
     * @return the files, the image or the links. If there are none, the reason.
     */
    private static SearchResult searchText(LimitedText content, BufferedImage pixels) {
        if (content == null) {
            return new SearchResult.Nothing("There is no image, file or link in this data.", Set.of());
        }
        var limits = limitsOf(content);
        if (content.hasSigns()) {
            var image = content.getBase64() == null ? null : Base64Image.decode(content.getBase64());
            if (image != null) {
                return new SearchResult.ImageFile(image);
            }
            var text = content.getText().strip();
            var link = TextResolver.toLink(text);
            //TODO: test the paths on Linux with a real drop and a real clipboard.
            var found = link != null ? new TextResolver.FoundFiles(List.of(), false)
                    : TextResolver.toFiles(text, IS_WINDOWS ? WINDOWS_PATTERN : LINUX_PATTERN, IS_WINDOWS ? 0x7FFF : 0xFF);
            if (found.isCut()) {
                limits.add(SearchResult.Limit.PATHS);
            }
            if (!found.files().isEmpty()) {
                return new SearchResult.Files(found.files(), limits);
            }
            var links = findTextLinks(text);
            var files = findFiles(links.links());
            if (!files.isEmpty()) {
                return new SearchResult.Files(files, limits);
            }
            if (!links.areCertain() && pixels != null) {
                return new SearchResult.Pixels(pixels);
            }
            if (!links.links().isEmpty()) {
                return toResult(TextResolver.toURLs(links.links()), links.areCertain(), limits);
            }
        }
        LoggingHelper.getLogger(LOGGERNAME).log(Level.WARNING, "The text is not a link, an image or an existing file");
        return new SearchResult.Nothing("This text is not a valid link, an existing file or an image.", limits);
    }

    /**
     * Finds the links of a text. The normal links of a web page are usually
     * other pages, so it uses only its images.
     */
    private static TextResolver.FoundLinks findTextLinks(String text) {
        var link = TextResolver.toLink(text);
        if (link != null && !TextResolver.isSentence(text)) {
            return new TextResolver.FoundLinks(List.of(link), true);
        }
        return TextResolver.isWebPage(text)
                ? new TextResolver.FoundLinks(TextResolver.toImageLinks(text), true) : TextResolver.findLinks(text);
    }

    /**
     * Reads a list of links. It has one link for each line, and the lines that
     * start with # are comments.
     */
    private static List<URI> findListLinks(LimitedText list) {
        return list.getText().lines().filter(line -> !line.startsWith("#")).flatMap(line -> TextResolver.toLinks(line).stream()).distinct().toList();
    }

    private static List<Path> findFiles(List<URI> links) {
        return links.stream().map(TextResolver::toFile).filter(Objects::nonNull).toList();
    }

    private static Set<SearchResult.Limit> limitsOf(LimitedText text) {
        var limits = EnumSet.noneOf(SearchResult.Limit.class);
        if (text != null && text.isCut()) {
            limits.add(SearchResult.Limit.TEXT);
        }
        return limits;
    }

    /**
     * Creates the result of one or more web links, with their limit.
     *
     * @param links the links, at least one.
     * @param areCertain false if they may not be images.
     * @param limits the limits that were already reached.
     */
    private static SearchResult toResult(List<URL> links, boolean areCertain, Set<SearchResult.Limit> limits) {
        if (links.size() > MAX_LINKS) {
            limits.add(SearchResult.Limit.LINKS);
            links = links.subList(0, MAX_LINKS);
        }
        return new SearchResult.Links(links, !areCertain || links.size() > MANY_LINKS, limits);
    }

    /**
     * Searches when it is the turn of this thread, and sends the result to the
     * listener. Do not call it in the thread of the window (EDT).
     *
     * @param content the data to search.
     */
    void searchAndPublish(TransferContent content) {
        SearchResult result;
        searchLock.lock();
        try {
            result = trySearch(content);
        } finally {
            searchLock.unlock();
        }
        publish(result);
    }

    /**
     * Searches, and if there is an error it returns it as a result. So the
     * listener always receives one.
     */
    private SearchResult trySearch(TransferContent content) {
        try {
            return search(content);
        } catch (RuntimeException | Error ex) {
            return toFailure(ex);
        }
    }

    private static SearchResult toFailure(Throwable error) {
        LoggingHelper.getLogger(LOGGERNAME).log(Level.SEVERE, "Unable to search the data", error);
        return new SearchResult.Nothing("This data cannot be read.", Set.of());
    }
    //</editor-fold>

    /**
     * Tells the listener that we start to read. After it, {@link #publish} must
     * be called one time.
     */
    void startSearch() {
        imageListener.onSearchStarted();
    }

    /**
     * Sends the result to the listener.
     *
     * @param result what was found.
     */
    void publish(SearchResult result) {
        imageListener.onResult(result);
    }

}
