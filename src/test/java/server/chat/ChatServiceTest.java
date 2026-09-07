package server.chat;

import model.entity.OwnerId;
import org.junit.jupiter.api.Test;
import protocol.message.ChatMessageBroadcast;
import protocol.message.ChatSendRequest;
import protocol.message.ChatSendResponse;
import protocol.message.ErrorResponse;
import protocol.message.MessageFactory;
import server.concurrent.DispatchReport;
import server.game.MatchDirectory;
import server.identity.ConnectionIdentityRegistry;
import server.lobby.LobbyConfiguration;
import server.lobby.LobbyDirectory;
import server.map.MultiplayerMapCatalog;
import server.network.ConnectionId;
import server.network.OutboundMessage;
import server.persistence.InMemoryMatchSaveStore;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChatServiceTest {
    @Test
    void authenticatedLobbyMessageUsesServerIdentityAndBroadcastsToEveryMember() {
        ConnectionIdentityRegistry identities = new ConnectionIdentityRegistry();
        OwnerId host = OwnerId.create();
        OwnerId guest = OwnerId.create();
        ConnectionId hostConnection = ConnectionId.create();
        ConnectionId guestConnection = ConnectionId.create();
        identities.authenticate(hostConnection, host);
        identities.authenticate(guestConnection, guest);
        LobbyDirectory lobbies = new LobbyDirectory(new LobbyConfiguration(2, 4, Set.of("MAP")));
        var created = lobbies.create(host, "Host");
        lobbies.join(created.lobbyId(), guest, "Guest");
        CopyOnWriteArrayList<OutboundMessage> outbound = new CopyOnWriteArrayList<>();
        try (MatchDirectory matches = new MatchDirectory(MultiplayerMapCatalog.standard(), identities,
                sent -> DispatchReport.complete(sent.size()), new InMemoryMatchSaveStore())) {
            ChatMessageLog log = new ChatMessageLog();
            ChatService chat = new ChatService(identities, lobbies, matches, sent -> {
                outbound.addAll(sent);
                return DispatchReport.complete(sent.size());
            }, new MessageFactory(), log,
                    Clock.fixed(Instant.parse("2026-09-06T12:30:00Z"), ZoneOffset.UTC),
                    () -> UUID.fromString("a0000000-0000-0000-0000-000000000001"));

            chat.send(guestConnection, new MessageFactory().chatSendRequest(new ChatSendRequest("Hello")));

            assertEquals(3, outbound.size());
            assertTrue(outbound.get(0).message().payload() instanceof ChatSendResponse);
            List<ChatMessageBroadcast> broadcasts = outbound.stream().map(OutboundMessage::message)
                    .map(message -> message.payload()).filter(ChatMessageBroadcast.class::isInstance)
                    .map(ChatMessageBroadcast.class::cast).toList();
            assertEquals(2, broadcasts.size());
            assertEquals("Guest", broadcasts.get(0).senderUsername());
            assertEquals(guest.toString(), broadcasts.get(0).senderPlayerId());
            assertEquals("Hello", broadcasts.get(0).text());
            assertEquals(1, log.history("lobby:" + created.lobbyId()).size());
        }
    }

    @Test
    void unauthenticatedConnectionGetsPreciseErrorAndNoBroadcast() {
        ConnectionIdentityRegistry identities = new ConnectionIdentityRegistry();
        LobbyDirectory lobbies = new LobbyDirectory(new LobbyConfiguration(2, 4, Set.of("MAP")));
        CopyOnWriteArrayList<OutboundMessage> outbound = new CopyOnWriteArrayList<>();
        try (MatchDirectory matches = new MatchDirectory(MultiplayerMapCatalog.standard(), identities,
                sent -> DispatchReport.complete(sent.size()), new InMemoryMatchSaveStore())) {
            ChatService chat = new ChatService(identities, lobbies, matches, sent -> {
                outbound.addAll(sent);
                return DispatchReport.complete(sent.size());
            });

            chat.send(ConnectionId.create(),
                    new MessageFactory().chatSendRequest(new ChatSendRequest("forged")));

            assertEquals(1, outbound.size());
            ErrorResponse error = (ErrorResponse) outbound.get(0).message().payload();
            assertEquals("AUTHENTICATION_REQUIRED", error.code());
        }
    }
}
