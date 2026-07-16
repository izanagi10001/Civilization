package view.ui;

import controller.GameController;
import model.buildings.*;
import model.map.Hex;
import model.map.TerrainType;
import model.resources.ResourceType;
import model.technology.TechnologyType;
import model.units.Builder;
import model.units.Worker;
import view.assets.AssetManager;

import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;

public class UnitActionPanel extends JPanel {

    private final BufferedImage background;
    private final GameController gameController;
    private final JPanel btnContainer;

    public interface UnitAction {
        void execute(Building bld);
    }

    public UnitActionPanel(GameController gameController) {
        this.gameController = gameController;
        this.background = AssetManager.getAsset("UNIT_PANEL_BG");
        setLayout(new BorderLayout());
        setOpaque(false);
        setBorder(BorderFactory.createEmptyBorder(30, 25, 25, 25));

        btnContainer = new JPanel();
        btnContainer.setLayout(new FlowLayout(FlowLayout.CENTER, 5, 8));
        btnContainer.setOpaque(false);
        add(btnContainer, BorderLayout.CENTER);
        setVisible(false);
    }

    public void updatePanel(Hex hex, UnitAction callback) {
        btnContainer.removeAll();
        if (hex != null && hex.getUnit() != null) {
            var u = hex.getUnit();
            JLabel title = new JLabel(u.getClass().getSimpleName().toUpperCase());
            title.setFont(new Font("Serif", Font.BOLD, 18));
            title.setForeground(new Color(250, 220, 100));
            btnContainer.add(title);

            if (u instanceof Builder builder) {
                JLabel chg = new JLabel("Charges: " + builder.getCharges());
                chg.setFont(new Font("SansSerif", Font.BOLD, 12));
                chg.setForeground(Color.WHITE);
                btnContainer.add(chg);

                if (hex.getBuilding() == null) {
                    if ((hex.getTerrainType() == TerrainType.GRASSLAND || hex.getTerrainType() == TerrainType.PLAINS)
                            && hex.getResourceType() == ResourceType.FOOD) {
                        btnContainer.add(createBtn("Build Farm", () -> callback.execute(new Farm(hex))));
                    }
                    if (hex.getTerrainType() == TerrainType.FOREST) {
                        btnContainer.add(createBtn("Build Mill", () -> callback.execute(new LumberMill(hex))));
                    }
                    if (hex.getTerrainType() == TerrainType.MOUNTAIN) {
                        if (gameController.getPlayerTownHall().getTechnologyManager().isUnlocked(TechnologyType.STONE_MINE_TECH)) {
                            btnContainer.add(createBtn("Stone Mine", () -> callback.execute(new StoneMine(hex))));
                        }
                        if (hex.getResourceType() == ResourceType.IRON && gameController.getPlayerTownHall().getTechnologyManager().isUnlocked(TechnologyType.IRON_MINE_TECH)) {
                            btnContainer.add(createBtn("Iron Mine", () -> callback.execute(new IronMine(hex))));
                        }
                    }
                }
            } else if (u instanceof Worker worker) {
                if (hex.getBuilding() != null && !(hex.getBuilding() instanceof TownHall)) {
                    if (worker.isWorking()) {
                        btnContainer.add(createBtn("Leave Facility", () -> callback.execute(null)));
                    } else if (worker.getActionPoints() > 0 && hex.getBuilding().getStationedWorkers().size() < hex.getBuilding().getWorkerCapacity()) {
                        btnContainer.add(createBtn("Station", () -> callback.execute(null)));
                    }
                }
            }
            setVisible(true);
        } else {
            setVisible(false);
        }
        revalidate();
        repaint();
    }

    private CustomButton createBtn(String title, Runnable action) {
        CustomButton b = new CustomButton(title, AssetManager.getAsset("BUTTON_BG"), 160, 40);
        b.addActionListener(e -> action.run());
        return b;
    }

    @Override
    protected void paintComponent(Graphics g) {
        if (background != null && isVisible()) g.drawImage(background, 0, 0, getWidth(), getHeight(), null);
    }
}