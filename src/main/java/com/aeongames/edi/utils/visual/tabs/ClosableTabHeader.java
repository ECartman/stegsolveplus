/*
 * 
 * Copyright © 2011-2024,2026-2027 Eduardo Vindas.
 * 
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

 /*
 * ClosableTabHeader.java
 */
package com.aeongames.edi.utils.visual.tabs;

import java.awt.*;
import java.awt.event.*;
import java.awt.geom.Line2D;
import java.util.Objects;
import javax.swing.AbstractButton;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JTabbedPane;
import javax.swing.plaf.basic.BasicButtonUI;

/**
 * This is a Java UI component that adds a close button to the tabs of a tabbed
 * pane. It replaces the default tab (here "tab" is the small label, not the
 * panel that the tabbed pane shows).
 * <pre>
 * {@code
 *  (using this)  (normal tabs)
 * +---------+---------+----------+--+
 * | tab 1(X)|  tab2   |  tab3    |  |  <-- this is the rectangle that we draw
 * +---------+---------+----------+--+      (if the tabs are at the top)
 * | panel                           | <- the rest of the pane.
 * | ...                             |
 * +---------------------------------+
 * }
 * </pre>
 *
 * @author Eduardo Vindas C
 */
public class ClosableTabHeader extends javax.swing.JPanel {

    protected float xGap = 2f;
    protected float yGap = 3f;
    protected Icon tabIcon = null;
    protected JTabbedPane mainPane;
    protected Color xColor = Color.lightGray;

    /**
     * The default constructor is here to ensure that it cannot be called by
     * reflection.
     */
    private ClosableTabHeader() {
        throw new IllegalAccessError("Illegal call to the default constructor. Was it called by reflection?");
    }

    /**
     * Creates new form ClosableTabHeader. It requires a JTabbedPane as a parameter.
     */
    public ClosableTabHeader(JTabbedPane pane) {
        mainPane = Objects.requireNonNull(pane, "The tabbed pane is null");
        initComponents();
        checkCondition();
    }

    public ClosableTabHeader(JTabbedPane pane, Color closeColor) {
        mainPane = Objects.requireNonNull(pane, "The tabbed pane is null");
        if (closeColor != null) {
            xColor = closeColor;
        }
        initComponents();
        checkCondition();
    }

    public ClosableTabHeader(JTabbedPane pane, Icon icon) {
        mainPane = Objects.requireNonNull(pane, "The tabbed pane is null");
        tabIcon = icon;
        initComponents();
        checkCondition();
    }

    public ClosableTabHeader(JTabbedPane pane, Color closeColor, Icon icon) {
        if (pane == null) {
            throw new NullPointerException("The tabbed pane is null");
        }
        mainPane = pane;
        if (closeColor != null) {
            xColor = closeColor;
        }
        tabIcon = icon;
        initComponents();
        checkCondition();
    }

    public void setIcon(Icon icon) {
        tabIcon = icon;
        iconLabel.setIcon(tabIcon);
        checkCondition();
    }

    private void checkCondition() {
        iconLabel.setVisible(tabIcon != null);
    }

    /**
     * Returns the icon of the tab, if there is one.
     *
     * @return the icon, or null if there is none.
     */
    public final Icon getIcon() {
        return tabIcon;
    }

    /**
     * Changes the color of the X of a tab. If it is null, the call is ignored.
     *
     * @param newXColor the new color. Null is accepted, but it is ignored.
     */
    public void setXColor(Color newXColor) {
        xColor = Objects.requireNonNullElse(newXColor,xColor);
    }

    /**
     * Returns the color of the X that closes the tab. The default is {@link
     * Color#lightGray} when it is idle.
     *
     * @return the color of the X when the mouse is not over it
     */
    public final Color getColorX() {
        return xColor;
    }

    public void changeTabPane(JTabbedPane newPane) {
        mainPane = newPane;
    }

    public void setTitle(String text) {
        titleLabel.setText(text.strip());
    }

    public final String getTitle() {
        return titleLabel.getText();
    }

    public final void update() {
        var newIndex = mainPane.indexOfTabComponent(this);
        setTitle(mainPane.getTitleAt(newIndex));
        setIcon(mainPane.getIconAt(newIndex));
    }

