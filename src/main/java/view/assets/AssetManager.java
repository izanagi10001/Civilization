package view.assets;

import model.map.Hex;
import model.map.TerrainType;
import model.resources.ResourceType;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

public class AssetManager {

    private static final Map<String, BufferedImage> assets = new HashMap<>();

    public static void loadAsset(String key, String filename) {
        loadAsset(key, filename, false);
    }

    private static void loadAsset(String key, String filename, boolean optional) {
        try {
            File file = new File("src/main/resources/images/" + filename);
            if (file.exists()) {
                assets.put(key, ImageIO.read(file));
                return;
            }
            try (InputStream is = AssetManager.class.getResourceAsStream("/images/" + filename)) {
                if (is == null) {
                    if (!optional) System.err.println("Missing asset: " + filename);
                    return;
                }
                assets.put(key, ImageIO.read(is));
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public static BufferedImage getAsset(String key) {
        return assets.get(key);
    }

    private static void loadOptionalAsset(String key, String filename) {
        loadAsset(key, filename, true);
    }

    public static BufferedImage getTerrainAsset(Hex hex) {
        if (hex.getTerrainType() == TerrainType.MOUNTAIN && hex.getResourceType() == ResourceType.IRON) {
            BufferedImage ironMountain = getAsset("MOUNTAIN_IRON");
            if (ironMountain != null) return ironMountain;
        }
        return getAsset(hex.getTerrainType().name());
    }

    public static void loadMenuAssets() {
        loadAsset("MENU_BG", "menu_background.png");
        loadAsset("BUTTON_BG", "button_bg.png");
    }

    public static void loadGameAssets() {
        loadAsset("FOREST", "Forest.png");
        loadAsset("PLAINS", "Plain.png");
        loadAsset("MOUNTAIN", "Mountain1.png");
        assets.put("MOUNTAIN_IRON", getAsset("MOUNTAIN"));
        loadAsset("MOUNTAIN_RANGE", "mountain.png");
        assets.put("VOLCANO", getAsset("MOUNTAIN_RANGE"));
        loadAsset("GRASSLAND", "grassland.png");
        loadAsset("COAST", "terrain/coast_tile_v2.png");
        loadAsset("SEA", "terrain/sea_tile_v2.png");

        loadAsset("FARM", "farm.png");
        loadOptionalAsset("LUMBERMILL", "lumber_mill.png");
        loadOptionalAsset("STONEMINE", "stone_mine.png");
        loadOptionalAsset("IRONMINE", "iron_mine.png");

        loadAsset("ICON_FOOD", "icon_food.png");
        loadAsset("ICON_WOOD", "icon_wood.png");
        loadAsset("ICON_STONE", "icon_stone.png");
        loadAsset("ICON_IRON", "icon_iron.png");

        loadAsset("BUTTON_END_TURN", "button_end_turn.png");
        loadAsset("HUD_BG", "hud_bg.png");
        loadAsset("PANEL_BG", "panel_bg.png");
        loadAsset("TOWNHALL", "townHall.png");

        loadAsset("UNIT_PANEL_BG", "unit_panel_bg.png");
        loadAsset("PROD_BTN_BG", "prod_btn_bg.png");
        loadAsset("UNIT_PIN_FRAME", "units/unit_pin_frame_v2.png");
    }
}
