/* 
 *  Copyright © 2025 Eduardo Vindas Cordoba.
 *  
 *  This Source Code Form is subject to the terms of the Mozilla Public
 *  License, v. 2.0. If a copy of the MPL was not distributed with this
 *  file, You can obtain one at https://mozilla.org/MPL/2.0/.
 * 
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.aeongames.stegsolveplus.app;

import com.aeongames.stegsolveplus.ui.LafFunctions;
import com.aeongames.stegsolveplus.ui.MainFrame;
import static com.aeongames.stegsolveplus.ui.MainFrame.UIlogger;
import java.util.logging.Level;
import javax.swing.SwingUtilities;

/**
 *
 * this is a class that will not have instances that 
 * defines the Main Function as entry point
 * @author Eduardo Vindas 
 */
public class Entry {
        
    /**
     * Launches the Application.
     * @param args The Console parameters for this application. TODO use the
     * arguments someway.
     */
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            LafFunctions.InitLAF();
            try {
                MainFrame frame = new MainFrame();
                frame.setVisible(true);
            } catch (Exception e) {
                //log the error
                UIlogger.log(Level.SEVERE, "Exception at Main, Something crashed", e);
                throw e;
            }
        });
    }

}
