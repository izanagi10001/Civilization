package server.chat;

import model.entity.OwnerId;
import protocol.message.ChatMessageBroadcast;
import protocol.message.ChatSendRequest;
import protocol.message.ChatSendResponse;
import protocol.message.ErrorResponse;
import protocol.message.MessageEnvelope;
import protocol.message.MessageFactory;
import server.concurrent.DispatchReport;
import server.concurrent.PostCommitDispatcher;
import server.game.MatchDirectory;
import server.identity.ConnectionIdentity;
import server.identity.ConnectionIdentityRegistry;
import server.lobby.LobbyDirectory;
import server.lobby.LobbySnapshot;
import server.network.ConnectionId;
import server.network.OutboundMessage;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

public final class ChatService {
    private final ConnectionIdentityRegistry identities;
    private final LobbyDirectory lobbies;
    private final MatchDirectory matches;
    private final PostCommitDispatcher<OutboundMessage> dispatcher;
    private final MessageFactory messages;
    private final ChatMessageLog log;
    private final Clock clock;
    private final Supplier<UUID> identifiers;

    public ChatService(
            ConnectionIdentityRegistry identities,
            LobbyDirectory lobbies,
            MatchDirectory matches,
            PostCommitDispatcher<OutboundMessage> dispatcher
    ) {
        this(identities, lobbies, matches, dispatcher, new MessageFactory(), new ChatMessageLog(),
                Clock.systemUTC(), UUID::randomUUID);
    }

    public ChatService(
            ConnectionIdentityRegistry identities,
            LobbyDirectory lobbies,
            MatchDirectory matches,
            PostCommitDispatcher<OutboundMessage> dispatcher,
            MessageFactory messages,
            ChatMessageLog log,
            Clock clock,
            Supplier<UUID> identifiers
    ) {
        this.identities = Objects.requireNonNull(identities, "identities");
        this.lobbies = Objects.requireNonNull(lobbies, "lobbies");
        this.matches = Objects.requireNonNull(matches, "matches");
        this.dispatcher = Objects.requireNonNull(dispatcher, "dispatcher");
        this.messages = Objects.requireNonNull(messages, "messages");
        this.log = Objects.requireNonNull(log, "log");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.identifiers = Objects.requireNonNull(identifiers, "identifiers");
    }

    public DispatchReport send(ConnectionId connectionId, MessageEnvelope<ChatSendRequest> request) {
        Optional<ConnectionIdentity> identity = identities.find(
                Objects.requireNonNull(connectionId, "connectionId")).filter(identities::isCurrent);
        if (identity.isEmpty()) {
            return reject(connectionId, request, "AUTHENTICATION_REQUIRED",
                    "Authentication is required before sending chat messages.", true);
        }
        OwnerId sender = identity.orElseThrow().playerId();
        Optional<ChatAudience> audience = matches.chatAudience(sender).or(() -> lobbyAudience(sender));
        if (audience.isEmpty()) {
            return reject(connectionId, request, "CHAT_CHANNEL_NOT_FOUND",
                    "The authenticated player is not in a lobby or active match.", false);
        }
        ChatAudience channel = audience.orElseThrow();
        ChatMessageBroadcast message = new ChatMessageBroadcast(
                Objects.requireNonNull(identifiers.get(), "generated chat identifier").toString(),
                clock.instant(), channel.channelId(), sender.toString(), channel.senderUsername(),
                request.payload().text());
        log.append(message);
        ArrayList<OutboundMessage> outbound = new ArrayList<>();
        outbound.add(new OutboundMessage(connectionId, messages.chatSendResponse(request,
                new ChatSendResponse(message.id(), "CHAT_SENT"))));
        channel.recipients().stream().map(identities::connectionFor).flatMap(Optional::stream)
                .map(recipient -> new OutboundMessage(recipient, messages.chatMessage(message)))
                .forEach(outbound::add);
        return dispatcher.dispatch(outbound);
    }

    public List<ChatMessageBroadcast> history(String channelId) {
        return log.history(channelId);
    }

    private Optional<ChatAudience> lobbyAudience(OwnerId sender) {
        return lobbies.lobbyOf(sender).flatMap(lobbies::snapshot).flatMap(snapshot -> fromLobby(sender, snapshot));
    }

    private static Optional<ChatAudience> fromLobby(OwnerId sender, LobbySnapshot lobby) {
        return lobby.members().stream().filter(member -> member.playerId().equals(sender)).findFirst()
                .map(member -> new ChatAudience("lobby:" + lobby.id(), member.username(),
                        lobby.members().stream().map(player -> player.playerId()).toList()));
    }

    private DispatchReport reject(
            ConnectionId connectionId,
            MessageEnvelope<ChatSendRequest> request,
            String code,
            String message,
            boolean retryable
    ) {
        ErrorResponse error = new ErrorResponse(code, message, retryable, Map.of());
        return dispatcher.dispatch(List.of(new OutboundMessage(connectionId, messages.error(request, error))));
    }
}
