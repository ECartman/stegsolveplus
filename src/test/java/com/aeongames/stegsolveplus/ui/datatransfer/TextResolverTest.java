/*
 *
 * Copyright © 2026-2027 Eduardo Vindas.
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 */
package com.aeongames.stegsolveplus.ui.datatransfer;

import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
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
 * Checks the links and the paths that the user writes or drops as text.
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

    private static List<URI> links(String... links) {
        return Arrays.stream(links).map(URI::create).toList();
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "http://a.com/x.png\nhttps://b.com/y.png",
        "http://a.com/x.png\r\n\r\n  https://b.com/y.png  \r\n",
        "http://a.com/x.png https://b.com/y.png",
        "http://a.com/x.png,\thttps://b.com/y.png;",
        "\"http://a.com/x.png\" \"https://b.com/y.png\"",
        "My images:\nhttp://a.com/x.png\nhello\nhttps://b.com/y.png\nhttp://a.com/x.png"})
    void aTextCanHaveSeveralLinks(String text) {
        assertEquals(links("http://a.com/x.png", "https://b.com/y.png"), TextResolver.toLinks(text));
        assertNull(TextResolver.toLink(text));
    }

    @Test
    void aListKeepsTheSpacesAndTheLinksInsideALink() {
        assertEquals(links("http://a.com/my%20photo.png", "http://a.com/?u=http://b.com/y.png"),
                TextResolver.toLinks("http://a.com/my photo.png\nhttp://a.com/?u=http://b.com/y.png"));
        assertEquals(List.of(), TextResolver.toLinks("see http\nhello"));
        assertEquals(List.of(), TextResolver.toLinks(""));
    }

    @Test
    void theImagesOfAWebPage() {
        assertEquals(links("http://a.com/x.png?a=1&b=2&copy=3", "https://b.com/y.png", "http://a.com/A%20z.png"), TextResolver.toImageLinks("""
                <html><body><!-- <img src="http://a.com/no.png"> -->
                <script>var tag = "<img src='http://a.com/script.png'>";</script>
                <a href="http://a.com/page"><img alt="x" src="http://a.com/x.png?a=1&amp;b=2&copy=3"></a>
                <section><IMG SRC='//b.com/y.png'/></section>
                <img src=" http://a.com/&#x41; z.png "><img src="http://a.com/x.png?a=1&amp;b=2&copy=3">
                <img src="short.png"><img src=""><img alt="none"><img src="data:image/png;base64,AAAA">
                </body></html>"""));
        assertEquals(List.of(), TextResolver.toImageLinks("http://a.com/x.png"));
        assertEquals(List.of(), TextResolver.toImageLinks("<p>images/img src=http://a.com/x.png</p>"));
    }

    @Test
    void theShortLinksUseTheAddressOfThePage() {
        assertEquals(links("http://c.com/d/my%20photo.png", "http://c.com/up.png", "http://b.com/y.png"), TextResolver.toImageLinks("""
                <head><base href="http://c.com/d/index.html"></head>
                <img src="my photo.png"><img src="../up.png"><img src="//b.com/y.png">"""));
    }

    @Test
    void theLinkOfAFileIsAFile() throws Exception {
        assertEquals(photo, TextResolver.toFile(TextResolver.toLink(photo.toUri().toString())));
        //The class URL writes only one slash.
        assertEquals(photo, TextResolver.toFile(TextResolver.toLink(photo.toUri().toURL().toString())));
        var special = folder.resolve("50%off #1.png");
        var link = folder.toUri() + "50%off #1.png";
        assertEquals(special, TextResolver.toFile(TextResolver.toLink(link)));
        assertNull(TextResolver.toFile(TextResolver.toLink("http://a.com/x.png")));
    }

    private List<Path> files(String text) {
        boolean windows = OS.WINDOWS.isCurrentOs();
        return TextResolver.toFiles(text, windows ? ImageTransferProcessor.WINDOWS_PATTERN : ImageTransferProcessor.LINUX_PATTERN, 0x7FFF).files();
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

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '`', value = {
        "Look at http://a.com/x.png, it is nice|http://a.com/x.png",
        "see http://a.com/x.png.|http://a.com/x.png",
        "(http://a.com/x.png)|http://a.com/x.png",
        "see http://a.com/x_(1).png!|http://a.com/x_(1).png",
        "![x](http://a.com/x.png) [page](http://a.com/page)|http://a.com/x.png",
        "`He said \"http://a.com/x.JPG\"`|http://a.com/x.JPG",
        "see http://a.com/x.png?w=10&h=5.|http://a.com/x.png?w=10&h=5",
        "see http://a.com/get?name=x.gif|http://a.com/get?name=x.gif",
        "http://a.com/x.png is nice|http://a.com/x.png",
        "http://a.com/x.png,http://b.com/y.png is nice|http://a.com/x.png http://b.com/y.png",
        "http://a.com/x.png and http://b.com/y.png|http://a.com/x.png http://b.com/y.png",
        "http://a.com/my photo.png|http://a.com/my%20photo.png",
        "http://a.com/page|http://a.com/page",
        "page http://a.com/page and image http://a.com/x.tiff|http://a.com/x.tiff",
        "see http://a.com/x.webp|http://a.com/x.webp"})
    void theLinksOfASentence(String text, String expected) {
        var found = TextResolver.findLinks(text);
        assertEquals(links(expected.split(" ")), found.links());
        assertTrue(found.areCertain());
    }

    @Test
    void aSentenceWithoutImagesIsNotCertain() {
        var found = TextResolver.findLinks("see http://a.com/page, and\nalso (http://b.com/) or http://a.com/page");
        assertEquals(links("http://a.com/page", "http://b.com/"), found.links());
        assertFalse(found.areCertain());
        assertEquals(List.of(), TextResolver.findLinks("hello http:// C:\\x.png").links());
    }

    @Test
    void aListAndASentenceKeepTheirOrder() {
        var found = TextResolver.findLinks("first http://a.com/1.png\nhttp://a.com/2\nhttp://a.com/3\nand http://a.com/page");
        assertEquals(links("http://a.com/1.png", "http://a.com/2", "http://a.com/3"), found.links());
        assertTrue(found.areCertain());
    }

    @Test
    void aWebPage() {
        for (var text : List.of("<HTML>", "<!DOCTYPE html>", "x <a class='b' href='http://a.com'>y</a>", "<img src=x>", "<body>")) {
            assertTrue(TextResolver.isWebPage(text), text);
        }
        for (var text : List.of("a < b", "<http://a.com/x.png>", "<imgs>", "html", "<a name='b'>")) {
            assertFalse(TextResolver.isWebPage(text), text);
        }
    }

    @Test
    void onlyTheFirstPathsAreChecked() {
        boolean windows = OS.WINDOWS.isCurrentOs();
        var pattern = windows ? ImageTransferProcessor.WINDOWS_PATTERN : ImageTransferProcessor.LINUX_PATTERN;
        var missing = new StringBuilder();
        for (int number = 1; number < TextResolver.MAX_PATHS; number++) {
            //The same path again is not counted.
            missing.append(folder.resolve(number + ".png")).append('\n').append(folder.resolve("1.png")).append('\n');
        }
        var exact = TextResolver.toFiles(missing + image.toString(), pattern, 0x7FFF);
        assertEquals(List.of(image), exact.files());
        assertFalse(exact.isCut());
        var more = TextResolver.toFiles(missing + image.toString() + "\n" + photo, pattern, 0x7FFF);
        assertEquals(List.of(image), more.files());
        assertTrue(more.isCut());
    }
}
