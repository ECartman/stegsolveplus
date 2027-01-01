/* 
 * Copyright © 2024,2026 Eduardo Vindas.
 * 
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package com.aeongames.stegsolveplus.ui;

import com.aeongames.stegsolveplus.ui.datatransfer.ClipboardReader;
import java.util.function.Function;
import java.util.concurrent.ExecutionException;
import java.awt.image.BufferedImage;
import java.awt.datatransfer.Clipboard;
import java.net.URI;
import java.net.URL;
import java.io.File;
import java.awt.Image;
import java.util.List;
import java.awt.Desktop;
import java.util.Objects;
import java.awt.Component;
import java.nio.file.Path;
import java.util.ArrayList;
import java.nio.file.Files;
import java.io.IOException;
import javax.swing.ImageIcon;
import java.util.logging.Level;
import javax.swing.SwingWorker;
import javax.swing.JOptionPane;
import javax.swing.JFileChooser;
import java.util.logging.Logger;
import javax.swing.SwingUtilities;
import java.net.MalformedURLException;
import com.aeongames.edi.utils.data.Pair;
import java.beans.PropertyChangeListener;
import java.util.concurrent.RecursiveTask;
import java.util.concurrent.ConcurrentLinkedDeque;
import com.aeongames.edi.utils.error.LoggingHelper;
import java.lang.reflect.InvocationTargetException;
import javax.swing.filechooser.FileNameExtensionFilter;
import com.aeongames.edi.utils.visual.panels.JAeonTabPane;
import com.aeongames.edi.utils.visual.ImageScaleComponents;
import com.aeongames.stegsolveplus.ui.datatransfer.ImageInputListener;
import com.aeongames.stegsolveplus.ui.datatransfer.ImageTransferProcessor;
import com.aeongames.stegsolveplus.ui.datatransfer.TextResolver;
import com.aeongames.stegsolveplus.StegnoTools.StegnoAnalyzer;
import com.aeongames.edi.utils.datatransfer.dnd.DragAndDropHelper;
import com.aeongames.stegsolveplus.ui.tabcomponents.JStegnoTabbedPane;
import com.aeongames.edi.utils.datatransfer.dnd.DragDropEventListener;

/**
 * the Main Windows(frame) for the application. this application is intended to
 * have as few windows as possible and most data to be review within tabs on the
 * Main Windows. with the exceptions of "opening files" and a few particular
 * exceptions.
 *
 * @author Eduardo Vindas
 */
public class MainFrame extends javax.swing.JFrame {
    /**
     * the application Icon.
     */
    public static ImageIcon APP_ICON = LoadAppIcon();
    /**
     * UI logger for the whole app.
     */
    public static final Logger UIlogger = LoggingHelper.getLogger("StegnoUI");
    /**
     * loads the Icon for this application.
     *
     * @return the image or null if invalid.
     */
    private static ImageIcon LoadAppIcon() {
        var resource = MainFrame.class.getResource("/com/aeongames/stegsolveplus/ui/OIG3.jpg");
        return resource == null ? null : new javax.swing.ImageIcon(resource);
    }
    /**
     * Drag and Drop Helper to handle Drag And Drop if images and Assets from
     * the Environment.(OS)
     */
    private DragAndDropHelper DragAndDrophelper;
    /**
     * reads the images of drag and drop, and of the clipboard.
     */
    private final ImageTransferProcessor ImageProcessor = new ImageTransferProcessor(getImageCallback());
    /**
     * how many images without a file or a link were opened. used for their name.
     */
    private int MemoryImages = 0;
    /**
     * With more links than this, the program asks before it opens them.
     */
    private static final int MANY_LINKS = 10;
    private final FrameStateBind UIPojos;
    private final PropertyChangeListener BusyStateCallback;

    /**
     * Creates new form MainFrame
     */
    public MainFrame() {
        BusyStateCallback = getBusyStateCallback();
        initComponents();
        if (APP_ICON != null) {
            this.setIconImage(APP_ICON.getImage());
        }
        UIPojos = new FrameStateBind(MainTabPane);
        UIPojos.bindEnabledComp(MOpenFile, MOpenLink, MOpenClipboard);
        EnableDragAndDrop();
    }

