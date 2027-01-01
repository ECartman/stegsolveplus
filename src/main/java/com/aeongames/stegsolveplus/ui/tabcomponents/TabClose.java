/*
 * 
 * Copyright © 2008-2010,2014,2024 Eduardo Vindas.
 * 
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package com.aeongames.stegsolveplus.ui.tabcomponents;

import com.aeongames.edi.utils.visual.TabCloseComp;
import java.awt.Color;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.swing.Icon;
import javax.swing.JTabbedPane;

/**
 * A class that extends TabCloseComp, to close the tabs that extend Tab.
 *
 * @author Eduardo Vindas C
 */
public class TabClose extends TabCloseComp {

    // <editor-fold defaultstate="collapsed" desc="Constructors"> 
    /**
     * Creates new form TabClose. It requires a JTabbedPane as a parameter.
     *
     * @param pane the pane that has the tab
     */
    public TabClose(JTabbedPane pane) {
        super(pane);
    }

    public TabClose(JTabbedPane pane, Color closeColor) {
        super(pane, closeColor);
    }

    public TabClose(JTabbedPane pane, Icon icon) {
        super(pane, icon);
    }

    public TabClose(JTabbedPane pane, Color closeColor, Icon icon) {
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
                Logger.getLogger(TabClose.class.getName()).log(Level.SEVERE, null, e);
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
