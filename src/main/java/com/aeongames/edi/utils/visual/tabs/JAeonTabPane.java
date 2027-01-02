/*
 *
 * Copyright © 2024,2027 Eduardo Vindas.
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package com.aeongames.edi.utils.visual.tabs;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Graphics;
import java.awt.GraphicsEnvironment;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.Transferable;
import java.awt.dnd.*;
import java.awt.event.ActionEvent;
import java.awt.image.BufferedImage;
import java.util.Objects;
import javax.swing.Action;
import javax.swing.ActionMap;
import javax.swing.Icon;
import javax.swing.JTabbedPane;
import javax.swing.SwingUtilities;

/**
 * A component that lets the user switch between a group of components by
 * clicking on a tab with a given title and/or icon. See <a
 * href="https://docs.oracle.com/javase/tutorial/uiswing/components/tabbedpane.html">How
 * to Use Tabbed Panes</a>.
 * <br>
 * This version extends {@link JImageTabPane}, and it also supports dragging the
 * tabs of this pane and dropping them in a different position.
 *
 * @author Eduardo V
 * @version 1.7
 * @see JImageTabPane
 * @see JTabbedPane
 */
public class JAeonTabPane extends JImageTabPane {

    // <editor-fold defaultstate="collapsed" desc="Constants">
    /**
     * The name of the type of data of this class.
     */
    private static final String DATA_FLAVOR_NAME = "JAeonTabPane";
    /**
     * The images to show during a drag, to inform the user.
     */
    private static final Image DOWNIMG = java.awt.Toolkit.getDefaultToolkit().getImage(JAeonTabPane.class.getResource("/com/aeongames/stegsolveplus/ui/downarrow.png")),
            LEFTIMG = java.awt.Toolkit.getDefaultToolkit().getImage(JAeonTabPane.class.getResource("/com/aeongames/stegsolveplus/ui/leftarrow.png")),
            RIGHTIMG = java.awt.Toolkit.getDefaultToolkit().getImage(JAeonTabPane.class.getResource("/com/aeongames/stegsolveplus/ui/rightarrow.png")),
            UPIMG = java.awt.Toolkit.getDefaultToolkit().getImage(JAeonTabPane.class.getResource("/com/aeongames/stegsolveplus/ui/uparrow.png"));
    /**
     * The width of the line that shows the user where the tab will be placed.
     */
    private static final int LINEWIDTH = 3;
    /**
     * The flavor of the data for drag and drop.
     *
     * @see JAeonTabPane#DATA_FLAVOR_NAME
     */
    public static final DataFlavor J_AEON_TAB_FLAVOR = new DataFlavor(DataFlavor.javaJVMLocalObjectMimeType, DATA_FLAVOR_NAME);
    // </editor-fold>

    // <editor-fold defaultstate="collapsed" desc="ReadOnly">
    /**
     * A transparent panel that is used to paint transparent components and
     * images.
     */
    private final GhostPainter ghostPane = new GhostPainter();

