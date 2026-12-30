/*
 *
 * Copyright © 2008-2011,2024 Eduardo Vindas.
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package com.aeongames.edi.utils.visual;

import java.util.ArrayList;
import javax.swing.tree.DefaultTreeSelectionModel;
import javax.swing.tree.TreeNode;
import javax.swing.tree.TreePath;

/**
 * this class is created in order to avoid the user to select non leaf nodes on
 * the tree of solution so the category is no added to the resolution
 *
 * @author Eduardo Vindas.
 */
public class RestrictedTreeSelectionModel extends DefaultTreeSelectionModel {

    public RestrictedTreeSelectionModel() {
        super();
    }

    @Override
    public void setSelectionPaths(TreePath[] pPaths) {
        ArrayList<TreePath> temp = new ArrayList<>();
        for (int i = 0, n = pPaths != null ? pPaths.length : 0; i < n;
                i++) {
            Object lastPathComponent = pPaths[i].getLastPathComponent();
            if (lastPathComponent instanceof TreeNode treeNode) {
                if (treeNode.isLeaf()) {
                    temp.add(pPaths[i]);
                }
            }
        }
        if (!temp.isEmpty()) {
            super.setSelectionPaths(temp.toArray(TreePath[]::new));
        }
    }

    @Override
    public void addSelectionPath(TreePath path) {
        var component = path.getLastPathComponent();
        if (component instanceof TreeNode treeNode) {
            if (treeNode.isLeaf()) {
                super.addSelectionPath(path);
            }
        }
    }
}
