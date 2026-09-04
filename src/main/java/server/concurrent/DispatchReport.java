package server.concurrent;

import java.util.List;
import java.util.Objects;

public record DispatchReport(int attempted, int delivered, List<String> failures) {
    public DispatchReport {
        if (attempted < 0) throw new IllegalArgumentException("attempted cannot be negative");
        if (delivered < 0 || delivered > attempted) {
            throw new IllegalArgumentException("delivered must be between zero and attempted");
        }
        failures = List.copyOf(Objects.requireNonNull(failures, "failures"));
        if (failures.stream().anyMatch(failure -> failure == null || failure.isBlank())) {
            throw new IllegalArgumentException("failure details cannot be blank");
        }
    }

    public static DispatchReport complete(int delivered) {
        return new DispatchReport(delivered, delivered, List.of());
    }

    public static DispatchReport failed(int attempted, String detail) {
        return new DispatchReport(attempted, 0, List.of(Objects.requireNonNull(detail, "detail")));
    }

    public boolean successful() {
        return delivered == attempted && failures.isEmpty();
    }
}
