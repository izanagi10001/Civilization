package view.multiplayer;

import client.controller.MatchUiActions;
import client.match.RemoteActionOption;
import client.network.SendReceipt;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import java.awt.BorderLayout;
import java.awt.Font;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;

final class ProductionActionPanel extends JPanel {
    private static final Set<String> SUPPORTED_ACTIONS = Set.of("BUILD_APOTHECARY", "QUEUE_ITEM",
            "BUILD_BUILDING", "QUEUE_UNIT", "QUEUE_TECHNOLOGY", "QUEUE_TOWN_HALL_UPGRADE",
            "STATION_WORKER");
    private final MatchUiActions actions;
    private final Consumer<SendReceipt> submit;
    private final JComboBox<RemoteActionOption> choices = new JComboBox<>();
    private final JTextArea explanation = textArea();
    private final JButton execute;
    private boolean localTurn;

    ProductionActionPanel(String title, String buttonLabel, MatchUiActions actions,
                          Consumer<SendReceipt> submit) {
        this.actions = Objects.requireNonNull(actions, "actions");
        this.submit = Objects.requireNonNull(submit, "submit");
        execute = new JButton(buttonLabel);
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        setBackground(MultiplayerTheme.SURFACE);
        setBorder(BorderFactory.createTitledBorder(
                BorderFactory.createLineBorder(MultiplayerTheme.SURFACE_LIGHT), title,
                0, 0, MultiplayerTheme.bodyFont(Font.BOLD, 13), MultiplayerTheme.GOLD));
        choices.setBackground(MultiplayerTheme.SURFACE_LIGHT);
        choices.setForeground(MultiplayerTheme.TEXT);
        choices.setPrototypeDisplayValue(new RemoteActionOption("", "", "", "Choose an option", false, "", ""));
        choices.addActionListener(event -> updateControls());
        execute.addActionListener(event -> execute());
        JPanel selection = new JPanel(new BorderLayout(5, 0));
        selection.setOpaque(false);
        selection.add(choices, BorderLayout.CENTER);
        selection.add(execute, BorderLayout.EAST);
        add(selection);
        add(explanation);
        updateControls();
    }

    void render(List<RemoteActionOption> options, boolean activeTurn) {
        String previous = selected() == null ? "" : selected().selectionKey();
        localTurn = activeTurn;
        choices.removeAllItems();
        for (RemoteActionOption option : options) choices.addItem(option);
        for (int index = 0; index < choices.getItemCount(); index++) {
            if (choices.getItemAt(index).selectionKey().equals(previous)) choices.setSelectedIndex(index);
        }
        updateControls();
    }

    boolean isActionEnabled() {
        return execute.isEnabled();
    }

    String displayedExplanation() {
        return explanation.getText();
    }

    void select(String subjectId, String target) {
        for (int index = 0; index < choices.getItemCount(); index++) {
            RemoteActionOption option = choices.getItemAt(index);
            if (option.subjectId().equals(subjectId) && option.target().equals(target)) {
                choices.setSelectedIndex(index);
                return;
            }
        }
    }

    void clickAction() {
        execute.doClick();
    }

    private RemoteActionOption selected() {
        return (RemoteActionOption) choices.getSelectedItem();
    }

    private void updateControls() {
        RemoteActionOption option = selected();
        boolean supported = option != null && SUPPORTED_ACTIONS.contains(option.action());
        execute.setEnabled(localTurn && supported && option.enabled());
        String reason = option == null ? "No available entries."
                : !supported ? "This action is not supported by this client."
                : !localTurn ? "Wait for your turn."
                : option.reason();
        explanation.setText(option == null ? reason
                : option.cost() + (reason.isBlank() ? "" : "\n" + reason));
        execute.setToolTipText(reason.isBlank() ? "Send this action to the server" : reason);
        choices.setToolTipText(option == null ? reason : option.label());
    }

    private void execute() {
        RemoteActionOption option = selected();
        if (option == null || !execute.isEnabled()) return;
        SendReceipt receipt = switch (option.action()) {
            case "BUILD_APOTHECARY" -> actions.buildApothecary(option.subjectId());
            case "QUEUE_ITEM" -> actions.queueItem(option.subjectId(), option.target());
            case "BUILD_BUILDING" -> actions.buildBuilding(option.subjectId(), option.target());
            case "QUEUE_UNIT" -> actions.queueUnit(option.target());
            case "QUEUE_TECHNOLOGY" -> actions.queueTechnology(option.target());
            case "QUEUE_TOWN_HALL_UPGRADE" -> actions.queueTownHallUpgrade();
            case "STATION_WORKER" -> actions.stationWorker(option.subjectId(), option.target());
            default -> throw new IllegalStateException("Unsupported production action");
        };
        submit.accept(receipt);
    }

    static JTextArea textArea() {
        JTextArea text = new JTextArea();
        text.setEditable(false);
        text.setLineWrap(true);
        text.setWrapStyleWord(true);
        text.setOpaque(false);
        text.setForeground(MultiplayerTheme.MUTED);
        text.setFont(MultiplayerTheme.bodyFont(Font.PLAIN, 12));
        text.setBorder(BorderFactory.createEmptyBorder(6, 4, 6, 4));
        return text;
    }
}