    /* Drag and drop operations, to track the state of the user's gesture. */
    private final DragSourceListener dsl = new DragSourceListener() {

        /**
         * This listener only updates the cursor when it enters a place that
         * accepts the drop.
         *
         * @see DragSourceListener#dragEnter(java.awt.dnd.DragSourceDragEvent)
         */
        @Override
        public void dragEnter(DragSourceDragEvent e) {
            e.getDragSourceContext().setCursor(DragSource.DefaultMoveDrop);
        }

        /**
         * When the drag leaves the area, it hides the highlight rectangle and
         * repaints the glass pane.
         *
         * @see DragSourceListener#dragExit(java.awt.dnd.DragSourceEvent)
         */
        @Override
        public void dragExit(DragSourceEvent e) {
            e.getDragSourceContext().setCursor(DragSource.DefaultMoveNoDrop);
            lineRect.setRect(0, 0, 0, 0);
            ghostPane.setPoint(new Point(-1000, -1000));
            JAeonTabPane.this.repaint();
        }

        /**
         * This listener only updates the cursor. Over a valid position, the
         * cursor shows that the drop is allowed. Anywhere else, it shows "No
         * Drop".
         *
         * @see DragSourceListener#dragOver(java.awt.dnd.DragSourceDragEvent)
         */
        @Override
        public void dragOver(DragSourceDragEvent e) {
            var dragLocation = e.getLocation();
            SwingUtilities.convertPointFromScreen(dragLocation, JAeonTabPane.this);
            int targetIdx = getTargetTabIndex(dragLocation);
            if (getTabAreaRectangle().contains(dragLocation) && targetIdx >= 0
                    && targetIdx != dragIndex && targetIdx != dragIndex + 1) {
                e.getDragSourceContext().setCursor(DragSource.DefaultMoveDrop);
                JAeonTabPane.this.setCursor(DragSource.DefaultMoveDrop);
            } else {
                e.getDragSourceContext().setCursor(DragSource.DefaultMoveNoDrop);
                JAeonTabPane.this.setCursor(DragSource.DefaultMoveNoDrop);
            }
        }

        /**
         * When the drag ends, it hides the highlight rectangle and repaints the
         * glass pane.
         *
         * @see DragSourceListener#dragDropEnd(java.awt.dnd.DragSourceDropEvent)
         */
        @Override
        public void dragDropEnd(DragSourceDropEvent e) {
            lineRect.setRect(0, 0, 0, 0);
            dragIndex = -1;
            ghostPane.setVisible(false);
            if (drawsGhost()) {
                ghostPane.setVisible(false);
                ghostPane.setImage(null);
            }
            e.getDragSourceContext().setCursor(Cursor.getDefaultCursor());
            JAeonTabPane.this.setCursor(Cursor.getDefaultCursor());
            JAeonTabPane.this.repaint();
        }

        /**
         * This implementation does nothing.
         *
         * @see
         * DragSourceListener#dropActionChanged(java.awt.dnd.DragSourceDragEvent)
         */
        @Override
        public void dropActionChanged(DragSourceDragEvent e) {
        }
    };
    /* Details of the Transferable for drag and drop. */
    private final Transferable dndTransferable = new Transferable() {

        @Override
        public Object getTransferData(DataFlavor flavor) {
            return JAeonTabPane.this;
        }

        /**
         * Returns the flavors in which the data can be provided, see {@link
         * #supportFlavors}. It currently supports:
         * <ul>
         * <li>{@link JAeonTabPane#J_AEON_TAB_FLAVOR}</li>
         * </ul>
         *
         * @return an array of data flavors in which this data can be
         * transferred
         */
        @Override
        public DataFlavor[] getTransferDataFlavors() {
            return supportFlavors;
        }

        /**
         * Returns whether the specified data flavor is supported. The supported
         * flavors are in {@link #supportFlavors}.
         *
         * @param flavor the requested flavor for the data
         * @return true if the data flavor is in {@link #supportFlavors}.
         */
        @Override
        public boolean isDataFlavorSupported(DataFlavor flavor) {
            for (DataFlavor supportFlavor : supportFlavors) {
                if (supportFlavor.equals(flavor)) {
                    return true;
                }
                if (flavor.getHumanPresentableName().equals(supportFlavor.getHumanPresentableName())) {
                    return true;
                }
            }
            return false;
        }
    };
    // </editor-fold>

