/*
 *
 * Copyright © 2026-2027 Eduardo Vindas.
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 */
package com.aeongames.stegsolveplus.StegnoTools;

import com.aeongames.stegsolveplus.ui.InvestigationModel;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;
import javax.imageio.ImageIO;
import javax.swing.JTextArea;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

/**
 * A damaged image must show the part that can be read, and a warning.
 */
class DamagedImageTest {

    private static final int SIZE = 200;
    @TempDir
    private Path folder;

    private static byte[] create(String format) throws IOException {
        var image = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_3BYTE_BGR);
        image.setRGB(0, 0, SIZE, SIZE, new Random(1).ints(SIZE * SIZE).toArray(), 0, SIZE);
        var data = new ByteArrayOutputStream();
        assertTrue(ImageIO.write(image, format, data));
        return data.toByteArray();
    }

    private WrappedImage load(byte[] data, List<String> texts) throws IOException {
        var image = new WrappedImage(Files.write(folder.resolve("image"), data));
        image.loadImage(texts::add);
        return image;
    }

    /**
     * A BMP starts at the bottom, and a GIF can mix its rows. So the good rows
     * can be in any place.
     */
    private static long equalRows(BufferedImage first, BufferedImage second) {
        return IntStream.range(0, SIZE).filter(y -> Arrays.equals(
                first.getRGB(0, y, SIZE, 1, null, 0, SIZE), second.getRGB(0, y, SIZE, 1, null, 0, SIZE))).count();
    }

    private void check(String format, int missing, int goodRows) throws IOException {
        byte[] data = create(format);
        var texts = new ArrayList<String>();
        var complete = load(data, texts).getImageCopy();
        assertFalse(texts.get(texts.size() - 1).startsWith("Warning"), texts::toString);
        var damaged = load(Arrays.copyOf(data, data.length - missing), texts).getImageCopy();
        assertTrue(texts.get(texts.size() - 1).startsWith("Warning"), texts::toString);
        assertTrue(equalRows(complete, damaged) >= goodRows, "good rows: " + equalRows(complete, damaged));
    }

    @ParameterizedTest
    @ValueSource(strings = {"png", "gif", "bmp", "tif"})
    void theFirstPartOfACutImageIsShown(String format) throws IOException {
        check(format, create(format).length / 2, SIZE / 3);
    }

    @Test
    void metadataThatCannotBeReadDoesNotStopTheImage() throws IOException {
        check("png", 5, SIZE);
    }

    @Test
    void anImageWithoutPixelsIsAnError() throws IOException {
        byte[] data = create("png");
        assertThrows(IOException.class, () -> load(Arrays.copyOf(data, 60), new ArrayList<>()));
    }

    @ParameterizedTest
    @CsvSource({"RIFF1234WEBPVP8X12345678, The format WebP is not supported", "this is only text, This is not an image", "'', This is not an image"})
    void aFormatThatJavaCannotReadHasAClearError(String data, String message) {
        var error = assertThrows(IOException.class, () -> load(data.getBytes(StandardCharsets.US_ASCII), new ArrayList<>()));
        assertTrue(error.getMessage().startsWith(message), error.getMessage());
    }

    @Test
    void theAnalyzerOpensACutImage() throws Exception {
        byte[] data = create("png");
        var analyzer = new StegnoAnalyzer(Files.write(folder.resolve("cut.png"), Arrays.copyOf(data, data.length / 2)));
        var model = new InvestigationModel();
        var metadata = new JTextArea();
        model.linkMetadataComponent(metadata);
        analyzer.setLinkingPojo(model);
        var result = new CompletableFuture<Boolean>();
        analyzer.loadImageData(image -> result.complete(image != null && metadata.getText().contains("cannot be read")));
        assertTrue(result.get(20, TimeUnit.SECONDS));
    }
}
