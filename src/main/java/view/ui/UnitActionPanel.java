package view.ui;

import model.buildings.BuildingType;
import model.buildings.TownHall;
import model.game.GameState;
import model.map.Hex;
import model.units.BorderExpander;
import model.units.Builder;
import model.units.Unit;
import model.units.MilitaryUnit;
import model.units.Worker;
import view.assets.AssetManager;
import controller.infrastructure.InfrastructureAvailability;
import controller.infrastructure.InfrastructureController;

import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.List;
import java.util.function.Consumer;

public final class UnitActionPanel extends JPanel {
    private final BufferedImage background;
    private final JPanel buttonContainer;

    public UnitActionPanel() {
        background = AssetManager.getAsset("UNIT_PANEL_BG");
        setLayout(new BorderLayout());
        setOpaque(false);
        setBorder(BorderFactory.createEmptyBorder(30, 25, 25, 25));
        buttonContainer = new JPanel(new FlowLayout(FlowLayout.CENTER, 5, 8));
        buttonContainer.setOpaque(false);
        add(buttonContainer, BorderLayout.CENTER);
        setVisible(false);
    }

    public void updatePanel(GameState state, Hex hex, Unit selectedUnit,
                            Consumer<Unit> unitSelectionCallback, Consumer<UnitActionCommand> actionCallback) {
        buttonContainer.removeAll();
        if (hex == null || selectedUnit == null || !hex.containsUnit(selectedUnit)) {
            setVisible(false);
            refreshLayout();
            return;
        }

        addUnitTitle(hex, selectedUnit, unitSelectionCallback);
        if (!state.isPlayerOwned(selectedUnit)) {
            setVisible(true);
            refreshLayout();
            return;
        }
        if (selectedUnit instanceof MilitaryUnit militaryUnit) {
            addMilitaryActions(militaryUnit, actionCallback);
        }
        if (selectedUnit instanceof Builder builder) {
            addBuilderActions(state, hex, builder, actionCallback);
        } else if (selectedUnit instanceof Worker worker) {
            addWorkerActions(hex, worker, actionCallback);
        } else if (selectedUnit instanceof BorderExpander && hex.getBuilding() == null) {
            buttonContainer.add(actionButton("Expand Borders",
                    () -> actionCallback.accept(UnitActionCommand.of(UnitActionCommand.Type.EXPAND_BORDER))));
        }
        setVisible(true);
        refreshLayout();
    }

    private void addMilitaryActions(MilitaryUnit unit, Consumer<UnitActionCommand> callback) {
        JLabel health = new JLabel("HP: " + unit.getHitPoints() + "/" + unit.getMaxHitPoints()
                + "  AP: " + unit.getActionPoints());
        health.setFont(new Font("SansSerif", Font.BOLD, 12));
        health.setForeground(Color.WHITE);
        buttonContainer.add(health);
        CustomButton attack = actionButton("Attack", () -> callback.accept(
                UnitActionCommand.of(UnitActionCommand.Type.ATTACK)));
        attack.setEnabled(unit.getActionPoints() >= MilitaryUnit.ATTACK_ACTION_POINT_COST);
        if (!attack.isEnabled()) attack.setToolTipText("This unit has no Attack Point remaining");
        buttonContainer.add(attack);
    }

    private void addUnitTitle(Hex hex, Unit selectedUnit, Consumer<Unit> selectionCallback) {
        List<Unit> units = hex.getUnits();
        int selectedIndex = units.indexOf(selectedUnit);
        if (units.size() > 1) {
            buttonContainer.add(selectionButton("<", () -> selectionCallback.accept(
                    units.get(Math.floorMod(selectedIndex - 1, units.size())))));
        }
        JLabel title = new JLabel(selectedUnit.getClass().getSimpleName().toUpperCase()
                + "  " + (selectedIndex + 1) + "/" + units.size());
        title.setFont(new Font("Serif", Font.BOLD, 18));
        title.setForeground(new Color(250, 220, 100));
        buttonContainer.add(title);
        if (units.size() > 1) {
            buttonContainer.add(selectionButton(">", () -> selectionCallback.accept(
                    units.get((selectedIndex + 1) % units.size()))));
        }
    }

