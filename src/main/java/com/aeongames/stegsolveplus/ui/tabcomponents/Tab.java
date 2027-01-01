/* 
 * Copyright © 2024 Eduardo Vindas.
 * 
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package com.aeongames.stegsolveplus.ui.tabcomponents;

import com.aeongames.edi.utils.visual.TabStatus;
import static org.pushingpixels.radiance.theming.api.RadianceThemingCortex.GlobalScope;

/**
 * This (abstract) class is a template to create tabs that are based on {@link
 * javax.swing.JPanel}. It helps to set and update the title on a {@link
 * javax.swing.JTabbedPane}, and to register and add the close component.
 *
 * @author Eduardo Vindas C
 */
public abstract class Tab extends javax.swing.JPanel {

    /**
     * The name of the property that changes with {@link #setStatus(TabStatus)}.
     */
    public static final String STATUS_PROPERTY = "Tab.Status";

    /**
     * The index of this tab. It is reported by the pane or set manually, and it
     * is only used to identify the tab in the title.
     */
    private int tabIndex;

    /**
     * The text that identifies a tab (panel). It can be composed at run time to
     * show other details, such as the index.
     */
    private String tabTitle;

    /**
     * Whether the title can be changed after the constructor sets it.
     */
    private boolean allowTitleChange = true;

    /**
     * Whether the title of the tab must also contain the ID of the tab.
     */
    private boolean concatIdOnTitle = true;

    /**
     * The status that the title shows, or null to show no sign.
     */
    private TabStatus status;

    /**
     * {@inheritDoc}
     *
     * @param title the title of this panel, which is used by {@link
     * javax.swing.JPanel#getName()}
     */
    protected Tab(String title) {
        tabTitle = title;
        super.setName(title);
    }

    /**
     * {@inheritDoc}
     */
    protected Tab() {
    }

    /**
     * Sets the cursor of this component to the default one, {@code
     * java.awt.Cursor.DEFAULT_CURSOR}.
     */
    protected void clearCursor() {
        setCursor(new java.awt.Cursor(java.awt.Cursor.DEFAULT_CURSOR));
    }

    /**
     * Sets the cursor to busy.
     */
    protected void setCursorBusy() {
        setCursor(new java.awt.Cursor(java.awt.Cursor.WAIT_CURSOR));
    }

    /**
     * Returns the status of this tab.
     *
     * @return the status, or null if this tab has none.
     */
    public final TabStatus getStatus() {
        return status;
    }

    /**
     * Changes the status of this tab, and the pane updates its title. Call it in
     * the thread of the window (EDT).
     *
     * @param newStatus the new status, or null to show no sign.
     */
    protected final void setStatus(TabStatus newStatus) {
        var oldStatus = status;
        status = newStatus;
        firePropertyChange(STATUS_PROPERTY, oldStatus, newStatus);
    }

    /**
     * Blocks the inputs and sets the cursor to busy. This class has no inputs.
     * The child classes have the components, so it is up to them to define the
     * correct behavior. Remember to use {@link #setCursorBusy()} or {@link
     * #clearCursor()} as required.
     */
    protected abstract void setBusy();

    /**
     * Makes the inputs and the cursor available again. Remember to use {@link
     * #setCursorBusy()} or {@link #clearCursor()} as required.
     */
    protected abstract void setAvailable();

    /**
     * {@inheritDoc}
     * Returns the title or name of this tab.
     *
     * @return the name or title of this tab.
     */
    @Override
    public final String getName() {
        var temporaryTitle = tabTitle;
        if (temporaryTitle == null) {
            temporaryTitle = super.getName();
        }
        if (concatIdOnTitle && tabIndex>=0) {
            temporaryTitle = String.format("%d.%s", (tabIndex + 1), tabTitle);
        }
        return temporaryTitle;
    }

    /**
     * Returns the title or name of this tab.
     *
     * @return the title of the tab
     */
    public final String getTitle() {
        return getName();
    }

    /**
     * Tells if the title can be changed.
     *
     * @return true if the title can be changed, false otherwise
     */
    public boolean allowChange() {
        return allowTitleChange;
    }

    /**
     * Sets if the name of the tab can be changed.
     *
     * @param isAllowed true if the title can be changed.
     */
    protected final void setAllowChange(boolean isAllowed) {
        allowTitleChange = isAllowed;
    }

    /**
     * Adds the menu of the LAF, if it is possible. This menu does the typical
     * tasks of the clipboard: copy, paste, cut, delete, and select all.
     *
     * @param component the text component that gets the menu.
     */
    protected final void putPopMenu(javax.swing.text.JTextComponent component) {
        GlobalScope.setTextEditContextMenuPresence(true);
        // component.putClientProperty(RadianceSynapse.TEXT_EDIT_CONTEXT_MENU,true);
    }

    /**
     * If it is allowed, changes the title of the component: its internal title
     * and also the name of the component.
     *
     * @param newTitle the new title of the tab, which is also used as the name
     * of the component.
     * @return true if the value was changed, false if it is not allowed or if
     * the old and new titles are the same.
     */
    public boolean setTitle(String newTitle) {
        if (allowTitleChange && (tabTitle == null || !tabTitle.equals(newTitle)) ) {
            tabTitle = newTitle;
            super.setName(tabTitle);
            return true;
        } else {
            return false;
        }
    }

    /**
     * {@inheritDoc}
     * Sets the title or name of this tab.
     *
     * @param name the new name or title
     */
    @Override
    public void setName(String name) {
        if (allowTitleChange) {
            tabTitle = name;
            super.setName(tabTitle);
        }
    }

    /**
     * Sets the title of this tab. The title is also used by toString(), so use
     * this version with caution.
     *
     * @param newTitle the new title
     */
    protected void setInternalTitle(String newTitle) {
        tabTitle = newTitle;
        super.setName(tabTitle);
    }

    /**
     * Sets the ID (the index of the tab in the tabbed pane).
     *
     * @param location the location of this tab
     */
    public void setTabID(int location) {
        this.tabIndex = location;
    }

    /**
     * Tells if this tab can be dragged and dropped to a different position in
     * the JTabbedPane.
     *
     * @return true if this tab can be dragged, false otherwise.
     */
    public boolean isDraggable() {
        return true;
    }

    /**
     * Requests the focus in the window. To put the focus on a particular place,
     * you can override this method, but be careful.
     *
     * @see #requestFocusInWindow()
     * @return the result of requesting the focus for this component.
     */
    public boolean setFocus() {
        return requestFocusInWindow();
    }

    /**
     * This function is called when a tab is about to be removed from the pane.
     * It does 2 tasks:
     * - It asks the tab if it can be closed, or if it must stay open.
     * - It cleans up the resources that the tab might hold.
     *
     * Suggestion: do not change the UI of the parent components, because it
     * might cause recursion.
     *
     * @param force true if the tab must be closed. (The questions to confirm
     * are ignored, and the cleanup is done.)
     * @return true if the tab can be closed, false if it must stay open
     */
    public abstract boolean close(boolean force);
}
