package server.bootstrap;

import protocol.json.MessageCodec;
import protocol.message.MessageType;
import server.identity.ConnectionIdentityRegistry;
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
import server.network.ServerMessageHandler;
import server.network.ServerMessageRouter;
import server.network.TcpMessageDispatcher;
import server.network.TcpServer;
import server.network.TcpServerConfiguration;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Collectors;

public final class LobbyServerApplication implements AutoCloseable {
    private final TcpServer server;
    private final MultiplayerMapCatalog maps;
    private final AtomicBoolean closed = new AtomicBoolean();

    private LobbyServerApplication(TcpServer server, MultiplayerMapCatalog maps) {
        this.server = server;
        this.maps = maps;
    }

    public static LobbyServerApplication start(int port) throws IOException {
        ConnectionIdentityRegistry identities = new ConnectionIdentityRegistry();
        DeferredServerMessageHandler inbound = new DeferredServerMessageHandler();
        DeferredServerEventListener events = new DeferredServerEventListener();
        TcpServer server = new TcpServer(TcpServerConfiguration.defaults(port),
                new MessageCodec(), inbound, events);
        MultiplayerMapCatalog maps = MultiplayerMapCatalog.standard();
        LobbyDirectory directory = new LobbyDirectory(new LobbyConfiguration(2, 4, maps.availableMapIds()));
        LobbyService lobbies = new LobbyService(directory, identities, new TcpMessageDispatcher(server));
        LobbyServerMessageHandler lobbyHandler = new LobbyServerMessageHandler(lobbies);
        Map<MessageType, ServerMessageHandler> routes = lobbyHandler.handledTypes().stream()
                .collect(Collectors.toUnmodifiableMap(type -> type, type -> lobbyHandler));
        inbound.bind(new ServerMessageRouter(routes));
        events.bind(new EphemeralIdentityLifecycleListener(identities,
                new LobbyConnectionLifecycleListener(lobbies)));
        LobbyServerApplication application = new LobbyServerApplication(server, maps);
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

    @Override
    public void close() {
        if (closed.compareAndSet(false, true)) server.close();
    }
}
