/* 
 *  Copyright © 2025,2026 Eduardo Vindas Cordoba.
 *  
 *  This Source Code Form is subject to the terms of the Mozilla Public
 *  License, v. 2.0. If a copy of the MPL was not distributed with this
 *  file, You can obtain one at https://mozilla.org/MPL/2.0/.
 * 
 */
package com.aeongames.stegsolveplus.ui;

import com.aeongames.edi.utils.pojo.BooleanPropertyPojo;
import com.aeongames.edi.utils.visual.link.BaseBinder;
import com.aeongames.edi.utils.visual.link.MCBoolCompEnableBind;
import java.util.ArrayList;
import java.util.Objects;
import java.util.function.BooleanSupplier;
import javax.swing.JComponent;
import javax.swing.JTabbedPane;
import javax.swing.SwingUtilities;

/**
 * this class contains bindings for POJO into Frame components.
 *
 * @author Eduardo Vindas C
 */
public class FrameStateBind {

    /**
     * a list that tracks registered bindings.
     */
    public final ArrayList<BaseBinder<?, ? extends JComponent>> Bindings;
    /**
     * this POJO represent the Enable state of the Frame. and
     */
    private final BooleanPropertyPojo FrameEnabled = new BooleanPropertyPojo();
    private final JTabbedPane mainFrameTabPane;
    /**
     * How many drops or clipboards are being searched in another thread.
     */
    private int searches = 0;

    public FrameStateBind(JTabbedPane mainTabPane) {
        mainFrameTabPane= Objects.requireNonNull(mainTabPane, "the Tab Pane Cannot be Null");
        Bindings = new ArrayList<>(3);
    }
    public void setFrameEnabled(boolean enabledState) {
        if (SwingUtilities.isEventDispatchThread()) {
            //TODO: do other Verifications. 
            FrameEnabled.setValue(enabledState);
        } else {
            throw new IllegalThreadStateException("this function needs to be called from EDT");
        }
    }
    /**
     * disables the menus while the action runs. they are always enabled again
     * after it, also if it fails. unless a tab is busy.
     *
     * @param action returns true if its work continues in another thread. then
     * that work must call {@link #updateFrameEnabled()} when it ends.
     */
    void runWithFrameDisabled(BooleanSupplier action) {
        setFrameEnabled(false);
        boolean continues = false;
        try {
            continues = action.getAsBoolean();
        } finally {
            if (!continues) {
                updateFrameEnabled();
            }
        }
    }

    /**
     * Disables the menus until the search ends. Call it in the thread of the
     * window (EDT), and then call {@link #searchEnded()} one time.
     */
    void searchStarted() {
        searches++;
        setFrameEnabled(false);
    }

    /**
     * Enables the menus if there is no other search and no busy tab.
     */
    void searchEnded() {
        searches--;
        updateFrameEnabled();
    }

    /**
     * Counts the searches that did not end yet. Call it in the thread of the
     * window (EDT).
     *
     * @return the one that works now, and the ones that wait for their turn.
     */
    int getSearches() {
        return searches;
    }

    /**
     * Enables the menus if there is no search and no busy tab. If not, it
     * disables them.
     */
    public void updateFrameEnabled() {
        var isbusy = searches > 0;
        for (var index = 0; !isbusy && index < mainFrameTabPane.getTabCount(); index++) {
            if (mainFrameTabPane.getComponentAt(index) instanceof InvestigationTab tab) {
                isbusy = tab.isBusy();
            }
        }
        if (!Objects.equals(!isbusy, FrameEnabled.getValue())) {
            setFrameEnabled(!isbusy);
        }
    }
    
    /**
     * bind Frame Components to be disabled or enabled if the Frame is busy or
     * not.
     *
     * @param comps the components to bind to the Pojo.
     * @return the binding if desired to be used or tracked by caller.
     */
    MCBoolCompEnableBind bindEnabledComp(JComponent... comps) {
        Objects.requireNonNull(comps, "you need to provide at least 1 item");
        if (comps.length < 1) {
            throw new IllegalArgumentException("you need to provide at least 1 item");
        }
        var binding = new MCBoolCompEnableBind(comps[0], FrameEnabled);
        for (int i = 1; i < comps.length; i++) {
            binding.addComponent(comps[i]);
        }
        Bindings.add(binding);
        return binding;
    }

}
