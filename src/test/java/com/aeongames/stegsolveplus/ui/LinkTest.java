/*
 *
 * Copyright © 2026-2027 Eduardo Vindas.
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 */
package com.aeongames.stegsolveplus.ui;

import com.aeongames.stegsolveplus.StegnoTools.StegnoAnalyzer;
import java.awt.image.BufferedImage;
import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Random;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import javax.imageio.ImageIO;
import javax.swing.JProgressBar;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import javax.swing.text.JTextComponent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Checks that the images of a link are opened, and only if they are complete.
 */
class LinkTest {

    private final AtomicInteger downloads = new AtomicInteger();
    private ServerSocket server;
    private byte[] file;

    @BeforeEach
    void startServer() throws Exception {
        var image = new ByteArrayOutputStream();
        var pixels = new BufferedImage(64, 64, BufferedImage.TYPE_3BYTE_BGR);
        pixels.setRGB(0, 0, 64, 64, new Random(1).ints(64 * 64).toArray(), 0, 64);
        assertTrue(ImageIO.write(pixels, "jpg", image));
        image.write("hidden message".getBytes(StandardCharsets.US_ASCII));
        file = image.toByteArray();
        server = new ServerSocket(0, 50, InetAddress.getLoopbackAddress());
        var thread = new Thread(() -> {
            while (true) {
                try (var client = server.accept()) {
                    var in = new BufferedReader(new InputStreamReader(client.getInputStream(), StandardCharsets.ISO_8859_1));
                    String path = in.readLine().split(" ")[1];
                    while (!in.readLine().isEmpty()) {
                        //The headers are not needed.
                    }
                    downloads.incrementAndGet();
                    String head = path.startsWith("/missing") ? "404 Not Found\r\nContent-Length: 0\r\n"
                            : path.startsWith("/nosize") ? "200 OK\r\n" : "200 OK\r\nContent-Length: " + file.length + "\r\n";
                    var out = client.getOutputStream();
                    out.write(("HTTP/1.1 " + head + "Connection: close\r\n\r\n").getBytes(StandardCharsets.ISO_8859_1));
                    if (!path.startsWith("/missing")) {
                        out.write(file, 0, path.contains("cut") ? file.length / 2 : file.length);
                    }
                    out.flush();
                } catch (IOException ex) {
                    if (server.isClosed()) {
                        return;
                    }
                }
            }
        });
        thread.setDaemon(true);
        thread.start();
    }

    @AfterEach
    void stopServer() throws IOException {
        server.close();
    }

    private InvestigationTab open(String path) throws Exception {
        var tab = new InvestigationTab[1];
        var link = URI.create("http://127.0.0.1:" + server.getLocalPort() + path).toURL();
        SwingUtilities.invokeAndWait(() -> tab[0] = new InvestigationTab(link));
        return tab[0];
    }

    private static Object field(InvestigationTab tab, String name) throws Exception {
        var field = InvestigationTab.class.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(tab);
    }

    private static BufferedImage load(InvestigationTab tab) throws Exception {
        var result = new BufferedImage[1];
        var loaded = new CountDownLatch(1);
        ((StegnoAnalyzer) field(tab, "analyst")).loadImageData(image -> {
            result[0] = image;
            loaded.countDown();
        });
        assertTrue(loaded.await(20, TimeUnit.SECONDS));
        return result[0];
    }

    private static void waitForText(JTextComponent box, String text) throws Exception {
        long limit = System.currentTimeMillis() + 5_000;
        while (!box.getText().contains(text) && System.currentTimeMillis() < limit) {
            Thread.sleep(20);
        }
        assertTrue(box.getText().contains(text), "the box has: " + box.getText());
    }

    @ParameterizedTest
    @ValueSource(strings = {"/image.jpg", "/nosize.jpg"})
    void theImageAndTheTextUseOneDownload(String path) throws Exception {
        var tab = open(path);
        var image = load(tab);
        assertNotNull(image);
        assertEquals(64, image.getWidth());
        waitForText((JTextComponent) field(tab, "txtMetadata"), "Image Width");
        var finished = new CountDownLatch(1);
        ((StegnoAnalyzer) field(tab, "analyst")).runTextAnalysis(ok -> finished.countDown());
        assertTrue(finished.await(20, TimeUnit.SECONDS));
        waitForText((JTextComponent) field(tab, "txtFileText01"), "hidden message");
        assertEquals(1, downloads.get());
    }