    // <editor-fold defaultstate="collapsed" desc="variables">
    /**
     * The index of the tab that is dragged.
     */
    private int dragIndex = -1;
    /**
     * Whether the scroll areas can be painted.
     */
    private boolean isPaintScrollArea = true;
    /**
     * Whether a drag and drop also moves the component of the tab. The default
     * is false.
     */
    private boolean moveTabComponent = false;
    /**
     * Whether the ghost of the dragged component is painted.
     */
    private boolean shouldDrawGhost = true;
    /**
     * This rectangle has 2 purposes: to know when to scroll the tabs forward,
     * and to draw something that tells the user that there is more space to
     * move to.
     */
    protected final Rectangle rForward = new Rectangle();
    /**
     * This rectangle has 2 purposes: to know when to scroll the tabs back, and
     * to draw something that tells the user that there is more space to move
     * to.
     */
    protected final Rectangle rBackward = new Rectangle();
    /**
     * The rectangle that shows where we can drop our data (the tab).
     */
    private final Rectangle lineRect = new Rectangle();
    /**
     * The color of the rectangle that shows where a dragged tab can be placed.
     * The default is a blue, and it can be changed where it is required.
     */
    private Color lineColor = new Color(0, 150, 255);

    /**
     * The data flavors that this pane accepts for drag and drop.
     */
    private DataFlavor[] supportFlavors = {J_AEON_TAB_FLAVOR};
    // </editor-fold>

    // <editor-fold defaultstate="collapsed" desc="Constructors">
    /**
     * Creates a new JAeonTabPane with the default logo.
     */
    public JAeonTabPane() {
        super();
        initDragAndDrop();
    }

    /**
     * Creates a new JAeonTabPane with the provided image.
     *
     * @param toDisplay the {@link java.awt.Image} to show on the pane
     */
    public JAeonTabPane(Image toDisplay) {
        super(toDisplay);
        initDragAndDrop();
    }
    // </editor-fold>

    // <editor-fold defaultstate="collapsed" desc="small setters and getters">
    /**
     * Sets if the ghost image is painted when a tab is dragged.
     *
     * @param flag true to paint it
     */
    public void setPaintGhost(boolean flag) {
        shouldDrawGhost = Objects.requireNonNullElse(flag, shouldDrawGhost);
    }

    /**
     * Sets if the component of the tab is also moved when a tab is dropped.
     *
     * @see JTabbedPane#getTabComponentAt(int)
     * @param newSetting true to move it
     */
    protected void setMoveTabComponent(boolean newSetting) {
        moveTabComponent = newSetting;
    }

    /**
     * Sets if the sides of the tab pane are painted during a drag.
     *
     * @param flag true to paint them
     */
    public void setPaintScrollArea(boolean flag) {
        isPaintScrollArea = Objects.requireNonNullElse(flag, isPaintScrollArea);
    }

    /**
     * Returns whether the ghost image of the tab is painted.
     *
     * @return true if it is painted
     */
    public boolean drawsGhost() {
        return shouldDrawGhost;
    }

    /**
     * Returns whether the sides of the tab pane are painted during a drag.
     *
     * @return true if they are painted
     */
    public boolean isPaintScrollArea() {
        return isPaintScrollArea;
    }

    /**
     * Returns the {@link Color} that highlights the positions where the tabs
     * can be placed.
     *
     * @return the color of the line
     */
    protected Color getLineColor() {
        return lineColor;
    }

    /**
     * Sets the {@link Color} that highlights the positions where the tabs can
     * be placed. A null value is ignored.
     *
     * @param newColor the new color of the line
     */
    public void setLineColor(Color newColor) {
        lineColor = Objects.requireNonNullElse(newColor, lineColor);
    }

    // </editor-fold>
    // <editor-fold defaultstate="collapsed" desc="TabScrolling">
    /**
     * Creates or updates the rBackward and rForward boxes. Then, if the drag is
     * inside one of these boxes, it scrolls this pane if required.
     */
    private void scrollCheckAndMove(Point glassPt) {
        int buttonSize = 30; //XXX: this is a magic number for the size of the scroll button.
        int rwh = 20;
        Rectangle r = getTabAreaRectangle();
        if (tabPlacement == JTabbedPane.TOP || tabPlacement == JTabbedPane.BOTTOM) {
            rBackward.setBounds(r.x, r.y, rwh, r.height);
            rForward.setBounds(r.x + r.width - rwh - buttonSize, r.y, rwh, r.height);
        } else if (tabPlacement == LEFT || tabPlacement == RIGHT) {
            rBackward.setBounds(r.x, r.y, r.width, rwh);
            rForward.setBounds(r.x, r.y + r.height - rwh - buttonSize, r.width, rwh);
        }
        if (rBackward.contains(glassPt)) {
            scrollTabs(false);
        } else if (rForward.contains(glassPt)) {
            scrollTabs(true);
        }
    }

