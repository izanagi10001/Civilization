package server.action;

import server.network.OutboundMessage;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;

public record ActionMutationResult(
        boolean stateChanged,
        String resultCode,
        Map<String, String> details,
        List<OutboundMessage> notifications
) {
    private static final Pattern TOKEN = Pattern.compile("[A-Z][A-Z0-9_]{0,63}");

    public ActionMutationResult {
        resultCode = Objects.requireNonNull(resultCode, "resultCode").trim();
        if (!TOKEN.matcher(resultCode).matches()) {
            throw new IllegalArgumentException("resultCode must be an uppercase protocol token");
        }
        details = Map.copyOf(new LinkedHashMap<>(Objects.requireNonNull(details, "details")));
        notifications = List.copyOf(Objects.requireNonNull(notifications, "notifications"));
    }

    public static ActionMutationResult changed(String resultCode, Map<String, String> details) {
        return new ActionMutationResult(true, resultCode, details, List.of());
    }

    public static ActionMutationResult changed(
            String resultCode,
            Map<String, String> details,
            List<OutboundMessage> notifications
    ) {
        return new ActionMutationResult(true, resultCode, details, notifications);
    }

    public static ActionMutationResult unchanged(String resultCode, Map<String, String> details) {
        return new ActionMutationResult(false, resultCode, details, List.of());
    }

    public ActionMutationResult withNotifications(List<OutboundMessage> outbound) {
        return new ActionMutationResult(stateChanged, resultCode, details, outbound);
    }
}
