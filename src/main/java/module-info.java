/* 
 *  Copyright © 2025 Eduardo Vindas Cordoba.
 *  
 *  This Source Code Form is subject to the terms of the Mozilla Public
 *  License, v. 2.0. If a copy of the MPL was not distributed with this
 *  file, You can obtain one at https://mozilla.org/MPL/2.0/.
 * 
 */
/*
due the usage of Metadata Extractor we need to abstain from using the Module functionality 
as this package is not modular. */
module StegnoSolverPlus {
    requires java.base;
    requires transitive java.desktop;
    requires transitive java.datatransfer;
    requires transitive java.logging;
    requires transitive java.management;
    requires org.pushingpixels.radiance.common;
    requires org.pushingpixels.radiance.theming;
    requires org.pushingpixels.radiance.component;
    requires org.apache.commons.text;
    requires org.apache.commons.lang3;
    exports com.aeongames.stegsolveplus.app;
    requires com.aeongames.edi.utils;
    requires com.aeongames.edi.utils.pojo;
    requires metadata.extractor; //--> this module does not use Java Modules. thus this will show a warning. 
                                 //either we patch it ourselves or live with the warning or remove modularity from this project. 
}
