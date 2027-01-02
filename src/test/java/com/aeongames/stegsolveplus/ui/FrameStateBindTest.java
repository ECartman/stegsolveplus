/*
 *
 * Copyright © 2026-2027 Eduardo Vindas.
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 */
package com.aeongames.stegsolveplus.ui;

import java.nio.file.Path;
import java.util.function.BooleanSupplier;
import javax.swing.JMenuItem;
import javax.swing.JTabbedPane;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The menus must be enabled again after a link or a file is opened.
 */
class FrameStateBindTest {

    private final JTabbedPane tabs = new JTabbedPane();
    private final JMenuItem menu = new JMenuItem();
    private final FrameStateBind state = new FrameStateBind(tabs);

    private boolean isEnabledAfter(BooleanSupplier action) throws Exception {
        var result = new boolean[1];
        SwingUtilities.invokeAndWait(() -> {
            if (state.bindings.isEmpty()) {
                state.bindEnabledComp(menu);
            }
            try {
                state.runWithFrameDisabled(() -> {
                    assertFalse(menu.isEnabled());
                    return action.getAsBoolean();
                });
            } catch (IllegalStateException expected) {
                //The test of an action that fails.
            }
            result[0] = menu.isEnabled();
        });
        return result[0];
    }

    @Test
    void theMenusAreEnabledAfterANewTab() throws Exception {
        assertTrue(isEnabledAfter(() -> {
            tabs.add(new InvestigationTab(Path.of("image.png")));
            return false;
        }));
    }

    @Test
    void theMenusAreEnabledAfterAnError() throws Exception {
        assertTrue(isEnabledAfter(() -> {
            throw new IllegalStateException();
        }));
    }

    @Test
    void theMenusWaitForTheWorkOfAnotherThread() throws Exception {
        assertFalse(isEnabledAfter(() -> true));
        SwingUtilities.invokeAndWait(state::updateFrameEnabled);
        assertTrue(menu.isEnabled());
    }

    @Test
    void theMenusWaitForABusyTab() throws Exception {
        var tab = new InvestigationTab[1];
        assertFalse(isEnabledAfter(() -> {
            tab[0] = new InvestigationTab(Path.of("image.png"));
            tabs.add(tab[0]);
            tab[0].setBusy();
            return false;
        }));
        SwingUtilities.invokeAndWait(() -> {
            tab[0].setAvailable();
            state.updateFrameEnabled();
        });
        assertTrue(menu.isEnabled());
    }

    @Test
    void theMenusWaitForAllTheSearches() throws Exception {
        assertTrue(isEnabledAfter(() -> false));
        SwingUtilities.invokeAndWait(() -> {
            state.searchStarted();
            state.searchStarted();
            state.searchEnded();
            //For example, a tab that finished loading.
            state.updateFrameEnabled();
            assertFalse(menu.isEnabled());
            state.searchEnded();
            assertTrue(menu.isEnabled());
        });
    }
}
