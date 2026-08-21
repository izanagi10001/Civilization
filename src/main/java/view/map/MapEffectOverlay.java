package view.map;

import model.map.Hex;
import view.math.HexGeometry;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Composite;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Stroke;
import java.util.ArrayList;
import java.util.List;

final class MapEffectOverlay {
    private final List<MapEffect> effects = new ArrayList<>();

    void add(Hex hex, MapEffectType type, String label) {
        if (hex == null || type == null || label == null || label.isBlank()) return;
        effects.add(new MapEffect(hex.getRow(), hex.getCol(), type, label,
                System.currentTimeMillis(), duration(type)));
    }

    void paint(Graphics2D graphics, HexGeometry geometry) {
        long now = System.currentTimeMillis();
        effects.removeIf(effect -> now - effect.startedAt() >= effect.durationMillis());
        for (MapEffect effect : List.copyOf(effects)) paintEffect(graphics, geometry, effect, now);
    }

    private void paintEffect(Graphics2D graphics, HexGeometry geometry, MapEffect effect, long now) {
        double progress = Math.min(1.0, (double) (now - effect.startedAt()) / effect.durationMillis());
        float opacity = (float) Math.max(0.0, 1.0 - progress);
        int centerX = (int) geometry.getPixelX(effect.column(), effect.row());
        int centerY = (int) geometry.getPixelY(effect.column(), effect.row());
        Color color = color(effect.type());
        Composite previousComposite = graphics.getComposite();
        Stroke previousStroke = graphics.getStroke();
        Font previousFont = graphics.getFont();
        graphics.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, opacity));
        graphics.setColor(color);
        graphics.setStroke(new BasicStroke(2.5f));

        int radius = 20 + (int) Math.round(progress * 45);
        if (effect.type() == MapEffectType.COMBAT) {
            graphics.drawOval(centerX - radius, centerY - radius, radius * 2, radius * 2);
            int slash = 20 + (int) (progress * 12);
            graphics.setStroke(new BasicStroke(5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            graphics.drawLine(centerX - slash, centerY - slash, centerX + slash, centerY + slash);
            graphics.drawLine(centerX + slash, centerY - slash, centerX - slash, centerY + slash);
        } else if (effect.type() == MapEffectType.TERRITORY_EXPANSION) {
            graphics.setStroke(new BasicStroke(4f));
            graphics.drawOval(centerX - radius, centerY - radius, radius * 2, radius * 2);
            int innerRadius = Math.max(8, radius - 14);
            graphics.drawOval(centerX - innerRadius, centerY - innerRadius,
                    innerRadius * 2, innerRadius * 2);
        } else {
            graphics.drawOval(centerX - radius, centerY - radius, radius * 2, radius * 2);
            int particleCount = effect.type() == MapEffectType.RESOURCE_GAIN ? 7 : 5;
            for (int index = 0; index < particleCount; index++) {
                double angle = index * Math.PI * 2.0 / particleCount;
                int particleX = centerX + (int) (Math.cos(angle) * radius * 0.7);
                int particleY = centerY + (int) (Math.sin(angle) * radius * 0.7) - (int) (progress * 18);
                graphics.fillOval(particleX - 3, particleY - 3, 6, 6);
            }
        }

        graphics.setFont(new Font("SansSerif", Font.BOLD, 13));
        int labelY = centerY - 34 - (int) Math.round(progress * 28);
        int labelWidth = graphics.getFontMetrics().stringWidth(effect.label());
        graphics.setColor(new Color(20, 25, 35));
        graphics.fillRoundRect(centerX - labelWidth / 2 - 7, labelY - 15,
                labelWidth + 14, 21, 10, 10);
        graphics.setColor(color.brighter());
        graphics.drawString(effect.label(), centerX - labelWidth / 2, labelY);

        graphics.setComposite(previousComposite);
        graphics.setStroke(previousStroke);
        graphics.setFont(previousFont);
    }

    private long duration(MapEffectType type) {
        return switch (type) {
            case COMBAT -> 1_200L;
            case TERRITORY_EXPANSION -> 1_800L;
            case DEMOLITION -> 1_200L;
            case CONSTRUCTION, PRODUCTION, RESOURCE_GAIN -> 1_500L;
        };
    }

    private Color color(MapEffectType type) {
        return switch (type) {
            case CONSTRUCTION -> new Color(255, 190, 65);
            case TERRITORY_EXPANSION -> new Color(30, 225, 255);
            case COMBAT -> new Color(255, 75, 60);
            case PRODUCTION -> new Color(190, 125, 255);
            case RESOURCE_GAIN -> new Color(80, 225, 105);
            case DEMOLITION -> new Color(170, 175, 185);
        };
    }

    private record MapEffect(int row, int column, MapEffectType type, String label,
                             long startedAt, long durationMillis) {
    }
}
