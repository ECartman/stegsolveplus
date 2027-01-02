/*
 * Copyright © 2024-2027 Eduardo Vindas.
 * 
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package com.aeongames.stegsolveplus.ui;

import javax.swing.KeyStroke;
import java.awt.event.KeyEvent;
import java.awt.event.InputEvent;
import java.net.URL;
import java.util.List;
import java.awt.Image;
import java.util.Objects;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;
import java.nio.file.Path;
import java.nio.file.Files;
import java.io.IOException;
import java.util.function.Consumer;
import java.awt.image.BufferedImage;
import com.aeongames.edi.utils.data.Pair;
import java.beans.PropertyChangeListener;
import com.aeongames.edi.utils.error.ErrorData;
import com.aeongames.edi.utils.visual.tabs.Tab;
import com.aeongames.edi.utils.visual.tabs.TabStatus;
import com.aeongames.edi.utils.visual.tabs.TabHeader;
import com.aeongames.edi.utils.visual.panels.ImagePanel;
import com.aeongames.edi.utils.visual.ImageScaleComponents;
import com.aeongames.edi.utils.visual.panels.ErrorGlassPane;
import com.aeongames.stegsolveplus.StegnoTools.StegnoAnalyzer;

/**
 *
 * @author Eduardo Vindas
 */
public class InvestigationTab extends Tab {

    public final class ChangeProperties {

        public static final String BUSY = "BUSY";
    }
    private boolean isBusy = false;
    private final StegnoAnalyzer analyst;
    private HashMap<String, ImagePreviewPanel> thumbsReferences;
    private final Consumer<String> thumbClickListener;
    /**
     * The titles of the views that are being created. They will open soon.
     */
    private final Set<String> openingViews = new HashSet<>();
    private boolean isClosed = false;
    /**
     * How many parts of the analysis are still working. The tab is busy until
     * the views and the text end.
     */
    private int pendingParts = 0;
    private boolean isTextRead = false;
    /**
     * The error of the text, or null if there is none.
     */
    private Throwable textError;
    private final InvestigationModel linkingPojo;

    /**
     * Creates new form InvestigationTab.
     * <strong>We assume that {@code filePath} is NOT null and that the file can
     * be read.</strong> The caller must check it before calling this
     * constructor. Otherwise, the analysis might fail.
     *
     * @param filePath the path of the file to analyze. We assume that it is not
     * null.
     */
    public InvestigationTab(Path filePath) {
        filePath = Objects.requireNonNull(filePath, "The provided path is null");
        initComponents();
        linkingPojo = createModel();
        setTitleInternal(filePath);
        thumbClickListener = this::openView;
        analyst = new StegnoAnalyzer(filePath);
        analyst.setLinkingPojo(linkingPojo);
        prepareAnalysis();

    }

    public InvestigationTab(URL link) {
        link = Objects.requireNonNull(link, "The provided link is null");
        initComponents();
        linkingPojo = createModel();
        setTitleInternal(link);
        thumbClickListener = this::openView;
        analyst = new StegnoAnalyzer(link);
        analyst.setLinkingPojo(linkingPojo);
        prepareAnalysis();
    }

    /**
     * @param name the title of this tab.
     * @param fileData the complete image file, for example a decoded text.
     */
    public InvestigationTab(String name, byte[] fileData) {
        this(name, new StegnoAnalyzer(name, fileData));
    }

    /**
     * @param name the title of this tab.
     * @param pixels the image, if there is no file and no link.
     */
    public InvestigationTab(String name, BufferedImage pixels) {
        this(name, new StegnoAnalyzer(name, pixels));
    }

    private InvestigationTab(String name, StegnoAnalyzer source) {
        initComponents();
        linkingPojo = createModel();
        pFooter.setFooterText(String.format("Loading: %s", name));
        setInternalTitle(name);
        thumbClickListener = this::openView;
        analyst = source;
        analyst.setLinkingPojo(linkingPojo);
        prepareAnalysis();
    }

