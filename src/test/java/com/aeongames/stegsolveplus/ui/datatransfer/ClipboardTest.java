/*
 *
 * Copyright © 2026 Eduardo Vindas.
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
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.net.URI;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

/**
 * uses its own clipboard, so the one of the user does not change.
 */
class ClipboardTest {

    private static final DataFlavor URL_OBJECT = ImageTransferProcessor.SUPPORTED_FLAVORS[1];
    private static final DataFlavor URI_LIST = ImageTransferProcessor.SUPPORTED_FLAVORS[2];
    private final List<Object> received = new ArrayList<>();
    private final ImageTransferProcessor processor = new ImageTransferProcessor(new ImageInputListener() {
        @Override
        public void HandleFileList(List<Path> files) {
            received.add(files);
        }

        @Override
        public void HandleURL(URL link) {
            received.add(link);
        }

        @Override
        public void HandleURI(URI link) {
            received.add(link);
        }

        @Override
        public void HandleLinks(List<URI> links) {
            received.add(links);
        }

        @Override
        public void HandleTextData(String text) {
            received.add("text: " + text);
        }

        @Override
        public void HandleImageFile(byte[] data) {
            received.add(data);
        }

        @Override
        public void HandlePixels(BufferedImage pixels) {
            received.add(pixels);
        }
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

    private boolean open(Transferable content) throws Exception {
        var clipboard = new Clipboard("test");
        clipboard.setContents(content, null);
        return new ClipboardReader(clipboard, processor).open();
    }

    private Object openOne(Transferable content) throws Exception {
        assertTrue(open(content));
        assertEquals(1, received.size(), received::toString);
        return received.getFirst();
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
        assertFalse(new ClipboardReader(new Clipboard("empty"), processor).open());
        assertFalse(open(new Content(Map.of(new DataFlavor("text/other;class=java.lang.String"), "x"))));
        assertTrue(received.isEmpty());
    }

    @Test
    void aCopiedFile(@TempDir Path folder) throws Exception {
        var file = Files.write(folder.resolve("image.png"), png());
        assertEquals(List.of(file), openOne(new Content(Map.of(DataFlavor.javaFileListFlavor, List.of(new File(file.toString())), DataFlavor.imageFlavor, image()))));
    }

    @Test
    void aCopiedLinkOrPath(@TempDir Path folder) throws Exception {
        assertEquals(URI.create("https://example.com/a.png"), openOne(new StringSelection(" https://example.com/a.png\n")));
        received.clear();
        var file = Files.write(folder.resolve("image.png"), png());
        assertEquals(List.of(file), openOne(new StringSelection(file.toString())));
    }

    @Test
    void theLinkIsBetterThanThePixels() throws Exception {
        assertEquals(URI.create("https://example.com/a.png"), openOne(new Content(Map.of(
                DataFlavor.imageFlavor, image(), DataFlavor.stringFlavor, "https://example.com/a.png"))));
    }

    /**
     * removes the best source each time, and the next one must be opened.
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
        received.clear();
        data.remove(DataFlavor.javaFileListFlavor);
        assertEquals(List.of(file), openOne(new Content(data)));
        received.clear();
        data.put(DataFlavor.stringFlavor, Base64.getEncoder().encodeToString(png()));
        assertArrayEquals(png(), (byte[]) openOne(new Content(data)));
        received.clear();
        data.put(DataFlavor.stringFlavor, "the name of the page");
        assertEquals(web, openOne(new Content(data)));
        received.clear();
        data.remove(URL_OBJECT);
        assertEquals(URI.create("https://example.com/b.png"), openOne(new Content(data)));
        received.clear();
        data.remove(URI_LIST);
        assertSame(pixels, openOne(new Content(data)));
        received.clear();
        data.remove(DataFlavor.imageFlavor);
        assertEquals("text: the name of the page", openOne(new Content(data)));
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
        received.clear();
        assertArrayEquals(png(), (byte[]) openOne(new StringSelection(header + Base64.getMimeEncoder().encodeToString(png()))));
    }

    @ParameterizedTest
    @ValueSource(strings = {"hello", "Qkxx", "data:image/png;base64,", "data:image/png;base64,***", "data:text/plain;base64,aGVsbG8=",
        "QUJDREVGR0hJSktMTU5PUFFSU1RVVldYWVphYmNkZWZnaGlqa2xtbm9w"})
    void aNormalTextIsNotAnImage(String text) throws Exception {
        assertEquals("text: " + text, openOne(new StringSelection(text)));
    }

    @Test
    void aListOfLinks(@TempDir Path folder) throws Exception {
        var first = Files.write(folder.resolve("a b.png"), png());
        var second = Files.write(folder.resolve("c.png"), png());
        assertEquals(List.of(first, second), openOne(new Content(Map.of(URI_LIST, "# files\r\n" + first.toUri() + "\r\n" + second.toUri() + "\r\n"))));
        received.clear();
        assertEquals(URI.create("https://example.com/a.png"), openOne(new Content(Map.of(URI_LIST, "https://example.com/a.png\r\n"))));
    }

    @Test
    void severalWebLinks(@TempDir Path folder) throws Exception {
        var links = List.of(URI.create("https://example.com/a.png"), URI.create("https://example.com/b.png"));
        var list = "https://example.com/a.png\r\nhttps://example.com/b.png\r\n";
        assertEquals(links, openOne(new Content(Map.of(URI_LIST, "#links\r\n" + list, URL_OBJECT, links.getFirst().toURL()))));
        received.clear();
        assertEquals(links, openOne(new StringSelection(list)));
        received.clear();
        assertEquals(links, openOne(new StringSelection("<p><img src='https://example.com/a.png'><img src='https://example.com/b.png'></p>")));
        received.clear();
        assertEquals(links.getFirst(), openOne(new StringSelection("<img src='https://example.com/a.png'>")));
        received.clear();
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
        assertTrue(new ClipboardReader(busy, processor).open());
        assertEquals(3, attempts.get());
        attempts.set(-1000);
        assertThrows(IllegalStateException.class, () -> new ClipboardReader(busy, processor).open());
    }
}
