package view.ui;

import model.buildings.BuildingType;
import model.buildings.TownHall;
import model.game.GameState;
import model.map.Hex;
import model.units.BorderExpander;
import model.units.Builder;
import model.units.Worker;
import view.assets.AssetManager;

import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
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

    public void updatePanel(GameState state, Hex hex, Consumer<UnitActionCommand> callback) {
        buttonContainer.removeAll();
        if (hex == null || hex.getUnit() == null) {
            setVisible(false);
            refreshLayout();
            return;
        }

        addUnitTitle(hex);
        if (hex.getUnit() instanceof Builder builder) {
            addBuilderActions(state, hex, builder, callback);
        } else if (hex.getUnit() instanceof Worker worker) {
            addWorkerActions(hex, worker, callback);
        } else if (hex.getUnit() instanceof BorderExpander && hex.getBuilding() == null) {
            buttonContainer.add(actionButton("Expand Borders",
                    () -> callback.accept(UnitActionCommand.of(UnitActionCommand.Type.EXPAND_BORDER))));
        }
        setVisible(true);
        refreshLayout();
    }

    private void addUnitTitle(Hex hex) {
        JLabel title = new JLabel(hex.getUnit().getClass().getSimpleName().toUpperCase());
        title.setFont(new Font("Serif", Font.BOLD, 18));
        title.setForeground(new Color(250, 220, 100));
        buttonContainer.add(title);
    }

    private void addBuilderActions(GameState state, Hex hex, Builder builder, Consumer<UnitActionCommand> callback) {
        JLabel charges = new JLabel("Charges: " + builder.getCharges());
        charges.setFont(new Font("SansSerif", Font.BOLD, 12));
        charges.setForeground(Color.WHITE);
        buttonContainer.add(charges);
        if (hex.getBuilding() != null) return;
        if (!hex.isInsideBorder()) {
            JLabel warning = new JLabel("Outside Territory!");
            warning.setFont(new Font("SansSerif", Font.BOLD, 12));
            warning.setForeground(new Color(250, 100, 100));
            buttonContainer.add(warning);
            return;
        }
        for (BuildingType type : BuildingType.values()) {
            if (type.canBuildOn(hex, state.getPlayerTownHall().getTechnologyManager())) {
                buttonContainer.add(actionButton(type.getDisplayName(),
                        () -> callback.accept(UnitActionCommand.build(type))));
            }
        }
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
