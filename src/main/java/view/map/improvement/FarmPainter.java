package view.map.improvement;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Polygon;

final class FarmPainter implements ImprovementPainter {
    private static final Color TINT = new Color(149, 128, 54, 175);
    private static final Color SOIL = new Color(100, 65, 33);
    private static final Color FURROW = new Color(156, 113, 55);
    private static final Color LEAF = new Color(116, 158, 58);
    private static final Color GRAIN = new Color(239, 202, 94);
    private static final Color WOOD = new Color(170, 114, 62);
    private static final Color DARK_WOOD = new Color(75, 44, 28);
    private static final Color PLASTER = new Color(223, 193, 138);
    private static final BasicStroke DETAIL = new BasicStroke(1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
    private static final Polygon WEST_FIELD = new Polygon(
            new int[]{-65, -13, -4, -54}, new int[]{-12, -36, 8, 33}, 4);
    private static final Polygon SOUTH_FIELD = new Polygon(
            new int[]{-10, 40, 64, 12}, new int[]{24, 1, 19, 44}, 4);
    private static final Polygon ROOF = new Polygon(
            new int[]{3, 24, 46}, new int[]{-9, -28, -9}, 3);

    @Override
    public String label() {
        return "FARM";
    }

    @Override
    public Color groundTint() {
        return TINT;
    }

    @Override
    public void paintGround(Graphics2D graphics, boolean exhausted) {
        graphics.setColor(SOIL);
        graphics.fillPolygon(WEST_FIELD);
        graphics.fillPolygon(SOUTH_FIELD);
        graphics.setStroke(DETAIL);
        for (int row = 0; row < 6; row++) {
            int y = -7 + row * 6;
            graphics.setColor(FURROW);
            graphics.drawLine(-59, y, -13, y - 21);
            if (!exhausted) paintCropRow(graphics, -56, y - 2, row % 3 == 0 ? LEAF : GRAIN, 8);
        }
        for (int row = 0; row < 3; row++) {
            int y = 25 + row * 6;
            graphics.setColor(FURROW);
            graphics.drawLine(-3, y, 45, y - 22);
            if (!exhausted) paintCropRow(graphics, 0, y - 2, LEAF, 8);
        }
    }

    private void paintCropRow(Graphics2D graphics, int x, int y, Color color, int count) {
        graphics.setColor(color);
        for (int index = 0; index < count; index++) {
            int cropX = x + index * 6;
            int cropY = y - index * 3;
            graphics.drawLine(cropX, cropY, cropX, cropY - 4);
            graphics.drawLine(cropX - 2, cropY - 3, cropX, cropY - 1);
            graphics.drawLine(cropX + 2, cropY - 4, cropX, cropY - 2);
        }
    }

    @Override
    public void paintStructure(Graphics2D graphics, boolean exhausted) {
        graphics.setStroke(DETAIL);
        graphics.setColor(new Color(38, 34, 23, 85));
        graphics.fillOval(-40, 8, 105, 26);
        graphics.setColor(PLASTER);
        graphics.fillRoundRect(45, -13, 15, 36, 7, 7);
        graphics.setColor(DARK_WOOD);
        graphics.fillPolygon(new Polygon(new int[]{42, 52, 63}, new int[]{-12, -26, -12}, 3));
        graphics.drawLine(46, 2, 59, 2);
        graphics.drawLine(46, 13, 59, 13);
        graphics.setColor(WOOD);
        graphics.fillRect(9, -9, 32, 32);
        graphics.setColor(DARK_WOOD);
        graphics.drawRect(9, -9, 32, 32);
        for (int x = 14; x < 40; x += 6) graphics.drawLine(x, -7, x, 22);
        graphics.fillPolygon(ROOF);
        graphics.setColor(new Color(198, 140, 70));
        graphics.drawLine(5, -9, 24, -26);
        graphics.drawLine(24, -26, 44, -9);
        graphics.setColor(DARK_WOOD);
        graphics.fillRect(20, 6, 12, 17);
        graphics.setColor(GRAIN);
        graphics.fillRect(13, -3, 6, 6);
        graphics.fillRect(31, -3, 6, 6);
        if (!exhausted) {
            graphics.setColor(GRAIN);
            graphics.fillRoundRect(-36, 22, 15, 10, 5, 5);
            graphics.fillRoundRect(-22, 18, 13, 10, 5, 5);
            graphics.setColor(FURROW);
            graphics.drawOval(-36, 22, 8, 10);
            graphics.drawLine(-14, 19, -14, 27);
        }
        graphics.setColor(DARK_WOOD);
        graphics.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        graphics.drawLine(-57, 27, -17, 10);
        graphics.drawLine(-57, 32, -17, 15);
        for (int post = 0; post < 4; post++) {
            int x = -57 + post * 13;
            int y = 32 - post * 6;
            graphics.drawLine(x, y - 10, x, y + 3);
        }
    }
}
