package client.match;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

public record RemoteTradeOffer(
        String id,
        Instant createdAt,
        String requesterId,
        String requesterUsername,
        String recipientId,
        String recipientUsername,
        Map<String, Integer> offeredResources,
        Map<String, Integer> requestedResources
) {
    private static final List<String> RESOURCE_ORDER = List.of("FOOD", "WOOD", "STONE", "IRON");

    public RemoteTradeOffer {
        id = requireText(id, "id");
        Objects.requireNonNull(createdAt, "createdAt");
        requesterId = requireText(requesterId, "requesterId");
        requesterUsername = requireText(requesterUsername, "requesterUsername");
        recipientId = requireText(recipientId, "recipientId");
        recipientUsername = requireText(recipientUsername, "recipientUsername");
        offeredResources = Map.copyOf(Objects.requireNonNull(offeredResources, "offeredResources"));
        requestedResources = Map.copyOf(Objects.requireNonNull(requestedResources, "requestedResources"));
        if (requesterId.equals(recipientId) || offeredResources.isEmpty() || requestedResources.isEmpty()) {
            throw new IllegalArgumentException("invalid remote trade offer");
        }
    }

    public boolean incomingFor(String playerId) {
        return recipientId.equals(playerId);
    }

    public boolean outgoingFor(String playerId) {
        return requesterId.equals(playerId);
    }

    public String summary() {
        return summarize(offeredResources) + "  ⇄  " + summarize(requestedResources);
    }

    private static String summarize(Map<String, Integer> resources) {
        return RESOURCE_ORDER.stream().filter(resources::containsKey)
                .map(type -> resources.get(type) + " " + type)
                .collect(Collectors.joining(" + "));
    }

    private static String requireText(String value, String field) {
        String text = Objects.requireNonNull(value, field).trim();
        if (text.isEmpty()) throw new IllegalArgumentException(field + " cannot be blank");
        return text;
    }
}
