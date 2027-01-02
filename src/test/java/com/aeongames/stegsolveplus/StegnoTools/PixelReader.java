/*
 *
 * Copyright © 2027 Eduardo Vindas.
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package com.aeongames.stegsolveplus.StegnoTools;

/**
 * Reads single colors for the tests, with the same function that the program
 * uses for a complete row.
 */
final class PixelReader {

    private PixelReader() {
    }

    /**
     * @param position the position of the pixel, from the first pixel to the last
     * one of the image.
     * @return the color, from 0 to 255.
     */
    static int getColor(WrappedImage image, int channel, int position) {
        var row = new int[image.getDimensions().width];
        image.readRow(position / row.length, row, false);
        return row[position % row.length] >>> 8 * (ImageColorUtilities.BLUE - channel) & 0xFF;
    }
}
