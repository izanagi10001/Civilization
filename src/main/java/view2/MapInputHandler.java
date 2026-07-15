package view2;

import java.awt.event.*;
import java.awt.geom.Point2D;

public class MapInputHandler extends MouseAdapter {
    private final GamePanel panel;
    private Point2D lastMousePos;

    public MapInputHandler(GamePanel panel) {
        this.panel = panel;
    }

    @Override
    public void mousePressed(MouseEvent e) { lastMousePos = e.getPoint(); }

    @Override
    public void mouseDragged(MouseEvent e) {
        if (lastMousePos != null) {
            panel.panCamera((e.getX() - lastMousePos.getX()) / panel.getZoom(),
                    (e.getY() - lastMousePos.getY()) / panel.getZoom());
            lastMousePos = e.getPoint();
        }
    }

    @Override
    public void mouseWheelMoved(MouseWheelEvent e) {
        panel.zoom(e.getPreciseWheelRotation() < 0 ? 1.1 : 0.9);
    }
}