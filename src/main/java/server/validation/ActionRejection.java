package server.validation;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

public record ActionRejection(
        ActionValidationCode code,
        String message,
        Map<String, String> details
) {
    public ActionRejection {
        Objects.requireNonNull(code, "code");
        message = Objects.requireNonNull(message, "message").trim();
        if (message.isEmpty()) throw new IllegalArgumentException("message cannot be blank");
        details = Map.copyOf(new LinkedHashMap<>(Objects.requireNonNull(details, "details")));
    }

    public ActionRejection(ActionValidationCode code, String message) {
        this(code, message, Map.of());
    }
}