    private PropertyChangeListener getBusyStateCallback() {
        return (evt) -> {
            if (evt.getPropertyName().equals(InvestigationTab.ChangeProperties.BUSY) && evt.getSource() instanceof InvestigationTab) {
                UIPojos.updateFrameEnabled();
            }
        };
    }

    /**
     * shows a Panel asking for the link to be input
     *
     * @return the String of the Input value
     */
    private String getLinkFromPrompt() {
        var UIresponse = JOptionPane.showInputDialog(this,
                "Please enter the URL of an image",
                "URL Request", JOptionPane.QUESTION_MESSAGE,
                new ImageIcon(this.getIconImage().getScaledInstance(50, 50, Image.SCALE_FAST),
                        "AppIcon"), null, null);
        return UIresponse == null ? null : UIresponse.toString().strip();
    }

    /**
     * This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always
     * regenerated by the Form Editor.
     */
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        MainTabPane = new com.aeongames.stegsolveplus.ui.tabcomponents.JStegnoTabbedPane();
        MainMenu = new javax.swing.JMenuBar();
        FileMenu = new javax.swing.JMenu();
        MOpenFile = new javax.swing.JMenuItem();
        MOpenLink = new javax.swing.JMenuItem();
        MOpenClipboard = new javax.swing.JMenuItem();
        jSeparator1 = new javax.swing.JPopupMenu.Separator();
        MbExit = new javax.swing.JMenuItem();
        jMenu1 = new javax.swing.JMenu();
        MOrunAnalysis = new javax.swing.JMenuItem();
        jMenuItem1 = new javax.swing.JMenuItem();
        jMenu2 = new javax.swing.JMenu();
        jMenuItem2 = new javax.swing.JMenuItem();
        jMenuItem3 = new javax.swing.JMenuItem();
        executeGC = new javax.swing.JMenuItem();
        MenuHelp = new javax.swing.JMenu();
        MOabout = new javax.swing.JMenuItem();

        setDefaultCloseOperation(javax.swing.WindowConstants.DO_NOTHING_ON_CLOSE);
        java.util.ResourceBundle bundle = java.util.ResourceBundle.getBundle("com/aeongames/stegsolveplus/text/app"); // NOI18N
        setTitle(bundle.getString("app.name")); // NOI18N
        setMinimumSize(new java.awt.Dimension(370, 510));
        setName("MainFrame"); // NOI18N
        addWindowListener(new java.awt.event.WindowAdapter() {
            public void windowClosing(java.awt.event.WindowEvent evt) {
                formWindowClosing(evt);
            }
        });

        MainTabPane.setBackgroundPolicy(ImageScaleComponents.SCALE_ALWAYS);
        MainTabPane.addPropertyChangeListener(new java.beans.PropertyChangeListener() {
            public void propertyChange(java.beans.PropertyChangeEvent evt) {
                MainTabPanePropertyChange(evt);
            }
        });

        FileMenu.setText("File");
        FileMenu.setToolTipText("File menu");

