package client.match;

import java.time.Instant;

public record RemotePlayerState(String id, String username, Instant createdAt) {
}
