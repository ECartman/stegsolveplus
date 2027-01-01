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
import java.awt.datatransfer.Clipboard;
import java.net.URI;
import java.net.URL;
import java.io.File;
import java.awt.Image;
import java.util.Set;
import java.util.List;
import java.awt.Desktop;
import java.util.Objects;
import java.awt.Component;
import java.awt.BorderLayout;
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
import com.aeongames.edi.utils.data.Pair;
import java.beans.PropertyChangeListener;
import java.util.concurrent.RecursiveTask;
import java.util.concurrent.ConcurrentLinkedDeque;
import com.aeongames.edi.utils.error.LoggingHelper;
import javax.swing.filechooser.FileNameExtensionFilter;
import com.aeongames.edi.utils.visual.panels.JAeonTabPane;
import com.aeongames.edi.utils.visual.ImageScaleComponents;
import com.aeongames.stegsolveplus.ui.datatransfer.SearchResult;
import com.aeongames.stegsolveplus.ui.datatransfer.ImageInputListener;
import com.aeongames.stegsolveplus.ui.datatransfer.ImageTransferProcessor;
import com.aeongames.stegsolveplus.ui.datatransfer.TextResolver;
import com.aeongames.stegsolveplus.StegnoTools.StegnoAnalyzer;
import com.aeongames.edi.utils.datatransfer.dnd.DragAndDropHelper;
import com.aeongames.stegsolveplus.ui.tabcomponents.JStegnoTabbedPane;
import com.aeongames.edi.utils.datatransfer.dnd.DragDropEventListener;

/**
 * The main window (frame) of the application. This application should have as
 * few windows as possible, and most data is reviewed in the tabs of the main
 * window. There are a few exceptions, for example to open files.
 *
 * @author Eduardo Vindas
 */
public class MainFrame extends javax.swing.JFrame {
    /**
     * The icon of the application.
     */
    public static ImageIcon APP_ICON = loadAppIcon();
    /**
     * The UI logger for the whole app.
     */
    public static final Logger uiLogger = LoggingHelper.getLogger("StegnoUI");
    /**
     * Loads the icon of this application.
     *
     * @return the image, or null if it is not valid.
     */
    private static ImageIcon loadAppIcon() {
        var resource = MainFrame.class.getResource("/com/aeongames/stegsolveplus/ui/OIG3.jpg");
        return resource == null ? null : new javax.swing.ImageIcon(resource);
    }
    /**
     * Handles the drag and drop of images and files from the environment (OS).
     */
    private DragAndDropHelper dragAndDropHelper;
    /**
     * Reads the images of drag and drop, and of the clipboard.
     */
    private final ImageTransferProcessor imageProcessor = new ImageTransferProcessor(getImageCallback());
    /**
     * How many images without a file or a link were opened. It is used for
     * their names.
     */
    private int memoryImages = 0;
    /**
     * A longer link is cut in the question, so the dialog is not too wide.
     */
    private static final int MAX_SHOWN_LINK = 100;
    private final FrameStateBind uiPojos;
    /**
     * It is below the menu, and it is visible only while a slow search works.
     */
    private final ImageLookupBar lookupBar = new ImageLookupBar();
    private final PropertyChangeListener busyStateCallback;

    /**
     * Creates new form MainFrame
     */
    public MainFrame() {
        busyStateCallback = getBusyStateCallback();
        initComponents();
        addLookupBar();
        if (APP_ICON != null) {
            this.setIconImage(APP_ICON.getImage());
        }
        uiPojos = new FrameStateBind(mainTabPane);
        uiPojos.bindEnabledComp(openFileMenuItem, openLinkMenuItem, openClipboardMenuItem);
        enableDragAndDrop();
    }

    /**
     * Adds the lookup bar above the tabs. The form editor generates a layout
     * only for the tabs, so this replaces it.
     */
    private void addLookupBar() {
        getContentPane().setLayout(new BorderLayout());
        getContentPane().add(lookupBar, BorderLayout.NORTH);
        getContentPane().add(mainTabPane, BorderLayout.CENTER);
    }

