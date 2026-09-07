package server.map;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

public final class MultiplayerMapCatalog {
    private final Map<String, MultiplayerMapTemplate> templates;

    public MultiplayerMapCatalog(List<MultiplayerMapTemplate> templates) {
        Objects.requireNonNull(templates, "templates");
        LinkedHashMap<String, MultiplayerMapTemplate> indexed = new LinkedHashMap<>();
        MapBalanceValidator validator = new MapBalanceValidator();
        for (MultiplayerMapTemplate template : templates) {
            MultiplayerMapTemplate candidate = Objects.requireNonNull(template, "template");
            if (indexed.putIfAbsent(candidate.id(), candidate) != null) {
                throw new IllegalArgumentException("duplicate multiplayer map ID: " + candidate.id());
            }
            for (int playerCount : candidate.supportedPlayerCounts()) {
                MapBalanceReport report = validator.validate(candidate.create(playerCount));
                if (!report.valid()) {
                    throw new IllegalArgumentException(candidate.id() + " is not balanced: "
                            + String.join(", ", report.violations()));
                }
            }
        }
        if (indexed.size() < 3) throw new IllegalArgumentException("at least three maps are required");
        this.templates = Collections.unmodifiableMap(indexed);
    }

    public static MultiplayerMapCatalog standard() {
        return new MultiplayerMapCatalog(List.of(
                new BalancedPangaeaTemplate(),
                new TwinContinentsTemplate(),
                new IslandChainsTemplate()
        ));
    }

    public Set<String> availableMapIds() {
        return Collections.unmodifiableSet(new LinkedHashSet<>(templates.keySet()));
    }

    public String displayName(String mapId) {
        return templateFor(mapId).displayName();
    }

    public Set<Integer> supportedPlayerCounts(String mapId) {
        return Set.copyOf(templateFor(mapId).supportedPlayerCounts());
    }

    public PreparedMultiplayerMap prepare(String mapId, int playerCount) {
        return templateFor(mapId).create(playerCount);
    }

    private MultiplayerMapTemplate templateFor(String mapId) {
        MultiplayerMapTemplate template = templates.get(Objects.requireNonNull(mapId, "mapId"));
        if (template == null) throw new IllegalArgumentException("unknown multiplayer map: " + mapId);
        return template;
    }
}
