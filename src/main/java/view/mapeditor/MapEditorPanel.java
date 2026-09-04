package view.mapeditor;

import controller.mapeditor.MapEditorController;
import model.editor.MapDesign;
import model.generator.MapGenerationSettings;
import model.map.TerrainType;
import model.resources.ResourceType;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingConstants;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridLayout;
import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Objects;
import java.util.function.Consumer;

public final class MapEditorPanel extends JPanel {
    private final MapEditorController controller;
    private final MapEditorCanvas canvas;
    private final JLabel status = new JLabel("Paint a strategic map, then save it or start a game.");

    public MapEditorPanel(MapEditorController controller, Runnable backToMenu,
                          Consumer<MapDesign> startGame) {
        this.controller = Objects.requireNonNull(controller, "controller");
        Objects.requireNonNull(backToMenu, "backToMenu");
        Objects.requireNonNull(startGame, "startGame");
        setLayout(new BorderLayout());
        setBackground(new Color(18, 25, 33));
        canvas = new MapEditorCanvas(controller, this::showStatus);
        JScrollPane mapScroll = new JScrollPane(canvas);
        mapScroll.getViewport().setBackground(new Color(18, 25, 33));
        mapScroll.setBorder(BorderFactory.createEmptyBorder());
        add(createToolbar(backToMenu, startGame), BorderLayout.WEST);
        add(mapScroll, BorderLayout.CENTER);
        add(createStatusBar(), BorderLayout.SOUTH);
    }

