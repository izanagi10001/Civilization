package server.map;

import java.util.Set;

public interface MultiplayerMapTemplate {
    String id();

    String displayName();

    Set<Integer> supportedPlayerCounts();

    PreparedMultiplayerMap create(int playerCount);
}
