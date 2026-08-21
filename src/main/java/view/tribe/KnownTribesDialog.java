package view.tribe;

import model.tribe.Tribe;
import model.tribe.mission.TribeMission;

import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.util.List;
import java.util.function.Consumer;

public final class KnownTribesDialog extends JDialog {
    private final JList<Tribe> tribeList;
    private final JTextArea details;
    private final JButton interact;
    private final Consumer<Tribe> onInteraction;

    private KnownTribesDialog(Component parent, List<Tribe> tribes, Consumer<Tribe> onInteraction) {
        super(SwingUtilities.getWindowAncestor(parent), "Known Tribes", ModalityType.APPLICATION_MODAL);
        this.onInteraction = onInteraction;
        tribeList = new JList<>(tribes.toArray(Tribe[]::new));
        details = new JTextArea();
        interact = new JButton("Open Diplomacy");
        setContentPane(createContent());
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setSize(new Dimension(760, 470));
        setLocationRelativeTo(parent);
        tribeList.setSelectedIndex(0);
    }

    public static void open(Component parent, List<Tribe> tribes, Consumer<Tribe> onInteraction) {
        if (tribes == null || tribes.isEmpty()) return;
        new KnownTribesDialog(parent, List.copyOf(tribes), onInteraction).setVisible(true);
    }

    private JPanel createContent() {
        JPanel root = new JPanel(new BorderLayout(16, 16));
        root.setBorder(BorderFactory.createEmptyBorder(18, 20, 16, 20));
        JLabel title = new JLabel("Known Neutral Tribes");
        title.setFont(new Font("Serif", Font.BOLD, 23));
        root.add(title, BorderLayout.NORTH);

        tribeList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tribeList.setFixedCellHeight(48);
        tribeList.setCellRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                          boolean selected, boolean focused) {
                JLabel label = (JLabel) super.getListCellRendererComponent(
                        list, value, index, selected, focused);
                Tribe tribe = (Tribe) value;
                label.setText(tribe.getName() + "  ·  " + tribe.getRelationStatus().getDisplayName()
                        + "  " + tribe.getRelationScore());
                label.setBorder(BorderFactory.createEmptyBorder(4, 9, 4, 9));
                return label;
            }
        });
        tribeList.addListSelectionListener(event -> {
            if (!event.getValueIsAdjusting()) refreshDetails();
        });

        details.setEditable(false);
        details.setLineWrap(true);
        details.setWrapStyleWord(true);
        details.setOpaque(false);
        details.setFont(details.getFont().deriveFont(15f));
        details.setBorder(BorderFactory.createEmptyBorder(12, 14, 12, 14));
        JPanel center = new JPanel(new GridLayout(1, 2, 16, 0));
        center.add(new JScrollPane(tribeList));
        JScrollPane detailScroll = new JScrollPane(details);
        detailScroll.setBorder(BorderFactory.createTitledBorder("Selected tribe"));
        center.add(detailScroll);
        root.add(center, BorderLayout.CENTER);

        interact.setToolTipText("Open gifts, trade, missions, war, peace, and alliance actions.");
        interact.addActionListener(event -> {
            Tribe selected = tribeList.getSelectedValue();
            if (selected == null) return;
            dispose();
            onInteraction.accept(selected);
        });
        JButton close = new JButton("Close");
        close.addActionListener(event -> dispose());
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        actions.add(close);
        actions.add(interact);
        root.add(actions, BorderLayout.SOUTH);
        return root;
    }

    private void refreshDetails() {
        Tribe tribe = tribeList.getSelectedValue();
        interact.setEnabled(tribe != null);
        if (tribe == null) {
            details.setText("");
            interact.setToolTipText("Select a tribe first.");
            return;
        }
        TribeMission mission = tribe.getMission().orElse(null);
        String missionText = mission == null
                ? "No mission available"
                : mission.getType().getTitle() + " — " + mission.getStatus().getDisplayName();
        details.setText("Type: " + tribe.getType().getDisplayName()
                + "\n\nRelation: " + tribe.getRelationStatus().getDisplayName()
                + " (" + tribe.getRelationScore() + ")"
                + "\n\nCamp: Hex " + tribe.getCampHex().getRow() + ", " + tribe.getCampHex().getCol()
                + "\nCamp HP: " + tribe.getCamp().getHitPoints() + " / " + tribe.getCamp().getMaxHitPoints()
                + "\n\nMission: " + missionText
                + "\n\nAlliance benefit: " + tribe.getType().getAllianceBenefit());
        details.setCaretPosition(0);
        interact.setToolTipText("Open gifts, trade, missions, war, peace, and alliance actions.");
    }
}
