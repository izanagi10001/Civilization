package view.combat;

import model.combat.CombatDiceComparison;
import model.combat.CombatDieRoll;
import model.combat.CombatResult;
import model.combat.CombatSide;
import model.combat.CombatTargetType;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.util.List;

public final class CombatResultDialog {
    private CombatResultDialog() {
    }

    public static void open(Component parent, CombatResult result) {
        JDialog dialog = new JDialog(SwingUtilities.getWindowAncestor(parent), "Combat Result",
                JDialog.ModalityType.APPLICATION_MODAL);
        JPanel root = new JPanel(new BorderLayout(0, 14));
        root.setBorder(BorderFactory.createEmptyBorder(18, 20, 16, 20));
        JLabel heading = new JLabel("<html><div style='width:560px;text-align:center'>"
                + escape(result.message()) + "</div></html>", SwingConstants.CENTER);
        heading.setFont(new Font("Serif", Font.BOLD, 19));
        root.add(heading, BorderLayout.NORTH);

        JPanel content = new JPanel();
        content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));
        if (result.targetType() == CombatTargetType.UNIT_STACK) {
            content.add(diceSection("Attacker dice", result.attackerRolls(), new Color(45, 125, 190)));
            content.add(Box.createVerticalStrut(10));
            content.add(diceSection("Defender dice", result.defenderRolls(), new Color(185, 75, 65)));
            content.add(Box.createVerticalStrut(12));
            content.add(comparisonSection(result.comparisons()));
            content.add(Box.createVerticalStrut(12));
            content.add(summaryGrid(List.of(
                    "Hits on attacker", Integer.toString(result.attackerHitsTaken()),
                    "Hits on defender", Integer.toString(result.defenderHitsTaken()),
                    "Defeated units", Integer.toString(result.defeatedUnitIds().size()),
                    "Distance", Integer.toString(result.distance())
            )));
        } else if (result.targetType() == CombatTargetType.CIVILIAN) {
            content.add(summaryGrid(List.of("Target", "Civilian", "HP damage", Integer.toString(result.defenderHitsTaken()),
                    "Defeated units", Integer.toString(result.defeatedUnitIds().size()),
                    "AP spent", "1 per attacking unit")));
        } else {
            content.add(summaryGrid(List.of(
                    "Target", displayName(result.targetType()),
                    "Distance", Integer.toString(result.distance()),
                    "Structure damage", Integer.toString(result.structureDamage()),
                    "Destroyed", result.structureDestroyed() ? "Yes" : "No"
            )));
        }
        JScrollPane scrollPane = new JScrollPane(content);
        scrollPane.setBorder(null);
        scrollPane.getVerticalScrollBar().setUnitIncrement(18);
        root.add(scrollPane, BorderLayout.CENTER);

        JButton close = new JButton("Continue");
        close.addActionListener(event -> dialog.dispose());
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        actions.add(close);
        root.add(actions, BorderLayout.SOUTH);
        dialog.setContentPane(root);
        dialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
        dialog.setSize(new Dimension(680, 540));
        dialog.setLocationRelativeTo(parent);
        dialog.setVisible(true);
    }

    private static JPanel diceSection(String title, List<CombatDieRoll> rolls, Color color) {
        JPanel section = new JPanel(new BorderLayout(8, 8));
        section.setBorder(BorderFactory.createTitledBorder(title));
        JPanel dice = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 6));
        if (rolls.isEmpty()) dice.add(new JLabel("No dice rolled"));
        for (CombatDieRoll roll : rolls) dice.add(dieChip(roll, color));
        section.add(dice, BorderLayout.CENTER);
        section.setMaximumSize(new Dimension(Integer.MAX_VALUE, 105));
        return section;
    }

    private static JLabel dieChip(CombatDieRoll roll, Color color) {
        String modifier = roll.modifier() == 0 ? "" : " +" + roll.modifier();
        JLabel die = new JLabel("<html><center>" + displayName(roll.unitKind()) + "<br><b>"
                + roll.naturalValue() + modifier + " = " + roll.value() + "</b></center></html>",
                SwingConstants.CENTER);
        die.setOpaque(true);
        die.setBackground(new Color(color.getRed(), color.getGreen(), color.getBlue(), 45));
        die.setForeground(color.darker());
        die.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(color, 2),
                BorderFactory.createEmptyBorder(7, 10, 7, 10)));
        die.setPreferredSize(new Dimension(118, 58));
        return die;
    }

    private static JPanel comparisonSection(List<CombatDiceComparison> comparisons) {
        JPanel section = new JPanel();
        section.setLayout(new BoxLayout(section, BoxLayout.Y_AXIS));
        section.setBorder(BorderFactory.createTitledBorder("Ordered comparisons"));
        if (comparisons.isEmpty()) section.add(new JLabel("No paired dice were available."));
        for (int index = 0; index < comparisons.size(); index++) {
            CombatDiceComparison comparison = comparisons.get(index);
            String symbol = comparison.winner() == CombatSide.ATTACKER ? ">" : "≤";
            String outcome = comparison.winner() == CombatSide.ATTACKER
                    ? "Attacker wins this die"
                    : "Defender wins this die · ties favor defense";
            JLabel row = new JLabel((index + 1) + ".  " + comparison.attackerRoll().value() + " " + symbol + " "
                    + comparison.defenderRoll().value() + "   " + outcome);
            row.setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 8));
            section.add(row);
        }
        section.setMaximumSize(new Dimension(Integer.MAX_VALUE, 150));
        return section;
    }

    private static JPanel summaryGrid(List<String> entries) {
        JPanel summary = new JPanel(new GridLayout(0, 2, 10, 8));
        summary.setBorder(BorderFactory.createTitledBorder("Outcome"));
        for (int index = 0; index < entries.size(); index += 2) {
            JLabel key = new JLabel(entries.get(index));
            key.setFont(key.getFont().deriveFont(Font.BOLD));
            summary.add(key);
            summary.add(new JLabel(entries.get(index + 1)));
        }
        summary.setMaximumSize(new Dimension(Integer.MAX_VALUE, 145));
        return summary;
    }

    private static String displayName(Enum<?> value) {
        String[] words = value.name().toLowerCase().split("_");
        StringBuilder result = new StringBuilder();
        for (String word : words) {
            if (!result.isEmpty()) result.append(' ');
            result.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        }
        return result.toString();
    }

    private static String escape(String value) {
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
