/* 
 *  Copyright © 2024-2026 Eduardo Vindas.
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
import javax.swing.SwingWorker;
import java.awt.image.BufferedImage;
import java.util.function.Consumer;
import java.awt.event.ComponentEvent;
import java.awt.image.IndexColorModel;
import java.awt.event.ComponentAdapter;
import java.awt.geom.AffineTransform;
import com.aeongames.edi.utils.data.Pair;
import java.awt.image.AffineTransformOp;
import java.util.concurrent.ExecutionException;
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
 * A large image is slow to draw, so a thumbnail draws a smaller copy. {@link
 * #getImage()} always returns the complete one.
 *
 * @author Eduardo Vindas
 * @version 3
 */
public class ImagePreviewPanel extends javax.swing.JPanel {

    private static final String THUMBNAIL = "ImageView";
    private static final String DEFAULT_TITLE = "Image";
    /**
     * An image with 4 million pixels or more is considered heavy, and it could
     * take time to show. So it waits until the panel has its size.
     */
    private static final long HEAVY_IMAGE = 4000000;
    private final String previewTitle;
    private final CardLayout layout;
    /**
     * Who wants to know about a double click on the image. The hand cursor is
     * shown only if there is somebody.
     */
    private final HashSet<Consumer<Pair<String, BufferedImage>>> doubleClickConsumers = new LinkedHashSet<>(1);
    private final List<BaseBinder<?, ? extends JComponent>> statusBinds = new ArrayList<>(3);
    private BufferedImage imageToPreview = null;

    /**
     * Creates a panel with the title "Image", for the original image. It shows
     * "Loading" until {@link #setImage(BufferedImage, boolean)}.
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
     * Adds a listener for the double click on the image. It receives the title
     * and the complete image. From then on, the image shows the hand cursor.
     *
     * @param listener the listener to add
     * @return true if it was added, or false if it was already there
     */
    public boolean addDoubleClickListener(Consumer<Pair<String, BufferedImage>> listener) {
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
     * <p>
     * With HEAVY_IMAGE pixels or more, it shows "Loading" until the grid places
     * it. Then it has a size, and it can create the smaller copy.
     *
     * @param title the title to display
     * @param image the image to display
     */
    public ImagePreviewPanel(String title, BufferedImage image) {
        final var img = Objects.requireNonNull(image, "The provided image is null");
        previewTitle = Objects.requireNonNull(title, "The title of the thumbnail is required and cannot be null");
        var totalPixels = img.getWidth() * img.getHeight();
        if (totalPixels >= HEAVY_IMAGE) {
            //SetImage needs the size of this panel, and it is 0 until the grid places it. So this waits
            //for that moment, and it works only one time.
            addComponentListener(new ComponentAdapter() {
                @Override
                public void componentResized(ComponentEvent evt) {
                    if (getWidth() > 0 && getHeight() > 0) {
                        removeComponentListener(this);
                        setImage(imageToPreview);
                    }
                }
            });
        } else {
            imageToPreview = img;
        }
        initComponents();
        if (getLayout() instanceof CardLayout ly) {
            layout = ly;
        } else {
            layout = null;
        }
        if (imageToPreview != null) {
            layout.show(this, THUMBNAIL);
        } else {
            imageToPreview = img;
        }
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
     * @param keepOriginal true to draw the complete image. False to draw a
     * smaller copy if it is large, as {@link #setImage(BufferedImage)} does.
     */
    public final void setImage(BufferedImage img, boolean keepOriginal) {
        stopFollowingStatus();
        imageToPreview = img;
        if (keepOriginal) {
            imagePanel.setImage(imageToPreview);
            layout.show(this, THUMBNAIL);
            repaint();
        } else {
            setImage(img);
        }
    }

    /**
     * Shows an image. If it has 1.5 times the pixels of this panel or more,
     * another thread creates a smaller copy to draw.
     * <p>
     * Call it when this panel has a size. Without it the copy cannot be
     * created, and the panel continues to show "Loading".
     *
     * @param img the image to display
     */
    //TODO: we need to use the original reference and resize it, NOT copy the image, because
    //this approach might leak memory. It is OK if it takes longer.
    public final void setImage(BufferedImage img) {
        imageToPreview = img;
        var totalPixels = imageToPreview.getWidth() * imageToPreview.getHeight();
        var acceptable = this.getWidth() * this.getHeight() * 1.50;
        if (totalPixels >= acceptable) {
            new SwingWorker<BufferedImage, Void>() {
                @Override
                protected BufferedImage doInBackground() throws Exception {
                    double scaleX = (double) (ImagePreviewPanel.this.getWidth() * 1.50) / imageToPreview.getWidth();
                    double scaleY = (double) (ImagePreviewPanel.this.getHeight() * 1.50) / imageToPreview.getHeight();
                    BufferedImage tmp = scale(imageToPreview, Math.min(scaleX, scaleY), AffineTransformOp.TYPE_NEAREST_NEIGHBOR);
                    return tmp;
                }

                @Override
                protected void done() {
                    try {
                        var result = get();
                        imagePanel.setImage(result);
                        ImagePreviewPanel.this.layout.show(ImagePreviewPanel.this, THUMBNAIL);
                        ImagePreviewPanel.this.repaint();
                    } catch (ExecutionException | InterruptedException err) {
                    }
                }

            }.execute();
            //If the image has 1.5 times the pixels of this panel or more, scale it down to an
            //acceptable size, to draw it faster. The original image does not change.
        } else {
            imagePanel.setImage(imageToPreview);
            layout.show(this, THUMBNAIL);
            repaint();
        }
    }

    /**
     * Creates a copy with another size.
     *
     * @param before the image to copy. It does not change.
     * @param scale the new size, for example 0.5 for half of it.
     * @param type how the pixels are mixed, for example {@link
     * AffineTransformOp#TYPE_NEAREST_NEIGHBOR}.
     * @return the copy.
     */
    static BufferedImage scale(final BufferedImage before, final double scale, final int type) {
        int w = before.getWidth();
        int h = before.getHeight();
        int w2 = (int) (w * scale);
        int h2 = (int) (h * scale);
        //A new image does not have the palette of the other one, and it cannot be created for the
        //types that Java does not know.
        boolean canUseType = before.getType() != BufferedImage.TYPE_CUSTOM && !(before.getColorModel() instanceof IndexColorModel);
        BufferedImage after = new BufferedImage(w2, h2, canUseType ? before.getType() : BufferedImage.TYPE_INT_ARGB);
        AffineTransform scaleInstance = AffineTransform.getScaleInstance(scale, scale);
        AffineTransformOp scaleOp = new AffineTransformOp(scaleInstance, type);
        scaleOp.filter(before, after);
        return after;
    }

    /**
     * Returns the complete image, and not the smaller copy that is drawn.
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
        imagePanel = imageToPreview == null
        ? new ImagePanel()
        : new ImagePanel(imageToPreview);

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
            doubleClickConsumers.forEach(consumer -> consumer.accept(new Pair<>(previewTitle, imageToPreview)));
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
