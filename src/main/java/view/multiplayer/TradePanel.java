package view.multiplayer;

import client.controller.MatchUiActions;
import client.match.MatchViewState;
import client.match.RemotePlayerState;
import client.match.RemoteTradeOffer;
import client.network.SendReceipt;

import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JSpinner;
import javax.swing.SpinnerNumberModel;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.stream.Collectors;

public final class TradePanel extends JPanel {
    private static final List<String> RESOURCES = List.of("FOOD", "WOOD", "STONE", "IRON");
    private final MatchUiActions actions;
    private final Consumer<SendReceipt> receiptHandler;
    private final JLabel treasury = new JLabel("Waiting for trade state");
    private final JComboBox<RemotePlayerState> target = new JComboBox<>();
    private final Map<String, JSpinner> offered = new LinkedHashMap<>();
    private final Map<String, JSpinner> requested = new LinkedHashMap<>();
    private final JButton createOffer = new JButton("Send Trade Offer");
    private final JComboBox<RemoteTradeOffer> inbox = new JComboBox<>();
    private final JButton accept = new JButton("Accept");
    private final JButton reject = new JButton("Reject");
    private final JComboBox<RemoteTradeOffer> outbox = new JComboBox<>();
    private final JButton cancel = new JButton("Cancel Offer");
    private MatchViewState state;

    public TradePanel(MatchUiActions actions, Consumer<SendReceipt> receiptHandler) {
        this.actions = Objects.requireNonNull(actions, "actions");
        this.receiptHandler = Objects.requireNonNull(receiptHandler, "receiptHandler");
        setLayout(new BorderLayout(8, 8));
        setBackground(MultiplayerTheme.SURFACE);
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        add(header(), BorderLayout.NORTH);
        add(resourceEditor(), BorderLayout.CENTER);
        add(offerLists(), BorderLayout.SOUTH);
        configureActions();
        updateControls();
    }

    public void render(MatchViewState next) {
        state = Objects.requireNonNull(next, "next");
        treasury.setText("Available  " + summarize(state.resources()) + "   |   Reserved  "
                + summarize(state.reservedResources()));
        rebuildTargets();
        rebuildOffers();
        updateControls();
    }

    public boolean isCreateOfferEnabled() {
        return createOffer.isEnabled();
    }

    public boolean isAcceptEnabled() {
        return accept.isEnabled();
    }

    public boolean isRejectEnabled() {
        return reject.isEnabled();
    }

    public boolean isCancelEnabled() {
        return cancel.isEnabled();
    }

    public void selectTarget(String playerId) {
        for (int index = 0; index < target.getItemCount(); index++) {
            if (target.getItemAt(index).id().equals(playerId)) {
                target.setSelectedIndex(index);
                return;
            }
        }
    }

    public void selectInboxOffer(String offerId) {
        selectOffer(inbox, offerId);
    }

    public void selectOutboxOffer(String offerId) {
        selectOffer(outbox, offerId);
    }

    public void setTradeAmount(boolean isOffered, String resource, int amount) {
        Map<String, JSpinner> controls = isOffered ? offered : requested;
        JSpinner spinner = controls.get(Objects.requireNonNull(resource, "resource"));
        if (spinner == null) throw new IllegalArgumentException("unknown trade resource");
        spinner.setValue(amount);
    }

    public void clickCreateOffer() {
        createOffer.doClick();
    }

    public void clickAccept() {
        accept.doClick();
    }

    private JPanel header() {
        JPanel panel = new JPanel(new BorderLayout(6, 6));
        panel.setOpaque(false);
        JLabel title = new JLabel("PLAYER TRADE");
        title.setForeground(MultiplayerTheme.GOLD);
        title.setFont(MultiplayerTheme.titleFont(17));
        treasury.setForeground(MultiplayerTheme.MUTED);
        treasury.setFont(MultiplayerTheme.bodyFont(Font.PLAIN, 10));
        target.setRenderer(new PlayerRenderer());
        panel.add(title, BorderLayout.NORTH);
        panel.add(treasury, BorderLayout.CENTER);
        panel.add(target, BorderLayout.SOUTH);
        return panel;
    }

