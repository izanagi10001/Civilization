package view.map.improvement;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Polygon;

final class StoneMinePainter implements ImprovementPainter {
    private static final Color TINT = new Color(153, 164, 164, 178);
    private static final Color ROCK = new Color(106, 117, 120);
    private static final Color SHELF = new Color(177, 185, 179);
    private static final Color FLOOR = new Color(124, 135, 133);
    private static final Color STONE_TOP = new Color(224, 226, 208);
    private static final Color STONE_FRONT = new Color(165, 180, 178);
    private static final Color STONE_SIDE = new Color(101, 120, 127);
    private static final Color TIMBER = new Color(136, 92, 51);
    private static final Color OUTLINE = new Color(53, 61, 63);
    private static final Polygon RIM = new Polygon(
            new int[]{-58, -38, 20, 57, 49, 11, -41},
            new int[]{-10, -32, -30, -6, 27, 44, 28}, 7);
    private static final Polygon TERRACE = new Polygon(
            new int[]{-44, -26, 18, 42, 34, 5, -31},
            new int[]{-1, -18, -17, -1, 22, 33, 21}, 7);
    private static final Polygon PIT = new Polygon(
            new int[]{-28, -15, 16, 28, 20, -2, -22},
            new int[]{9, -5, -4, 7, 20, 26, 20}, 7);

    @Override
    public String label() {
        return "STONE MINE";
    }

    @Override
    public Color groundTint() {
        return TINT;
    }

    @Override
    public void paintGround(Graphics2D graphics, boolean exhausted) {
        graphics.setColor(ROCK);
        graphics.fillPolygon(RIM);
        graphics.setStroke(new BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        graphics.setColor(SHELF);
        graphics.drawPolygon(RIM);
        graphics.fillPolygon(TERRACE);
        graphics.setColor(FLOOR);
        graphics.fillPolygon(PIT);
        graphics.setColor(OUTLINE);
        graphics.setStroke(new BasicStroke(1.5f));
        graphics.drawLine(-42, 1, -28, 10);
        graphics.drawLine(-37, 13, -24, 20);
        graphics.drawLine(36, 3, 25, 10);
        graphics.drawLine(29, 25, 18, 21);
        graphics.drawLine(-10, 30, -12, 42);
    }

    @Override
    public void paintStructure(Graphics2D graphics, boolean exhausted) {
        graphics.setStroke(new BasicStroke(5f, BasicStroke.CAP_SQUARE, BasicStroke.JOIN_MITER));
        graphics.setColor(OUTLINE);
        graphics.drawLine(-49, 16, -36, -26);
        graphics.drawLine(-36, -26, -24, 16);
        graphics.drawLine(-40, -27, 10, -24);
        graphics.setStroke(new BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        graphics.setColor(TIMBER);
        graphics.drawLine(-49, 15, -36, -26);
        graphics.drawLine(-36, -26, -24, 15);
        graphics.drawLine(-40, -27, 10, -24);
        graphics.drawLine(-45, 4, -27, 4);
        graphics.setColor(OUTLINE);
        graphics.fillOval(1, -29, 8, 8);
        graphics.setStroke(new BasicStroke(1.5f));
        graphics.drawLine(5, -23, 5, 1);
        graphics.drawArc(1, -1, 8, 8, 180, 200);
        if (!exhausted) {
            paintBlock(graphics, -3, 17, 16);
            paintBlock(graphics, 21, 23, 19);
            paintBlock(graphics, 39, 27, 17);
            paintBlock(graphics, 29, 12, 17);
        }
        graphics.setColor(TIMBER);
        graphics.setStroke(new BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        graphics.drawLine(-15, 27, -29, 5);
        graphics.setColor(STONE_TOP);
        graphics.setStroke(new BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        graphics.drawLine(-36, 8, -27, 1);
        graphics.drawLine(-27, 1, -17, 3);
    }

    private void paintBlock(Graphics2D graphics, int x, int y, int width) {
        int half = width / 2;
        Polygon top = new Polygon(new int[]{x, x + half, x + width, x + half},
                new int[]{y - 10, y - 14, y - 10, y - 5}, 4);
        Polygon front = new Polygon(new int[]{x, x + half, x + half, x},
                new int[]{y - 10, y - 5, y + 4, y}, 4);
        Polygon side = new Polygon(new int[]{x + half, x + width, x + width, x + half},
                new int[]{y - 5, y - 10, y - 1, y + 4}, 4);
        graphics.setColor(STONE_FRONT);
        graphics.fillPolygon(front);
        graphics.setColor(STONE_SIDE);
        graphics.fillPolygon(side);
        graphics.setColor(STONE_TOP);
        graphics.fillPolygon(top);
        graphics.setColor(OUTLINE);
        graphics.setStroke(new BasicStroke(1f));
        graphics.drawPolygon(top);
        graphics.drawPolygon(front);
        graphics.drawPolygon(side);
    }
}
