package view.ui;

import controller.production.ProductionAvailability;
import controller.production.ProductionController;
import controller.production.NavalProductionController;
import controller.session.LocalGameSession;
import model.buildings.Dock;
import model.buildings.TownHallLevel;
import model.game.GameState;
import model.production.ProductionCommand;
import model.production.ProductionCommandType;
import model.resources.ResourceType;
import model.technology.TechnologyType;
import model.units.UnitType;
import model.units.UnitProductionSite;
import model.production.DockProductionOrder;
import view.assets.AssetManager;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.Comparator;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

public final class SlidingMenuPanel extends JPanel {
    private boolean opened;
    private final int openX;
    private final int closedX;
    private Timer slideTimer;
    private final JLabel arrowLabel;
    private final JPanel listPanel;
    private final GameState state;
    private final ProductionController productionController;
    private final NavalProductionController navalProductionController;
    private final Runnable onChange;

    public SlidingMenuPanel(LocalGameSession session, int screenWidth, int screenHeight,
                            int menuWidth, Runnable onChange) {
        Objects.requireNonNull(session, "session");
        state = session.state();
        productionController = session.production();
        navalProductionController = session.navalProduction();
        this.onChange = onChange;
        openX = screenWidth - menuWidth;
        closedX = screenWidth - 35;
        setLayout(new BorderLayout());
        setOpaque(false);
        setBounds(closedX, HUDPanel.HEIGHT + 5, menuWidth, Math.max(180, screenHeight - HUDPanel.HEIGHT - 25));

        JPanel toggle = new JPanel(new GridBagLayout());
        toggle.setPreferredSize(new Dimension(35, 10));
        toggle.setOpaque(false);
        toggle.setCursor(new Cursor(Cursor.HAND_CURSOR));
        arrowLabel = new JLabel(" < ");
        arrowLabel.setForeground(new Color(245, 220, 130));
        arrowLabel.setFont(new Font("Monospaced", Font.BOLD, 22));
        toggle.add(arrowLabel);
        toggle.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent event) {
                toggleMenu(!opened);
            }
        });

        BufferedImage panelBackground = AssetManager.getAsset("PANEL_BG");
        JPanel content = new JPanel(new BorderLayout()) {
            @Override
            protected void paintComponent(Graphics graphics) {
                if (panelBackground != null) {
                    graphics.drawImage(panelBackground, 0, 0, getWidth(), getHeight(), null);
                }
            }
        };
        content.setOpaque(false);
        content.setBorder(BorderFactory.createEmptyBorder(20, 15, 20, 15));
        JLabel title = new JLabel("Empire Production", SwingConstants.CENTER);
        title.setForeground(Color.WHITE);
        title.setFont(new Font("Serif", Font.BOLD, 24));
        content.add(title, BorderLayout.NORTH);

        listPanel = new JPanel();
        listPanel.setLayout(new BoxLayout(listPanel, BoxLayout.Y_AXIS));
        listPanel.setBorder(BorderFactory.createEmptyBorder(0, 8, 0, 8));
        listPanel.setOpaque(false);
        JScrollPane scrollPane = new JScrollPane(listPanel);
        scrollPane.setOpaque(false);
        scrollPane.getViewport().setOpaque(false);
        scrollPane.setBorder(null);
        scrollPane.getVerticalScrollBar().setUnitIncrement(24);
        scrollPane.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        content.add(scrollPane, BorderLayout.CENTER);
        add(toggle, BorderLayout.WEST);
        add(content, BorderLayout.CENTER);
        refreshProductionList();
    }

    public void refreshProductionList() {
        listPanel.removeAll();
        listPanel.add(Box.createVerticalStrut(15));
        var commands = state.getPlayerTownHall().getProductionQueue().getActiveCommands();
        if (commands.isEmpty()) {
            listPanel.add(createDetailRow("Production and research use two independent lanes.",
                    new Color(190, 215, 225)));
        } else {
            commands.forEach(this::addCurrentCommand);
        }
        addProductionOptions();
        listPanel.revalidate();
        listPanel.repaint();
    }

    private void addCurrentCommand(ProductionCommand command) {
        Color color = switch (command.getType()) {
            case UNIT -> new Color(240, 200, 100);
            case TECHNOLOGY -> new Color(150, 200, 240);
            case TOWN_HALL_UPGRADE -> new Color(180, 230, 170);
        };
        listPanel.add(createInfoRow(commandHeading(command.getType()), color));
        listPanel.add(createInfoRow(command.getName(), Color.WHITE));
        listPanel.add(createInfoRow(
                command.getTurnsRemaining() + " Turns remaining", Color.LIGHT_GRAY));
        JProgressBar progress = new JProgressBar(0, command.getTotalTurns());
        progress.setValue(command.getTotalTurns() - command.getTurnsRemaining());
        progress.setStringPainted(true);
        progress.setString(progress.getValue() + " / " + command.getTotalTurns() + " Turns completed");
        progress.setMaximumSize(new Dimension(250, 24));
        listPanel.add(progress);
        String instruction = !state.getPlayerTownHall().isOperationalAt(state.getCurrentTurn())
                ? "Paused: Town Hall is inactive or temporarily disabled."
                : command.getTurnsRemaining() == 0
                ? "Ready, but waiting for unit capacity or a free land hex near Town Hall."
                : command.getType() == ProductionCommandType.TECHNOLOGY
                ? "Press END TURN to advance research alongside town production."
                : "Press END TURN to advance production alongside technology research.";
        listPanel.add(createDetailRow(instruction, new Color(235, 205, 130)));
        listPanel.add(Box.createVerticalStrut(15));
        listPanel.add(createRow("Cancel (No Refund)", ProductionAvailability.allowed(),
                () -> confirmCancellation(command.getType())));
        listPanel.add(Box.createVerticalStrut(20));
    }

    private void addProductionOptions() {
        addSection("TOWN HALL - " + state.getPlayerTownHall().getLevel().getDisplayName().toUpperCase(),
                new Color(180, 230, 170));
        state.getPlayerTownHall().getLevel().next().ifPresentOrElse(
                this::addUpgradeOption,
                () -> listPanel.add(createInfoRow("Maximum level reached", Color.LIGHT_GRAY)));
        listPanel.add(Box.createVerticalStrut(20));

        addSection("UNITS", new Color(240, 200, 100));
        for (UnitType type : UnitType.values()) {
            if (type.getProductionSite() == UnitProductionSite.TOWN_HALL) addUnitOption(type);
        }
        listPanel.add(Box.createVerticalStrut(20));

        addNavalProductionOptions();
        listPanel.add(Box.createVerticalStrut(20));

        addSection("TECHNOLOGIES", new Color(150, 200, 240));
        for (TechnologyType type : TechnologyType.values()) addTechnologyOption(type);
    }

    private void addNavalProductionOptions() {
        addSection("DOCK PRODUCTION", new Color(105, 205, 235));
        java.util.List<Dock> docks = navalProductionController.getPlayerDocks();
        if (docks.isEmpty()) {
            listPanel.add(createDetailRow(
                    "Build a Dock on a Coast tile after reaching Settlement to launch Fishing Boats and Galleys.",
                    new Color(190, 215, 225)));
            return;
        }
        for (int index = 0; index < docks.size(); index++) {
            Dock dock = docks.get(index);
            listPanel.add(createInfoRow("Dock " + (index + 1) + " · hex "
                    + dock.getCurrentHex().getRow() + "," + dock.getCurrentHex().getCol(), Color.WHITE));
            DockProductionOrder order = dock.getActiveProductionOrder();
            if (order != null) {
                listPanel.add(createDetailRow(order.getUnitType().getDisplayName() + " · "
                        + order.getTurnsRemaining() + "/" + order.getTotalTurns() + " Turns remaining",
                        new Color(235, 205, 130)));
                listPanel.add(createRow("Cancel Dock Order (No Refund)", ProductionAvailability.allowed(), () -> {
                    if (navalProductionController.cancel(dock)) onChange.run();
                }));
            } else {
                for (UnitType type : UnitType.values()) {
                    if (type.getProductionSite() != UnitProductionSite.DOCK) continue;
                    String label = type.getDisplayName() + optionDetails(type.getRequiredTurns(), type.getCost());
                    listPanel.add(createRow(label, navalProductionController.getAvailability(dock, type), () -> {
                        if (navalProductionController.queue(dock, type)) onChange.run();
                    }));
                    listPanel.add(Box.createVerticalStrut(5));
                }
            }
            listPanel.add(Box.createVerticalStrut(12));
        }
    }

    private void addSection(String heading, Color color) {
        listPanel.add(createInfoRow(heading, color));
        listPanel.add(Box.createVerticalStrut(8));
    }

    private String commandHeading(ProductionCommandType type) {
        return switch (type) {
            case UNIT -> "UNIT PRODUCTION";
            case TECHNOLOGY -> "TECHNOLOGY RESEARCH";
            case TOWN_HALL_UPGRADE -> "TOWN HALL UPGRADE";
        };
    }

    private void addUpgradeOption(TownHallLevel targetLevel) {
        String label = "Upgrade: " + targetLevel.getDisplayName()
                + optionDetails(targetLevel.getRequiredTurns(), targetLevel.getUpgradeCost());
        listPanel.add(createRow(label, productionController.getUpgradeAvailability(targetLevel), () -> {
            if (productionController.queueTownHallUpgrade(targetLevel)) onChange.run();
        }));
        listPanel.add(Box.createVerticalStrut(5));
    }

    private void addUnitOption(UnitType type) {
        String label = type.getDisplayName() + optionDetails(type.getRequiredTurns(), type.getCost());
        ProductionAvailability availability = productionController.getUnitAvailability(type);
        Component row = createRow(label, availability, () -> {
            if (productionController.queueUnit(type)) onChange.run();
        });
        if (type == UnitType.BORDER_EXPANDER && availability.available()
                && row instanceof JComponent component) {
            component.setToolTipText("Completes after " + type.getRequiredTurns()
                    + " Turns, spawns near Town Hall, claims its hex plus eligible neighbors, then is consumed.");
        }
        listPanel.add(row);
        if (!availability.available()) {
            listPanel.add(createDetailRow(availability.reason(), new Color(245, 160, 145)));
        } else if (type == UnitType.BORDER_EXPANDER) {
            listPanel.add(createDetailRow("Train for 5 Turns, move outside your border, then Expand Borders.",
                    new Color(190, 215, 225)));
        }
        listPanel.add(Box.createVerticalStrut(5));
    }

    private void addTechnologyOption(TechnologyType type) {
        ProductionAvailability availability = productionController.getTechnologyAvailability(type);
        listPanel.add(createRow(type.getDisplayName(), availability, () -> {
            if (productionController.queueTechnology(type)) onChange.run();
        }));
        listPanel.add(createDetailRow("Cost: " + formatCost(type.getCost()) + " | "
                + type.getRequiredTurns() + " Turns", new Color(235, 205, 130)));
        listPanel.add(createDetailRow(TechnologyHelpText.requirements(type), new Color(190, 215, 225)));
        listPanel.add(createDetailRow(TechnologyHelpText.effect(type), new Color(190, 215, 225)));
        if (!availability.available()) {
            listPanel.add(createDetailRow(availability.reason(), new Color(245, 160, 145)));
        }
        listPanel.add(Box.createVerticalStrut(10));
    }

    private String optionDetails(int turns, Map<ResourceType, Integer> cost) {
        return " [" + turns + " T | " + formatCost(cost) + "]";
    }

    private String formatCost(Map<ResourceType, Integer> cost) {
        if (cost.isEmpty()) return "Free";
        return cost.entrySet().stream()
                .sorted(Map.Entry.comparingByKey(Comparator.comparingInt(Enum::ordinal)))
                .map(entry -> entry.getValue() + " " + entry.getKey().name())
                .collect(Collectors.joining(", "));
    }

    private void confirmCancellation(ProductionCommandType type) {
        int choice = JOptionPane.showConfirmDialog(
                this,
                "Spent resources will not be refunded. Cancel this command?",
                "Cancel Production",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE);
        if (choice == JOptionPane.YES_OPTION && productionController.cancelActiveCommand(type)) {
            onChange.run();
        }
    }

    private Component createInfoRow(String text, Color color) {
        JLabel label = new JLabel(text, SwingConstants.CENTER);
        label.setFont(new Font("SansSerif", Font.BOLD, 15));
        label.setForeground(color);
        label.setAlignmentX(Component.CENTER_ALIGNMENT);
        return label;
    }

    private Component createDetailRow(String text, Color color) {
        JTextArea detail = new JTextArea(text);
        detail.setEditable(false);
        detail.setFocusable(false);
        detail.setOpaque(false);
        detail.setLineWrap(true);
        detail.setWrapStyleWord(true);
        detail.setFont(new Font("SansSerif", Font.PLAIN, 12));
        detail.setForeground(color);
        detail.setAlignmentX(Component.CENTER_ALIGNMENT);
        detail.setSize(250, Short.MAX_VALUE);
        int height = Math.max(28, detail.getPreferredSize().height);
        Dimension size = new Dimension(250, height);
        detail.setMinimumSize(size);
        detail.setPreferredSize(size);
        detail.setMaximumSize(size);
        return detail;
    }

    private Component createRow(String text, ProductionAvailability availability, Runnable action) {
        CustomButton button = new CustomButton(text, AssetManager.getAsset("PROD_BTN_BG"), 250, 48);
        button.setAlignmentX(Component.CENTER_ALIGNMENT);
        button.setEnabled(availability.available());
        if (!availability.available()) button.setToolTipText(availability.reason());
        button.addActionListener(event -> {
            action.run();
            refreshProductionList();
        });
        return button;
    }

    public void toggleMenu(boolean forceOpen) {
        if (opened == forceOpen) return;
        opened = forceOpen;
        arrowLabel.setText(opened ? " > " : " < ");
        refreshProductionList();
        if (slideTimer != null) slideTimer.stop();
        slideTimer = new Timer(15, event -> {
            int targetX = opened ? openX : closedX;
            if (Math.abs(getX() - targetX) <= 25) {
                setLocation(targetX, getY());
                slideTimer.stop();
            } else {
                setLocation(getX() + Integer.signum(targetX - getX()) * 35, getY());
            }
            if (getParent() != null) getParent().repaint();
        });
        slideTimer.start();
    }

    @Override
    public void removeNotify() {
        if (slideTimer != null) slideTimer.stop();
        super.removeNotify();
    }
}
