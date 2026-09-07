package client.match;

public record RemoteHexState(
        int row,
        int column,
        String terrain,
        boolean currentlyVisible,
        String resource,
        String territoryOwnerId,
        int riverEdges
) {
}