    private JPanel createToolbar(Runnable backToMenu, Consumer<MapDesign> startGame) {
        JPanel toolbar = new JPanel();
        toolbar.setLayout(new BoxLayout(toolbar, BoxLayout.Y_AXIS));
        toolbar.setPreferredSize(new Dimension(265, 700));
        toolbar.setBackground(new Color(26, 36, 47));
        toolbar.setBorder(BorderFactory.createEmptyBorder(20, 18, 20, 18));

        JLabel title = new JLabel("MAP EDITOR");
        title.setForeground(new Color(255, 220, 125));
        title.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 25));
        title.setAlignmentX(LEFT_ALIGNMENT);
        toolbar.add(title);
        toolbar.add(Box.createVerticalStrut(18));

        toolbar.add(label("Terrain brush"));
        JComboBox<TerrainType> terrains = new JComboBox<>(TerrainType.values());
        terrains.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        terrains.addActionListener(event -> canvas.selectTerrain((TerrainType) terrains.getSelectedItem()));
        toolbar.add(terrains);
        toolbar.add(Box.createVerticalStrut(12));

        toolbar.add(label("Resource brush"));
        JComboBox<ResourceType> resources = new JComboBox<>(ResourceType.values());
        resources.setSelectedItem(ResourceType.NONE);
        resources.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        resources.addActionListener(event -> canvas.selectResource((ResourceType) resources.getSelectedItem()));
        toolbar.add(resources);
        toolbar.add(Box.createVerticalStrut(14));

        JPanel edges = new JPanel(new GridLayout(1, 2, 8, 0));
        edges.setOpaque(false);
        JButton river = button("RIVER");
        river.addActionListener(event -> canvas.selectEdgeTool(MapEditorCanvas.Tool.RIVER));
        JButton wall = button("WALL");
        wall.addActionListener(event -> canvas.selectEdgeTool(MapEditorCanvas.Tool.WALL));
        edges.add(river);
        edges.add(wall);
        edges.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        edges.setAlignmentX(LEFT_ALIGNMENT);
        toolbar.add(edges);
        toolbar.add(Box.createVerticalStrut(22));

        JButton fresh = button("NEW BLANK MAP");
        fresh.addActionListener(event -> createNewMap());
        toolbar.add(fresh);
        toolbar.add(Box.createVerticalStrut(8));
        JButton save = button("SAVE .CIVMAP");
        save.addActionListener(event -> saveMap());
        toolbar.add(save);
        toolbar.add(Box.createVerticalStrut(8));
        JButton load = button("LOAD .CIVMAP");
        load.addActionListener(event -> loadMap());
        toolbar.add(load);
        toolbar.add(Box.createVerticalGlue());

        JButton play = button("START GAME ON THIS MAP");
        play.setBackground(new Color(65, 124, 83));
        play.addActionListener(event -> {
            MapDesign design = controller.getDesign();
            if (!design.canStartGame()) {
                showStatus("Keep the center and at least five adjacent hexes as buildable land.");
                return;
            }
            startGame.accept(design);
        });
        toolbar.add(play);
        toolbar.add(Box.createVerticalStrut(8));
        JButton back = button("BACK TO MENU");
        back.addActionListener(event -> backToMenu.run());
        toolbar.add(back);
        return toolbar;
    }

    private JPanel createStatusBar() {
        JPanel bar = new JPanel(new BorderLayout());
        bar.setBackground(new Color(12, 18, 24));
        bar.setBorder(BorderFactory.createEmptyBorder(8, 16, 8, 16));
        status.setForeground(new Color(218, 229, 238));
        status.setHorizontalAlignment(SwingConstants.LEFT);
        bar.add(status, BorderLayout.CENTER);
        return bar;
    }

    private void createNewMap() {
        JSpinner width = new JSpinner(new SpinnerNumberModel(MapGenerationSettings.STANDARD.width(),
                MapGenerationSettings.MINIMUM_DIMENSION, MapGenerationSettings.MAXIMUM_DIMENSION, 1));
        JSpinner height = new JSpinner(new SpinnerNumberModel(MapGenerationSettings.STANDARD.height(),
                MapGenerationSettings.MINIMUM_DIMENSION, MapGenerationSettings.MAXIMUM_DIMENSION, 1));
        JPanel form = new JPanel(new GridLayout(2, 2, 8, 8));
        form.add(new JLabel("Width:"));
        form.add(width);
        form.add(new JLabel("Height:"));
        form.add(height);
        if (JOptionPane.showConfirmDialog(this, form, "New Blank Map",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) return;
        controller.newDesign((Integer) width.getValue(), (Integer) height.getValue());
        canvas.rebuild();
        showStatus("A new blank Plains map is ready.");
    }

    private void saveMap() {
        JFileChooser chooser = chooser();
        chooser.setSelectedFile(new File("custom-map.civmap"));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        File selected = chooser.getSelectedFile();
        if (!selected.getName().toLowerCase().endsWith(".civmap")) {
            selected = new File(selected.getParentFile(), selected.getName() + ".civmap");
        }
        try {
            controller.save(selected.toPath());
            showStatus("Map saved to " + selected.getName());
        } catch (IOException exception) {
            showError("Could not save map", exception);
        }
    }

    private void loadMap() {
        JFileChooser chooser = chooser();
        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;
        try {
            controller.load(chooser.getSelectedFile().toPath());
            canvas.rebuild();
            showStatus("Map loaded from " + chooser.getSelectedFile().getName());
        } catch (IOException | RuntimeException exception) {
            showError("Could not load map", exception);
        }
    }

    private JFileChooser chooser() {
        JFileChooser chooser = new JFileChooser(Path.of("maps").toAbsolutePath().toFile());
        chooser.setFileFilter(new FileNameExtensionFilter("Civilization map (*.civmap)", "civmap"));
        return chooser;
    }

    private void showStatus(String message) {
        status.setText(message == null || message.isBlank() ? "Ready." : message);
    }

    private void showError(String title, Exception exception) {
        showStatus(title + ": " + exception.getMessage());
        JOptionPane.showMessageDialog(this, exception.getMessage(), title, JOptionPane.ERROR_MESSAGE);
    }

    private JLabel label(String text) {
        JLabel label = new JLabel(text);
        label.setForeground(new Color(200, 216, 228));
        label.setBorder(BorderFactory.createEmptyBorder(0, 0, 5, 0));
        label.setAlignmentX(LEFT_ALIGNMENT);
        return label;
    }

    private JButton button(String text) {
        JButton button = new JButton(text);
        button.setFocusPainted(false);
        button.setForeground(Color.WHITE);
        button.setBackground(new Color(52, 70, 88));
        button.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        button.setAlignmentX(LEFT_ALIGNMENT);
        return button;
    }
}