    /**
     * Scrolls the tabs, if the {@link
     * javax.swing.JTabbedPane#SCROLL_TAB_LAYOUT} policy is enabled on this
     * pane.
     *
     * @param forward true to scroll forward, false to scroll backward.
     */
    protected final void scrollTabs(boolean forward) {
        if (getTabLayoutPolicy() == SCROLL_TAB_LAYOUT) {
            if (forward) {
                triggerAction("scrollTabsForwardAction");
            } else {
                triggerAction("scrollTabsBackwardAction");
            }
        }
    }

    /**
     * Runs the action of the action map that has the provided name. WE ASSUME
     * that the value is NOT null.
     */
    private void triggerAction(String actionKey) {
        ActionMap map = getActionMap();
        if (map != null) {
            Action action = map.get(actionKey);
            if (action != null && action.isEnabled()) {
                action.actionPerformed(new ActionEvent(this, ActionEvent.ACTION_PERFORMED, null, 0, 0));
            }
        }
    }
    //</editor-fold>

    /**
     * Prepares the glass pane of this instance, if it is not ready yet. If the
     * ghost must be drawn, it also updates the glass pane with the ghost image
     * of the tab.
     */
    private void updateGhostPainter(Component c, Point tabPt) {
        if (drawsGhost()) {
            Rectangle rect = getBoundsAt(dragIndex);
            BufferedImage image = new BufferedImage(c.getWidth(), c.getHeight(), BufferedImage.TYPE_INT_ARGB);
            Graphics g = image.getGraphics();
            c.paint(g);
            if (rect != null) {
                rect.x = rect.x < 0 ? 0 : rect.x;
                rect.y = rect.y < 0 ? 0 : rect.y;
                image = image.getSubimage(rect.x, rect.y, rect.width, rect.height);
                ghostPane.setImage(image);
            }
            Point glassPt = SwingUtilities.convertPoint(c, tabPt, this);
            ghostPane.setPoint(glassPt);
        }
        ghostPane.setVisible(true);
        repaint();
    }

    /**
     * Returns the rectangle of the area where the tabs are drawn and can be
     * moved (the "tabs space").
     * <pre>
     * {@code
     * +---------+---------+----------+--+
     * | tab 1   |  tab2   |  tab3    |  |  <-- this is the rectangle that we
     * calculate
     * +---------+---------+----------+--+      (if the tabs are at the top)
     * | panel                           | <- the rest of the pane.
     * | ...                             |
     * +---------------------------------+
     * }
     * </pre>
     * <strong>NOTE:</strong> the rectangle can be in several positions, not
     * only at the top. This method takes that into account.
     * <br>
     * {@link javax.swing.SwingConstants#TOP}<br>
     * {@link javax.swing.SwingConstants#BOTTOM}<br>
     * {@link javax.swing.SwingConstants#RIGHT}<br>
     * {@link javax.swing.SwingConstants#LEFT}<br>
     * <strong>Limitations:</strong> this method needs tabs of a uniform size.
     * If the UI changes the height or the width of each tab, the result is not
     * accurate. Also, if the layout is not SCROLL_TAB_LAYOUT, the calculation
     * might not be correct.
     *
     * @return the rectangle of the tabs
     */
    protected final Rectangle getTabAreaRectangle() {
        Rectangle tabbedRect = getBounds();
        Component comp = getSelectedComponent();
        int idx = 0;
        while (comp == null && idx < getTabCount()) {
            comp = getComponentAt(idx++);
        }
        Rectangle compRect = (comp == null) ? new Rectangle() : comp.getBounds();

        switch (tabPlacement) {
            case JTabbedPane.BOTTOM:
                tabbedRect.y = tabbedRect.y + compRect.y + compRect.height;
            //Falls through to TOP, because BOTTOM needs the same calculation.
            case JTabbedPane.TOP:
                tabbedRect.height = tabbedRect.height - compRect.height;
                break;
            case JTabbedPane.RIGHT:
                tabbedRect.x = tabbedRect.x + compRect.x + compRect.width;
            //Falls through to LEFT, because RIGHT needs the same calculation.
            case JTabbedPane.LEFT:
                tabbedRect.width = tabbedRect.width - compRect.width;
                break;
            default:
                //Tabbed panes are rectangles, so this should not be reached.
                break;
        }
        tabbedRect.grow(2, 2);
        return tabbedRect;
    }

