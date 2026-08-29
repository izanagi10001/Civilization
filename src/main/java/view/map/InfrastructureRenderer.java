package view.map;

import model.map.GameMap;
import model.map.Hex;
import model.map.HexEdge;
import model.map.Wall;
import view.math.HexGeometry;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Line2D;

final class InfrastructureRenderer {
    void paint(Graphics2D graphics, GameMap map, HexGeometry geometry) {
        Graphics2D drawing = (Graphics2D) graphics.create();
        try {
            drawing.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            for (HexEdge edge : map.getEdges()) {
                if (!edge.getFirstHex().isDiscovered() || !edge.getSecondHex().isDiscovered()) continue;
                Point first = center(edge.getFirstHex(), geometry);
                Point second = center(edge.getSecondHex(), geometry);
                if (edge.hasRiver()) paintRiver(drawing, first, second);
                if (edge.hasRoadConnection()) paintRoad(drawing, first, second, edge.hasRiver());
                edge.getWall().filter(Wall::isActive)
                        .ifPresent(wall -> paintWall(drawing, first, second, wall, geometry));
            }
        } finally {
            drawing.dispose();
        }
    }

    private void paintRiver(Graphics2D graphics, Point first, Point second) {
        Segment crossing = boundary(first, second, 82);
        graphics.setColor(new Color(18, 80, 145, 225));
        graphics.setStroke(new BasicStroke(10f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        graphics.draw(crossing.line());
        graphics.setColor(new Color(55, 175, 235, 235));
        graphics.setStroke(new BasicStroke(6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        graphics.draw(crossing.line());
        graphics.setColor(new Color(185, 235, 255, 185));
        graphics.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND,
                10f, new float[]{7f, 8f}, 0f));
        graphics.draw(crossing.line());
    }

    private void paintRoad(Graphics2D graphics, Point first, Point second, boolean bridge) {
        Line2D.Double route = new Line2D.Double(first.x(), first.y(), second.x(), second.y());
        graphics.setColor(new Color(53, 38, 25, 220));
        graphics.setStroke(new BasicStroke(11f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        graphics.draw(route);
        graphics.setColor(new Color(155, 108, 57, 245));
        graphics.setStroke(new BasicStroke(7f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        graphics.draw(route);
        graphics.setColor(new Color(225, 183, 105, 210));
        graphics.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND,
                10f, new float[]{4f, 8f}, 1f));
        graphics.draw(route);
        double dx = second.x() - first.x();
        double dy = second.y() - first.y();
        double magnitude = Math.max(1.0, Math.hypot(dx, dy));
        double px = -dy / magnitude;
        double py = dx / magnitude;
        for (int index = 1; index < 8; index++) {
            double ratio = index / 8.0;
            int x = (int) Math.round(first.x() + dx * ratio + px * (index % 2 == 0 ? 3 : -3));
            int y = (int) Math.round(first.y() + dy * ratio + py * (index % 2 == 0 ? 3 : -3));
            graphics.setColor(index % 3 == 0 ? new Color(105, 80, 55) : new Color(205, 165, 105));
            graphics.fillOval(x - 2, y - 2, 4, 4);
        }
        if (bridge) paintBridgeDeck(graphics, first, second);
    }

    private void paintBridgeDeck(Graphics2D graphics, Point first, Point second) {
        double dx = second.x() - first.x();
        double dy = second.y() - first.y();
        double magnitude = Math.max(1.0, Math.hypot(dx, dy));
        double ux = dx / magnitude;
        double uy = dy / magnitude;
        double px = -uy;
        double py = ux;
        int centerX = (first.x() + second.x()) / 2;
        int centerY = (first.y() + second.y()) / 2;
        graphics.setColor(new Color(75, 48, 27));
        graphics.setStroke(new BasicStroke(3f, BasicStroke.CAP_SQUARE, BasicStroke.JOIN_MITER));
        for (int offset = -12; offset <= 12; offset += 6) {
            double plankX = centerX + ux * offset;
            double plankY = centerY + uy * offset;
            graphics.drawLine((int) Math.round(plankX - px * 7), (int) Math.round(plankY - py * 7),
                    (int) Math.round(plankX + px * 7), (int) Math.round(plankY + py * 7));
        }
    }

    private void paintWall(Graphics2D graphics, Point first, Point second, Wall wall, HexGeometry geometry) {
        Segment segment = boundary(first, second, 54);
        graphics.setColor(new Color(45, 42, 40, 230));
        graphics.setStroke(new BasicStroke(13f, BasicStroke.CAP_SQUARE, BasicStroke.JOIN_MITER));
        graphics.draw(segment.line());
        graphics.setColor(new Color(142, 143, 145, 255));
        graphics.setStroke(new BasicStroke(9f, BasicStroke.CAP_SQUARE, BasicStroke.JOIN_MITER));
        graphics.draw(segment.line());
        graphics.setColor(new Color(218, 214, 196, 255));
        graphics.setStroke(new BasicStroke(3f, BasicStroke.CAP_SQUARE, BasicStroke.JOIN_MITER));
        graphics.draw(segment.line());
        for (int index = 0; index <= 6; index++) {
            double ratio = index / 6.0;
            int x = (int) Math.round(segment.x1() + (segment.x2() - segment.x1()) * ratio);
            int y = (int) Math.round(segment.y1() + (segment.y2() - segment.y1()) * ratio);
            graphics.setColor(index == 0 || index == 6
                    ? new Color(105, 107, 110) : new Color(175, 175, 170));
            int size = index == 0 || index == 6 ? 12 : 8;
            graphics.fillRoundRect(x - size / 2, y - size / 2, size, size, 2, 2);
            graphics.setColor(new Color(230, 225, 205));
            graphics.drawLine(x - size / 2 + 1, y - size / 2 + 1, x + size / 2 - 1, y - size / 2 + 1);
        }
        Hex protectedHex = wall.getProtectedHex();
        if (protectedHex != null) {
            Point protectedCenter = center(protectedHex, geometry);
            int middleX = (segment.x1() + segment.x2()) / 2;
            int middleY = (segment.y1() + segment.y2()) / 2;
            double dx = protectedCenter.x() - middleX;
            double dy = protectedCenter.y() - middleY;
            double magnitude = Math.max(1.0, Math.hypot(dx, dy));
            int markerX = middleX + (int) Math.round(dx / magnitude * 12);
            int markerY = middleY + (int) Math.round(dy / magnitude * 12);
            graphics.setColor(new Color(245, 196, 74));
            graphics.fillOval(markerX - 3, markerY - 3, 6, 6);
        }
    }

    private Segment boundary(Point first, Point second, int length) {
        double deltaX = second.x() - first.x();
        double deltaY = second.y() - first.y();
        double magnitude = Math.max(1.0, Math.hypot(deltaX, deltaY));
        double perpendicularX = -deltaY / magnitude * length / 2.0;
        double perpendicularY = deltaX / magnitude * length / 2.0;
        int middleX = (first.x() + second.x()) / 2;
        int middleY = (first.y() + second.y()) / 2;
        return new Segment((int) Math.round(middleX - perpendicularX),
                (int) Math.round(middleY - perpendicularY),
                (int) Math.round(middleX + perpendicularX),
                (int) Math.round(middleY + perpendicularY));
    }

    private Point center(Hex hex, HexGeometry geometry) {
        return new Point((int) geometry.getPixelX(hex.getCol(), hex.getRow()),
                (int) geometry.getPixelY(hex.getCol(), hex.getRow()));
    }

    private record Point(int x, int y) {
    }

    private record Segment(int x1, int y1, int x2, int y2) {
        Line2D.Double line() {
            return new Line2D.Double(x1, y1, x2, y2);
        }
    }
}
