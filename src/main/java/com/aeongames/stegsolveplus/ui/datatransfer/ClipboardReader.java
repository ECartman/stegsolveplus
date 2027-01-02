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

import com.aeongames.edi.utils.error.LoggingHelper;
import java.awt.datatransfer.Clipboard;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.Transferable;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.logging.Level;

/**
 * Opens what is in the clipboard, one time. It accepts the same things as drag
 * and drop.
 */
public final class ClipboardReader {

    private static final int ATTEMPTS = 10;
    private static final int WAIT_MILLIS = 50;
    private static final List<DataFlavor> SUPPORTED = List.of(ImageTransferProcessor.SUPPORTED_FLAVORS);
    private final Clipboard clipboard;
    private final ImageTransferProcessor processor;

    /**
     * Creates a reader. It does not read anything yet.
     *
     * @param clipboard the clipboard to read.
     * @param processor searches the data, and sends the result to its listener.
     */
    public ClipboardReader(Clipboard clipboard, ImageTransferProcessor processor) {
        this.clipboard = clipboard;
        this.processor = processor;
    }

    /**
     * Reads the clipboard and searches it, all in the thread that calls it. It
     * can wait for the program that owns the clipboard, so do not call it in
     * the thread of the window (EDT). The listener of the processor always
     * receives the result, even if the clipboard cannot be read.
     */
    public void open() {
        processor.startSearch();
        TransferContent content = null;
        SearchResult failure = null;
        try {
            var data = read();
            if (data == null) {
                failure = new SearchResult.Nothing("There is no image, file or link in the clipboard.", Set.of());
            } else {
                content = processor.read(data);
            }
        } catch (InterruptedException | RuntimeException | Error ex) {
            if (ex instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            LoggingHelper.getLogger(ImageTransferProcessor.LOGGERNAME).log(Level.SEVERE, "Unable to read the clipboard", ex);
            failure = new SearchResult.Nothing("The clipboard cannot be read. Another program may be using it, so please try again.", Set.of());
        }
        if (content == null) {
            processor.publish(failure);
        } else {
            processor.searchAndPublish(content);
        }
    }

    /**
     * Java copies all the data of the clipboard, and it can be large. So this
     * asks for the types first.
     *
     * @return the data, or null if it has no type that we can use.
     */
    private Transferable read() throws InterruptedException {
        for (int attempt = 1;; attempt++) {
            try {
                boolean isSupported = Arrays.stream(clipboard.getAvailableDataFlavors()).anyMatch(SUPPORTED::contains);
                return isSupported ? clipboard.getContents(null) : null;
            } catch (IllegalStateException busy) {
                //Only one program can use the clipboard at the same time.
                if (attempt == ATTEMPTS) {
                    throw busy;
                }
                Thread.sleep(WAIT_MILLIS);
            }
        }
    }
}
