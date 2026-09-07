package view.tribe;

import controller.tribe.TribeController;
import controller.tribe.TribeActionAvailability;
import controller.tribe.TribeInteractionResult;
import controller.trade.TradeAvailability;
import controller.trade.TradeController;
import controller.session.LocalGameSession;
import model.game.GameState;
import model.resources.ResourceType;
import model.tribe.Tribe;
import model.tribe.mission.MissionStatus;
import model.tribe.mission.TribeMission;
import view.trade.TradeDialog;

import javax.swing.*;
import java.awt.*;

public final class TribeInteractionDialog extends JDialog {
    private final GameState state;
    private final Tribe tribe;
    private final TribeController controller;
    private final TradeController tradeController;
    private final Runnable onStateChanged;
    private final JPanel content;

    private TribeInteractionDialog(Component parent, LocalGameSession session, Tribe tribe, Runnable onStateChanged) {
        super(SwingUtilities.getWindowAncestor(parent), tribe.getName(), ModalityType.APPLICATION_MODAL);
        this.state = session.state();
        this.tribe = tribe;
        this.controller = session.tribes();
        this.tradeController = session.trade();
        this.onStateChanged = onStateChanged;
        this.content = new JPanel();
        content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));
        content.setBorder(BorderFactory.createEmptyBorder(18, 22, 18, 22));
        setContentPane(new JScrollPane(content));
        rebuild();
        setSize(590, 620);
        setLocationRelativeTo(parent);
    }

    public static void open(Component parent, LocalGameSession session, Tribe tribe, Runnable onStateChanged) {
        if (parent == null || session == null || tribe == null || !tribe.isDiscovered() || tribe.isDefeated()) return;
        new TribeInteractionDialog(parent, session, tribe, onStateChanged).setVisible(true);
    }

    private void rebuild() {
        content.removeAll();
        content.add(title(tribe.getName()));
        content.add(info("Type", tribe.getType().getDisplayName()));
        content.add(info("Camp", "Hex " + tribe.getCampHex().getRow() + ", " + tribe.getCampHex().getCol()));
        content.add(info("Camp HP", tribe.getCamp().getHitPoints() + " / " + tribe.getCamp().getMaxHitPoints()));
        content.add(info("Relation", tribe.getRelationStatus().getDisplayName() + " (" + tribe.getRelationScore() + ")"));
        content.add(info("Alliance benefit", tribe.getType().getAllianceBenefit()));
        content.add(Box.createVerticalStrut(12));
        content.add(missionPanel());
        content.add(Box.createVerticalStrut(12));
        content.add(actionPanel());
        content.revalidate();
        content.repaint();
    }

    private JComponent missionPanel() {
        JPanel panel = section("Mission");
        TribeMission mission = tribe.getMission().orElse(null);
        if (mission == null) {
            panel.add(new JLabel("No mission is currently available."));
            return panel;
        }
        panel.add(new JLabel(mission.getType().getTitle()));
        panel.add(new JLabel("<html>" + mission.getType().getDescription() + "</html>"));
        panel.add(new JLabel("Status: " + mission.getStatus().getDisplayName()));
        if (mission.getStatus() == MissionStatus.ACTIVE || mission.getStatus() == MissionStatus.READY_TO_TURN_IN) {
            panel.add(new JLabel("Progress: " + mission.getProgress() + " / "
                    + mission.getType().getRequiredProgress()));
            panel.add(new JLabel("Turns remaining: " + mission.getTurnsRemaining(state.getCurrentTurn())));
        }
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT));
        if (mission.getStatus() == MissionStatus.AVAILABLE) {
            buttons.add(actionButton("Accept Mission", controller.getMissionAcceptAvailability(tribe.getId()),
                    () -> controller.acceptMission(tribe.getId())));
        }
        if (mission.getStatus() == MissionStatus.ACTIVE) {
            buttons.add(actionButton("Submit Objective",
                    controller.getMissionObjectiveAvailability(tribe.getId()),
                    () -> controller.fulfillMissionObjective(tribe.getId())));
        }
        if (mission.getStatus() == MissionStatus.READY_TO_TURN_IN) {
            buttons.add(actionButton("Turn In Mission",
                    controller.getMissionTurnInAvailability(tribe.getId()),
                    () -> controller.turnInMission(tribe.getId())));
        }
        if (mission.isOpen() && mission.getStatus() != MissionStatus.AVAILABLE) {
            buttons.add(actionButton("Cancel Mission",
                    controller.getMissionCancellationAvailability(tribe.getId()),
                    () -> controller.cancelMission(tribe.getId())));
        }
        panel.add(buttons);
        return panel;
    }

    private JComponent actionPanel() {
        JPanel panel = section("Diplomacy");
        JPanel buttons = new JPanel(new GridLayout(0, 2, 8, 8));
        JButton gift = new JButton("Send Gift");
        applyAvailability(gift, controller.getGiftAvailability(tribe.getId()));
        gift.addActionListener(event -> sendGift());
        buttons.add(gift);

        JButton trade = new JButton("Start Trade");
        TradeAvailability tradeAvailability = tradeController.getTribeAvailability(tribe.getId());
        trade.setEnabled(tradeAvailability.available());
        trade.setToolTipText(tradeAvailability.message());
        trade.addActionListener(event -> TradeDialog.openTribe(this, tradeController, tribe, () -> {
            onStateChanged.run();
            rebuild();
        }));
        buttons.add(trade);

        JButton war = new JButton("Declare War");
        applyAvailability(war, controller.getWarDeclarationAvailability(tribe.getId()));
        war.addActionListener(event -> declareWar());
        buttons.add(war);

        JButton peace = actionButton("Request Peace", controller.getPeaceAvailability(tribe.getId()),
                () -> controller.requestPeace(tribe.getId()));
        buttons.add(peace);

        JButton alliance = actionButton("Request Alliance", controller.getAllianceAvailability(tribe.getId()),
                () -> controller.requestAlliance(tribe.getId()));
        buttons.add(alliance);
        panel.add(buttons);
        return panel;
    }

    private void sendGift() {
        ResourceType[] resources = {ResourceType.FOOD, ResourceType.WOOD, ResourceType.STONE, ResourceType.IRON};
        JComboBox<ResourceType> resourceBox = new JComboBox<>(resources);
        JSpinner amount = new JSpinner(new SpinnerNumberModel(10, 10, 1000, 10));
        JPanel form = new JPanel(new GridLayout(0, 2, 8, 8));
        form.add(new JLabel("Resource"));
        form.add(resourceBox);
        form.add(new JLabel("Amount"));
        form.add(amount);
        if (JOptionPane.showConfirmDialog(this, form, "Send Gift", JOptionPane.OK_CANCEL_OPTION)
                != JOptionPane.OK_OPTION) return;
        runAction(controller.sendGift(tribe.getId(), (ResourceType) resourceBox.getSelectedItem(),
                (Integer) amount.getValue()));
    }

    private void declareWar() {
        int confirmation = JOptionPane.showConfirmDialog(this,
                "War cancels this tribe's mission and immediately sets relation to -100. Continue?",
                "Confirm War", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (confirmation == JOptionPane.YES_OPTION) runAction(controller.declareWar(tribe.getId()));
    }

    private JButton actionButton(String text, java.util.function.Supplier<TribeInteractionResult> action) {
        JButton button = new JButton(text);
        button.addActionListener(event -> runAction(action.get()));
        return button;
    }

    private JButton actionButton(String text, TribeActionAvailability availability,
                                 java.util.function.Supplier<TribeInteractionResult> action) {
        JButton button = actionButton(text, action);
        applyAvailability(button, availability);
        return button;
    }

    private void applyAvailability(JButton button, TribeActionAvailability availability) {
        button.setEnabled(availability.available());
        button.setToolTipText(availability.message());
    }

    private void runAction(TribeInteractionResult result) {
        JOptionPane.showMessageDialog(this, result.message(), result.successful() ? "Success" : "Unavailable",
                result.successful() ? JOptionPane.INFORMATION_MESSAGE : JOptionPane.WARNING_MESSAGE);
        if (result.successful()) onStateChanged.run();
        rebuild();
    }

    private JPanel section(String name) {
        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setBorder(BorderFactory.createTitledBorder(name));
        panel.setAlignmentX(Component.LEFT_ALIGNMENT);
        return panel;
    }

    private JLabel title(String text) {
        JLabel label = new JLabel(text);
        label.setFont(label.getFont().deriveFont(Font.BOLD, 22f));
        label.setAlignmentX(Component.LEFT_ALIGNMENT);
        return label;
    }

    private JLabel info(String label, String value) {
        JLabel component = new JLabel(label + ": " + value);
        component.setAlignmentX(Component.LEFT_ALIGNMENT);
        return component;
    }
}
