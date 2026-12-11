import javax.swing.*;
import javax.swing.border.*;
import javax.swing.tree.*;
import java.awt.*;
import java.io.File;
import java.util.*;
import java.util.List;

public class Main {
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new KompasMainFrame().setVisible(true));
    }
}

class KompasMainFrame extends JFrame {
    private final List<CadObject> objects = new ArrayList<>();
    private CadObject selected = null;

    private DefaultMutableTreeNode rootNode, bodiesNode;
    private JTree tree;
    private JSpinner spPX, spPY, spPZ, spSX, spSY, spSZ, spRX, spRY, spRZ;
    private JButton btnColor;
    private JLabel statusLabel;
    private KompasViewport canvas;
    private boolean updatingUI = false;
    private int shapeCounter = 1;

    private final Color KOMPAS_BG = new Color(240, 240, 240);
    private final Color KOMPAS_BORDER = new Color(200, 200, 200);
    private final Color KOMPAS_ACCENT = new Color(0, 120, 215);

    KompasMainFrame() {
        setTitle("КОМПАС-3D Учебная версия v2.0 — [Деталь.m3d]");
        setSize(1200, 760);
        setLocationRelativeTo(null);
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setLayout(new BorderLayout());

        canvas = new KompasViewport(objects, this::selectObj, this::deleteObj);

        JPanel topArea = new JPanel(new BorderLayout());
        topArea.add(buildMenuBar(), BorderLayout.NORTH);
        topArea.add(buildRibbon(), BorderLayout.CENTER);
        add(topArea, BorderLayout.NORTH);

        JSplitPane leftSplit = new JSplitPane(JSplitPane.VERTICAL_SPLIT, buildTreePanel(), buildParamsPanel());
        leftSplit.setDividerLocation(260);
        leftSplit.setPreferredSize(new Dimension(290, 0));
        leftSplit.setBorder(new MatteBorder(0, 0, 0, 1, KOMPAS_BORDER));
        add(leftSplit, BorderLayout.WEST);

        add(canvas, BorderLayout.CENTER);
        add(buildStatusBar(), BorderLayout.SOUTH);

        addQuickShape("Выдавливание", "Прямоугольник", false, 40, 15, 40);
    }

    private JMenuBar buildMenuBar() {
        JMenuBar mb = new JMenuBar();
        mb.setBackground(Color.WHITE);
        mb.setBorder(new MatteBorder(0, 0, 1, 0, KOMPAS_BORDER));

        JMenu mFile = new JMenu("Файл");
        mFile.add(menuItem("Создать деталь", () -> { objects.clear(); shapeCounter = 1; refreshTree(); selected = null; canvas.repaint(); }));
        mFile.add(menuItem("Открыть проект (.scad)...", this::loadProject));
        mFile.add(menuItem("Сохранить проект (.scad)...", this::saveProject));
        mFile.addSeparator();
        mFile.add(menuItem("Создать чертёж по ГОСТ...", () -> new DrawingDialog(this, objects).setVisible(true)));
        mFile.add(menuItem("Экспорт в .STL (3D-принтер)...", this::exportSTL));
        mFile.addSeparator();
        mFile.add(menuItem("Выход", () -> System.exit(0)));

        JMenu mOps = new JMenu("Операции");
        mOps.add(menuItem("Эскиз -> Элемент выдавливания...", () -> openSketch(false)));
        mOps.add(menuItem("Эскиз -> Вырезать выдавливанием (Отверстие)...", () -> openSketch(true)));
        mOps.addSeparator();
        mOps.add(menuItem("Добавить Конус", () -> addQuickShape("Вращение", "Конус", false, 24, 30, 24)));
        mOps.add(menuItem("Добавить Пирамиду", () -> addQuickShape("Пирамида", "Пирамида", false, 24, 30, 24)));
        mOps.add(menuItem("Добавить Сферу", () -> addQuickShape("Сфера", "Сфера", false, 24, 24, 24)));

        JMenu mView = new JMenu("Вид");
        mView.add(menuItem("Изометрия XYZ", () -> setView(40, 28)));
        mView.add(menuItem("Спереди (Главный вид)", () -> setView(0, 0)));
        mView.add(menuItem("Сверху (Вид в плане)", () -> setView(0, 89.9)));
        mView.add(menuItem("Слева (Боковой вид)", () -> setView(90, 0)));

        JMenu mHelp = new JMenu("Урок / Задания");
        mHelp.add(menuItem("Практические работы (5–9 классы)", this::showLessons));

        mb.add(mFile); mb.add(mOps); mb.add(mView); mb.add(mHelp);
        return mb;
    }

