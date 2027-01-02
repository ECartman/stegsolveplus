/*
 * 
 * Copyright © 2008-2010,2014,2024,2027 Eduardo Vindas.
 * 
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package com.aeongames.edi.utils.visual.tabs;

import java.awt.Color;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.swing.Icon;
import javax.swing.JTabbedPane;

/**
 * The header of a {@link Tab}. Before it closes the tab, it asks it with {@link
 * Tab#close(boolean)}.
 *
 * @author Eduardo Vindas C
 */
public class TabHeader extends ClosableTabHeader {

    // <editor-fold defaultstate="collapsed" desc="Constructors"> 
    /**
     * Creates new form TabHeader. It requires a JTabbedPane as a parameter.
     *
     * @param pane the pane that has the tab
     */
    public TabHeader(JTabbedPane pane) {
        super(pane);
    }

    public TabHeader(JTabbedPane pane, Color closeColor) {
        super(pane, closeColor);
    }

    public TabHeader(JTabbedPane pane, Icon icon) {
        super(pane, icon);
    }

    public TabHeader(JTabbedPane pane, Color closeColor, Icon icon) {
        super(pane, closeColor, icon);
    }
    // </editor-fold> 

    @Override
    protected boolean close(int tabIndex) {
        if (mainPane.getTabComponentAt(tabIndex) != this) {
            return false;
        }

        boolean remove;
        if (mainPane.getComponentAt(tabIndex) instanceof Tab tab) {
            try {
                remove = tab.close(false);
            } catch (Exception e) {
                //Something failed. This is not an appropriate approach. Try to find a better way to log the
                //issue.
                Logger.getLogger(TabHeader.class.getName()).log(Level.SEVERE, null, e);
                remove = true;
            }
        } else {
            //No further cleanup is needed.
            remove = true;
        }
        if (remove) {
            mainPane.removeTabAt(tabIndex);
        }
        return remove;
    }
}
