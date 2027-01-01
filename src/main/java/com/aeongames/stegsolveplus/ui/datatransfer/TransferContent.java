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

import java.awt.image.BufferedImage;
import java.net.URL;
import java.nio.file.Path;
import java.util.List;

/**
 * Everything that we read from a drop or from the clipboard. It is a copy, so
 * the search does not need the other program. It does not change after it is
 * created, so another thread can use it.
 *
 * @param files the files. If there are any, the rest is not read.
 * @param link the link object, or null.
 * @param linkList a list with one link for each line, or null.
 * @param text the text, or null.
 * @param pixels the copied image, or null. It is also null if it is not needed
 * because there is something better.
 */
record TransferContent(List<Path> files, URL link, LimitedText linkList, LimitedText text, BufferedImage pixels) {

    /**
     * Tells if the search can be slow, so it must not run in the thread of the
     * window (EDT).
     *
     * @return false if there is no text to search.
     */
    boolean needsSearch() {
        return files.isEmpty() && (linkList != null && linkList.hasSigns() || text != null && text.hasSigns());
    }
}
