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

import com.aeongames.edi.utils.error.LoggingHelper;
import java.io.IOException;
import java.io.StringReader;
import java.io.UncheckedIOException;
import java.net.MalformedURLException;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.logging.Level;
import java.util.regex.Pattern;
import javax.swing.text.MutableAttributeSet;
import javax.swing.text.html.HTML;
import javax.swing.text.html.HTMLEditorKit;
import javax.swing.text.html.parser.ParserDelegator;

/**
 * Finds the links or the files in a text that the user wrote, copied or dropped.
 */
public final class TextResolver {

    /**
     * The characters that a link can have without a code.
     */
    private static final String LINK_CHARACTERS = "-_.!~*'();/?:@&=+$,";

    /**
     * The space between two links of the same line.
     */
    private static final Pattern LINK_SEPARATOR = Pattern.compile("(?i)(?<!\\s)[,;]?\\s++(?=\"?(?:(?:https?|ftp)://|file:))");
    private static final Pattern IMAGE_TAG = Pattern.compile("(?i)<img\\s");

    /**
     * A link inside a sentence. It ends at a space, at a quote, or where another
     * link starts after a comma.
     */
    private static final Pattern LINK_IN_TEXT = Pattern.compile("(?i)(?<![a-z0-9])(?:https?|ftp)://(?:(?![,;](?:https?|ftp)://)[^\\s<>\"])+");
    /**
     * The characters after a link that belong to the sentence.
     */
    private static final String SENTENCE_END = ".,;:!?'*\u2019\u201D\u00BB\u2026";
    private static final Pattern IMAGE_NAME = Pattern.compile("(?i).*\\.(?:png|jpe?g|gif|bmp|tiff?|webp)");
    private static final Pattern WEB_PAGE = Pattern.compile("(?i)<(?:!doctype\\s+html|html|body|img|a\\s[^<>]{0,500}href)\\b");

    /**
     * The maximum number of paths of a text to check on the disk. A path that
     * does not exist can be slow, for example if it is on the network.
     */
    static final int MAX_PATHS = 100;

    /**
     * The links of a text.
     *
     * @param links the links, each one only once. Empty if there are none.
     * @param areCertain false if the links are inside a sentence and none of
     * them ends like an image. They may be normal web pages.
     */
    record FoundLinks(List<URI> links, boolean areCertain) {

    }

    /**
     * The files of a text.
     *
     * @param files the files that exist, each one only once. Empty if there are
     * none.
     * @param isCut true if the text has more than {@link #MAX_PATHS} paths.
     */
    record FoundFiles(List<Path> files, boolean isCut) {

    }

    private TextResolver() {
    }

    /**
     * Reads a link. The characters that a link cannot have are replaced with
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
        //The name of the server does not use codes.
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
     * Finds the links of any text that is not HTML. A line that starts with a
     * link is a list, so all its links are used. In the other lines, the links
     * are inside a sentence. Then it uses only the ones that end like an image.
     *
     * @param text the text to read.
     * @return the links. If there are only links inside sentences, and none
     * ends like an image, it returns all of them and they are not certain.
     */
    static FoundLinks findLinks(String text) {
        var certain = new LinkedHashSet<URI>();
        var others = new LinkedHashSet<URI>();
        text.lines().forEach(line -> {
            if (toLink(LINK_SEPARATOR.split(line.strip(), 2)[0]) == null) {
                addSentence(line, certain, others);
                return;
            }
            LINK_SEPARATOR.splitAsStream(line.strip()).forEach(part -> {
                part = part.replaceFirst("[,;]$", "");
                var link = isSentence(part) ? null : toLink(part);
                if (link == null) {
                    addSentence(part, certain, others);
                } else {
                    certain.add(link);
                }
            });
        });
        boolean areCertain = !certain.isEmpty() || others.isEmpty();
        return new FoundLinks(List.copyOf(areCertain ? certain : others), areCertain);
    }

    /**
     * A link can have spaces, for example {@code http://a.com/my photo.png}. But
     * in {@code http://a.com/photo.png is nice} the link ends at the first
     * space.
     *
     * @param text a text that starts with a link.
     * @return true if the link is an image, and there are more words after it.
     */
    static boolean isSentence(String text) {
        var words = text.strip().split("\\s", 2);
        return words.length > 1 && isImageName(removeSentenceEnd(words[0])) && !isImageName(removeQuotes(text));
    }

