package view.map.improvement;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Polygon;

final class IronMinePainter implements ImprovementPainter {
    private static final Color TINT = new Color(111, 77, 60, 175);
    private static final Color ROCK = new Color(69, 76, 79);
    private static final Color ROCK_LIGHT = new Color(113, 124, 123);
    private static final Color ORE = new Color(174, 96, 59);
    private static final Color ORE_LIGHT = new Color(224, 156, 95);
    private static final Color TIMBER = new Color(156, 109, 63);
    private static final Color DARK_WOOD = new Color(79, 49, 33);
    private static final Color DARK = new Color(18, 25, 29);
    private static final Color STEEL = new Color(173, 189, 187);
    private static final Polygon OUTCROP = new Polygon(
            new int[]{-54, -33, -7, 21, 34, 9, -49},
            new int[]{15, -26, -34, -20, 17, 34, 32}, 7);

    @Override
    public String label() {
        return "IRON MINE";
    }

    @Override
    public Color groundTint() {
        return TINT;
    }

    @Override
    public void paintGround(Graphics2D graphics, boolean exhausted) {
        graphics.setColor(ROCK);
        graphics.fillPolygon(OUTCROP);
        graphics.setColor(ROCK_LIGHT);
        graphics.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        graphics.drawLine(-50, 13, -31, -21);
        graphics.drawLine(-31, -21, -8, -29);
        graphics.drawLine(22, -10, 28, 12);
        if (!exhausted) {
            graphics.setColor(ORE);
            graphics.setStroke(new BasicStroke(4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            graphics.drawLine(-47, 14, -36, 0);
            graphics.drawLine(-36, 0, -41, -8);
            graphics.drawLine(25, 5, 22, 19);
            graphics.setColor(ORE_LIGHT);
            graphics.setStroke(new BasicStroke(1.5f));
            graphics.drawLine(-48, 14, -37, 0);
        }
    }

    @Override
    public void paintStructure(Graphics2D graphics, boolean exhausted) {
        graphics.setColor(DARK);
        graphics.fillRoundRect(-26, -23, 43, 46, 20, 20);
        graphics.setColor(DARK_WOOD);
        graphics.fillRect(-29, -23, 8, 48);
        graphics.fillRect(11, -23, 8, 48);
        graphics.fillRect(-32, -27, 54, 9);
        graphics.setColor(TIMBER);
        graphics.fillRect(-27, -23, 4, 46);
        graphics.fillRect(13, -23, 4, 46);
        graphics.fillRect(-31, -26, 52, 5);
        graphics.setStroke(new BasicStroke(2f));
        graphics.drawLine(-23, -18, -13, -8);
        graphics.drawLine(12, -18, 2, -8);
        graphics.setColor(DARK_WOOD);
        graphics.setStroke(new BasicStroke(3f));
        for (int tie = 0; tie < 5; tie++) {
            int y = 13 + tie * 6;
            int offset = tie * 3;
            graphics.drawLine(-20 + offset, y, 4 + offset, y);
        }
        graphics.setColor(STEEL);
        graphics.setStroke(new BasicStroke(2f));
        graphics.drawLine(-16, 11, -4, 40);
        graphics.drawLine(0, 11, 16, 40);
        graphics.setColor(DARK);
        graphics.fillOval(8, 30, 8, 8);
        graphics.fillOval(28, 27, 8, 8);
        graphics.setColor(new Color(91, 111, 118));
        Polygon cart = new Polygon(new int[]{3, 29, 35, 10}, new int[]{18, 15, 30, 34}, 4);
        graphics.fillPolygon(cart);
        graphics.setColor(STEEL);
        graphics.setStroke(new BasicStroke(2f));
        graphics.drawPolygon(cart);
        graphics.setColor(DARK);
        graphics.fillPolygon(new Polygon(new int[]{5, 27, 31, 10}, new int[]{18, 16, 22, 26}, 4));
        if (!exhausted) {
            paintOre(graphics, 10, 20, 10);
            paintOre(graphics, 19, 18, 10);
            paintOre(graphics, 19, 24, 9);
            paintOre(graphics, 42, 26, 11);
        }
        graphics.setColor(DARK_WOOD);
        graphics.fillRect(23, -17, 8, 12);
        graphics.setColor(new Color(250, 207, 105));
        graphics.fillRect(25, -15, 4, 7);
        graphics.setColor(TIMBER);
        graphics.setStroke(new BasicStroke(3f));
        graphics.drawLine(-46, 28, -35, 7);
        graphics.setColor(STEEL);
        graphics.drawLine(-41, 2, -33, 6);
        graphics.drawLine(-33, 6, -28, 15);
    }

    private void paintOre(Graphics2D graphics, int x, int y, int size) {
        Polygon chunk = new Polygon(new int[]{x - size / 2, x - 2, x + size / 2, x + 2},
                new int[]{y, y - size, y - 4, y + 2}, 4);
        graphics.setColor(ORE);
        graphics.fillPolygon(chunk);
        graphics.setColor(ORE_LIGHT);
        graphics.setStroke(new BasicStroke(1.5f));
        graphics.drawLine(x - size / 2, y - 1, x - 2, y - size + 1);
    }
}
