/*
 *
 * Copyright © 2026-2027 Eduardo Vindas.
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 */
package com.aeongames.stegsolveplus.ui.datatransfer;

import java.awt.Image;
import java.awt.Toolkit;
import java.awt.datatransfer.Clipboard;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.StringSelection;
import java.awt.datatransfer.Transferable;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.awt.dnd.InvalidDnDOperationException;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Uses its own clipboard, so the one of the user does not change.
 */
class ClipboardTest {

    private static final DataFlavor URL_OBJECT = ImageTransferProcessor.SUPPORTED_FLAVORS[1];
    private static final DataFlavor URI_LIST = ImageTransferProcessor.SUPPORTED_FLAVORS[2];
    private static final String NO_IMAGE = "This text is not a valid link, an existing file or an image.";
    private static final String EMPTY = "There is no image, file or link in the clipboard.";
    private final List<Object> received = new ArrayList<>();
    private final List<SearchResult> results = new ArrayList<>();
    private final ImageTransferProcessor processor = new ImageTransferProcessor(result -> {
        results.add(result);
        //The class URL connects to the server to compare two links, so this uses URI.
        received.add(switch (result) {
            case SearchResult.Files found ->
                found.files();
            case SearchResult.Links found ->
                found.links().stream().map(link -> URI.create(link.toString())).toList();
            case SearchResult.ImageFile found ->
                found.data();
            case SearchResult.Pixels found ->
                found.image();
            case SearchResult.Nothing found ->
                found.reason();
        });
    });

    private record Content(Map<DataFlavor, Object> data) implements Transferable {

        @Override
        public DataFlavor[] getTransferDataFlavors() {
            return data.keySet().toArray(DataFlavor[]::new);
        }

        @Override
        public boolean isDataFlavorSupported(DataFlavor flavor) {
            return data.containsKey(flavor);
        }

        @Override
        public Object getTransferData(DataFlavor flavor) throws UnsupportedFlavorException {
            if (!data.containsKey(flavor)) {
                throw new UnsupportedFlavorException(flavor);
            }
            return data.get(flavor);
        }
    }

    private Object openOne(Transferable content) {
        var clipboard = new Clipboard("test");
        clipboard.setContents(content, null);
        return openOne(clipboard);
    }

    private Object openOne(Clipboard clipboard) {
        received.clear();
        results.clear();
        new ClipboardReader(clipboard, processor).open();
        assertEquals(1, received.size(), received::toString);
        return received.getFirst();
    }

    private static List<URI> links(String... links) {
        return Arrays.stream(links).map(URI::create).toList();
    }

    private static BufferedImage image() {
        var image = new BufferedImage(3, 2, BufferedImage.TYPE_INT_ARGB);
        image.setRGB(1, 1, 0x40123456);
        return image;
    }

    private static byte[] png() throws Exception {
        var out = new ByteArrayOutputStream();
        assertTrue(ImageIO.write(image(), "png", out));
        out.write("hidden".getBytes());
        return out.toByteArray();
    }

    @Test
    void anEmptyClipboard() throws Exception {
        assertEquals(EMPTY, openOne(new Clipboard("empty")));
        assertEquals(EMPTY, openOne(new Content(Map.of(new DataFlavor("text/other;class=java.lang.String"), "x"))));
    }

    @Test
    void aCopiedFile(@TempDir Path folder) throws Exception {
        var file = Files.write(folder.resolve("image.png"), png());
        assertEquals(List.of(file), openOne(new Content(Map.of(DataFlavor.javaFileListFlavor, List.of(new File(file.toString())), DataFlavor.imageFlavor, image()))));
    }

    @Test
    void aCopiedLinkOrPath(@TempDir Path folder) throws Exception {
        assertEquals(links("https://example.com/a.png"), openOne(new StringSelection(" https://example.com/a.png\n")));
        var file = Files.write(folder.resolve("image.png"), png());
        assertEquals(List.of(file), openOne(new StringSelection(file.toString())));
    }

