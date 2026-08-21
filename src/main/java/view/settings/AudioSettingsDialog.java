package view.settings;

import audio.AudioSettings;
import controller.audio.AudioController;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSlider;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.event.ChangeListener;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

public final class AudioSettingsDialog {
    private AudioSettingsDialog() {
    }

    public static void open(Component parent, AudioController audioController) {
        AudioSettings originalSettings = audioController.getSavedSettings();
        JDialog dialog = new JDialog(SwingUtilities.getWindowAncestor(parent), "Settings",
                JDialog.ModalityType.APPLICATION_MODAL);
        JPanel root = new JPanel(new BorderLayout(0, 18));
        root.setBorder(BorderFactory.createEmptyBorder(22, 28, 20, 28));

        JLabel heading = new JLabel("AUDIO SETTINGS", SwingConstants.CENTER);
        heading.setFont(new Font("Serif", Font.BOLD, 24));
        root.add(heading, BorderLayout.NORTH);

        JPanel controls = new JPanel();
        controls.setLayout(new BoxLayout(controls, BoxLayout.Y_AXIS));
        JLabel volumeLabel = new JLabel();
        volumeLabel.setFont(volumeLabel.getFont().deriveFont(Font.BOLD, 15f));
        volumeLabel.setAlignmentX(Component.CENTER_ALIGNMENT);

        JSlider volumeSlider = new JSlider(0, 100, originalSettings.musicVolumePercent());
        volumeSlider.setMajorTickSpacing(25);
        volumeSlider.setMinorTickSpacing(5);
        volumeSlider.setPaintTicks(true);
        volumeSlider.setPaintLabels(true);
        volumeSlider.setMaximumSize(new Dimension(420, 72));
        volumeSlider.setAlignmentX(Component.CENTER_ALIGNMENT);

        JCheckBox muteCheckBox = new JCheckBox("Mute background music", originalSettings.musicMuted());
        muteCheckBox.setAlignmentX(Component.CENTER_ALIGNMENT);

        JLabel statusLabel = new JLabel(statusText(audioController), SwingConstants.CENTER);
        statusLabel.setForeground(audioController.isMusicAvailable()
                ? new Color(35, 125, 70) : new Color(160, 70, 45));
        statusLabel.setAlignmentX(Component.CENTER_ALIGNMENT);

        Runnable preview = () -> {
            volumeLabel.setText("Music volume: " + volumeSlider.getValue() + "%");
            audioController.preview(new AudioSettings(volumeSlider.getValue(), muteCheckBox.isSelected()));
        };
        ChangeListener volumeListener = event -> preview.run();
        volumeSlider.addChangeListener(volumeListener);
        muteCheckBox.addActionListener(event -> preview.run());
        preview.run();

        controls.add(volumeLabel);
        controls.add(Box.createVerticalStrut(8));
        controls.add(volumeSlider);
        controls.add(Box.createVerticalStrut(12));
        controls.add(muteCheckBox);
        controls.add(Box.createVerticalStrut(20));
        controls.add(statusLabel);
        root.add(controls, BorderLayout.CENTER);

        JButton cancelButton = new JButton("Cancel");
        cancelButton.addActionListener(event -> {
            audioController.preview(originalSettings);
            dialog.dispose();
        });
        JButton saveButton = new JButton("Save Settings");
        saveButton.addActionListener(event -> {
            audioController.save(new AudioSettings(volumeSlider.getValue(), muteCheckBox.isSelected()));
            dialog.dispose();
        });
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        actions.add(cancelButton);
        actions.add(saveButton);
        root.add(actions, BorderLayout.SOUTH);

        dialog.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent event) {
                audioController.preview(originalSettings);
            }
        });
        dialog.setContentPane(root);
        dialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
        dialog.setSize(new Dimension(540, 360));
        dialog.setLocationRelativeTo(parent);
        dialog.setVisible(true);
    }

    private static String statusText(AudioController audioController) {
        if (audioController.isMusicAvailable()) return audioController.getStatusMessage();
        return "<html><center>" + audioController.getStatusMessage()
                + "<br>Add background_music.wav, then restart the game.</center></html>";
    }
}