    /**
     * Connects the components of this tab with the data of the analysis. It is
     * the same for a file and for a link.
     */
    private InvestigationModel createModel() {
        var model = new InvestigationModel();
        model.linkMetadataComponent(txtMetadata);
        model.linkFirstFileText(txtFileText01);
        model.linkSecondFileText(txtFileText02);
        //TODO: model.linkCharsetLabelfirst(txtcharset01);
        //TODO: model.linkCharsetLabelSecond(txtcharset02);
        model.setStatusBarTextPojo(pFooter.getStatusBarPojo());
        model.setProgressPojos(pFooter.getProgressPojo(), pFooter.getIndeterminatePojo());
        originalImage.followStatus(pFooter.getStatusBarPojo(), pFooter.getProgressPojo(), pFooter.getIndeterminatePojo());
        return model;
    }

    /**
     * Opens a view in its own tab. If it is already open, it shows that tab.
     * Only the small preview is in memory, so another thread creates the complete
     * view. Its memory is free again when the user closes its tab.
     */
    private void openView(String title) {
        int openIndex = analysisTabs.indexOfTab(title);
        if (openIndex >= 0) {
            analysisTabs.setSelectedIndex(openIndex);
            return;
        }
        if (!openingViews.add(title)) {
            return;
        }
        pFooter.setFooterText(String.format("Opening: %s", title));
        analyst.createLargeView(title, image -> {
            openingViews.remove(title);
            if (!isClosed) {
                addViewTab(title, image);
                pFooter.setFooterText(String.format("Opened: %s", title));
            }
        }, error -> {
            openingViews.remove(title);
            pFooter.setFooterText(String.format("%s cannot be opened. %s", title, describe(error)));
        });
    }

    private void addViewTab(String title, BufferedImage image) {
        var closeComponent = new TabHeader(analysisTabs);
        var imagePanel = new ImagePanel(image);
        imagePanel.setBackgroundPolicy(ImageScaleComponents.SCALE_ALWAYS);
        imagePanel.smoothWhenScale(false);
        analysisTabs.addTab(title, imagePanel);
        analysisTabs.setTabComponentAt(analysisTabs.getTabCount() - 1, closeComponent);
        analysisTabs.setSelectedIndex(analysisTabs.getTabCount() - 1);
        //Update the information of the component.
        closeComponent.update(analysisTabs.getTabCount() - 1);
    }

    private static String describe(Throwable error) {
        if (error instanceof OutOfMemoryError) {
            return "There is not enough memory.";
        }
        //The message alone can be only the name of a server, or nothing.
        return error.getMessage() == null ? error.getClass().getSimpleName()
                : String.format("%s: %s", error.getClass().getSimpleName(), error.getMessage());
    }

    private Consumer<List<Pair<String, BufferedImage>>> getCallback() {
        return (views) -> {
            if (analyst.isCancelled()) {
                //If the task was cancelled, *this* UI is no longer valid, so stop here.
                return;
            }
            if (views == null && analyst.isDone()) {
                showError("Error in the analysis.");
                finishPart();
                return;
            } else if (views == null || (views.isEmpty() && !analyst.isDone())) {
                return;//Null or empty was received, so there is nothing to do.
            }
            for (var pair : views) {
                var preview = thumbsReferences.get(pair.left());
                if (preview == null) {
                    //This is a thumbnail that does not need a specific order, so it can be added at the end of
                    //the list.
                    preview = new ImagePreviewPanel(pair.left(), pair.right());
                    preview.addDoubleClickListener(thumbClickListener);
                    thumbsReferences.put(pair.left(), preview);
                    thumbGridPanel.add(preview);
                }
                //Note: after this point, use preview and not thumbsReferences.
                if (preview.getImage() == null) {
                    preview.setImage(pair.right());
                }
                //Redundant:
                //preview.repaint();
            }
            views.clear();
            thumbGridPanel.invalidate();
            thumbGridPanel.repaint();
            InvestigationTab.this.repaint();
            //After an error some views can still arrive. The last call, with null, shows the error.
            if (analyst.isDone() && analyst.exceptionNow() == null) {
                finishPart();
            }
        };
    }

