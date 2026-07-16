package view.ui;

import controller.GameController;
import model.production.TechnologyTask;
import model.production.UnitTask;
import model.technology.TechnologyType;
import model.units.UnitType;
import view.assets.AssetManager;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;

public class SlidingMenuPanel extends JPanel {

    private boolean isOpened = false;
    private final int openX, closedX;
    private Timer slideTimer;
    private JLabel arrowLabel;

    public SlidingMenuPanel(GameController gc, int sW, int sH, int mW, Runnable onChange) {
        this.openX = sW - mW;
        this.closedX = sW - 35;
        setLayout(new BorderLayout());
        setOpaque(false);
        setBounds(closedX, 85, mW, sH - 160);

        JPanel toggle = new JPanel(new GridBagLayout());
        toggle.setPreferredSize(new Dimension(35, 10));
        toggle.setOpaque(false);
        toggle.setCursor(new Cursor(Cursor.HAND_CURSOR));

        arrowLabel = new JLabel(" < ");
        arrowLabel.setForeground(new Color(245, 220, 130));
        arrowLabel.setFont(new Font("Monospaced", Font.BOLD, 22));
        toggle.add(arrowLabel);

        BufferedImage pBg = AssetManager.getAsset("PANEL_BG");
        JPanel content = new JPanel(new BorderLayout()) {
            @Override
            protected void paintComponent(Graphics g) {
                if (pBg != null) ((Graphics2D) g).drawImage(pBg, 0, 0, getWidth(), getHeight(), null);
            }
        };
        content.setOpaque(false);
        content.setBorder(BorderFactory.createEmptyBorder(20, 15, 20, 15));

        JLabel title = new JLabel("Production", SwingConstants.CENTER);
        title.setForeground(Color.WHITE);
        title.setFont(new Font("Serif", Font.BOLD, 22));
        content.add(title, BorderLayout.NORTH);

        JPanel listP = new JPanel();
        listP.setLayout(new BoxLayout(listP, BoxLayout.Y_AXIS));
        listP.setOpaque(false);

        listP.add(Box.createVerticalStrut(20));
        listP.add(createRow("Builder [3 Turns]", gc, () -> gc.getPlayerTownHall().getUnitQueue().addTask(new UnitTask(UnitType.BUILDER, 3)), onChange));
        listP.add(Box.createVerticalStrut(10));
        listP.add(createRow("Worker [2 Turns]", gc, () -> gc.getPlayerTownHall().getUnitQueue().addTask(new UnitTask(UnitType.WORKER, 2)), onChange));
        listP.add(Box.createVerticalStrut(10));
        listP.add(createRow("Explorer [2 Turns]", gc, () -> gc.getPlayerTownHall().getUnitQueue().addTask(new UnitTask(UnitType.EXPLORER, 2)), onChange));
        listP.add(Box.createVerticalStrut(25));

        listP.add(createRow("Tech: Stone [3 T]", gc, () -> gc.getPlayerTownHall().getTechnologyQueue().addTask(new TechnologyTask(TechnologyType.STONE_MINE_TECH, 3)), onChange));
        listP.add(Box.createVerticalStrut(10));
        listP.add(createRow("Tech: Iron [5 T]", gc, () -> gc.getPlayerTownHall().getTechnologyQueue().addTask(new TechnologyTask(TechnologyType.IRON_MINE_TECH, 5)), onChange));

        JScrollPane scroll = new JScrollPane(listP);
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.setBorder(null);
        content.add(scroll, BorderLayout.CENTER);

        toggle.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) { toggleMenu(!isOpened); }
        });

        add(toggle, BorderLayout.WEST);
        add(content, BorderLayout.CENTER);
    }

    private Component createRow(String t, GameController gc, Runnable action, Runnable onChange) {
        CustomButton btn = new CustomButton(t, AssetManager.getAsset("PROD_BTN_BG"), 260, 50);
        btn.setAlignmentX(Component.CENTER_ALIGNMENT);
        btn.addActionListener(e -> {
            action.run();
            onChange.run();
        });
        return btn;
    }

    public void toggleMenu(boolean forceOpen) {
        if (isOpened == forceOpen) return;
        this.isOpened = forceOpen;
        arrowLabel.setText(isOpened ? " > " : " < ");
        if (slideTimer != null) slideTimer.stop();
        slideTimer = new Timer(15, e -> {
            if (Math.abs(getX() - (isOpened ? openX : closedX)) <= 25) { setLocation(isOpened ? openX : closedX, getY()); slideTimer.stop(); }
            else setLocation(getX() + ((isOpened ? openX : closedX) > getX() ? 1 : -1) * 35, getY());
            getParent().repaint();
        });
        slideTimer.start();
    }
}