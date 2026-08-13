package view;

import controller.TurnController;
import controller.combat.CombatController;
import controller.movement.MovementController;
import controller.movement.PathFinder;
import controller.unit.BorderExpanderController;
import controller.unit.BuilderController;
import controller.unit.WorkerController;
import model.buildings.BuildingType;
import model.buildings.TownHall;
import model.combat.CombatResult;
import model.combat.CombatTargetType;
import model.game.GameState;
import model.map.Hex;
import model.units.BorderExpander;
import model.units.Builder;
import model.units.Unit;
import model.units.Worker;
import view.map.GameMapPanel;
import view.ui.HUDPanel;
import view.ui.SlidingMenuPanel;
import view.ui.UnitActionCommand;
import view.ui.UnitActionPanel;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseMotionAdapter;

public final class GameScreen extends JLayeredPane {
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

    private Hex selectedHex;
    private Unit selectedUnit;
    private Unit draggingUnit;
    private Hex attackingHex;
    private Unit attackingUnit;

    public GameScreen(GameState state, MainFrame mainFrame) {
        this.state = state;
        movementController = new MovementController(state.getGameMap());
        builderController = new BuilderController();
        workerController = new WorkerController();
        borderExpanderController = new BorderExpanderController(state);
        combatController = new CombatController(state);

        Dimension screenSize = Toolkit.getDefaultToolkit().getScreenSize();
        setPreferredSize(screenSize);
        mapPanel = new GameMapPanel(state.getGameMap());
        mapPanel.setBounds(0, 0, screenSize.width, screenSize.height);
        hudPanel = new HUDPanel(state, new TurnController(state), mainFrame, this::handleTurnEnd);
        hudPanel.setBounds(0, 0, screenSize.width, 110);
        sideMenu = new SlidingMenuPanel(state, screenSize.width, screenSize.height, 330,
                hudPanel::refreshHUD);
        unitPanel = new UnitActionPanel();
        unitPanel.setBounds(screenSize.width - 250, screenSize.height - 270, 230, 230);

        installMapInputHandlers();
        add(mapPanel, JLayeredPane.DEFAULT_LAYER);
        add(hudPanel, JLayeredPane.PALETTE_LAYER);
        add(sideMenu, JLayeredPane.POPUP_LAYER);
        add(unitPanel, JLayeredPane.MODAL_LAYER);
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
        selectHex(hex);
        if (selectedUnit == null || !selectedUnit.isAlive()
                || selectedUnit instanceof Worker worker && worker.isWorking()) {
            return;
        }
        draggingUnit = selectedUnit;
        mapPanel.setSelection(hex, selectedUnit,
                PathFinder.getReachableHexes(state.getGameMap(), selectedUnit));
        mapPanel.setDragVisual(draggingUnit, event.getX(), event.getY());
    }

    private void finishUnitDrag(MouseEvent event) {
        if (!SwingUtilities.isLeftMouseButton(event) || draggingUnit == null) return;
        Unit unit = draggingUnit;
        Hex origin = selectedHex;
        Hex destination = mapPanel.getHexAtScreen(event.getX(), event.getY());
        draggingUnit = null;
        mapPanel.setDragVisual(null, 0, 0);

        if (destination == null || destination == origin || !movementController.moveUnit(unit, destination)) {
            mapPanel.repaint();
            return;
        }
        mapPanel.animateMovement(unit, origin, destination, () -> {
            selectHex(destination);
            hudPanel.refreshHUD();
        });
    }

    private void handleTurnEnd() {
        sideMenu.refreshProductionList();
        if (selectedHex != null) selectHex(selectedHex);
        mapPanel.repaint();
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
            unitPanel.updatePanel(state, null, null, null, null);
            return;
        }
        mapPanel.setSelection(hex, selectedUnit,
                PathFinder.getReachableHexes(state.getGameMap(), selectedUnit));
        unitPanel.updatePanel(state, hex, selectedUnit, this::selectUnit,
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
        } else {
            result = CombatResult.rejected("The selected hex has no valid combat target");
        }
        showCombatResult(result);
        selectedUnit = attackerHex.getFirstUnit().orElse(null);
        selectHex(attackerHex);
        mapPanel.repaint();
        hudPanel.refreshHUD();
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
        StringBuilder message = new StringBuilder(result.message());
        if (result.targetType() == CombatTargetType.UNIT_STACK) {
            message.append("\nAttacker dice: ").append(formatRolls(result.attackerRolls()));
            message.append("\nDefender dice: ").append(formatRolls(result.defenderRolls()));
            if (!result.comparisons().isEmpty()) {
                message.append("\nComparisons:");
                for (int index = 0; index < result.comparisons().size(); index++) {
                    model.combat.CombatDiceComparison comparison = result.comparisons().get(index);
                    message.append("\n  ").append(index + 1).append(") ")
                            .append(comparison.attackerRoll().value())
                            .append(" vs ").append(comparison.defenderRoll().value())
                            .append(" -> ").append(comparison.winner().name());
                }
            }
            message.append("\nHits on attacker: ").append(result.attackerHitsTaken());
            message.append("\nHits on defender: ").append(result.defenderHitsTaken());
            message.append("\nDefeated units: ").append(result.defeatedUnitIds().size());
        } else {
            message.append("\nStructure damage: ").append(result.structureDamage());
            message.append("\nDestroyed: ").append(result.structureDestroyed() ? "Yes" : "No");
        }
        JOptionPane.showMessageDialog(this, message.toString(), "Combat Result",
                JOptionPane.INFORMATION_MESSAGE);
    }

    private String formatRolls(java.util.List<model.combat.CombatDieRoll> rolls) {
        if (rolls.isEmpty()) return "None";
        return rolls.stream()
                .map(roll -> roll.unitKind().name() + "=" + roll.naturalValue()
                        + (roll.modifier() == 0 ? "" : "+" + roll.modifier())
                        + "->" + roll.value())
                .collect(java.util.stream.Collectors.joining(", "));
    }

    private void buildOn(Hex hex, BuildingType buildingType) {
        if (!(selectedUnit instanceof Builder builder) || builder.getCurrentHex() != hex) return;
        boolean built = builderController.constructBuilding(
                builder,
                buildingType,
                state.getPlayerTownHall().getTreasury(),
                state.getPlayerTownHall().getTechnologyManager(),
                state.getPlayerTownHall().getLevel(),
                1
        );
        if (!built) JOptionPane.showMessageDialog(this, "Building requirements are not met.");
    }

    private void expandBorder(Hex hex) {
        if (selectedUnit instanceof BorderExpander expander && expander.getCurrentHex() == hex
                && !borderExpanderController.expandBorder(expander, 1)) {
            JOptionPane.showMessageDialog(this, "Wait next Turn!");
        }
    }
}
