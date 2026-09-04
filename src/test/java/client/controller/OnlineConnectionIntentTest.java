package client.controller;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class OnlineConnectionIntentTest {
    @Test
    void connectionInputIsNormalizedBeforeAnyNetworkAdapterReceivesIt() {
        OnlineConnectionIntent create = OnlineConnectionIntent.create(" 127.0.0.1 ", 5050, " Artemis ");
        OnlineConnectionIntent join = OnlineConnectionIntent.join("game.example", 65535,
                "Apollo", " lobby-id ");

        assertEquals("127.0.0.1", create.host());
        assertEquals("Artemis", create.username());
        assertEquals(LobbyEntryMode.CREATE, create.mode());
        assertEquals("lobby-id", join.lobbyId());
        assertEquals(LobbyEntryMode.JOIN, join.mode());
    }

    @Test
    void invalidPortsUsernamesAndMissingLobbyIdsAreRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> OnlineConnectionIntent.create("", 5050, "Artemis"));
        assertThrows(IllegalArgumentException.class,
                () -> OnlineConnectionIntent.create("localhost", 0, "Artemis"));
        assertThrows(IllegalArgumentException.class,
                () -> OnlineConnectionIntent.create("localhost", 5050, ""));
        assertThrows(IllegalArgumentException.class,
                () -> OnlineConnectionIntent.join("localhost", 5050, "Artemis", " "));
    }
}
