package view.ui;

import controller.TurnController;
import controller.save.SaveAvailability;
import controller.turn.TurnPhaseExecutionException;
import model.game.GameState;
import model.resources.Inventory;
import model.resources.ResourceType;
import model.climate.Season;
import model.economy.ResourceFlowReport;
import view.MainFrame;
import view.assets.AssetManager;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.awt.BorderLayout;
import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.Image;
import java.awt.Window;
import java.awt.Cursor;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.Supplier;

public final class HUDPanel extends JPanel {
    public static final int HEIGHT = 150;
    private static final int LIVE_REFRESH_INTERVAL_MILLIS = 250;

    private final GameState gameState;
    private final TurnController turnController;
    private final MainFrame mainFrame;
    private final JLabel turnLabel;
    private final JLabel unitLabel;
    private final JLabel happinessLabel;
    private final JLabel seasonLabel;
    private final JLabel townHallHealthLabel;
    private final JLabel crisisLabel;
    private final Map<ResourceType, JLabel> resourceLabels = new EnumMap<>(ResourceType.class);
    private final BufferedImage background;
    private final Runnable onTurnEnded;
    private final Runnable onTribesRequested;
    private final Runnable onEventsRequested;
    private final Runnable onProductionRequested;
    private final Supplier<SaveAvailability> saveAvailabilitySupplier;
    private final Timer liveRefreshTimer;
    private boolean turnProcessing;

