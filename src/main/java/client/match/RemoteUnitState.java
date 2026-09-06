package client.match;

public record RemoteUnitState(
        String id,
        String ownerId,
        String type,
        int row,
        int column,
        int hitPoints,
        int maxHitPoints,
        int actionPoints,
        int maxActionPoints
) {
    public boolean ownedBy(String playerId) {
        return ownerId.equals(playerId);
    }
}
