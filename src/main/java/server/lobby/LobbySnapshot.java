package server.lobby;

import model.entity.OwnerId;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public record LobbySnapshot(
        LobbyId id,
        Instant createdAt,
        long revision,
        LobbyStatus status,
        OwnerId hostPlayerId,
        Optional<String> selectedMapId,
        List<LobbyMemberSnapshot> members
) {
    public LobbySnapshot {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(createdAt, "createdAt");
        if (revision < 1) throw new IllegalArgumentException("revision must be positive");
        Objects.requireNonNull(status, "status");
        Objects.requireNonNull(hostPlayerId, "hostPlayerId");
        selectedMapId = Objects.requireNonNull(selectedMapId, "selectedMapId");
        members = List.copyOf(Objects.requireNonNull(members, "members"));
        if (members.isEmpty()) throw new IllegalArgumentException("snapshot must contain a member");
        long hosts = members.stream().filter(LobbyMemberSnapshot::host).count();
        if (hosts != 1 || members.stream().noneMatch(member -> member.host()
                && member.playerId().equals(hostPlayerId))) {
            throw new IllegalArgumentException("snapshot host is inconsistent");
        }
    }
}