    @Test
    void theLinkIsBetterThanThePixels() throws Exception {
        assertEquals(links("https://example.com/a.png"), openOne(new Content(Map.of(
                DataFlavor.imageFlavor, image(), DataFlavor.stringFlavor, "https://example.com/a.png"))));
    }

    /**
     * Removes the best source each time, and the next one must be opened.
     */
    @Test
    void theMostCompleteDataIsFirst(@TempDir Path folder) throws Exception {
        var file = Files.write(folder.resolve("image.png"), png());
        var web = URI.create("https://example.com/a.png");
        var pixels = image();
        var data = new HashMap<DataFlavor, Object>(Map.of(
                DataFlavor.javaFileListFlavor, List.of(file.toFile()),
                URL_OBJECT, web.toURL(),
                URI_LIST, "https://example.com/b.png",
                DataFlavor.stringFlavor, file.toString(),
                DataFlavor.imageFlavor, pixels));
        assertEquals(List.of(file), openOne(new Content(data)));
        data.remove(DataFlavor.javaFileListFlavor);
        assertEquals(List.of(file), openOne(new Content(data)));
        data.put(DataFlavor.stringFlavor, Base64.getEncoder().encodeToString(png()));
        assertArrayEquals(png(), (byte[]) openOne(new Content(data)));
        data.put(DataFlavor.stringFlavor, "the name of the page");
        assertEquals(List.of(web), openOne(new Content(data)));
        data.remove(URL_OBJECT);
        assertEquals(links("https://example.com/b.png"), openOne(new Content(data)));
        data.remove(URI_LIST);
        assertSame(pixels, openOne(new Content(data)));
        data.remove(DataFlavor.imageFlavor);
        assertEquals(NO_IMAGE, openOne(new Content(data)));
    }

    @Test
    void theLinkObjectOfAFileIsTheFile(@TempDir Path folder) throws Exception {
        var file = Files.write(folder.resolve("a b.png"), png());
        assertEquals(List.of(file), openOne(new Content(Map.of(URL_OBJECT, file.toUri().toURL(),
                DataFlavor.stringFlavor, "https://example.com/a.png"))));
    }

    @Test
    void theImageIsBetterThanANormalText() throws Exception {
        var pixels = image();
        assertSame(pixels, openOne(new Content(Map.of(DataFlavor.imageFlavor, pixels, DataFlavor.stringFlavor, "a table"))));
    }

    @Test
    void onlyPixels() throws Exception {
        var pixels = image();
        assertSame(pixels, openOne(new Content(Map.of(DataFlavor.imageFlavor, pixels))));
    }

    @Test
    void anotherTypeOfImageKeepsItsColors() throws Exception {
        Image image = Toolkit.getDefaultToolkit().createImage(image().getSource());
        var pixels = (BufferedImage) openOne(new Content(Map.of(DataFlavor.imageFlavor, image)));
        assertEquals(3, pixels.getWidth());
        assertEquals(2, pixels.getHeight());
        assertEquals(0x40, pixels.getRGB(1, 1) >>> 24);
        assertEquals(0, pixels.getRGB(0, 0));
    }

    @ParameterizedTest
    @ValueSource(strings = {"data:image/png;base64,", "DATA:image/png;charset=utf-8;base64,\n", "", "  \n"})
    void aBase64ImageKeepsAllItsBytes(String header) throws Exception {
        assertArrayEquals(png(), (byte[]) openOne(new StringSelection(header + Base64.getEncoder().encodeToString(png()))));
        assertArrayEquals(png(), (byte[]) openOne(new StringSelection(header + Base64.getMimeEncoder().encodeToString(png()))));
    }