    private PropertyChangeListener getBusyStateCallback() {
        return (evt) -> {
            if (evt.getPropertyName().equals(InvestigationTab.ChangeProperties.BUSY) && evt.getSource() instanceof InvestigationTab) {
                uiPojos.updateFrameEnabled();
            }
        };
    }

    /**
     * Shows a dialog that asks for the link.
     *
     * @return the text that the user typed.
     */
    private String getLinkFromPrompt() {
        var response = JOptionPane.showInputDialog(this,
                "Please enter the URL of an image",
                "URL Request", JOptionPane.QUESTION_MESSAGE,
                new ImageIcon(this.getIconImage().getScaledInstance(50, 50, Image.SCALE_FAST),
                        "AppIcon"), null, null);
        return response == null ? null : response.toString().strip();
    }

    /**
     * This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always
     * regenerated by the Form Editor.
     */
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        mainTabPane = new com.aeongames.stegsolveplus.ui.tabcomponents.JStegnoTabbedPane();
        mainMenu = new javax.swing.JMenuBar();
        fileMenu = new javax.swing.JMenu();
        openFileMenuItem = new javax.swing.JMenuItem();
        openLinkMenuItem = new javax.swing.JMenuItem();
        openClipboardMenuItem = new javax.swing.JMenuItem();
        jSeparator1 = new javax.swing.JPopupMenu.Separator();
        exitMenuItem = new javax.swing.JMenuItem();
        jMenu1 = new javax.swing.JMenu();
        runAnalysisMenuItem = new javax.swing.JMenuItem();
        jMenuItem1 = new javax.swing.JMenuItem();
        jMenu2 = new javax.swing.JMenu();
        jMenuItem2 = new javax.swing.JMenuItem();
        jMenuItem3 = new javax.swing.JMenuItem();
        executeGC = new javax.swing.JMenuItem();
        helpMenu = new javax.swing.JMenu();
        aboutMenuItem = new javax.swing.JMenuItem();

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

        mainTabPane.setBackgroundPolicy(ImageScaleComponents.SCALE_ALWAYS);
        mainTabPane.addPropertyChangeListener(new java.beans.PropertyChangeListener() {
            public void propertyChange(java.beans.PropertyChangeEvent evt) {
                mainTabPanePropertyChange(evt);
            }
        });

        fileMenu.setText("File");
        fileMenu.setToolTipText("File menu");

