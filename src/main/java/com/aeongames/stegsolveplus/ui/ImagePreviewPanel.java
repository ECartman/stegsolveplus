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
    private final String PreviewTitle;
    private final CardLayout Layout;
    /**
     * Who wants to know about a double click on the image. The hand cursor is
     * shown only if there is somebody.
     */
    private final HashSet<Consumer<Pair<String, BufferedImage>>> DoubleClickConsumers = new LinkedHashSet<>(1);
    private final List<BaseBinder<?, ? extends JComponent>> StatusBinds = new ArrayList<>(3);
    private BufferedImage ImageToPreview = null;

    /**
     * Creates a panel with the title "Image", for the original image. It shows
     * "Loading" until {@link #SetImage(BufferedImage, boolean)}.
     */
    public ImagePreviewPanel() {
        this(DEFAULT_TITLE);
    }

    /**
     * Creates a thumbnail for an image that is not ready. It keeps its place in
     * the grid, and shows "Loading" until {@link #SetImage(BufferedImage)}.
     *
     * @param Title the title to display
     */
    public ImagePreviewPanel(String Title) {
        PreviewTitle = Objects.requireNonNull(Title, "The title for the thumb is required and cannot be null");
        initComponents();
        if (getLayout() instanceof CardLayout ly) {
            Layout = ly;
        } else {
            Layout = null;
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
        if (DoubleClickConsumers.add(Objects.requireNonNull(listener, "listener cannot be Null"))) {
            //only the image receives the click, and it is not visible while it loads.
            ImagePreviewPanel.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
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
     * @param Title the title to display
     * @param Image the image to display
     */
    public ImagePreviewPanel(String Title, BufferedImage Image) {
        final var img = Objects.requireNonNull(Image, "The provided image is null");
        PreviewTitle = Objects.requireNonNull(Title, "The title for the thumb is required and cannot be null");
        var totalpix = img.getWidth() * img.getHeight();
        if (totalpix >= HEAVY_IMAGE) {
            //SetImage needs the size of this panel, and it is 0 until the grid places it.
            //so this waits for that moment, and it works only one time.
            addComponentListener(new ComponentAdapter() {
                @Override
                public void componentResized(ComponentEvent evt) {
                    if (getWidth() > 0 && getHeight() > 0) {
                        removeComponentListener(this);
                        SetImage(ImageToPreview);
                    }
                }
            });
        } else {
            ImageToPreview = img;
        }
        initComponents();
        if (getLayout() instanceof CardLayout ly) {
            Layout = ly;
        } else {
            Layout = null;
        }
        if (ImageToPreview != null) {
            Layout.show(this, THUMBNAIL);
        } else {
            ImageToPreview = img;
        }
    }

    /**
     * shows the status and the progress of the load, until there is an image or
     * an error.
     *
     * @param status the text of the current step
     * @param percent the progress from 0 to 100
     * @param unknown true while the percent is not known
     */
    public final void followStatus(PropertyPojo<String> status, PropertyPojo<Integer> percent, BooleanPropertyPojo unknown) {
        stopFollowingStatus();
        jLabel1.setText("Loading " + PreviewTitle);
        StatusBinds.add(new JLabelComponentBind(txtloading, status));
        StatusBinds.add(new JprogressComponentBind(jProgressBar1, percent));
        StatusBinds.add(new MCBoolProbarIndeterminate(jProgressBar1, unknown));
    }

    private void stopFollowingStatus() {
        StatusBinds.forEach(BaseBinder::unbind);
        StatusBinds.clear();
    }

    /**
     * the image will not come. so it stops to look like it is loading.
     *
     * @param details the text to show below the title
     */
    public final void showLoadError(String details) {
        stopFollowingStatus();
        jLabel1.setText("The image could not be loaded");
        txtloading.setText(details);
        jProgressBar1.setIndeterminate(false);
        jProgressBar1.setVisible(false);
    }

    /**
     * Shows an image, and stops to show the status of the load.
     *
     * @param img the image to display
     * @param KeepOriginal true to draw the complete image. False to draw a
     * smaller copy if it is large, as {@link #SetImage(BufferedImage)} does.
     */
    public final void SetImage(BufferedImage img, boolean KeepOriginal) {
        stopFollowingStatus();
        ImageToPreview = img;
        if (KeepOriginal) {
            ImagePreviewPanel.setImage(ImageToPreview);
            Layout.show(this, THUMBNAIL);
            repaint();
        } else {
            SetImage(img);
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
    //TODO:  we need to use The OG reference and resize it. NOT copy the image 
    //AS this approach might leak memory. is OK to take longer. 
    public final void SetImage(BufferedImage img) {
        ImageToPreview = img;
        var totalpix = ImageToPreview.getWidth() * ImageToPreview.getHeight();
        var acceptable = this.getWidth() * this.getHeight() * 1.50;
        if (totalpix >= acceptable) {
            new SwingWorker<BufferedImage, Void>() {
                @Override
                protected BufferedImage doInBackground() throws Exception {
                    double scalex = (double) (ImagePreviewPanel.this.getWidth() * 1.50) / ImageToPreview.getWidth();
                    double scaley = (double) (ImagePreviewPanel.this.getHeight() * 1.50) / ImageToPreview.getHeight();
                    BufferedImage tmp = scale(ImageToPreview, Math.min(scalex, scaley), AffineTransformOp.TYPE_NEAREST_NEIGHBOR);
                    return tmp;
                }

                @Override
                protected void done() {
                    try {
                        var result = get();
                        ImagePreviewPanel.setImage(result);
                        ImagePreviewPanel.this.Layout.show(ImagePreviewPanel.this, THUMBNAIL);
                        ImagePreviewPanel.this.repaint();
                    } catch (ExecutionException | InterruptedException err) {
                    }
                }

            }.execute();
            //if the image is  50%  or more than the size of this panel 
            //for sake of performance lets Scale the image down to our acceptable region
            //this also helps as the image will have its Raster untouch to be render.
        } else {
            ImagePreviewPanel.setImage(ImageToPreview);
            Layout.show(this, THUMBNAIL);
            repaint();
        }
    }

    /**
     * Creates a copy with another size.
     *
     * @param before the image to copy. It does not change.
     * @param scale the new size, for example 0.5 for the half.
     * @param type how the pixels are mixed, for example {@link
     * AffineTransformOp#TYPE_NEAREST_NEIGHBOR}.
     * @return the copy.
     */
    static BufferedImage scale(final BufferedImage before, final double scale, final int type) {
        int w = before.getWidth();
        int h = before.getHeight();
        int w2 = (int) (w * scale);
        int h2 = (int) (h * scale);
        //a new image does not have the palette of the other one. and it cannot be
        //created for the types that Java does not know.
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
        return ImageToPreview;
    }

    /**
     * This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always
     * regenerated by the Form Editor.
     */
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        LoadPanel = new com.aeongames.edi.utils.visual.panels.TranslucentPanel();
        txtloading = new RestrictedLabel(200);
        jProgressBar1 = new javax.swing.JProgressBar();
        jLabel1 = new javax.swing.JLabel();
        ImagThumbpanel = new com.aeongames.edi.utils.visual.panels.TranslucentPanel();
        jPanel1 = new javax.swing.JPanel();
        txtTitle = new javax.swing.JLabel();
        ImagePreviewPanel = ImageToPreview == null
        ? new ImagePanel()
        : new ImagePanel(ImageToPreview);

        setMinimumSize(new java.awt.Dimension(300, 270));
        setOpaque(false);
        setPreferredSize(new java.awt.Dimension(300, 300));
        setLayout(new java.awt.CardLayout());

        txtloading.setFont(new java.awt.Font(txtloading.getFont().getName(), 0, 15));
        txtloading.setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
        txtloading.setText(PreviewTitle);
        txtloading.setToolTipText("");

        jProgressBar1.setIndeterminate(true);

        jLabel1.setFont(new java.awt.Font(txtloading.getFont().getName(), 0, 15));
        jLabel1.setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
        jLabel1.setText("Loading");

        javax.swing.GroupLayout LoadPanelLayout = new javax.swing.GroupLayout(LoadPanel);
        LoadPanel.setLayout(LoadPanelLayout);
        LoadPanelLayout.setHorizontalGroup(
            LoadPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(LoadPanelLayout.createSequentialGroup()
                .addContainerGap()
                .addGroup(LoadPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(jProgressBar1, javax.swing.GroupLayout.DEFAULT_SIZE, 288, Short.MAX_VALUE)
                    .addComponent(txtloading, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(jLabel1, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                .addContainerGap())
        );
        LoadPanelLayout.setVerticalGroup(
            LoadPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(LoadPanelLayout.createSequentialGroup()
                .addContainerGap(53, Short.MAX_VALUE)
                .addComponent(jLabel1)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(txtloading, javax.swing.GroupLayout.PREFERRED_SIZE, 44, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(18, 18, 18)
                .addComponent(jProgressBar1, javax.swing.GroupLayout.PREFERRED_SIZE, 38, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addContainerGap(95, Short.MAX_VALUE))
        );

        add(LoadPanel, "Loading");

        ImagThumbpanel.setBackground(new java.awt.Color(255, 255, 255));
        ImagThumbpanel.setArcHeight(20);
        ImagThumbpanel.setArcWidth(20);

        jPanel1.setBorder(javax.swing.BorderFactory.createBevelBorder(javax.swing.border.BevelBorder.RAISED));

        txtTitle.setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
        txtTitle.setText(PreviewTitle);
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

        ImagePreviewPanel.setOpaque(false);
        ImagePreviewPanel.SetBackgroundPolicy(ImageScaleComponents.SCALE_ALWAYS);
        ImagePreviewPanel.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mouseClicked(java.awt.event.MouseEvent evt) {
                ImagePreviewPanelMouseClicked(evt);
            }
        });
        ImagePreviewPanel.addComponentListener(new java.awt.event.ComponentAdapter() {
            public void componentResized(java.awt.event.ComponentEvent evt) {
                ImagePreviewPanelComponentResized(evt);
            }
        });

        javax.swing.GroupLayout ImagePreviewPanelLayout = new javax.swing.GroupLayout(ImagePreviewPanel);
        ImagePreviewPanel.setLayout(ImagePreviewPanelLayout);
        ImagePreviewPanelLayout.setHorizontalGroup(
            ImagePreviewPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGap(0, 0, Short.MAX_VALUE)
        );
        ImagePreviewPanelLayout.setVerticalGroup(
            ImagePreviewPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGap(0, 235, Short.MAX_VALUE)
        );

        javax.swing.GroupLayout ImagThumbpanelLayout = new javax.swing.GroupLayout(ImagThumbpanel);
        ImagThumbpanel.setLayout(ImagThumbpanelLayout);
        ImagThumbpanelLayout.setHorizontalGroup(
            ImagThumbpanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(jPanel1, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
            .addComponent(ImagePreviewPanel, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
        );
        ImagThumbpanelLayout.setVerticalGroup(
            ImagThumbpanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(ImagThumbpanelLayout.createSequentialGroup()
                .addComponent(jPanel1, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(0, 0, 0)
                .addComponent(ImagePreviewPanel, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );

        add(ImagThumbpanel, "ImageView");
    }// </editor-fold>//GEN-END:initComponents

    private void ImagePreviewPanelMouseClicked(java.awt.event.MouseEvent evt) {//GEN-FIRST:event_ImagePreviewPanelMouseClicked
        //there is nothing to open until the image is loaded.
        if (evt.getClickCount() >= 2 && ImageToPreview != null) {
            evt.consume();
            DoubleClickConsumers.forEach(consumer -> consumer.accept(new Pair<>(PreviewTitle, ImageToPreview)));
        }
    }//GEN-LAST:event_ImagePreviewPanelMouseClicked

    private void ImagePreviewPanelComponentResized(java.awt.event.ComponentEvent evt) {//GEN-FIRST:event_ImagePreviewPanelComponentResized
        //TO CONSIDER if the Resize is Major. Recalculate or create a new copy of the thumbnail for the ImagePanel
    }//GEN-LAST:event_ImagePreviewPanelComponentResized


    // Variables declaration - do not modify//GEN-BEGIN:variables
    private com.aeongames.edi.utils.visual.panels.TranslucentPanel ImagThumbpanel;
    private com.aeongames.edi.utils.visual.panels.ImagePanel ImagePreviewPanel;
    private com.aeongames.edi.utils.visual.panels.TranslucentPanel LoadPanel;
    private javax.swing.JLabel jLabel1;
    private javax.swing.JPanel jPanel1;
    private javax.swing.JProgressBar jProgressBar1;
    private javax.swing.JLabel txtTitle;
    private javax.swing.JLabel txtloading;
    // End of variables declaration//GEN-END:variables
}
