/* 
 *  Copyright © 2025,2026 Eduardo Vindas Cordoba.
 *  
 *  This Source Code Form is subject to the terms of the Mozilla Public
 *  License, v. 2.0. If a copy of the MPL was not distributed with this
 *  file, You can obtain one at https://mozilla.org/MPL/2.0/.
 * 
 */
package com.aeongames.stegsolveplus.ui.datatransfer;

import java.awt.image.BufferedImage;
import java.net.URI;
import java.net.URL;
import java.nio.file.Path;
import java.util.EventListener;
import java.util.List;

/**
 * this interface. defines a Event that notifies that a Service or functionality
 * has trigger an event that provides a Image. 
 * the image might come in via A File, a URI/URL, a Image reference
 * @author Eduardo Vindas
 */
public interface ImageInputListener extends EventListener{

    /**
     * called by the Processor when it has compiled data from DnD
     * and relates to one or multiple files.
     * @param fileList the list of files that required to be handled. 
     */
    public void HandleFileList(List<Path> fileList);

    /**
     * called by the Processor when it has detected a URL information
     * @param FileLink the URL to handle.
     */
    public void HandleURL(URL FileLink);

    /**
     * called by the Processor when it has detected a URL information
     * @param FileLink the URI to handle.
     */
    public void HandleURI(URI FileLink);

    /**
     * Called when there are several links.
     *
     * @param links the links to open, two or more.
     */
    public void HandleLinks(List<URI> links);
    
    /**
     * called by the Processor when it has detected Text data that cannot be
     * handled in another way. 
     * @param data the text data. 
     */
    public void HandleTextData(String data);

    /**
     * called when the image is a complete file that is only in memory.
     *
     * @param data the bytes of the file. its format is not checked yet.
     */
    public void HandleImageFile(byte[] data);

    /**
     * called when there are only pixels, without a file or a link.
     *
     * @param pixels the image.
     */
    public void HandlePixels(BufferedImage pixels);
    
}
