package view.ui;

import model.buildings.BuildingType;
import model.game.GameState;
import model.map.Hex;
import model.map.TerrainType;
import model.units.BorderExpander;
import model.units.Builder;
import model.units.Unit;
import model.units.MilitaryUnit;
import model.units.Worker;
import view.assets.AssetManager;
import controller.infrastructure.InfrastructureAvailability;
import controller.infrastructure.InfrastructureController;
import controller.session.LocalGameSession;
import controller.unit.BuildingAvailability;
import controller.unit.WorkerAvailability;
import controller.unit.WorkerController;

import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

public final class UnitActionPanel extends JPanel {
    private final LocalGameSession session;
    private final GameState state;
    private final BufferedImage background;
    private final JPanel buttonContainer;
    private final JScrollPane scrollPane;

    public UnitActionPanel(LocalGameSession session) {
        this.session = Objects.requireNonNull(session, "session");
        state = session.state();
        background = AssetManager.getAsset("UNIT_PANEL_BG");
        setLayout(new BorderLayout());
        setOpaque(false);
        setBorder(BorderFactory.createEmptyBorder(42, 18, 18, 18));
        buttonContainer = new JPanel();
        buttonContainer.setLayout(new BoxLayout(buttonContainer, BoxLayout.Y_AXIS));
        buttonContainer.setOpaque(false);
        scrollPane = new JScrollPane(buttonContainer,
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scrollPane.setBorder(null);
        scrollPane.setOpaque(false);
        scrollPane.getViewport().setOpaque(false);
        scrollPane.getVerticalScrollBar().setUnitIncrement(18);
        add(scrollPane, BorderLayout.CENTER);
        setVisible(false);
    }

    public void updatePanel(Hex hex, Unit selectedUnit,
                            Consumer<Unit> unitSelectionCallback, Consumer<UnitActionCommand> actionCallback) {
        buttonContainer.removeAll();
        if (hex == null || selectedUnit == null || !hex.containsUnit(selectedUnit)) {
            setVisible(false);
            refreshLayout();
            return;
        }

        addUnitTitle(hex, selectedUnit, unitSelectionCallback);
        addUnitVitals(selectedUnit);
        if (!state.isPlayerOwned(selectedUnit)) {
            setVisible(true);
            refreshLayout();
            return;
        }
        JLabel movementHint = new JLabel("Click or drag to a highlighted hex");
        movementHint.setFont(new Font("SansSerif", Font.PLAIN, 11));
        movementHint.setForeground(new Color(175, 210, 235));
        movementHint.setToolTipText("Forest: " + TerrainType.FOREST.getMovementCost()
                + " AP; mineable mountain: " + TerrainType.MOUNTAIN.getMovementCost()
                + " AP; river: +1; Winter: +1. Mountain Range is impassable.");
        addActionComponent(movementHint);
        if (state.getFoodSecurityState().isStarving()) {
            JLabel shortage = new JLabel("Starvation: movement AP halved");
            shortage.setForeground(new Color(255, 145, 110));
            shortage.setToolTipText("Staff a Farm with Workers and pay full Food upkeep at END TURN to recover.");
            addActionComponent(shortage);
        }
        if (selectedUnit instanceof MilitaryUnit militaryUnit) {
            addMilitaryActions(militaryUnit, actionCallback);
        }
        if (selectedUnit instanceof Builder builder) {
            addBuilderActions(hex, builder, actionCallback);
        } else if (selectedUnit instanceof Worker worker) {
            addWorkerActions(worker, actionCallback);
        } else if (selectedUnit instanceof BorderExpander borderExpander) {
            var availability = session.borders().getExpansionAvailability(borderExpander, 1);
            CustomButton expand = actionButton("Expand Borders",
                    () -> actionCallback.accept(UnitActionCommand.of(UnitActionCommand.Type.EXPAND_BORDER)));
            expand.setEnabled(availability.available());
            expand.setToolTipText(availability.message());
            addActionComponent(expand);
        }
        setVisible(true);
        refreshLayout();
    }

    private void addMilitaryActions(MilitaryUnit unit, Consumer<UnitActionCommand> callback) {
        CustomButton attack = actionButton("Attack", () -> callback.accept(
                UnitActionCommand.of(UnitActionCommand.Type.ATTACK)));
        attack.setEnabled(unit.getActionPoints() >= MilitaryUnit.ATTACK_ACTION_POINT_COST);
        if (!attack.isEnabled()) attack.setToolTipText("This unit has no Attack Point remaining");
        addActionComponent(attack);
    }

    private void addUnitVitals(Unit unit) {
        JProgressBar healthBar = new JProgressBar(0, unit.getMaxHitPoints());
        healthBar.setValue(unit.getHitPoints());
        healthBar.setString("HP " + unit.getHitPoints() + " / " + unit.getMaxHitPoints());
        healthBar.setStringPainted(true);
        healthBar.setToolTipText("HP measures wounds from wildlife and disasters; dice battles use combat hits.");
        healthBar.setForeground(healthColor(unit));
        healthBar.setMaximumSize(new Dimension(165, 20));
        addActionComponent(healthBar);

        JLabel actionPoints = new JLabel("Action Points: " + unit.getActionPoints()
                + " / " + unit.getMaxActionPoints());
        actionPoints.setFont(new Font("SansSerif", Font.BOLD, 12));
        actionPoints.setForeground(unit.getActionPoints() == 0
                ? new Color(245, 110, 95) : Color.WHITE);
        addActionComponent(actionPoints);
        if (unit instanceof MilitaryUnit military) {
            JLabel combatHits = new JLabel("Battle hits: " + military.getRemainingCombatHits()
                    + " / " + military.getKind().getCombatHitCapacity());
            combatHits.setForeground(Color.WHITE);
            combatHits.setToolTipText("Losing this many dice comparisons defeats the unit. Each lost comparison deals one full battle hit.");
            addActionComponent(combatHits);
        }
    }

    private Color healthColor(Unit unit) {
        double ratio = (double) unit.getHitPoints() / unit.getMaxHitPoints();
        if (ratio > 0.6) return new Color(70, 205, 90);
        if (ratio > 0.3) return new Color(235, 175, 45);
        return new Color(225, 65, 55);
    }

    private void addUnitTitle(Hex hex, Unit selectedUnit, Consumer<Unit> selectionCallback) {
        List<Unit> units = hex.getUnits();
        int selectedIndex = units.indexOf(selectedUnit);
        JPanel titleRow = new JPanel(new FlowLayout(FlowLayout.CENTER, 5, 0));
        titleRow.setOpaque(false);
        if (units.size() > 1) {
            titleRow.add(selectionButton("<", () -> selectionCallback.accept(
                    units.get(Math.floorMod(selectedIndex - 1, units.size())))));
        }
        JLabel title = new JLabel(selectedUnit.getClass().getSimpleName().toUpperCase()
                + "  " + (selectedIndex + 1) + "/" + units.size());
        title.setFont(new Font("Serif", Font.BOLD, 18));
        title.setForeground(new Color(250, 220, 100));
        titleRow.add(title);
        if (units.size() > 1) {
            titleRow.add(selectionButton(">", () -> selectionCallback.accept(
                    units.get((selectedIndex + 1) % units.size()))));
        }
        titleRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, titleRow.getPreferredSize().height));
        addActionComponent(titleRow);
    }

    private void addBuilderActions(Hex hex, Builder builder, Consumer<UnitActionCommand> callback) {
        JProgressBar charges = new JProgressBar(0, Builder.MAX_BUILD_CHARGES);
        charges.setValue(builder.getCharges());
        charges.setString("Builds left: " + builder.getCharges() + " / " + Builder.MAX_BUILD_CHARGES);
        charges.setStringPainted(true);
        charges.setForeground(new Color(220, 165, 60));
        charges.setMaximumSize(new Dimension(165, 20));
        charges.setToolTipText("Each build spends 1 AP and 1 lifetime charge. The third build removes the Builder.");
        addActionComponent(charges);
        addRuleText("1 build = 1 AP + 1 charge.\nThird build consumes this Builder.", false);
        if (hex.getBuilding() == null) {
            addSectionTitle("Build on this tile");
            boolean suitable = false;
            for (BuildingType type : BuildingType.values()) {
                if (!type.isPlacementValid(hex)) continue;
                suitable = true;
                addBuildingAction(builder, type, callback, true);
            }
            if (!suitable) addRuleText("No building matches this tile's terrain and resource.", true);
        } else {
            addRuleText("Built: " + hex.getBuilding().getClass().getSimpleName()
                    + ". Move a Worker here and Station Worker to produce resources.", false);
        }
        addInfrastructureActions(hex, builder, callback);
        if (hex.getBuilding() == null) {
            addSectionTitle("Other terrain requirements");
            for (BuildingType type : BuildingType.values()) {
                if (!type.isPlacementValid(hex)) addBuildingAction(builder, type, callback, false);
            }
        }
    }

    private void addBuildingAction(Builder builder, BuildingType type,
                                   Consumer<UnitActionCommand> callback, boolean showReason) {
        BuildingAvailability availability = session.building().getBuildAvailability(builder, type);
        CustomButton button = actionButton(type.getDisplayName(),
                () -> callback.accept(UnitActionCommand.build(type)));
        button.setEnabled(availability.available());
        button.setToolTipText(availability.message());
        addActionComponent(button);
        if (showReason) addRuleText(availability.message(), !availability.available());
    }

    private void addRuleText(String text, boolean warning) {
        JLabel label = new JLabel("<html><div style='width:155px'>" + text.replace("\n", "<br>") + "</div></html>");
        label.setFont(new Font("SansSerif", Font.PLAIN, 11));
        label.setForeground(warning ? new Color(255, 178, 125) : new Color(211, 225, 236));
        addActionComponent(label);
    }

    private void addInfrastructureActions(Hex hex, Builder builder, Consumer<UnitActionCommand> callback) {
        InfrastructureController infrastructureController = session.infrastructure();
        addSectionTitle("Infrastructure");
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
    }

    private void addInfrastructureAction(String title, InfrastructureAvailability availability,
                                         UnitActionCommand.Type type, Consumer<UnitActionCommand> callback) {
        CustomButton button = actionButton(title, () -> callback.accept(UnitActionCommand.of(type)));
        button.setEnabled(availability.available());
        button.setToolTipText(availability.message());
        addActionComponent(button);
    }

    private void addWorkerActions(Worker worker, Consumer<UnitActionCommand> callback) {
        WorkerController controller = session.workers();
        if (worker.isWorking()) {
            WorkerAvailability availability = controller.getReleaseAvailability(worker);
            CustomButton release = actionButton("Leave Facility",
                    () -> callback.accept(UnitActionCommand.of(UnitActionCommand.Type.RELEASE_WORKER)));
            release.setEnabled(availability.available());
            release.setToolTipText(availability.message());
            addActionComponent(release);
        } else {
            WorkerAvailability availability = controller.getStationAvailability(worker, 1);
            CustomButton station = actionButton("Station Worker",
                    () -> callback.accept(UnitActionCommand.of(UnitActionCommand.Type.STATION_WORKER)));
            station.setEnabled(availability.available());
            station.setToolTipText(availability.message());
            addActionComponent(station);
            if (!availability.available()) addRuleText(availability.message(), true);
        }
    }

    private void addSectionTitle(String text) {
        JLabel label = new JLabel(text);
        label.setFont(new Font("SansSerif", Font.BOLD, 12));
        label.setForeground(new Color(180, 215, 245));
        addActionComponent(label);
    }

    private void addActionComponent(JComponent component) {
        component.setAlignmentX(Component.CENTER_ALIGNMENT);
        buttonContainer.add(component);
        buttonContainer.add(Box.createVerticalStrut(6));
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
        SwingUtilities.invokeLater(() -> scrollPane.getVerticalScrollBar().setValue(0));
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        if (background != null && isVisible()) {
            graphics.drawImage(background, 0, 0, getWidth(), getHeight(), null);
        }
    }
}