    @ParameterizedTest
    @ValueSource(strings = {"hello", "Qkxx", "data:image/png;base64,", "data:image/png;base64,***", "data:text/plain;base64,aGVsbG8=",
        "QUJDREVGR0hJSktMTU5PUFFSU1RVVldYWVphYmNkZWZnaGlqa2xtbm9w"})
    void aNormalTextIsNotAnImage(String text) throws Exception {
        assertEquals(NO_IMAGE, openOne(new StringSelection(text)));
    }

    @Test
    void aListOfLinks(@TempDir Path folder) throws Exception {
        var first = Files.write(folder.resolve("a b.png"), png());
        var second = Files.write(folder.resolve("c.png"), png());
        assertEquals(List.of(first, second), openOne(new Content(Map.of(URI_LIST, "# files\r\n" + first.toUri() + "\r\n" + second.toUri() + "\r\n"))));
        assertEquals(links("https://example.com/a.png"), openOne(new Content(Map.of(URI_LIST, "https://example.com/a.png\r\n"))));
    }

    @Test
    void severalWebLinks(@TempDir Path folder) throws Exception {
        var links = List.of(URI.create("https://example.com/a.png"), URI.create("https://example.com/b.png"));
        var list = "https://example.com/a.png\r\nhttps://example.com/b.png\r\n";
        assertEquals(links, openOne(new Content(Map.of(URI_LIST, "#links\r\n" + list, URL_OBJECT, links.getFirst().toURL()))));
        assertEquals(links, openOne(new StringSelection(list)));
        assertEquals(links, openOne(new StringSelection("<p><img src='https://example.com/a.png'><img src='https://example.com/b.png'></p>")));
        assertEquals(links("https://example.com/a.png"), openOne(new StringSelection("<img src='https://example.com/a.png'>")));
        var file = Files.write(folder.resolve("a b.png"), png());
        assertEquals(List.of(file), openOne(new StringSelection(file.toUri() + "\n" + list)));
    }

    @Test
    void itTriesAgainIfTheClipboardIsBusy() throws Exception {
        var attempts = new AtomicInteger();
        var busy = new Clipboard("busy") {
            @Override
            public synchronized Transferable getContents(Object requestor) {
                if (attempts.incrementAndGet() < 3) {
                    throw new IllegalStateException("cannot open system clipboard");
                }
                return new StringSelection("https://example.com/a.png");
            }
        };
        assertEquals(links("https://example.com/a.png"), openOne(busy));
        //Two that fail, one for the types and one for the data.
        assertEquals(4, attempts.get());
        attempts.set(-1000);
        assertTrue(openOne(busy).toString().startsWith("The clipboard cannot be read."));
    }

    @Test
    void theRulesOfEachKindOfText() {
        assertEquals(links("https://a.com/x.png"), openOne(new StringSelection("Look at https://a.com/x.png, it is nice")));
        assertEquals(new SearchResult.Links(((SearchResult.Links) results.getFirst()).links(), false, Set.of()), results.getFirst());
        assertEquals(links("https://a.com/page"), openOne(new StringSelection("Look at https://a.com/page, it is nice")));
        assertTrue(((SearchResult.Links) results.getFirst()).askFirst());
        assertEquals(NO_IMAGE, openOne(new StringSelection("<p>\nhttps://a.com/x.png\n<a href=\"https://a.com/page\">page</a>")));
        assertEquals(NO_IMAGE, openOne(new StringSelection("<img src='short.png'> https://a.com/x.png")));
    }

    @Test
    void thePixelsAreBetterThanALinkThatMayNotBeAnImage() {
        var pixels = image();
        assertSame(pixels, openOne(new Content(Map.of(DataFlavor.imageFlavor, pixels, DataFlavor.stringFlavor, "see https://a.com/page"))));
        assertEquals(links("https://a.com/x.png"), openOne(new Content(Map.of(DataFlavor.imageFlavor, pixels, DataFlavor.stringFlavor, "see https://a.com/x.png"))));
    }

