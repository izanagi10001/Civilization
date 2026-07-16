package view;

import controller.GameController;
import controller.TurnController;
import controller.movement.MovementController;
import controller.movement.PathFinder;
import controller.unit.BuilderController;
import model.buildings.Farm;
import model.map.Hex;
import model.resources.ResourceType;
import model.units.Builder;
import model.units.Worker;
import model.units.Unit;
import view.assets.AssetManager;
import view.map.GameMapPanel;
import view.ui.HUDPanel;
import view.ui.SlidingMenuPanel;
import view.ui.UnitActionPanel;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseMotionAdapter;
import java.util.HashMap;

public class GameScreen extends JLayeredPane {

    private final GameController gameController;
    private final GameMapPanel mapPanel;
    private final HUDPanel hudPanel;
    private final SlidingMenuPanel sideMenu;
    private final UnitActionPanel unitPanel;

    private final MovementController movementController;
    private final BuilderController builderController;

    private Hex currentSelectedHex = null;
    private Unit draggingUnit = null;

    public GameScreen(GameController gameController) {
        this.gameController = gameController;
        TurnController turnController = new TurnController(gameController);
        this.movementController = new MovementController(gameController.getGameMap());
        this.builderController = new BuilderController();

        AssetManager.loadGameAssets();

        Dimension screenSize = Toolkit.getDefaultToolkit().getScreenSize();
        setPreferredSize(screenSize);

        mapPanel = new GameMapPanel(gameController.getGameMap());
        mapPanel.setBounds(0, 0, screenSize.width, screenSize.height);

        hudPanel = new HUDPanel(gameController, turnController);
        hudPanel.setBounds(0, 0, screenSize.width, 110);

        sideMenu = new SlidingMenuPanel(gameController, screenSize.width, screenSize.height, 330, () -> hudPanel.refreshHUD());

        unitPanel = new UnitActionPanel(gameController);
        unitPanel.setBounds(screenSize.width - 250, screenSize.height - 270, 230, 230);

        mapPanel.addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                if (SwingUtilities.isLeftMouseButton(e)) {
                    Hex hex = mapPanel.getHexAtScreen(e.getX(), e.getY());
                    if (hex != null && hex.getUnit() != null) {
                        currentSelectedHex = hex;
                        draggingUnit = hex.getUnit();
                        mapPanel.setSelection(hex, PathFinder.getReachableHexes(gameController.getGameMap(), hex, draggingUnit.getActionPoints()));
                        mapPanel.setDragVisual(draggingUnit, e.getX(), e.getY());
                        refreshUnitPanel(hex);
                    } else if (hex != null) selectHex(hex);
                }
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                if (SwingUtilities.isLeftMouseButton(e) && draggingUnit != null) {
                    Hex dropHex = mapPanel.getHexAtScreen(e.getX(), e.getY());
                    mapPanel.setDragVisual(null, 0, 0);

                    if (dropHex != null && dropHex != currentSelectedHex && dropHex.getUnit() == null) {
                        var reachable = PathFinder.getReachableHexes(gameController.getGameMap(), currentSelectedHex, draggingUnit.getActionPoints());
                        if (reachable.containsKey(dropHex)) {
                            Unit moving = draggingUnit;
                            Hex oldHex = currentSelectedHex;
                            mapPanel.animateMovement(moving, oldHex, dropHex, () -> {
                                movementController.moveUnit(moving, dropHex);
                                selectHex(dropHex);
                                hudPanel.refreshHUD();
                            });
                        }
                    } else mapPanel.repaint();
                    draggingUnit = null;
                }
            }
        });

        mapPanel.addMouseMotionListener(new MouseMotionAdapter() {
            @Override
            public void mouseDragged(MouseEvent e) {
                if (SwingUtilities.isLeftMouseButton(e) && draggingUnit != null) mapPanel.setDragVisual(draggingUnit, e.getX(), e.getY());
            }
        });

        add(mapPanel, JLayeredPane.DEFAULT_LAYER);
        add(hudPanel, JLayeredPane.PALETTE_LAYER);
        add(sideMenu, JLayeredPane.POPUP_LAYER);
        add(unitPanel, JLayeredPane.MODAL_LAYER);
    }

    private void selectHex(Hex hex) {
        currentSelectedHex = hex;
        if (hex.getBuilding() != null && hex.getBuilding().getClass().getSimpleName().equals("TownHall")) {
            sideMenu.toggleMenu(true);
            mapPanel.setSelection(hex, null);
            unitPanel.updatePanel(null, null);
        } else {
            sideMenu.toggleMenu(false);
            refreshUnitPanel(hex);
        }
    }

    private void refreshUnitPanel(Hex hex) {
        if (hex.getUnit() != null) {
            mapPanel.setSelection(hex, PathFinder.getReachableHexes(gameController.getGameMap(), hex, hex.getUnit().getActionPoints()));
            unitPanel.updatePanel(hex, building -> {
                if (hex.getUnit() instanceof Builder b && building != null) {
                    if (b.getActionPoints() < 1) return;
                    builderController.constructBuilding(b, hex, building, gameController.getPlayerTownHall().getTreasury(), new HashMap<>(), 1);
                } else if (hex.getUnit() instanceof Worker w) {
                    if (w.isWorking()) { w.leave(); hex.getBuilding().removeWorker(w); }
                    else { w.station(1); hex.getBuilding().stationWorker(w); }
                }
                mapPanel.repaint();
                selectHex(hex);
            });
        } else {
            mapPanel.setSelection(hex, null);
            unitPanel.updatePanel(null, null);
        }
    }
}