import javax.swing.*;
import javax.swing.border.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;

class CadTheme {
    static boolean darkMode = false;

    static final Color BG_MAIN   = new Color(243, 245, 249);
    static final Color BG_PANEL  = Color.WHITE;
    static final Color BG_HEADER = new Color(230, 235, 243);
    static final Color BORDER    = new Color(204, 211, 222);
    static final Color ACCENT    = new Color(0, 114, 206);

    static Color bgMain()      { return darkMode ? new Color(34, 37, 42)   : new Color(243, 245, 249); }
    static Color bgPanel()     { return darkMode ? new Color(43, 47, 54)   : Color.WHITE; }
    static Color bgHeader()    { return darkMode ? new Color(52, 57, 66)   : new Color(230, 235, 243); }
    static Color border()      { return darkMode ? new Color(68, 74, 85)   : new Color(204, 211, 222); }
    static Color textMain()    { return darkMode ? new Color(230, 234, 240): new Color(30, 35, 45); }
    static Color accent()      { return darkMode ? new Color(56, 152, 236) : new Color(0, 114, 206); }
    static Color accentHover() { return darkMode ? new Color(54, 68, 86)   : new Color(232, 242, 254); }
    static Color dangerHover() { return darkMode ? new Color(82, 46, 48)   : new Color(254, 235, 235); }
    static Color vpTop()       { return darkMode ? new Color(36, 41, 48)   : new Color(225, 234, 246); }
    static Color vpBottom()    { return darkMode ? new Color(24, 27, 32)   : Color.WHITE; }
    static Color gridMajor()   { return darkMode ? new Color(75, 82, 94)   : new Color(175, 188, 206); }
    static Color gridMinor()   { return darkMode ? new Color(50, 55, 64)   : new Color(215, 222, 232); }

    static void applySystemLook() {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {}
        UIManager.put("SplitPane.dividerSize", 5);
    }

    static JButton modernRibbonBtn(String title, String sub, int iconId, boolean danger, Runnable action) {
        String subHex = darkMode ? "#a0a8b4" : "#5a6577";
        JButton b = new JButton("<html><center><b>" + title + "</b><br><font size='2' color='" + subHex + "'>" + sub + "</font></center></html>", icon(iconId));
        b.setVerticalTextPosition(SwingConstants.BOTTOM);
        b.setHorizontalTextPosition(SwingConstants.CENTER);
        b.setPreferredSize(new Dimension(108, 60));
        b.setBackground(bgPanel());
        b.setForeground(textMain());
        b.setFocusPainted(false);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        Border normalBorder = new CompoundBorder(new LineBorder(danger ? new Color(200, 90, 90) : border(), 1, true), new EmptyBorder(3, 4, 3, 4));
        Border hoverBorder = new CompoundBorder(new LineBorder(danger ? new Color(220, 75, 75) : accent(), 1, true), new EmptyBorder(3, 4, 3, 4));
        b.setBorder(normalBorder);

        b.addMouseListener(new MouseAdapter() {
            public void mouseEntered(MouseEvent e) {
                b.setBackground(danger ? dangerHover() : accentHover());
                b.setBorder(hoverBorder);
            }
            public void mouseExited(MouseEvent e) {
                b.setBackground(bgPanel());
                b.setBorder(normalBorder);
            }
        });
        b.addActionListener(e -> action.run());
        return b;
    }

    static void applyThemeToTree(Component c) {
        if (c instanceof JPanel || c instanceof JScrollPane || c instanceof JViewport || c instanceof JTabbedPane || c instanceof JMenuBar) {
            c.setBackground(bgPanel());
            c.setForeground(textMain());
        } else if (c instanceof JLabel) {
            JLabel l = (JLabel) c;
            if (l.isOpaque()) l.setBackground(bgHeader());
            l.setForeground(textMain());
        } else if (c instanceof JTree) {
            c.setBackground(bgPanel());
            c.setForeground(textMain());
        } else if (c instanceof JButton && !(c.getParent() instanceof JPanel && ((JPanel) c.getParent()).getLayout() instanceof FlowLayout)) {
            c.setBackground(bgHeader());
            c.setForeground(textMain());
        }
        if (c instanceof Container) {
            for (Component child : ((Container) c).getComponents()) {
                applyThemeToTree(child);
            }
        }
    }

    static Icon icon(int id) {
        BufferedImage img = new BufferedImage(24, 24, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        if (id == 1) {
            g.setColor(new Color(46, 175, 90));
            g.fillPolygon(new int[]{12, 20, 12, 4}, new int[]{3, 7, 11, 7}, 4);
            g.setColor(new Color(32, 135, 68));
            g.fillPolygon(new int[]{4, 12, 12, 4}, new int[]{7, 11, 20, 16}, 4);
            g.setColor(new Color(65, 200, 110));
            g.fillPolygon(new int[]{20, 12, 12, 20}, new int[]{7, 11, 20, 16}, 4);
        } else if (id == 2) {
            g.setColor(new Color(225, 70, 70));
            g.fillRoundRect(4, 4, 16, 16, 6, 6);
            g.setColor(Color.WHITE);
            g.setStroke(new BasicStroke(2.2f));
            g.drawLine(8, 12, 16, 12);
        } else if (id == 3) {
            g.setColor(new Color(56, 152, 236));
            g.fillRoundRect(3, 3, 7, 7, 2, 2);
            g.fillRoundRect(14, 3, 7, 7, 2, 2);
            g.fillRoundRect(3, 14, 7, 7, 2, 2);
            g.fillRoundRect(14, 14, 7, 7, 2, 2);
        } else if (id == 4) {
            g.setColor(new Color(235, 130, 30));
            g.fillRoundRect(3, 4, 18, 16, 4, 4);
            g.setColor(Color.WHITE);
            g.setFont(new Font("SansSerif", Font.BOLD, 10));
            g.drawString("3D", 5, 16);
        } else if (id == 5) {
            g.setColor(new Color(140, 110, 230));
            g.drawRoundRect(4, 4, 16, 16, 6, 6);
            g.drawRoundRect(7, 7, 10, 10, 3, 3);
        } else {
            g.setColor(new Color(75, 145, 220));
            g.fillPolygon(new int[]{12, 21, 3}, new int[]{3, 20, 20}, 3);
        }
        g.dispose();
        return new ImageIcon(img);
    }
}
