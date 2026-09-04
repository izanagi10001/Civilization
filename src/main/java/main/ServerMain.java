package main;

import server.bootstrap.LobbyServerApplication;

public final class ServerMain {
    private static final int DEFAULT_PORT = 5050;

    private ServerMain() {
    }

    public static void main(String[] args) throws Exception {
        int port = parsePort(args);
        LobbyServerApplication server = LobbyServerApplication.start(port);
        Runtime.getRuntime().addShutdownHook(new Thread(server::close, "lobby-server-shutdown"));
        System.out.println("Civilization VI lobby server is listening on TCP port " + server.port());
        System.out.println("Keep this process running while players use Online Multiplayer.");
    }

    private static int parsePort(String[] args) {
        if (args.length == 0) return DEFAULT_PORT;
        if (args.length != 1) throw new IllegalArgumentException("Usage: ServerMain [port]");
        try {
            int port = Integer.parseInt(args[0]);
            if (port < 1 || port > 65_535) throw new NumberFormatException();
            return port;
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("Server port must be between 1 and 65535", exception);
        }
    }
}
