package view.input;

import controller.action.CameraManager;
import controller.action.PathFinder;
import controller.action.SelectionManager;
import model.map.Hex;
import model.units.Unit;
import view.map.GameMapPanel;
import view.ui.ProductionMenuPanel;

import javax.swing.SwingUtilities;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.util.Map;

public class MapInputListener extends MouseAdapter {

    private final GameMapPanel gameMapPanel;
    private final CameraManager cameraManager;
    private final SelectionManager selectionManager;
    private final ProductionMenuPanel productionMenu;

    private int lastMouseX;
    private int lastMouseY;

    // متغیرهای مربوط به انیمیشن Drag یونیت
    private Unit draggedUnit = null;
    private Map<Hex, Integer> reachableHexes = null;

    public MapInputListener(GameMapPanel gameMapPanel, CameraManager cameraManager, SelectionManager selectionManager, ProductionMenuPanel productionMenu) {
        this.gameMapPanel = gameMapPanel;
        this.cameraManager = cameraManager;
        this.selectionManager = selectionManager;
        this.productionMenu = productionMenu;
    }

    @Override
    public void mousePressed(MouseEvent e) {
        lastMouseX = e.getX();
        lastMouseY = e.getY();

        if (SwingUtilities.isLeftMouseButton(e)) {
            Hex clickedHex = gameMapPanel.getHexAtScreen(e.getX(), e.getY());

            if (clickedHex != null) {
                selectionManager.selectHex(clickedHex);
                productionMenu.updateMenu();

                // اگر روی یونیت کلیک کرده، درگ آغاز می‌شود
                if (clickedHex.getUnit() != null && clickedHex.getUnit().isAlive()) {
                    draggedUnit = clickedHex.getUnit();
                    reachableHexes = PathFinder.getReachableHexes(gameMapPanel.getGameMap(), clickedHex, draggedUnit.getActionPoints());
                    gameMapPanel.setDraggingUnit(draggedUnit, e.getX(), e.getY(), reachableHexes);
                }
            } else {
                selectionManager.deselect();
                productionMenu.updateMenu();
            }
            gameMapPanel.repaint();
        }
    }

    @Override
    public void mouseDragged(MouseEvent e) {
        // کلیک راست یا وسط: جابجایی دوربین
        if (SwingUtilities.isRightMouseButton(e) || SwingUtilities.isMiddleMouseButton(e)) {
            double zoom = cameraManager.getZoomLevel();
            double dx = (e.getX() - lastMouseX) / zoom;
            double dy = (e.getY() - lastMouseY) / zoom;
            gameMapPanel.panCamera(dx, dy);
            lastMouseX = e.getX();
            lastMouseY = e.getY();
        }
        else if (SwingUtilities.isLeftMouseButton(e) && draggedUnit != null) {
            gameMapPanel.updateDragPosition(e.getX(), e.getY());
            gameMapPanel.repaint();
        }
    }

    @Override
    public void mouseReleased(MouseEvent e) {
        if (SwingUtilities.isLeftMouseButton(e) && draggedUnit != null) {
            Hex targetHex = gameMapPanel.getHexAtScreen(e.getX(), e.getY());
            Hex startHex = draggedUnit.getCurrentHex();

            if (targetHex != null && targetHex != startHex && reachableHexes.containsKey(targetHex)) {
                int apCost = reachableHexes.get(targetHex);

                gameMapPanel.animateUnitMovement(draggedUnit, startHex, targetHex, () -> {
                    boolean success = draggedUnit.move(targetHex, apCost, gameMapPanel.getGameMap().getGrid());

                    if (success) {
                        selectionManager.selectHex(targetHex);
                        productionMenu.updateMenu();
                    }
                    gameMapPanel.repaint();
                });
            } else {
                selectionManager.selectHex(startHex);
            }

            draggedUnit = null;
            reachableHexes = null;
            gameMapPanel.clearDrag();
            gameMapPanel.repaint();
        }
    }

    @Override
    public void mouseWheelMoved(MouseWheelEvent e) {
        if (e.getWheelRotation() < 0) {
            cameraManager.zoomIn();
        } else {
            cameraManager.zoomOut();
        }
        gameMapPanel.repaint();
    }


}