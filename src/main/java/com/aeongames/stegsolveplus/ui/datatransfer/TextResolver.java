/*
 *
 * Copyright © 2026 Eduardo Vindas.
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 */
package com.aeongames.stegsolveplus.ui.datatransfer;

import java.io.IOException;
import java.io.StringReader;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;
import javax.swing.text.MutableAttributeSet;
import javax.swing.text.html.HTML;
import javax.swing.text.html.HTMLEditorKit;
import javax.swing.text.html.parser.ParserDelegator;

/**
 * finds the link or the files in a text that the user wrote or dropped.
 */
public final class TextResolver {

    /**
     * the characters that a link can have without a code.
     */
    private static final String LINK_CHARACTERS = "-_.!~*'();/?:@&=+$,";

    /**
     * The space between two links of the same line.
     */
    private static final Pattern LINK_SEPARATOR = Pattern.compile("(?i)(?<!\\s)[,;]?\\s++(?=\"?(?:(?:https?|ftp)://|file:))");
    private static final Pattern IMAGE_TAG = Pattern.compile("(?i)<img\\s");

    private TextResolver() {
    }

    /**
     * reads a link. the characters that a link cannot have are replaced with
     * their code, for example a space with %20.
     *
     * @param text the text to read.
     * @return the link, or null if the text is not a link that we can open, or
     * if it has several links.
     */
    public static URI toLink(String text) {
        text = removeQuotes(text);
        var matcher = ImageTransferProcessor.URL_PATTERN.matcher(text);
        if (!matcher.matches() || LINK_SEPARATOR.matcher(text).find()) {
            return null;
        }
        //the name of the server does not use codes.
        var server = matcher.group(1);
        boolean isFile = server.toLowerCase().startsWith("file:");
        try {
            var link = new URI(server + encode(matcher.group(2), isFile));
            return isFile && toFile(link) == null ? null : link;
        } catch (URISyntaxException ex) {
            return null;
        }
    }

    /**
     * Finds the links of a text. The lines that do not start with a link are
     * ignored. A line can have several links, with a space between them.
     *
     * @param text the text to read.
     * @return the links that we can open, each one only once. Empty if there
     * are none.
     */
    public static List<URI> toLinks(String text) {
        return text.lines().flatMap(LINK_SEPARATOR::splitAsStream)
                .map(part -> toLink(part.strip().replaceFirst("[,;]$", "")))
                .filter(Objects::nonNull).distinct().toList();
    }

    /**
     * Finds the images of the source of a web page. A short link, for example
     * {@code images/a.png}, needs the address of the page. So it is ignored if
     * the page does not have it in a {@code <base>} tag.
     *
     * @param html the text to read.
     * @return the links of the images, each one only once. Empty if there are
     * none, or if the text is not HTML.
     */
    static List<URI> toImageLinks(String html) {
        if (!IMAGE_TAG.matcher(html).find()) {
            return List.of();
        }
        var links = new LinkedHashSet<URI>();
        var reader = new HTMLEditorKit.ParserCallback() {
            private URI page;

            @Override
            public void handleSimpleTag(HTML.Tag tag, MutableAttributeSet attributes, int position) {
                if (tag == HTML.Tag.BASE && page == null && attributes.getAttribute(HTML.Attribute.HREF) instanceof String address) {
                    page = toLink(address);
                } else if (tag == HTML.Tag.IMG && attributes.getAttribute(HTML.Attribute.SRC) instanceof String source) {
                    var link = resolve(page, source);
                    if (link != null) {
                        links.add(link);
                    }
                }
            }
        };
        try {
            //without this, Java reads the &copy of "?a=1&copy=2" as a symbol.
            new ParserDelegator().parse(new StringReader(html.replaceAll("&(?=\\w+=)", "&amp;")), reader, true);
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
        return List.copyOf(links);
    }

    /**
     * Completes the link of an image.
     *
     * @param page the address of the page, or null if it is not known.
     * @param source the link, which can be short.
     * @return the complete link, or null if it cannot be opened.
     */
    private static URI resolve(URI page, String source) {
        source = source.strip().replaceAll("[\\r\\n\\t]", "");
        if (source.isEmpty() || source.regionMatches(true, 0, "data:", 0, 5)) {
            return null;
        }
        if (source.startsWith("//")) {
            source = (page == null ? "https" : page.getScheme()) + ":" + source;
        }
        var link = toLink(source);
        if (link != null || page == null) {
            return link;
        }
        try {
            return toLink(page.resolve(encode(source, false)).toString());
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private static String encode(String text, boolean isFile) {
        var result = new StringBuilder(text.length());
        boolean hasFragment = false;
        for (int i = 0; i < text.length(); ) {
            int character = text.codePointAt(i);
            boolean valid = character < 0x80 && (Character.isLetterOrDigit(character) || LINK_CHARACTERS.indexOf(character) >= 0);
            if (character == '%') {
                //50%off does not have a code, but 50%25off has one.
                valid = text.substring(i).matches("(?s)%[0-9a-fA-F]{2}.*");
            } else if (character == '#' && !isFile && !hasFragment) {
                hasFragment = true;
                valid = true;
            } else if (character == '?' && isFile) {
                valid = false;
            }
            if (valid) {
                result.appendCodePoint(character);
            } else {
                for (byte value : Character.toString(character).getBytes(StandardCharsets.UTF_8)) {
                    result.append(String.format("%%%02X", value));
                }
            }
            i += Character.charCount(character);
        }
        return result.toString();
    }

    /**
     * @param link the link to check.
     * @return the file of the link, or null if it is not the link of a file.
     */
    public static Path toFile(URI link) {
        if (!"file".equalsIgnoreCase(link.getScheme())) {
            return null;
        }
        try {
            return Path.of(link);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    /**
     * finds the paths in a text.
     *
     * @param text the text to read.
     * @param pattern the pattern of a path. the group 1 is the path.
     * @param limit the max number of characters of a path.
     * @return the files that exist. empty if there are none.
     */
    static List<Path> toFiles(String text, Pattern pattern, int limit) {
        var files = new ArrayList<Path>();
        for (var matcher = pattern.matcher(text); matcher.find();) {
            var file = matcher.group(1).length() <= limit ? findFile(matcher.group(1)) : null;
            if (file != null && !files.contains(file)) {
                files.add(file);
            }
        }
        return files;
    }

    /**
     * a name can have spaces, but there can also be more text after it. so it
     * tries the longest name first, and removes words until the file exists.
     */
    private static Path findFile(String path) {
        int nameStart = Math.max(path.lastIndexOf('/'), path.lastIndexOf('\\')) + 1;
        try {
            if (!Files.isDirectory(Path.of(path.substring(0, nameStart)))) {
                return null;
            }
        } catch (InvalidPathException ex) {
            return null;
        }
        for (int end = path.length(); end > nameStart; end = path.lastIndexOf(' ', end - 1)) {
            try {
                var file = Path.of(path.substring(0, end).stripTrailing());
                if (Files.isRegularFile(file)) {
                    return file;
                }
            } catch (InvalidPathException ex) {
                //a shorter name can be valid
            }
        }
        return null;
    }

    private static String removeQuotes(String text) {
        text = text.strip();
        boolean hasQuotes = text.length() > 1 && text.startsWith("\"") && text.endsWith("\"");
        return hasQuotes ? text.substring(1, text.length() - 1).strip() : text;
    }
}
