package view.ui;

import controller.action.SelectionManager;
import view.assets.AssetManager;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.image.BufferedImage;

public class ProductionMenuPanel extends JPanel {

    private final SelectionManager selectionManager;

    public ProductionMenuPanel(SelectionManager selectionManager) {
        this.selectionManager = selectionManager;
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));

        setBackground(new Color(15, 25, 40, 240));
        setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 3, 0, 0, new Color(212, 175, 55)),
                new EmptyBorder(20, 15, 20, 15)
        ));

        setVisible(false);
    }

    public void updateMenu() {
        if (selectionManager.getSelectedBuilding() != null &&
                selectionManager.getSelectedBuilding().getClass().getSimpleName().equals("TownHall")) {

            setVisible(true);
            removeAll();

            JLabel title = new JLabel("CHOOSE PRODUCTION");
            title.setFont(new Font("SansSerif", Font.BOLD, 16));
            title.setForeground(new Color(212, 175, 55));
            title.setAlignmentX(Component.CENTER_ALIGNMENT);
            add(title);

            add(Box.createRigidArea(new Dimension(0, 20)));

            JButton btnBuilder = createProductionButton(
                    "Builder",
                    "Cost: 50 Food | 3 Turns",
                    "BUTTON_BUILDER"
            );
            btnBuilder.addActionListener(e -> System.out.println("ACTION: Added 'Builder' to TownHall Queue."));
            add(btnBuilder);

            add(Box.createRigidArea(new Dimension(0, 10)));

            JButton btnExplorer = createProductionButton(
                    "Explorer",
                    "Cost: 40 Food | 2 Turns",
                    "BUTTON_EXPLORER"
            );
            btnExplorer.addActionListener(e -> System.out.println("ACTION: Added 'Explorer' to TownHall Queue."));
            add(btnExplorer);

            add(Box.createRigidArea(new Dimension(0, 10)));

            JButton btnWorker = createProductionButton(
                    "Worker",
                    "Cost: 30 Food | 2 Turns",
                    "BUTTON_WORKER"
            );
            btnWorker.addActionListener(e -> System.out.println("ACTION: Added 'Worker' to TownHall Queue."));
            add(btnWorker);

            add(Box.createRigidArea(new Dimension(0, 10)));

            JButton btnBorderExpander = createProductionButton(
                    "Border Expander",
                    "Cost: 100 Food | 5 Turns",
                    "BUTTON_BORDER_EXPANDER"
            );
            btnBorderExpander.addActionListener(e -> System.out.println("ACTION: Added 'Border Expander' to TownHall Queue."));
            add(btnBorderExpander);

            revalidate();
            repaint();
        } else {
            setVisible(false);
        }
    }

    private JButton createProductionButton(String name, String details, String imageKey) {
        String htmlText = "<html><center><b style='font-size:14px; color:#FFFFFF;'>" + name +
                "</b><br><span style='font-size:10px; color:#A0C0D0;'>" + details + "</span></center></html>";

        JButton btn = new JButton(htmlText);
        BufferedImage img = AssetManager.getAsset(imageKey);

        int targetWidth = 240;
        int targetHeight = 65;

        if (img != null) {
            // ساخت آیکون حالت عادی
            Image normalImg = img.getScaledInstance(targetWidth, targetHeight, Image.SCALE_SMOOTH);
            btn.setIcon(new ImageIcon(normalImg));

            // ساخت آیکون حالت کلیک شده (انیمیشن فشرده شدن دکمه با 5 درصد کوچکتر شدن)
            int pressedWidth = (int) (targetWidth * 0.95);
            int pressedHeight = (int) (targetHeight * 0.95);
            Image pressedImg = img.getScaledInstance(pressedWidth, pressedHeight, Image.SCALE_SMOOTH);
            btn.setPressedIcon(new ImageIcon(pressedImg));

            btn.setHorizontalTextPosition(SwingConstants.CENTER);
            btn.setVerticalTextPosition(SwingConstants.CENTER);

            // حذف استایل‌های پیش‌فرض جاوا
            btn.setContentAreaFilled(false);
            btn.setBorderPainted(false);
            btn.setFocusPainted(false);
            btn.setOpaque(false);
            btn.setMargin(new Insets(0, 0, 0, 0));

            btn.setMaximumSize(new Dimension(targetWidth, targetHeight));
            btn.setPreferredSize(new Dimension(targetWidth, targetHeight));
        } else {
            btn.setMaximumSize(new Dimension(targetWidth, targetHeight));
            btn.setBackground(new Color(30, 45, 65));
            btn.setFocusPainted(false);
            btn.setBorder(BorderFactory.createLineBorder(new Color(100, 150, 200), 1));
        }

        btn.setAlignmentX(Component.CENTER_ALIGNMENT);
        btn.setCursor(new Cursor(Cursor.HAND_CURSOR));
        return btn;
    }
}