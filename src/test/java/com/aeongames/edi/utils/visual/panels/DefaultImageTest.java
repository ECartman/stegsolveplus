/*
 *
 * Copyright © 2026 Eduardo Vindas.
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 */
package com.aeongames.edi.utils.visual.panels;

import java.lang.ref.WeakReference;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class DefaultImageTest {

    @Test
    void theDefaultImageIsLoadedAgainAfterJavaRemovesIt() throws Exception {
        assertNotNull(ImagePanel.LoadDefault());
        var field = ImagePanel.class.getDeclaredField("DefaultImageLoaded");
        field.setAccessible(true);
        ((WeakReference<?>) field.get(null)).clear();
        assertNotNull(ImagePanel.LoadDefault());
        ((WeakReference<?>) field.get(null)).clear();
        assertDoesNotThrow(() -> new JImageTabPane());
        assertDoesNotThrow(() -> new ImagePanel());
    }
}
