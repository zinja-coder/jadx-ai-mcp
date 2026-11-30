package com.zin.jadxaimcp.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.InetSocketAddress;
import java.net.URL;

import org.junit.jupiter.api.Test;

class PluginServerBindingTest {

    @Test
    void bindsToLoopbackByDefaultAndAcceptsLocalConnections() throws Exception {
        PluginServer server = new PluginServer(null, 0);
        try {
            server.start();

            InetSocketAddress boundAddress = server.getBoundAddress();
            assertNotNull(boundAddress);
            assertEquals("127.0.0.1", boundAddress.getAddress().getHostAddress());
            assertEquals("127.0.0.1", server.getBindHost());
            assertTrue(server.isBindAddressVerified());
            assertHealthRoute(boundAddress);
        } finally {
            server.stop();
        }
    }

    @Test
    void bindsToAllInterfacesOnlyWhenRemoteAccessIsEnabled() throws Exception {
        PluginServer server = new PluginServer(null, 0, true);
        try {
            server.start();

            InetSocketAddress boundAddress = server.getBoundAddress();
            assertNotNull(boundAddress);
            assertTrue(boundAddress.getAddress().isAnyLocalAddress());
            assertEquals(boundAddress.getAddress().getHostAddress(), server.getBindHost());
            assertTrue(server.isBindAddressVerified());
            assertHealthRoute(boundAddress);
        } finally {
            server.stop();
        }
    }

    private static void assertHealthRoute(InetSocketAddress address) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) new URL(
                "http://127.0.0.1:" + address.getPort() + "/health").openConnection();
        try {
            connection.setConnectTimeout(1000);
            connection.setReadTimeout(1000);
            assertEquals(200, connection.getResponseCode());
        } finally {
            connection.disconnect();
        }
    }
}
