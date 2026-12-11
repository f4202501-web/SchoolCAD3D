import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.Path2D;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import java.util.List;

public class Main {
    public static void main(String[] args) {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {}
        SwingUtilities.invokeLater(() -> new CadFrame().setVisible(true));
    }
}

class Vec3 {
    double x, y, z;
    Vec3(double x, double y, double z) { this.x = x; this.y = y; this.z = z; }
    Vec3 add(Vec3 b) { return new Vec3(x + b.x, y + b.y, z + b.z); }
    Vec3 sub(Vec3 b) { return new Vec3(x - b.x, y - b.y, z - b.z); }
    Vec3 cross(Vec3 b) { return new Vec3(y * b.z - z * b.y, z * b.x - x * b.z, x * b.y - y * b.x); }
    double dot(Vec3 b) { return x * b.x + y * b.y + z * b.z; }
    Vec3 normalize() {
        double len = Math.sqrt(x * x + y * y + z * z);
        return len > 1e-5 ? new Vec3(x / len, y / len, z / len) : new Vec3(0, 1, 0);
    }
}

class Face3D {
    int[] idx;
    Face3D(int... idx) { this.idx = idx; }
}

class CadObject {
    String name;
    String type;
    Vec3 pos = new Vec3(0, 10, 0);
    Vec3 size = new Vec3(20, 20, 20);
    Vec3 rot = new Vec3(0, 0, 0);
    Color color = new Color(56, 139, 253);

    List<Vec3> verts = new ArrayList<>();
    List<Face3D> faces = new ArrayList<>();

    CadObject(String name, String type) {
        this.name = name;
        this.type = type;
        buildMesh();
    }

    void buildMesh() {
        verts.clear();
        faces.clear();
        switch (type) {
            case "Куб" -> {
                verts.addAll(List.of(
                    new Vec3(-0.5,-0.5,-0.5), new Vec3(0.5,-0.5,-0.5), new Vec3(0.5,0.5,-0.5), new Vec3(-0.5,0.5,-0.5),
                    new Vec3(-0.5,-0.5, 0.5), new Vec3(0.5,-0.5, 0.5), new Vec3(0.5,0.5, 0.5), new Vec3(-0.5,0.5, 0.5)
                ));
                faces.add(new Face3D(0, 3, 2, 1));
                faces.add(new Face3D(4, 5, 6, 7));
                faces.add(new Face3D(0, 1, 5, 4));
                faces.add(new Face3D(2, 3, 7, 6));
                faces.add(new Face3D(0, 4, 7, 3));
                faces.add(new Face3D(1, 2, 6, 5));
            }
            case "Цилиндр" -> {
                int segs = 20;
                for (int i = 0; i < segs; i++) {
                    double a = 2 * Math.PI * i / segs;
                    double x = Math.cos(a) * 0.5, z = Math.sin(a) * 0.5;
                    verts.add(new Vec3(x, -0.5, z));
                    verts.add(new Vec3(x, 0.5, z));
                }
                int[] bot = new int[segs], top = new int[segs];
                for (int i = 0; i < segs; i++) {
                    int n = (i + 1) % segs;
                    faces.add(new Face3D(i * 2, i * 2 + 1, n * 2 + 1, n * 2));
                    bot[segs - 1 - i] = i * 2;
                    top[i] = i * 2 + 1;
                }
                faces.add(new Face3D(bot));
                faces.add(new Face3D(top));
            }
            case "Конус", "Пирамида" -> {
                int segs = type.equals("Пирамида") ? 4 : 20;
                verts.add(new Vec3(0, 0.5, 0));
                int[] bot = new int[segs];
                for (int i = 0; i < segs; i++) {
                    double a = 2 * Math.PI * i / segs + (segs == 4 ? Math.PI / 4 : 0);
                    verts.add(new Vec3(Math.cos(a) * 0.5, -0.5, Math.sin(a) * 0.5));
                    bot[segs - 1 - i] = i + 1;
                }
                for (int i = 0; i < segs; i++) {
                    int n = (i + 1) % segs;
                    faces.add(new Face3D(0, n + 1, i + 1));
                }
                faces.add(new Face3D(bot));
            }
            case "Сфера" -> {
                int rings = 10, sectors = 16;
                for (int r = 0; r <= rings; r++) {
                    double v = Math.PI * r / rings;
                    double y = Math.cos(v) * 0.5;
                    double rad = Math.sin(v) * 0.5;
                    for (int s = 0; s < sectors; s++) {
                        double u = 2 * Math.PI * s / sectors;
                        verts.add(new Vec3(Math.cos(u) * rad, y, Math.sin(u) * rad));
                    }
                }
                for (int r = 0; r < rings; r++) {
                    for (int s = 0; s < sectors; s++) {
                        int ns = (s + 1) % sectors;
                        faces.add(new Face3D(r * sectors + s, r * sectors + ns, (r + 1) * sectors + ns, (r + 1) * sectors + s));
                    }
                }
            }
        }
    }

