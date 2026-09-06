package server.bootstrap;

import protocol.json.MessageCodec;
import protocol.message.MessageType;
import server.chat.ChatServerMessageHandler;
import server.chat.ChatService;
import server.identity.ConnectionIdentityRegistry;
import server.game.MatchDirectory;
import server.game.MatchServerMessageHandler;
import server.lobby.LobbyConfiguration;
import server.lobby.LobbyDirectory;
import server.lobby.LobbyServerMessageHandler;
import server.lobby.LobbyService;
import server.map.MultiplayerMapCatalog;
import server.map.PreparedMultiplayerMap;
import server.network.DeferredServerEventListener;
import server.network.DeferredServerMessageHandler;
import server.network.EphemeralIdentityLifecycleListener;
import server.network.LobbyConnectionLifecycleListener;
import server.network.MatchConnectionLifecycleListener;
import server.network.ServerMessageHandler;
import server.network.ServerMessageRouter;
import server.network.TcpMessageDispatcher;
import server.network.TcpServer;
import server.network.TcpServerConfiguration;
import server.persistence.FileMatchSaveStore;
import server.persistence.MatchSaveStore;
import server.session.PlayerSessionRegistry;
import server.session.SessionResumeServerMessageHandler;
import server.session.SessionResumeService;

import java.io.IOException;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;

public final class LobbyServerApplication implements AutoCloseable {
    private final TcpServer server;
    private final MultiplayerMapCatalog maps;
    private final MatchDirectory matches;
    private final AtomicBoolean closed = new AtomicBoolean();

    private LobbyServerApplication(TcpServer server, MultiplayerMapCatalog maps, MatchDirectory matches) {
        this.server = server;
        this.maps = maps;
        this.matches = matches;
    }

    public static LobbyServerApplication start(int port) throws IOException {
        return start(port, new FileMatchSaveStore(Path.of("online-server-data", "matches")));
    }

    public static LobbyServerApplication start(int port, MatchSaveStore saves) throws IOException {
        ConnectionIdentityRegistry identities = new ConnectionIdentityRegistry();
        DeferredServerMessageHandler inbound = new DeferredServerMessageHandler();
        DeferredServerEventListener events = new DeferredServerEventListener();
        TcpServer server = new TcpServer(TcpServerConfiguration.defaults(port),
                new MessageCodec(), inbound, events);
        MultiplayerMapCatalog maps = MultiplayerMapCatalog.standard();
        PlayerSessionRegistry sessions = new PlayerSessionRegistry();
        LobbyDirectory directory = new LobbyDirectory(new LobbyConfiguration(2, 4, maps.availableMapIds()));
        TcpMessageDispatcher dispatcher = new TcpMessageDispatcher(server);
        MatchDirectory matches = new MatchDirectory(maps, identities, dispatcher,
                Objects.requireNonNull(saves, "saves"));
        LobbyService lobbies = new LobbyService(directory, identities, dispatcher,
                new protocol.message.MessageFactory(), matches, sessions);
        LobbyServerMessageHandler lobbyHandler = new LobbyServerMessageHandler(lobbies);
        MatchServerMessageHandler matchHandler = new MatchServerMessageHandler(matches);
        SessionResumeServerMessageHandler resumeHandler = new SessionResumeServerMessageHandler(
                new SessionResumeService(sessions, identities, matches, dispatcher));
        ChatServerMessageHandler chatHandler = new ChatServerMessageHandler(
                new ChatService(identities, directory, matches, dispatcher));
        EnumMap<MessageType, ServerMessageHandler> routes = new EnumMap<>(MessageType.class);
        lobbyHandler.handledTypes().forEach(type -> routes.put(type, lobbyHandler));
        routes.put(MessageType.ACTION_REQUEST, matchHandler);
        routes.put(MessageType.SESSION_RESUME_REQUEST, resumeHandler);
        routes.put(MessageType.CHAT_SEND_REQUEST, chatHandler);
        inbound.bind(new ServerMessageRouter(Map.copyOf(routes)));
        events.bind(new EphemeralIdentityLifecycleListener(identities,
                new MatchConnectionLifecycleListener(matches,
                        new LobbyConnectionLifecycleListener(lobbies))));
        LobbyServerApplication application = new LobbyServerApplication(server, maps, matches);
        try {
            server.start();
            return application;
        } catch (IOException | RuntimeException exception) {
            application.close();
            throw exception;
        }
    }

    public int port() {
        return server.localPort();
    }

    public boolean isRunning() {
        return server.isRunning();
    }

    public PreparedMultiplayerMap prepareMap(String mapId, int playerCount) {
        return maps.prepare(mapId, playerCount);
    }

    public int matchCount() {
        return matches.matchCount();
    }

    @Override
    public void close() {
        if (closed.compareAndSet(false, true)) {
            server.close();
            matches.close();
        }
    }
}
