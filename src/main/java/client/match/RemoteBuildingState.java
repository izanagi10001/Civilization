package client.match;

public record RemoteBuildingState(
        String id,
        String ownerId,
        String type,
        int row,
        int column,
        int hitPoints,
        int maxHitPoints
) {
}
