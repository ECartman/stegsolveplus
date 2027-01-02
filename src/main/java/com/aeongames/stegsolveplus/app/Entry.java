/* 
 *  Copyright © 2025,2027 Eduardo Vindas Cordoba.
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
import static com.aeongames.stegsolveplus.ui.MainFrame.uiLogger;
import java.util.logging.Level;
import javax.swing.SwingUtilities;

/**
 * This class has no instances. It has the main function, which is the entry
 * point.
 *
 * @author Eduardo Vindas
 */
public class Entry {
        
    /**
     * Starts the application.
     *
     * @param args the console parameters of this application. TODO: use the
     * arguments in some way.
     */
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            LafFunctions.initLaf();
            try {
                MainFrame frame = new MainFrame();
                frame.setVisible(true);
            } catch (Exception e) {
                //Log the error.
                uiLogger.log(Level.SEVERE, "Exception in main, something crashed", e);
                throw e;
            }
        });
    }

}
