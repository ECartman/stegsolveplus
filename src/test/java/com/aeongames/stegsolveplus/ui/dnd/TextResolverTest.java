/*
 *
 * Copyright © 2026 Eduardo Vindas.
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 */
package com.aeongames.stegsolveplus.ui.dnd;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

/**
 * checks the links and the paths that the user writes or drops as text.
 */
class TextResolverTest {

    @TempDir
    Path temp;
    private Path folder;
    private Path photo;
    private Path image;

    @BeforeEach
    void createFiles() throws Exception {
        folder = Files.createDirectory(temp.resolve("My Files"));
        photo = Files.createFile(folder.resolve("my photo.png"));
        image = Files.createFile(folder.resolve("image.png"));
    }

    @ParameterizedTest
    @CsvSource(delimiter = ' ', quoteCharacter = '`', value = {
        "http://a.com/x.png http://a.com/x.png",
        "HTTPS://a.com/x.png HTTPS://a.com/x.png",
        "http://a.com/x|y.png http://a.com/x%7Cy.png",
        "http://a.com/50%off.png http://a.com/50%25off.png",
        "http://a.com/50%25off.png http://a.com/50%25off.png",
        "http://a.com/50% http://a.com/50%25",
        "`http://a.com/my photo.png` http://a.com/my%20photo.png",
        "http://a.com/\u00f1.png http://a.com/%C3%B1.png",
        "http://a.com/[1]{2}.png http://a.com/%5B1%5D%7B2%7D.png",
        "http://a.com?q=a|b&c=d#e#f http://a.com?q=a%7Cb&c=d#e%23f",
        "http://[::1]:80/x.png http://[::1]:80/x.png",
        "`\"http://a.com/x.png\"` http://a.com/x.png"})
    void linksAreCorrected(String text, String expected) throws Exception {
        var link = TextResolver.toLink(text);
        assertEquals(expected, Objects.toString(link));
        assertEquals(expected.toLowerCase(), link.toURL().toString().toLowerCase());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "hello", "http://", "http:///x.png", "http://my server/x.png", "see http://a.com/x.png",
        "http://a.com/x.png\nhttp://a.com/y.png", "mailto:someone", "file:", "file://", "file:x.png", "C:\\x.png"})
    void otherTextsAreNotLinks(String text) {
        assertNull(TextResolver.toLink(text));
    }

    @Test
    void theLinkOfAFileIsAFile() throws Exception {
        assertEquals(photo, TextResolver.toFile(TextResolver.toLink(photo.toUri().toString())));
        //the class URL writes only one slash
        assertEquals(photo, TextResolver.toFile(TextResolver.toLink(photo.toUri().toURL().toString())));
        var special = folder.resolve("50%off #1.png");
        var link = folder.toUri() + "50%off #1.png";
        assertEquals(special, TextResolver.toFile(TextResolver.toLink(link)));
        assertNull(TextResolver.toFile(TextResolver.toLink("http://a.com/x.png")));
    }

    private List<Path> files(String text) {
        boolean windows = OS.WINDOWS.isCurrentOs();
        return TextResolver.toFiles(text, windows ? DragStegnoProcessor.WINDOWS_PATTERN : DragStegnoProcessor.LINUX_PATTERN, 0x7FFF);
    }

    @Test
    void namesCanHaveSpacesAndQuotes() {
        assertEquals(List.of(photo), files(photo.toString()));
        assertEquals(List.of(photo), files("\"" + photo + "\""));
        assertEquals(List.of(photo, image), files(photo + "\n" + image));
        assertEquals(List.of(photo, image), files("\"" + photo + "\"\r\n\"" + image + "\""));
    }

    @Test
    void onlyTheFilesThatExistAreFound() {
        assertEquals(List.of(), files(folder.resolve("other file.png").toString()));
        assertEquals(List.of(), files(folder.toString()));
        assertEquals(List.of(), files(temp.resolve("no folder").resolve("image.png").toString()));
        assertEquals(List.of(image), files(image + " is nice"));
    }

    @Test
    @EnabledOnOs(OS.WINDOWS)
    void pathsCanBeInTheSameLine() {
        assertEquals(List.of(photo, image), files(photo + " " + image));
        assertEquals(List.of(photo, image), files("\"" + photo + "\" \"" + image + "\""));
        assertEquals(List.of(image), files("look at " + image.toString().replace('\\', '/') + " and tell me"));
    }
}
