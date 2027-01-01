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
import java.util.Set;

/**
 * What was found in the data of a drag and drop, or of the clipboard. It is
 * always one of these types, so a {@code switch} can check all of them.
 */
public sealed interface SearchResult {

    /**
     * A limit of the search. The limits keep the search fast, and they do not
     * let a large text open too many tabs.
     */
    enum Limit {
        /**
         * The text is too long. Only its first part was searched.
         */
        TEXT,
        /**
         * The text has too many paths. Only the first ones were checked on the
         * disk.
         */
        PATHS,
        /**
         * There are too many links. Only the first ones are in the result.
         */
        LINKS
    }

    /**
     * The files to open.
     *
     * @param files the files, at least one.
     * @param reachedLimits the limits that left something out, so there may be
     * more files. Empty if everything was searched. It does not mean that a
     * file is damaged or not complete.
     */
    record Files(List<Path> files, Set<Limit> reachedLimits) implements SearchResult {

        /**
         * Copies the values, so the result cannot change later.
         */
        public Files {
            files = List.copyOf(files);
            reachedLimits = Set.copyOf(reachedLimits);
        }
    }

    /**
     * The links to open.
     *
     * @param links the links, at least one. Each one is there only once.
     * @param askFirst true if the user must accept before the links are opened,
     * because there are many, or because they may not be images.
     * @param reachedLimits the limits that left something out, so there may be
     * more links. Empty if everything was searched. It does not mean that a
     * download is not complete.
     */
    record Links(List<URL> links, boolean askFirst, Set<Limit> reachedLimits) implements SearchResult {

        /**
         * Copies the values, so the result cannot change later.
         */
        public Links {
            links = List.copyOf(links);
            reachedLimits = Set.copyOf(reachedLimits);
        }
    }

    /**
     * An image that was written as Base64. It has no limit: the text is always
     * read completely.
     *
     * @param data the bytes of the image file. Its format is not checked yet.
     */
    record ImageFile(byte[] data) implements SearchResult {

    }

    /**
     * A copied image. It has only pixels: there is no metadata and no text.
     *
     * @param image the image.
     */
    record Pixels(BufferedImage image) implements SearchResult {

    }

    /**
     * There is nothing to open, or the search failed.
     *
     * @param reason the message for the user.
     * @param reachedLimits the limits that left something out, so the part that
     * was not searched may have images. Empty if everything was searched.
     */
    record Nothing(String reason, Set<Limit> reachedLimits) implements SearchResult {

        /**
         * Copies the values, so the result cannot change later.
         */
        public Nothing {
            reachedLimits = Set.copyOf(reachedLimits);
        }
    }
}
