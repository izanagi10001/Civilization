package server.network;

import protocol.json.MessageCodec;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;

public final class TcpServer implements AutoCloseable {
    private final TcpServerConfiguration configuration;
    private final MessageCodec codec;
    private final ServerMessageHandler messageHandler;
    private final ServerEventListener eventListener;
    private final ConcurrentHashMap<ConnectionId, ClientConnection> connections = new ConcurrentHashMap<>();
    private final AtomicReference<State> state = new AtomicReference<>(State.NEW);
    private volatile ServerSocket serverSocket;
    private volatile Thread acceptThread;

    public TcpServer(TcpServerConfiguration configuration, ServerMessageHandler messageHandler) {
        this(configuration, new MessageCodec(), messageHandler, ServerEventListener.noop());
    }

    public TcpServer(
            TcpServerConfiguration configuration,
            MessageCodec codec,
            ServerMessageHandler messageHandler,
            ServerEventListener eventListener
    ) {
        this.configuration = Objects.requireNonNull(configuration, "configuration");
        this.codec = Objects.requireNonNull(codec, "codec");
        this.messageHandler = Objects.requireNonNull(messageHandler, "messageHandler");
        this.eventListener = Objects.requireNonNull(eventListener, "eventListener");
    }

    public synchronized void start() throws IOException {
        if (state.get() != State.NEW) throw new IllegalStateException("server can only be started once");
        ServerSocket candidate = new ServerSocket();
        try {
            candidate.setReuseAddress(true);
            candidate.bind(configuration.bindAddress(), configuration.backlog());
            serverSocket = candidate;
            state.set(State.RUNNING);
            Thread thread = new Thread(() -> acceptLoop(candidate), "tcp-server-accept");
            acceptThread = thread;
            thread.start();
            notifyStarted((InetSocketAddress) candidate.getLocalSocketAddress());
        } catch (IOException | RuntimeException exception) {
            state.set(State.STOPPED);
            try {
                candidate.close();
            } catch (IOException ignored) {
            }
            throw exception;
        }
    }

    public boolean isRunning() {
        return state.get() == State.RUNNING;
    }

    public InetSocketAddress localAddress() {
        ServerSocket current = serverSocket;
        if (current == null || !current.isBound()) throw new IllegalStateException("server is not bound");
        return (InetSocketAddress) current.getLocalSocketAddress();
    }

    public int localPort() {
        return localAddress().getPort();
    }

    public int activeConnectionCount() {
        return connections.size();
    }

    public List<ConnectionInfo> activeConnections() {
        return connections.values().stream().map(ClientConnection::info).toList();
    }

    ClientConnection connection(ConnectionId id) {
        return connections.get(Objects.requireNonNull(id, "id"));
    }

    @Override
    public synchronized void close() {
        State previous = state.getAndSet(State.STOPPED);
        if (previous == State.STOPPED) return;
        if (previous == State.NEW) return;
        shutdownResources(true);
        notifyStopped();
    }

    private void acceptLoop(ServerSocket listener) {
        while (state.get() == State.RUNNING) {
            try {
                register(listener.accept());
            } catch (SocketException exception) {
                if (state.get() == State.RUNNING) failAcceptLoop(exception);
                return;
            } catch (IOException | RuntimeException exception) {
                failAcceptLoop(exception);
                return;
            }
        }
    }

    private void register(Socket socket) {
        if (state.get() != State.RUNNING) {
            closeSocket(socket);
            return;
        }
        try {
            socket.setTcpNoDelay(true);
            socket.setKeepAlive(true);
            socket.setSoTimeout(configuration.readTimeoutMillis());
            ConnectionInfo info = new ConnectionInfo(ConnectionId.create(), Instant.now(),
                    String.valueOf(socket.getRemoteSocketAddress()));
            ClientConnection connection = new ClientConnection(info, socket, configuration.maximumFrameBytes(),
                    codec, messageHandler, this::connectionTerminated);
            if (connections.putIfAbsent(info.id(), connection) != null) {
                throw new IllegalStateException("duplicate connection identifier: " + info.id());
            }
            notifyClientConnected(info);
            if (state.get() != State.RUNNING) {
                connection.closeFromServer();
                return;
            }
            connection.start();
        } catch (IOException | RuntimeException exception) {
            closeSocket(socket);
            notifyFailure("initialize-client", exception);
        }
    }

    private void connectionTerminated(ClientConnection connection, ConnectionTermination termination) {
        connections.remove(connection.info().id(), connection);
        try {
            eventListener.onClientDisconnected(connection.info(), termination);
        } catch (RuntimeException ignored) {
        }
    }

    private void failAcceptLoop(Throwable failure) {
        if (!state.compareAndSet(State.RUNNING, State.STOPPED)) return;
        notifyFailure("accept", failure);
        shutdownResources(false);
        notifyStopped();
    }

    private void shutdownResources(boolean waitForAcceptThread) {
        closeServerSocket();
        List<ClientConnection> snapshot = List.copyOf(connections.values());
        snapshot.forEach(ClientConnection::closeFromServer);
        long deadline = System.nanoTime() + configuration.shutdownTimeout().toNanos();
        for (ClientConnection connection : snapshot) {
            long remaining = deadline - System.nanoTime();
            if (remaining <= 0) break;
            try {
                connection.awaitTermination(Duration.ofNanos(remaining));
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                break;
            }
        }
        Thread thread = acceptThread;
        if (waitForAcceptThread && thread != null && thread != Thread.currentThread()) {
            long remaining = deadline - System.nanoTime();
            if (remaining > 0) {
                try {
                    thread.join(Math.max(1, Duration.ofNanos(remaining).toMillis()));
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                }
            }
        }
    }

    private void closeServerSocket() {
        ServerSocket current = serverSocket;
        if (current == null) return;
        try {
            current.close();
        } catch (IOException ignored) {
        }
    }

    private void notifyStarted(InetSocketAddress address) {
        try {
            eventListener.onServerStarted(address);
        } catch (RuntimeException ignored) {
        }
    }

    private void notifyStopped() {
        try {
            eventListener.onServerStopped();
        } catch (RuntimeException ignored) {
        }
    }

    private void notifyClientConnected(ConnectionInfo info) {
        try {
            eventListener.onClientConnected(info);
        } catch (RuntimeException ignored) {
        }
    }

    private void notifyFailure(String operation, Throwable failure) {
        try {
            eventListener.onServerFailure(operation, failure);
        } catch (RuntimeException ignored) {
        }
    }

    private static void closeSocket(Socket socket) {
        try {
            socket.close();
        } catch (IOException ignored) {
        }
    }

    private enum State {
        NEW,
        RUNNING,
        STOPPED
    }
}
