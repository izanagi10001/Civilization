package controller.turn.system;

import controller.turn.TurnContext;
import controller.turn.TurnEventListener;
import model.buildings.Dock;
import model.map.Hex;
import model.map.HexUtils;
import model.map.TerrainType;
import model.notification.GameNotification;
import model.notification.NotificationType;
import model.production.DockProductionOrder;
import model.units.Unit;
import model.units.UnitCategory;
import model.units.UnitType;

import java.util.Comparator;

public final class NavalProductionSystem implements TurnEventListener {
    @Override
    public void onTurnEvent(TurnContext context) {
        context.state().getGameMap().getAllHexes().stream()
                .map(Hex::getBuilding)
                .filter(Dock.class::isInstance)
                .map(Dock.class::cast)
                .filter(context.state()::isPlayerOwned)
                .filter(dock -> dock.isOperationalAt(context.endingTurn()))
                .forEach(dock -> progressDock(context, dock));
    }

    private void progressDock(TurnContext context, Dock dock) {
        DockProductionOrder order = dock.getActiveProductionOrder();
        if (order == null) return;
        dock.progressProductionTurn(context.endingTurn());
        if (!order.isReady() || capacityReached(context, order.getUnitType())) return;
        Unit unit = order.getUnitType().create(context.state().getPlayerId(), null);
        Hex spawnHex = HexUtils.getHexesInRadius(dock.getCurrentHex().getRow(), dock.getCurrentHex().getCol(),
                        2, context.state().getGameMap().getGrid()).stream()
                .filter(hex -> hex.getTerrainType() == TerrainType.SEA)
                .filter(hex -> hex.canAcceptUnit(unit))
                .min(Comparator.comparingInt(hex -> HexUtils.distance(
                        context.state().getGameMap(), dock.getCurrentHex(), hex)))
                .orElse(null);
        if (spawnHex == null || !unit.placeAt(spawnHex)) return;
        if (!context.state().addUnit(unit)) {
            unit.consume();
            return;
        }
        dock.completeProduction();
        HexUtils.revealFogOfWar(spawnHex, unit.getVisionRadius(), context.state().getGameMap().getGrid());
        context.state().getNotificationCenter().publish(new GameNotification(context.endingTurn(),
                NotificationType.PRODUCTION_COMPLETED, order.getUnitType().getDisplayName()
                + " launched from Dock at " + dock.getCurrentHex().getRow() + ", "
                + dock.getCurrentHex().getCol() + "."));
    }

    private boolean capacityReached(TurnContext context, UnitType unitType) {
        if (unitType.getCategory() == UnitCategory.MILITARY) {
            return context.state().getPlayerMilitaryUnits().size()
                    >= context.state().getPlayerTownHall().getMilitaryUnitCap();
        }
        return context.state().getPlayerUnits().size()
                >= context.state().getPlayerTownHall().getBaseUnitCap();
    }
}
