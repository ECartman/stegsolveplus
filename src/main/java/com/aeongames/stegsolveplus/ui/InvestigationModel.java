/* 
 *  Copyright © 2025-2026 Eduardo Vindas Cordoba.
 *  
 *  This Source Code Form is subject to the terms of the Mozilla Public
 *  License, v. 2.0. If a copy of the MPL was not distributed with this
 *  file, You can obtain one at https://mozilla.org/MPL/2.0/.
 * 
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.aeongames.stegsolveplus.ui;

import com.aeongames.edi.utils.pojo.BooleanPropertyPojo;
import com.aeongames.edi.utils.pojo.PropertyPojo;
import com.aeongames.edi.utils.visual.link.JtextComponentAppendUpdateBind;
import com.drew.metadata.Directory;
import com.drew.metadata.Metadata;
import com.drew.metadata.Tag;
import java.util.List;
import java.util.Objects;
import javax.swing.text.JTextComponent;

/**
 *
 * @author cartman
 */
public class InvestigationModel {

    //Let's link a POJO to the text.
    private JtextComponentAppendUpdateBind bind = null;
    private JtextComponentAppendUpdateBind filetextfirstbind = null;    
    private JtextComponentAppendUpdateBind filetextsecondbind = null;
    private PropertyPojo<String> MetadataTransport = PropertyPojo.newStringPojo();
    private PropertyPojo<String> FileBinarytoStrings = PropertyPojo.newStringPojo();    
    private PropertyPojo<String> FileSecondBinarytoStrings = PropertyPojo.newStringPojo();
    private PropertyPojo<String> StatusBarText;
    private PropertyPojo<Integer> ProgressPercent;
    private BooleanPropertyPojo ProgressUnknown;

    public PropertyPojo<String> getSingleByteTextPojo(){
        return FileBinarytoStrings;
    }
    
    public PropertyPojo<String> getWideTextPojo(){
        return FileSecondBinarytoStrings;
    }
    
    public PropertyPojo<String> getstatusPojo(){
        return StatusBarText;
    }
    
    public void linkMetadataComponent(JTextComponent Metadatatxt) {
        if (Objects.nonNull(bind)) {
            bind.unbind();
        }
        bind = new JtextComponentAppendUpdateBind(Metadatatxt, MetadataTransport);
    }
    
    public void linkFiletxtFirst(JTextComponent textFileStrings ) {
        if (Objects.nonNull(filetextfirstbind)) {
            filetextfirstbind.unbind();
        }
        filetextfirstbind = new JtextComponentAppendUpdateBind(textFileStrings, FileBinarytoStrings);
    }
    
    public void linkFiletxtSecond(JTextComponent textFileStrings ) {
        if (Objects.nonNull(filetextsecondbind)) {
            filetextsecondbind.unbind();
        }
        filetextsecondbind = new JtextComponentAppendUpdateBind(textFileStrings, FileSecondBinarytoStrings);
    }

    public void setStatusBarTextPojo(PropertyPojo<String> statusbar) {
        StatusBarText = Objects.requireNonNull(statusbar, "The POJO of the status bar must not be null");
    }

    public void setProgressPojos(PropertyPojo<Integer> percent, BooleanPropertyPojo unknown) {
        ProgressPercent = Objects.requireNonNull(percent, "The POJO of the progress must not be null");
        ProgressUnknown = Objects.requireNonNull(unknown, "The POJO of the unknown progress must not be null");
    }

    /**
     * It can be called from any thread. The binds update the window.
     *
     * @param percent from 0 to 100, or -1 if the progress is not known.
     */
    public void ReportProgress(int percent) {
        if (Objects.nonNull(ProgressPercent)) {
            ProgressUnknown.setValue(percent < 0);
            ProgressPercent.setValue(Math.max(percent, 0));
        }
    }

    public void ReportStatus(List<String> chunks) {
        if (Objects.nonNull(StatusBarText)) {
            chunks.forEach((t) -> {
                StatusBarText.setValue(t);
            });
        }
    }

    public void ReportOnlyPixels() {
        MetadataTransport.setValue("This image has only pixels, without a file. So there is no metadata and no text.\n");
    }

    /**
     * @param imageMetadata the metadata, or null if it could not be read.
     */
    public void ReportMetadata(Metadata imageMetadata) {
        if (Objects.isNull(imageMetadata)) {
            MetadataTransport.setValue("ERROR: The metadata of the image cannot be read.\n");
            return;
        }
        for (Directory directory : imageMetadata.getDirectories()) {
            for (Tag tag : directory.getTags()) {
                MetadataTransport.setValue(String.format("%s::\t %s:=\t %s%s", directory.getName(), tag.getTagName(), tag.getDescription(), "\n"));
            }
            if (directory.hasErrors()) {
                for (String error : directory.getErrors()) {
                    MetadataTransport.setValue("ERROR: " + error);
                }
            }
        }
    }
}
