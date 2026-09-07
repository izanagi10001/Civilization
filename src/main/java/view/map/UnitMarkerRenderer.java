package view.map;

import model.units.Unit;
import view.assets.AssetManager;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;

final class UnitMarkerRenderer {
    private static final int WIDTH = 42;
    private static final int HEIGHT = 52;
    private static final Color FRIENDLY = new Color(40, 190, 235, 235);
    private static final Color HOSTILE = new Color(220, 75, 55, 235);
    private static final Color SELECTED = new Color(255, 218, 70);

    void paint(Graphics2D graphics, Unit unit, int centerX, int centerY,
               boolean friendly, boolean selected) {
        if (unit == null) return;
        RenderingHints previousHints = (RenderingHints) graphics.getRenderingHints().clone();
        var previousStroke = graphics.getStroke();
        var previousFont = graphics.getFont();
        var previousColor = graphics.getColor();
        try {
            graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                    RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            Color allegiance = friendly ? FRIENDLY : HOSTILE;
            graphics.setColor(selected ? SELECTED : allegiance);
            graphics.fillOval(centerX - 22, centerY - 30, 44, 44);
            graphics.setColor(new Color(10, 20, 30, 210));
            graphics.setStroke(new BasicStroke(selected ? 4f : 2.5f));
            graphics.drawOval(centerX - 22, centerY - 30, 44, 44);

            BufferedImage frame = AssetManager.getAsset("UNIT_PIN_FRAME");
            if (frame != null) {
                graphics.drawImage(frame, centerX - WIDTH / 2, centerY - 31, WIDTH, HEIGHT, null);
            } else {
                paintFallbackFrame(graphics, centerX, centerY);
            }

            String glyph = glyphFor(unit);
            int fontSize = glyph.length() == 1 ? 15 : 11;
            graphics.setFont(new Font("SansSerif", Font.BOLD, fontSize));
            int textWidth = graphics.getFontMetrics().stringWidth(glyph);
            graphics.setColor(new Color(25, 36, 48));
            graphics.drawString(glyph, centerX - textWidth / 2,
                    centerY - 8 + graphics.getFontMetrics().getAscent() / 2);
        } finally {
            graphics.setStroke(previousStroke);
            graphics.setFont(previousFont);
            graphics.setColor(previousColor);
            graphics.setRenderingHints(previousHints);
        }
    }

    String glyphFor(Unit unit) {
        return switch (unit.getClass().getSimpleName()) {
            case "Builder" -> "BU";
            case "Worker" -> "WK";
            case "Explorer" -> "EX";
            case "BorderExpander" -> "BE";
            case "Swordsman" -> "SW";
            case "Archer" -> "AR";
            case "Cavalry" -> "CV";
            case "Catapult" -> "CT";
            case "Bear" -> "BR";
            case "FishingBoat" -> "FB";
            case "Galley" -> "GA";
            case "Pirate" -> "PI";
            default -> "U";
        };
    }

    private void paintFallbackFrame(Graphics2D graphics, int centerX, int centerY) {
        graphics.setColor(new Color(225, 185, 70));
        graphics.fillOval(centerX - 19, centerY - 27, 38, 38);
        int[] x = {centerX - 8, centerX + 8, centerX};
        int[] y = {centerY + 5, centerY + 5, centerY + 21};
        graphics.fillPolygon(x, y, 3);
        graphics.setColor(new Color(244, 228, 185));
        graphics.fillOval(centerX - 14, centerY - 22, 28, 28);
    }
}