    private JPanel resourceEditor() {
        JPanel panel = new JPanel(new GridLayout(RESOURCES.size() + 1, 3, 5, 5));
        panel.setOpaque(false);
        panel.setBorder(BorderFactory.createTitledBorder(
                BorderFactory.createLineBorder(MultiplayerTheme.SURFACE_LIGHT),
                "Terms", 0, 0, MultiplayerTheme.bodyFont(Font.BOLD, 12), MultiplayerTheme.TEXT));
        panel.add(tableLabel("Resource"));
        panel.add(tableLabel("You offer"));
        panel.add(tableLabel("You request"));
        for (String resource : RESOURCES) {
            JLabel label = new JLabel(resource);
            label.setForeground(MultiplayerTheme.TEXT);
            panel.add(label);
            JSpinner offerInput = amountSpinner();
            JSpinner requestInput = amountSpinner();
            offered.put(resource, offerInput);
            requested.put(resource, requestInput);
            panel.add(offerInput);
            panel.add(requestInput);
        }
        return panel;
    }

    private JPanel offerLists() {
        JPanel panel = new JPanel(new GridLayout(3, 1, 4, 4));
        panel.setOpaque(false);
        panel.add(buttonRow(createOffer));
        inbox.setRenderer(new OfferRenderer(true));
        outbox.setRenderer(new OfferRenderer(false));
        panel.add(offerRow("Inbox", inbox, accept, reject));
        panel.add(offerRow("Outbox", outbox, cancel));
        return panel;
    }

    private void configureActions() {
        target.addActionListener(event -> updateControls());
        inbox.addActionListener(event -> updateControls());
        outbox.addActionListener(event -> updateControls());
        createOffer.addActionListener(event -> {
            RemotePlayerState player = selectedTarget();
            if (player != null) receiptHandler.accept(actions.createTradeOffer(
                    player.id(), amounts(offered), amounts(requested)));
        });
        accept.addActionListener(event -> withOffer(inbox,
                offer -> receiptHandler.accept(actions.acceptTradeOffer(offer.id()))));
        reject.addActionListener(event -> withOffer(inbox,
                offer -> receiptHandler.accept(actions.rejectTradeOffer(offer.id()))));
        cancel.addActionListener(event -> withOffer(outbox,
                offer -> receiptHandler.accept(actions.cancelTradeOffer(offer.id()))));
    }

    private void rebuildTargets() {
        String selected = selectedTarget() == null ? "" : selectedTarget().id();
        target.removeAllItems();
        state.players().stream().filter(player -> !player.id().equals(state.localPlayerId()))
                .forEach(target::addItem);
        selectTarget(selected);
    }

    private void rebuildOffers() {
        String selectedInbox = selectedOffer(inbox) == null ? "" : selectedOffer(inbox).id();
        String selectedOutbox = selectedOffer(outbox) == null ? "" : selectedOffer(outbox).id();
        inbox.removeAllItems();
        outbox.removeAllItems();
        state.tradeOffers().stream().filter(offer -> offer.incomingFor(state.localPlayerId()))
                .forEach(inbox::addItem);
        state.tradeOffers().stream().filter(offer -> offer.outgoingFor(state.localPlayerId()))
                .forEach(outbox::addItem);
        selectOffer(inbox, selectedInbox);
        selectOffer(outbox, selectedOutbox);
    }

    private void updateControls() {
        RemotePlayerState player = selectedTarget();
        boolean localTurn = state != null && state.localTurn();
        boolean enemy = player != null && "ENEMY".equals(player.relation());
        Map<String, Integer> offeredAmounts = amounts(offered);
        Map<String, Integer> requestedAmounts = amounts(requested);
        boolean hasTerms = !offeredAmounts.isEmpty() && !requestedAmounts.isEmpty();
        boolean overlap = offeredAmounts.keySet().stream().anyMatch(requestedAmounts::containsKey);
        createOffer.setEnabled(localTurn && player != null && !enemy && hasTerms && !overlap);
        accept.setEnabled(localTurn && selectedOffer(inbox) != null);
        reject.setEnabled(localTurn && selectedOffer(inbox) != null);
        cancel.setEnabled(localTurn && selectedOffer(outbox) != null);
        String tooltip = !localTurn ? "Trade actions are available during your turn"
                : enemy ? "You cannot trade with an enemy"
                : !hasTerms ? "Enter at least one offered and one requested resource"
                : overlap ? "The same resource cannot appear on both sides"
                : "Resources you offer will be reserved by the server";
        createOffer.setToolTipText(tooltip);
        accept.setToolTipText(localTurn ? "The server will validate resources and capacity"
                : "Trade offers can be answered during your turn");
        reject.setToolTipText(localTurn ? "Reject and release the sender's reservation"
                : "Trade offers can be answered during your turn");
        cancel.setToolTipText(localTurn ? "Cancel and release your reserved resources"
                : "Trade offers can be cancelled during your turn");
    }

