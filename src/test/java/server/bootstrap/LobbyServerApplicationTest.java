package server.bootstrap;

import org.junit.jupiter.api.Test;
import protocol.json.MessageCodec;
import protocol.message.LobbyCommandResponse;
import protocol.message.LobbyCreateRequest;
import protocol.message.LobbyStateBroadcast;
import protocol.message.MessageEnvelope;
import protocol.message.MessageFactory;
import protocol.transport.MessageFrameReader;
import protocol.transport.MessageFrameWriter;
import server.network.TcpServerConfiguration;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LobbyServerApplicationTest {
    @Test
    void productionCompositionAcceptsAnAuthenticatedLobbyClientEndToEnd() throws Exception {
        MessageCodec codec = new MessageCodec();
        MessageFactory messages = new MessageFactory();
        try (LobbyServerApplication server = LobbyServerApplication.start(0);
             Socket client = new Socket()) {
            client.connect(new InetSocketAddress(InetAddress.getLoopbackAddress(), server.port()), 2_000);
            client.setSoTimeout(2_000);
            MessageFrameWriter writer = new MessageFrameWriter(client.getOutputStream(),
                    TcpServerConfiguration.DEFAULT_MAXIMUM_FRAME_BYTES);
            MessageFrameReader reader = new MessageFrameReader(client.getInputStream(),
                    TcpServerConfiguration.DEFAULT_MAXIMUM_FRAME_BYTES);
            MessageEnvelope<LobbyCreateRequest> create = messages.lobbyCreateRequest(
                    new LobbyCreateRequest("HostPlayer"));

            writer.write(codec.encode(create));
            MessageEnvelope<LobbyCommandResponse> response = codec.decode(
                    reader.read().orElseThrow(), LobbyCommandResponse.class);
            MessageEnvelope<LobbyStateBroadcast> state = codec.decode(
                    reader.read().orElseThrow(), LobbyStateBroadcast.class);

            assertEquals("LOBBY_CREATED", response.payload().resultCode());
            assertFalse(response.payload().result().get("playerId").isBlank());
            assertTrue(state.payload().players().get(0).host());
            assertEquals(3, response.payload().result().get("availableMapIds").split(",").length);
            assertEquals(2, server.prepareMap("BALANCED_PANGAEA", 2).spawns().size());
            assertTrue(server.isRunning());
        }
    }
}
