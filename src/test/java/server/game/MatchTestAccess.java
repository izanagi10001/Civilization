package server.game;

public final class MatchTestAccess {
    private MatchTestAccess() {
    }

    public static AuthoritativeMatchState twoPlayerMatch() {
        return MatchTestFactory.create(2).state();
    }
}
