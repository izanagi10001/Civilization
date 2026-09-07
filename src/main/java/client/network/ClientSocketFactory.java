package client.network;

import java.io.IOException;
import java.net.Socket;

@FunctionalInterface
interface ClientSocketFactory {
    Socket create() throws IOException;
}