    private static String listOfLinks(int total) {
        return IntStream.range(0, total).mapToObj(number -> "https://a.com/" + number).collect(Collectors.joining("\n"));
    }

    @ParameterizedTest
    @CsvSource({"1, 1, false, false", "10, 10, false, false", "11, 11, true, false", "100, 100, true, false", "101, 100, true, true"})
    void theLimitOfTheLinks(int total, int used, boolean askFirst, boolean isLimited) {
        for (var flavor : List.of(DataFlavor.stringFlavor, URI_LIST)) {
            openOne(new Content(Map.of(flavor, listOfLinks(total))));
            var found = (SearchResult.Links) results.getFirst();
            assertEquals(used, found.links().size());
            assertEquals(askFirst, found.askFirst());
            assertEquals(isLimited ? Set.of(SearchResult.Limit.LINKS) : Set.of(), found.reachedLimits());
        }
    }

    @Test
    void theLimitOfTheText() throws Exception {
        var space = " ".repeat(LimitedText.MAX_LENGTH - 20);
        assertEquals(links("https://a.com/x.png"), openOne(new StringSelection("https://a.com/x.png\n" + space + "\nhttps://a.com/y.png")));
        assertEquals(Set.of(SearchResult.Limit.TEXT), ((SearchResult.Links) results.getFirst()).reachedLimits());
        assertEquals(NO_IMAGE, openOne(new StringSelection("hello" + space + space + "https://a.com/y.png")));
        assertEquals(Set.of(SearchResult.Limit.TEXT), ((SearchResult.Nothing) results.getFirst()).reachedLimits());
        var large = new byte[LimitedText.MAX_LENGTH];
        System.arraycopy(png(), 0, large, 0, png().length);
        assertArrayEquals(large, (byte[]) openOne(new StringSelection(Base64.getEncoder().encodeToString(large))));
    }

    /**
     * Another Java program writes its text also as a link. So Java offers the
     * same text as a link object and as a list of links.
     *
     * @param text the text.
     * @param isDrop true if it is a drop. Then Java cannot convert any link.
     */
    private record JavaText(String text, boolean isDrop) implements Transferable {

        @Override
        public DataFlavor[] getTransferDataFlavors() {
            return new DataFlavor[]{DataFlavor.stringFlavor, URL_OBJECT, URI_LIST};
        }

        @Override
        public boolean isDataFlavorSupported(DataFlavor flavor) {
            return List.of(getTransferDataFlavors()).contains(flavor);
        }

        @Override
        @SuppressWarnings("deprecation")
        public Object getTransferData(DataFlavor flavor) throws IOException {
            if (!URL_OBJECT.equals(flavor)) {
                return text;
            }
            if (isDrop) {
                throw new InvalidDnDOperationException("invalid stream header: 433A5C55");
            }
            return new URL(text);
        }
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void theTextOfAnotherJavaProgram(boolean isDrop, @TempDir Path folder) throws Exception {
        var file = Files.write(folder.resolve("a b.png"), png());
        for (var text : List.of("Hello, how are you?", "https://a.com/x.png", "https://a.com/x.png is nice", "https://a.com/?\u00f1=1 is nice",
                "Look at https://a.com/x.png, it is nice", "Look at https://a.com/page, it is nice", "mailto:someone",
                "https://a.com/1\nhttps://a.com/2", "<img src='https://a.com/x.png'>", folder.resolve("no.png") + "\n" + file, file.toUri().toString())) {
            var expected = openOne(new StringSelection(text));
            var isAsked = results.getFirst() instanceof SearchResult.Links links && links.askFirst();
            assertEquals(expected, openOne(new JavaText(text, isDrop)), text);
            assertEquals(isAsked, results.getFirst() instanceof SearchResult.Links links && links.askFirst(), text);
        }
        assertArrayEquals(png(), (byte[]) openOne(new JavaText("data:image/png;base64," + Base64.getEncoder().encodeToString(png()), isDrop)));
    }
}
