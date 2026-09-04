package model.disaster;

import model.game.GameState;
import model.map.Hex;
import model.map.HexUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

final class DisasterPath {
    private DisasterPath() {
    }

    static boolean exists(GameState state, Hex start, int additionalHexes, Predicate<Hex> allowed) {
        if (state == null || start == null || additionalHexes < 0 || allowed == null) return false;
        List<Hex> path = new ArrayList<>();
        path.add(start);
        return extend(state, path, additionalHexes, allowed, false);
    }

    static Optional<List<Hex>> create(GameState state, Hex start, int additionalHexes,
                                      Predicate<Hex> allowed) {
        if (state == null || start == null || additionalHexes < 0 || allowed == null) return Optional.empty();
        List<Hex> path = new ArrayList<>();
        path.add(start);
        return extend(state, path, additionalHexes, allowed, true)
                ? Optional.of(List.copyOf(path)) : Optional.empty();
    }

    private static boolean extend(GameState state, List<Hex> path, int remaining,
                                  Predicate<Hex> allowed, boolean randomize) {
        if (remaining == 0) return true;
        Hex current = path.get(path.size() - 1);
        List<Hex> candidates = HexUtils.getNeighbors(current.getRow(), current.getCol(),
                        state.getGameMap().getGrid()).stream()
                .filter(allowed)
                .filter(hex -> !path.contains(hex))
                .toList();
        if (candidates.isEmpty()) return false;
        int offset = randomize ? state.getRandomSource().nextInt(candidates.size()) : 0;
        for (int index = 0; index < candidates.size(); index++) {
            Hex candidate = candidates.get((index + offset) % candidates.size());
            path.add(candidate);
            if (extend(state, path, remaining - 1, allowed, randomize)) return true;
            path.remove(path.size() - 1);
        }
        return false;
    }
}