        MOpenFile.setAccelerator(javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_O, java.awt.event.InputEvent.CTRL_DOWN_MASK));
        MOpenFile.setIcon(new javax.swing.ImageIcon(getClass().getResource("/com/aeongames/stegsolveplus/ui/file_open_20dp_opsz20.png"))); // NOI18N
        MOpenFile.setText("Open File");
        MOpenFile.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                MOpenFileActionPerformed(evt);
            }
        });
        FileMenu.add(MOpenFile);

        MOpenLink.setAccelerator(javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_L, java.awt.event.InputEvent.CTRL_DOWN_MASK));
        MOpenLink.setIcon(new javax.swing.ImageIcon(getClass().getResource("/com/aeongames/stegsolveplus/ui/link.png"))); // NOI18N
        MOpenLink.setText("Open Link");
        MOpenLink.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                MOpenLinkActionPerformed(evt);
            }
        });
        FileMenu.add(MOpenLink);

        MOpenClipboard.setAccelerator(javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_V, java.awt.event.InputEvent.CTRL_DOWN_MASK));
        MOpenClipboard.setIcon(new javax.swing.ImageIcon(getClass().getResource("/com/aeongames/stegsolveplus/ui/paste.png"))); // NOI18N
        MOpenClipboard.setText("Open Clipboard");
        MOpenClipboard.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                MOpenClipboardActionPerformed(evt);
            }
        });
        FileMenu.add(MOpenClipboard);
        FileMenu.add(jSeparator1);

        MbExit.setAccelerator(javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_F4, java.awt.event.InputEvent.ALT_DOWN_MASK));
        MbExit.setIcon(new javax.swing.ImageIcon(getClass().getResource("/com/aeongames/stegsolveplus/ui/exitsmall.png"))); // NOI18N
        MbExit.setText(String.format("Exit %s",bundle.getString("app.name.short"))
        );
        MbExit.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                MbExitActionPerformed(evt);
            }
        });
        FileMenu.add(MbExit);

        MainMenu.add(FileMenu);

        jMenu1.setText("Analysis Actions");

        MOrunAnalysis.setAccelerator(javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_F7, 0));
        MOrunAnalysis.setText("Run Analysis");
        MOrunAnalysis.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                MOrunAnalysisActionPerformed(evt);
            }
        });
        jMenu1.add(MOrunAnalysis);

        jMenuItem1.setAccelerator(javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_F8, 0));
        jMenuItem1.setText("Read Image Text");
        jMenuItem1.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jMenuItem1ActionPerformed(evt);
            }
        });
        jMenu1.add(jMenuItem1);

        MainMenu.add(jMenu1);

        jMenu2.setText("External Actions");

        jMenuItem2.setIcon(new javax.swing.ImageIcon(getClass().getResource("/com/aeongames/stegsolveplus/ui/openf.png"))); // NOI18N
        jMenuItem2.setText("Open Original Image Location");
        jMenuItem2.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jMenuItem2ActionPerformed(evt);
            }
        });
        jMenu2.add(jMenuItem2);

        jMenuItem3.setIcon(new javax.swing.ImageIcon(getClass().getResource("/com/aeongames/stegsolveplus/ui/openf.png"))); // NOI18N
        jMenuItem3.setText("Open Original Image");
        jMenuItem3.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jMenuItem3ActionPerformed(evt);
            }
        });
        jMenu2.add(jMenuItem3);

        executeGC.setText("Execute GC");
        executeGC.setToolTipText("Attempts to clean unused data from the memory.");
        executeGC.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                executeGCActionPerformed(evt);
            }
        });
        jMenu2.add(executeGC);

        MainMenu.add(jMenu2);

        MenuHelp.setText("Help");
        MenuHelp.setToolTipText("");

        MOabout.setAccelerator(javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_F12, 0));
        MOabout.setIcon(new ImageIcon(APP_ICON.getImage().getScaledInstance(25,25, Image.SCALE_FAST),"app icon"));
        MOabout.setText(String.format("About %s",bundle.getString("app.name.short"))
        );
        MOabout.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                CallAboutWin(evt);
            }
        });
        MenuHelp.add(MOabout);

        MainMenu.add(MenuHelp);

        setJMenuBar(MainMenu);

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(getContentPane());
        getContentPane().setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(MainTabPane, javax.swing.GroupLayout.DEFAULT_SIZE, 1006, Short.MAX_VALUE)
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(MainTabPane, javax.swing.GroupLayout.DEFAULT_SIZE, 589, Short.MAX_VALUE)
        );

        setSize(new java.awt.Dimension(1022, 620));
        setLocationRelativeTo(null);
    }// </editor-fold>//GEN-END:initComponents

    // <editor-fold defaultstate="collapsed" desc="Menu Triggers">
    /**
     * trigger by click on Open Action on the Menu bar.
     *
     * @param evt not used
     */
    private void MOpenFileActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_MOpenFileActionPerformed
        UIPojos.runWithFrameDisabled(this::openFiles);
    }//GEN-LAST:event_MOpenFileActionPerformed

    /**
     * @return true if the files are still being opened in another thread.
     */
    private boolean openFiles() {
        JFileChooser fileChooser = new JFileChooser(System.getProperty("user.dir"));
        var list2 = StegnoAnalyzer.ValidImagesFiles;
        fileChooser.setFileFilter(new FileNameExtensionFilter(ValidFileTypes(list2), list2));
        fileChooser.setMultiSelectionEnabled(true);
        int rVal = fileChooser.showOpenDialog(this);
        System.setProperty("user.dir", fileChooser.getCurrentDirectory().getAbsolutePath());
        if (rVal == JFileChooser.APPROVE_OPTION) {
            return loadImages(fileChooser.getSelectedFiles());
        }
        return false;
    }

    private void MOpenLinkActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_MOpenLinkActionPerformed
        UIPojos.runWithFrameDisabled(() -> openLink(getLinkFromPrompt()));
    }//GEN-LAST:event_MOpenLinkActionPerformed

    /**
     * @return true if the link is a file that is still being opened in another
     * thread.
     */
    private boolean openLink(String response) {
        if (Objects.isNull(response) || response.isBlank()) {
            return false;
        }
        var links = TextResolver.toLinks(response);
        if (links.isEmpty()) {
            showNothingToOpen("This text is not a valid link, or a file that exists.");
            return false;
        }
        var files = links.stream().map(TextResolver::toFile).filter(Objects::nonNull).toList();
        openLinks(links.stream().filter(link -> TextResolver.toFile(link) == null).toList());
        return loadImages(files);
    }

    /**
     * Opens one tab for each link. If there are many, it asks first.
     *
     * @param links the web links to open.
     */
    private void openLinks(List<URI> links) {
        if (links.size() > MANY_LINKS && !confirmLinks(links.size())) {
            return;
        }
        for (var link : links) {
            try {
                newURLTab(link.toURL());
            } catch (MalformedURLException ex) {
                UIlogger.log(Level.SEVERE, "unable to transform the URI to URL", ex);
            }
        }
    }

    /**
     * Asks the user if the program must open many links.
     *
     * @param total the number of links.
     * @return true if the user accepts.
     */
    boolean confirmLinks(int total) {
        return JOptionPane.showConfirmDialog(this,
                String.format("There are %d links. Each one opens in its own tab, and is downloaded now.%nDo you want to open all of them?", total),
                "Open many links", JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE) == JOptionPane.YES_OPTION;
    }

    private void MainTabPanePropertyChange(java.beans.PropertyChangeEvent evt) {//GEN-FIRST:event_MainTabPanePropertyChange
        if (JStegnoTabbedPane.TAB_REMOVED_EVT.equals(evt.getPropertyName())) {
            if ((int) evt.getNewValue() == 0) {//this should never be null. 
                EnableDragAndDrop();
            }
        }
    }//GEN-LAST:event_MainTabPanePropertyChange

    private void MOpenClipboardActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_MOpenClipboardActionPerformed
        UIPojos.runWithFrameDisabled(() -> openClipboard(getToolkit().getSystemClipboard()));
    }//GEN-LAST:event_MOpenClipboardActionPerformed

    /**
     * @return true, because the clipboard is read in another thread.
     */
    private boolean openClipboard(Clipboard clipboard) {
        var reader = new ClipboardReader(clipboard, ImageProcessor);
        new SwingWorker<Boolean, Void>() {
            @Override
            protected Boolean doInBackground() throws Exception {
                return reader.open();
            }

            @Override
            protected void done() {
                UIPojos.updateFrameEnabled();
                try {
                    if (!get()) {
                        showNothingToOpen("There is no image, file or link in the clipboard.");
                    }
                } catch (InterruptedException | ExecutionException ex) {
                    UIlogger.log(Level.SEVERE, "unable to read the clipboard", ex);
                    showNothingToOpen("The clipboard cannot be read. Another program may be using it, so please try again.");
                }
            }
        }.execute();
        return true;
    }

    private void formWindowClosing(java.awt.event.WindowEvent evt) {//GEN-FIRST:event_formWindowClosing
        CloseRequested();
    }//GEN-LAST:event_formWindowClosing

    private void MbExitActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_MbExitActionPerformed
        CloseRequested();
    }//GEN-LAST:event_MbExitActionPerformed

    private void jMenuItem2ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jMenuItem2ActionPerformed
        if (MainTabPane.getSelectedComponent() instanceof InvestigationTab tab) {
            var resource = tab.getImageResource();
            if (resource instanceof Path file) {
                try {
                    var parent = file.getParent();
                    if (parent != null) {
                        Desktop.getDesktop().open(parent.toFile());
                    } else {
                        Desktop.getDesktop().open(file.toFile());
                    }
                } catch (IOException ex) {
                    UIlogger.log(Level.INFO, "unable to open the file", ex);
                }
            } else if (resource != null) {
                try {
                    Desktop.getDesktop().browse(URI.create(resource.toString()));
                } catch (IOException ex) {
                    UIlogger.log(Level.INFO, "unable to open the URL", ex);
                }
            }
        }
    }//GEN-LAST:event_jMenuItem2ActionPerformed

    private void jMenuItem3ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jMenuItem3ActionPerformed
        if (MainTabPane.getSelectedComponent() instanceof InvestigationTab tab) {
            var resource = tab.getImageResource();
            if (resource instanceof Path file) {
                try {
                    Desktop.getDesktop().open(file.toFile());
                } catch (IOException ex) {
                    UIlogger.log(Level.INFO, "unable to open the file", ex);
                }
            } else if (resource != null) {
                try {
                    Desktop.getDesktop().browse(URI.create(resource.toString()));
                } catch (IOException ex) {
                    UIlogger.log(Level.INFO, "unable to open the URL", ex);
                }
            }
        }
    }//GEN-LAST:event_jMenuItem3ActionPerformed

    private void CallAboutWin(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_CallAboutWin
        AboutWindow about = new AboutWindow(this, true);
        about.setLocationRelativeTo(this);
        about.setVisible(true);
    }//GEN-LAST:event_CallAboutWin

    private void MOrunAnalysisActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_MOrunAnalysisActionPerformed
        if (MainTabPane.getSelectedComponent() instanceof InvestigationTab tab) {
            tab.startAnalysis();
        }
    }//GEN-LAST:event_MOrunAnalysisActionPerformed

    private void executeGCActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_executeGCActionPerformed
     System.gc();
    }//GEN-LAST:event_executeGCActionPerformed

    private void jMenuItem1ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jMenuItem1ActionPerformed
       if (MainTabPane.getSelectedComponent() instanceof InvestigationTab tab) {
            tab.AnalyzeText();
        }
    }//GEN-LAST:event_jMenuItem1ActionPerformed