    /**
     * Shows the error instead of the images.
     */
    private void showError(String title) {
        var error = analyst.exceptionNow();
        var description = describe(error);
        thumbGridPanel.setLayout(null);
        thumbGridPanel.removeAll();
        var err = new ErrorGlassPane(new ErrorData(title, description, error),
                ignored -> close(true));
        thumbGridPanel.add(err);
        thumbGridPanel.setLayout(new javax.swing.BoxLayout(thumbGridPanel, javax.swing.BoxLayout.PAGE_AXIS));
        err.setVisible(true);
        thumbGridPanel.invalidate();
        thumbGridPanel.repaint();
        showErrorInFooter(error);
    }

    private void showErrorInFooter(Throwable error) {
        pFooter.setFooterText(String.format("The analysis finished with errors. %s", describe(error)));
    }

    /**
     * @return true if there is an image to analyze. If not, the footer says
     * why.
     */
    private boolean isImageReady() {
        if (analyst.isImageReady()) {
            return true;
        }
        pFooter.setFooterText(analyst.isLoadFinished() ? "There is no image to analyze." : "The image is not loaded yet. Please wait and try again.");
        return false;
    }

    private Consumer<BufferedImage> getImageLoadCallback() {
        return (image) -> {
            if (analyst.isCancelled()) {
                //If the task was cancelled, *this* UI is no longer valid, so stop here.
                return;
            }
            if (image == null) {
                analysisTabs.setEnabledAt(1, true);
                analysisTabs.setSelectedIndex(1);
                originalImage.showLoadError("The details are in the Transformations tab.");
                showError("Error loading the file.");
                setAvailable();
                return;
            }
            setAvailable();
            originalImage.setImage(image);
        };
    }

    public boolean isAnalyzing(Path otherFile) {
        if (otherFile == null) {
            return false;
        }
        var path = analyst.getFilePath();
        if (path != null) {
            path = path.toAbsolutePath();
            otherFile = otherFile.toAbsolutePath();
            boolean result = false;
            try {
                result = Files.isSameFile(path, otherFile);
            } catch (IOException ex) {
            }
            return result;
        } else {
            return otherFile.toAbsolutePath().toString().equals(analyst.getAnalysisSource());
        }
    }

    public boolean isAnalyzing(URL otherFile) {
        return otherFile.toString().equals(analyst.getAnalysisSource());
    }

    /**
     * @return the file or the text of the link, or null if the image has none.
     */
    public Object getImageResource() {
        if (!analyst.hasLocation()) {
            pFooter.setFooterText("This image has no file and no link to open.");
            return null;
        }
        var path = analyst.getFilePath();
        if (path != null) {
            return path;
        }
        return analyst.getAnalysisSource();
    }

