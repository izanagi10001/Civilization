package view.trade;

import controller.trade.TradeAvailability;
import controller.trade.TradeController;
import model.buildings.Bazaar;
import model.buildings.TradingPost;
import model.entity.EntityId;
import model.resources.ResourceType;
import model.trade.BazaarTradeTier;
import model.trade.TradeOffer;
import model.trade.TradeQuote;
import model.trade.TradeResult;
import model.tribe.Tribe;

import javax.swing.*;
import javax.swing.event.ChangeListener;
import java.awt.*;
import java.awt.event.ActionListener;
import java.util.Objects;

public final class TradeDialog extends JDialog {
    private final TradeController controller;
    private final EntityId targetId;
    private final TargetKind targetKind;
    private final Runnable onTradeCompleted;
    private final JComboBox<ResourceType> offeredResource;
    private final JComboBox<ResourceType> requestedResource;
    private final JComboBox<BazaarTradeTier> bazaarTier;
    private final JSpinner offeredAmount;
    private final JLabel quoteLabel;
    private final JButton tradeButton;

    private TradeDialog(Component parent, TradeController controller, EntityId targetId, TargetKind targetKind,
                        String title, Runnable onTradeCompleted) {
        super(SwingUtilities.getWindowAncestor(parent), title, ModalityType.APPLICATION_MODAL);
        this.controller = Objects.requireNonNull(controller, "controller");
        this.targetId = Objects.requireNonNull(targetId, "targetId");
        this.targetKind = Objects.requireNonNull(targetKind, "targetKind");
        this.onTradeCompleted = Objects.requireNonNull(onTradeCompleted, "onTradeCompleted");
        this.offeredResource = new JComboBox<>(offeredResources());
        this.requestedResource = new JComboBox<>(requestedResources());
        selectDistinctDefaultResources();
        this.bazaarTier = new JComboBox<>(BazaarTradeTier.values());
        this.offeredAmount = new JSpinner(new SpinnerNumberModel(10, 1, 10_000, 1));
        this.quoteLabel = new JLabel(" ");
        this.tradeButton = new JButton("Complete Trade");
        configureLayout();
        installListeners();
        refreshQuote();
        pack();
        setMinimumSize(new Dimension(520, getHeight()));
        setLocationRelativeTo(parent);
    }

    public static void openBazaar(Component parent, TradeController controller, Bazaar bazaar,
                                  Runnable onTradeCompleted) {
        if (parent == null || controller == null || bazaar == null) return;
        new TradeDialog(parent, controller, bazaar.getId(), TargetKind.BAZAAR, "Bazaar Trade",
                onTradeCompleted).setVisible(true);
    }

    public static void openTradingPost(Component parent, TradeController controller, TradingPost post,
                                       Runnable onTradeCompleted) {
        if (parent == null || controller == null || post == null) return;
        new TradeDialog(parent, controller, post.getId(), TargetKind.TRADING_POST, "Trading Post Trade",
                onTradeCompleted).setVisible(true);
    }

    public static void openTribe(Component parent, TradeController controller, Tribe tribe,
                                 Runnable onTradeCompleted) {
        if (parent == null || controller == null || tribe == null) return;
        new TradeDialog(parent, controller, tribe.getId(), TargetKind.TRIBE, tribe.getName() + " Trade",
                onTradeCompleted).setVisible(true);
    }

    private void configureLayout() {
        JPanel form = new JPanel(new GridBagLayout());
        form.setBorder(BorderFactory.createEmptyBorder(18, 22, 18, 22));
        GridBagConstraints constraints = new GridBagConstraints();
        constraints.insets = new Insets(5, 6, 5, 6);
        constraints.fill = GridBagConstraints.HORIZONTAL;
        constraints.weightx = 1;
        int row = 0;
        if (targetKind == TargetKind.BAZAAR) {
            addRow(form, constraints, row++, "Trade level", bazaarTier);
            offeredAmount.setEnabled(false);
        }
        addRow(form, constraints, row++, "Offer", offeredResource);
        addRow(form, constraints, row++, "Offer amount", offeredAmount);
        addRow(form, constraints, row++, "Receive", requestedResource);
        constraints.gridx = 0;
        constraints.gridy = row++;
        constraints.gridwidth = 2;
        quoteLabel.setBorder(BorderFactory.createEmptyBorder(10, 0, 10, 0));
        form.add(quoteLabel, constraints);
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        JButton cancel = new JButton("Cancel");
        cancel.addActionListener(event -> dispose());
        buttons.add(cancel);
        buttons.add(tradeButton);
        constraints.gridy = row;
        form.add(buttons, constraints);
        setContentPane(form);
        getRootPane().setDefaultButton(tradeButton);
    }

