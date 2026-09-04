package server.action;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public final class ServerActionRegistry<S> {
    private final Map<String, ServerActionDefinition<S>> definitions;

    public ServerActionRegistry(Collection<ServerActionDefinition<S>> definitions) {
        Objects.requireNonNull(definitions, "definitions");
        Map<String, ServerActionDefinition<S>> indexed = new LinkedHashMap<>();
        for (ServerActionDefinition<S> definition : definitions) {
            Objects.requireNonNull(definition, "definition");
            if (indexed.putIfAbsent(definition.action(), definition) != null) {
                throw new IllegalArgumentException("duplicate server action: " + definition.action());
            }
        }
        this.definitions = Map.copyOf(indexed);
    }

    public Optional<ServerActionDefinition<S>> find(String action) {
        return Optional.ofNullable(definitions.get(Objects.requireNonNull(action, "action")));
    }

    public int size() {
        return definitions.size();
    }
}
