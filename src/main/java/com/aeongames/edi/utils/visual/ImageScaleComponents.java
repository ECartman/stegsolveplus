/* 
 *  Copyright © 2024,2027 Eduardo Vindas Cordoba.
 *  
 *  This Source Code Form is subject to the terms of the Mozilla Public
 *  License, v. 2.0. If a copy of the MPL was not distributed with this
 *  file, You can obtain one at https://mozilla.org/MPL/2.0/.
 * 
 */
package com.aeongames.edi.utils.visual;

/**
 *
 * @author Eduardo Vindas
 */
public enum ImageScaleComponents {
        /**
         * The image is scaled only to a smaller size. Use it to show an image
         * up to its original size.
         */
        SCALE_SMALL_ONLY,
        /**
         * The image is scaled to the size of the panel, but its aspect ratio is
         * kept. It is also centered.
         */
        SCALE_ALWAYS,
        /**
         * The image is scaled to use ALL the space of the panel. Its aspect
         * ratio is not kept, so this is usually not a good idea.
         */
        SCALE_USE_ALL_SPACE,
        /**
         * The image is NOT scaled. It is used as a texture to paint the
         * background of the panel (repeated as many times as needed).
         */
        NO_SCALABLE_TEXTURE
    };