    private void installListeners() {
        ActionListener selectionListener = event -> refreshQuote();
        ChangeListener amountListener = event -> refreshQuote();
        offeredResource.addActionListener(selectionListener);
        requestedResource.addActionListener(selectionListener);
        bazaarTier.addActionListener(event -> {
            BazaarTradeTier tier = (BazaarTradeTier) bazaarTier.getSelectedItem();
            if (tier != null) offeredAmount.setValue(tier.getOfferedAmount());
            refreshQuote();
        });
        offeredAmount.addChangeListener(amountListener);
        tradeButton.addActionListener(event -> completeTrade());
        if (targetKind == TargetKind.BAZAAR) {
            BazaarTradeTier tier = (BazaarTradeTier) bazaarTier.getSelectedItem();
            if (tier != null) offeredAmount.setValue(tier.getOfferedAmount());
        }
    }

    private void refreshQuote() {
        TradeAvailability availability = availability();
        if (!availability.available()) {
            showUnavailable(availability.message());
            return;
        }
        TradeResult result = preview();
        if (!result.successful()) {
            showUnavailable(result.message());
            return;
        }
        TradeQuote quote = result.quote();
        quoteLabel.setText("<html>Receive <b>" + quote.receivedAmount() + " "
                + quote.requestedResource() + "</b> at " + quote.effectiveRatePercent() + "%</html>");
        quoteLabel.setToolTipText("Base rate: " + quote.baseRatePercent() + "%");
        tradeButton.setEnabled(true);
        tradeButton.setToolTipText("This exchange is immediate and cannot be undone.");
    }

    private void showUnavailable(String reason) {
        quoteLabel.setText("<html><font color='#B3261E'>" + reason + "</font></html>");
        quoteLabel.setToolTipText(reason);
        tradeButton.setEnabled(false);
        tradeButton.setToolTipText(reason);
    }

    private void completeTrade() {
        TradeResult result = execute();
        JOptionPane.showMessageDialog(this, result.message(), result.successful() ? "Trade Complete" : "Trade Unavailable",
                result.successful() ? JOptionPane.INFORMATION_MESSAGE : JOptionPane.WARNING_MESSAGE);
        if (!result.successful()) {
            refreshQuote();
            return;
        }
        onTradeCompleted.run();
        dispose();
    }

    private TradeAvailability availability() {
        return switch (targetKind) {
            case BAZAAR -> controller.getBazaarAvailability(targetId);
            case TRADING_POST -> controller.getTradingPostAvailability(targetId);
            case TRIBE -> controller.getTribeAvailability(targetId);
        };
    }

    private TradeResult preview() {
        return switch (targetKind) {
            case BAZAAR -> controller.previewBazaar(targetId, selectedTier(), selectedOffer());
            case TRADING_POST -> controller.previewTradingPost(targetId, selectedOffer());
            case TRIBE -> controller.previewTribe(targetId, selectedOffer());
        };
    }

    private TradeResult execute() {
        return switch (targetKind) {
            case BAZAAR -> controller.tradeAtBazaar(targetId, selectedTier(), selectedOffer());
            case TRADING_POST -> controller.tradeAtTradingPost(targetId, selectedOffer());
            case TRIBE -> controller.tradeWithTribe(targetId, selectedOffer());
        };
    }

    private BazaarTradeTier selectedTier() {
        return (BazaarTradeTier) bazaarTier.getSelectedItem();
    }

    private TradeOffer selectedOffer() {
        return new TradeOffer((ResourceType) offeredResource.getSelectedItem(),
                (ResourceType) requestedResource.getSelectedItem(), (Integer) offeredAmount.getValue());
    }

    private void selectDistinctDefaultResources() {
        ResourceType requested = (ResourceType) requestedResource.getSelectedItem();
        if (requested == null) return;
        for (int index = 0; index < offeredResource.getItemCount(); index++) {
            if (offeredResource.getItemAt(index) != requested) {
                offeredResource.setSelectedIndex(index);
                return;
            }
        }
    }

    private static void addRow(JPanel panel, GridBagConstraints constraints, int row,
                               String label, JComponent component) {
        constraints.gridy = row;
        constraints.gridwidth = 1;
        constraints.gridx = 0;
        constraints.weightx = 0;
        panel.add(new JLabel(label), constraints);
        constraints.gridx = 1;
        constraints.weightx = 1;
        panel.add(component, constraints);
    }

    private ResourceType[] offeredResources() {
        return switch (targetKind) {
            case BAZAAR -> controller.getBazaarOfferedResources(BazaarTradeTier.LEVEL_ONE)
                    .toArray(ResourceType[]::new);
            case TRADING_POST -> controller.getTradingPostOfferedResources().toArray(ResourceType[]::new);
            case TRIBE -> controller.getTribeOfferedResources(targetId).toArray(ResourceType[]::new);
        };
    }

    private ResourceType[] requestedResources() {
        return switch (targetKind) {
            case BAZAAR -> controller.getBazaarRequestedResources(BazaarTradeTier.LEVEL_ONE)
                    .toArray(ResourceType[]::new);
            case TRADING_POST -> controller.getTradingPostRequestedResources().toArray(ResourceType[]::new);
            case TRIBE -> controller.getTribeRequestedResources(targetId).toArray(ResourceType[]::new);
        };
    }

    private enum TargetKind {
        BAZAAR,
        TRADING_POST,
        TRIBE
    }
}
