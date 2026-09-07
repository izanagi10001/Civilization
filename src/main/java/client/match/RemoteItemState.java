package client.match;

import java.time.Instant;

public record RemoteItemState(String id, Instant createdAt, String type) {
}
