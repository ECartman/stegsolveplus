/*
 * 
 * Copyright © 2011-2024,2026 Eduardo Vindas.
 * 
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

 /*
 * TabCloseComp.java
 */
package com.aeongames.edi.utils.visual;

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
public class TabCloseComp extends javax.swing.JPanel {

    protected float Xgap = 2f;
    protected float Ygap = 3f;
    protected Icon TabCIcon = null;
    protected JTabbedPane mainpane;
    protected Color XColor = Color.lightGray;

    /**
     * The default constructor is here to ensure that it cannot be called by
     * reflection.
     */
    private TabCloseComp() {
        throw new IllegalAccessError("Illegal call to the default constructor. Was it called by reflection?");
    }

    /**
     * Creates new form TabCloseComp. It requires a JTabbedPane as a parameter.
     */
    public TabCloseComp(JTabbedPane pane) {
        mainpane = Objects.requireNonNull(pane, "The tabbed pane is null");
        initComponents();
        checkCondition();
    }

    public TabCloseComp(JTabbedPane pane, Color X_Color) {
        mainpane = Objects.requireNonNull(pane, "The tabbed pane is null");
        if (X_Color != null) {
            XColor = X_Color;
        }
        initComponents();
        checkCondition();
    }

    public TabCloseComp(JTabbedPane pane, Icon icon) {
        mainpane = Objects.requireNonNull(pane, "The tabbed pane is null");
        TabCIcon = icon;
        initComponents();
        checkCondition();
    }

    public TabCloseComp(JTabbedPane pane, Color X_Color, Icon icon) {
        if (pane == null) {
            throw new NullPointerException("The tabbed pane is null");
        }
        mainpane = pane;
        if (X_Color != null) {
            XColor = X_Color;
        }
        TabCIcon = icon;
        initComponents();
        checkCondition();
    }

    public void setIcon(Icon icon) {
        TabCIcon = icon;
        Iconlb.setIcon(TabCIcon);
        checkCondition();
    }

    private void checkCondition() {
        Iconlb.setVisible(TabCIcon != null);
    }

    /**
     * Returns the icon of the tab, if there is one.
     *
     * @return the icon, or null if there is none.
     */
    public final Icon getIcon() {
        return TabCIcon;
    }

    /**
     * Changes the color of the X of a tab. If it is null, the call is ignored.
     *
     * @param newXColor the new color. Null is accepted, but it is ignored.
     */
    public void setXColor(Color newXColor) {
        XColor = Objects.requireNonNullElse(newXColor,XColor);
    }

    /**
     * Returns the color of the X that closes the tab. The default is {@link
     * Color#lightGray} when it is idle.
     *
     * @return the color of the X when the mouse is not over it
     */
    public final Color getColorX() {
        return XColor;
    }

    public void changeTabPane(JTabbedPane newPane) {
        mainpane = newPane;
    }

    public void setTitle(String text) {
        LbTitle.setText(text.strip());
    }

    public final String getTitle() {
        return LbTitle.getText();
    }

    public final void Update() {
        var newIndex = mainpane.indexOfTabComponent(this);
        setTitle(mainpane.getTitleAt(newIndex));
        setIcon(mainpane.getIconAt(newIndex));
    }

    public final void Update(int newTabIndex) {
        if (mainpane.getTabComponentAt(newTabIndex) != this) {
            throw new RuntimeException("The provided index does not belong to this instance");
        }
        setTitle(mainpane.getTitleAt(newTabIndex));
        setIcon(mainpane.getIconAt(newTabIndex));
    }

    /**
     * Closes the tab at the provided index, but only if it is <strong>the tab
     * of this component</strong>.
     *
     * @param TabIndex the index of the tab to close
     * @return true if the tab was removed, false if the tab does not belong to
     * this component.
     */
    protected boolean Close(int TabIndex) {
        if (mainpane.getTabComponentAt(TabIndex) != this) {
            return false;
        }
        mainpane.removeTabAt(TabIndex);
        return true;
    }

    /**
     * Removes the tab of this component, if it is registered.
     *
     * @return true if the tab was found and removed, false otherwise
     */
    protected final boolean Close() {
        int myTabComponent = mainpane.indexOfTabComponent(this);
        return myTabComponent != -1 ? Close(myTabComponent) : false;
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
            addActionListener(e -> Close());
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
            g2.setColor(XColor);
            if (getModel().isRollover()) {
                g2.setColor(Color.RED);
            }
            float Width = getWidth() - Xgap;
            float Height = getHeight() - Ygap;
            g2.draw(new Line2D.Float(Xgap, Ygap, Width, Height));
            g2.draw(new Line2D.Float(Width, Ygap, Xgap, Height));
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

        Iconlb = new javax.swing.JLabel();
        LbTitle = new javax.swing.JLabel();
        jButton1 = new TabButton();

        setOpaque(false);

        Iconlb.setIcon(TabCIcon);

        jButton1.setBorder(javax.swing.BorderFactory.createEmptyBorder(1, 1, 1, 1));
        jButton1.setFocusable(false);

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
        this.setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addComponent(Iconlb, javax.swing.GroupLayout.DEFAULT_SIZE, 15, Short.MAX_VALUE)
                .addGap(0, 0, 0)
                .addComponent(LbTitle, javax.swing.GroupLayout.DEFAULT_SIZE, 15, Short.MAX_VALUE)
                .addGap(0, 0, 0)
                .addComponent(jButton1, javax.swing.GroupLayout.PREFERRED_SIZE, 14, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(0, 0, 0))
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(Iconlb, javax.swing.GroupLayout.DEFAULT_SIZE, 14, Short.MAX_VALUE)
            .addComponent(LbTitle, javax.swing.GroupLayout.DEFAULT_SIZE, 14, Short.MAX_VALUE)
            .addComponent(jButton1, javax.swing.GroupLayout.DEFAULT_SIZE, 14, Short.MAX_VALUE)
        );
    }// </editor-fold>//GEN-END:initComponents
    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JLabel Iconlb;
    private javax.swing.JLabel LbTitle;
    private javax.swing.JButton jButton1;
    // End of variables declaration//GEN-END:variables
}
