package view;

import controller.save.SaveAvailability;
import controller.session.LocalGameSession;
import controller.combat.CombatController;
import controller.movement.MovementController;
import controller.movement.MovementAvailability;
import controller.movement.PathFinder;
import controller.unit.BorderExpanderController;
import controller.unit.BuilderController;
import controller.unit.BuildingAvailability;
import controller.unit.BorderExpansionAvailability;
import controller.unit.WorkerController;
import model.buildings.BuildingType;
import model.buildings.Bazaar;
import model.buildings.TownHall;
import model.buildings.TradingPost;
import model.buildings.ResourceBuilding;
import model.buildings.Dock;
import model.combat.CombatResult;
import model.game.GameState;
import model.map.Hex;
import model.units.BorderExpander;
import model.units.Builder;
import model.units.Unit;
import model.units.Worker;
import model.entity.EntityId;
import view.map.GameMapPanel;
import view.map.MapEffectType;
import view.ui.HUDPanel;
import view.ui.SlidingMenuPanel;
import view.ui.UnitActionCommand;
import view.ui.UnitActionPanel;
import view.tribe.TribeInteractionDialog;
import view.tribe.KnownTribesDialog;
import view.combat.CombatResultDialog;
import view.event.NotificationHistoryDialog;
import view.trade.TradeDialog;
import model.tribe.Tribe;
import model.tribe.TribeCamp;
import model.tribe.relation.TribeRelationStatus;
import controller.tribe.TribeController;
import controller.infrastructure.InfrastructureController;
import model.map.Wall;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseMotionAdapter;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

public final class GameScreen extends JLayeredPane {
    private final LocalGameSession session;
    private final GameState state;
    private final GameMapPanel mapPanel;
    private final HUDPanel hudPanel;
    private final SlidingMenuPanel sideMenu;
    private final UnitActionPanel unitPanel;
    private final MovementController movementController;
    private final BuilderController builderController;
    private final WorkerController workerController;
    private final BorderExpanderController borderExpanderController;
    private final CombatController combatController;
    private final TribeController tribeController;
    private final InfrastructureController infrastructureController;
    private final Set<EntityId> knownPlayerUnitIds;

    private Hex selectedHex;
    private Unit selectedUnit;
    private Unit draggingUnit;
    private Hex attackingHex;
    private Unit attackingUnit;

    public GameScreen(LocalGameSession session, MainFrame mainFrame) {
        this.session = Objects.requireNonNull(session, "session");
        state = session.state();
        movementController = session.movement();
        builderController = session.building();
        workerController = session.workers();
        borderExpanderController = session.borders();
        combatController = session.combat();
        tribeController = session.tribes();
        infrastructureController = session.infrastructure();
        knownPlayerUnitIds = new HashSet<>();
        state.getPlayerUnits().forEach(unit -> knownPlayerUnitIds.add(unit.getId()));

        Dimension screenSize = Toolkit.getDefaultToolkit().getScreenSize();
        setPreferredSize(screenSize);
        mapPanel = new GameMapPanel(state);
        mapPanel.setBounds(0, 0, screenSize.width, screenSize.height);
        hudPanel = new HUDPanel(state, session.turns(), mainFrame,
                this::handleTurnEnd, this::showKnownTribes, this::showEventHistory,
                this::showProductionMenu, this::getSaveAvailability);
        hudPanel.setBounds(0, 0, screenSize.width, HUDPanel.HEIGHT);
        sideMenu = new SlidingMenuPanel(session, screenSize.width, screenSize.height, 330,
                hudPanel::refreshHUD);
        unitPanel = new UnitActionPanel(session);
        int actionPanelHeight = Math.min(520, Math.max(180, screenSize.height - HUDPanel.HEIGHT - 35));
        unitPanel.setBounds(screenSize.width - 270, screenSize.height - actionPanelHeight - 20,
                250, actionPanelHeight);

        installMapInputHandlers();
        add(mapPanel, JLayeredPane.DEFAULT_LAYER);
        add(hudPanel, JLayeredPane.PALETTE_LAYER);
        add(sideMenu, JLayeredPane.POPUP_LAYER);
        add(unitPanel, JLayeredPane.MODAL_LAYER);
    }