    /**
     * Calculates the highlight rectangle, between two tabs, that shows where
     * the dragged tab will be placed.
     *
     * @param dropIndex the index where the tab would be dropped
     */
    private Rectangle getTargetRectangle(int dropIndex) {
        if (dropIndex < 0 || dragIndex == dropIndex || dropIndex - dragIndex == 1) {
            return new Rectangle();
        }
        var drawAt = dropIndex - 1;
        drawAt = drawAt < 0 ? 0 : drawAt;
        Rectangle r = getBoundsAt(drawAt);
        boolean isTopOrBottom = tabPlacement == JTabbedPane.TOP || tabPlacement == JTabbedPane.BOTTOM;
        double rx, ry;
        if (dropIndex == 0) {
            rx = isTopOrBottom ? r.x - LINEWIDTH / 2 : r.x;
            ry = isTopOrBottom ? r.y : r.y - LINEWIDTH / 2;
        } else {
            rx = isTopOrBottom ? r.x + r.width - LINEWIDTH : r.x;
            ry = isTopOrBottom ? r.y : r.y + r.height - LINEWIDTH / 2;
        }
        var rWidth = isTopOrBottom ? LINEWIDTH : r.width;
        var rHeight = isTopOrBottom ? r.height : LINEWIDTH;
        r.setRect(rx, ry, rWidth, rHeight);
        return r;
    }
    
    private int getTargetTabIndex(Point relativePoint){
        return getTargetTabIndex(relativePoint,false);
    }

    /**
     * Returns the TARGET index for a position. It is used to highlight the
     * place, between two tabs, where the tab WOULD land.
     * <p>
     * For example, to make a tab the first one, drag it to the first part of
     * the first tab. To move the 4th tab to the second position (index = 1),
     * drag it between the first and the second tab.
     *
     * @param relativePoint the position of the mouse or of the drag
     * @return the TARGET index where the tab would land.
     */
    private int getTargetTabIndex(Point relativePoint, boolean mostIntersect) {
        Point tabPt = relativePoint; //SwingUtilities.convertPoint(this, relativePoint, JAeonTabPane.this);
        //The source code of the next line does basically the same as we do. But we need to change
        //the rectangle, so a tab can be dropped between two tabs. So with tabForCoordinate we would
        //lose performance.
        //var index = this.getUI().tabForCoordinate(this,tabPt.x,tabPt.y);        
        boolean isTopOrBottom = tabPlacement == JTabbedPane.TOP || tabPlacement == JTabbedPane.BOTTOM;
        Rectangle last = new Rectangle();//Initialize it here, so there is no null error later if no tab is accessible.
        for (int i = 0; i < getTabCount(); i++) {
            Rectangle r = getBoundsAt(i);//The rectangle can be null if the tab is not visible.
            if (r == null) {
                break;//Leave the loop, because no tab is visible after this one.
            }
            last = r;
            if (isTopOrBottom) {
                //Move the rectangle between the tabs.
                var moved = r.x - r.width / 2;
                r.setRect(moved, r.y, r.width, r.height);
            } else {
                //Move the rectangle between the tabs.
                var moved = r.y - r.height / 2;
                r.setRect(r.x, moved, r.width, r.height);
            }
            if(!mostIntersect && isTopOrBottom){
                tabPt.move(tabPt.x, r.y+r.height/2);
            }else if(!mostIntersect){
                tabPt.move(r.x+r.width/2, tabPt.y);
            }
            if (r.contains(tabPt)) {
                return i;
            }
        }
        //It was not found. Check if we moved beyond the last tab.
        Rectangle r = getTabCount()>0?getBoundsAt(getTabCount() - 1):null;
        if (r == null) {
            r = last;
        }
        if (isTopOrBottom) {
            r.setRect(r.x + r.width / 2, r.y, r.width, r.height);
        } else {
            r.setRect(r.x, r.y + r.height / 2, r.width, r.height);
        }
        return r.contains(tabPt) ? getTabCount() : -1;
    }

