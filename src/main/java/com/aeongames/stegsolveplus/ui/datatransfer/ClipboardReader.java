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

import com.aeongames.edi.utils.datatransfer.DataTransferException;
import com.aeongames.edi.utils.datatransfer.FlavorHandler;
import java.awt.datatransfer.Clipboard;
import java.awt.datatransfer.Transferable;

/**
 * opens what is in the clipboard, one time. it accepts the same things as drag
 * and drop.
 */
public final class ClipboardReader {

    private static final int ATTEMPTS = 10;
    private static final int WAIT_MILLIS = 50;
    private final Clipboard clipboard;
    private final FlavorHandler handler;

    public ClipboardReader(Clipboard clipboard, ImageTransferProcessor processor) {
        this.clipboard = clipboard;
        handler = new FlavorHandler(null, processor, ImageTransferProcessor.SUPPORTED_FLAVORS);
    }

    /**
     * it can wait for the program that owns the clipboard. so do not call it in
     * the thread of the window.
     *
     * @return false if there is nothing that we can open.
     * @throws IllegalStateException if another program does not release the
     * clipboard.
     */
    public boolean open() throws DataTransferException, InterruptedException {
        return handler.handleFlavor(read());
    }

    private Transferable read() throws InterruptedException {
        for (int attempt = 1;; attempt++) {
            try {
                return clipboard.getContents(null);
            } catch (IllegalStateException busy) {
                //only one program can use the clipboard at the same time
                if (attempt == ATTEMPTS) {
                    throw busy;
                }
                Thread.sleep(WAIT_MILLIS);
            }
        }
    }
}