    public HUDPanel(GameState gameState, TurnController turnController, MainFrame mainFrame,
                    Runnable onTurnEnded, Runnable onTribesRequested, Runnable onEventsRequested,
                    Runnable onProductionRequested,
                    Supplier<SaveAvailability> saveAvailabilitySupplier) {
        this.gameState = gameState;
        this.turnController = turnController;
        this.mainFrame = mainFrame;
        this.onTurnEnded = onTurnEnded;
        this.onTribesRequested = onTribesRequested;
        this.onEventsRequested = onEventsRequested;
        this.onProductionRequested = onProductionRequested;
        this.saveAvailabilitySupplier = saveAvailabilitySupplier;
        this.background = AssetManager.getAsset("HUD_BG");
        this.liveRefreshTimer = new Timer(LIVE_REFRESH_INTERVAL_MILLIS, event -> refreshLiveStatus());

        setOpaque(false);
        setLayout(new BorderLayout(8, 4));
        setBorder(BorderFactory.createEmptyBorder(6, 16, 6, 16));

        JPanel statusPanel = transparentFlow(FlowLayout.LEFT, 12, 2);
        turnLabel = createTextLabel("Turn: 1", 16);
        unitLabel = createTextLabel("Military: 0 / 0", 16);
        happinessLabel = createTextLabel("Happiness: 0", 15);
        seasonLabel = createTextLabel("Season: Spring", 15);
        townHallHealthLabel = createTextLabel("Town Hall HP: 0 / 0", 15);
        crisisLabel = createTextLabel("Food: Secure", 14);
        statusPanel.add(turnLabel);
        statusPanel.add(unitLabel);
        statusPanel.add(happinessLabel);
        statusPanel.add(seasonLabel);
        statusPanel.add(townHallHealthLabel);
        add(statusPanel, BorderLayout.NORTH);

        JPanel resourcesPanel = new JPanel(new GridLayout(1, 4, 8, 0));
        resourcesPanel.setOpaque(false);
        resourcesPanel.add(createResourceComponent(ResourceType.FOOD, "ICON_FOOD"));
        resourcesPanel.add(createResourceComponent(ResourceType.WOOD, "ICON_WOOD"));
        resourcesPanel.add(createResourceComponent(ResourceType.STONE, "ICON_STONE"));
        resourcesPanel.add(createResourceComponent(ResourceType.IRON, "ICON_IRON"));
        add(resourcesPanel, BorderLayout.CENTER);

        JPanel buttonPanel = transparentFlow(FlowLayout.RIGHT, 8, 7);
        CustomButton systemButton = new CustomButton("MENU", AssetManager.getAsset("BUTTON_BG"), 92, 45);
        systemButton.setToolTipText("Save, load, restart, or leave the current game.");
        systemButton.addActionListener(event -> showSystemMenu());
        CustomButton tribesButton = new CustomButton("TRIBES", AssetManager.getAsset("BUTTON_BG"), 92, 45);
        tribesButton.setToolTipText("Review discovered tribes, relations, missions, and diplomacy.");
        tribesButton.addActionListener(event -> this.onTribesRequested.run());
        CustomButton eventsButton = new CustomButton("EVENTS", AssetManager.getAsset("BUTTON_BG"), 92, 45);
        eventsButton.setToolTipText("Open the complete Turn event history.");
        eventsButton.addActionListener(event -> this.onEventsRequested.run());
        CustomButton productionButton = new CustomButton("PRODUCE", AssetManager.getAsset("BUTTON_BG"), 102, 45);
        productionButton.setToolTipText("Open Town Hall research and production, plus production at every owned Dock.");
        productionButton.addActionListener(event -> this.onProductionRequested.run());
        CustomButton endTurnButton = new CustomButton("END TURN", AssetManager.getAsset("BUTTON_BG"), 126, 45);
        endTurnButton.setToolTipText("Resolve production, tribes, happiness, climate, notifications, and Autosave.");
        endTurnButton.addActionListener(event -> endTurn());
        buttonPanel.add(tribesButton);
        buttonPanel.add(eventsButton);
        buttonPanel.add(productionButton);
        buttonPanel.add(systemButton);
        buttonPanel.add(endTurnButton);
        JPanel bottomPanel = new JPanel(new BorderLayout(8, 0));
        bottomPanel.setOpaque(false);
        bottomPanel.add(crisisLabel, BorderLayout.CENTER);
        bottomPanel.add(buttonPanel, BorderLayout.EAST);
        crisisLabel.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        crisisLabel.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent event) {
                JTextArea help = new JTextArea(FoodHelpText.describe(gameState), 18, 72);
                help.setEditable(false);
                help.setLineWrap(true);
                help.setWrapStyleWord(true);
                help.setCaretPosition(0);
                JOptionPane.showMessageDialog(HUDPanel.this, new JScrollPane(help),
                        "Food supply and Starvation", JOptionPane.INFORMATION_MESSAGE);
            }
        });
        add(bottomPanel, BorderLayout.SOUTH);

        refreshHUD();
    }

    private void endTurn() {
        turnProcessing = true;
        try {
            turnController.endTurn();
            refreshHUD();
            onTurnEnded.run();
        } catch (TurnPhaseExecutionException failure) {
            JOptionPane.showMessageDialog(this, failure.getMessage(), "Turn processing failed",
                    JOptionPane.ERROR_MESSAGE);
        } finally {
            turnProcessing = false;
        }
    }

    private void showSystemMenu() {
        Window owner = SwingUtilities.getWindowAncestor(this);
        JDialog dialog = new JDialog(owner, "Pause", JDialog.ModalityType.APPLICATION_MODAL);
        JPanel content = new JPanel();
        content.setBorder(BorderFactory.createEmptyBorder(18, 24, 18, 24));
        content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));
        SaveAvailability saveAvailability = currentSaveAvailability();

        JButton saveButton = menuButton("Save Game");
        saveButton.setEnabled(saveAvailability.available());
        if (!saveAvailability.available()) saveButton.setToolTipText(saveAvailability.reason());
        saveButton.addActionListener(event -> mainFrame.saveGame(dialog, gameState));

        JButton loadButton = menuButton("Load Game");
        loadButton.addActionListener(event -> {
            dialog.dispose();
            mainFrame.loadGameFromPause(this, gameState);
        });

        JButton restartButton = menuButton("Restart Game");
        restartButton.addActionListener(event -> {
            if (confirm("Restart the game? Unsaved progress will be lost.")) {
                dialog.dispose();
                mainFrame.restartGame();
            }
        });

        JButton settingsButton = menuButton("Settings");
        settingsButton.addActionListener(event -> mainFrame.showSettings(dialog));

        JButton mainMenuButton = menuButton("Main Menu");
        mainMenuButton.addActionListener(event -> {
            if (confirm("Return to the main menu? Unsaved progress will be lost.")) {
                dialog.dispose();
                mainFrame.startMenu();
            }
        });

        JButton exitButton = menuButton("Exit to Desktop");
        exitButton.addActionListener(event -> {
            if (confirm("Exit the game? Unsaved progress will be lost.")) mainFrame.exitApplication();
        });

        JButton resumeButton = menuButton("Resume");
        resumeButton.addActionListener(event -> dialog.dispose());

        for (JButton button : new JButton[]{saveButton, loadButton, restartButton, settingsButton,
                mainMenuButton, exitButton, resumeButton}) {
            button.setAlignmentX(Component.CENTER_ALIGNMENT);
            content.add(button);
        }
        if (!saveAvailability.available()) {
            JLabel reason = new JLabel("Saving unavailable: " + saveAvailability.reason());
            reason.setForeground(new Color(160, 45, 45));
            reason.setAlignmentX(Component.CENTER_ALIGNMENT);
            content.add(reason);
        }
        dialog.setContentPane(content);
        dialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
        dialog.pack();
        dialog.setLocationRelativeTo(this);
        dialog.setVisible(true);
    }

    private SaveAvailability currentSaveAvailability() {
        if (turnProcessing) return SaveAvailability.blocked("Turn processing and autosave are still running");
        SaveAvailability availability = saveAvailabilitySupplier.get();
        return availability == null ? SaveAvailability.blocked("Game state is not stable") : availability;
    }

    private JButton menuButton(String text) {
        JButton button = new JButton(text);
        button.setPreferredSize(new Dimension(260, 38));
        button.setMaximumSize(new Dimension(260, 38));
        return button;
    }

    private boolean confirm(String message) {
        return JOptionPane.showConfirmDialog(this, message, "Confirm", JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE) == JOptionPane.YES_OPTION;
    }

    private JPanel transparentFlow(int alignment, int horizontalGap, int verticalGap) {
        JPanel panel = new JPanel(new FlowLayout(alignment, horizontalGap, verticalGap));
        panel.setOpaque(false);
        return panel;
    }

    private JLabel createTextLabel(String text, int fontSize) {
        JLabel label = new JLabel(text);
        label.setForeground(new Color(245, 235, 200));
        label.setFont(new Font("Serif", Font.BOLD, fontSize));
        return label;
    }

    private JPanel createResourceComponent(ResourceType type, String assetKey) {
        JPanel panel = transparentFlow(FlowLayout.LEFT, 4, 0);
        JLabel valueLabel = createTextLabel(typeLabel(type) + " 0 / 0", 15);
        resourceLabels.put(type, valueLabel);
        BufferedImage icon = AssetManager.getAsset(assetKey);
        if (icon != null) {
            Image scaled = icon.getScaledInstance(28, 28, Image.SCALE_SMOOTH);
            panel.add(new JLabel(new ImageIcon(scaled)));
        }
        panel.add(valueLabel);
        return panel;
    }

    public void refreshHUD() {
        turnLabel.setText("Turn: " + gameState.getCurrentTurn());
        int militaryUnits = gameState.getPlayerMilitaryUnits().size();
        int militaryCap = gameState.getPlayerTownHall().getMilitaryUnitCap();
        unitLabel.setText("Units: " + gameState.getPlayerUnits().size() + " / "
                + gameState.getPlayerTownHall().getBaseUnitCap() + " · Army: "
                + militaryUnits + " / " + militaryCap);
        happinessLabel.setText("Happiness: " + gameState.getHappiness().getScore()
                + " (" + gameState.getHappiness().getStatus().getDisplayName() + ")");
        seasonLabel.setText("Season: " + gameState.getClimateState().getSeason().getDisplayName());
        int townHallHealth = gameState.getPlayerTownHall().getHitPoints();
        int townHallMaxHealth = gameState.getPlayerTownHall().getMaxHitPoints();
        townHallHealthLabel.setText("Town Hall HP: " + townHallHealth + " / " + townHallMaxHealth);
        double healthRatio = townHallMaxHealth == 0 ? 0.0 : (double) townHallHealth / townHallMaxHealth;
        townHallHealthLabel.setForeground(healthRatio > 0.6 ? new Color(105, 225, 120)
                : healthRatio > 0.3 ? new Color(245, 190, 65) : new Color(255, 85, 75));
        unitLabel.setToolTipText("Military capacity affects global Happiness when exceeded.");
        happinessLabel.setToolTipText(happinessTooltip());
        seasonLabel.setToolTipText(seasonTooltip());
        townHallHealthLabel.setToolTipText("Town Hall health and defensive integrity.");
        refreshLiveStatus();
    }

    private String happinessTooltip() {
        return switch (gameState.getHappiness().getStatus()) {
            case GOLDEN_AGE -> "Golden Age: building production receives a 10% bonus.";
            case CONTENT -> "Content: no production or Action Point modifier.";
            case UNREST -> "Unrest: productive buildings lose 1 unit of output.";
            case REBELLION -> "Rebellion: production loses 1 and player units lose 1 Action Point.";
        };
    }

    private String seasonTooltip() {
        int turnsRemaining = Season.LENGTH_IN_TURNS
                - Math.floorMod(gameState.getCurrentTurn() - 1, Season.LENGTH_IN_TURNS);
        String effect = switch (gameState.getClimateState().getSeason()) {
            case SPRING -> "No movement penalty.";
            case SUMMER -> "No movement penalty.";
            case AUTUMN -> "Sea movement costs 1 additional Action Point.";
            case WINTER -> "Buildable land movement costs 1 additional Action Point.";
        };
        return effect + " Next season in " + turnsRemaining + " Turn"
                + (turnsRemaining == 1 ? "." : "s.");
    }

    private void refreshResourceValues() {
        int foodUpkeep = gameState.getPlayerUnits().stream().mapToInt(unit -> unit.getFoodUpkeep()).sum();
        ResourceFlowReport report = gameState.getResourceFlowReport();
        for (ResourceType type : resourceLabels.keySet()) {
            Inventory inventory = gameState.getPlayerTownHall().getTreasury().getInventory(type);
            JLabel label = resourceLabels.get(type);
            int netChange = report.turn() == 0 ? initialFlowEstimate(type, foodUpkeep) : report.getNetChange(type);
            label.setText(typeLabel(type) + " " + inventory.getAmount() + "/" + inventory.getMaxCapacity()
                    + "  (" + signed(netChange) + "/T)");
            label.setForeground(netChange < 0 ? new Color(255, 100, 90)
                    : netChange > 0 ? new Color(120, 235, 135) : new Color(245, 235, 200));
            if (type == ResourceType.FOOD) {
                label.setToolTipText("Last Turn net: " + signed(netChange)
                        + " · Current unit upkeep: -" + foodUpkeep
                        + " · Starvation begins when full upkeep cannot be paid.");
            } else if (type == ResourceType.WOOD) {
                label.setToolTipText("Town Hall: +3 each Turn");
            } else {
                label.setToolTipText("Current storage and maximum capacity");
            }
        }
    }

    private void refreshLiveStatus() {
        refreshResourceValues();
        if (!gameState.getFoodSecurityState().isStarving()) {
            int upkeep = gameState.getPlayerUnits().stream().mapToInt(unit -> unit.getFoodUpkeep()).sum();
            crisisLabel.setText("Unit upkeep: " + upkeep + " Food/T · click for help");
            crisisLabel.setForeground(new Color(120, 225, 135));
            crisisLabel.setToolTipText("Town Hall supplies only +1 Food/T. Build a Farm and station Workers. Click for details.");
            return;
        }
        int pulse = (int) (Math.abs(System.currentTimeMillis() / 250L % 8 - 4) * 16);
        crisisLabel.setText("STARVATION · " + gameState.getFoodSecurityState().getFoodDeficit()
                + " FOOD SHORT · click for help");
        crisisLabel.setForeground(new Color(255, Math.min(150, 70 + pulse), 65));
        crisisLabel.setToolTipText("Staff Farms and pay full Food upkeep at END TURN. Unit AP then recovers. Click for details.");
    }

    private int initialFlowEstimate(ResourceType type, int foodUpkeep) {
        return switch (type) {
            case FOOD -> 1 - foodUpkeep;
            case WOOD -> 3;
            case STONE, IRON, ANIMAL, NONE -> 0;
        };
    }

    private String signed(int value) {
        return value > 0 ? "+" + value : Integer.toString(value);
    }

    private String typeLabel(ResourceType type) {
        String name = type.name().toLowerCase();
        return Character.toUpperCase(name.charAt(0)) + name.substring(1);
    }

    @Override
    public void addNotify() {
        super.addNotify();
        if (!liveRefreshTimer.isRunning()) liveRefreshTimer.start();
    }

    @Override
    public void removeNotify() {
        liveRefreshTimer.stop();
        super.removeNotify();
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D canvas = (Graphics2D) graphics.create();
        canvas.setColor(new Color(15, 20, 28, 245));
        canvas.fillRect(0, 0, getWidth(), getHeight());
        if (background != null) {
            canvas.setComposite(AlphaComposite.SrcOver.derive(0.25f));
            canvas.drawImage(background, 0, 0, getWidth(), getHeight(), null);
        }
        canvas.dispose();
    }
}
