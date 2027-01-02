/*
 *
 * Copyright © 2027 Eduardo Vindas.
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 */
package com.aeongames.stegsolveplus.StegnoTools;

import java.util.Objects;
import javax.imageio.stream.ImageInputStreamImpl;

/**
 * Reads an image from an array, without a copy. The streams that Java creates
 * use a temporary file, and that is very slow for a WebP that is not complete.
 * <p>
 * It does not tell its length, because the TIFF reader would refuse an image
 * that is not complete, and we want to show the part that can be read.
 *
 * @author Eduardo Vindas
 */
final class ArrayImageInputStream extends ImageInputStreamImpl {

    private final byte[] data;

    ArrayImageInputStream(byte[] data) {
        this.data = Objects.requireNonNull(data);
    }

    @Override
    public int read() {
        bitOffset = 0;
        return streamPos < data.length ? data[(int) streamPos++] & 0xFF : -1;
    }

    @Override
    public int read(byte[] target, int offset, int length) {
        Objects.checkFromIndexSize(offset, length, target.length);
        bitOffset = 0;
        if (length == 0) {
            return 0;
        }
        if (streamPos >= data.length) {
            return -1;
        }
        int count = (int) Math.min(length, data.length - streamPos);
        System.arraycopy(data, (int) streamPos, target, offset, count);
        streamPos += count;
        return count;
    }
}
