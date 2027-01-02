/* 
 *  Copyright © 2025-2027 Eduardo Vindas Cordoba.
 *  
 *  This Source Code Form is subject to the terms of the Mozilla Public
 *  License, v. 2.0. If a copy of the MPL was not distributed with this
 *  file, You can obtain one at https://mozilla.org/MPL/2.0/.
 * 
 */
/*
 * Metadata Extractor has a module name, but it is not a real module (it does
 * not have a module-info). So we cannot use the modules.
 */
module StegnoSolverPlus {
    requires java.base;
    requires transitive java.desktop;
    requires transitive java.datatransfer;
    requires transitive java.logging;
    requires transitive java.management;
    requires org.pushingpixels.radiance.common;
    requires org.pushingpixels.radiance.theming;
    requires org.apache.commons.text;
    requires org.apache.commons.lang3;
    exports com.aeongames.stegsolveplus.app;
    requires com.aeongames.edi.utils;
    requires com.aeongames.edi.utils.pojo;
    requires com.drew.metadata; //--> Metadata Extractor
}
