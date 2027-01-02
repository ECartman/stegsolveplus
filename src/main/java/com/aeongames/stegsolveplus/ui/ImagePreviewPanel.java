/* 
 *  Copyright © 2024-2027 Eduardo Vindas.
 *  
 *  This Source Code Form is subject to the terms of the Mozilla Public
 *  License, v. 2.0. If a copy of the MPL was not distributed with this
 *  file, You can obtain one at https://mozilla.org/MPL/2.0/.
 * 
 */
package com.aeongames.stegsolveplus.ui;

import java.util.List;
import java.awt.Cursor;
import java.util.HashSet;
import java.util.Objects;
import java.util.ArrayList;
import java.awt.CardLayout;
import java.util.LinkedHashSet;
import javax.swing.JComponent;
import java.awt.image.BufferedImage;
import java.util.function.Consumer;
import java.awt.event.ComponentEvent;
import java.awt.event.ComponentAdapter;
import com.aeongames.edi.utils.pojo.PropertyPojo;
import com.aeongames.edi.utils.visual.link.BaseBinder;
import com.aeongames.edi.utils.visual.RestrictedLabel;
import com.aeongames.edi.utils.pojo.BooleanPropertyPojo;
import com.aeongames.edi.utils.visual.panels.ImagePanel;
import com.aeongames.edi.utils.visual.ImageScaleComponents;
import com.aeongames.edi.utils.visual.link.JLabelComponentBind;
import com.aeongames.edi.utils.visual.link.JprogressComponentBind;
import com.aeongames.edi.utils.visual.link.MCBoolProbarIndeterminate;

/**
 * A panel with a title and an image. It shows "Loading" until there is an
 * image. It is used for each thumbnail, and also for the original image.
 * <p>
 * The image of a thumbnail is small. A double click gives only the title, and the
 * listener creates the complete image.
 *
 * @author Eduardo Vindas
 * @version 3
 */
public class ImagePreviewPanel extends javax.swing.JPanel {

    private static final String THUMBNAIL = "ImageView";
    private static final String DEFAULT_TITLE = "Image";
    private final String previewTitle;
    private final CardLayout layout;
    /**
     * Who wants to know about a double click on the image. The hand cursor is
     * shown only if there is somebody.
     */
    private final HashSet<Consumer<String>> doubleClickConsumers = new LinkedHashSet<>(1);
    private final List<BaseBinder<?, ? extends JComponent>> statusBinds = new ArrayList<>(3);
    private BufferedImage imageToPreview = null;

    /**
     * Creates a panel with the title "Image", for the original image. It shows
     * "Loading" until {@link #setImage(BufferedImage)}.
     */
    public ImagePreviewPanel() {
        this(DEFAULT_TITLE);
    }

    /**
     * Creates a thumbnail for an image that is not ready. It keeps its place in
     * the grid, and shows "Loading" until {@link #setImage(BufferedImage)}.
     *
     * @param title the title to display
     */
    public ImagePreviewPanel(String title) {
        previewTitle = Objects.requireNonNull(title, "The title of the thumbnail is required and cannot be null");
        initComponents();
        if (getLayout() instanceof CardLayout ly) {
            layout = ly;
        } else {
            layout = null;
        }
    }

    /**
     * Adds a listener for the double click on the image. It receives the title.
     * From then on, the image shows the hand cursor.
     *
     * @param listener the listener to add
     * @return true if it was added, or false if it was already there
     */
    public boolean addDoubleClickListener(Consumer<String> listener) {
        if (doubleClickConsumers.add(Objects.requireNonNull(listener, "The listener cannot be null"))) {
            //Only the image receives the click, and it is not visible while it loads.
            imagePanel.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            return true;
        }
        return false;
    }

    /**
     * Creates a thumbnail for an image that is ready. It is for the results
     * that have no place in the grid yet, because their names are not known
     * before the analysis.
     *
     * @param title the title to display
     * @param image the image to display
     */
    public ImagePreviewPanel(String title, BufferedImage image) {
        this(title);
        setImage(Objects.requireNonNull(image, "The provided image is null"));
    }

