package view.multiplayer;

import client.controller.MatchUiActions;
import client.match.MatchViewState;
import client.match.RemoteApothecaryState;
import client.match.RemoteItemState;
import client.match.RemoteUnitState;
import client.network.SendReceipt;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTextArea;
import javax.swing.SpinnerNumberModel;
import java.awt.BorderLayout;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.stream.Collectors;

public final class ApothecaryPanel extends JPanel {
    private final ProductionActionPanel construction;
    private final ProductionActionPanel production;
    private final JTextArea summary = ProductionActionPanel.textArea();
    private final JTextArea inventory = ProductionActionPanel.textArea();
    private final JComboBox<ItemChoice> itemChoice = new JComboBox<>();
    private final JComboBox<UnitChoice> unitChoice = new JComboBox<>();
    private final JSpinner targetRow = new JSpinner(new SpinnerNumberModel(0, 0, 999, 1));
    private final JSpinner targetColumn = new JSpinner(new SpinnerNumberModel(0, 0, 999, 1));
    private final JButton useItem = new JButton("Use selected item");
    private final MatchUiActions actions;
    private final Consumer<SendReceipt> submit;
    private boolean localTurn;

    public ApothecaryPanel(MatchUiActions actions, Consumer<SendReceipt> submit) {
        this.actions = Objects.requireNonNull(actions, "actions");
        this.submit = Objects.requireNonNull(submit, "submit");
        construction = new ProductionActionPanel("Construct an Apothecary", "Build", actions, submit);
        production = new ProductionActionPanel("Choose an item and Apothecary", "Queue", actions, submit);
        setLayout(new BorderLayout());
        setBackground(MultiplayerTheme.SURFACE);
        JPanel contents = new JPanel();
        contents.setLayout(new BoxLayout(contents, BoxLayout.Y_AXIS));
        contents.setBackground(MultiplayerTheme.SURFACE);
        contents.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        contents.add(summary);
        contents.add(construction);
        contents.add(production);
        contents.add(inventory);
        JPanel itemControls = new JPanel();
        itemControls.setBackground(MultiplayerTheme.SURFACE);
        itemControls.add(new JLabel("Item"));
        itemControls.add(itemChoice);
        itemControls.add(new JLabel("Unit"));
        itemControls.add(unitChoice);
        itemControls.add(new JLabel("Target row/column (Teleport)"));
        itemControls.add(targetRow);
        itemControls.add(targetColumn);
        contents.add(itemControls);
        useItem.addActionListener(event -> useSelectedItem());
        itemChoice.addActionListener(event -> updateUseAvailability());
        unitChoice.addActionListener(event -> updateUseAvailability());
        contents.add(useItem);
        JScrollPane scroll = new JScrollPane(contents);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        add(scroll, BorderLayout.CENTER);
    }

