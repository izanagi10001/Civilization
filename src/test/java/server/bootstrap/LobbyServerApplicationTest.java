package server.bootstrap;

import org.junit.jupiter.api.Test;
import protocol.json.MessageCodec;
import protocol.message.LobbyCommandResponse;
import protocol.message.LobbyCreateRequest;
import protocol.message.LobbyStateBroadcast;
import protocol.message.LobbyJoinRequest;
import protocol.message.LobbyMapSelectionRequest;
import protocol.message.LobbyReadyRequest;
import protocol.message.LobbyStartRequest;
import protocol.message.ActionRequest;
import protocol.message.ActionResponse;
import protocol.message.ErrorResponse;
import protocol.message.StateUpdateBroadcast;
import protocol.message.SessionResumeRequest;
import protocol.message.SessionResumeResponse;
import protocol.message.ChatSendRequest;
import protocol.message.ChatSendResponse;
import protocol.message.ChatMessageBroadcast;
import protocol.message.MessageEnvelope;
import protocol.message.MessageFactory;
import protocol.transport.MessageFrameReader;
import protocol.transport.MessageFrameWriter;
import server.network.TcpServerConfiguration;
import server.persistence.MatchSaveStore;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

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

    @Test
    void productionServerStartsAFilteredMatchAndEnforcesTurnOrderOverTcp() throws Exception {
        MessageFactory messages = new MessageFactory();
        try (LobbyServerApplication server = LobbyServerApplication.start(0, MatchSaveStore.inMemory());
             WireClient host = new WireClient(server.port());
             WireClient guest = new WireClient(server.port())) {
            host.send(messages.lobbyCreateRequest(new LobbyCreateRequest("Host")));
            LobbyCommandResponse created = host.read(LobbyCommandResponse.class).payload();
            host.read(LobbyStateBroadcast.class);
            String lobbyId = created.lobbyId();
            String hostId = created.result().get("playerId");

            guest.send(messages.lobbyJoinRequest(new LobbyJoinRequest(lobbyId, "Guest")));
            LobbyCommandResponse joined = guest.read(LobbyCommandResponse.class).payload();
            guest.read(LobbyStateBroadcast.class);
            host.read(LobbyStateBroadcast.class);
            String guestId = joined.result().get("playerId");

            host.send(messages.lobbyMapSelectionRequest(
                    new LobbyMapSelectionRequest(lobbyId, "BALANCED_PANGAEA")));
            host.read(LobbyCommandResponse.class);
            host.read(LobbyStateBroadcast.class);
            guest.read(LobbyStateBroadcast.class);
            host.send(messages.lobbyReadyRequest(new LobbyReadyRequest(lobbyId, true)));
            host.read(LobbyCommandResponse.class);
            host.read(LobbyStateBroadcast.class);
            guest.read(LobbyStateBroadcast.class);
            guest.send(messages.lobbyReadyRequest(new LobbyReadyRequest(lobbyId, true)));
            guest.read(LobbyCommandResponse.class);
            guest.read(LobbyStateBroadcast.class);
            host.read(LobbyStateBroadcast.class);

            host.send(messages.lobbyStartRequest(new LobbyStartRequest(lobbyId)));
            host.read(LobbyCommandResponse.class);
            host.read(LobbyStateBroadcast.class);
            guest.read(LobbyStateBroadcast.class);
            StateUpdateBroadcast hostState = host.read(StateUpdateBroadcast.class).payload();
            StateUpdateBroadcast guestState = guest.read(StateUpdateBroadcast.class).payload();

            assertEquals(1, server.matchCount());
            assertEquals(hostId, hostState.visibleState().get("local.playerId"));
            assertEquals(guestId, guestState.visibleState().get("local.playerId"));
            assertNotEquals(hostState.visibleState(), guestState.visibleState());
            assertEquals("true", hostState.visibleState().get("local.activeTurn"));
            assertEquals("false", guestState.visibleState().get("local.activeTurn"));

            guest.send(messages.actionRequest(new ActionRequest("END_TURN", java.util.Map.of())));
            ErrorResponse rejected = guest.read(ErrorResponse.class).payload();
            assertEquals("NOT_ACTIVE_PLAYER", rejected.code());

            host.send(messages.actionRequest(new ActionRequest("END_TURN", java.util.Map.of())));
            assertEquals("TURN_ENDED", host.read(ActionResponse.class).payload().resultCode());
            StateUpdateBroadcast advancedHost = host.read(StateUpdateBroadcast.class).payload();
            StateUpdateBroadcast advancedGuest = guest.read(StateUpdateBroadcast.class).payload();
            assertEquals(2, advancedHost.revision());
            assertEquals("false", advancedHost.visibleState().get("local.activeTurn"));
            assertEquals("true", advancedGuest.visibleState().get("local.activeTurn"));
        }
    }

    @Test
    void disconnectedPlayerSecurelyResumesAndChatRemainsIndependentOfTurns() throws Exception {
        MessageFactory messages = new MessageFactory();
        try (LobbyServerApplication server = LobbyServerApplication.start(0, MatchSaveStore.inMemory());
             WireClient host = new WireClient(server.port());
             WireClient guest = new WireClient(server.port())) {
            host.send(messages.lobbyCreateRequest(new LobbyCreateRequest("Host")));
            LobbyCommandResponse created = host.read(LobbyCommandResponse.class).payload();
            host.read(LobbyStateBroadcast.class);
            String lobbyId = created.lobbyId();
            String hostId = created.result().get("playerId");
            String resumeToken = created.result().get("resumeToken");
            assertTrue(resumeToken.length() >= 32);

            guest.send(messages.lobbyJoinRequest(new LobbyJoinRequest(lobbyId, "Guest")));
            LobbyCommandResponse joined = guest.read(LobbyCommandResponse.class).payload();
            guest.read(LobbyStateBroadcast.class);
            host.read(LobbyStateBroadcast.class);
            host.send(messages.lobbyMapSelectionRequest(
                    new LobbyMapSelectionRequest(lobbyId, "BALANCED_PANGAEA")));
            host.read(LobbyCommandResponse.class);
            host.read(LobbyStateBroadcast.class);
            guest.read(LobbyStateBroadcast.class);
            host.send(messages.lobbyReadyRequest(new LobbyReadyRequest(lobbyId, true)));
            host.read(LobbyCommandResponse.class);
            host.read(LobbyStateBroadcast.class);
            guest.read(LobbyStateBroadcast.class);
            guest.send(messages.lobbyReadyRequest(new LobbyReadyRequest(lobbyId, true)));
            guest.read(LobbyCommandResponse.class);
            guest.read(LobbyStateBroadcast.class);
            host.read(LobbyStateBroadcast.class);
            host.send(messages.lobbyStartRequest(new LobbyStartRequest(lobbyId)));
            host.read(LobbyCommandResponse.class);
            host.read(LobbyStateBroadcast.class);
            guest.read(LobbyStateBroadcast.class);
            host.read(StateUpdateBroadcast.class);
            guest.read(StateUpdateBroadcast.class);

            host.close();
            StateUpdateBroadcast disconnected = guest.read(StateUpdateBroadcast.class).payload();
            assertEquals("PLAYER_DISCONNECTED", disconnected.reason());
            assertEquals("false", disconnected.visibleState().get("players.0.connected"));

            try (WireClient resumed = new WireClient(server.port())) {
                resumed.send(messages.sessionResumeRequest(new SessionResumeRequest(hostId, resumeToken + "x")));
                assertEquals("INVALID_RESUME_TOKEN", resumed.read(ErrorResponse.class).payload().code());
                resumed.send(messages.sessionResumeRequest(new SessionResumeRequest(hostId, resumeToken)));
                SessionResumeResponse response = resumed.read(SessionResumeResponse.class).payload();
                StateUpdateBroadcast resumedState = resumed.read(StateUpdateBroadcast.class).payload();
                StateUpdateBroadcast guestState = guest.read(StateUpdateBroadcast.class).payload();
                assertEquals("SESSION_RESUMED", response.resultCode());
                assertEquals("true", resumedState.visibleState().get("players.0.connected"));
                assertEquals(response.revision(), guestState.revision());

                guest.send(messages.chatSendRequest(new ChatSendRequest("Still here")));
                assertEquals("CHAT_SENT", guest.read(ChatSendResponse.class).payload().resultCode());
                ChatMessageBroadcast guestChat = guest.read(ChatMessageBroadcast.class).payload();
                ChatMessageBroadcast hostChat = resumed.read(ChatMessageBroadcast.class).payload();
                assertEquals("Guest", guestChat.senderUsername());
                assertEquals(joined.result().get("playerId"), guestChat.senderPlayerId());
                assertEquals(guestChat, hostChat);

                guest.send(messages.actionRequest(new ActionRequest("REQUEST_STATE", java.util.Map.of())));
                guest.read(ActionResponse.class);
                assertEquals(response.revision(), guest.read(StateUpdateBroadcast.class).payload().revision());
            }
        }
    }

    private static final class WireClient implements AutoCloseable {
        private final Socket socket = new Socket();
        private final MessageCodec codec = new MessageCodec();
        private final MessageFrameWriter writer;
        private final MessageFrameReader reader;

        private WireClient(int port) throws Exception {
            socket.connect(new InetSocketAddress(InetAddress.getLoopbackAddress(), port), 2_000);
            socket.setSoTimeout(5_000);
            writer = new MessageFrameWriter(socket.getOutputStream(),
                    TcpServerConfiguration.DEFAULT_MAXIMUM_FRAME_BYTES);
            reader = new MessageFrameReader(socket.getInputStream(),
                    TcpServerConfiguration.DEFAULT_MAXIMUM_FRAME_BYTES);
        }

        private void send(MessageEnvelope<? extends protocol.message.ProtocolMessage> message) throws Exception {
            writer.write(codec.encode(message));
        }

        private <T extends protocol.message.ProtocolMessage> MessageEnvelope<T> read(Class<T> type)
                throws Exception {
            return codec.decode(reader.read().orElseThrow(), type);
        }

        @Override
        public void close() throws Exception {
            socket.close();
        }
    }
}
