package view.renderer;

import model.map.Hex;
import model.units.Unit;
import view.assets.AssetManager;

import java.awt.*;
import java.awt.image.BufferedImage;

public class HexRenderer {

    public void render(Graphics2D g2d, Hex hex, Polygon hexPolygon, int x, int y, double width, double height) {

        // 1. ذخیره تنظیمات اصلی برش
        Shape originalClip = g2d.getClip();

        // 2. برش دقیق گرافیک به شکل شش‌ضلعی
        g2d.clip(hexPolygon);

        // ترفند Bleed: بزرگ‌تر کردن 4 پیکسلی تصویر برای بیرون انداختن لبه‌های سفیدِ عکس
        int bleed = 4;
        int imgX = x - bleed;
        int imgY = y - bleed;
        int imgWidth = (int) width + (bleed * 2);
        int imgHeight = (int) height + (bleed * 2);

        // 3. اول رسم زمین پایه (چمن) برای اینکه زیر کوه‌ها سیاه نشه
        BufferedImage baseImg = AssetManager.getAsset("GRASSLAND");
        if (baseImg != null) {
            g2d.drawImage(baseImg, imgX, imgY, imgWidth, imgHeight, null);
        }

        // 4. رسم کوه یا جنگل روی زمین چمن
        String terrainKey = hex.getTerrainType().name();
        if (!terrainKey.equals("GRASSLAND")) {
            BufferedImage terrainImg = AssetManager.getAsset(terrainKey);
            if (terrainImg != null) {
                g2d.drawImage(terrainImg, imgX, imgY, imgWidth, imgHeight, null);
            }
        }

        // 5. برداشتن محدودیت برش تا ساختمان و یونیت بتونن مثل پین از کادر بیرون بزنن
        g2d.setClip(originalClip);

        // رسم ساختمان
        if (hex.getBuilding() != null) {
            String buildingKey = hex.getBuilding().getClass().getSimpleName().toUpperCase();
            BufferedImage buildingImg = AssetManager.getAsset(buildingKey);
            if (buildingImg != null) {
                g2d.drawImage(buildingImg, x, y, (int) width, (int) height, null);
            }
        }

        // رسم یونیت
        Unit unit = hex.getUnit();
        if (unit != null) {
            String unitKey = unit.getClass().getSimpleName().toUpperCase();
            BufferedImage unitImg = AssetManager.getAsset(unitKey);
            if (unitImg != null) {
                int unitWidth = (int) (width * 0.55);
                int unitHeight = (int) (height * 0.55);

                int unitX = x + (int) (width / 2) - (unitWidth / 2);
                int unitY = y + (int) (height / 2) - unitHeight - 5;

                g2d.drawImage(unitImg, unitX, unitY, unitWidth, unitHeight, null);
            }
        }
    }
}