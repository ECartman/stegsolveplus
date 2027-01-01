/*
 *
 * Copyright © 2027 Eduardo Vindas.
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 */
package com.aeongames.stegsolveplus.ui.datatransfer;

import com.aeongames.edi.utils.datatransfer.DataTransferException;
import java.awt.datatransfer.Clipboard;
import java.awt.datatransfer.StringSelection;
import java.awt.datatransfer.Transferable;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Checks the thread of each step, and that only one search works at the same
 * time.
 */
@Timeout(30)
class SearchThreadTest {

    private final LinkedBlockingQueue<SearchResult> results = new LinkedBlockingQueue<>();
    private final List<Thread> searchThreads = new CopyOnWriteArrayList<>();
    private final AtomicInteger started = new AtomicInteger();
    private final AtomicInteger working = new AtomicInteger();
    private final AtomicInteger mostWorking = new AtomicInteger();
    private final CountDownLatch canContinue = new CountDownLatch(1);
    private RuntimeException error;

    private final ImageTransferProcessor processor = new ImageTransferProcessor(new ImageInputListener() {
        @Override
        public void onSearchStarted() {
            started.incrementAndGet();
        }

        @Override
        public void onResult(SearchResult result) {
            results.add(result);
        }
    }) {
        @Override
        SearchResult search(TransferContent content) {
            searchThreads.add(Thread.currentThread());
            mostWorking.accumulateAndGet(working.incrementAndGet(), Math::max);
            try {
                if (error != null) {
                    throw error;
                }
                if (content.needsSearch()) {
                    assertTrue(canContinue.await(20, TimeUnit.SECONDS));
                }
                return super.search(content);
            } catch (InterruptedException ex) {
                throw new IllegalStateException(ex);
            } finally {
                working.decrementAndGet();
            }
        }
    };

    /**
     * Does the same as a drop: it is called in the thread of the window.
     */
    private boolean drop(Transferable content) throws Exception {
        var handled = new boolean[1];
        SwingUtilities.invokeAndWait(() -> {
            try {
                handled[0] = processor.handleFlavor(null, () -> false, content);
            } catch (DataTransferException ex) {
                throw new IllegalStateException(ex);
            }
        });
        return handled[0];
    }

    private SearchResult next() throws InterruptedException {
        var result = results.poll(20, TimeUnit.SECONDS);
        assertNotNull(result);
        return result;
    }

    private static Thread windowThread() throws Exception {
        var thread = new Thread[1];
        SwingUtilities.invokeAndWait(() -> thread[0] = Thread.currentThread());
        return thread[0];
    }

    @Test
    void theWindowDoesNotWaitForTheSearchOfADrop() throws Exception {
        assertTrue(drop(new StringSelection("https://a.com/x.png")));
        //The drop ended, and the search still waits.
        assertTrue(results.isEmpty());
        canContinue.countDown();
        assertInstanceOf(SearchResult.Links.class, next());
        assertNotSame(windowThread(), searchThreads.getFirst());
        assertEquals(1, started.get());
    }

    @Test
    void aTextWithoutSignsDoesNotNeedAnotherThread() throws Exception {
        assertFalse(drop(new StringSelection("hello")));
        assertInstanceOf(SearchResult.Nothing.class, results.poll());
        assertEquals(List.of(windowThread()), searchThreads);
        assertEquals(1, started.get());
    }

    @Test
    void theClipboardUsesOnlyOneThread() throws Exception {
        canContinue.countDown();
        var clipboard = new Clipboard("test");
        clipboard.setContents(new StringSelection("https://a.com/x.png"), null);
        new ClipboardReader(clipboard, processor).open();
        assertInstanceOf(SearchResult.Links.class, results.poll());
        assertEquals(List.of(Thread.currentThread()), searchThreads);
        assertEquals(1, started.get());
    }

    @Test
    void aDropWaitsForTheSearchOfTheClipboard() throws Exception {
        var clipboard = new Clipboard("test");
        clipboard.setContents(new StringSelection("https://a.com/first.png"), null);
        var reader = new Thread(() -> new ClipboardReader(clipboard, processor).open());
        reader.start();
        while (searchThreads.isEmpty()) {
            Thread.sleep(5);
        }
        assertTrue(drop(new StringSelection("https://a.com/second.png")));
        //Time for a wrong second search to start.
        Thread.sleep(200);
        assertEquals(1, searchThreads.size());
        canContinue.countDown();
        assertEquals("https://a.com/first.png", ((SearchResult.Links) next()).links().getFirst().toString());
        assertEquals("https://a.com/second.png", ((SearchResult.Links) next()).links().getFirst().toString());
        assertEquals(1, mostWorking.get());
        assertEquals(2, started.get());
    }

    @Test
    void anErrorIsAlsoAResult() throws Exception {
        error = new IllegalArgumentException("only a test");
        drop(new StringSelection("https://a.com/x.png"));
        assertInstanceOf(SearchResult.Nothing.class, next());
        drop(new StringSelection("hello"));
        assertInstanceOf(SearchResult.Nothing.class, next());
        error = null;
        canContinue.countDown();
        drop(new StringSelection("https://a.com/x.png"));
        assertInstanceOf(SearchResult.Links.class, next());
    }
}
