package model.disaster;

import model.climate.DisasterEvent;
import model.game.GameState;

import java.util.List;
import java.util.Optional;

public final class NaturalDisasterResolver {
    private final List<NaturalDisasterStrategy> strategies;

    public NaturalDisasterResolver() {
        strategies = List.of(new EarthquakeDisaster(), new FloodDisaster(), new BearAttackDisaster(),
                new TsunamiDisaster(), new VolcanicEruptionDisaster(), new TornadoDisaster(),
                new AvalancheDisaster(), new SeaStormDisaster());
    }

    public Optional<DisasterEvent> triggerRandomEligible(GameState state, int turn) {
        List<NaturalDisasterStrategy> eligible = strategies.stream()
                .filter(strategy -> strategy.canOccur(state, turn))
                .toList();
        if (eligible.isEmpty()) return Optional.empty();
        return eligible.get(state.getRandomSource().nextInt(eligible.size())).trigger(state, turn);
    }
}
