package controller.turn;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class TurnEventBus {
    public static final int DEFAULT_PRIORITY = 0;

    private final Map<TurnPhase, List<RegisteredListener>> listeners = new EnumMap<>(TurnPhase.class);
    private long registrationSequence;

    public TurnSubscription subscribe(TurnPhase phase, TurnEventListener listener) {
        return subscribe(phase, DEFAULT_PRIORITY, listener);
    }

    public TurnSubscription subscribe(TurnPhase phase, int priority, TurnEventListener listener) {
        TurnPhase targetPhase = Objects.requireNonNull(phase, "phase");
        RegisteredListener registration = new RegisteredListener(
                priority,
                registrationSequence++,
                Objects.requireNonNull(listener, "listener")
        );
        List<RegisteredListener> phaseListeners = listeners.computeIfAbsent(
                targetPhase, ignored -> new ArrayList<>());
        phaseListeners.add(registration);
        phaseListeners.sort(Comparator.comparingInt(RegisteredListener::priority)
                .thenComparingLong(RegisteredListener::sequence));
        return () -> phaseListeners.remove(registration);
    }

    public void publish(TurnPhase phase, TurnContext context) {
        Objects.requireNonNull(phase, "phase");
        Objects.requireNonNull(context, "context");
        List<RegisteredListener> phaseListeners = listeners.get(phase);
        if (phaseListeners == null) return;
        for (RegisteredListener registration : List.copyOf(phaseListeners)) {
            registration.listener().onTurnEvent(context);
        }
    }

    private record RegisteredListener(int priority, long sequence, TurnEventListener listener) {
    }
}
