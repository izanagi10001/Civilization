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
        Shape oldClip = g2d.getClip();
        g2d.clip(polygon);

        int bleedX = (int) (width * 0.15);
        int bleedY = (int) (height * 0.15);

        Image baseImg = AssetManager.getAsset("GRASSLAND");
        if (baseImg != null) {
            g2d.drawImage(baseImg, x - bleedX, y - bleedY, width + (bleedX * 2), height + (bleedY * 2), null);
        } else {
            g2d.setColor(new Color(107, 142, 35));
            g2d.fill(polygon);
        }

        if (hex.getTerrainType() != null && !hex.getTerrainType().name().equals("GRASSLAND")) {
            String typeName = hex.getTerrainType().name();
            Image featureImg = AssetManager.getAsset(typeName);

            if (featureImg != null) {
                int featureBleedX = 0;
                int featureBleedY = 0;

                if (typeName.equals("MOUNTAIN")) {
                    featureBleedX = (int) (width * 0.20);
                    featureBleedY = (int) (height * 0.20);
                }

                g2d.drawImage(featureImg, x - featureBleedX, y - featureBleedY, width + (featureBleedX * 2), height + (featureBleedY * 2), null);
            }
        }

        g2d.setClip(oldClip);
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