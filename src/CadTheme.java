import javax.swing.*;
import javax.swing.border.*;
import javax.swing.plaf.basic.BasicTabbedPaneUI;
import javax.swing.tree.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import java.util.Arrays;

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
    static Color border()      { return darkMode ? new Color(72, 79, 92)   : new Color(204, 211, 222); }
    static Color textMain()    { return darkMode ? new Color(235, 238, 245): new Color(30, 35, 45); }
    static Color accent()      { return darkMode ? new Color(56, 152, 236) : new Color(0, 114, 206); }
    static Color accentHover() { return darkMode ? new Color(58, 72, 92)   : new Color(232, 242, 254); }
    static Color dangerHover() { return darkMode ? new Color(88, 48, 50)   : new Color(254, 235, 235); }
    static Color vpTop()       { return darkMode ? new Color(36, 41, 48)   : new Color(225, 234, 246); }
    static Color vpBottom()    { return darkMode ? new Color(24, 27, 32)   : Color.WHITE; }
    static Color gridMajor()   { return darkMode ? new Color(75, 82, 94)   : new Color(175, 188, 206); }
    static Color gridMinor()   { return darkMode ? new Color(50, 55, 64)   : new Color(215, 222, 232); }

    static void applySystemLook() {
        try {
            UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());
        } catch (Exception ignored) {}
        UIManager.put("SplitPane.dividerSize", 5);
        UIManager.put("Button.gradient", Arrays.asList(0f, 0f, bgHeader(), bgHeader(), bgHeader()));
        updateDefaults();
    }

    static void updateDefaults() {
        UIManager.put("MenuBar.background", bgHeader());
        UIManager.put("MenuBar.foreground", textMain());
        UIManager.put("Menu.background", bgHeader());
        UIManager.put("Menu.foreground", textMain());
        UIManager.put("MenuItem.background", bgPanel());
        UIManager.put("MenuItem.foreground", textMain());
        UIManager.put("PopupMenu.background", bgPanel());
        UIManager.put("PopupMenu.border", new LineBorder(border()));
        UIManager.put("Button.background", bgHeader());
        UIManager.put("Button.foreground", textMain());
        UIManager.put("Button.select", accentHover());
        UIManager.put("TextField.background", bgPanel());
        UIManager.put("TextField.foreground", textMain());
        UIManager.put("TextField.caretForeground", textMain());
    }

    static JButton modernRibbonBtn(String title, String sub, int iconId, boolean danger, Runnable action) {
        String titleHex = darkMode ? "#ebedf2" : "#1e232d";
        String subHex = darkMode ? "#9aa3b2" : "#5a6577";
        JButton b = new JButton("<html><center><font color='" + titleHex + "'><b>" + title + "</b></font><br><font size='2' color='" + subHex + "'>" + sub + "</font></center></html>", icon(iconId));
        b.setVerticalTextPosition(SwingConstants.BOTTOM);
        b.setHorizontalTextPosition(SwingConstants.CENTER);
        b.setPreferredSize(new Dimension(108, 60));
        b.setOpaque(true);
        b.setContentAreaFilled(true);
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
        updateDefaults();
        if (c instanceof JMenuBar) {
            c.setBackground(bgHeader());
            c.setForeground(textMain());
        } else if (c instanceof JMenu) {
            ((JMenu) c).setOpaque(true);
            c.setBackground(bgHeader());
            c.setForeground(textMain());
        } else if (c instanceof JTabbedPane) {
            JTabbedPane tp = (JTabbedPane) c;
            tp.setOpaque(true);
            tp.setBackground(bgMain());
            tp.setForeground(textMain());
            tp.setUI(new BasicTabbedPaneUI() {
                @Override
                protected void installDefaults() {
                    super.installDefaults();
                    highlight = border();
                    lightHighlight = border();
                    shadow = border();
                    darkShadow = border();
                    focus = accent();
                }
                @Override
                protected void paintTabBackground(Graphics g, int tabPlacement, int tabIndex, int x, int y, int w, int h, boolean isSelected) {
                    g.setColor(isSelected ? bgPanel() : bgHeader());
                    g.fillRect(x, y, w, h);
                }
                @Override
                protected void paintContentBorder(Graphics g, int tabPlacement, int selectedIndex) {
                    g.setColor(border());
                    int top = calculateTabAreaHeight(tabPlacement, runCount, maxTabHeight);
                    g.drawLine(0, top, tp.getWidth(), top);
                }
            });
            for (int i = 0; i < tp.getTabCount(); i++) {
                tp.setBackgroundAt(i, bgHeader());
                tp.setForegroundAt(i, textMain());
            }
        } else if (c instanceof JPanel || c instanceof JScrollPane || c instanceof JViewport) {
            c.setBackground(bgPanel());
            c.setForeground(textMain());
        } else if (c instanceof JLabel) {
            JLabel l = (JLabel) c;
            if (l.isOpaque()) l.setBackground(bgHeader());
            l.setForeground(textMain());
        } else if (c instanceof JTree) {
            JTree tree = (JTree) c;
            tree.setBackground(bgPanel());
            tree.setForeground(textMain());
            DefaultTreeCellRenderer r = new DefaultTreeCellRenderer();
            r.setBackgroundNonSelectionColor(bgPanel());
            r.setTextNonSelectionColor(textMain());
            r.setBackgroundSelectionColor(accent());
            r.setTextSelectionColor(Color.WHITE);
            tree.setCellRenderer(r);
        } else if (c instanceof JSpinner) {
            JComponent editor = ((JSpinner) c).getEditor();
            if (editor instanceof JSpinner.DefaultEditor) {
                JTextField tf = ((JSpinner.DefaultEditor) editor).getTextField();
                tf.setBackground(bgPanel());
                tf.setForeground(textMain());
                tf.setCaretColor(textMain());
            }
        } else if (c instanceof JButton) {
            JButton btn = (JButton) c;
            if (btn.getPreferredSize().height != 60) {
                btn.setOpaque(true);
                btn.setContentAreaFilled(true);
                btn.setBackground(bgHeader());
                btn.setForeground(textMain());
                btn.setFocusPainted(false);
                btn.setBorder(new CompoundBorder(new LineBorder(border(), 1, true), new EmptyBorder(3, 8, 3, 8)));
            }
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