    public final void update(int newTabIndex) {
        if (mainPane.getTabComponentAt(newTabIndex) != this) {
            throw new RuntimeException("The provided index does not belong to this instance");
        }
        setTitle(mainPane.getTitleAt(newTabIndex));
        setIcon(mainPane.getIconAt(newTabIndex));
    }

    /**
     * Closes the tab at the provided index, but only if it is <strong>the tab
     * of this component</strong>.
     *
     * @param tabIndex the index of the tab to close
     * @return true if the tab was removed, false if the tab does not belong to
     * this component.
     */
    protected boolean close(int tabIndex) {
        if (mainPane.getTabComponentAt(tabIndex) != this) {
            return false;
        }
        mainPane.removeTabAt(tabIndex);
        return true;
    }

    /**
     * Removes the tab of this component, if it is registered.
     *
     * @return true if the tab was found and removed, false otherwise
     */
    protected final boolean close() {
        int myTabComponent = mainPane.indexOfTabComponent(this);
        return myTabComponent != -1 ? close(myTabComponent) : false;
    }

    private class TabButton extends JButton {

        public TabButton() {
            setToolTipText("Close this tab");
            setUI(new BasicButtonUI());
            //Make it transparent.
            setContentAreaFilled(false);
            //It does not need to be focusable.
            setFocusable(false);
//            setBorder(BorderFactory.createEtchedBorder());
            setBorderPainted(false);
            //Make a nice rollover effect.
            //We use the same listener for all the buttons.
            addMouseListener(buttonMouseListener);
            setRolloverEnabled(true);
            //Close the correct tab with a click on the button.
            addActionListener(e -> close());
        }

        //Paint the cross.
        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
//            Shift the image for pressed buttons.
            if (getModel().isPressed()) {
                g2.setStroke(new BasicStroke(2));
            } else {
                g2.setStroke(new BasicStroke(3));
            }
            g2.setColor(xColor);
            if (getModel().isRollover()) {
                g2.setColor(Color.RED);
            }
            float width = getWidth() - xGap;
            float height = getHeight() - yGap;
            g2.draw(new Line2D.Float(xGap, yGap, width, height));
            g2.draw(new Line2D.Float(width, yGap, xGap, height));
            g2.dispose();

        }
    }
    private final static MouseListener buttonMouseListener = new MouseAdapter() {

        @Override
        public void mouseEntered(MouseEvent e) {
            Component component = e.getComponent();
            if (component instanceof AbstractButton button) {
                button.setBorderPainted(true);
            }
        }

        @Override
        public void mouseExited(MouseEvent e) {
            Component component = e.getComponent();
            if (component instanceof AbstractButton button) {
                button.setBorderPainted(false);
            }
        }
    };

    /**
     * This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always
     * regenerated by the Form Editor.
     */
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        iconLabel = new javax.swing.JLabel();
        titleLabel = new javax.swing.JLabel();
        jButton1 = new TabButton();

        setOpaque(false);

        iconLabel.setIcon(tabIcon);

        jButton1.setBorder(javax.swing.BorderFactory.createEmptyBorder(1, 1, 1, 1));
        jButton1.setFocusable(false);

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
        this.setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addComponent(iconLabel, javax.swing.GroupLayout.DEFAULT_SIZE, 15, Short.MAX_VALUE)
                .addGap(0, 0, 0)
                .addComponent(titleLabel, javax.swing.GroupLayout.DEFAULT_SIZE, 15, Short.MAX_VALUE)
                .addGap(0, 0, 0)
                .addComponent(jButton1, javax.swing.GroupLayout.PREFERRED_SIZE, 14, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(0, 0, 0))
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(iconLabel, javax.swing.GroupLayout.DEFAULT_SIZE, 14, Short.MAX_VALUE)
            .addComponent(titleLabel, javax.swing.GroupLayout.DEFAULT_SIZE, 14, Short.MAX_VALUE)
            .addComponent(jButton1, javax.swing.GroupLayout.DEFAULT_SIZE, 14, Short.MAX_VALUE)
        );
    }// </editor-fold>//GEN-END:initComponents
    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JLabel iconLabel;
    private javax.swing.JLabel titleLabel;
    private javax.swing.JButton jButton1;
    // End of variables declaration//GEN-END:variables
}