    private JMenuItem menuItem(String text, Runnable r) {
        JMenuItem mi = new JMenuItem(text);
        mi.addActionListener(e -> r.run());
        return mi;
    }

    private JTabbedPane buildRibbon() {
        JTabbedPane tabs = new JTabbedPane();
        tabs.setBackground(KOMPAS_BG);
        tabs.setFont(new Font("Tahoma", Font.PLAIN, 12));

        JPanel pSolid = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 6));
        pSolid.setBackground(Color.WHITE);
        pSolid.add(ribbonBtn("Эскиз + Выдавить", "Создать объём\nиз контура", 1, () -> openSketch(false)));
        pSolid.add(ribbonBtn("Вырезать", "Отверстие или\nпаз в детали", 2, () -> openSketch(true)));
        pSolid.add(new JSeparator(SwingConstants.VERTICAL));
        pSolid.add(ribbonBtn("Конус", "Тело\nвращения", 3, () -> addQuickShape("Вращение", "Конус", false, 24, 30, 24)));
        pSolid.add(ribbonBtn("Пирамида", "Гранёное\nтело", 3, () -> addQuickShape("Пирамида", "Пирамида", false, 24, 30, 24)));
        pSolid.add(ribbonBtn("Сфера", "Шар /\nПолусфера", 3, () -> addQuickShape("Сфера", "Сфера", false, 24, 24, 24)));
        pSolid.add(new JSeparator(SwingConstants.VERTICAL));
        pSolid.add(ribbonBtn("Копировать", "Дублировать\nэлемент", 0, this::duplicateObj));
        pSolid.add(ribbonBtn("Удалить", "Удалить\nэлемент (Del)", 4, this::deleteObj));

        JPanel pDraw = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 6));
        pDraw.setBackground(Color.WHITE);
        pDraw.add(ribbonBtn("Чертёж ГОСТ", "3 вида + рамка\nи штамп", 5, () -> new DrawingDialog(this, objects).setVisible(true)));
        pDraw.add(ribbonBtn("Изометрия", "Вид XYZ", 0, () -> setView(40, 28)));
        pDraw.add(ribbonBtn("Спереди", "Главный вид", 0, () -> setView(0, 0)));
        pDraw.add(ribbonBtn("Сверху", "Вид в плане", 0, () -> setView(0, 89.9)));
        pDraw.add(ribbonBtn("Слева", "Боковой вид", 0, () -> setView(90, 0)));

        JPanel pFile = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 6));
        pFile.setBackground(Color.WHITE);
        pFile.add(ribbonBtn("Сохранить", "Файл .scad", 0, this::saveProject));
        pFile.add(ribbonBtn("Открыть", "Файл .scad", 0, this::loadProject));
        pFile.add(ribbonBtn("Экспорт STL", "Для 3D-принтера", 5, this::exportSTL));
        pFile.add(ribbonBtn("Задания", "Урок 5-9 кл.", 0, this::showLessons));

        tabs.addTab("Твердотельное моделирование", pSolid);
        tabs.addTab("Чертёж и виды", pDraw);
        tabs.addTab("Файл и 3D-печать", pFile);
        return tabs;
    }

    private JButton ribbonBtn(String title, String sub, int iconType, Runnable act) {
        JButton b = new JButton("<html><center><b>" + title + "</b><br><font size='2' color='#555555'>" + sub.replace("\n", "<br>") + "</font></center></html>");
        b.setPreferredSize(new Dimension(112, 54));
        b.setBackground(new Color(248, 249, 251));
        b.setForeground(Color.BLACK);
        b.setFocusPainted(false);
        b.setBorder(new LineBorder(iconType == 2 ? new Color(220, 140, 140) : KOMPAS_BORDER));
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.addActionListener(e -> act.run());
        return b;
    }
    private JPanel buildTreePanel() {
        JPanel p = new JPanel(new BorderLayout());
        p.setBackground(Color.WHITE);
        JLabel hdr = new JLabel("  Дерево построения");
        hdr.setOpaque(true);
        hdr.setBackground(new Color(228, 232, 238));
        hdr.setPreferredSize(new Dimension(0, 24));
        hdr.setFont(new Font("Tahoma", Font.BOLD, 11));
        p.add(hdr, BorderLayout.NORTH);

        rootNode = new DefaultMutableTreeNode("Деталь.m3d");
        DefaultMutableTreeNode originNode = new DefaultMutableTreeNode("Начало координат");
        originNode.add(new DefaultMutableTreeNode("Плоскость XY"));
        originNode.add(new DefaultMutableTreeNode("Плоскость XZ"));
        originNode.add(new DefaultMutableTreeNode("Плоскость YZ"));
        rootNode.add(originNode);

        bodiesNode = new DefaultMutableTreeNode("Операции и тела");
        rootNode.add(bodiesNode);

        tree = new JTree(rootNode);
        tree.setFont(new Font("Tahoma", Font.PLAIN, 12));
        tree.addTreeSelectionListener(e -> {
            DefaultMutableTreeNode node = (DefaultMutableTreeNode) tree.getLastSelectedPathComponent();
            if (node == null || node.getParent() != bodiesNode) return;
            int idx = bodiesNode.getIndex(node);
            if (idx >= 0 && idx < objects.size()) selectObj(objects.get(idx));
        });
        p.add(new JScrollPane(tree), BorderLayout.CENTER);
        return p;
    }

    private JPanel buildParamsPanel() {
        JPanel p = new JPanel(new BorderLayout());
        p.setBackground(KOMPAS_BG);
        JLabel hdr = new JLabel("  Параметры операции");
        hdr.setOpaque(true);
        hdr.setBackground(new Color(228, 232, 238));
        hdr.setPreferredSize(new Dimension(0, 24));
        hdr.setFont(new Font("Tahoma", Font.BOLD, 11));
        p.add(hdr, BorderLayout.NORTH);

        JPanel form = new JPanel();
        form.setLayout(new BoxLayout(form, BoxLayout.Y_AXIS));
        form.setBackground(KOMPAS_BG);
        form.setBorder(new EmptyBorder(6, 10, 6, 10));

        addGroup(form, "Размеры эскиза и выдавливания (мм)");
        spSX = addRow(form, "Ширина (X):", 1, 500, 40);
        spSY = addRow(form, "Высота (Y):", 1, 500, 15);
        spSZ = addRow(form, "Глубина (Z):", 1, 500, 40);

        addGroup(form, "Смещение от центра (мм)");
        spPX = addRow(form, "Ось X:", -500, 500, 0);
        spPY = addRow(form, "Ось Y:", -500, 500, 7);
        spPZ = addRow(form, "Ось Z:", -500, 500, 0);

        addGroup(form, "Поворот (градусы)");
        spRX = addRow(form, "Угол X:", -360, 360, 0);
        spRY = addRow(form, "Угол Y:", -360, 360, 0);
        spRZ = addRow(form, "Угол Z:", -360, 360, 0);

        addGroup(form, "Свойства поверхности");
        btnColor = new JButton("Цвет материала");
        btnColor.setMaximumSize(new Dimension(260, 26));
        btnColor.setAlignmentX(Component.LEFT_ALIGNMENT);
        btnColor.addActionListener(e -> {
            if (selected == null) return;
            Color c = JColorChooser.showDialog(this, "Цвет материала", selected.color);
            if (c != null) { selected.color = c; btnColor.setBackground(c); canvas.repaint(); }
        });
        form.add(btnColor);

        p.add(new JScrollPane(form), BorderLayout.CENTER);
        return p;
    }

    private JPanel buildStatusBar() {
        JPanel sb = new JPanel(new BorderLayout());
        sb.setBackground(new Color(232, 235, 240));
        sb.setBorder(new MatteBorder(1, 0, 0, 0, KOMPAS_BORDER));
        statusLabel = new JLabel("  КОМПАС-3D Учебный | ЛКМ — выбор | Зажать мышь — вращать | Колёсико — масштаб");
        statusLabel.setFont(new Font("Tahoma", Font.PLAIN, 11));
        statusLabel.setPreferredSize(new Dimension(0, 22));
        sb.add(statusLabel, BorderLayout.WEST);
        return sb;
    }
    private void addGroup(JPanel p, String title) {
        JLabel l = new JLabel(title);
        l.setFont(new Font("Tahoma", Font.BOLD, 11));
        l.setForeground(KOMPAS_ACCENT);
        l.setBorder(new EmptyBorder(6, 0, 3, 0));
        l.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(l);
    }

    private JSpinner addRow(JPanel p, String label, int min, int max, int val) {
        JPanel row = new JPanel(new BorderLayout(4, 0));
        row.setBackground(KOMPAS_BG);
        row.setMaximumSize(new Dimension(260, 24));
        row.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel l = new JLabel(label);
        l.setFont(new Font("Tahoma", Font.PLAIN, 11));
        l.setPreferredSize(new Dimension(95, 22));
        JSpinner sp = new JSpinner(new SpinnerNumberModel(val, min, max, 1));
        sp.addChangeListener(e -> applyUIToObj());
        row.add(l, BorderLayout.WEST);
        row.add(sp, BorderLayout.CENTER);
        p.add(row);
        p.add(Box.createVerticalStrut(3));
        return sp;
    }

    private void setView(double yaw, double pitch) {
        canvas.camYaw = yaw;
        canvas.camPitch = pitch;
        canvas.repaint();
    }

    private void openSketch(boolean cutMode) {
        SketchDialog dlg = new SketchDialog(this, cutMode);
        dlg.setVisible(true);
        if (!dlg.confirmed) return;
        String op = cutMode ? "Вырез выдавливанием" : "Элемент выдавливания";
        addQuickShape(op, dlg.shape, cutMode, dlg.widthMm, dlg.heightMm, dlg.depthMm);
    }

    private void addQuickShape(String opType, String sketchShape, boolean isCut, double w, double h, double d) {
        CadObject obj = new CadObject(opType + ":" + (shapeCounter++), opType, sketchShape, isCut);
        obj.size = new Vec3(w, h, d);
        obj.pos = new Vec3(0, h / 2.0, 0);
        objects.add(obj);
        refreshTree();
        selectObj(obj);
    }

    private void refreshTree() {
        bodiesNode.removeAllChildren();
        for (CadObject o : objects) bodiesNode.add(new DefaultMutableTreeNode(o.name));
        ((DefaultTreeModel) tree.getModel()).reload();
        for (int i = 0; i < tree.getRowCount(); i++) tree.expandRow(i);
    }

    private void selectObj(CadObject obj) {
        selected = obj;
        canvas.selected = obj;
        if (obj == null) { canvas.repaint(); return; }
        updatingUI = true;
        spPX.setValue((int) obj.pos.x); spPY.setValue((int) obj.pos.y); spPZ.setValue((int) obj.pos.z);
        spSX.setValue((int) obj.size.x); spSY.setValue((int) obj.size.y); spSZ.setValue((int) obj.size.z);
        spRX.setValue((int) obj.rot.x); spRY.setValue((int) obj.rot.y); spRZ.setValue((int) obj.rot.z);
        btnColor.setBackground(obj.color);
        statusLabel.setText("  Выбрано: " + obj.name + " [" + obj.sketchShape + "] | Габариты: " + (int)obj.size.x + "×" + (int)obj.size.y + "×" + (int)obj.size.z + " мм");
        updatingUI = false;
        canvas.repaint();
    }

    private void applyUIToObj() {
        if (updatingUI || selected == null) return;
        selected.pos = new Vec3(((Number) spPX.getValue()).doubleValue(), ((Number) spPY.getValue()).doubleValue(), ((Number) spPZ.getValue()).doubleValue());
        selected.size = new Vec3(((Number) spSX.getValue()).doubleValue(), ((Number) spSY.getValue()).doubleValue(), ((Number) spSZ.getValue()).doubleValue());
        selected.rot = new Vec3(((Number) spRX.getValue()).doubleValue(), ((Number) spRY.getValue()).doubleValue(), ((Number) spRZ.getValue()).doubleValue());
        canvas.repaint();
    }

    private void duplicateObj() {
        if (selected == null) return;
        CadObject copy = new CadObject(selected.opType + ":" + (shapeCounter++), selected.opType, selected.sketchShape, selected.isCut);
        copy.pos = selected.pos.add(new Vec3(25, 0, 0));
        copy.size = new Vec3(selected.size.x, selected.size.y, selected.size.z);
        copy.rot = new Vec3(selected.rot.x, selected.rot.y, selected.rot.z);
        copy.color = selected.color;
        objects.add(copy);
        refreshTree();
        selectObj(copy);
    }

    private void deleteObj() {
        if (selected == null) return;
        objects.remove(selected);
        selected = objects.isEmpty() ? null : objects.get(objects.size() - 1);
        refreshTree();
        selectObj(selected);
    }

    private void showLessons() {
        JOptionPane.showMessageDialog(this,
            "Практические задания по программе 5–9 классов:\n\n" +
            "1. [5–6 класс] Пластина с отверстием (Брелок):\n" +
            "   Нажмите «Эскиз + Выдавить» (Прямоугольник 60×6×30 мм), затем «Вырезать» (Окружность 8×10×8 мм, X = -22 мм).\n\n" +
            "2. [7–8 класс] Гайка шестигранная:\n" +
            "   Выдавите «Шестигранник» (30×12×30 мм), затем сделайте сквозной вырез «Окружность» (14×16×14 мм) по центру.\n\n" +
            "3. [9 класс] Оформление чертежа и 3D-печать:\n" +
            "   Откройте вкладку «Чертёж и виды» -> «Чертёж ГОСТ», проверьте 3 проекции и сохраните в .STL.",
            "Методические задания для урока", JOptionPane.INFORMATION_MESSAGE);
    }

    private void saveProject() {
        JFileChooser fc = new JFileChooser();
        fc.setSelectedFile(new File("Detal_1.scad"));
        if (fc.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        try { CadStorage.save(fc.getSelectedFile(), objects); } catch (Exception ignored) {}
    }

    private void loadProject() {
        JFileChooser fc = new JFileChooser();
        if (fc.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;
        try {
            objects.clear();
            objects.addAll(CadStorage.load(fc.getSelectedFile()));
            refreshTree();
            selectObj(objects.isEmpty() ? null : objects.get(0));
        } catch (Exception ignored) {}
    }

    private void exportSTL() {
        if (objects.isEmpty()) return;
        JFileChooser fc = new JFileChooser();
        fc.setSelectedFile(new File("Detal_1.stl"));
        if (fc.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        try {
            CadStorage.exportStl(fc.getSelectedFile(), objects);
            JOptionPane.showMessageDialog(this, "Деталь сохранена в формат STL для 3D-принтера!");
        } catch (Exception ignored) {}
    }
}
