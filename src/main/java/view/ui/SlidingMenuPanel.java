package view.ui;

import controller.production.ProductionController;
import model.game.GameState;
import model.production.ProductionTask;
import model.technology.TechnologyType;
import model.units.UnitType;
import view.assets.AssetManager;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;

public final class SlidingMenuPanel extends JPanel {
    private boolean opened;
    private final int openX;
    private final int closedX;
    private Timer slideTimer;
    private final JLabel arrowLabel;
    private final JPanel listPanel;
    private final GameState state;
    private final ProductionController productionController;
    private final Runnable onChange;

    public SlidingMenuPanel(GameState state, int screenWidth, int screenHeight, int menuWidth, Runnable onChange) {
        this.state = state;
        this.productionController = new ProductionController(state);
        this.onChange = onChange;
        this.openX = screenWidth - menuWidth;
        this.closedX = screenWidth - 35;
        setLayout(new BorderLayout());
        setOpaque(false);
        setBounds(closedX, 85, menuWidth, screenHeight - 160);

        JPanel toggle = new JPanel(new GridBagLayout());
        toggle.setPreferredSize(new Dimension(35, 10));
        toggle.setOpaque(false);
        toggle.setCursor(new Cursor(Cursor.HAND_CURSOR));
        arrowLabel = new JLabel(" < ");
        arrowLabel.setForeground(new Color(245, 220, 130));
        arrowLabel.setFont(new Font("Monospaced", Font.BOLD, 22));
        toggle.add(arrowLabel);
        toggle.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent event) { toggleMenu(!opened); }
        });

        BufferedImage panelBackground = AssetManager.getAsset("PANEL_BG");
        JPanel content = new JPanel(new BorderLayout()) {
            @Override protected void paintComponent(Graphics graphics) {
                if (panelBackground != null) graphics.drawImage(panelBackground, 0, 0, getWidth(), getHeight(), null);
            }
        };
        content.setOpaque(false);
        content.setBorder(BorderFactory.createEmptyBorder(20, 15, 20, 15));
        JLabel title = new JLabel("Town Production", SwingConstants.CENTER);
        title.setForeground(Color.WHITE);
        title.setFont(new Font("Serif", Font.BOLD, 24));
        content.add(title, BorderLayout.NORTH);

        listPanel = new JPanel();
        listPanel.setLayout(new BoxLayout(listPanel, BoxLayout.Y_AXIS));
        listPanel.setOpaque(false);
        JScrollPane scrollPane = new JScrollPane(listPanel);
        scrollPane.setOpaque(false);
        scrollPane.getViewport().setOpaque(false);
        scrollPane.setBorder(null);
        content.add(scrollPane, BorderLayout.CENTER);
        add(toggle, BorderLayout.WEST);
        add(content, BorderLayout.CENTER);
        refreshProductionList();
    }

    public void refreshProductionList() {
        listPanel.removeAll();
        listPanel.add(Box.createVerticalStrut(15));
        ProductionTask currentUnit = state.getPlayerTownHall().getUnitQueue().getCurrentTask();
        if (currentUnit != null) {
            addCurrentTask("UNIT BUILDING:", currentUnit, new Color(240, 200, 100));
        } else {
            for (UnitType type : UnitType.values()) addUnitOption(type);
            listPanel.add(Box.createVerticalStrut(20));
        }

        ProductionTask currentTechnology = state.getPlayerTownHall().getTechnologyQueue().getCurrentTask();
        if (currentTechnology != null) {
            addCurrentTask("TECH RESEARCH:", currentTechnology, new Color(150, 200, 240));
        } else {
            for (TechnologyType type : TechnologyType.values()) addTechnologyOption(type);
        }
        listPanel.revalidate();
        listPanel.repaint();
    }

    private void addCurrentTask(String heading, ProductionTask task, Color color) {
        listPanel.add(createInfoRow(heading, color));
        listPanel.add(createInfoRow(task.getName() + " (" + task.getTurnsRemaining() + " Turns)", Color.WHITE));
        listPanel.add(Box.createVerticalStrut(20));
    }

    private void addUnitOption(UnitType type) {
        listPanel.add(createRow(type.name() + " [" + type.getRequiredTurns() + " T]", () -> {
            if (productionController.queueUnit(type)) onChange.run();
        }));
        listPanel.add(Box.createVerticalStrut(5));
    }

    private void addTechnologyOption(TechnologyType type) {
        if (!state.getPlayerTownHall().getTechnologyManager().canResearch(type)) return;
        listPanel.add(createRow(type.name() + " [" + type.getRequiredTurns() + " T]", () -> {
            if (productionController.queueTechnology(type)) onChange.run();
        }));
        listPanel.add(Box.createVerticalStrut(5));
    }

    private Component createInfoRow(String text, Color color) {
        JLabel label = new JLabel(text, SwingConstants.CENTER);
        label.setFont(new Font("SansSerif", Font.BOLD, 15));
        label.setForeground(color);
        label.setAlignmentX(Component.CENTER_ALIGNMENT);
        return label;
    }

    private Component createRow(String text, Runnable action) {
        CustomButton button = new CustomButton(text, AssetManager.getAsset("PROD_BTN_BG"), 250, 48);
        button.setAlignmentX(Component.CENTER_ALIGNMENT);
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
}