    private void addBuilderActions(GameState state, Hex hex, Builder builder, Consumer<UnitActionCommand> callback) {
        JLabel charges = new JLabel("Charges: " + builder.getCharges());
        charges.setFont(new Font("SansSerif", Font.BOLD, 12));
        charges.setForeground(Color.WHITE);
        buttonContainer.add(charges);
        InfrastructureController infrastructureController = new InfrastructureController(state);
        if (hex.getBuilding() != null) {
            addInfrastructureAction("Demolish Building",
                    infrastructureController.getBuildingDemolitionAvailability(builder, hex.getBuilding()),
                    UnitActionCommand.Type.DEMOLISH_BUILDING, callback);
        }
        InfrastructureAvailability roadBuild = infrastructureController.getRoadBuildAvailability(builder);
        InfrastructureAvailability roadDemolition = infrastructureController.getRoadDemolitionAvailability(builder);
        addInfrastructureAction("Build Road", roadBuild, UnitActionCommand.Type.BUILD_ROAD, callback);
        addInfrastructureAction("Demolish Road", roadDemolition, UnitActionCommand.Type.DEMOLISH_ROAD, callback);
        InfrastructureAvailability wallBuild = infrastructureController.getWallBuildTargets(builder).isEmpty()
                ? InfrastructureAvailability.unavailable("No eligible adjacent edge is available for a Wall.")
                : InfrastructureAvailability.available("Choose an adjacent edge for the Wall.");
        InfrastructureAvailability wallDemolition = infrastructureController.getWallDemolitionTargets(builder).isEmpty()
                ? InfrastructureAvailability.unavailable("No player-owned adjacent Wall is available.")
                : InfrastructureAvailability.available("Choose an adjacent Wall to demolish.");
        addInfrastructureAction("Build Wall", wallBuild, UnitActionCommand.Type.BUILD_WALL, callback);
        addInfrastructureAction("Demolish Wall", wallDemolition, UnitActionCommand.Type.DEMOLISH_WALL, callback);
        if (hex.getBuilding() != null) return;
        if (!hex.isInsideBorder()) {
            JLabel warning = new JLabel("Outside Territory!");
            warning.setFont(new Font("SansSerif", Font.BOLD, 12));
            warning.setForeground(new Color(250, 100, 100));
            buttonContainer.add(warning);
            return;
        }
        for (BuildingType type : BuildingType.values()) {
            if (type.canBuildOn(hex, state.getPlayerTownHall().getTechnologyManager(),
                    state.getPlayerTownHall().getLevel())) {
                buttonContainer.add(actionButton(type.getDisplayName(),
                        () -> callback.accept(UnitActionCommand.build(type))));
            }
        }
    }

    private void addInfrastructureAction(String title, InfrastructureAvailability availability,
                                         UnitActionCommand.Type type, Consumer<UnitActionCommand> callback) {
        CustomButton button = actionButton(title, () -> callback.accept(UnitActionCommand.of(type)));
        button.setEnabled(availability.available());
        button.setToolTipText(availability.message());
        buttonContainer.add(button);
    }

    private void addWorkerActions(Hex hex, Worker worker, Consumer<UnitActionCommand> callback) {
        if (hex.getBuilding() == null || hex.getBuilding() instanceof TownHall) return;
        if (worker.isWorking()) {
            buttonContainer.add(actionButton("Leave Facility",
                    () -> callback.accept(UnitActionCommand.of(UnitActionCommand.Type.RELEASE_WORKER))));
        } else if (worker.getActionPoints() > 0
                && hex.getBuilding().getStationedWorkers().size() < hex.getBuilding().getWorkerCapacity()) {
            buttonContainer.add(actionButton("Station",
                    () -> callback.accept(UnitActionCommand.of(UnitActionCommand.Type.STATION_WORKER))));
        }
    }

    private CustomButton actionButton(String title, Runnable action) {
        CustomButton button = new CustomButton(title, AssetManager.getAsset("BUTTON_BG"), 160, 40);
        button.addActionListener(event -> action.run());
        return button;
    }

    private JButton selectionButton(String title, Runnable action) {
        JButton button = new JButton(title);
        button.setFocusable(false);
        button.addActionListener(event -> action.run());
        return button;
    }

    private void refreshLayout() {
        revalidate();
        repaint();
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        if (background != null && isVisible()) {
            graphics.drawImage(background, 0, 0, getWidth(), getHeight(), null);
        }
    }
}
