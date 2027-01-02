/*
 *
 * Copyright © 2026-2027 Eduardo Vindas.
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 */
package com.aeongames.stegsolveplus.ui;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.lang.ref.WeakReference;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import static org.junit.jupiter.api.Assertions.*;

/**
 * A closed tab does not continue its download, and it does not stay in memory.
 */
@Timeout(30)
class CloseWhileLoadingTest {

    private static InvestigationTab startDownload(ServerSocket server) throws Exception {
        var link = URI.create("http://127.0.0.1:" + server.getLocalPort() + "/image.png").toURL();
        var tab = new InvestigationTab[1];
        SwingUtilities.invokeAndWait(() -> {
            tab[0] = new InvestigationTab(link);
            tab[0].startLoad();
        });
        return tab[0];
    }

    private static void close(InvestigationTab tab) throws Exception {
        SwingUtilities.invokeAndWait(() -> assertTrue(tab.close(true)));
    }

    /**
     * Sends the start of an image, and then it is silent.
     */
    private static void answer(ServerSocket server, CountDownLatch waiting, CountDownLatch clientLeft) {
        try (var client = server.accept()) {
            var in = new BufferedReader(new InputStreamReader(client.getInputStream(), StandardCharsets.ISO_8859_1));
            while (!in.readLine().isEmpty()) {
                //Only the end of the request is important.
            }
            client.getOutputStream().write("HTTP/1.1 200 OK\r\nContent-Length: 100000\r\n\r\n12345".getBytes(StandardCharsets.ISO_8859_1));
            waiting.countDown();
            try {
                in.read();
            } finally {
                clientLeft.countDown();
            }
        } catch (IOException closed) {
            //Expected when the client leaves.
        }
    }

    @Test
    void theConnectionAndTheTabAreFreed() throws Exception {
        var waiting = new CountDownLatch(1);
        var clientLeft = new CountDownLatch(1);
        try (var server = new ServerSocket(0, 50, InetAddress.getLoopbackAddress())) {
            Thread.ofVirtual().start(() -> answer(server, waiting, clientLeft));
            var tab = startDownload(server);
            assertTrue(waiting.await(5, TimeUnit.SECONDS));
            Thread.sleep(300);

            close(tab);
            assertTrue(clientLeft.await(2, TimeUnit.SECONDS), "the download continues");
            assertFalse(tab.isBusy());

            var reference = new WeakReference<>(tab);
            tab = null;
            for (int i = 0; i < 40 && reference.get() != null; i++) {
                System.gc();
                Thread.sleep(100);
            }
            assertNull(reference.get(), "the tab is still in memory");
        }
    }
}
