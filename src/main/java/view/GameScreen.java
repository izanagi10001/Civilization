package view;

import controller.TurnController;
import controller.movement.MovementController;
import controller.movement.PathFinder;
import controller.unit.BorderExpanderController;
import controller.unit.BuilderController;
import controller.unit.WorkerController;
import model.buildings.BuildingType;
import model.buildings.TownHall;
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

    private Hex selectedHex;
    private Unit draggingUnit;

    public GameScreen(GameState state, MainFrame mainFrame) {
        this.state = state;
        movementController = new MovementController(state.getGameMap());
        builderController = new BuilderController();
        workerController = new WorkerController();
        borderExpanderController = new BorderExpanderController(state);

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
        if (hex.getUnit() == null || !hex.getUnit().isAlive()) {
            selectHex(hex);
            return;
        }
        selectedHex = hex;
        draggingUnit = hex.getUnit();
        mapPanel.setSelection(hex, PathFinder.getReachableHexes(
                state.getGameMap(), hex, draggingUnit.getActionPoints()));
        mapPanel.setDragVisual(draggingUnit, event.getX(), event.getY());
        refreshUnitPanel(hex);
    }

    private void finishUnitDrag(MouseEvent event) {
        if (!SwingUtilities.isLeftMouseButton(event) || draggingUnit == null) return;
        Unit unit = draggingUnit;
        Hex origin = selectedHex;
        Hex destination = mapPanel.getHexAtScreen(event.getX(), event.getY());
        draggingUnit = null;
        mapPanel.setDragVisual(null, 0, 0);

        if (destination == null || destination == origin || destination.getUnit() != null
                || !movementController.moveUnit(unit, destination)) {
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
        if (hex.getBuilding() instanceof TownHall) {
            sideMenu.toggleMenu(true);
            mapPanel.setSelection(hex, null);
            unitPanel.updatePanel(state, null, null);
            return;
        }
        sideMenu.toggleMenu(false);
        refreshUnitPanel(hex);
    }

    private void refreshUnitPanel(Hex hex) {
        if (hex.getUnit() == null) {
            mapPanel.setSelection(hex, null);
            unitPanel.updatePanel(state, null, null);
            return;
        }
        mapPanel.setSelection(hex, PathFinder.getReachableHexes(
                state.getGameMap(), hex, hex.getUnit().getActionPoints()));
        unitPanel.updatePanel(state, hex, command -> handleUnitAction(hex, command));
    }

    private void handleUnitAction(Hex hex, UnitActionCommand command) {
        switch (command.type()) {
            case BUILD -> buildOn(hex, command.buildingType());
            case STATION_WORKER -> {
                if (hex.getUnit() instanceof Worker worker) workerController.stationWorker(worker, 1);
            }
            case RELEASE_WORKER -> {
                if (hex.getUnit() instanceof Worker worker) workerController.leaveFacility(worker);
            }
            case EXPAND_BORDER -> expandBorder(hex);
        }
        mapPanel.repaint();
        hudPanel.refreshHUD();
        selectHex(hex);
    }

    private void buildOn(Hex hex, BuildingType buildingType) {
        if (!(hex.getUnit() instanceof Builder builder)) return;
        boolean built = builderController.constructBuilding(
                builder,
                buildingType,
                state.getPlayerTownHall().getTreasury(),
                state.getPlayerTownHall().getTechnologyManager(),
                1
        );
        if (!built) JOptionPane.showMessageDialog(this, "Building requirements are not met.");
    }

    private void expandBorder(Hex hex) {
        if (hex.getUnit() instanceof BorderExpander expander
                && !borderExpanderController.expandBorder(expander, 1)) {
            JOptionPane.showMessageDialog(this, "Wait next Turn!");
        }
    }
}