    /**
     * Shows the status and the progress of the load, until there is an image or
     * an error.
     *
     * @param status the text of the current step
     * @param percent the progress from 0 to 100
     * @param unknown true while the percentage is not known
     */
    public final void followStatus(PropertyPojo<String> status, PropertyPojo<Integer> percent, BooleanPropertyPojo unknown) {
        stopFollowingStatus();
        jLabel1.setText("Loading " + previewTitle);
        statusBinds.add(new JLabelComponentBind(txtLoading, status));
        statusBinds.add(new JprogressComponentBind(jProgressBar1, percent));
        statusBinds.add(new MCBoolProbarIndeterminate(jProgressBar1, unknown));
    }

    private void stopFollowingStatus() {
        statusBinds.forEach(BaseBinder::unbind);
        statusBinds.clear();
    }

    /**
     * The image will not come, so the panel stops looking like it is loading.
     *
     * @param details the text to show below the title
     */
    public final void showLoadError(String details) {
        stopFollowingStatus();
        jLabel1.setText("The image could not be loaded");
        txtLoading.setText(details);
        jProgressBar1.setIndeterminate(false);
        jProgressBar1.setVisible(false);
    }

    /**
     * Shows an image, and stops showing the status of the load.
     *
     * @param img the image to display
     */
    public final void setImage(BufferedImage img) {
        stopFollowingStatus();
        imageToPreview = img;
        imagePanel.setImage(img);
        layout.show(this, THUMBNAIL);
        repaint();
    }

    /**
     * Returns the image that is shown.
     *
     * @return the image, or null if it is not loaded yet.
     */
    public BufferedImage getImage() {
        return imageToPreview;
    }

    /**
     * This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always
     * regenerated by the Form Editor.
     */
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        loadPanel = new com.aeongames.edi.utils.visual.panels.TranslucentPanel();
        txtLoading = new RestrictedLabel(200);
        jProgressBar1 = new javax.swing.JProgressBar();
        jLabel1 = new javax.swing.JLabel();
        thumbnailPanel = new com.aeongames.edi.utils.visual.panels.TranslucentPanel();
        jPanel1 = new javax.swing.JPanel();
        txtTitle = new javax.swing.JLabel();
        imagePanel = new ImagePanel();

        setMinimumSize(new java.awt.Dimension(300, 270));
        setOpaque(false);
        setPreferredSize(new java.awt.Dimension(300, 300));
        setLayout(new java.awt.CardLayout());

        txtLoading.setFont(new java.awt.Font(txtLoading.getFont().getName(), 0, 15));
        txtLoading.setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
        txtLoading.setText(previewTitle);
        txtLoading.setToolTipText("");

        jProgressBar1.setIndeterminate(true);

        jLabel1.setFont(new java.awt.Font(txtLoading.getFont().getName(), 0, 15));
        jLabel1.setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
        jLabel1.setText("Loading");

