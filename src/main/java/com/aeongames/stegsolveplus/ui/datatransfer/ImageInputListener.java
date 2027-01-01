/* 
 *  Copyright © 2025,2026 Eduardo Vindas Cordoba.
 *  
 *  This Source Code Form is subject to the terms of the Mozilla Public
 *  License, v. 2.0. If a copy of the MPL was not distributed with this
 *  file, You can obtain one at https://mozilla.org/MPL/2.0/.
 * 
 */
package com.aeongames.stegsolveplus.ui.datatransfer;

import java.util.EventListener;

/**
 * Receives what was found in a drag and drop, or in the clipboard.
 *
 * @author Eduardo Vindas
 */
@FunctionalInterface
public interface ImageInputListener extends EventListener {

    /**
     * Called one time for each drop or clipboard that we start to read, even if
     * there is nothing to open or if the search failed. It can be called from
     * any thread, so a window must change to its own thread (EDT).
     *
     * @param result what was found.
     */
    void onResult(SearchResult result);

    /**
     * Called before the data is read. After it, there is always one call to
     * {@link #onResult(SearchResult)}. It can also be called from any thread.
     */
    default void onSearchStarted() {
    }
}
