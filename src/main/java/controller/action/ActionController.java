package controller.action;

import controller.GameController;
import model.map.Hex;

public class ActionController {

    private final GameController gameController;
    private final SelectionManager selectionManager;
    private final MovementManager movementManager;
    private final CameraManager cameraManager;

    public ActionController(GameController gameController) {
        this.gameController = gameController;
        this.selectionManager = new SelectionManager();
        this.movementManager = new MovementManager(gameController.getGameMap());
        this.cameraManager = new CameraManager(1.0, 0.5, 3.0, 0.25);
    }

    public void handleLeftClickOnHex(Hex clickedHex) {
        if (clickedHex != null) {
            selectionManager.selectHex(clickedHex);
        } else {
            selectionManager.deselect();
        }
    }

    public boolean handleRightClickDragAndDrop(Hex targetHex) {
        if (selectionManager.hasSelectedUnit()) {
            boolean success = movementManager.moveUnit(selectionManager.getSelectedUnit(), targetHex);
            if (success) {
                selectionManager.selectHex(targetHex);
            }
            return success;
        }
        return false;
    }

    public void handleMouseScroll(double deltaY) {
        if (deltaY > 0) {
            cameraManager.zoomIn();
        } else if (deltaY < 0) {
            cameraManager.zoomOut();
        }
    }

    public SelectionManager getSelectionManager() {
        return selectionManager;
    }

    public MovementManager getMovementManager() {
        return movementManager;
    }

    public CameraManager getCameraManager() {
        return cameraManager;
    }
}