        javax.swing.GroupLayout loadPanelLayout = new javax.swing.GroupLayout(loadPanel);
        loadPanel.setLayout(loadPanelLayout);
        loadPanelLayout.setHorizontalGroup(
            loadPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(loadPanelLayout.createSequentialGroup()
                .addContainerGap()
                .addGroup(loadPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(jProgressBar1, javax.swing.GroupLayout.DEFAULT_SIZE, 288, Short.MAX_VALUE)
                    .addComponent(txtLoading, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(jLabel1, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                .addContainerGap())
        );
        loadPanelLayout.setVerticalGroup(
            loadPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(loadPanelLayout.createSequentialGroup()
                .addContainerGap(53, Short.MAX_VALUE)
                .addComponent(jLabel1)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(txtLoading, javax.swing.GroupLayout.PREFERRED_SIZE, 44, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(18, 18, 18)
                .addComponent(jProgressBar1, javax.swing.GroupLayout.PREFERRED_SIZE, 38, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addContainerGap(95, Short.MAX_VALUE))
        );

        add(loadPanel, "Loading");

        thumbnailPanel.setBackground(new java.awt.Color(255, 255, 255));
        thumbnailPanel.setArcHeight(20);
        thumbnailPanel.setArcWidth(20);

        jPanel1.setBorder(javax.swing.BorderFactory.createBevelBorder(javax.swing.border.BevelBorder.RAISED));

        txtTitle.setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
        txtTitle.setText(previewTitle);
        txtTitle.setCursor(new java.awt.Cursor(java.awt.Cursor.DEFAULT_CURSOR));

        javax.swing.GroupLayout jPanel1Layout = new javax.swing.GroupLayout(jPanel1);
        jPanel1.setLayout(jPanel1Layout);
        jPanel1Layout.setHorizontalGroup(
            jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(txtTitle, javax.swing.GroupLayout.DEFAULT_SIZE, 296, Short.MAX_VALUE)
        );
        jPanel1Layout.setVerticalGroup(
            jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(txtTitle, javax.swing.GroupLayout.Alignment.TRAILING, javax.swing.GroupLayout.DEFAULT_SIZE, 31, Short.MAX_VALUE)
        );

        imagePanel.setOpaque(false);
        imagePanel.setBackgroundPolicy(ImageScaleComponents.SCALE_ALWAYS);
        imagePanel.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mouseClicked(java.awt.event.MouseEvent evt) {
                imagePanelMouseClicked(evt);
            }
        });
        imagePanel.addComponentListener(new java.awt.event.ComponentAdapter() {
            public void componentResized(java.awt.event.ComponentEvent evt) {
                imagePanelComponentResized(evt);
            }
        });

        javax.swing.GroupLayout imagePanelLayout = new javax.swing.GroupLayout(imagePanel);
        imagePanel.setLayout(imagePanelLayout);
        imagePanelLayout.setHorizontalGroup(
            imagePanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGap(0, 0, Short.MAX_VALUE)
        );
        imagePanelLayout.setVerticalGroup(
            imagePanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGap(0, 235, Short.MAX_VALUE)
        );

        javax.swing.GroupLayout thumbnailPanelLayout = new javax.swing.GroupLayout(thumbnailPanel);
        thumbnailPanel.setLayout(thumbnailPanelLayout);
        thumbnailPanelLayout.setHorizontalGroup(
            thumbnailPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(jPanel1, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
            .addComponent(imagePanel, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
        );
        thumbnailPanelLayout.setVerticalGroup(
            thumbnailPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(thumbnailPanelLayout.createSequentialGroup()
                .addComponent(jPanel1, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(0, 0, 0)
                .addComponent(imagePanel, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );

        add(thumbnailPanel, "ImageView");
    }// </editor-fold>//GEN-END:initComponents

    private void imagePanelMouseClicked(java.awt.event.MouseEvent evt) {//GEN-FIRST:event_imagePanelMouseClicked
        //There is nothing to open until the image is loaded.
        if (evt.getClickCount() >= 2 && imageToPreview != null) {
            evt.consume();
            doubleClickConsumers.forEach(consumer -> consumer.accept(previewTitle));
        }
    }//GEN-LAST:event_imagePanelMouseClicked

    private void imagePanelComponentResized(java.awt.event.ComponentEvent evt) {//GEN-FIRST:event_imagePanelComponentResized
        //TO CONSIDER: if the size changes a lot, calculate or create a new copy of the thumbnail
        //for the ImagePanel.
    }//GEN-LAST:event_imagePanelComponentResized


    // Variables declaration - do not modify//GEN-BEGIN:variables
    private com.aeongames.edi.utils.visual.panels.TranslucentPanel thumbnailPanel;
    private com.aeongames.edi.utils.visual.panels.ImagePanel imagePanel;
    private com.aeongames.edi.utils.visual.panels.TranslucentPanel loadPanel;
    private javax.swing.JLabel jLabel1;
    private javax.swing.JPanel jPanel1;
    private javax.swing.JProgressBar jProgressBar1;
    private javax.swing.JLabel txtTitle;
    private javax.swing.JLabel txtLoading;
    // End of variables declaration//GEN-END:variables
}
