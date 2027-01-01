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
 * This class contains the bindings between the POJOs and the components of the
 * frame.
 *
 * @author Eduardo Vindas C
 */
public class FrameStateBind {

    /**
     * The list of the registered bindings.
     */
    public final ArrayList<BaseBinder<?, ? extends JComponent>> bindings;
    /**
     * This POJO represents whether the frame is enabled.
     */
    private final BooleanPropertyPojo frameEnabled = new BooleanPropertyPojo();
    private final JTabbedPane mainFrameTabPane;
    /**
     * How many drops or clipboards are being searched in another thread.
     */
    private int searches = 0;

    public FrameStateBind(JTabbedPane mainTabPane) {
        mainFrameTabPane= Objects.requireNonNull(mainTabPane, "The tab pane cannot be null");
        bindings = new ArrayList<>(3);
    }
    public void setFrameEnabled(boolean enabledState) {
        if (SwingUtilities.isEventDispatchThread()) {
            //TODO: do other verifications.
            frameEnabled.setValue(enabledState);
        } else {
            throw new IllegalThreadStateException("This function must be called from the EDT");
        }
    }
    /**
     * Disables the menus while the action runs. They are always enabled again
     * after it, even if it fails, unless a tab is busy.
     *
     * @param action returns true if its work continues in another thread. Then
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
     * Counts the searches that have not ended yet. Call it in the thread of the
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
        var isBusy = searches > 0;
        for (var index = 0; !isBusy && index < mainFrameTabPane.getTabCount(); index++) {
            if (mainFrameTabPane.getComponentAt(index) instanceof InvestigationTab tab) {
                isBusy = tab.isBusy();
            }
        }
        if (!Objects.equals(!isBusy, frameEnabled.getValue())) {
            setFrameEnabled(!isBusy);
        }
    }
    
    /**
     * Binds components of the frame, to disable them while the frame is busy
     * and to enable them when it is not.
     *
     * @param comps the components to bind to the POJO.
     * @return the binding, if the caller wants to use it or track it.
     */
    MCBoolCompEnableBind bindEnabledComp(JComponent... comps) {
        Objects.requireNonNull(comps, "You need to provide at least 1 item");
        if (comps.length < 1) {
            throw new IllegalArgumentException("You need to provide at least 1 item");
        }
        var binding = new MCBoolCompEnableBind(comps[0], frameEnabled);
        for (int i = 1; i < comps.length; i++) {
            binding.addComponent(comps[i]);
        }
        bindings.add(binding);
        return binding;
    }

}
