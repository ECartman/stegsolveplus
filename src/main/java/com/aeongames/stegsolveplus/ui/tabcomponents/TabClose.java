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
 * TabClose.java a class that extend TabCloseComp that fits the needs for
 * closing tab that extend Tab.
 *
 * @author Eduardo Vindas C
 */
public class TabClose extends TabCloseComp {

    // <editor-fold defaultstate="collapsed" desc="Constructors"> 
    /**
     * Creates new form TabCloseComp this requires a JtabbedPane to be parsed by
     * a parameter.
     *
     * @param pane
     */
    public TabClose(JTabbedPane pane) {
        super(pane);
    }

    public TabClose(JTabbedPane pane, Color X_Color) {
        super(pane, X_Color);
    }

    public TabClose(JTabbedPane pane, Icon icon) {
        super(pane, icon);
    }

    public TabClose(JTabbedPane pane, Color X_Color, Icon icon) {
        super(pane, X_Color, icon);
    }
    // </editor-fold> 

    @Override
    protected boolean Close(int TabIndex) {
        if (mainpane.getTabComponentAt(TabIndex) != this) {
            return false;
        }

        boolean remove;
        if (mainpane.getComponentAt(TabIndex) instanceof Tab tab) {
            try {
                remove = tab.Close(false);
            } catch (Exception e) {
                //something failed this is a not apropiate aproach try chaning on a better way to log issues
                Logger.getLogger(TabClose.class.getName()).log(Level.SEVERE, null, e);
                remove = true;
            }
        } else {
            //we dont need to do further cleanup
            remove = true;
        }
        if (remove) {
            mainpane.removeTabAt(TabIndex);
        }
        return remove;
    }
}
