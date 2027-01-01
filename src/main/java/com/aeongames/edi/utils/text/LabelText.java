/*
 * 
 * Copyright © 2010-2024 Eduardo Vindas.
 * 
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
/**
 * LabelText.java
 *
 * Created on 03/11/2010, 03:47:39 PM
 */
package com.aeongames.edi.utils.text;

import java.awt.Component;
import java.awt.EventQueue;
import java.lang.reflect.InvocationTargetException;
import java.util.Objects;
import javax.swing.JLabel;

/**
 *
 * @author Eduardo Vindas C
 * @version 1.8
 */
public class LabelText {

    /**
     * Sets a text in a label, without making the label grow. It measures the
     * text with the font and the space of the label. If the text is too long,
     * the end is removed and &quot;...&quot; is added.
     * <br> <strong>WARNINGS</strong>:<br> this method <strong>DOES NOT support
     * HTML text!</strong><br> This implementation <strong>is not
     * thread-safe!</strong>
     *
     * @param label the label that receives the text
     * @param text the text for the label. It is not changed.
     */
    public static void wrapLabelText(final JLabel label, final String text) {
        final String finalstring = getTrimmedtoComponentsize(text, label);
        if (EventQueue.isDispatchThread()) {
            label.setText(finalstring);
        } else {
            /*
             * We should be more careful and not allow this in this method. It
             * is allowed because many classes might expect help to call AWT.
             */
            java.awt.EventQueue.invokeLater(() -> {
                label.setText(finalstring);
            });
        }
    }

    /**
     * Sets a text in a label, without making the label grow. It measures the
     * text with the font and the space of the label. If the text is too long,
     * the end is removed and &quot;...&quot; is added.
     * <br> <strong>WARNINGS</strong>:<br> this method <strong>DOES NOT support
     * HTML text!</strong><br> <strong>The caller waits until the text is
     * set</strong> when this is not called from the Event Dispatch Thread.
     *
     * @param label the label that receives the text
     * @param text the text for the label. It is not changed.
     */
    public static void SyncwrapLabelText(final JLabel label, final String text) {
        final String finalstring = getTrimmedtoComponentsize(text, label);
        if (EventQueue.isDispatchThread()) {
            label.setText(finalstring);
        } else {
            try {
                java.awt.EventQueue.invokeAndWait(() -> {
                    label.setText(finalstring);
                });
            } catch (InterruptedException | InvocationTargetException ex) {
                java.awt.EventQueue.invokeLater(() -> {
                    label.setText(finalstring);
                });
            }
        }
    }
    
    /**
     * Sets a text in a label, without making the label grow. It measures the
     * text with the font and the space of the label. If the text is too long,
     * the end is removed and &quot;...&quot; is added.
     * <br> <strong>WARNINGS</strong>:<br> this method <strong>DOES NOT support
     * HTML text!</strong><br> <strong>The caller waits until the text is
     * set</strong> when this is not called from the Event Dispatch Thread.
     *
     * @param label the label that receives the text
     * @param text the text for the label. It is not changed.
     * @param MinWidth the width to use if the label is not on the screen yet
     */
    public static void SyncwrapLabelText(final JLabel label, final String text, int MinWidth) {
        final String finalstring = getTrimmedtoComponentsize(text, label,MinWidth);
        if (EventQueue.isDispatchThread()) {
            label.setText(finalstring);
        } else {
            try {
                java.awt.EventQueue.invokeAndWait(() -> {
                    label.setText(finalstring);
                });
            } catch (InterruptedException | InvocationTargetException ex) {
                java.awt.EventQueue.invokeLater(() -> {
                    label.setText(finalstring);
                });
            }
        }
    }
    
    private static final String FILLER_TEXT="...";
    /**
     * Calculates how much of a text the provided label can show, and returns
     * the text cut to that size. It does not change the original text.
     *
     * @param data the text to measure.
     * @param UIComponent the label that will show the text.
     * @return the text that can be shown. If it is too long, it ends with
     * &quot;...&quot;, and the space for it is included
     */
    public static String getTrimmedtoComponentsize(final String data, final Component UIComponent) {
        if (data != null && UIComponent != null) {
            java.awt.FontMetrics fm = UIComponent.getFontMetrics(UIComponent.getFont());
            int containerWidth = UIComponent.getWidth();
            StringBuilder trial = new StringBuilder();
            StringBuilder real = new StringBuilder();
            if (!data.trim().equals("")) {
                int limit = (containerWidth - javax.swing.SwingUtilities.computeStringWidth(fm, FILLER_TEXT));
                for (int location = 0; location < data.length(); location++) {
                    char letter = data.charAt(location);
                    trial.append(letter);
                    int trialWidth = javax.swing.SwingUtilities.computeStringWidth(fm,
                            trial.toString());
                    if (trialWidth >= limit) {
                        if (location + 1 >= data.length()) {
                            //This is the last character and there are no more, so "..." is not needed.
                            break;
                        } else if (trialWidth > limit) {
                            if (real.length() > 0) {
                                real.deleteCharAt(real.length() - 1);
                            }
                        }
                        real.append(FILLER_TEXT);
                        break;
                    }
                    real.append(letter);
                }
            }
            trial.delete(0, trial.length());
            return real.toString();
        } else {
            throw new NullPointerException("Null values are not allowed!");
        }
    }
        /**
         * Calculates how much of a text the provided label can show, and
         * returns the text cut to that size. It does not change the original
         * text.
         *
         * @param data the text to measure.
         * @param UIComponent the label that will show the text.
         * @param DefaultSize the width to use if the component is not drawn
         * yet, or has no size for any other reason
         * @return the text that can be shown. If it is too long, it ends with
         * &quot;...&quot;, and the space for it is included
         */
    public static String getTrimmedtoComponentsize(final String data, final Component UIComponent, int DefaultSize) {
        if (data != null && UIComponent != null) {
            java.awt.FontMetrics fm = UIComponent.getFontMetrics(Objects.requireNonNullElse(UIComponent.getFont(),new JLabel().getFont()));
            int containerWidth = UIComponent.getWidth();
            containerWidth= containerWidth==0?DefaultSize:containerWidth;
            StringBuilder trial = new StringBuilder();
            StringBuilder real = new StringBuilder();
            if (!data.trim().equals("")) {
                int limit = (containerWidth - javax.swing.SwingUtilities.computeStringWidth(fm, FILLER_TEXT));
                for (int location = 0; location < data.length(); location++) {
                    char letter = data.charAt(location);
                    trial.append(letter);
                    int trialWidth = javax.swing.SwingUtilities.computeStringWidth(fm,
                            trial.toString());
                    if (trialWidth >= limit) {
                        if (location + 1 >= data.length()) {
                            //This is the last character and there are no more, so "..." is not needed.
                            break;
                        } else if (trialWidth > limit) {
                            if (real.length() > 0) {
                                real.deleteCharAt(real.length() - 1);
                            }
                        }
                        real.append(FILLER_TEXT);
                        break;
                    }
                    real.append(letter);
                }
            }
            trial.delete(0, trial.length());
            return real.toString();
        } else {
            throw new NullPointerException("Null values are not allowed!");
        }
    }
}
