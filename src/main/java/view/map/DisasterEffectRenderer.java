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
                int pathIndex = event.pathPositions().indexOf(position);
                switch (event.type()) {
                    case FLOOD -> paintFlood(drawing, polygon, centerX, centerY, frame, phase);
                    case EARTHQUAKE -> paintEarthquake(drawing, polygon, centerX, centerY, frame, phase,
                            position.equals(event.center()));
                    case BEAR_ATTACK -> paintBearWarning(drawing, polygon, centerX, centerY, frame,
                            position.equals(event.center()));
                    case TSUNAMI -> paintTsunami(drawing, polygon, centerX, centerY, frame, phase);
                    case VOLCANIC_ERUPTION -> paintVolcano(drawing, polygon, centerX, centerY,
                            frame, phase, position.equals(event.center()), pathIndex);
                    case TORNADO -> paintTornado(drawing, polygon, centerX, centerY,
                            frame, phase, pathIndex, event.pathPositions().size());
                    case AVALANCHE -> paintAvalanche(drawing, polygon, centerX, centerY,
                            frame, phase, pathIndex);
                    case SEA_STORM -> paintSeaStorm(drawing, polygon, centerX, centerY, frame, phase);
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

    private void paintTsunami(Graphics2D graphics, Polygon polygon, int centerX, int centerY,
                              long frame, int phase) {
        Shape oldClip = graphics.getClip();
        graphics.clip(polygon);
        graphics.setColor(new Color(15, 95, 185, 115));
        graphics.fillPolygon(polygon);
        graphics.setStroke(new BasicStroke(5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        for (int wave = 0; wave < 3; wave++) {
            int x = centerX - 62 + Math.floorMod((int) frame * 8 + phase + wave * 38, 135);
            graphics.setColor(new Color(215, 250, 255, 230 - wave * 35));
            graphics.drawArc(x - 25, centerY - 33 + wave * 17, 52, 46, 20, 150);
        }
        graphics.setClip(oldClip);
    }

    private void paintVolcano(Graphics2D graphics, Polygon polygon, int centerX, int centerY,
                              long frame, int phase, boolean center, int pathIndex) {
        if (center) {
            graphics.setColor(new Color(44, 38, 42, 150));
            for (int particle = 0; particle < 8; particle++) {
                int x = centerX - 26 + Math.floorMod(phase + particle * 17, 53);
                int rise = Math.floorMod((int) frame * 5 + particle * 13, 75);
                graphics.fillOval(x, centerY + 15 - rise, 10 + particle % 3 * 3, 10 + particle % 3 * 3);
                graphics.setColor(new Color(255, 105 + particle * 8, 35, 220));
                graphics.fillOval(x + 3, centerY + 9 - rise, 5, 5);
                graphics.setColor(new Color(44, 38, 42, 150));
            }
        }
        if (pathIndex >= 0) {
            int cycle = Math.floorMod((int) frame, 42);
            if (cycle >= pathIndex * 7) {
                graphics.setColor(new Color(230, 48, 18, 135));
                graphics.fillPolygon(polygon);
                graphics.setColor(new Color(255, 190, 42, 240));
                graphics.setStroke(new BasicStroke(5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                graphics.drawLine(centerX - 34, centerY - 18, centerX + 33, centerY + 21);
            }
        } else if (!center) {
            graphics.setColor(new Color(85, 63, 58, 75));
            graphics.fillPolygon(polygon);
        }
    }

    private void paintTornado(Graphics2D graphics, Polygon polygon, int centerX, int centerY,
                              long frame, int phase, int pathIndex, int pathSize) {
        if (pathIndex < 0) return;
        int activeIndex = pathSize == 0 ? 0 : Math.floorMod((int) frame / 5, pathSize);
        graphics.setColor(new Color(130, 120, 105, pathIndex == activeIndex ? 105 : 35));
        graphics.fillPolygon(polygon);
        if (pathIndex != activeIndex) return;
        graphics.setStroke(new BasicStroke(4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        for (int ring = 0; ring < 5; ring++) {
            int width = 18 + ring * 9;
            int y = centerY + 24 - ring * 13;
            graphics.setColor(new Color(225, 225, 215, 220 - ring * 22));
            graphics.drawArc(centerX - width / 2 + Math.floorMod((int) frame + phase, 7) - 3,
                    y, width, 12, (int) frame * 18 + ring * 35, 250);
        }
        graphics.setColor(new Color(105, 80, 50, 200));
        for (int particle = 0; particle < 6; particle++) {
            double angle = Math.toRadians(frame * 24 + phase + particle * 60);
            int radius = 16 + particle * 4;
            graphics.fillOval((int) (centerX + Math.cos(angle) * radius),
                    (int) (centerY + Math.sin(angle) * radius * .55), 5, 4);
        }
    }

    private void paintAvalanche(Graphics2D graphics, Polygon polygon, int centerX, int centerY,
                                long frame, int phase, int pathIndex) {
        if (pathIndex < 0) return;
        int cycle = Math.floorMod((int) frame, 36);
        if (cycle < pathIndex * 6) return;
        graphics.setColor(new Color(230, 242, 250, 155));
        graphics.fillPolygon(polygon);
        for (int particle = 0; particle < 9; particle++) {
            int x = centerX - 38 + Math.floorMod(phase + particle * 19 + (int) frame * 3, 78);
            int y = centerY - 35 + Math.floorMod(particle * 13 + (int) frame * 4, 70);
            graphics.setColor(particle % 3 == 0 ? new Color(105, 112, 120, 230)
                    : new Color(250, 253, 255, 235));
            graphics.fillOval(x, y, 5 + particle % 3 * 2, 5 + particle % 3 * 2);
        }
    }

    private void paintSeaStorm(Graphics2D graphics, Polygon polygon, int centerX, int centerY,
                               long frame, int phase) {
        Shape oldClip = graphics.getClip();
        graphics.clip(polygon);
        graphics.setColor(new Color(26, 38, 70, 105));
        graphics.fillPolygon(polygon);
        graphics.setStroke(new BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        for (int wave = 0; wave < 3; wave++) {
            int y = centerY - 25 + wave * 23 + Math.floorMod((int) frame + phase, 6);
            graphics.setColor(new Color(175, 225, 250, 205));
            graphics.drawArc(centerX - 48, y, 55, 17, 5, 165);
            graphics.drawArc(centerX + 1, y - 4, 50, 18, 10, 160);
        }
        graphics.setColor(new Color(205, 225, 245, 185));
        for (int rain = 0; rain < 8; rain++) {
            int x = centerX - 45 + Math.floorMod(phase + rain * 17, 92);
            int y = centerY - 47 + Math.floorMod((int) frame * 7 + rain * 19, 92);
            graphics.drawLine(x, y, x - 7, y + 15);
        }
        graphics.setClip(oldClip);
        graphics.setColor(new Color(65, 65, 82, 205));
        int cloudShift = Math.floorMod((int) frame + phase, 12) - 6;
        graphics.fillOval(centerX - 35 + cloudShift, centerY - 50, 38, 20);
        graphics.fillOval(centerX - 7 - cloudShift, centerY - 55, 43, 24);
    }
}
