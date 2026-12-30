/* 
 *  Copyright © 2024 Eduardo Vindas Cordoba.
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
         * variable to determine a policy where allow the image from a
         * ImagePanel to scale the image to a smaller size only used for when
         * you want to show a image up to its original size
         */
        SCALE_SMALL_ONLY,
        /**
         * variable to determine a policy where allow the image from a
         * ImagePanel to scale the image to the size required to show on the
         * panel but keep the aspect ratio of the image, also will be center
         */
        SCALE_ALWAYS,
        /**
         * will scale the image to use ALL the space of the panel will not try
         * to keep the ratio will not keep the aspect will fill the hold panel
         * space. this thought is not a good idea.
         */
        SCALE_USE_ALL_SPACE,
        /**
         * will Not Scale the image, but will instead use the image as A texture
         * to be used to Paint the background of the Panel. (repeated as much as
         * needed)
         */
        NO_SCALABLE_TEXTURE
    };
