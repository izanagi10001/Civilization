package view.multiplayer;

import client.controller.MatchUiActions;
import client.match.MatchViewState;
import client.match.RemoteBuildingState;
import client.match.RemoteHexState;
import client.match.RemoteUnitState;
import client.network.SendReceipt;

import javax.swing.JComponent;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.HashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.BiConsumer;

public final class RemoteMapCanvas extends JComponent {
    private static final int HEX_WIDTH = 54;
    private static final int HEX_HEIGHT = 48;
    private static final int ROW_STEP = 36;
    private final MatchUiActions actions;
    private final BiConsumer<String, Boolean> messageSink;
    private MatchViewState state;
    private String selectedUnitId;

    public RemoteMapCanvas(MatchUiActions actions, BiConsumer<String, Boolean> messageSink) {
        this.actions = Objects.requireNonNull(actions, "actions");
        this.messageSink = Objects.requireNonNull(messageSink, "messageSink");
        setOpaque(true);
        setBackground(new Color(8, 14, 23));
        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent event) {
                handleClick(event.getX(), event.getY());
            }
        });
    }

    public void render(MatchViewState next) {
        state = Objects.requireNonNull(next, "next");
        if (selectedUnitId != null && state.units().stream().noneMatch(unit ->
                unit.id().equals(selectedUnitId) && unit.ownedBy(state.localPlayerId()))) {
            selectedUnitId = null;
        }
        setPreferredSize(new Dimension(
                40 + state.mapWidth() * HEX_WIDTH + HEX_WIDTH / 2,
                40 + state.mapHeight() * ROW_STEP + HEX_HEIGHT));
        revalidate();
        repaint();
    }

    public String selectedUnitId() {
        return selectedUnitId;
    }

    Color territoryBorderColor(String ownerId) {
        if (state == null || ownerId == null || ownerId.isBlank()) return new Color(74, 88, 102);
        if (ownerId.equals(state.localPlayerId())) return MultiplayerTheme.GOLD;
        String relation = state.players().stream().filter(player -> player.id().equals(ownerId))
                .map(client.match.RemotePlayerState::relation).findFirst().orElse("NEUTRAL");
        return switch (relation) {
            case "ENEMY" -> MultiplayerTheme.DANGER;
            case "ALLIED" -> MultiplayerTheme.SUCCESS;
            default -> MultiplayerTheme.MUTED;
        };
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        if (state == null) return;
        Graphics2D g2 = (Graphics2D) graphics.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        Map<String, RemoteBuildingState> buildings = indexBuildings();
        Map<String, List<RemoteUnitState>> units = indexUnits();
        for (RemoteHexState hex : state.hexes()) {
            Polygon polygon = polygon(hex.row(), hex.column());
            g2.setColor(terrainColor(hex.terrain(), hex.currentlyVisible()));
            g2.fillPolygon(polygon);
            boolean claimed = !hex.territoryOwnerId().isBlank();
            boolean ownTerritory = hex.territoryOwnerId().equals(state.localPlayerId());
            g2.setStroke(new BasicStroke(ownTerritory ? 3f : claimed ? 2.25f : 1f));
            g2.setColor(territoryBorderColor(hex.territoryOwnerId()));
            g2.drawPolygon(polygon);
            drawHexContent(g2, hex, buildings.get(key(hex.row(), hex.column())),
                    units.get(key(hex.row(), hex.column())));
        }
        g2.dispose();
    }

    private void drawHexContent(
            Graphics2D g2,
            RemoteHexState hex,
            RemoteBuildingState building,
            List<RemoteUnitState> units
    ) {
        int centerX = centerX(hex.row(), hex.column());
        int centerY = centerY(hex.row());
        g2.setFont(new Font("SansSerif", Font.BOLD, 9));
        if (!hex.resource().isBlank()) {
            g2.setColor(new Color(255, 244, 192));
            g2.drawString(hex.resource().substring(0, Math.min(2, hex.resource().length())),
                    centerX - 20, centerY - 10);
        }
        if (building != null) {
            g2.setColor(new Color(236, 215, 160));
            g2.fillRoundRect(centerX - 13, centerY - 8, 26, 18, 5, 5);
            g2.setColor(new Color(39, 42, 48));
            g2.drawString(shortName(building.type()), centerX - 9, centerY + 5);
        }
        if (units != null && !units.isEmpty()) {
            RemoteUnitState unit = units.stream().filter(candidate -> candidate.id().equals(selectedUnitId))
                    .findFirst().orElseGet(() -> units.stream().filter(candidate ->
                            candidate.ownedBy(state.localPlayerId())).findFirst().orElse(units.get(0)));
            boolean own = unit.ownedBy(state.localPlayerId());
            boolean selected = unit.id().equals(selectedUnitId);
            g2.setColor(selected ? Color.WHITE : own ? new Color(75, 165, 239) : new Color(221, 81, 76));
            g2.fillOval(centerX - 10, centerY - 20, 20, 20);
            g2.setColor(new Color(10, 19, 30));
            g2.drawString(shortName(unit.type()), centerX - 7, centerY - 6);
            if (units.size() > 1) {
                g2.setColor(Color.WHITE);
                g2.drawString(String.valueOf(units.size()), centerX + 9, centerY - 18);
            }
        }
        if (!hex.currentlyVisible()) {
            g2.setColor(new Color(2, 5, 9, 115));
            g2.fillPolygon(polygon(hex.row(), hex.column()));
        }
    }

    private void handleClick(int x, int y) {
        if (state == null) return;
        RemoteHexState selectedHex = state.hexes().stream()
                .filter(hex -> polygon(hex.row(), hex.column()).contains(x, y))
                .findFirst().orElse(null);
        if (selectedHex == null) return;
        List<RemoteUnitState> ownUnits = state.units().stream()
                .filter(unit -> unit.row() == selectedHex.row() && unit.column() == selectedHex.column())
                .filter(unit -> unit.ownedBy(state.localPlayerId()))
                .toList();
        if (!ownUnits.isEmpty()) {
            int currentIndex = java.util.stream.IntStream.range(0, ownUnits.size())
                    .filter(index -> ownUnits.get(index).id().equals(selectedUnitId))
                    .findFirst().orElse(-1);
            RemoteUnitState ownUnit = ownUnits.get((currentIndex + 1) % ownUnits.size());
            selectedUnitId = ownUnit.id();
            messageSink.accept(ownUnit.type() + " selected — AP " + ownUnit.actionPoints(), false);
            repaint();
            return;
        }
        if (selectedUnitId == null) {
            messageSink.accept("Select one of your units first.", true);
            return;
        }
        if (!state.localTurn()) {
            messageSink.accept("Wait for your turn before moving a unit.", true);
            return;
        }
        boolean enemyTarget = state.units().stream().anyMatch(unit -> unit.row() == selectedHex.row()
                && unit.column() == selectedHex.column() && !unit.ownedBy(state.localPlayerId()))
                || state.buildings().stream().anyMatch(building -> building.row() == selectedHex.row()
                && building.column() == selectedHex.column()
                && !building.ownerId().equals(state.localPlayerId()));
        SendReceipt receipt = enemyTarget
                ? actions.attackHex(selectedUnitId, selectedHex.row(), selectedHex.column())
                : actions.moveUnit(selectedUnitId, selectedHex.row(), selectedHex.column());
        if (!receipt.accepted()) messageSink.accept(receipt.detail(), true);
    }

    private Map<String, RemoteBuildingState> indexBuildings() {
        Map<String, RemoteBuildingState> result = new HashMap<>();
        state.buildings().forEach(building -> result.put(key(building.row(), building.column()), building));
        return result;
    }

    private Map<String, List<RemoteUnitState>> indexUnits() {
        Map<String, List<RemoteUnitState>> result = new HashMap<>();
        state.units().forEach(unit -> result.computeIfAbsent(
                key(unit.row(), unit.column()), ignored -> new ArrayList<>()).add(unit));
        return result;
    }

    private static Polygon polygon(int row, int column) {
        int x = centerX(row, column);
        int y = centerY(row);
        return new Polygon(
                new int[]{x - 27, x - 14, x + 14, x + 27, x + 14, x - 14},
                new int[]{y, y - 24, y - 24, y, y + 24, y + 24}, 6);
    }

    private static int centerX(int row, int column) {
        return 30 + column * HEX_WIDTH + (row % 2 == 0 ? 0 : HEX_WIDTH / 2);
    }

    private static int centerY(int row) {
        return 30 + row * ROW_STEP;
    }

    private static Color terrainColor(String terrain, boolean visible) {
        Color color = switch (terrain) {
            case "SEA" -> new Color(42, 105, 151);
            case "COAST" -> new Color(59, 149, 177);
            case "FOREST" -> new Color(45, 101, 57);
            case "MOUNTAIN" -> new Color(117, 107, 96);
            case "MOUNTAIN_RANGE" -> new Color(78, 77, 82);
            case "VOLCANO" -> new Color(111, 62, 53);
            case "GRASSLAND" -> new Color(87, 145, 73);
            default -> new Color(142, 137, 76);
        };
        return visible ? color : new Color(color.getRed() / 2, color.getGreen() / 2, color.getBlue() / 2);
    }

    private static String shortName(String type) {
        return type.substring(0, Math.min(2, type.length())).toUpperCase(java.util.Locale.ROOT);
    }

    private static String key(int row, int column) {
        return row + ":" + column;
    }
}