        openFileMenuItem.setAccelerator(javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_O, java.awt.event.InputEvent.CTRL_DOWN_MASK));
        openFileMenuItem.setIcon(new javax.swing.ImageIcon(getClass().getResource("/com/aeongames/stegsolveplus/ui/file_open_20dp_opsz20.png"))); // NOI18N
        openFileMenuItem.setText("Open File");
        openFileMenuItem.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                openFileMenuItemActionPerformed(evt);
            }
        });
        fileMenu.add(openFileMenuItem);

        openLinkMenuItem.setAccelerator(javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_L, java.awt.event.InputEvent.CTRL_DOWN_MASK));
        openLinkMenuItem.setIcon(new javax.swing.ImageIcon(getClass().getResource("/com/aeongames/stegsolveplus/ui/link.png"))); // NOI18N
        openLinkMenuItem.setText("Open Link");
        openLinkMenuItem.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                openLinkMenuItemActionPerformed(evt);
            }
        });
        fileMenu.add(openLinkMenuItem);

        openClipboardMenuItem.setAccelerator(javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_V, java.awt.event.InputEvent.CTRL_DOWN_MASK));
        openClipboardMenuItem.setIcon(new javax.swing.ImageIcon(getClass().getResource("/com/aeongames/stegsolveplus/ui/paste.png"))); // NOI18N
        openClipboardMenuItem.setText("Open Clipboard");
        openClipboardMenuItem.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                openClipboardMenuItemActionPerformed(evt);
            }
        });
        fileMenu.add(openClipboardMenuItem);
        fileMenu.add(jSeparator1);

        exitMenuItem.setAccelerator(javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_F4, java.awt.event.InputEvent.ALT_DOWN_MASK));
        exitMenuItem.setIcon(new javax.swing.ImageIcon(getClass().getResource("/com/aeongames/stegsolveplus/ui/exitsmall.png"))); // NOI18N
        exitMenuItem.setText(String.format("Exit %s",bundle.getString("app.name.short"))
        );
        exitMenuItem.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                exitMenuItemActionPerformed(evt);
            }
        });
        fileMenu.add(exitMenuItem);

        mainMenu.add(fileMenu);

        jMenu1.setText("Analysis Actions");

        runAnalysisMenuItem.setAccelerator(javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_F7, 0));
        runAnalysisMenuItem.setText("Run Analysis");
        runAnalysisMenuItem.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                runAnalysisMenuItemActionPerformed(evt);
            }
        });
        jMenu1.add(runAnalysisMenuItem);

        jMenuItem1.setAccelerator(javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_F8, 0));
        jMenuItem1.setText("Read Image Text");
        jMenuItem1.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jMenuItem1ActionPerformed(evt);
            }
        });
        jMenu1.add(jMenuItem1);

        mainMenu.add(jMenu1);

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

        mainMenu.add(jMenu2);

        helpMenu.setText("Help");
        helpMenu.setToolTipText("");

        aboutMenuItem.setAccelerator(javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_F12, 0));
        aboutMenuItem.setIcon(new ImageIcon(APP_ICON.getImage().getScaledInstance(25,25, Image.SCALE_FAST),"app icon"));
        aboutMenuItem.setText(String.format("About %s",bundle.getString("app.name.short"))
        );
        aboutMenuItem.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                showAboutWindow(evt);
            }
        });
        helpMenu.add(aboutMenuItem);

        mainMenu.add(helpMenu);

        setJMenuBar(mainMenu);

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(getContentPane());
        getContentPane().setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(mainTabPane, javax.swing.GroupLayout.DEFAULT_SIZE, 1006, Short.MAX_VALUE)
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(mainTabPane, javax.swing.GroupLayout.DEFAULT_SIZE, 589, Short.MAX_VALUE)
        );

        setSize(new java.awt.Dimension(1022, 620));
        setLocationRelativeTo(null);
    }// </editor-fold>//GEN-END:initComponents

    // <editor-fold defaultstate="collapsed" desc="Menu Triggers">
    /**
     * Called by a click on "Open File" in the menu bar.
     *
     * @param evt not used
     */
    private void openFileMenuItemActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_openFileMenuItemActionPerformed
        uiPojos.runWithFrameDisabled(this::openFiles);
    }//GEN-LAST:event_openFileMenuItemActionPerformed

    /**
     * @return true if the files are still being opened in another thread.
     */
    private boolean openFiles() {
        JFileChooser fileChooser = new JFileChooser(System.getProperty("user.dir"));
        var list2 = StegnoAnalyzer.ValidImagesFiles;
        fileChooser.setFileFilter(new FileNameExtensionFilter(validFileTypes(list2), list2));
        fileChooser.setMultiSelectionEnabled(true);
        int rVal = fileChooser.showOpenDialog(this);
        System.setProperty("user.dir", fileChooser.getCurrentDirectory().getAbsolutePath());
        if (rVal == JFileChooser.APPROVE_OPTION) {
            return loadImages(fileChooser.getSelectedFiles());
        }
        return false;
    }

    private void openLinkMenuItemActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_openLinkMenuItemActionPerformed
        uiPojos.runWithFrameDisabled(() -> openLink(getLinkFromPrompt()));
    }//GEN-LAST:event_openLinkMenuItemActionPerformed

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
            showNothingToOpen("This text is not a valid link or an existing file.");
            return false;
        }
        var files = links.stream().map(TextResolver::toFile).filter(Objects::nonNull).toList();
        var webLinks = TextResolver.toURLs(links.stream().filter(link -> TextResolver.toFile(link) == null).toList());
        openLinks(new SearchResult.Links(webLinks, webLinks.size() > ImageTransferProcessor.MANY_LINKS, Set.of()));
        return loadImages(files);
    }

    /**
     * Opens one tab for each link. It asks first if it is needed.
     *
     * @param found the web links to open.
     */
    private void openLinks(SearchResult.Links found) {
        if (found.askFirst() && !confirmLinks(getLinksQuestion(found))) {
            return;
        }
        found.links().forEach(this::newURLTab);
    }

    private static String getLinksQuestion(SearchResult.Links found) {
        int total = found.links().size();
        var question = new StringBuilder(getLimitsText(found.reachedLimits()));
        if (total > ImageTransferProcessor.MANY_LINKS) {
            question.append(String.format("There are %d links. Each one opens in its own tab, and is downloaded now.%nDo you want to open all of them?", total));
        } else {
            question.append(total == 1 ? "This link may not be an image:" : "These links may not be images:");
            for (var link : found.links()) {
                var text = link.toString();
                question.append("\n    ").append(text.length() > MAX_SHOWN_LINK ? text.substring(0, MAX_SHOWN_LINK) + "..." : text);
            }
            question.append(total == 1 ? "\nDo you want to open it?" : "\nDo you want to open them?");
        }
        return question.toString();
    }

    /**
     * Explains what was left out of a search.
     *
     * @param limits the limits that were reached.
     * @return one line for each limit. Empty if there are none.
     */
    static String getLimitsText(Set<SearchResult.Limit> limits) {
        var text = new StringBuilder();
        for (var limit : SearchResult.Limit.values()) {
            text.append(!limits.contains(limit) ? "" : switch (limit) {
                case TEXT ->
                    "The text is very long. Only the first 1 million characters were searched.\n";
                case PATHS ->
                    "Only the first 100 paths were checked.\n";
                case LINKS ->
                    "Only the first 100 links are used.\n";
            });
        }
        return text.toString();
    }

    /**
     * Asks the user if the program must open the links.
     *
     * @param question the text of the question.
     * @return true if the user accepts.
     */
    boolean confirmLinks(String question) {
        return JOptionPane.showConfirmDialog(this, question,
                "Open links", JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE) == JOptionPane.YES_OPTION;
    }

    private void mainTabPanePropertyChange(java.beans.PropertyChangeEvent evt) {//GEN-FIRST:event_mainTabPanePropertyChange
        if (JStegnoTabbedPane.TAB_REMOVED_EVT.equals(evt.getPropertyName())) {
            if ((int) evt.getNewValue() == 0) {//This should never be null.
                enableDragAndDrop();
            }
        }
    }//GEN-LAST:event_mainTabPanePropertyChange

    private void openClipboardMenuItemActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_openClipboardMenuItemActionPerformed
        uiPojos.runWithFrameDisabled(() -> openClipboard(getToolkit().getSystemClipboard()));
    }//GEN-LAST:event_openClipboardMenuItemActionPerformed

    /**
     * @return true, because the clipboard is read in another thread.
     */
    boolean openClipboard(Clipboard clipboard) {
        var reader = new ClipboardReader(clipboard, imageProcessor);
        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() {
                reader.open();
                return null;
            }
        }.execute();
        return true;
    }

    private void formWindowClosing(java.awt.event.WindowEvent evt) {//GEN-FIRST:event_formWindowClosing
        closeRequested();
    }//GEN-LAST:event_formWindowClosing

    private void exitMenuItemActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_exitMenuItemActionPerformed
        closeRequested();
    }//GEN-LAST:event_exitMenuItemActionPerformed

    private void jMenuItem2ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jMenuItem2ActionPerformed
        if (mainTabPane.getSelectedComponent() instanceof InvestigationTab tab) {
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
                    uiLogger.log(Level.INFO, "Unable to open the file", ex);
                }
            } else if (resource != null) {
                try {
                    Desktop.getDesktop().browse(URI.create(resource.toString()));
                } catch (IOException ex) {
                    uiLogger.log(Level.INFO, "Unable to open the URL", ex);
                }
            }
        }
    }//GEN-LAST:event_jMenuItem2ActionPerformed

    private void jMenuItem3ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jMenuItem3ActionPerformed
        if (mainTabPane.getSelectedComponent() instanceof InvestigationTab tab) {
            var resource = tab.getImageResource();
            if (resource instanceof Path file) {
                try {
                    Desktop.getDesktop().open(file.toFile());
                } catch (IOException ex) {
                    uiLogger.log(Level.INFO, "Unable to open the file", ex);
                }
            } else if (resource != null) {
                try {
                    Desktop.getDesktop().browse(URI.create(resource.toString()));
                } catch (IOException ex) {
                    uiLogger.log(Level.INFO, "Unable to open the URL", ex);
                }
            }
        }
    }//GEN-LAST:event_jMenuItem3ActionPerformed

    private void showAboutWindow(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_showAboutWindow
        AboutWindow about = new AboutWindow(this, true);
        about.setLocationRelativeTo(this);
        about.setVisible(true);
    }//GEN-LAST:event_showAboutWindow

    private void runAnalysisMenuItemActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_runAnalysisMenuItemActionPerformed
        if (mainTabPane.getSelectedComponent() instanceof InvestigationTab tab) {
            tab.startAnalysis();
        }
    }//GEN-LAST:event_runAnalysisMenuItemActionPerformed

    private void executeGCActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_executeGCActionPerformed
     System.gc();
    }//GEN-LAST:event_executeGCActionPerformed

    private void jMenuItem1ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jMenuItem1ActionPerformed
       if (mainTabPane.getSelectedComponent() instanceof InvestigationTab tab) {
            tab.analyzeText();
        }
    }//GEN-LAST:event_jMenuItem1ActionPerformed