    /**
     * Moves a tab from one place to another, inside this pane or from another
     * pane of the same type.
     *
     * @param prevIndex the previous index of the tab.
     * @param newIndex the new index of the tab.
     */
    protected final void transferTab(int prevIndex, int newIndex) {
        if (newIndex < 0 || prevIndex == newIndex) {
            return;
        }
        int targetIndex = prevIndex > newIndex ? newIndex : newIndex - 1;
        Component cmp = getComponentAt(prevIndex);
        Component tabComp = getTabComponentAt(prevIndex);
        String str = getTitleAt(prevIndex);
        Icon icon = getIconAt(prevIndex);
        String tip = getToolTipTextAt(prevIndex);
        boolean flg = isEnabledAt(prevIndex);
        removeTabAt(prevIndex);
        insertTab(str, icon, cmp, tip, targetIndex);
        setEnabledAt(targetIndex, flg);
        //When you drag and drop a disabled tab, it ends enabled and selected.
        if (flg) {
            setSelectedIndex(targetIndex);
        }
        if (moveTabComponent) {
            setTabComponentAt(targetIndex, tabComp);
        }
        postDropActivity(targetIndex);
    }

    /**
     * This function does nothing in this class. The child classes can use it to
     * update the tabs, or to do any other work, after a tab is moved.
     *
     * @param indexOfDroppedTab the index where the tab was moved to.
     */
    protected void postDropActivity(int indexOfDroppedTab) {
    }

    /**
     * Prepares the drag source, so the tabs of **THIS** component can be
     * dragged into this component or into another one of this class. Then it
     * prepares the glass pane as the drop target, so this pane accepts drops.
     * (This last part needs more work to accept other things.)
     */
    private void initDragAndDrop() {
        //Without a screen there is no mouse, and Java throws an error here.
        if (GraphicsEnvironment.isHeadless()) {
            return;
        }
        //Listen to the start of a drag in this component (when we start to drag a tab).
        final DragGestureListener dgl = (var dragGestureEvt) -> {
            //If there is only 1 tab or none, do not allow the drag.
            if (getTabCount() <= 1) {
                return;
            }
            Point tabPt = dragGestureEvt.getDragOrigin();
            dragIndex = indexAtLocation(tabPt.x, tabPt.y);
            //Do not allow the drag if the index is invalid or the tab is disabled.
            if (dragIndex < 0 || !isEnabledAt(dragIndex)) {
                return;
            }
            //Update the glass pane, and show the ghost if needed.
            updateGhostPainter(dragGestureEvt.getComponent(), dragGestureEvt.getDragOrigin());
            try {
                //Start the drag and drop action.
                dragGestureEvt.startDrag(DragSource.DefaultMoveDrop, dndTransferable, dsl);
            } catch (InvalidDnDOperationException idoe) {
            }
        };
        new DragSource().createDefaultDragGestureRecognizer(this, DnDConstants.ACTION_COPY_OR_MOVE, dgl);
        //Set up the source and the target. We set both here, because the tabs move inside the same
        //pane.
        var dropTarget = new DropTarget(this,/*glassPane,*/ DnDConstants.ACTION_COPY_OR_MOVE, new CDropTargetListener(), true);
    }

