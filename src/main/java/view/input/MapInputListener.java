package view.input;

import controller.action.ActionController;
import view.map.GameMapPanel;

import javax.swing.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;

public class MapInputListener extends MouseAdapter {

    private final GameMapPanel mapPanel;
    private final ActionController actionController;
    private int lastMouseX;
    private int lastMouseY;

    public MapInputListener(GameMapPanel mapPanel, ActionController actionController) {
        this.mapPanel = mapPanel;
        this.actionController = actionController;
    }

    @Override
    public void mousePressed(MouseEvent e) {
        lastMouseX = e.getX();
        lastMouseY = e.getY();
    }

    @Override
    public void mouseDragged(MouseEvent e) {
        if (SwingUtilities.isRightMouseButton(e) || SwingUtilities.isMiddleMouseButton(e)) {
            int dx = e.getX() - lastMouseX;
            int dy = e.getY() - lastMouseY;
            mapPanel.panCamera(dx, dy);
            lastMouseX = e.getX();
            lastMouseY = e.getY();
        }
    }

    @Override
    public void mouseWheelMoved(MouseWheelEvent e) {
        actionController.handleMouseScroll(e.getPreciseWheelRotation());
        mapPanel.repaint();
    }
}