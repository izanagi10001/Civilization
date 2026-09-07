package view.multiplayer;

import client.controller.MatchUiActions;
import client.match.MatchViewState;
import client.network.SendReceipt;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import java.awt.BorderLayout;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

public final class EconomyPanel extends JPanel {
    private final Map<String, ProductionActionPanel> sections = new LinkedHashMap<>();
    private final JTextArea summary = ProductionActionPanel.textArea();

    public EconomyPanel(MatchUiActions actions, Consumer<SendReceipt> submit) {
        setLayout(new BorderLayout());
        setBackground(MultiplayerTheme.SURFACE);
        JPanel contents = new JPanel();
        contents.setLayout(new BoxLayout(contents, BoxLayout.Y_AXIS));
        contents.setBackground(MultiplayerTheme.SURFACE);
        contents.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        contents.add(summary);
        addSection(contents, "QUEUE_TOWN_HALL_UPGRADE", "Town Hall", "Upgrade", actions, submit);
        addSection(contents, "QUEUE_UNIT", "Train a unit", "Train", actions, submit);
        addSection(contents, "QUEUE_TECHNOLOGY", "Research technology", "Research", actions, submit);
        addSection(contents, "BUILD_BUILDING", "Construct at a Builder's hex", "Build", actions, submit);
        addSection(contents, "STATION_WORKER", "Assign a Worker on a building", "Assign", actions, submit);
        JScrollPane scroll = new JScrollPane(contents);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        add(scroll, BorderLayout.CENTER);
    }

    public void render(MatchViewState state) {
        Objects.requireNonNull(state, "state");
        summary.setText("Town Hall level " + state.production().townHallLevel()
                + "\n" + state.production().economySummary());
        sections.forEach((action, section) -> section.render(state.production().economyOptions().stream()
                .filter(option -> action.equals(option.action())).toList(), state.localTurn()));
    }

    public boolean isActionEnabled(String action) {
        return sections.containsKey(action) && sections.get(action).isActionEnabled();
    }

    public void select(String action, String subjectId, String target) {
        sections.get(action).select(subjectId, target);
    }

    public void clickAction(String action) {
        sections.get(action).clickAction();
    }

    private void addSection(JPanel contents, String action, String title, String button,
                            MatchUiActions actions, Consumer<SendReceipt> submit) {
        ProductionActionPanel panel = new ProductionActionPanel(title, button, actions, submit);
        sections.put(action, panel);
        contents.add(panel);
    }
}