    private void prepareAnalysis() {
        List<String> names = StegnoAnalyzer.getAnalysisTransformationNames();
        thumbsReferences = new HashMap<>(names.size());
        for (String name : names) {
            var preview = new ImagePreviewPanel(name);
            preview.addDoubleClickListener(thumbClickListener);
            thumbsReferences.put(name, preview);
            thumbGridPanel.add(preview);
        }
        analysisTabs.setEnabledAt(1, false);
        //This box cannot be edited. Without this, it blocks the Ctrl+V of the menu.
        txtMetadata.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_V, InputEvent.CTRL_DOWN_MASK), "none");
    }

    /**
     * Creates the views and reads the text of the file, both at the same time.
     * The views are shown when they are ready, and do not wait for the text. If
     * one part was already completed, it is not repeated.
     */
    public void startAnalysis() {
        if (!isImageReady() || isBusy) {
            return;
        }
        boolean needsViews = !analyst.isDone();
        boolean needsText = analyst.hasFileData() && !isTextRead;
        if (!needsViews && !needsText) {
            return;
        }
        pendingParts = (needsViews ? 1 : 0) + (needsText ? 1 : 0);
        textError = null;
        pFooter.setFooterText(String.format("Analyzing: %s", analyst.getSourceName()));
        setBusy();
        if (needsViews) {
            analyst.runTransformations(getCallback());
            analysisTabs.setEnabledAt(1, true);
        }
        if (needsText) {
            //If the text failed before, it can have a part of it.
            txtFileText01.setText("");
            txtFileText02.setText("");
            analyst.runTextAnalysis(error -> {
                isTextRead = error == null;
                textError = error;
                finishPart();
            });
        }
    }

    /**
     * Called when the views or the text end, also with an error. After the last
     * one, the tab is ready again.
     */
    private void finishPart() {
        if (isClosed || --pendingParts > 0) {
            return;
        }
        if (analyst.exceptionNow() != null) {
            showErrorInFooter(analyst.exceptionNow());
        } else if (textError != null) {
            pFooter.setFooterText(String.format("The views are ready, but the text of the file cannot be read. %s", describe(textError)));
        } else {
            pFooter.setFooterText(String.format("The analysis finished: %s", analyst.getSourceName()));
        }
        setAvailable();
    }

    public void addBusyListener(PropertyChangeListener listener) {
        addPropertyChangeListener(ChangeProperties.BUSY, listener);
    }

    /**
     * Sets the title of this tab to the name of the file. If the name is too
     * long, it is cut to about 20 characters.
     *
     * @param filePath the file that gives the title.
     */
    private void setTitleInternal(Path filePath) {
        var fileName = filePath.getFileName().toString().strip();
        pFooter.setFooterText(String.format("Loading the file: %s", fileName));
        var extension = fileName;
        if (Objects.nonNull(fileName) && fileName.length() > 20) {
            var startExtensionIndex = fileName.lastIndexOf('.');
            if (startExtensionIndex >= 0) {
                extension = fileName.substring(startExtensionIndex + 1);
            }
            //We want something like <truncated name>...<extension>, with 20 characters or less. A long
            //extension might be a problem, but we assume that images rarely have an extension longer
            //than .XXXX. The 3 dots of the ellipsis leave 17 characters.
            int limit = 20 - 3 - (extension.length());
            //If the limit is 0 or less, cut the complete file name, and do not add the extension.
            if (limit <= 0) {
                fileName = fileName.substring(0, 20);
            } else {
                fileName = String.format("%s...%s", fileName.substring(0, limit), extension);
            }
        }
        setInternalTitle(fileName);
    }

    private void setTitleInternal(URL link) {
        //We assume that the link is not null. If it is, a check is missing before this point.
        var fileName = link.getPath();//Link.getFile();
        fileName = fileName.substring(fileName.lastIndexOf('/') + 1).strip();
        if (fileName.isEmpty()) {
            //A link like https://example.com/ has no file name.
            fileName = link.getHost();
        }
        pFooter.setFooterText(String.format("Loading the link: %s", link.toString()));
        var extension = fileName;
        if (fileName != null && fileName.length() > 20) {
            var startExtensionIndex = fileName.lastIndexOf('.');//Get the file type.
            if (startExtensionIndex >= 0) {
                //Remove the dot.
                extension = fileName.substring(startExtensionIndex + 1);
            }
            //We want something like <truncated name>...<extension>, with 20 characters or less. A long
            //extension might be a problem, but we assume that images rarely have an extension longer
            //than .XXXX. The 3 dots of the ellipsis leave 17 characters.
            int limit = 20 - 3 - (extension.length());
            //If the limit is 0 or less, cut the complete file name, and do not add the extension.
            if (limit <= 0) {
                fileName = fileName.substring(0, 20);
            } else {
                fileName = String.format("%s...%s", fileName.substring(0, limit), extension);
            }
        }
        setInternalTitle(fileName);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean close(boolean force) {
        isClosed = true;
        if (!analyst.isDone() && !analyst.isCancelled()) {
            analyst.stopAnalysis();
        }
        if (!force) {
            System.gc();
        }
        setAvailable();
        return true;
    }

    @Override
    protected void setBusy() {
        setCursorBusy();
        var oldState = isBusy;
        isBusy = true;
        setStatus(TabStatus.WORKING);
        pFooter.setProgressIndeterminate();
        firePropertyChange(ChangeProperties.BUSY, oldState, isBusy);
    }

    @Override
    protected void setAvailable() {
        var oldState = isBusy;
        isBusy = false;
        //The error of the load or of the analysis stays visible, so its sign stays too.
        setStatus(analyst.exceptionNow() == null && textError == null ? TabStatus.READY : TabStatus.ERROR);
        pFooter.setProgress(0);
        firePropertyChange(ChangeProperties.BUSY, oldState, isBusy);
        clearCursor();
    }

    public boolean isBusy() {
        return isBusy;
    }

    /**
     * This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always
     * regenerated by the Form Editor.
     */
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        jPanel2 = new javax.swing.JPanel();
        analysisTabs = new com.aeongames.edi.utils.visual.tabs.JImageTabPane();
        originalImage = new com.aeongames.stegsolveplus.ui.ImagePreviewPanel();
        transformPanel = new javax.swing.JPanel();
        jScrollPane1 = new javax.swing.JScrollPane();
        thumbGridPanel = new javax.swing.JPanel();
        imgInfoPanel = new javax.swing.JPanel();
        jScrollPane2 = new javax.swing.JScrollPane();
        txtMetadata = new com.aeongames.edi.utils.visual.TranslucentTextArea();
        jScrollPane3 = new javax.swing.JScrollPane();
        txtFileText01 = new com.aeongames.edi.utils.visual.TranslucentTextArea();
        jLabel1 = new javax.swing.JLabel();
        txtCharset01 = new javax.swing.JLabel();
        txtCharset02 = new javax.swing.JLabel();
        jScrollPane4 = new javax.swing.JScrollPane();
        txtFileText02 = new com.aeongames.edi.utils.visual.TranslucentTextArea();
        jLabel2 = new javax.swing.JLabel();
        pFooter = new com.aeongames.stegsolveplus.ui.Footer();

        addComponentListener(new java.awt.event.ComponentAdapter() {
            public void componentShown(java.awt.event.ComponentEvent evt) {
                formComponentShown(evt);
            }
        });

        analysisTabs.addTab("Original Image", new javax.swing.ImageIcon(getClass().getResource("/com/aeongames/stegsolveplus/ui/image.png")), originalImage); // NOI18N

        transformPanel.setOpaque(false);

        jScrollPane1.setOpaque(false);
        jScrollPane1.getVerticalScrollBar().setUnitIncrement(25);

        thumbGridPanel.setLayout(new java.awt.GridLayout(0, 3));
        jScrollPane1.setViewportView(thumbGridPanel);

        javax.swing.GroupLayout transformPanelLayout = new javax.swing.GroupLayout(transformPanel);
        transformPanel.setLayout(transformPanelLayout);
        transformPanelLayout.setHorizontalGroup(
            transformPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(jScrollPane1, javax.swing.GroupLayout.DEFAULT_SIZE, 781, Short.MAX_VALUE)
        );
        transformPanelLayout.setVerticalGroup(
            transformPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(jScrollPane1, javax.swing.GroupLayout.DEFAULT_SIZE, 446, Short.MAX_VALUE)
        );

        analysisTabs.addTab("Transformations", new javax.swing.ImageIcon(getClass().getResource("/com/aeongames/stegsolveplus/ui/color.png")), transformPanel, ""); // NOI18N

        txtMetadata.setEditable(false);
        txtMetadata.setColumns(20);
        txtMetadata.setRows(5);
        jScrollPane2.setViewportView(txtMetadata);

        txtFileText01.setColumns(20);
        txtFileText01.setRows(5);
        jScrollPane3.setViewportView(txtFileText01);

        jLabel1.setText("File as Text: ");

        txtCharset01.setText("Single Byte Characters");

        txtCharset02.setText("Wide Characters");

        txtFileText02.setColumns(20);
        txtFileText02.setRows(5);
        jScrollPane4.setViewportView(txtFileText02);

        jLabel2.setText("File as Text: ");

        javax.swing.GroupLayout imgInfoPanelLayout = new javax.swing.GroupLayout(imgInfoPanel);
        imgInfoPanel.setLayout(imgInfoPanelLayout);
        imgInfoPanelLayout.setHorizontalGroup(
            imgInfoPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(imgInfoPanelLayout.createSequentialGroup()
                .addContainerGap()
                .addGroup(imgInfoPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(jScrollPane2, javax.swing.GroupLayout.DEFAULT_SIZE, 769, Short.MAX_VALUE)
                    .addComponent(jScrollPane3)
                    .addComponent(jScrollPane4)
                    .addGroup(imgInfoPanelLayout.createSequentialGroup()
                        .addGroup(imgInfoPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addGroup(imgInfoPanelLayout.createSequentialGroup()
                                .addComponent(jLabel1)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                .addComponent(txtCharset01, javax.swing.GroupLayout.PREFERRED_SIZE, 120, javax.swing.GroupLayout.PREFERRED_SIZE))
                            .addGroup(imgInfoPanelLayout.createSequentialGroup()
                                .addComponent(jLabel2)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                .addComponent(txtCharset02, javax.swing.GroupLayout.PREFERRED_SIZE, 120, javax.swing.GroupLayout.PREFERRED_SIZE)))
                        .addGap(0, 0, Short.MAX_VALUE)))
                .addContainerGap())
        );
        imgInfoPanelLayout.setVerticalGroup(
            imgInfoPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(imgInfoPanelLayout.createSequentialGroup()
                .addContainerGap()
                .addComponent(jScrollPane2, javax.swing.GroupLayout.PREFERRED_SIZE, 206, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(imgInfoPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(jLabel1)
                    .addComponent(txtCharset01))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jScrollPane3)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(imgInfoPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(jLabel2)
                    .addComponent(txtCharset02))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jScrollPane4, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addContainerGap())
        );

        analysisTabs.addTab("Text and Metadata", new javax.swing.ImageIcon(getClass().getResource("/com/aeongames/stegsolveplus/ui/filedata.png")), imgInfoPanel); // NOI18N

        javax.swing.GroupLayout jPanel2Layout = new javax.swing.GroupLayout(jPanel2);
        jPanel2.setLayout(jPanel2Layout);
        jPanel2Layout.setHorizontalGroup(
            jPanel2Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(analysisTabs, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
        );
        jPanel2Layout.setVerticalGroup(
            jPanel2Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(analysisTabs, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
        );

        analysisTabs.getAccessibleContext().setAccessibleName("");
        analysisTabs.getAccessibleContext().setAccessibleDescription("");

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
        this.setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(pFooter, javax.swing.GroupLayout.PREFERRED_SIZE, 0, Short.MAX_VALUE)
            .addComponent(jPanel2, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addComponent(jPanel2, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addGap(0, 0, 0)
                .addComponent(pFooter, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
        );
    }// </editor-fold>//GEN-END:initComponents

    private void formComponentShown(java.awt.event.ComponentEvent evt) {//GEN-FIRST:event_formComponentShown
        startLoad();
    }//GEN-LAST:event_formComponentShown

    /**
     * Loads the image. The tab is busy until the image or an error is shown. It
     * is called each time that the tab is shown, but only the first call loads
     * the image.
     */
    void startLoad() {
        if (!isBusy && !analyst.isLoadFinished()) {
            setBusy();
            analyst.loadImageData(getImageLoadCallback());
        }
    }

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private com.aeongames.edi.utils.visual.tabs.JImageTabPane analysisTabs;
    private javax.swing.JPanel imgInfoPanel;
    private com.aeongames.edi.utils.visual.TranslucentTextArea txtMetadata;
    private com.aeongames.stegsolveplus.ui.ImagePreviewPanel originalImage;
    private javax.swing.JPanel thumbGridPanel;
    private javax.swing.JPanel transformPanel;
    private javax.swing.JLabel jLabel1;
    private javax.swing.JLabel jLabel2;
    private javax.swing.JPanel jPanel2;
    private javax.swing.JScrollPane jScrollPane1;
    private javax.swing.JScrollPane jScrollPane2;
    private javax.swing.JScrollPane jScrollPane3;
    private javax.swing.JScrollPane jScrollPane4;
    private com.aeongames.stegsolveplus.ui.Footer pFooter;
    private com.aeongames.edi.utils.visual.TranslucentTextArea txtFileText01;
    private com.aeongames.edi.utils.visual.TranslucentTextArea txtFileText02;
    private javax.swing.JLabel txtCharset01;
    private javax.swing.JLabel txtCharset02;
    // End of variables declaration//GEN-END:variables
}
