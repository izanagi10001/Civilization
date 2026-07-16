package view.assets;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

public class AssetManager {

    private static final Map<String, BufferedImage> assets = new HashMap<>();
    private static final String BASE_PATH = "src/main/resources/images/";

    public static void loadAsset(String key, String filename) {
        try {
            File file = new File(BASE_PATH + filename);
            if (file.exists()) {
                BufferedImage image = ImageIO.read(file);
                assets.put(key, image);
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public static BufferedImage getAsset(String key) {
        return assets.get(key);
    }

    public static void loadMenuAssets() {
        loadAsset("MENU_BG", "menu_background.png");
        loadAsset("BUTTON_BG", "button_bg.png");
    }

    public static void loadGameAssets() {
        loadAsset("FOREST", "forest.png");
        loadAsset("PLAINS", "plain.png");
        loadAsset("MOUNTAIN", "mountain.png");
        loadAsset("GRASSLAND", "grassland.png");

        loadAsset("ICON_FOOD", "icon_food.png");
        loadAsset("ICON_WOOD", "icon_wood.png");
        loadAsset("ICON_STONE", "icon_stone.png");
        loadAsset("ICON_IRON", "icon_iron.png");

        loadAsset("BUTTON_END_TURN", "button_end_turn.png");
        loadAsset("HUD_BG", "hud_bg.png");
        loadAsset("PANEL_BG", "panel_bg.png");
    }
}