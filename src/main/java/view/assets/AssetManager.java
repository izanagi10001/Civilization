package view.assets;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

public class AssetManager {

    private static final Map<String, BufferedImage> assets = new HashMap<>();

    public static void loadAsset(String key, String path) {
        try {
            BufferedImage image = ImageIO.read(new File(path));
            assets.put(key, image);
            System.out.println("Asset loaded successfully: " + key);
        } catch (IOException e) {
            System.err.println("Failed to load asset [" + key + "] from path: " + path);
        }
    }

    public static BufferedImage getAsset(String key) {
        return assets.get(key);
    }

    public static void loadAllAssets() {
        String basePath = "src/main/resources/images/";
        loadAsset("GRASSLAND", basePath + "Plain1.png");
    }
}