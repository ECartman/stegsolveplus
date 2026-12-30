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

import java.net.URI;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * finds the link or the files in a text that the user wrote or dropped.
 */
public final class TextResolver {

    /**
     * the characters that a link can have without a code.
     */
    private static final String LINK_CHARACTERS = "-_.!~*'();/?:@&=+$,";

    private TextResolver() {
    }

    /**
     * reads a link. the characters that a link cannot have are replaced with
     * their code, for example a space with %20.
     *
     * @param text the text to read.
     * @return the link, or null if the text is not a link that we can open.
     */
    public static URI toLink(String text) {
        text = removeQuotes(text);
        var matcher = DragStegnoProcessor.URL_PATTERN.matcher(text);
        if (!matcher.matches()) {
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
