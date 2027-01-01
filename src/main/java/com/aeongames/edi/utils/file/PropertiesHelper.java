/* 
 *  Copyright © 2024-2026 Eduardo Vindas Cordoba.
 *  
 *  This Source Code Form is subject to the terms of the Mozilla Public
 *  License, v. 2.0. If a copy of the MPL was not distributed with this
 *  file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package com.aeongames.edi.utils.file;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.Objects;
import java.util.Properties;

/**
 * This class loads and saves the data of one or more properties files. A
 * properties file is a text file with this pattern:<br>
 * variable=value <br>
 * ... <br>
 * #comment ... <br>
 * and so on. It is useful to read settings that the user can edit. This class
 * can also use the XML schema of Sun, now Oracle.
 *
 * @author Eduardo Vindas
 * @version 1.9
 */
public final class PropertiesHelper {

    /**
     * The possible results of saving.
     */
    public enum Response {

        SAVED,
        NOREQUIRED,
        ERROR,
        FILENOTSET;
    }
    private Path saveLocation = null;
    /**
     * Whether the data was read from XML, and therefore must be saved as XML.
     */
    private boolean readSafeAsXML = false;
    /**
     * A simple date format.
     */
    private static final SimpleDateFormat format = new SimpleDateFormat("EEE, d MMM yyyy HH:mm:ss");
    /**
     * Refer to {@link java.util.Properties} for more details about this object.
     * This table holds all the properties that this class loaded, and the ones
     * that were added to it.
     */
    private final Properties propertiesTable;
    /**
     * Whether the properties have changes that are not saved. Note: loading
     * properties from a file into this class does not count as a change.
     */
    private boolean hasChanges = false;
    /**
     * The list of the files loaded into this object.
     */
    private final HashMap<String, ResourceInfo> loadedResources = new HashMap<>();
    private final HashMap<Path, Boolean> loadedFiles = new HashMap<>();

    private final class ResourceInfo {

        private final Class<? extends Object> loadClass;
        private final boolean isXml;

        ResourceInfo(Class<? extends Object> mClass, boolean isXml) {
            loadClass = mClass;
            this.isXml = isXml;
        }
    }

    /**
     * Creates a new instance that loads its properties from the specified file.
     *
     * @param file the file to load the settings from.
     * @throws IOException if there is an error loading the data from the file
     */
    public PropertiesHelper(Path file) throws IOException {
        this(file, false);
    }

    public PropertiesHelper(Path file, boolean xml) throws IOException {
        propertiesTable = new Properties(10);
        loadFileProperties(file, false, xml);
    }

    public PropertiesHelper(String resourceName, boolean xml, Class internalLoadClass) throws IOException {
        propertiesTable = new Properties(10);
        if (Objects.nonNull(resourceName) && !resourceName.strip().isEmpty()) {
            loadResourceProperties(resourceName, internalLoadClass, false, xml);
        }
    }

    /**
     * Loads the settings of a file and, if specified, adds them to the ones
     * already loaded. Please be aware that this overwrites the settings with
     * the same name, even if they have not been saved. If concat is false, all
     * the previous settings are removed.
     *
     * @param filePath the path of the file to read.
     * @param concat true to add the settings to the ones already loaded.
     * @param xml true if the file is XML, false if it is a properties file
     * @throws java.io.IOException if the file cannot be read
     */
    public synchronized void loadFileProperties(Path filePath, boolean concat, boolean xml) throws java.io.IOException {
        var absolute = loadFilePropertiesInternal(filePath, concat, xml);
        loadedFiles.put(absolute, xml);
    }

    private Path loadFilePropertiesInternal(Path filePath, boolean concat, boolean xml) throws java.io.IOException {
        if (!Files.exists(filePath) || !Files.isRegularFile(filePath)) {
            throw new FileNotFoundException("The file does not exist or is a directory");
        }
        if (!Files.isReadable(filePath)) {
            throw new IOException("The file cannot be read");
        }
        if (!concat) {
            propertiesTable.clear();
            hasChanges = false;
        }
        filePath = filePath.toAbsolutePath();
        if (!xml) {
            propertiesTable.load(Files.newInputStream(filePath));
        } else {
            propertiesTable.loadFromXML(Files.newInputStream(filePath));
        }
        if (saveLocation == null) {
            readSafeAsXML = xml;
            saveLocation = filePath;
        }
        return filePath;
    }

    /**
     * @param resourceName the internal resource to read
     * @param callerClass the class that asks for the resource
     * @param concat true to add the values, false to start from zero and remove
     * all the new variables and changes
     * @param xml true if the file is XML, false if it is a properties file
     * @throws java.io.IOException if the resource cannot be found or loaded.
     */
    public synchronized void loadResourceProperties(String resourceName, Class callerClass, boolean concat, boolean xml) throws java.io.IOException {
        loadResourceInternal(resourceName, callerClass, concat, xml);
        loadedResources.put(resourceName, new ResourceInfo(callerClass, xml));
    }

    private void loadResourceInternal(String resourceName, Class callerClass, boolean concat, boolean xml) throws IOException {
        if (!concat) {
            hasChanges = false;
            propertiesTable.clear();
        }
        callerClass = Objects.requireNonNullElse(callerClass, this.getClass());
        var resource = callerClass.getResourceAsStream(resourceName);
        if (resource == null) {
            throw new IOException("The resource cannot be loaded");
        }
        if (!xml) {
            propertiesTable.load(resource);
        } else {
            propertiesTable.loadFromXML(resource);
        }
    }