    public void render(MatchViewState state) {
        Objects.requireNonNull(state, "state");
        var data = state.production();
        construction.render(data.apothecaryOptions().stream()
                .filter(option -> option.action().equals("BUILD_APOTHECARY")).toList(), state.localTurn());
        production.render(data.apothecaryOptions().stream()
                .filter(option -> option.action().equals("QUEUE_ITEM")).toList(), state.localTurn());
        summary.setText("Town Hall level " + data.townHallLevel()
                + "\nBuild on an empty Plains hex inside your territory. Use the Economy tab to upgrade your Town Hall."
                + "\nEach Apothecary has its own one-turn queue, independent of units and research."
                + (data.apothecaries().isEmpty() ? "\nNo Apothecaries built yet." : "\n"
                + data.apothecaries().stream().map(ApothecaryPanel::queueSummary)
                .collect(Collectors.joining("\n"))));
        String items = data.items().stream().collect(Collectors.groupingBy(
                        client.match.RemoteItemState::type, java.util.TreeMap::new, Collectors.counting()))
                .entrySet().stream().map(entry -> entry.getKey() + " × " + entry.getValue())
                .collect(Collectors.joining("\n"));
        inventory.setText("YOUR ITEM INVENTORY\n" + (items.isEmpty() ? "No items yet." : items));
        localTurn = state.localTurn();
        String selectedItem = itemChoice.getSelectedItem() instanceof ItemChoice choice ? choice.id() : "";
        String selectedUnit = unitChoice.getSelectedItem() instanceof UnitChoice choice ? choice.id() : "";
        itemChoice.removeAllItems();
        data.items().forEach(item -> itemChoice.addItem(new ItemChoice(item.id(), item.type())));
        unitChoice.removeAllItems();
        state.units().stream().filter(unit -> unit.ownedBy(state.localPlayerId()))
                .forEach(unit -> unitChoice.addItem(new UnitChoice(unit.id(), unit.type())));
        selectItemChoice(selectedItem);
        selectUnitChoice(selectedUnit);
        targetRow.setModel(new SpinnerNumberModel(Math.min((int) targetRow.getValue(),
                Math.max(0, state.mapHeight() - 1)), 0, Math.max(0, state.mapHeight() - 1), 1));
        targetColumn.setModel(new SpinnerNumberModel(Math.min((int) targetColumn.getValue(),
                Math.max(0, state.mapWidth() - 1)), 0, Math.max(0, state.mapWidth() - 1), 1));
        updateUseAvailability();
    }

    public boolean isBuildEnabled() { return construction.isActionEnabled(); }
    public boolean isQueueEnabled() { return production.isActionEnabled(); }
    public boolean isUseEnabled() { return useItem.isEnabled(); }
    public String displayedInventory() { return inventory.getText(); }
    public String displayedBuildReason() { return construction.displayedExplanation(); }
    public void selectBuilder(String builderId) { construction.select(builderId, ""); }
    public void selectItem(String buildingId, String itemType) { production.select(buildingId, itemType); }
    public void clickBuild() { construction.clickAction(); }
    public void clickQueue() { production.clickAction(); }
    public void clickUse() { useItem.doClick(); }
    public void selectUseItem(String itemId) { selectItemChoice(itemId); updateUseAvailability(); }
    public void selectUseUnit(String unitId) { selectUnitChoice(unitId); updateUseAvailability(); }
    public void selectTeleportTarget(int row, int column) { targetRow.setValue(row); targetColumn.setValue(column); }

    private void useSelectedItem() {
        if (!isUseEnabled()) return;
        ItemChoice item = (ItemChoice) itemChoice.getSelectedItem();
        UnitChoice unit = (UnitChoice) unitChoice.getSelectedItem();
        submit.accept(actions.useItem(item.id(), unit.id(), (int) targetRow.getValue(),
                (int) targetColumn.getValue()));
    }

    private void updateUseAvailability() {
        useItem.setEnabled(localTurn && itemChoice.getSelectedItem() != null && unitChoice.getSelectedItem() != null);
        useItem.setToolTipText(localTurn ? "One item per unit per turn; item use costs no AP."
                : "Items can only be used during your turn.");
    }

    private void selectItemChoice(String id) {
        for (int i = 0; i < itemChoice.getItemCount(); i++)
            if (itemChoice.getItemAt(i).id().equals(id)) itemChoice.setSelectedIndex(i);
    }

    private void selectUnitChoice(String id) {
        for (int i = 0; i < unitChoice.getItemCount(); i++)
            if (unitChoice.getItemAt(i).id().equals(id)) unitChoice.setSelectedIndex(i);
    }

    private static String queueSummary(RemoteApothecaryState apothecary) {
        return "Apothecary (" + apothecary.row() + ", " + apothecary.column() + "): "
                + (apothecary.queuedType().isBlank() ? "Idle"
                : apothecary.queuedType() + " • " + apothecary.turnsRemaining() + " turn remaining")
                + (apothecary.operational() ? "" : " • Temporarily disabled");
    }

    private record ItemChoice(String id, String type) {
        @Override public String toString() { return type; }
    }

    private record UnitChoice(String id, String type) {
        @Override public String toString() { return type + " • " + id.substring(0, Math.min(8, id.length())); }
    }
}
