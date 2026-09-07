package server.game;

import model.combat.CombatDieRoll;
import model.item.ConsumableItem;
import model.item.ConsumableItemType;
import model.map.Hex;
import model.units.MilitaryUnitKind;
import model.units.Unit;
import org.junit.jupiter.api.Test;
import server.item.ServerItemUseService;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class ItemUseMechanicsTest {
    @Test
    void movementItemAddsTwoApCostsNoApAndExpiresAtEndTurn() {
        AuthoritativeMatchState match = MatchTestAccess.twoPlayerMatch();
        MatchPlayer owner = match.players().get(0);
        Unit unit = owner.gameState().getActiveUnits().get(0);
        unit.decreaseActionPoints(1);
        int before = unit.getActionPoints();
        ConsumableItem item = ConsumableItem.create(ConsumableItemType.MOVEMENT, Instant.now());
        owner.itemInventory().add(item);

        new ServerItemUseService().use(match, owner.playerId(), item.getId().toString(),
                unit.getId().toString(), "", "");

        assertEquals(before + 2, unit.getActionPoints());
        assertTrue(unit.hasItemEffect(ConsumableItemType.MOVEMENT, owner.gameState().getCurrentTurn()));
        assertTrue(owner.itemInventory().items().isEmpty());
        ConsumableItem second = ConsumableItem.create(ConsumableItemType.COMBAT, Instant.now());
        owner.itemInventory().add(second);
        assertTrue(new ServerItemUseService().failure(match, owner.playerId(),
                second.getId().toString(),
                unit.getId().toString(), "", "").isPresent());
        match.endTurn(owner.playerId(), MatchTestFactory.NOW);
        assertNull(unit.getActiveItemEffect());
        assertEquals(unit.getMaxActionPoints(), unit.getActionPoints());
    }

    @Test
    void teleportMovesToVisibleEmptyTraversableHexWithoutSpendingAp() {
        AuthoritativeMatchState match = MatchTestAccess.twoPlayerMatch();
        MatchPlayer owner = match.players().get(0);
        Unit unit = owner.gameState().getActiveUnits().get(0);
        Hex destination = match.visibleHexes(owner.playerId()).stream()
                .map(position -> match.gameMap().getHex(position.row(), position.column()))
                .filter(hex -> hex != unit.getCurrentHex() && !hex.hasUnits())
                .filter(hex -> model.movement.TerrainTraversalRules.canEnter(unit, hex, false))
                .findFirst().orElseThrow();
        ConsumableItem item = ConsumableItem.create(ConsumableItemType.TELEPORT, Instant.now());
        owner.itemInventory().add(item);
        int ap = unit.getActionPoints();

        new ServerItemUseService().use(match, owner.playerId(), item.getId().toString(),
                unit.getId().toString(), String.valueOf(destination.getRow()), String.valueOf(destination.getCol()));

        assertSame(destination, unit.getCurrentHex());
        assertEquals(ap, unit.getActionPoints());
        assertTrue(owner.itemInventory().items().isEmpty());
    }

    @Test
    void combatItemCanRaiseACombatRollAboveSix() {
        CombatDieRoll roll = CombatDieRoll.withItemBonus(MilitaryUnitKind.SWORDSMAN, 6, 0);
        assertEquals(7, roll.value());
        assertThrows(IllegalArgumentException.class,
                () -> new CombatDieRoll(MilitaryUnitKind.SWORDSMAN, 6, 2, 8));
    }
}
