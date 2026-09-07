package server.validation;

import model.entity.OwnerId;
import protocol.message.ActionRequest;
import protocol.message.MessageEnvelope;
import server.identity.ConnectionIdentity;

import java.util.Objects;
import java.util.Optional;

public record AuthenticatedAction(
        ConnectionIdentity identity,
        MessageEnvelope<ActionRequest> message
) {
    public AuthenticatedAction {
        Objects.requireNonNull(identity, "identity");
        Objects.requireNonNull(message, "message");
    }

    public OwnerId playerId() {
        return identity.playerId();
    }

    public ActionRequest request() {
        return message.payload();
    }

    public Optional<String> argument(String name) {
        Objects.requireNonNull(name, "name");
        return Optional.ofNullable(request().arguments().get(name))
                .map(String::trim)
                .filter(value -> !value.isEmpty());
    }
}
