package view2;

import javax.swing.*;
import java.awt.*;

public class MainMenuPanel extends JPanel {

    public MainMenuPanel(Runnable onStartGame) {
        setLayout(new GridBagLayout());
        setBackground(new Color(20, 30, 40));

        JPanel buttonPanel = new JPanel();
        buttonPanel.setLayout(new GridLayout(3, 1, 0, 20));
        buttonPanel.setOpaque(false);

        JButton startBtn = createButton("Start Game");
        JButton settingsBtn = createButton("Settings");
        JButton exitBtn = createButton("Exit");

        exitBtn.addActionListener(e -> {
            int result = JOptionPane.showConfirmDialog(MainMenuPanel.this,
                    "Are you sure you want to exit?", "Exit", JOptionPane.YES_NO_OPTION);
            if (result == JOptionPane.YES_OPTION) {
                System.exit(0);
            }
        });

        startBtn.addActionListener(e -> onStartGame.run());

        settingsBtn.addActionListener(e -> {
            JOptionPane.showMessageDialog(MainMenuPanel.this, "Settings coming soon!");
        });

        buttonPanel.add(startBtn);
        buttonPanel.add(settingsBtn);
        buttonPanel.add(exitBtn);

        add(buttonPanel);
    }

    private JButton createButton(String text) {
        JButton btn = new JButton(text);
        btn.setFont(new Font("Arial", Font.BOLD, 20));
        btn.setPreferredSize(new Dimension(250, 50));
        btn.setFocusPainted(false);
        return btn;
    }
}