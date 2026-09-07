package view.multiplayer;

import client.chat.ChatMessageView;
import client.controller.ChatUiActions;
import client.network.SendReceipt;

import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Font;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Objects;

public final class ChatPanel extends JPanel {
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss")
            .withZone(ZoneId.systemDefault());
    private final ChatUiActions actions;
    private final DefaultListModel<String> transcript = new DefaultListModel<>();
    private final JList<String> messages = new JList<>(transcript);
    private final JTextField input = new JTextField();
    private final JButton send = new JButton("Send");
    private final JLabel status = new JLabel("Public lobby and match chat");

    public ChatPanel(ChatUiActions actions) {
        this.actions = Objects.requireNonNull(actions, "actions");
        setLayout(new BorderLayout(8, 8));
        setPreferredSize(new Dimension(300, 100));
        setBackground(MultiplayerTheme.SURFACE);
        setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(MultiplayerTheme.SURFACE_LIGHT),
                BorderFactory.createEmptyBorder(12, 12, 12, 12)));
        JLabel title = new JLabel("PUBLIC CHAT");
        title.setForeground(MultiplayerTheme.GOLD);
        title.setFont(MultiplayerTheme.titleFont(17));
        add(title, BorderLayout.NORTH);
        messages.setBackground(MultiplayerTheme.SURFACE);
        messages.setForeground(MultiplayerTheme.TEXT);
        messages.setFont(MultiplayerTheme.bodyFont(Font.PLAIN, 12));
        add(new JScrollPane(messages), BorderLayout.CENTER);
        add(composer(), BorderLayout.SOUTH);
        input.addActionListener(event -> submit());
        send.addActionListener(event -> submit());
    }

    public void render(List<ChatMessageView> history) {
        transcript.clear();
        Objects.requireNonNull(history, "history").forEach(message -> transcript.addElement(format(message)));
        if (!transcript.isEmpty()) messages.ensureIndexIsVisible(transcript.size() - 1);
    }

    public int displayedMessageCount() {
        return transcript.size();
    }

    private JPanel composer() {
        JPanel root = new JPanel(new BorderLayout(6, 5));
        root.setOpaque(false);
        MultiplayerTheme.styleField(input);
        input.setToolTipText("Maximum 500 characters");
        send.setBackground(MultiplayerTheme.GOLD);
        send.setForeground(MultiplayerTheme.BACKGROUND);
        send.setFocusPainted(false);
        status.setForeground(MultiplayerTheme.MUTED);
        status.setFont(MultiplayerTheme.bodyFont(Font.PLAIN, 11));
        JPanel row = new JPanel(new BorderLayout(6, 0));
        row.setOpaque(false);
        row.add(input, BorderLayout.CENTER);
        row.add(send, BorderLayout.EAST);
        root.add(status, BorderLayout.NORTH);
        root.add(row, BorderLayout.CENTER);
        return root;
    }

    private void submit() {
        String text = input.getText().trim();
        if (text.isEmpty()) return;
        SendReceipt receipt = actions.sendChat(text);
        if (receipt.accepted()) {
            input.setText("");
            status.setForeground(MultiplayerTheme.MUTED);
            status.setText("Sending...");
        } else {
            status.setForeground(MultiplayerTheme.DANGER);
            status.setText(receipt.detail());
        }
    }

    private static String format(ChatMessageView message) {
        return "[" + TIME.format(message.createdAt()) + "] "
                + message.senderUsername() + ": " + message.text();
    }
}
