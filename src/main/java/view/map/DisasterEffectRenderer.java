package view.map;

import model.climate.DisasterEvent;
import model.climate.MapPosition;
import model.map.GameMap;
import model.map.Hex;
import view.math.HexGeometry;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;

final class DisasterEffectRenderer {
    void paint(Graphics2D graphics, DisasterEvent event, GameMap map,
               Polygon[][] polygons, HexGeometry geometry, long elapsedMillis) {
        if (event == null || !event.visibleToPlayer()) return;
        Graphics2D drawing = (Graphics2D) graphics.create();
        try {
            drawing.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            long frame = Math.max(0L, elapsedMillis / 80L);
            for (MapPosition position : event.affectedPositions()) {
                Hex hex = map.getHex(position.row(), position.column());
                if (hex == null || !hex.isDiscovered()) continue;
                Polygon polygon = polygons[position.row()][position.column()];
                int centerX = (int) geometry.getPixelX(position.column(), position.row());
                int centerY = (int) geometry.getPixelY(position.column(), position.row());
                int phase = Math.floorMod(position.row() * 17 + position.column() * 11, 29);
                switch (event.type()) {
                    case FLOOD -> paintFlood(drawing, polygon, centerX, centerY, frame, phase);
                    case EARTHQUAKE -> paintEarthquake(drawing, polygon, centerX, centerY, frame, phase,
                            position.equals(event.center()));
                    case BEAR_ATTACK -> paintBearWarning(drawing, polygon, centerX, centerY, frame,
                            position.equals(event.center()));
                }
            }
        } finally {
            drawing.dispose();
        }
    }

    private void paintFlood(Graphics2D graphics, Polygon polygon, int centerX, int centerY,
                            long frame, int phase) {
        int pulse = (int) Math.abs(Math.floorMod(frame + phase, 16) - 8);
        graphics.setComposite(AlphaComposite.SrcOver.derive((95 + pulse * 5) / 255f));
        graphics.setColor(new Color(20, 125, 220));
        graphics.fillPolygon(polygon);

        Shape oldClip = graphics.getClip();
        graphics.clip(polygon);
        graphics.setComposite(AlphaComposite.SrcOver);
        graphics.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        for (int wave = 0; wave < 4; wave++) {
            int travel = Math.floorMod((int) frame * 4 + phase + wave * 28, 112);
            int y = centerY - 56 + travel;
            graphics.setColor(wave % 2 == 0
                    ? new Color(205, 245, 255, 220) : new Color(85, 195, 245, 210));
            Path2D.Double water = new Path2D.Double();
            water.moveTo(centerX - 55, y);
            water.curveTo(centerX - 33, y - 8, centerX - 18, y + 8, centerX, y);
            water.curveTo(centerX + 18, y - 8, centerX + 34, y + 8, centerX + 55, y);
            graphics.draw(water);
        }
        graphics.setClip(oldClip);
    }

    private void paintEarthquake(Graphics2D graphics, Polygon polygon, int centerX, int centerY,
                                 long frame, int phase, boolean epicenter) {
        int jitter = Math.floorMod((int) frame + phase, 5) - 2;
        graphics.setColor(new Color(120, 76, 40, 42));
        graphics.fillPolygon(polygon);
        graphics.setColor(new Color(55, 30, 20, 235));
        graphics.setStroke(new BasicStroke(3.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        drawCrack(graphics, centerX + jitter, centerY, -30, -26, 23, 31);
        drawCrack(graphics, centerX - jitter, centerY + 3, 30, -21, -22, 27);

        graphics.setStroke(new BasicStroke(1.8f));
        graphics.setColor(new Color(235, 205, 155, 150));
        for (int dust = 0; dust < 5; dust++) {
            int angleSeed = phase + dust * 71;
            int radius = 14 + Math.floorMod((int) frame * 2 + dust * 9, 36);
            double angle = Math.toRadians(angleSeed);
            double x = centerX + Math.cos(angle) * radius;
            double y = centerY + Math.sin(angle) * radius * 0.55;
            int size = 3 + dust % 3;
            graphics.fill(new Ellipse2D.Double(x - size / 2.0, y - size / 2.0, size, size));
        }
        if (epicenter) {
            int radius = 17 + Math.floorMod((int) frame * 3, 26);
            graphics.setColor(new Color(255, 206, 120, 175 - radius * 2));
            graphics.drawOval(centerX - radius, centerY - radius / 2, radius * 2, radius);
        }
    }

    private void drawCrack(Graphics2D graphics, int centerX, int centerY,
                           int firstX, int firstY, int lastX, int lastY) {
        Path2D.Double crack = new Path2D.Double();
        crack.moveTo(centerX + firstX, centerY + firstY);
        crack.lineTo(centerX + firstX / 2, centerY + firstY / 3);
        crack.lineTo(centerX - 4, centerY + 2);
        crack.lineTo(centerX + lastX / 2, centerY + lastY / 3);
        crack.lineTo(centerX + lastX, centerY + lastY);
        graphics.draw(crack);
    }

    private void paintBearWarning(Graphics2D graphics, Polygon polygon, int centerX, int centerY,
                                  long frame, boolean den) {
        int pulse = (int) Math.abs(Math.floorMod(frame, 12) - 6);
        graphics.setColor(new Color(230, 70, 35, 55 + pulse * 18));
        graphics.fillPolygon(polygon);
        if (!den) return;

        graphics.setColor(new Color(255, 224, 165, 235));
        graphics.setStroke(new BasicStroke(4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        for (int slash = -1; slash <= 1; slash++) {
            int offset = slash * 9;
            graphics.drawLine(centerX - 22 + offset, centerY - 25,
                    centerX + 10 + offset, centerY + 18);
        }
        graphics.setColor(new Color(45, 24, 18, 210));
        graphics.fillRoundRect(centerX - 43, centerY + 25, 86, 18, 8, 8);
        graphics.setColor(new Color(255, 232, 180));
        graphics.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 10));
        graphics.drawString("2-TURN WARNING", centerX - 39, centerY + 38);
    }
}
