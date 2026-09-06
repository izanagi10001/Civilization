package server.session;

import model.entity.OwnerId;
import protocol.message.ErrorResponse;
import protocol.message.MessageEnvelope;
import protocol.message.MessageFactory;
import protocol.message.SessionResumeRequest;
import server.concurrent.DispatchReport;
import server.concurrent.PostCommitDispatcher;
import server.game.MatchDirectory;
import server.game.OnlineMatch;
import server.identity.ConnectionIdentity;
import server.identity.ConnectionIdentityRegistry;
import server.network.ConnectionId;
import server.network.OutboundMessage;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public final class SessionResumeService {
    private final PlayerSessionRegistry sessions;
    private final ConnectionIdentityRegistry identities;
    private final MatchDirectory matches;
    private final PostCommitDispatcher<OutboundMessage> dispatcher;
    private final MessageFactory messages;

    public SessionResumeService(
            PlayerSessionRegistry sessions,
            ConnectionIdentityRegistry identities,
            MatchDirectory matches,
            PostCommitDispatcher<OutboundMessage> dispatcher
    ) {
        this(sessions, identities, matches, dispatcher, new MessageFactory());
    }

    public SessionResumeService(
            PlayerSessionRegistry sessions,
            ConnectionIdentityRegistry identities,
            MatchDirectory matches,
            PostCommitDispatcher<OutboundMessage> dispatcher,
            MessageFactory messages
    ) {
        this.sessions = Objects.requireNonNull(sessions, "sessions");
        this.identities = Objects.requireNonNull(identities, "identities");
        this.matches = Objects.requireNonNull(matches, "matches");
        this.dispatcher = Objects.requireNonNull(dispatcher, "dispatcher");
        this.messages = Objects.requireNonNull(messages, "messages");
    }

    public synchronized boolean resume(
            ConnectionId connectionId,
            MessageEnvelope<SessionResumeRequest> request
    ) {
        Objects.requireNonNull(connectionId, "connectionId");
        Objects.requireNonNull(request, "request");
        Optional<ConnectionIdentity> temporary = identities.find(connectionId).filter(identities::isCurrent);
        if (temporary.isEmpty()) {
            reject(connectionId, request, "AUTHENTICATION_REQUIRED",
                    "The connection has no temporary server identity.", true);
            return false;
        }
        OwnerId playerId;
        try {
            playerId = OwnerId.parse(request.payload().playerId());
        } catch (IllegalArgumentException exception) {
            reject(connectionId, request, "INVALID_PLAYER_ID",
                    "The requested player identifier is invalid.", false);
            return false;
        }
        if (sessions.authenticate(playerId, request.payload().resumeToken()).isEmpty()) {
            reject(connectionId, request, "INVALID_RESUME_TOKEN",
                    "The reconnect credential is invalid.", false);
            return false;
        }
        Optional<OnlineMatch> match = matches.matchForPlayer(playerId);
        if (match.isEmpty()) {
            reject(connectionId, request, "MATCH_NOT_FOUND",
                    "No active match belongs to this reconnect credential.", false);
            return false;
        }
        if (!match.orElseThrow().canReconnect(playerId)) {
            reject(connectionId, request, "PLAYER_ALREADY_CONNECTED",
                    "This player is already connected to the match.", true);
            return false;
        }
        OwnerId temporaryPlayerId = temporary.orElseThrow().playerId();
        try {
            identities.resumeDisconnected(connectionId, playerId);
        } catch (IllegalStateException exception) {
            reject(connectionId, request, "PLAYER_ALREADY_CONNECTED",
                    "This player already has another active connection.", true);
            return false;
        }
        if (match.orElseThrow().reconnect(playerId, connectionId, request, messages).stateChanged()) {
            return true;
        }
        identities.reauthenticate(connectionId, temporaryPlayerId);
        reject(connectionId, request, "RESUME_RACE_LOST",
                "Another connection resumed this player first.", true);
        return false;
    }

    private DispatchReport reject(
            ConnectionId connectionId,
            MessageEnvelope<SessionResumeRequest> request,
            String code,
            String message,
            boolean retryable
    ) {
        ErrorResponse error = new ErrorResponse(code, message, retryable, Map.of());
        return dispatcher.dispatch(List.of(new OutboundMessage(
                connectionId, messages.error(request, error))));
    }
}
