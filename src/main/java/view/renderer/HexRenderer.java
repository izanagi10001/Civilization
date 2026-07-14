package view.renderer;

import model.map.Hex;
import view.assets.AssetManager;

import java.awt.*;

public class HexRenderer {

    public void render(Graphics2D g2d, Hex hex, Polygon polygon, int x, int y, int width, int height) {
        drawTerrain(g2d, hex, polygon, x, y, width, height);
        drawBuilding(g2d, hex, x, y, width, height);
        drawUnit(g2d, hex, x, y, width, height);
    }

    private void drawTerrain(Graphics2D g2d, Hex hex, Polygon polygon, int x, int y, int width, int height) {
        if (hex.getTerrainType() != null) {
            Image terrainImg = AssetManager.getAsset(hex.getTerrainType().name());
            if (terrainImg != null) {
                Shape oldClip = g2d.getClip();
                g2d.clip(polygon);

                int bleedX = (int) (width * 0.08);
                int bleedY = (int) (height * 0.08);
                g2d.drawImage(terrainImg, x - bleedX, y - bleedY, width + (bleedX * 2), height + (bleedY * 2), null);

                g2d.setClip(oldClip);
            } else {
                g2d.setColor(new Color(107, 142, 35));
                g2d.fill(polygon);
            }
        } else {
            g2d.setColor(new Color(60, 90, 40));
            g2d.fill(polygon);
        }
    }

    private void drawBuilding(Graphics2D g2d, Hex hex, int x, int y, int width, int height) {
        if (hex.getBuilding() != null) {
            String buildingKey = hex.getBuilding().getClass().getSimpleName().toUpperCase();
            Image buildingImg = AssetManager.getAsset(buildingKey);
            if (buildingImg != null) {
                g2d.drawImage(buildingImg, x, y, width, height, null);
            }
        }
    }

    private void drawUnit(Graphics2D g2d, Hex hex, int x, int y, int width, int height) {
        if (hex.getUnit() != null) {
            String unitKey = hex.getUnit().getClass().getSimpleName().toUpperCase();
            Image unitImg = AssetManager.getAsset(unitKey);
            if (unitImg != null) {
                int unitSize = (int) (width * 0.65);
                int unitX = x + (width - unitSize) / 2;
                int unitY = y + (height - unitSize) / 2;
                g2d.drawImage(unitImg, unitX, unitY, unitSize, unitSize, null);
            }
        }
    }
}