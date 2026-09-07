package server.trade;

import model.entity.OwnerId;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.Serial;
import java.io.Serializable;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public final class PlayerTradeLedger implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    private final LinkedHashSet<OwnerId> players;
    private ConcurrentHashMap<TradeOfferId, PlayerTradeOffer> pendingOffers = new ConcurrentHashMap<>();

    public PlayerTradeLedger(List<OwnerId> players) {
        this.players = new LinkedHashSet<>(Objects.requireNonNull(players, "players"));
        if (this.players.size() < 2) throw new IllegalArgumentException("trade requires at least two players");
    }

    public synchronized void add(PlayerTradeOffer offer) {
        PlayerTradeOffer value = Objects.requireNonNull(offer, "offer");
        requirePlayer(value.requesterId());
        requirePlayer(value.recipientId());
        if (pendingOffers.putIfAbsent(value.id(), value) != null) {
            throw new IllegalStateException("duplicate trade offer identifier");
        }
    }

    public Optional<PlayerTradeOffer> find(TradeOfferId offerId) {
        return Optional.ofNullable(pendingOffers.get(Objects.requireNonNull(offerId, "offerId")));
    }

    public List<PlayerTradeOffer> offersFor(OwnerId viewer) {
        requirePlayer(viewer);
        return pendingOffers.values().stream().filter(offer -> offer.involves(viewer))
                .sorted(Comparator.comparing(PlayerTradeOffer::createdAt)
                        .thenComparing(offer -> offer.id().toString()))
                .toList();
    }

    public List<PlayerTradeOffer> offersBetween(OwnerId first, OwnerId second) {
        requireDistinctPlayers(first, second);
        return pendingOffers.values().stream().filter(offer -> offer.isBetween(first, second))
                .sorted(Comparator.comparing(PlayerTradeOffer::createdAt)
                        .thenComparing(offer -> offer.id().toString()))
                .toList();
    }

    public synchronized void remove(PlayerTradeOffer offer) {
        PlayerTradeOffer value = Objects.requireNonNull(offer, "offer");
        if (!pendingOffers.remove(value.id(), value)) {
            throw new IllegalStateException("trade offer changed before removal");
        }
    }

    public PlayerTradeOffer requireRecipient(TradeOfferId offerId, OwnerId recipient) {
        requirePlayer(recipient);
        PlayerTradeOffer offer = find(offerId)
                .orElseThrow(() -> new IllegalArgumentException("trade offer does not exist"));
        if (!offer.recipientId().equals(recipient)) {
            throw new IllegalArgumentException("only the recipient can answer a trade offer");
        }
        return offer;
    }

    public PlayerTradeOffer requireRequester(TradeOfferId offerId, OwnerId requester) {
        requirePlayer(requester);
        PlayerTradeOffer offer = find(offerId)
                .orElseThrow(() -> new IllegalArgumentException("trade offer does not exist"));
        if (!offer.requesterId().equals(requester)) {
            throw new IllegalArgumentException("only the requester can cancel a trade offer");
        }
        return offer;
    }

    private void requireDistinctPlayers(OwnerId first, OwnerId second) {
        requirePlayer(first);
        requirePlayer(second);
        if (first.equals(second)) throw new IllegalArgumentException("a player cannot trade with itself");
    }

    private void requirePlayer(OwnerId playerId) {
        if (!players.contains(Objects.requireNonNull(playerId, "playerId"))) {
            throw new IllegalArgumentException("player is not part of this match");
        }
    }

    @Serial
    private void readObject(ObjectInputStream input) throws IOException, ClassNotFoundException {
        input.defaultReadObject();
        if (pendingOffers == null) pendingOffers = new ConcurrentHashMap<>();
    }
}
