package server.persistence;

import server.game.AuthoritativeMatchState;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.util.Objects;

public final class MatchSaveCodec {
    public MatchSaveData encode(AuthoritativeMatchState state, long revision) {
        AuthoritativeMatchState match = Objects.requireNonNull(state, "state");
        if (revision != match.revision()) {
            throw new IllegalArgumentException("coordinator and aggregate revisions differ");
        }
        try (ByteArrayOutputStream bytes = new ByteArrayOutputStream();
             ObjectOutputStream output = new ObjectOutputStream(bytes)) {
            output.writeObject(match);
            output.flush();
            return new MatchSaveData(match.id(), revision, bytes.toByteArray());
        } catch (IOException exception) {
            throw new MatchPersistenceException("Could not serialize online match", exception);
        }
    }

    public AuthoritativeMatchState decode(MatchSaveData save) {
        MatchSaveData data = Objects.requireNonNull(save, "save");
        try (ObjectInputStream input = new ObjectInputStream(new ByteArrayInputStream(data.payload()))) {
            Object decoded = input.readObject();
            if (!(decoded instanceof AuthoritativeMatchState match)) {
                throw new MatchPersistenceException("Online save contains an unsupported aggregate");
            }
            if (!match.id().equals(data.matchId()) || match.revision() != data.revision()) {
                throw new MatchPersistenceException("Online save metadata is inconsistent");
            }
            return match;
        } catch (IOException | ClassNotFoundException exception) {
            throw new MatchPersistenceException("Could not deserialize online match", exception);
        }
    }
}
