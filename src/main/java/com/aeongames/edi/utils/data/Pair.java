/* 
 *  Copyright © 2024 Eduardo Vindas Cordoba.
 *  
 *  This Source Code Form is subject to the terms of the Mozilla Public
 *  License, v. 2.0. If a copy of the MPL was not distributed with this
 *  file, You can obtain one at https://mozilla.org/MPL/2.0/.
 * 
 */
package com.aeongames.edi.utils.data;
import java.util.Objects;

/**
 * A class that holds a pair of values. It is not intended to be used as an
 * index, just as a pair of values.
 *
 * @author Eduardo V
 */
public class Pair<L,R> {

    private final L left;
    private final R right;

    public Pair(L left, R right) {
        this.left = left;
        this.right = right;
    }

    public L getLeft() {
        return left;
    }

    public R getRight() {
        return right;
    }

    @Override
    public int hashCode() {
        return left.hashCode() ^ right.hashCode();
    }

    @Override
    public boolean equals(Object o) {
        if(o == null) return false;
        if(o instanceof Pair p){
            return Objects.equals(left, p.getLeft())
                && Objects.equals(right, p.getRight());
        }
        return false;
    }

}
