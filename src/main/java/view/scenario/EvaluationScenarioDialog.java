package view.scenario;

import model.scenario.EvaluationScenario;

import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.Window;
import java.util.Optional;

public final class EvaluationScenarioDialog extends JDialog {
    private final JList<EvaluationScenario> scenarioList;
    private final JTextArea description;
    private final DefaultListModel<String> objectiveModel;
    private EvaluationScenario selection;

    private EvaluationScenarioDialog(Component parent) {
        super(SwingUtilities.getWindowAncestor(parent), "Evaluation Scenarios", ModalityType.APPLICATION_MODAL);
        scenarioList = new JList<>(EvaluationScenario.values());
        description = new JTextArea();
        objectiveModel = new DefaultListModel<>();
        setContentPane(createContent());
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setSize(760, 470);
        setMinimumSize(new Dimension(680, 420));
        setLocationRelativeTo(parent);
        scenarioList.setSelectedIndex(0);
    }

    public static Optional<EvaluationScenario> choose(Component parent) {
        EvaluationScenarioDialog dialog = new EvaluationScenarioDialog(parent);
        dialog.setVisible(true);
        return Optional.ofNullable(dialog.selection);
    }

    public static void showBriefing(Component parent, EvaluationScenario scenario) {
        JDialog dialog = new JDialog(SwingUtilities.getWindowAncestor(parent),
                scenario.getDisplayName(), ModalityType.APPLICATION_MODAL);
        JPanel content = new JPanel(new BorderLayout(0, 16));
        content.setBorder(BorderFactory.createEmptyBorder(22, 26, 20, 26));
        JLabel title = new JLabel(scenario.getDisplayName(), SwingConstants.CENTER);
        title.setFont(new Font("Serif", Font.BOLD, 25));
        content.add(title, BorderLayout.NORTH);
        JPanel center = new JPanel();
        center.setLayout(new javax.swing.BoxLayout(center, javax.swing.BoxLayout.Y_AXIS));
        JTextArea summary = textArea(scenario.getDescription());
        center.add(summary);
        center.add(javax.swing.Box.createVerticalStrut(14));
        JLabel objectivesTitle = new JLabel("Presentation goals");
        objectivesTitle.setFont(objectivesTitle.getFont().deriveFont(Font.BOLD, 16f));
        center.add(objectivesTitle);
        for (int index = 0; index < scenario.getObjectives().size(); index++) {
            center.add(new JLabel((index + 1) + ". " + scenario.getObjectives().get(index)));
            center.add(javax.swing.Box.createVerticalStrut(7));
        }
        content.add(center, BorderLayout.CENTER);
        JButton begin = new JButton("Begin Scenario");
        begin.addActionListener(event -> dialog.dispose());
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.CENTER));
        actions.add(begin);
        content.add(actions, BorderLayout.SOUTH);
        dialog.setContentPane(content);
        dialog.setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        dialog.setSize(620, 360);
        dialog.setLocationRelativeTo(parent);
        dialog.setVisible(true);
    }

    private JPanel createContent() {
        JPanel root = new JPanel(new BorderLayout(18, 18));
        root.setBorder(BorderFactory.createEmptyBorder(20, 22, 18, 22));
        JLabel heading = new JLabel("Choose a deterministic presentation scenario");
        heading.setFont(new Font("Serif", Font.BOLD, 23));
        root.add(heading, BorderLayout.NORTH);

        scenarioList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        scenarioList.setFixedCellHeight(54);
        scenarioList.setCellRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                          boolean selected, boolean focused) {
                JLabel label = (JLabel) super.getListCellRendererComponent(
                        list, value, index, selected, focused);
                EvaluationScenario scenario = (EvaluationScenario) value;
                label.setText(scenario.getDisplayName());
                label.setFont(label.getFont().deriveFont(Font.BOLD, 15f));
                label.setBorder(BorderFactory.createEmptyBorder(4, 10, 4, 10));
                return label;
            }
        });
        scenarioList.addListSelectionListener(event -> {
            if (!event.getValueIsAdjusting()) refreshDetails();
        });

        JPanel details = new JPanel(new BorderLayout(0, 10));
        details.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(110, 125, 145)),
                BorderFactory.createEmptyBorder(14, 16, 14, 16)));
        description.setEditable(false);
        description.setLineWrap(true);
        description.setWrapStyleWord(true);
        description.setOpaque(false);
        description.setFont(description.getFont().deriveFont(15f));
        description.setRows(4);
        details.add(description, BorderLayout.NORTH);
        JList<String> objectives = new JList<>(objectiveModel);
        objectives.setFocusable(false);
        objectives.setFixedCellHeight(34);
        objectives.setBorder(BorderFactory.createTitledBorder("Presentation goals"));
        details.add(new JScrollPane(objectives), BorderLayout.CENTER);

        JPanel center = new JPanel(new GridLayout(1, 2, 18, 0));
        center.add(new JScrollPane(scenarioList));
        center.add(details);
        root.add(center, BorderLayout.CENTER);

        JButton launch = new JButton("Launch Selected Scenario");
        launch.addActionListener(event -> {
            selection = scenarioList.getSelectedValue();
            dispose();
        });
        JButton cancel = new JButton("Cancel");
        cancel.addActionListener(event -> dispose());
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        actions.add(cancel);
        actions.add(launch);
        root.add(actions, BorderLayout.SOUTH);
        return root;
    }

    private void refreshDetails() {
        EvaluationScenario scenario = scenarioList.getSelectedValue();
        objectiveModel.clear();
        if (scenario == null) {
            description.setText("");
            return;
        }
        description.setText(scenario.getDescription());
        for (int index = 0; index < scenario.getObjectives().size(); index++) {
            objectiveModel.addElement((index + 1) + ". " + scenario.getObjectives().get(index));
        }
    }

    private static JTextArea textArea(String text) {
        JTextArea area = new JTextArea(text);
        area.setEditable(false);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setOpaque(false);
        area.setFont(area.getFont().deriveFont(15f));
        return area;
    }
}