// </editor-fold>

    private String ValidFileTypes(String list2[]) {
        var descriptor = new StringBuilder("Images (");
        for (int index = 0; index < list2.length; index++) {
            descriptor.append(list2[index]);
            if (index + 1 < list2.length) {
                descriptor.append(',').append(' ');
            }
        }
        descriptor.append(')');
        return descriptor.toString();
    }

    /**
     * Checks whenever or not the File can be used. if the file is ready. check
     * if we already have a tab for it. and if we do changes the tab to that
     * particular file
     */
    private boolean loadImages(File[] selecteddata) {
        var pathList = new ArrayList<Path>(selecteddata.length);        
        for (var file : selecteddata) {
            pathList.add(file.toPath());
        }
        return loadImages(pathList);
    }

    private boolean loadImages(final List<Path> requestedFiles) {
        if (requestedFiles.isEmpty()) {
            return false;
        }
        //a copy, because the provided list might not allow changes.
        final var FileList = new ArrayList<Path>(requestedFiles);
        //do the fast check if already has a tab avail
        for (var iterator = FileList.iterator(); iterator.hasNext();) {
            Path next = iterator.next();
            if (CheckIfTabForPathExist(next)) {
                iterator.remove();
            }
        }
        new SwingWorker<Void, Path>() {
            @Override
            protected Void doInBackground() throws Exception {
                final var taskStack = new ConcurrentLinkedDeque<RecursiveTask<Pair<Path, Boolean>>>();
                for (final var file : FileList) {
                    taskStack.push(new RecursiveTask<Pair<Path, Boolean>>() {
                        @Override
                        protected Pair<Path, Boolean> compute() {
                            var created = new Pair<>(file,
                                    Files.exists(file)
                                    && Files.isRegularFile(file)
                                    && Files.isReadable(file));
                            if (created.getRight()) {
                                publish(file);
                            }
                            return created;
                        }
                    });
                    taskStack.peek().fork();
                }
                while (!taskStack.isEmpty()) {
                    taskStack.pop().join();
                }
                return null;
            }

            @Override
            protected void process(List<Path> chunks) {
                for (Path path : chunks) {
                    newFileTab(path);
                }
            }

            @Override
            protected void done() {
                UIPojos.updateFrameEnabled();
            }
        }.execute();
        return true;
    }

    /**
     * checks if there is already a Tab for the provided Path. if there is
     * changes the focus to that Tab.
     *
     * @param file the path to check
     * @return true if found false otherwise.
     */
    private boolean CheckIfTabForPathExist(final Path file) {
        int tabindx;
        if ((tabindx = hasTabforFile(file)) >= 0) {
            MainTabPane.setSelectedIndex(tabindx);
            return true;
        }
        return false;
    }

    /**
     * Creates a new Tab for the specified Path. we assume the path:
     * <pre>
     * is not null.
     * is valid path
     * the underline file exist
     * the underline file can be read
     * </pre>
     *
     * @param file the path to use on analysis.
     * @return true if the tab was successfully created false otherwise.
     */
    private boolean newFileTab(final Path file) {
        InvestigationTab tab = new InvestigationTab(file);
        tab.addBusyListener(BusyStateCallback);
        return addTab(tab);
    }

    private boolean newURLTab(URL Link) {
        int tabindx;
        if ((tabindx = hasTabforLink(Link)) >= 0) {
            MainTabPane.setSelectedIndex(tabindx);
            return false;
        }
        var tab = new InvestigationTab(Link);
        tab.addBusyListener(BusyStateCallback);
        return addTab(tab);
    }

    private void ProcessDroppedFiles(final List<Path> FileList) {
        if (SwingUtilities.isEventDispatchThread()) {
            UIPojos.runWithFrameDisabled(() -> loadImages(FileList));
            return;
        }
        try {
            SwingUtilities.invokeAndWait(() -> this.ProcessDroppedFiles(FileList));
        } catch (InterruptedException ex) {
            UIlogger.log(Level.SEVERE, "A call to UI was Interrupted", ex);
        } catch (InvocationTargetException ex) {
            UIlogger.log(Level.SEVERE, "Could not invoke the UI", ex);
        }
    }

    /**
     * tells the user why nothing was opened. the message is shown later,
     * because the program that dropped the text waits for us.
     */
    private void showNothingToOpen(String reason) {
        SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(this, reason,
                "Nothing to open", JOptionPane.INFORMATION_MESSAGE));
    }

    private void ProcessDroppedText(String data) {
        if (SwingUtilities.isEventDispatchThread()) {
            showNothingToOpen("This text is not a valid link, a file that exists, or an image.");
            return;
        }
        try {
            SwingUtilities.invokeAndWait(() -> this.ProcessDroppedText(data));
        } catch (InterruptedException ex) {
            UIlogger.log(Level.SEVERE, "A call to UI was Interrupted", ex);
        } catch (InvocationTargetException ex) {
            UIlogger.log(Level.SEVERE, "Could not invoke the UI", ex);
        }
    }

    private void ProcessDroppedLinks(final URL link) {
        if (SwingUtilities.isEventDispatchThread()) {
            UIPojos.runWithFrameDisabled(() -> {
                newURLTab(link);
                return false;
            });
            return;
        }
        try {
            SwingUtilities.invokeAndWait(() -> this.ProcessDroppedLinks(link));
        } catch (InterruptedException ex) {
            UIlogger.log(Level.SEVERE, "A call to UI was Interrupted", ex);
        } catch (InvocationTargetException ex) {
            UIlogger.log(Level.SEVERE, "Could not invoke the UI", ex);
        }
    }

    /**
     * opens an image that has no file and no link.
     *
     * @param create creates the tab with the provided name.
     */
    private void ProcessMemoryImage(final Function<String, InvestigationTab> create) {
        if (SwingUtilities.isEventDispatchThread()) {
            UIPojos.runWithFrameDisabled(() -> {
                var tab = create.apply(String.format("Image %d", ++MemoryImages));
                tab.addBusyListener(BusyStateCallback);
                addTab(tab);
                return false;
            });
            return;
        }
        try {
            SwingUtilities.invokeAndWait(() -> this.ProcessMemoryImage(create));
        } catch (InterruptedException ex) {
            UIlogger.log(Level.SEVERE, "A call to UI was Interrupted", ex);
        } catch (InvocationTargetException ex) {
            UIlogger.log(Level.SEVERE, "Could not invoke the UI", ex);
        }
    }

    private boolean addTab(InvestigationTab tab) {
        boolean Tabcreated = false;
        if (tab != null) {
            MainTabPane.add(tab);
            MainTabPane.setSelectedComponent(tab);
            if (getRootPane().getGlassPane() instanceof GlassFileDnDPanel panel) {
                DragAndDrophelper.unRegisterTarget(panel);
                panel.setVisible(false);
            }
            tab.startLoad();
            Tabcreated = true;
        }
        return Tabcreated;
    }

    private int hasTabforFile(Path pathFile) {
        for (var index = 0; index < MainTabPane.getTabCount(); index++) {
            if (MainTabPane.getComponentAt(index) instanceof InvestigationTab tab) {
                if (tab.IsAnalyzing(pathFile)) {
                    return index;
                }
            }
        }
        return -1;
    }

    private int hasTabforLink(URL Link) {
        for (var index = 0; index < MainTabPane.getTabCount(); index++) {
            if (MainTabPane.getComponentAt(index) instanceof InvestigationTab tab) {
                if (tab.IsAnalyzing(Link)) {
                    return index;
                }
            }
        }
        return -1;
    }

    /**
     * Handles The UI Close Request to close the application. if the application
     * is idle (and has no tabs) it proceed to close the window. otherwise if
     * there are tabs. we show a Close Dialog to ask for confirmation to close
     * the application. if confirmed we will close all tabs and try to release
     * all their related resources
     *
     */
    private void CloseRequested() {
        if (MainTabPane.getTabCount() == 0) {
            this.setVisible(false);
            this.dispose();
            System.exit(0);
            return;
        }
        CloseDialog Dialog = new CloseDialog(this, true);
        Dialog.setLocationRelativeTo(this);
        Dialog.setVisible(true);
        if (Dialog.getSelectedOption() == CloseDialog.RET_EXIT) {
            try {
                for (var index = 0; index < MainTabPane.getTabCount(); index++) {
                    if (MainTabPane.getComponentAt(index) instanceof InvestigationTab tab) {
                        tab.Close(true);
                    }
                }
                this.setVisible(false);
                this.dispose();
                //Do whatever other cleanup might still pending
                //bye
                System.exit(0);
            } catch (Throwable err) {
                UIlogger.log(Level.SEVERE, "error while closing", err);
                System.exit(-2);
            }
        }
    }

    // <editor-fold defaultstate="collapsed" desc="Drag And Drop">
    private void EnableDragAndDrop() {
        if (DragAndDrophelper == null) {
            DragAndDrophelper = new DragAndDropHelper(JAeonTabPane.J_AEON_TAB_FLAVOR);
            DragAndDrophelper.registerEventListener(getCallbackObject());
            DragAndDrophelper.addFlavorHandler(ImageProcessor, ImageTransferProcessor.SUPPORTED_FLAVORS);
        }
        GlassFileDnDPanel glasspane;
        if (getRootPane().getGlassPane() instanceof GlassFileDnDPanel glass) {
            glasspane = glass;
        } else {
            glasspane = new GlassFileDnDPanel(((t) -> DragAndDrophelper.unRegisterTarget(t)));
            getRootPane().setGlassPane(glasspane);
        }
        DragAndDrophelper.RegisterTarget(glasspane);
        glasspane.setVisible(true);
        glasspane.setInvisible(true);
        //also register *the Window so we can trigger DnD events from toolbar
        DragAndDrophelper.RegisterTarget(this);
    }

    private ImageInputListener getImageCallback() {
        return new ImageInputListener() {
            @Override
            public void HandleFileList(List<Path> fileList) {
                //maybe we should disable if Busy Tabs > 0
                ProcessDroppedFiles(fileList);
            }

            @Override
            public void HandleURL(URL FileLink) {
                //maybe we should disable if Busy Tabs > 0
                ProcessDroppedLinks(FileLink);
            }

            @Override
            public void HandleURI(URI FileLink) {
                try {
                    ProcessDroppedLinks(FileLink.toURL());
                } catch (MalformedURLException err) {
                    UIlogger.log(Level.SEVERE, "Could not convert the URI TO URL", err);
                }
            }

            @Override
            public void HandleLinks(List<URI> links) {
                //later, because the program that dropped the links waits for us.
                SwingUtilities.invokeLater(() -> UIPojos.runWithFrameDisabled(() -> {
                    openLinks(links);
                    return false;
                }));
            }

            @Override
            public void HandleTextData(String data) {
                ProcessDroppedText(data);
            }

            @Override
            public void HandleImageFile(byte[] data) {
                ProcessMemoryImage(name -> new InvestigationTab(name, data));
            }

            @Override
            public void HandlePixels(BufferedImage pixels) {
                ProcessMemoryImage(name -> new InvestigationTab(name, pixels));
            }
        };
    }

    private DragDropEventListener getCallbackObject() {
        return new DragDropEventListener() {
            @Override
            public void dragEvent(Component AffectedDnDComponent) {
                if (AffectedDnDComponent == null) {
                    return;
                }
                if (AffectedDnDComponent instanceof GlassFileDnDPanel panel) {
                    panel.setInvisible(false);
                }
            }

            @Override
            public void dragExitEvent(Component AffectedDnDComponent) {
                if (AffectedDnDComponent == null) {
                    return;
                }
                if (AffectedDnDComponent instanceof GlassFileDnDPanel panel) {
                    panel.setInvisible(true);
                }
            }

            @Override
            public void dropCompleteEvent(Component AffectedDnDComponent) {
                if (AffectedDnDComponent instanceof GlassFileDnDPanel panel) {
                    panel.setInvisible(true);
                }
            }
        };
    }
    // </editor-fold>

    // <editor-fold defaultstate="collapsed" desc="UI components">    
    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JMenu FileMenu;
    private javax.swing.JMenuItem MOabout;
    private javax.swing.JMenuItem MOpenClipboard;
    private javax.swing.JMenuItem MOpenFile;
    private javax.swing.JMenuItem MOpenLink;
    private javax.swing.JMenuItem MOrunAnalysis;
    private javax.swing.JMenuBar MainMenu;
    private com.aeongames.stegsolveplus.ui.tabcomponents.JStegnoTabbedPane MainTabPane;
    private javax.swing.JMenuItem MbExit;
    private javax.swing.JMenu MenuHelp;
    private javax.swing.JMenuItem executeGC;
    private javax.swing.JMenu jMenu1;
    private javax.swing.JMenu jMenu2;
    private javax.swing.JMenuItem jMenuItem1;
    private javax.swing.JMenuItem jMenuItem2;
    private javax.swing.JMenuItem jMenuItem3;
    private javax.swing.JPopupMenu.Separator jSeparator1;
    // End of variables declaration//GEN-END:variables
    // </editor-fold>  
}
