/* 
 *  Copyright © 2025-2026 Eduardo Vindas Cordoba.
 *  
 *  This Source Code Form is subject to the terms of the Mozilla Public
 *  License, v. 2.0. If a copy of the MPL was not distributed with this
 *  file, You can obtain one at https://mozilla.org/MPL/2.0/.
 * 
 */
package com.aeongames.stegsolveplus.StegnoTools;

/**
 *
 * @author Eduardo Vindas
 */
public class ImageColorUtilities {

    /**
     * The maximum value of a single color channel: 0xFF or 255, the maximum
     * value of an unsigned byte.
     */
    static final int MAXUBYTE = 0xFF;
    /**
     * A mask to get the RGB value (without the ALPHA channel) from an integer.
     */
    static final int RGBMASK = 0x00FFFFFF;

    /**
     * The channels and their positions.
     */
    public static final int ALPHA = 0, RED = 1, GREEN = 2, BLUE = 3;
}