    @ParameterizedTest
    @ValueSource(strings = {"/image.jpg", "/nosize.jpg", "/cut.jpg", "/missing.jpg"})
    void theFooterShowsTheDownload(String path) throws Exception {
        var tab = open(path);
        var footer = (Footer) field(tab, "pFooter");
        var texts = new CopyOnWriteArrayList<String>();
        var percents = new CopyOnWriteArrayList<Integer>();
        var unknown = new CopyOnWriteArrayList<Boolean>();
        footer.getStatusBarPojo().addPropertyListener((source, value) -> texts.add(value));
        footer.getProgressPojo().addPropertyListener((source, value) -> percents.add(value));
        footer.getIndeterminatePojo().addPropertyListener((source, value) -> unknown.add(value));
        load(tab);
        assertTrue(texts.contains("Connecting to 127.0.0.1"), texts::toString);
        assertTrue(unknown.contains(true));
        assertEquals(path.equals("/image.jpg"), percents.contains(100));
        assertEquals(path.equals("/image.jpg"), texts.stream().anyMatch(text -> text.endsWith("(100%)")), texts::toString);
        assertEquals(!path.equals("/missing.jpg"), texts.stream().anyMatch(text -> text.startsWith("Downloading: ")), texts::toString);
        assertEquals(0, footer.getProgressPojo().getValue());
        assertFalse(footer.getIndeterminatePojo().getValue());
        SwingUtilities.invokeAndWait(() -> {
            var bar = Arrays.stream(footer.getComponents()).filter(JProgressBar.class::isInstance).map(JProgressBar.class::cast).findFirst().orElseThrow();
            assertEquals(0, bar.getValue());
            assertFalse(bar.isIndeterminate());
        });
    }

    @ParameterizedTest
    @ValueSource(strings = {"/cut.jpg", "/missing.jpg"})
    void anIncompleteImageIsNotShown(String path) throws Exception {
        var tab = open(path);
        assertNull(load(tab));
        assertInstanceOf(IOException.class, ((StegnoAnalyzer) field(tab, "analyst")).exceptionNow());
    }

    @ParameterizedTest
    @CsvSource({"/nosize.jpg, false", "/nosize-cut.jpg, true"})
    void anImageThatIsNotCompleteHasAWarning(String path, boolean warning) throws Exception {
        var tab = open(path);
        assertNotNull(load(tab));
        var text = ((Footer) field(tab, "pFooter")).getStatusBarPojo().getValue();
        assertEquals(warning, text.startsWith("Warning: the image is damaged or not complete"), text);
    }

    @Test
    void aFileThatIsNotCompleteHasAWarning(@TempDir Path folder) throws Exception {
        for (int size : new int[]{file.length, file.length / 2}) {
            var path = Files.write(folder.resolve(size + ".jpg"), Arrays.copyOf(file, size));
            var tab = new InvestigationTab[1];
            SwingUtilities.invokeAndWait(() -> tab[0] = new InvestigationTab(path));
            assertNotNull(load(tab[0]));
            var text = ((Footer) field(tab[0], "pFooter")).getStatusBarPojo().getValue();
            assertEquals(size < file.length, text.startsWith("Warning"), text);
        }
    }

    @Test
    void eachBoxHasItsOwnConnection() throws Exception {
        var model = new InvestigationModel();
        var oldBox = new JTextArea();
        var newBox = new JTextArea();
        var secondBox = new JTextArea();
        model.linkMetadataComponent(new JTextArea());
        model.linkFirstFileText(oldBox);
        model.linkFirstFileText(newBox);
        model.linkSecondFileText(secondBox);
        model.linkMetadataComponent(new JTextArea());
        model.getSingleByteTextPojo().setValue("one");
        model.getWideTextPojo().setValue("two");
        waitForText(newBox, "one");
        waitForText(secondBox, "two");
        assertEquals("", oldBox.getText());
    }
}