    /**
     * Loads all the settings from the files again. It removes all the current
     * changes and everything that is cached.
     *
     * @return how many files or resources could not be loaded
     * @throws java.io.IOException if one or more files cannot be loaded.
     */
    public synchronized int reloadSettings() throws java.io.IOException {
        int loadFails = 0;
        propertiesTable.clear();
        hasChanges = false;
        //Check if we have been saving into the file.
        if (saveLocation != null && loadedFiles.isEmpty()) {
            try {
                loadFilePropertiesInternal(saveLocation, true, readSafeAsXML);
            } catch (IOException e) {
                throw e;
            }
            return 0;
        }
        //If we did not save and are not saving the properties into a file, then load them again
        //from the sources that we have registered.
        for (var entry : loadedResources.entrySet()) {
            try {
                loadResourceInternal(entry.getKey(), entry.getValue().loadClass, true, entry.getValue().isXml);
            } catch (IOException e) {
                loadFails++;
            }
        }
        for (var entry : loadedFiles.entrySet()) {
            try {
                loadFilePropertiesInternal(entry.getKey(), true, entry.getValue());
            } catch (IOException e) {
                loadFails++;
            }
        }
        return loadFails;
    }

    /**
     * Tells if there are changes that are not stored in the file.
     *
     * @return true if there are changes to save
     */
    public synchronized boolean hasUnsavedChanges() {
        return hasChanges;
    }

    /**
     * Returns the place (if any) where the settings will be saved. If no file
     * is loaded, or all the resources are internal, the changes to the
     * properties will not be saved.
     *
     * @return the path of the file, or null if all the settings come from
     * internal resources.
     */
    public synchronized Path getInPlaceSaveLocation() {
        return saveLocation;
    }

    /**
     * Returns the names or paths of the files loaded into this object. If there
     * are none, it returns an empty list.
     *
     * @return the list with the names of all the loaded files.
     */
    public synchronized LinkedList<Path> getAllFilesLoaded() {
        LinkedList<Path> fileList = new LinkedList<>();
        for (var entry : loadedFiles.entrySet()) {
            fileList.add(entry.getKey());
        }
        return fileList;
    }

    /**
     * @param fileLocation the file to write to
     * @param headerInfo a header comment.
     * @param xml whether to save as XML or not.
     * @return the result, which also tells if it was not necessary to save (the
     * values have not changed)
     */
    public synchronized Response saveIfNeeded(Path fileLocation, String headerInfo, boolean xml) {
        if (!hasChanges) {
            return Response.NOREQUIRED;
        }
        return saveCopy(fileLocation, headerInfo, xml) ? Response.SAVED : Response.ERROR;
    }
    
    /**
     * Saves the settings to the settings file (the one that was specified, or
     * the one from which the settings were loaded). If no file is set, it saves
     * nothing. This method cannot save to internal resources.
     *
     * @return the result, which also tells if no file is set, or if it was not
     * necessary to save (the values have not changed)
     */
    public synchronized Response saveIfNeeded() {
        if (hasChanges) {
            if (saveLocation != null) {
                return saveCopy(saveLocation,
                        String.format("Last modification of the properties file: %s",
                                format.format(Calendar.getInstance().getTime())),
                        readSafeAsXML) ? Response.SAVED : Response.ERROR;
            } else {
                return Response.FILENOTSET;
            }
        } else {
            return Response.NOREQUIRED;
        }
    }

    /**
     * For better performance, please consider using {@link
     * #saveIfNeeded(java.nio.file.Path, java.lang.String, boolean)}.
     *
     * @param fileLocation the path where a copy of the properties is created
     * @param headerInfo the text to save as the header
     * @param xml true to save as XML
     * @return whether it was saved.
     */
    public synchronized boolean saveCopy(Path fileLocation, String headerInfo, boolean xml) {
        if (!Files.isWritable(fileLocation)) {
            return false;
        }
        try {
            if (!xml) {
                propertiesTable.store(Files.newOutputStream(fileLocation), headerInfo);
            } else {
                propertiesTable.storeToXML(Files.newOutputStream(fileLocation), headerInfo);
            }
            return true;
        } catch (IOException ex) {
            return false;
        }
    }

    /**
     * Reads a property. If it is not found, it returns null.
     *
     * @param keyName the name of the property
     * @return the value of that property, or null if it was not found
     */
    public synchronized String getProperty(String keyName) {
        return propertiesTable.getProperty(keyName);
    }

    /**
     * Changes the value of a property, or adds the property. If the value is
     * null, this function may fail. Please refer to {@link
     * java.util.Properties#setProperty(java.lang.String, java.lang.String)}.
     *
     * @param keyName the name of the property to change or add
     * @param value the new value.
     * @return the old value, or null if there was none.
     */
    public synchronized Object setProperty(String keyName, String value) {
        //Check if the new value is the same as the old one.
        var oldValue = propertiesTable.getProperty(keyName);
        if (oldValue == null && value == null) {
            //Nothing changed.
            return null;
        }
        //We do not want empty NEW properties. We also do not want to strip what will be saved. This
        //is only to check.
        var tmpValue = value.strip();
        if (oldValue == null && (tmpValue.isBlank() || tmpValue.isEmpty())) {
            //Nothing changed.
            return null;
        }
        if (oldValue != null && value.equals(oldValue)) {
            //Nothing changed.
            return oldValue;
        }
        hasChanges = true;
        return propertiesTable.setProperty(keyName, value);
    }
}
