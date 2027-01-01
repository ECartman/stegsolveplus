/* 
 * Copyright © 2024 Eduardo Vindas.
 * 
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package com.aeongames.stegsolveplus.ui.tabcomponents;

import com.aeongames.edi.utils.visual.panels.JAeonTabPane;
import java.awt.Component;
import java.util.Objects;
import javax.swing.Icon;

/**
 * A tabbed pane that supports the TabClose component, a background image, and
 * drag and drop.
 *
 * @author Eduardo Vindas
 * @see JAeonTabPane
 */
public class JStegnoTabbedPane extends JAeonTabPane {
    public static final String TAB_REMOVED_EVT="JAeonTabPane.TabRemoved";
    
    /**
     * {@inheritDoc}
     */
    @Override
    public void insertTab(String title, Icon icon, Component component, String tip, int index) {
        Objects.requireNonNull(component, "The tab to add is null");
        title = Objects.requireNonNullElse(title, component.getName());
        tip = Objects.requireNonNullElse(tip, title);
        //Add the panel of the tab.
        super.insertTab(title, icon, component, tip, index);
        //Create and add the tab component of the panel.
        var closeComponent = new TabClose(this);
        setTabComponentAt(index, closeComponent);
        //Update the information of the component.
        closeComponent.update(index);
        updateTabTitles(index);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void removeTabAt(int index) {
        var component = getComponentAt(index);
        if (component instanceof Tab tab) {
            tab.setTabID(-1);
        }
        super.removeTabAt(index);
        updateTabTitles(index);        
        firePropertyChange(TAB_REMOVED_EVT, getTabCount()+1,getTabCount());
    }

    /**
     * Updates the number and the title of the tabs, because they change when a
     * tab is added or removed.
     *
     * @param dirtyIndex the first tab to update.
     */
    private void updateTabTitles(int dirtyIndex) {
        for (int x = dirtyIndex; x < getTabCount(); x++) {
            var component = getComponentAt(x);
            if (component instanceof Tab tab) {
                tab.setTabID(x);
                var newTitle =tab.getTitle();
                setTitleAt(x,newTitle );
                setToolTipTextAt(x,newTitle);
            } else if (component != null) {
                var oldTitle = component.getName();
                oldTitle = Objects.requireNonNullElse(oldTitle, getTitleAt(x));
                int index = oldTitle.indexOf(".");
                if (index > -1) {
                    oldTitle = oldTitle.substring(index);
                }
                oldTitle = String.format("%d.%s", (x + 1), oldTitle);
                setTitleAt(x, oldTitle);
                setToolTipTextAt(x,oldTitle);
            }
            if (getTabComponentAt(x) instanceof TabClose tabClose) {
                tabClose.update();
            }
        }
    }
}
