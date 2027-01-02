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

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.URI;
import java.net.URL;
import java.nio.channels.ClosedByInterruptException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The last message of a download tells how it ended.
 */
@Timeout(20)
class DownloadMessagesTest {

    private final List<String> messages = new CopyOnWriteArrayList<>();
    private ServerSocket server;

    @BeforeEach
    void startServer() throws Exception {
        server = new ServerSocket(0, 50, InetAddress.getLoopbackAddress());
        Thread.ofVirtual().start(() -> {
            try (var client = server.accept()) {
                var in = new BufferedReader(new InputStreamReader(client.getInputStream(), StandardCharsets.ISO_8859_1));
                String path = in.readLine().split(" ")[1];
                while (!in.readLine().isEmpty()) {
                    //Only the end of the request is important.
                }
                var out = client.getOutputStream();
                out.write(switch (path) {
                    case "/half" -> ("HTTP/1.1 200 OK\r\nContent-Length: 4096\r\n\r\n" + "x".repeat(2048)).getBytes(StandardCharsets.ISO_8859_1);
                    case "/text" -> "HTTP/1.1 200 OK\r\nContent-Length: 5\r\n\r\nhello".getBytes(StandardCharsets.ISO_8859_1);
                    case "/missing" -> "HTTP/1.1 404 Not Found\r\nContent-Length: 0\r\n\r\n".getBytes(StandardCharsets.ISO_8859_1);
                    default -> new byte[0];
                });
                in.read();
            } catch (IOException closed) {
                //Expected when the client leaves or the test ends.
            }
        });
    }

    @AfterEach
    void stopServer() throws IOException {
        server.close();
    }

    private URL url(String path) throws IOException {
        return URI.create("http://127.0.0.1:" + server.getLocalPort() + path).toURL();
    }

    private void cancelAfter(String path, String message) throws Exception {
        var image = new WrappedImage(url(path));
        var reader = new Thread(() -> assertThrows(ClosedByInterruptException.class, () -> image.loadImage(messages::add)));
        reader.start();
        for (int i = 0; i < 200 && !messages.contains(message); i++) {
            Thread.sleep(20);
        }
        Thread.sleep(200);
        reader.interrupt();
        reader.join(3_000);
        assertFalse(reader.isAlive());
    }

    @Test
    void cancelledWithTheStateOfTheDownload() throws Exception {
        cancelAfter("/half", "Downloading: 2 KB of 4 KB (50%)");
        assertEquals("Download cancelled at 2 KB of 4 KB (50%)", messages.getLast());
    }

    @Test
    void cancelledBeforeTheAnswer() throws Exception {
        cancelAfter("/silent", "Connecting to 127.0.0.1");
        assertEquals("Download cancelled before the server answered", messages.getLast());
    }

    @Test
    void failedWithTheNameOfTheError() throws Exception {
        var image = new WrappedImage(url("/missing"));
        assertThrows(IOException.class, () -> image.loadImage(messages::add));
        assertEquals("Download failed, IOException: The server answered with the error 404", messages.getLast());
    }

    @Test
    void aFileThatIsNotAnImageWasStillDownloaded() throws Exception {
        var image = new WrappedImage(url("/text"));
        assertThrows(IOException.class, () -> image.loadImage(messages::add));
        assertTrue(messages.contains("Downloaded 5 bytes"), messages::toString);
        assertTrue(messages.stream().noneMatch(message -> message.contains("failed")), messages::toString);
    }
}