    Vec3 transform(Vec3 v) {
        double px = v.x * size.x, py = v.y * size.y, pz = v.z * size.z;
        double rx = Math.toRadians(rot.x), ry = Math.toRadians(rot.y), rz = Math.toRadians(rot.z);

        double y1 = py * Math.cos(rx) - pz * Math.sin(rx);
        double z1 = py * Math.sin(rx) + pz * Math.cos(rx);
        py = y1; pz = z1;

        double x2 = px * Math.cos(ry) + pz * Math.sin(ry);
        double z2 = -px * Math.sin(ry) + pz * Math.cos(ry);
        px = x2; pz = z2;

        double x3 = px * Math.cos(rz) - py * Math.sin(rz);
        double y3 = px * Math.sin(rz) + py * Math.cos(rz);

        return new Vec3(x3 + pos.x, y3 + pos.y, pz + pos.z);
    }
}
class CadFrame extends JFrame {
    private final List<CadObject> objects = new ArrayList<>();
    private CadObject selected = null;
    private final DefaultListModel<String> listModel = new DefaultListModel<>();
    private final JList<String> treeList = new JList<>(listModel);

    private JSpinner spPX, spPY, spPZ, spSX, spSY, spSZ, spRX, spRY, spRZ;
    private JButton btnColor;
    private final ViewportPanel canvas = new ViewportPanel();
    private boolean updatingUI = false;

    private double camYaw = 40, camPitch = 28, camZoom = 2.6;
    private Point lastMouse;
    private int shapeCounter = 1;

    CadFrame() {
        setTitle("Школьный 3D-Конструктор (Мини-CAD на Java для уроков технологии)");
        setSize(1150, 720);
        setLocationRelativeTo(null);
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setLayout(new BorderLayout());

        add(buildLeftPanel(), BorderLayout.WEST);
        add(canvas, BorderLayout.CENTER);
        add(buildRightPanel(), BorderLayout.EAST);

        addShape("Куб");
    }

    private JPanel buildLeftPanel() {
        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setPreferredSize(new Dimension(220, 0));
        p.setBackground(new Color(38, 43, 52));
        p.setBorder(new EmptyBorder(10, 10, 10, 10));

        addHeader(p, "1. ПРИМИТИВЫ");
        for (String s : new String[]{"Куб", "Цилиндр", "Конус", "Пирамида", "Сфера"}) {
            addBtn(p, "+ " + s, new Color(50, 56, 68), () -> addShape(s));
        }

        addHeader(p, "2. ВИДЫ (КОМПАС-3D)");
        addBtn(p, "Изометрия (3D)", new Color(50, 56, 68), () -> { camYaw = 40; camPitch = 28; canvas.repaint(); });
        addBtn(p, "Вид спереди", new Color(50, 56, 68), () -> { camYaw = 0; camPitch = 0; canvas.repaint(); });
        addBtn(p, "Вид сверху", new Color(50, 56, 68), () -> { camYaw = 0; camPitch = 89.9; canvas.repaint(); });
        addBtn(p, "Вид сбоку", new Color(50, 56, 68), () -> { camYaw = 90; camPitch = 0; canvas.repaint(); });

        addHeader(p, "3. ПРОЕКТ И 3D-ПЕЧАТЬ");
        addBtn(p, "Сохранить (.scad)", new Color(50, 56, 68), this::saveProject);
        addBtn(p, "Открыть (.scad)", new Color(50, 56, 68), this::loadProject);
        addBtn(p, "Экспорт в .STL (Принтер)", new Color(31, 111, 235), this::exportSTL);

        addHeader(p, "ДЕРЕВО ДЕТАЛЕЙ");
        treeList.setBackground(new Color(30, 34, 41));
        treeList.setForeground(Color.WHITE);
        treeList.addListSelectionListener(e -> {
            int idx = treeList.getSelectedIndex();
            if (idx >= 0 && idx < objects.size()) selectObj(objects.get(idx));
        });
        JScrollPane scroll = new JScrollPane(treeList);
        scroll.setMaximumSize(new Dimension(200, 180));
        scroll.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(scroll);

        return p;
    }

