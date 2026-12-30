/*
 *
 * Copyright © 2008-2011 Eduardo Vindas.
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package com.aeongames.edi.utils.visual;

import java.awt.Component;
import javax.swing.JList;
import javax.swing.plaf.basic.BasicComboBoxRenderer;
/**
 * this class is designed to render a Jlist within a Combo box in order to show a tool tip that is useful for combo boxes that
 * are smaller that its content so you can see the content thanks to a tool tip
 */
public class ToolTipedComboBox extends BasicComboBoxRenderer {
    @Override
    public Component getListCellRendererComponent(JList<?> list, Object value,
        int index, boolean isSelected, boolean cellHasFocus) {
      if (isSelected) {
        setBackground(list.getSelectionBackground());
        setForeground(list.getSelectionForeground());
        if (-1 < index) {
          if((String)list.getModel().getElementAt(index) instanceof String StringData){
            list.setToolTipText(StringData);
          }else{
            //list.setToolTipText((String)list.getModel().getElementAt(index).toString());
          }
         
        }
      } else {
        setBackground(list.getBackground());
        setForeground(list.getForeground());
      }
      setFont(list.getFont());
      setText((value == null) ? "" : value.toString());
      return this;
    }
  }