// </editor-fold>

    private String validFileTypes(String list2[]) {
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
     * Checks if the files can be used, and opens a tab for each one. If a file
     * already has a tab, it shows that tab.
     */
    private boolean loadImages(File[] selectedFiles) {
        var pathList = new ArrayList<Path>(selectedFiles.length);        
        for (var file : selectedFiles) {
            pathList.add(file.toPath());
        }
        return loadImages(pathList);
    }

    private boolean loadImages(final List<Path> requestedFiles) {
        if (requestedFiles.isEmpty()) {
            return false;
        }
        //A copy, because the provided list might not allow changes.
        final var fileList = new ArrayList<Path>(requestedFiles);
        //Do the fast check first: is there already a tab for it?
        for (var iterator = fileList.iterator(); iterator.hasNext();) {
            Path next = iterator.next();
            if (hasTabForPath(next)) {
                iterator.remove();
            }
        }
        new SwingWorker<Void, Path>() {
            @Override
            protected Void doInBackground() throws Exception {
                final var taskStack = new ConcurrentLinkedDeque<RecursiveTask<Pair<Path, Boolean>>>();
                for (final var file : fileList) {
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
                uiPojos.updateFrameEnabled();
            }
        }.execute();
        return true;
    }

    /**
     * Checks if there is already a tab for the provided path. If there is, it
     * shows that tab.
     *
     * @param file the path to check
     * @return true if it was found, false otherwise.
     */
    private boolean hasTabForPath(final Path file) {
        int tabIndex;
        if ((tabIndex = hasTabForFile(file)) >= 0) {
            mainTabPane.setSelectedIndex(tabIndex);
            return true;
        }
        return false;
    }

    /**
     * Creates a new tab for the specified path. We assume that the path is
     * valid and not null, and that its file exists and can be read.
     *
     * @param file the file to analyze.
     * @return true if the tab was created, false otherwise.
     */
    private boolean newFileTab(final Path file) {
        InvestigationTab tab = new InvestigationTab(file);
        tab.addBusyListener(busyStateCallback);
        return addTab(tab);
    }

    private boolean newURLTab(URL link) {
        int tabIndex;
        if ((tabIndex = hasTabForLink(link)) >= 0) {
            mainTabPane.setSelectedIndex(tabIndex);
            return false;
        }
        var tab = new InvestigationTab(link);
        tab.addBusyListener(busyStateCallback);
        return addTab(tab);
    }

    /**
     * Tells the user why nothing was opened. The message is shown later, so the
     * menus are enabled before it.
     */
    private void showNothingToOpen(String reason) {
        SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(this, reason,
                "Nothing to open", JOptionPane.INFORMATION_MESSAGE));
    }

    /**
     * Opens what was found in a drop or in the clipboard.
     *
     * @param result what was found.
     */
    private void showResult(SearchResult result) {
        uiPojos.searchEnded();
        lookupBar.update(uiPojos.getSearches());
        uiPojos.runWithFrameDisabled(() -> switch (result) {
            case SearchResult.Files found -> {
                showLimits(found.reachedLimits());
                yield loadImages(found.files());
            }
            case SearchResult.Links found -> {
                if (!found.askFirst()) {
                    showLimits(found.reachedLimits());
                }
                openLinks(found);
                yield false;
            }
            case SearchResult.ImageFile found -> {
                openMemoryImage(name -> new InvestigationTab(name, found.data()));
                yield false;
            }
            case SearchResult.Pixels found -> {
                openMemoryImage(name -> new InvestigationTab(name, found.image()));
                yield false;
            }
            case SearchResult.Nothing found -> {
                showNothingToOpen(getLimitsText(found.reachedLimits()) + found.reason());
                yield false;
            }
        });
    }

    /**
     * Tells the user what was left out. The message is shown later, so the tabs
     * open first.
     */
    private void showLimits(Set<SearchResult.Limit> limits) {
        if (!limits.isEmpty()) {
            SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(this,
                    getLimitsText(limits) + "There may be more images.",
                    "Not everything was opened", JOptionPane.INFORMATION_MESSAGE));
        }
    }

    /**
     * Opens an image that has no file and no link.
     *
     * @param create creates the tab with the provided name.
     */
    private void openMemoryImage(final Function<String, InvestigationTab> create) {
        var tab = create.apply(String.format("Image %d", ++memoryImages));
        tab.addBusyListener(busyStateCallback);
        addTab(tab);
    }

    private boolean addTab(InvestigationTab tab) {
        boolean tabCreated = false;
        if (tab != null) {
            mainTabPane.add(tab);
            mainTabPane.setSelectedComponent(tab);
            if (getRootPane().getGlassPane() instanceof GlassFileDnDPanel panel) {
                dragAndDropHelper.unRegisterTarget(panel);
                panel.setVisible(false);
            }
            tab.startLoad();
            tabCreated = true;
        }
        return tabCreated;
    }

    private int hasTabForFile(Path pathFile) {
        for (var index = 0; index < mainTabPane.getTabCount(); index++) {
            if (mainTabPane.getComponentAt(index) instanceof InvestigationTab tab) {
                if (tab.isAnalyzing(pathFile)) {
                    return index;
                }
            }
        }
        return -1;
    }

    private int hasTabForLink(URL link) {
        for (var index = 0; index < mainTabPane.getTabCount(); index++) {
            if (mainTabPane.getComponentAt(index) instanceof InvestigationTab tab) {
                if (tab.isAnalyzing(link)) {
                    return index;
                }
            }
        }
        return -1;
    }

    /**
     * Handles the request to close the application. If the application is idle
     * and has no tabs, it closes the window. Otherwise, it shows a dialog to
     * ask for confirmation. If the user confirms, it closes all the tabs and
     * tries to release all their resources.
     */
    private void closeRequested() {
        if (mainTabPane.getTabCount() == 0) {
            this.setVisible(false);
            this.dispose();
            System.exit(0);
            return;
        }
        CloseDialog dialog = new CloseDialog(this, true);
        dialog.setLocationRelativeTo(this);
        dialog.setVisible(true);
        if (dialog.getSelectedOption() == CloseDialog.RET_EXIT) {
            try {
                for (var index = 0; index < mainTabPane.getTabCount(); index++) {
                    if (mainTabPane.getComponentAt(index) instanceof InvestigationTab tab) {
                        tab.close(true);
                    }
                }
                this.setVisible(false);
                this.dispose();
                //Do any other pending cleanup here.
                System.exit(0);
            } catch (Throwable err) {
                uiLogger.log(Level.SEVERE, "Error while closing", err);
                System.exit(-2);
            }
        }
    }

    // <editor-fold defaultstate="collapsed" desc="Drag And Drop">
    private void enableDragAndDrop() {
        if (dragAndDropHelper == null) {
            dragAndDropHelper = new DragAndDropHelper(JAeonTabPane.J_AEON_TAB_FLAVOR);
            dragAndDropHelper.registerEventListener(getCallbackObject());
            dragAndDropHelper.addFlavorHandler(imageProcessor, ImageTransferProcessor.SUPPORTED_FLAVORS);
        }
        GlassFileDnDPanel glassPane;
        if (getRootPane().getGlassPane() instanceof GlassFileDnDPanel glass) {
            glassPane = glass;
        } else {
            glassPane = new GlassFileDnDPanel(((t) -> dragAndDropHelper.unRegisterTarget(t)));
            getRootPane().setGlassPane(glassPane);
        }
        dragAndDropHelper.RegisterTarget(glassPane);
        glassPane.setVisible(true);
        glassPane.setInvisible(true);
        //Also register *the window*, so the toolbar can receive drag and drop events.
        dragAndDropHelper.RegisterTarget(this);
    }

    /**
     * The only place that changes to the thread of the window (EDT).
     */
    private ImageInputListener getImageCallback() {
        return new ImageInputListener() {
            @Override
            public void onSearchStarted() {
                SwingUtilities.invokeLater(() -> {
                    uiPojos.searchStarted();
                    lookupBar.update(uiPojos.getSearches());
                });
            }

            @Override
            public void onResult(SearchResult result) {
                //Always later, because the program that dropped the data waits for us.
                SwingUtilities.invokeLater(() -> showResult(result));
            }
        };
    }

    private DragDropEventListener getCallbackObject() {
        return new DragDropEventListener() {
            @Override
            public void dragEvent(Component affectedDnDComponent) {
                if (affectedDnDComponent == null) {
                    return;
                }
                if (affectedDnDComponent instanceof GlassFileDnDPanel panel) {
                    panel.setInvisible(false);
                }
            }

            @Override
            public void dragExitEvent(Component affectedDnDComponent) {
                if (affectedDnDComponent == null) {
                    return;
                }
                if (affectedDnDComponent instanceof GlassFileDnDPanel panel) {
                    panel.setInvisible(true);
                }
            }

            @Override
            public void dropCompleteEvent(Component affectedDnDComponent) {
                if (affectedDnDComponent instanceof GlassFileDnDPanel panel) {
                    panel.setInvisible(true);
                }
            }
        };
    }
    // </editor-fold>

    // <editor-fold defaultstate="collapsed" desc="UI components">    
    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JMenu fileMenu;
    private javax.swing.JMenuItem aboutMenuItem;
    private javax.swing.JMenuItem openClipboardMenuItem;
    private javax.swing.JMenuItem openFileMenuItem;
    private javax.swing.JMenuItem openLinkMenuItem;
    private javax.swing.JMenuItem runAnalysisMenuItem;
    private javax.swing.JMenuBar mainMenu;
    private com.aeongames.stegsolveplus.ui.tabcomponents.JStegnoTabbedPane mainTabPane;
    private javax.swing.JMenuItem exitMenuItem;
    private javax.swing.JMenu helpMenu;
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
