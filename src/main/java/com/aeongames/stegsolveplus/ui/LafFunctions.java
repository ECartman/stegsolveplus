/* 
 *  Copyright © 2025-2027 Eduardo Vindas Cordoba.
 *  
 *  This Source Code Form is subject to the terms of the Mozilla Public
 *  License, v. 2.0. If a copy of the MPL was not distributed with this
 *  file, You can obtain one at https://mozilla.org/MPL/2.0/.
 * 
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.aeongames.stegsolveplus.ui;

import javax.swing.JFrame;
import javax.swing.UIManager;
import java.util.logging.Level;
import javax.swing.UnsupportedLookAndFeelException;
import static com.aeongames.stegsolveplus.ui.MainFrame.uiLogger;
import org.pushingpixels.radiance.theming.api.skin.RadianceNightShadeLookAndFeel;

/**
 * Functions for the look and feel (LAF).
 *
 * @author Eduardo Vindas
 */
public class LafFunctions {

    private LafFunctions() {
        throw new IllegalCallerException("This class should not be instantiated");
    }

    // <editor-fold defaultstate="collapsed" desc="Start Up Functions">
    /**
     * Initializes the LAF of the application. This function must be called from
     * the EDT.
     */
    public static void initLaf() {
        String lafName = RadianceNightShadeLookAndFeel.class.getName();
        if (!trySetLaFByName(lafName)) {
            trySetLaFByName(UIManager.getSystemLookAndFeelClassName());
        }
    }

    static boolean trySetLaFByName(String name) {
        var result = false;
        try {
            UIManager.setLookAndFeel(name);
            result = true;
        } catch (ClassNotFoundException | InstantiationException | IllegalAccessException | UnsupportedLookAndFeelException e) {
            //The LAF of the UI could not be set. We continue with the default one.
            uiLogger.log(Level.SEVERE, "Unable to set up the LAF of the UI", e);
        }

        if (UIManager.getLookAndFeel().getSupportsWindowDecorations()) {
            JFrame.setDefaultLookAndFeelDecorated(true);
            javax.swing.JDialog.setDefaultLookAndFeelDecorated(true);
        } else {
            JFrame.setDefaultLookAndFeelDecorated(false);
            javax.swing.JDialog.setDefaultLookAndFeelDecorated(false);
        }
        return result;
    }
    // </editor-fold>
}
