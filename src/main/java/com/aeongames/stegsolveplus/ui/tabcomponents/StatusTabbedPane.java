/* 
 * Copyright © 2024 Eduardo Vindas.
 * 
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package com.aeongames.stegsolveplus.ui.tabcomponents;

import com.aeongames.edi.utils.visual.tabs.TabHeader;
import com.aeongames.edi.utils.visual.tabs.Tab;
import com.aeongames.edi.utils.visual.tabs.TabStatus;
import com.aeongames.edi.utils.visual.tabs.JAeonTabPane;
import java.awt.Component;
import java.beans.PropertyChangeListener;
import java.util.Objects;
import java.util.stream.IntStream;
import javax.swing.Icon;
import javax.swing.Timer;

/**
 * A tabbed pane that supports the TabHeader component, a background image, and
 * drag and drop.
 *
 * @author Eduardo Vindas
 * @see JAeonTabPane
 */
public class StatusTabbedPane extends JAeonTabPane {
    public static final String TAB_REMOVED_EVT="JAeonTabPane.TabRemoved";

    /**
     * Shows the new status of a tab in its title.
     */
    private final PropertyChangeListener statusListener = evt -> updateTabTitles(indexOfComponent((Component) evt.getSource()));

    /**
     * Paints the signs that move. It runs only while a tab is working.
     */
    private final Timer signTimer = new Timer(50, evt -> repaintWorkingSigns());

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
        if (component instanceof Tab tab) {
            tab.addPropertyChangeListener(Tab.STATUS_PROPERTY, statusListener);
        }
        //Create and add the tab component of the panel.
        var closeComponent = new TabHeader(this);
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
            tab.removePropertyChangeListener(Tab.STATUS_PROPERTY, statusListener);
        }
        super.removeTabAt(index);
        updateTabTitles(index);        
        firePropertyChange(TAB_REMOVED_EVT, getTabCount()+1,getTabCount());
    }

    /**
     * Updates the number, the title and the sign of the tabs, because the
     * numbers change when a tab is added or removed.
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
                var status = tab.getStatus();
                setIconAt(x, status);
                setToolTipTextAt(x, status == null ? newTitle : String.format("%s (%s)", newTitle, status.getDescription()));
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
            if (getTabComponentAt(x) instanceof TabHeader tabClose) {
                tabClose.update();
            }
        }
        if (IntStream.range(0, getTabCount()).anyMatch(this::isWorking)) {
            signTimer.start();
        } else {
            signTimer.stop();
        }
    }

    private boolean isWorking(int index) {
        return getComponentAt(index) instanceof Tab tab && tab.getStatus() == TabStatus.WORKING;
    }

    private void repaintWorkingSigns() {
        IntStream.range(0, getTabCount()).filter(this::isWorking).forEach(index -> getTabComponentAt(index).repaint());
    }
}
