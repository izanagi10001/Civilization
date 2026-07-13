package controller.action;

public class CameraManager {

    private double zoomLevel;
    private final double minZoom;
    private final double maxZoom;
    private final double zoomStep;

    public CameraManager(double initialZoom, double minZoom, double maxZoom, double zoomStep) {
        this.zoomLevel = initialZoom;
        this.minZoom = minZoom;
        this.maxZoom = maxZoom;
        this.zoomStep = zoomStep;
    }

    public void zoomIn() {
        this.zoomLevel += zoomStep;
        if (this.zoomLevel > maxZoom) {
            this.zoomLevel = maxZoom;
        }
    }

    public void zoomOut() {
        this.zoomLevel -= zoomStep;
        if (this.zoomLevel < minZoom) {
            this.zoomLevel = minZoom;
        }
    }

    public double getZoomLevel() {
        return zoomLevel;
    }
}