    private JPanel buildRightPanel() {
        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setPreferredSize(new Dimension(240, 0));
        p.setBackground(new Color(38, 43, 52));
        p.setBorder(new EmptyBorder(10, 10, 10, 10));

        addHeader(p, "ПОЗИЦИЯ (ММ)");
        spPX = addSpinner(p, "X:", -500, 500, 0);
        spPY = addSpinner(p, "Y:", -500, 500, 10);
        spPZ = addSpinner(p, "Z:", -500, 500, 0);

        addHeader(p, "РАЗМЕРЫ (ММ)");
        spSX = addSpinner(p, "Длина:", 1, 500, 20);
        spSY = addSpinner(p, "Высота:", 1, 500, 20);
        spSZ = addSpinner(p, "Ширина:", 1, 500, 20);

        addHeader(p, "ПОВОРОТ (ГРАДУСЫ)");
        spRX = addSpinner(p, "Ось X:", -360, 360, 0);
        spRY = addSpinner(p, "Ось Y:", -360, 360, 0);
        spRZ = addSpinner(p, "Ось Z:", -360, 360, 0);

        addHeader(p, "ОПЕРАЦИИ");
        btnColor = addBtn(p, "Цвет детали", new Color(56, 139, 253), () -> {
            if (selected == null) return;
            Color c = JColorChooser.showDialog(this, "Выберите цвет", selected.color);
            if (c != null) { selected.color = c; btnColor.setBackground(c); canvas.repaint(); }
        });
        addBtn(p, "Дублировать деталь", new Color(50, 56, 68), this::duplicateObj);
        addBtn(p, "Удалить деталь", new Color(142, 36, 36), this::deleteObj);

        return p;
    }
    private void addHeader(JPanel p, String text) {
        JLabel l = new JLabel(text);
        l.setForeground(new Color(139, 148, 158));
        l.setFont(new Font("SansSerif", Font.BOLD, 11));
        l.setBorder(new EmptyBorder(8, 0, 4, 0));
        l.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(l);
    }

    private JButton addBtn(JPanel p, String text, Color bg, Runnable action) {
        JButton b = new JButton(text);
        b.setMaximumSize(new Dimension(210, 28));
        b.setBackground(bg);
        b.setForeground(Color.WHITE);
        b.setFocusPainted(false);
        b.setAlignmentX(Component.LEFT_ALIGNMENT);
        b.addActionListener(e -> action.run());
        p.add(b);
        p.add(Box.createVerticalStrut(4));
        return b;
    }

    private JSpinner addSpinner(JPanel p, String label, int min, int max, int val) {
        JPanel row = new JPanel(new BorderLayout(5, 0));
        row.setBackground(new Color(38, 43, 52));
        row.setMaximumSize(new Dimension(210, 26));
        row.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel l = new JLabel(label);
        l.setForeground(Color.LIGHT_GRAY);
        l.setPreferredSize(new Dimension(60, 24));
        JSpinner sp = new JSpinner(new SpinnerNumberModel(val, min, max, 1));
        sp.addChangeListener(e -> applyUIToObj());
        row.add(l, BorderLayout.WEST);
        row.add(sp, BorderLayout.CENTER);
        p.add(row);
        p.add(Box.createVerticalStrut(4));
        return sp;
    }

    private void addShape(String type) {
        CadObject obj = new CadObject(type + " #" + (shapeCounter++), type);
        objects.add(obj);
        refreshTree();
        selectObj(obj);
    }

    private void refreshTree() {
        listModel.clear();
        for (CadObject o : objects) listModel.addElement(o.name);
        if (selected != null) treeList.setSelectedIndex(objects.indexOf(selected));
    }