    private static void addSentence(String text, Set<URI> images, Set<URI> others) {
        for (var matcher = LINK_IN_TEXT.matcher(text); matcher.find();) {
            var link = toLink(removeSentenceEnd(matcher.group()));
            if (link != null) {
                (isImageName(link.toString()) ? images : others).add(link);
            }
        }
    }

    /**
     * Removes the final period, comma or bracket. A bracket stays if it was
     * opened inside the link.
     */
    private static String removeSentenceEnd(String link) {
        long round = count(link, ')') - count(link, '(');
        long square = count(link, ']') - count(link, '[');
        int end = link.length();
        for (; end > 0; end--) {
            char last = link.charAt(end - 1);
            if (last == ')' && round > 0) {
                round--;
            } else if (last == ']' && square > 0) {
                square--;
            } else if (SENTENCE_END.indexOf(last) < 0) {
                break;
            }
        }
        return link.substring(0, end);
    }

    private static long count(String text, char letter) {
        return text.chars().filter(character -> character == letter).count();
    }

    /**
     * Checks the name of the file of a link, without its parameters, and also
     * the end of the complete link.
     */
    private static boolean isImageName(String link) {
        return IMAGE_NAME.matcher(link).matches() || IMAGE_NAME.matcher(link.split("[?#]", 2)[0]).matches();
    }

    /**
     * Checks if a text is the source of a web page.
     *
     * @param text the text to read.
     * @return true if it has the tags of a page.
     */
    static boolean isWebPage(String text) {
        return WEB_PAGE.matcher(text).find();
    }

    /**
     * Converts the links to the type that the window uses.
     *
     * @param links the links.
     * @return the links that Java can open, in the same order.
     */
    public static List<URL> toURLs(List<URI> links) {
        var urls = new ArrayList<URL>(links.size());
        for (var link : links) {
            try {
                urls.add(link.toURL());
            } catch (MalformedURLException ex) {
                LoggingHelper.getLogger(ImageTransferProcessor.LOGGERNAME).log(Level.WARNING, "The link cannot be opened", ex);
            }
        }
        return urls;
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
            //Without this, Java reads the &copy of "?a=1&copy=2" as a symbol.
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
                valid = text.substring(i, Math.min(i + 3, text.length())).matches("%[0-9a-fA-F]{2}");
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
     * Converts the link of a file to its path.
     *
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
     * Finds the paths of a text. It checks at most {@link #MAX_PATHS} on the
     * disk.
     *
     * @param text the text to read.
     * @param pattern the pattern of a path. The group 1 is the path.
     * @param limit the maximum number of characters of a path.
     * @return the files that exist.
     */
    static FoundFiles toFiles(String text, Pattern pattern, int limit) {
        var files = new LinkedHashSet<Path>();
        var checked = new HashSet<String>();
        var missingRoots = new HashSet<Path>();
        for (var matcher = pattern.matcher(text); matcher.find();) {
            var path = matcher.group(1);
            if (path.length() > limit || checked.contains(path)) {
                continue;
            }
            if (checked.size() == MAX_PATHS) {
                return new FoundFiles(List.copyOf(files), true);
            }
            checked.add(path);
            var file = findFile(path, missingRoots);
            if (file != null) {
                files.add(file);
            }
        }
        return new FoundFiles(List.copyOf(files), false);
    }

    /**
     * A name can have spaces, but there can also be more text after it. So it
     * tries the longest name first, and removes words until the file exists.
     *
     * @param missingRoots the disks and the network folders that do not exist.
     * Each one is checked only once, because a server that does not answer is
     * slow.
     */
    private static Path findFile(String path, Set<Path> missingRoots) {
        int nameStart = Math.max(path.lastIndexOf('/'), path.lastIndexOf('\\')) + 1;
        try {
            var folder = Path.of(path.substring(0, nameStart));
            var root = folder.getRoot();
            if (missingRoots.contains(root)) {
                return null;
            }
            if (!Files.isDirectory(folder)) {
                if (root != null && !Files.isDirectory(root)) {
                    missingRoots.add(root);
                }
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
                //A shorter name can be valid.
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