    private SaveAvailability getSaveAvailability() {
        if (mapPanel.isAnimating()) return SaveAvailability.blocked("Unit movement animation is still running");
        if (draggingUnit != null) return SaveAvailability.blocked("Finish the current unit movement first");
        if (attackingHex != null) return SaveAvailability.blocked("Finish or cancel the current attack first");
        return SaveAvailability.allowed();
    }

    private void installMapInputHandlers() {
        mapPanel.addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent event) {
                beginUnitDrag(event);
            }

            @Override
            public void mouseReleased(MouseEvent event) {
                finishUnitDrag(event);
            }
        });
        mapPanel.addMouseMotionListener(new MouseMotionAdapter() {
            @Override
            public void mouseDragged(MouseEvent event) {
                if (SwingUtilities.isLeftMouseButton(event) && draggingUnit != null) {
                    mapPanel.setDragVisual(draggingUnit, event.getX(), event.getY());
                }
            }
        });
    }

    private void beginUnitDrag(MouseEvent event) {
        if (!SwingUtilities.isLeftMouseButton(event) || mapPanel.isAnimating()) return;
        Hex hex = mapPanel.getHexAtScreen(event.getX(), event.getY());
        if (hex == null) return;
        tribeController.refreshDiscoveries();
        if (attackingHex != null) {
            if (attackingUnit == null || !attackingUnit.isAlive()
                    || attackingUnit.getCurrentHex() != attackingHex
                    || !state.isPlayerOwned(attackingUnit)) {
                cancelAttackSelection();
                return;
            }
            resolveAttack(attackingHex, hex);
            return;
        }
        if (hex.getBuilding() instanceof TribeCamp camp) {
            state.findTribeByCamp(camp).ifPresent(this::showTribe);
            return;
        }
        if (hex.isDiscovered() && hex.getBuilding() instanceof Bazaar bazaar) {
            TradeDialog.openBazaar(this, session.trade(), bazaar, this::refreshAfterTrade);
            return;
        }
        if (hex.isDiscovered() && hex.getBuilding() instanceof TradingPost post) {
            TradeDialog.openTradingPost(this, session.trade(), post, this::refreshAfterTrade);
            return;
        }
        if (tryMoveSelectedUnitByClick(hex)) return;
        selectHex(hex);
        if (selectedUnit == null || !selectedUnit.isAlive() || !state.isPlayerOwned(selectedUnit)
                || selectedUnit instanceof Worker worker && worker.isWorking()) {
            return;
        }
        draggingUnit = selectedUnit;
        mapPanel.setSelection(hex, selectedUnit,
                PathFinder.getReachableHexes(state, selectedUnit));
        mapPanel.setDragVisual(draggingUnit, event.getX(), event.getY());
    }

    private void finishUnitDrag(MouseEvent event) {
        if (!SwingUtilities.isLeftMouseButton(event) || draggingUnit == null) return;
        Unit unit = draggingUnit;
        Hex origin = selectedHex;
        Hex destination = mapPanel.getHexAtScreen(event.getX(), event.getY());
        draggingUnit = null;
        mapPanel.setDragVisual(null, 0, 0);

        if (destination == null || destination == origin) {
            mapPanel.repaint();
            return;
        }
        executeMovement(unit, origin, destination);
    }

    private void handleTurnEnd() {
        sideMenu.refreshProductionList();
        if (selectedHex != null) selectHex(selectedHex);
        mapPanel.repaint();
        showTurnEffects();
        showTurnNotifications();
    }

    private boolean tryMoveSelectedUnitByClick(Hex destination) {
        if (selectedUnit == null || selectedHex == null || destination == null || destination == selectedHex
                || !selectedUnit.isAlive() || !state.isPlayerOwned(selectedUnit)
                || selectedUnit.getCurrentHex() != selectedHex
                || destination.getBuilding() instanceof TownHall
                || destination.getUnits().stream().anyMatch(state::isPlayerOwned)) {
            return false;
        }
        executeMovement(selectedUnit, selectedHex, destination);
        return true;
    }

    private boolean executeMovement(Unit unit, Hex origin, Hex destination) {
        MovementAvailability availability = movementController.getMovementAvailability(unit, destination);
        if (!availability.available()) {
            mapPanel.showStatusMessage(availability.message(), true);
            return false;
        }
        if (!movementController.moveUnit(unit, destination)) {
            mapPanel.showStatusMessage("Movement could not be completed safely.", true);
            return false;
        }
        mapPanel.animateMovement(unit, origin, destination, () -> {
            tribeController.refreshDiscoveries();
            selectHex(destination);
            hudPanel.refreshHUD();
        });
        return true;
    }

    private void showProductionMenu() {
        sideMenu.toggleMenu(true);
        mapPanel.showStatusMessage("Town Hall production opened · Border Expander is available under Units.", false);
    }

    private void showTurnEffects() {
        for (Unit unit : state.getPlayerUnits()) {
            if (!knownPlayerUnitIds.contains(unit.getId())) {
                mapPanel.showEffect(unit.getCurrentHex(), MapEffectType.PRODUCTION,
                        unit.getClass().getSimpleName() + " Ready");
            }
        }
        knownPlayerUnitIds.clear();
        state.getPlayerUnits().forEach(unit -> knownPlayerUnitIds.add(unit.getId()));
        for (Hex hex : state.getGameMap().getAllHexes()) {
            if (!state.isPlayerOwned(hex.getBuilding())) continue;
            int yield = hex.getBuilding() instanceof ResourceBuilding resourceBuilding
                    ? resourceBuilding.getLastTurnYield()
                    : hex.getBuilding() instanceof Dock dock ? dock.getLastTurnYield() : 0;
            if (yield > 0) {
                mapPanel.showEffect(hex, MapEffectType.RESOURCE_GAIN,
                        "+" + yield + " " + hex.getBuilding().getProducedResourceType());
            }
        }
        if (state.getFoodSecurityState().isStarving()) {
            mapPanel.showStatusMessage("STARVATION: Food upkeep was short by "
                    + state.getFoodSecurityState().getFoodDeficit()
                    + " · Staff a Farm, then END TURN. Click Food help in the HUD.", true);
        }
    }

    private void showKnownTribes() {
        tribeController.refreshDiscoveries();
        java.util.List<Tribe> knownTribes = state.getKnownTribes();
        if (knownTribes.isEmpty()) {
            JOptionPane.showMessageDialog(this, "No neutral tribe has been discovered yet.",
                    "Known Tribes", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        KnownTribesDialog.open(this, knownTribes, this::showTribe);
    }

    private void showTribe(Tribe tribe) {
        TribeInteractionDialog.open(this, session, tribe, () -> {
            hudPanel.refreshHUD();
            mapPanel.repaint();
        });
    }

    private void refreshAfterTrade() {
        hudPanel.refreshHUD();
        mapPanel.repaint();
    }

    private void showTurnNotifications() {
        java.util.List<model.notification.GameNotification> notifications = state.getNotificationCenter()
                .getNotificationsForTurn(Math.max(1, state.getCurrentTurn() - 1));
        if (notifications.isEmpty()) return;
        NotificationHistoryDialog.open(this, "Turn Events", notifications);
    }

    private void showEventHistory() {
        NotificationHistoryDialog.open(this, "Event History",
                state.getNotificationCenter().getNotifications());
    }

    private void selectHex(Hex hex) {
        selectedHex = hex;
        if (selectedUnit == null || selectedUnit.getCurrentHex() != hex || !selectedUnit.isAlive()) {
            selectedUnit = hex == null ? null : hex.getFirstUnit().orElse(null);
        }
        if (hex != null && hex.getBuilding() instanceof TownHall) {
            sideMenu.toggleMenu(true);
        } else {
            sideMenu.toggleMenu(false);
        }
        refreshUnitPanel(hex);
    }

    private void refreshUnitPanel(Hex hex) {
        if (hex == null || selectedUnit == null || selectedUnit.getCurrentHex() != hex) {
            selectedUnit = hex == null ? null : hex.getFirstUnit().orElse(null);
        }
        if (selectedUnit == null) {
            mapPanel.setSelection(hex, null, null);
            unitPanel.updatePanel(null, null, null, null);
            return;
        }
        mapPanel.setSelection(hex, selectedUnit,
                PathFinder.getReachableHexes(state, selectedUnit));
        unitPanel.updatePanel(hex, selectedUnit, this::selectUnit,
                command -> handleUnitAction(hex, command));
    }

    private void selectUnit(Unit unit) {
        if (unit == null || !unit.isAlive() || unit.getCurrentHex() == null) return;
        selectedUnit = unit;
        selectHex(unit.getCurrentHex());
    }

    private void handleUnitAction(Hex hex, UnitActionCommand command) {
        switch (command.type()) {
            case BUILD -> buildOn(hex, command.buildingType());
            case STATION_WORKER -> {
                if (selectedUnit instanceof Worker worker) workerController.stationWorker(worker, 1);
            }
            case RELEASE_WORKER -> {
                if (selectedUnit instanceof Worker worker) workerController.leaveFacility(worker);
            }
            case EXPAND_BORDER -> expandBorder(hex);
            case ATTACK -> beginAttack(hex);
            case BUILD_ROAD -> {
                if (selectedUnit instanceof Builder builder && infrastructureController.buildRoad(builder)) {
                    mapPanel.showEffect(hex, MapEffectType.CONSTRUCTION, "Road Built");
                }
            }
            case BUILD_WALL -> buildWall();
            case DEMOLISH_BUILDING -> demolishBuilding(hex);
            case DEMOLISH_ROAD -> demolishRoad();
            case DEMOLISH_WALL -> demolishWall();
        }
        mapPanel.repaint();
        hudPanel.refreshHUD();
        selectHex(hex);
    }

    private void beginAttack(Hex hex) {
        if (!(selectedUnit instanceof model.units.MilitaryUnit) || !state.isPlayerOwned(selectedUnit)) return;
        attackingHex = hex;
        attackingUnit = selectedUnit;
        JOptionPane.showMessageDialog(this,
                "Select a target hex within attack range.",
                "Military Attack",
                JOptionPane.INFORMATION_MESSAGE);
    }

    private void resolveAttack(Hex attackerHex, Hex defenderHex) {
        cancelAttackSelection();
        if (!confirmTribeWarIfNeeded(defenderHex)) return;
        CombatResult result;
        boolean hasMilitaryDefenders = defenderHex.getUnits().stream()
                .anyMatch(model.units.MilitaryUnit.class::isInstance);
        boolean hasProtectingWall = state.getGameMap().getEdge(attackerHex, defenderHex)
                .flatMap(model.map.HexEdge::getWall)
                .filter(wall -> wall.getProtectedHex() == defenderHex)
                .isPresent();
        if (hasMilitaryDefenders && hasProtectingWall) {
            Object[] options = {"Attack Units", "Attack Wall", "Cancel"};
            int choice = JOptionPane.showOptionDialog(this,
                    "The defenders are protected by a wall. Choose your target.",
                    "Select Combat Target",
                    JOptionPane.DEFAULT_OPTION,
                    JOptionPane.QUESTION_MESSAGE,
                    null,
                    options,
                    options[0]);
            if (choice == 0) result = combatController.attackUnits(attackerHex, defenderHex);
            else if (choice == 1) result = combatController.attackWall(attackerHex, defenderHex);
            else return;
        } else if (hasMilitaryDefenders) {
            result = combatController.attackUnits(attackerHex, defenderHex);
        } else if (hasProtectingWall) {
            result = combatController.attackWall(attackerHex, defenderHex);
        } else if (defenderHex.getBuilding() != null) {
            result = combatController.attackBuilding(attackerHex, defenderHex);
        } else if (!defenderHex.getUnits().isEmpty()) {
            result = combatController.attackUnits(attackerHex, defenderHex);
        } else {
            result = CombatResult.rejected("The selected hex has no valid combat target");
        }
        showCombatResult(result);
        if (result.successful()) {
            int damage = result.targetType() == model.combat.CombatTargetType.UNIT_STACK
                    || result.targetType() == model.combat.CombatTargetType.CIVILIAN
                    ? result.defenderHitsTaken() : result.structureDamage();
            mapPanel.showEffect(defenderHex, MapEffectType.COMBAT,
                    damage > 0 ? "Hit " + damage : "Blocked");
        }
        selectedUnit = attackerHex.getFirstUnit().orElse(null);
        selectHex(attackerHex);
        mapPanel.repaint();
        hudPanel.refreshHUD();
    }

    private boolean confirmTribeWarIfNeeded(Hex defenderHex) {
        Tribe tribe = defenderHex.getUnits().stream()
                .map(unit -> state.findTribeByOwner(unit.getOwnerId()).orElse(null))
                .filter(java.util.Objects::nonNull)
                .findFirst()
                .orElseGet(() -> defenderHex.getBuilding() instanceof TribeCamp camp
                        ? state.findTribeByCamp(camp).orElse(null)
                        : null);
        if (tribe == null || tribe.getRelationStatus() == TribeRelationStatus.ENEMY) return true;
        return JOptionPane.showConfirmDialog(this,
                "Attacking " + tribe.getName() + " immediately starts a war and cancels its mission. Continue?",
                "Confirm War", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE) == JOptionPane.YES_OPTION;
    }

    private void cancelAttackSelection() {
        attackingHex = null;
        attackingUnit = null;
    }

    private void showCombatResult(CombatResult result) {
        if (!result.successful()) {
            JOptionPane.showMessageDialog(this, result.message(), "Attack Unavailable",
                    JOptionPane.WARNING_MESSAGE);
            return;
        }
        CombatResultDialog.open(this, result);
    }

    private void buildOn(Hex hex, BuildingType buildingType) {
        if (!(selectedUnit instanceof Builder builder) || builder.getCurrentHex() != hex) return;
        BuildingAvailability availability = builderController.getBuildAvailability(builder, buildingType);
        if (!availability.available()) {
            JOptionPane.showMessageDialog(this, availability.message(), "Construction Unavailable",
                    JOptionPane.WARNING_MESSAGE);
            return;
        }
        boolean built = builderController.constructBuilding(
                builder,
                buildingType,
                state.getPlayerTownHall().getTreasury(),
                state.getPlayerTownHall().getTechnologyManager(),
                state.getPlayerTownHall().getLevel(),
                1
        );
        if (!built) {
            JOptionPane.showMessageDialog(this, "Construction could not be completed safely.",
                    "Construction Failed", JOptionPane.ERROR_MESSAGE);
        } else {
            mapPanel.showEffect(hex, MapEffectType.CONSTRUCTION,
                    buildingType.getDisplayName() + " Built");
            mapPanel.showStatusMessage(buildingType.getDisplayName()
                    + " completed instantly. One Builder charge was consumed.", false);
        }
    }

    private void expandBorder(Hex hex) {
        if (!(selectedUnit instanceof BorderExpander expander) || expander.getCurrentHex() != hex) return;
        BorderExpansionAvailability availability = borderExpanderController.getExpansionAvailability(expander, 1);
        if (!availability.available()) {
            JOptionPane.showMessageDialog(this, availability.message(), "Expansion Unavailable",
                    JOptionPane.WARNING_MESSAGE);
            return;
        }
        if (!borderExpanderController.expandBorder(expander, 1)) {
            JOptionPane.showMessageDialog(this, "Territory expansion could not be completed safely.",
                    "Expansion Failed", JOptionPane.ERROR_MESSAGE);
        } else {
            mapPanel.showEffect(hex, MapEffectType.TERRITORY_EXPANSION, "Territory Expanded");
            mapPanel.showStatusMessage("The center and eligible adjacent hexes were claimed. Border Expander consumed.", false);
        }
    }

    private void buildWall() {
        if (!(selectedUnit instanceof Builder builder)) return;
        java.util.List<Hex> targets = infrastructureController.getWallBuildTargets(builder);
        Hex target = chooseHex("Choose Wall Edge", targets);
        if (target != null) {
            if (!infrastructureController.buildWall(builder, target)) {
                JOptionPane.showMessageDialog(this, "The selected Wall cannot be built.",
                        "Wall Unavailable", JOptionPane.WARNING_MESSAGE);
            } else {
                mapPanel.showEffect(target, MapEffectType.CONSTRUCTION, "Wall Built");
            }
        }
    }

    private void demolishBuilding(Hex hex) {
        if (!(selectedUnit instanceof Builder builder) || hex == null || hex.getBuilding() == null) return;
        if (!confirmDemolition("building")) return;
        String buildingName = hex.getBuilding().getClass().getSimpleName();
        if (!infrastructureController.demolishBuilding(builder, hex.getBuilding())) {
            JOptionPane.showMessageDialog(this, "The selected building cannot be demolished.",
                    "Demolition Unavailable", JOptionPane.WARNING_MESSAGE);
        } else {
            mapPanel.showEffect(hex, MapEffectType.DEMOLITION, buildingName + " Removed");
        }
    }

    private void demolishRoad() {
        if (!(selectedUnit instanceof Builder builder) || !confirmDemolition("Road")) return;
        if (!infrastructureController.demolishRoad(builder)) {
            JOptionPane.showMessageDialog(this, "The selected Road cannot be demolished.",
                    "Demolition Unavailable", JOptionPane.WARNING_MESSAGE);
        } else {
            mapPanel.showEffect(builder.getCurrentHex(), MapEffectType.DEMOLITION, "Road Removed");
        }
    }

    private void demolishWall() {
        if (!(selectedUnit instanceof Builder builder)) return;
        java.util.List<Wall> walls = infrastructureController.getWallDemolitionTargets(builder);
        Wall wall = chooseWall(walls);
        if (wall == null || !confirmDemolition("Wall")) return;
        Hex effectHex = wall.getProtectedHex();
        if (!infrastructureController.demolishWall(builder, wall)) {
            JOptionPane.showMessageDialog(this, "The selected Wall cannot be demolished.",
                    "Demolition Unavailable", JOptionPane.WARNING_MESSAGE);
        } else {
            mapPanel.showEffect(effectHex, MapEffectType.DEMOLITION, "Wall Removed");
        }
    }

    private boolean confirmDemolition(String target) {
        return JOptionPane.showConfirmDialog(this,
                "Demolish this " + target + "? This cannot be undone and no resources are refunded.",
                "Confirm Demolition", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE)
                == JOptionPane.YES_OPTION;
    }

    private Hex chooseHex(String title, java.util.List<Hex> targets) {
        if (targets.isEmpty()) return null;
        String[] labels = targets.stream().map(hex -> "Hex " + hex.getRow() + ", " + hex.getCol()).toArray(String[]::new);
        String selected = (String) JOptionPane.showInputDialog(this, "Choose an adjacent hex:", title,
                JOptionPane.PLAIN_MESSAGE, null, labels, labels[0]);
        if (selected == null) return null;
        for (int index = 0; index < labels.length; index++) if (labels[index].equals(selected)) return targets.get(index);
        return null;
    }

    private Wall chooseWall(java.util.List<Wall> walls) {
        if (walls.isEmpty()) return null;
        String[] labels = walls.stream().map(wall -> {
            Hex first = wall.getCurrentEdge().getFirstHex();
            Hex second = wall.getCurrentEdge().getSecondHex();
            return "Wall " + first.getRow() + "," + first.getCol() + " — "
                    + second.getRow() + "," + second.getCol();
        }).toArray(String[]::new);
        String selected = (String) JOptionPane.showInputDialog(this, "Choose a Wall:", "Demolish Wall",
                JOptionPane.PLAIN_MESSAGE, null, labels, labels[0]);
        if (selected == null) return null;
        for (int index = 0; index < labels.length; index++) if (labels[index].equals(selected)) return walls.get(index);
        return null;
    }
}