    private void selectObj(CadObject obj) {
        selected = obj;
        if (obj == null) return;
        updatingUI = true;
        spPX.setValue((int) obj.pos.x); spPY.setValue((int) obj.pos.y); spPZ.setValue((int) obj.pos.z);
        spSX.setValue((int) obj.size.x); spSY.setValue((int) obj.size.y); spSZ.setValue((int) obj.size.z);
        spRX.setValue((int) obj.rot.x); spRY.setValue((int) obj.rot.y); spRZ.setValue((int) obj.rot.z);
        btnColor.setBackground(obj.color);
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
        CadObject copy = new CadObject(selected.type + " #" + (shapeCounter++), selected.type);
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
        if (selected != null) selectObj(selected); else canvas.repaint();
    }
    private void saveProject() {
        JFileChooser fc = new JFileChooser();
        if (fc.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        List<String> lines = new ArrayList<>();
        for (CadObject o : objects) {
            lines.add(String.format(Locale.US, "%s|%s|%.2f|%.2f|%.2f|%.2f|%.2f|%.2f|%.2f|%.2f|%.2f|%d",
                o.name, o.type, o.pos.x, o.pos.y, o.pos.z, o.size.x, o.size.y, o.size.z, o.rot.x, o.rot.y, o.rot.z, o.color.getRGB()));
        }
        try {
            Files.write(fc.getSelectedFile().toPath(), lines, StandardCharsets.UTF_8);
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(this, "Ошибка сохранения: " + ex.getMessage());
        }
    }

    private void loadProject() {
        JFileChooser fc = new JFileChooser();
        if (fc.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;
        try {
            objects.clear();
            for (String line : Files.readAllLines(fc.getSelectedFile().toPath(), StandardCharsets.UTF_8)) {
                String[] p = line.split("\\|");
                if (p.length < 12) continue;
                CadObject o = new CadObject(p[0], p[1]);
                o.pos = new Vec3(Double.parseDouble(p[2]), Double.parseDouble(p[3]), Double.parseDouble(p[4]));
                o.size = new Vec3(Double.parseDouble(p[5]), Double.parseDouble(p[6]), Double.parseDouble(p[7]));
                o.rot = new Vec3(Double.parseDouble(p[8]), Double.parseDouble(p[9]), Double.parseDouble(p[10]));
                o.color = new Color(Integer.parseInt(p[11]));
                objects.add(o);
            }
            refreshTree();
            if (!objects.isEmpty()) selectObj(objects.get(0));
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Ошибка загрузки: " + ex.getMessage());
        }
    }

    private void exportSTL() {
        if (objects.isEmpty()) return;
        JFileChooser fc = new JFileChooser();
        fc.setSelectedFile(new File("model_3d.stl"));
        if (fc.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        StringBuilder sb = new StringBuilder("solid SchoolCAD3D\n");
        for (CadObject o : objects) {
            List<Vec3> wv = new ArrayList<>();
            for (Vec3 v : o.verts) wv.add(o.transform(v));
            for (Face3D f : o.faces) {
                for (int i = 1; i < f.idx.length - 1; i++) {
                    Vec3 a = wv.get(f.idx[0]), b = wv.get(f.idx[i]), c = wv.get(f.idx[i + 1]);
                    Vec3 n = b.sub(a).cross(c.sub(a)).normalize();
                    sb.append(String.format(Locale.US, "  facet normal %.4f %.4f %.4f\n    outer loop\n", n.x, n.y, n.z));
                    sb.append(String.format(Locale.US, "      vertex %.4f %.4f %.4f\n", a.x, a.y, a.z));
                    sb.append(String.format(Locale.US, "      vertex %.4f %.4f %.4f\n", b.x, b.y, b.z));
                    sb.append(String.format(Locale.US, "      vertex %.4f %.4f %.4f\n    endloop\n  endfacet\n", c.x, c.y, c.z));
                }
            }
        }
        sb.append("endsolid SchoolCAD3D\n");
        try {
            Files.writeString(fc.getSelectedFile().toPath(), sb.toString(), StandardCharsets.UTF_8);
            JOptionPane.showMessageDialog(this, "Модель успешно экспортирована в .STL для 3D-принтера!");
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(this, "Ошибка экспорта: " + ex.getMessage());
        }
    }

    class ViewportPanel extends JPanel {
        ViewportPanel() {
            setBackground(new Color(22, 25, 31));
            addMouseListener(new MouseAdapter() {
                public void mousePressed(MouseEvent e) { lastMouse = e.getPoint(); }
            });
            addMouseMotionListener(new MouseMotionAdapter() {
                public void mouseDragged(MouseEvent e) {
                    if (lastMouse == null) return;
                    camYaw += (e.getX() - lastMouse.x) * 0.5;
                    camPitch = Math.max(-89.9, Math.min(89.9, camPitch + (e.getY() - lastMouse.y) * 0.5));
                    lastMouse = e.getPoint();
                    repaint();
                }
            });
            addMouseWheelListener(e -> {
                camZoom = Math.max(0.5, Math.min(10.0, camZoom - e.getWheelRotation() * 0.25));
                repaint();
            });
        }

        private double[] project(Vec3 p) {
            double yaw = Math.toRadians(camYaw), pitch = Math.toRadians(camPitch);
            double x1 = p.x * Math.cos(yaw) - p.z * Math.sin(yaw);
            double z1 = p.x * Math.sin(yaw) + p.z * Math.cos(yaw);
            double y2 = p.y * Math.cos(pitch) - z1 * Math.sin(pitch);
            double z2 = p.y * Math.sin(pitch) + z1 * Math.cos(pitch);
            return new double[]{getWidth() / 2.0 + x1 * camZoom, getHeight() / 2.0 - y2 * camZoom, z2};
        }

        @Override
        protected void paintComponent(Graphics g0) {
            super.paintComponent(g0);
            Graphics2D g = (Graphics2D) g0;
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            g.setColor(new Color(48, 54, 61));
            for (int i = -100; i <= 100; i += 20) {
                double[] a1 = project(new Vec3(i, 0, -100)), a2 = project(new Vec3(i, 0, 100));
                g.drawLine((int) a1[0], (int) a1[1], (int) a2[0], (int) a2[1]);
                double[] b1 = project(new Vec3(-100, 0, i)), b2 = project(new Vec3(100, 0, i));
                g.drawLine((int) b1[0], (int) b1[1], (int) b2[0], (int) b2[1]);
            }

            class Poly {
                double depth; Path2D path; Color fill; boolean isSel;
                Poly(double d, Path2D p, Color c, boolean s) { depth = d; path = p; fill = c; isSel = s; }
            }
            List<Poly> polys = new ArrayList<>();
            Vec3 light = new Vec3(0.4, 0.8, 0.5).normalize();

            for (CadObject o : objects) {
                List<Vec3> wv = new ArrayList<>();
                for (Vec3 v : o.verts) wv.add(o.transform(v));
                for (Face3D f : o.faces) {
                    Vec3 v0 = wv.get(f.idx[0]), v1 = wv.get(f.idx[1]), v2 = wv.get(f.idx[2]);
                    Vec3 norm = v1.sub(v0).cross(v2.sub(v0)).normalize();
                    double shade = Math.max(0.3, Math.min(1.0, 0.45 + 0.55 * Math.max(0, norm.dot(light))));
                    Color c = new Color((int)(o.color.getRed() * shade), (int)(o.color.getGreen() * shade), (int)(o.color.getBlue() * shade));

                    Path2D path = new Path2D.Double();
                    double avgD = 0;
                    for (int i = 0; i < f.idx.length; i++) {
                        double[] pr = project(wv.get(f.idx[i]));
                        if (i == 0) path.moveTo(pr[0], pr[1]); else path.lineTo(pr[0], pr[1]);
                        avgD += pr[2];
                    }
                    path.closePath();
                    polys.add(new Poly(avgD / f.idx.length, path, c, o == selected));
                }
            }

            polys.sort(Comparator.comparingDouble(p -> p.depth));
            for (Poly p : polys) {
                g.setColor(p.fill);
                g.fill(p.path);
                g.setColor(p.isSel ? Color.ORANGE : new Color(20, 24, 30));
                g.draw(p.path);
            }

            g.setColor(Color.LIGHT_GRAY);
            g.drawString("Зажмите мышь — вращать камеру | Колёсико — приблизить", 14, getHeight() - 14);
        }
    }
}
