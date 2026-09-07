package server.trade;

import model.entity.OwnerId;
import model.resources.ResourceType;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PlayerTradeLedgerTest {
    @Test
    void offersArePrivateToParticipantsAndRolesCannotBeForged() {
        OwnerId first = OwnerId.create();
        OwnerId second = OwnerId.create();
        OwnerId outsider = OwnerId.create();
        PlayerTradeLedger ledger = new PlayerTradeLedger(List.of(first, second, outsider));
        PlayerTradeOffer offer = new PlayerTradeOffer(
                new TradeOfferId(UUID.nameUUIDFromBytes("ledger-trade".getBytes())),
                Instant.parse("2026-09-06T13:00:00Z"), first, second,
                Map.of(ResourceType.WOOD, 10), Map.of(ResourceType.FOOD, 5));

        ledger.add(offer);

        assertEquals(List.of(offer), ledger.offersFor(first));
        assertEquals(List.of(offer), ledger.offersFor(second));
        assertEquals(List.of(), ledger.offersFor(outsider));
        assertThrows(IllegalArgumentException.class,
                () -> ledger.requireRecipient(offer.id(), first));
        assertThrows(IllegalArgumentException.class,
                () -> ledger.requireRequester(offer.id(), second));
    }

    @Test
    void offerRejectsOverlappingOrNonTradableResourceTerms() {
        OwnerId first = OwnerId.create();
        OwnerId second = OwnerId.create();

        assertThrows(IllegalArgumentException.class, () -> new PlayerTradeOffer(
                TradeOfferId.create(), Instant.now(), first, second,
                Map.of(ResourceType.WOOD, 10), Map.of(ResourceType.WOOD, 5)));
        assertThrows(IllegalArgumentException.class, () -> new PlayerTradeOffer(
                TradeOfferId.create(), Instant.now(), first, second,
                Map.of(ResourceType.ANIMAL, 10), Map.of(ResourceType.FOOD, 5)));
    }
}
