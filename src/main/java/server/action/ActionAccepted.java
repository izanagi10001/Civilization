package server.action;

import java.util.Map;
import java.util.Objects;

public record ActionAccepted(String resultCode, Map<String, String> details) implements ActionDecision {
    public ActionAccepted {
        resultCode = Objects.requireNonNull(resultCode, "resultCode");
        details = Map.copyOf(Objects.requireNonNull(details, "details"));
    }

    @Override
    public boolean accepted() {
        return true;
    }
}
