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

import com.aeongames.edi.utils.data.Pair;
import com.aeongames.stegsolveplus.StegnoTools.StegnoAnalyzer;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import javax.imageio.ImageIO;
import javax.swing.SwingUtilities;
import javax.swing.text.JTextComponent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

/**
 * A tab must never stay busy after its work ends, even if there was an error.
 */
class BusyTabTest {

    @TempDir
    private Path folder;
    private Path good;

    @BeforeEach
    void createImage() throws Exception {
        good = folder.resolve("good.png");
        assertTrue(ImageIO.write(new BufferedImage(40, 40, BufferedImage.TYPE_3BYTE_BGR), "png", good.toFile()));
    }

    private static InvestigationTab open(Path file) throws Exception {
        var tab = new InvestigationTab[1];
        SwingUtilities.invokeAndWait(() -> tab[0] = new InvestigationTab(file));
        return tab[0];
    }

    private static Object field(Object owner, String name) throws Exception {
        var field = owner.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.get(owner);
    }

    @SuppressWarnings("unchecked")
    private static void load(InvestigationTab tab) throws Exception {
        var method = InvestigationTab.class.getDeclaredMethod("getImageLoadCallback");
        method.setAccessible(true);
        var callback = (Consumer<BufferedImage>) method.invoke(tab);
        var loaded = new CountDownLatch(1);
        ((StegnoAnalyzer) field(tab, "analyst")).loadImageData(image -> {
            callback.accept(image);
            loaded.countDown();
        });
        assertTrue(loaded.await(20, TimeUnit.SECONDS));
    }

    private static String footer(InvestigationTab tab) throws Exception {
        return ((Footer) field(tab, "pFooter")).getStatusBarPojo().getValue();
    }

    private static void waitUntilReady(InvestigationTab tab) throws Exception {
        long limit = System.currentTimeMillis() + 10_000;
        while (tab.isBusy() && System.currentTimeMillis() < limit) {
            Thread.sleep(20);
        }
        SwingUtilities.invokeAndWait(() -> assertFalse(tab.isBusy(), "the tab is still busy"));
    }

    private static void checkNothingStarts(InvestigationTab tab, String message) throws Exception {
        SwingUtilities.invokeAndWait(tab::startAnalysis);
        assertFalse(tab.isBusy());
        assertTrue(footer(tab).startsWith(message), footer(tab));
    }

    @Test
    void nothingStartsBeforeTheImageIsLoadedAndThenItWorks() throws Exception {
        var tab = open(good);
        checkNothingStarts(tab, "The image is not loaded yet");
        load(tab);
        SwingUtilities.invokeAndWait(tab::startAnalysis);
        waitUntilReady(tab);
        assertTrue(footer(tab).startsWith("The analysis finished: "), footer(tab));
        var text = ((JTextComponent) field(tab, "txtFileText01")).getText();
        assertTrue(text.contains("IHDR"), text);
        SwingUtilities.invokeAndWait(() -> {
            tab.startAnalysis();
            assertFalse(tab.isBusy(), "everything is ready, so nothing is repeated");
        });
    }

    @Test
    void theTabIsBusyUntilTheViewsAndTheTextEnd() throws Exception {
        var tab = open(good);
        load(tab);
        var changes = new CopyOnWriteArrayList<Object>();
        tab.addBusyListener(event -> changes.add(event.getNewValue()));
        SwingUtilities.invokeAndWait(() -> {
            tab.startAnalysis();
            tab.startAnalysis();
        });
        waitUntilReady(tab);
        assertEquals(List.of(true, false), changes);
        assertTrue(((StegnoAnalyzer) field(tab, "analyst")).isDone());
        assertEquals(1, ((JTextComponent) field(tab, "txtFileText01")).getText().split("IHDR", -1).length - 1);
    }

    @ParameterizedTest
    @ValueSource(strings = {"good.png", "text.png", "missing.png"})
    void theTabIsBusyOnlyWhileItLoads(String name) throws Exception {
        Files.writeString(folder.resolve("text.png"), "only text");
        var tab = open(folder.resolve(name));
        var changes = new CopyOnWriteArrayList<Object>();
        tab.addBusyListener(event -> changes.add(event.getNewValue()));
        SwingUtilities.invokeAndWait(() -> {
            tab.startLoad();
            assertTrue(tab.isBusy());
        });
        waitUntilReady(tab);
        assertEquals(List.of(true, false), changes);
        SwingUtilities.invokeAndWait(tab::startLoad);
        assertFalse(tab.isBusy(), "it must not load again");
    }

    @Test
    void closingATabThatLoadsMakesItReady() throws Exception {
        var tab = open(good);
        SwingUtilities.invokeAndWait(() -> {
            tab.startLoad();
            tab.close(true);
        });
        waitUntilReady(tab);
    }

    @Test
    void closingATabDoesNotStopTheOthers() throws Exception {
        var errors = new CopyOnWriteArrayList<Throwable>();
        SwingUtilities.invokeAndWait(() -> Thread.currentThread().setUncaughtExceptionHandler((thread, error) -> errors.add(error)));
        for (int i = 0; i < 5; i++) {
            var closed = open(good);
            var other = open(good);
            SwingUtilities.invokeAndWait(() -> {
                closed.startLoad();
                other.startLoad();
                closed.close(true);
            });
            waitUntilReady(other);
        }
        assertEquals(List.of(), errors);
    }

    @Test
    void nothingStartsAfterALoadError() throws Exception {
        var tab = open(Files.writeString(folder.resolve("text.png"), "only text"));
        load(tab);
        checkNothingStarts(tab, "There is no image to analyze");
    }

    @Test
    void aMissingFileHasAClearMessage() throws Exception {
        var tab = open(folder.resolve("missing.png"));
        load(tab);
        var message = ((StegnoAnalyzer) field(tab, "analyst")).exceptionNow().getMessage();
        assertTrue(message.startsWith("The file does not exist: "), message);
        assertTrue(message.endsWith("missing.png"), message);
    }

    @Test
    void theTabIsReadyAfterAnErrorInTheAnalysis() throws Exception {
        var tab = open(good);
        load(tab);
        var cache = field(field(tab, "analyst"), "imageCache");
        var source = cache.getClass().getDeclaredField("originalImageHolder");
        source.setAccessible(true);
        source.set(cache, null); //The analysis needs it, so it fails.
        SwingUtilities.invokeAndWait(tab::startAnalysis);
        waitUntilReady(tab);
        assertTrue(footer(tab).startsWith("The analysis finished with errors"), footer(tab));
        assertNotNull(((StegnoAnalyzer) field(tab, "analyst")).exceptionNow());
        //Some views do not fail, and they can arrive after the error.
        var method = InvestigationTab.class.getDeclaredMethod("getCallback");
        method.setAccessible(true);
        @SuppressWarnings("unchecked")
        var callback = (Consumer<List<Pair<String, BufferedImage>>>) method.invoke(tab);
        SwingUtilities.invokeAndWait(() -> callback.accept(new ArrayList<>(List.of(
                new Pair<>("Original", new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB))))));
        assertTrue(footer(tab).startsWith("The analysis finished with errors"), footer(tab));
    }

    @Test
    void theTabIsReadyAfterAnErrorInTheTextSearch() throws Exception {
        var tab = open(good);
        load(tab);
        Files.delete(good);
        SwingUtilities.invokeAndWait(tab::startAnalysis);
        waitUntilReady(tab);
        assertTrue(footer(tab).startsWith("The views are ready, but the text of the file cannot be read."), footer(tab));
        assertTrue(footer(tab).contains("The file does not exist"), footer(tab));
    }
}