    //The documentation is pending after this point.
    /**
     * This inner class listens to the drops and to some events of the drag.
     */
    protected class CDropTargetListener implements DropTargetListener {

        @Override
        public void dragEnter(DropTargetDragEvent e) {
            if (isDragAcceptable(e)) {
                e.acceptDrag(e.getDropAction());
            } else {
                e.rejectDrag();
            }
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public void dragExit(DropTargetEvent dte) {
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public void dropActionChanged(DropTargetDragEvent dtde) {
        }

        @Override
        public void dragOver(final DropTargetDragEvent e) {
            if(!isDragAcceptable(e)){
                e.rejectDrag();
                return;
            }
            var dragLocation = e.getLocation();
            lineRect.setBounds(getTargetRectangle(getTargetTabIndex(dragLocation)));
            if (drawsGhost()) {
                ghostPane.setPoint(dragLocation);
                JAeonTabPane.this.repaint();
            }
            scrollCheckAndMove(dragLocation);
        }

        @Override
        public void drop(DropTargetDropEvent e) {
            if (isDropAcceptable(e)) {
                var dragLocation = e.getLocation();
                transferTab(dragIndex, getTargetTabIndex(dragLocation));
                e.dropComplete(true);
            } else {
                e.dropComplete(false);
            }
            repaint();
        }

        private boolean isDragAcceptable(DropTargetDragEvent e) {
            Transferable t = e.getTransferable();
            if (t == null) {
                return false;
            }
            DataFlavor[] f = e.getCurrentDataFlavors();
            return t.isDataFlavorSupported(f[0]) && dragIndex >= 0;
        }

        private boolean isDropAcceptable(DropTargetDropEvent e) {
            Transferable t = e.getTransferable();
            if (t == null) {
                return false;
            }
            DataFlavor[] f = t.getTransferDataFlavors();
            return t.isDataFlavorSupported(f[0]) && dragIndex >= 0;
        }
    }

    @Override
    public void paintComponent(Graphics g) {
        super.paintComponent(g); //Paint the parent first. Then we draw on top of it.
        ghostPane.paintComponent(g);
    }

    /**
     * This inner class is a transparent panel (the "glass pane") that paints
     * the "ghost" image of the tab that is dragged. It can also be used to
     * paint other transparent effects.
     */
    protected class GhostPainter {

        /**
         * The default transparency to draw on this pane.
         */
        private final static float ALPHA_FACTOR = 0.7f;
        private final AlphaComposite composite;
        /**
         * The location where the ghost of the tab is painted, if it is not
         * null.
         */
        private Point location;
        private BufferedImage tabGhost;
        private boolean isVisible;

        public GhostPainter() {
            composite = AlphaComposite.getInstance(AlphaComposite.SRC_OVER, ALPHA_FACTOR);
            location = new Point(0, 0);
            tabGhost = null;
            isVisible = false;
        }

        /**
         * Sets the image to draw as the ghost.
         *
         * @param draggingGhost the image to draw, or null to draw nothing.
         */
        public void setImage(BufferedImage draggingGhost) {
            tabGhost = draggingGhost;
        }

        /**
         * Sets the new position of the ghost.
         *
         * @param location the new position of the ghost.
         */
        public void setPoint(Point location) {
            this.location = location;
        }

        /**
         * Paints *this* component. It is a transparent pane, so we do not paint
         * the background or the content, and we do not call the method of the
         * parent.
         *
         * @param g the graphics to paint on
         */
        public void paintComponent(Graphics g) {
            if (!isVisible) {
                return;
            }
            if (g instanceof Graphics2D g2) {
                g2.setComposite(composite);
            }
            //var debug = true;
            double xx = 0, yy = 0;
            if (tabPlacement == BOTTOM || tabPlacement == TOP) {
                if (JAeonTabPane.this.isPaintScrollArea() && JAeonTabPane.this.getTabLayoutPolicy() == SCROLL_TAB_LAYOUT) {
                    var centerPoint = getCenterPosition(rBackward, LEFTIMG.getWidth(null), LEFTIMG.getHeight(null));
                    g.drawImage(LEFTIMG, centerPoint.x, centerPoint.y, null);
                    centerPoint = getCenterPosition(rForward, RIGHTIMG.getWidth(null), RIGHTIMG.getHeight(null));
                    g.drawImage(RIGHTIMG, centerPoint.x, centerPoint.y, null);
                }
                if (tabGhost != null) {
                    xx = location.getX() - (tabGhost.getWidth() / 2d);
                    yy = getCenterY(rForward, tabGhost.getHeight());
                }
            } else {
                if (JAeonTabPane.this.isPaintScrollArea() && JAeonTabPane.this.getTabLayoutPolicy() == SCROLL_TAB_LAYOUT) {
                    g.drawImage(UPIMG, rBackward.x, rBackward.y, null);
                    double initialPosition = (rForward.getY() + rForward.getHeight()) - DOWNIMG.getHeight(null);
                    g.drawImage(DOWNIMG, rForward.x, (int) initialPosition, null);
                }
                if (tabGhost != null) {
                    xx = getCenterX(rForward, tabGhost.getWidth());
                    yy = location.getY() - (tabGhost.getHeight() / 2d);
                }
            }
            if (tabGhost != null) {
                g.drawImage(tabGhost, (int) xx, (int) yy, null);
               /*
                //debug
                if (debug && g instanceof Graphics2D g2) {
                    Rectangle r = new Rectangle((int) xx, (int) yy, tabGhost.getWidth(), tabGhost.getHeight());
                    g2.setPaint(Color.GREEN);
                    g2.fill(r);
                    xx = location.getX() - (tabGhost.getWidth() / 2d);
                    yy = location.getY() - (tabGhost.getHeight() / 2d);
                    r = new Rectangle((int) xx, (int) yy, tabGhost.getWidth(), tabGhost.getHeight());
                    g2.fill(r);
                }
                */
            }

            if (g instanceof Graphics2D g2) {
                /*
                if (debug) {
                    g2.setPaint(Color.GREEN);
                    g2.fill(rBackward);
                    g2.fill(rForward);
                }
                */
                if (dragIndex >= 0) {
                    g2.setPaint(getLineColor());
                    g2.fill(lineRect);
                }
            }
        }

        /**
         * Returns the point where the inner rectangle is centered in the outer
         * one.
         *
         * @param outer the outer rectangle
         * @param width the width of the image to draw inside the outer
         * rectangle
         * @param height the height of the image to draw inside the outer
         * rectangle
         * @return the point where the inner rectangle is centered in the outer
         * one.
         */
        private Point getCenterPosition(Rectangle outer, int width, int height) {
            var centeredY = outer.y;
            if (outer.getHeight() > height) {
                centeredY = (int) (outer.getCenterY() - height / 2.0);
            }
            var centeredX = outer.x;
            if (outer.getWidth() > width) {
                centeredX = (int) (outer.getCenterX() - width / 2.0);
            }
            return new Point(centeredX, centeredY);
        }

        private int getCenterY(Rectangle outer, int height) {
            var centeredY = outer.y;
            if (outer.getHeight() > height) {
                centeredY = (int) (outer.getCenterY() - height / 2.0);
            }
            return centeredY;
        }

        private int getCenterX(Rectangle outer, int width) {
            var centeredX = outer.x;
            if (outer.getWidth() > width) {
                centeredX = (int) (outer.getCenterX() - width / 2.0);
            }
            return centeredX;
        }

        private void setVisible(boolean b) {
            isVisible = b;
        }
    }
}
