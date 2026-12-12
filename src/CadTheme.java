import javax.swing.*;
import javax.swing.border.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;

class CadTheme {
    static final Color BG_MAIN = new Color(243, 245, 249);
    static final Color BG_PANEL = Color.WHITE;
    static final Color BG_HEADER = new Color(230, 235, 243);
    static final Color BORDER = new Color(204, 211, 222);
    static final Color ACCENT = new Color(0, 114, 206);
    static final Color ACCENT_HOVER = new Color(232, 242, 254);
    static final Color DANGER_HOVER = new Color(254, 235, 235);

    static void applySystemLook() {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {}
        UIManager.put("Panel.background", BG_MAIN);
        UIManager.put("SplitPane.dividerSize", 5);
    }

    static JButton modernRibbonBtn(String title, String sub, int iconId, boolean danger, Runnable action) {
        JButton b = new JButton("<html><center><b>" + title + "</b><br><font size='2' color='#5a6577'>" + sub + "</font></center></html>", icon(iconId));
        b.setVerticalTextPosition(SwingConstants.BOTTOM);
        b.setHorizontalTextPosition(SwingConstants.CENTER);
        b.setPreferredSize(new Dimension(108, 60));
        b.setBackground(BG_PANEL);
        b.setForeground(new Color(30, 35, 45));
        b.setFocusPainted(false);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        Border normalBorder = new CompoundBorder(new LineBorder(danger ? new Color(225, 160, 160) : BORDER, 1, true), new EmptyBorder(3, 4, 3, 4));
        Border hoverBorder = new CompoundBorder(new LineBorder(danger ? new Color(210, 60, 60) : ACCENT, 1, true), new EmptyBorder(3, 4, 3, 4));
        b.setBorder(normalBorder);

        b.addMouseListener(new MouseAdapter() {
            public void mouseEntered(MouseEvent e) {
                b.setBackground(danger ? DANGER_HOVER : ACCENT_HOVER);
                b.setBorder(hoverBorder);
            }
            public void mouseExited(MouseEvent e) {
                b.setBackground(BG_PANEL);
                b.setBorder(normalBorder);
            }
        });
        b.addActionListener(e -> action.run());
        return b;
    }

    static Icon icon(int id) {
        BufferedImage img = new BufferedImage(24, 24, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        if (id == 1) { // Выдавливание (3D-блок)
            g.setColor(new Color(46, 175, 90));
            g.fillPolygon(new int[]{12, 20, 12, 4}, new int[]{3, 7, 11, 7}, 4);
            g.setColor(new Color(32, 135, 68));
            g.fillPolygon(new int[]{4, 12, 12, 4}, new int[]{7, 11, 20, 16}, 4);
            g.setColor(new Color(65, 200, 110));
            g.fillPolygon(new int[]{20, 12, 12, 20}, new int[]{7, 11, 20, 16}, 4);
        } else if (id == 2) { // Вырез / Удаление
            g.setColor(new Color(225, 70, 70));
            g.fillRoundRect(4, 4, 16, 16, 6, 6);
            g.setColor(Color.WHITE);
            g.setStroke(new BasicStroke(2.2f));
            g.drawLine(8, 12, 16, 12);
        } else if (id == 3) { // Массив / Зеркало
            g.setColor(ACCENT);
            g.fillRoundRect(3, 3, 7, 7, 2, 2);
            g.fillRoundRect(14, 3, 7, 7, 2, 2);
            g.fillRoundRect(3, 14, 7, 7, 2, 2);
            g.fillRoundRect(14, 14, 7, 7, 2, 2);
        } else if (id == 4) { // 3D-печать / Чертёж
            g.setColor(new Color(235, 130, 30));
            g.fillRoundRect(3, 4, 18, 16, 4, 4);
            g.setColor(Color.WHITE);
            g.setFont(new Font("SansSerif", Font.BOLD, 10));
            g.drawString("3D", 5, 16);
        } else if (id == 5) { // Оболочка / Фаска
            g.setColor(new Color(120, 90, 210));
            g.drawRoundRect(4, 4, 16, 16, 6, 6);
            g.drawRoundRect(7, 7, 10, 10, 3, 3);
        } else { // Примитивы
            g.setColor(new Color(75, 135, 205));
            g.fillPolygon(new int[]{12, 21, 3}, new int[]{3, 20, 20}, 3);
        }
        g.dispose();
        return new ImageIcon(img);
    }
}
