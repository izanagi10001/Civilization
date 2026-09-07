package server.network;

import server.concurrent.DispatchReport;
import server.concurrent.PostCommitDispatcher;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class TcpMessageDispatcher implements PostCommitDispatcher<OutboundMessage> {
    private final TcpServer server;

    public TcpMessageDispatcher(TcpServer server) {
        this.server = Objects.requireNonNull(server, "server");
    }

    @Override
    public DispatchReport dispatch(List<OutboundMessage> outboundMessages) {
        List<OutboundMessage> messages = List.copyOf(Objects.requireNonNull(outboundMessages,
                "outboundMessages"));
        List<String> failures = new ArrayList<>();
        int delivered = 0;
        for (OutboundMessage outbound : messages) {
            ClientConnection connection = server.connection(outbound.recipient());
            if (connection == null || !connection.isOpen()) {
                failures.add("Connection is unavailable: " + outbound.recipient());
                continue;
            }
            try {
                connection.send(outbound.message());
                delivered++;
            } catch (IOException | RuntimeException exception) {
                String detail = Objects.requireNonNullElse(exception.getMessage(), "no detail");
                failures.add(outbound.recipient() + " -> " + exception.getClass().getSimpleName()
                        + ": " + detail);
            }
        }
        return new DispatchReport(messages.size(), delivered, failures);
    }
}