    private static JSpinner amountSpinner() {
        JSpinner spinner = new JSpinner(new SpinnerNumberModel(0, 0, 999_999, 1));
        spinner.addChangeListener(event -> {
            Component component = spinner.getParent();
            while (component != null && !(component instanceof TradePanel)) component = component.getParent();
            if (component instanceof TradePanel panel) panel.updateControls();
        });
        return spinner;
    }

    private static JLabel tableLabel(String text) {
        JLabel label = new JLabel(text);
        label.setForeground(MultiplayerTheme.MUTED);
        label.setFont(MultiplayerTheme.bodyFont(Font.BOLD, 11));
        return label;
    }

    private static Map<String, Integer> amounts(Map<String, JSpinner> controls) {
        LinkedHashMap<String, Integer> result = new LinkedHashMap<>();
        controls.forEach((resource, spinner) -> {
            int amount = (Integer) spinner.getValue();
            if (amount > 0) result.put(resource, amount);
        });
        return Map.copyOf(result);
    }

    private static JPanel offerRow(String title, JComboBox<RemoteTradeOffer> offers, JButton... buttons) {
        JPanel row = new JPanel(new BorderLayout(5, 0));
        row.setOpaque(false);
        JLabel label = new JLabel(title);
        label.setForeground(MultiplayerTheme.MUTED);
        row.add(label, BorderLayout.WEST);
        row.add(offers, BorderLayout.CENTER);
        JPanel controls = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
        controls.setOpaque(false);
        for (JButton button : buttons) controls.add(button);
        row.add(controls, BorderLayout.EAST);
        return row;
    }

    private static JPanel buttonRow(JButton button) {
        JPanel row = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
        row.setOpaque(false);
        row.add(button);
        return row;
    }

    private RemotePlayerState selectedTarget() {
        return target.getSelectedItem() instanceof RemotePlayerState player ? player : null;
    }

    private static RemoteTradeOffer selectedOffer(JComboBox<RemoteTradeOffer> offers) {
        return offers.getSelectedItem() instanceof RemoteTradeOffer offer ? offer : null;
    }

    private static void selectOffer(JComboBox<RemoteTradeOffer> offers, String offerId) {
        for (int index = 0; index < offers.getItemCount(); index++) {
            if (offers.getItemAt(index).id().equals(offerId)) {
                offers.setSelectedIndex(index);
                return;
            }
        }
    }

    private static void withOffer(
            JComboBox<RemoteTradeOffer> offers,
            Consumer<RemoteTradeOffer> action
    ) {
        RemoteTradeOffer offer = selectedOffer(offers);
        if (offer != null) action.accept(offer);
    }

    private static String summarize(Map<String, Integer> resources) {
        return RESOURCES.stream().map(type -> type.charAt(0) + ":" + resources.getOrDefault(type, 0))
                .collect(Collectors.joining("  "));
    }

    private static final class PlayerRenderer extends DefaultListCellRenderer {
        @Override
        public Component getListCellRendererComponent(
                JList<?> list,
                Object value,
                int index,
                boolean selected,
                boolean focused
        ) {
            JLabel label = (JLabel) super.getListCellRendererComponent(
                    list, value, index, selected, focused);
            if (value instanceof RemotePlayerState player) {
                label.setText(player.username() + " — " + player.relation());
                label.setForeground("ENEMY".equals(player.relation())
                        ? MultiplayerTheme.DANGER : MultiplayerTheme.TEXT);
            }
            return label;
        }
    }

    private static final class OfferRenderer extends DefaultListCellRenderer {
        private final boolean incoming;

        private OfferRenderer(boolean incoming) {
            this.incoming = incoming;
        }

        @Override
        public Component getListCellRendererComponent(
                JList<?> list,
                Object value,
                int index,
                boolean selected,
                boolean focused
        ) {
            JLabel label = (JLabel) super.getListCellRendererComponent(
                    list, value, index, selected, focused);
            if (value instanceof RemoteTradeOffer offer) {
                label.setText((incoming ? offer.requesterUsername() : offer.recipientUsername())
                        + " • " + offer.summary());
            }
            return label;
        }
    }
}
