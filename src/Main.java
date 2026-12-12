import javax.swing.*;
import javax.swing.border.*;
import javax.swing.tree.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import java.util.List;
import java.util.function.Consumer;

public class Main {
    public static void main(String[] args) {
        CadTheme.applySystemLook();
        SwingUtilities.invokeLater(() -> new CosmoMainFrame().setVisible(true));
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
    String name, opType, sketchShape;
    boolean isCut;
    Vec3 pos = new Vec3(0, 10, 0), size = new Vec3(30, 20, 30), rot = new Vec3(0, 0, 0);
    Color color = new Color(165, 185, 205);
    List<Vec3> verts = new ArrayList<>();
    List<Face3D> faces = new ArrayList<>();

    CadObject(String name, String opType, String sketchShape, boolean isCut) {
        this.name = name; this.opType = opType; this.sketchShape = sketchShape; this.isCut = isCut;
        if (isCut) { this.color = new Color(235, 110, 100); this.size = new Vec3(12, 26, 12); }
        buildMesh();
    }

    double getVolumeCm3() {
        double vMm3 = size.x * size.y * size.z;
        if ("Окружность".equals(sketchShape)) vMm3 = Math.PI * (size.x / 2.0) * (size.z / 2.0) * size.y;
        else if ("Конус".equals(sketchShape)) vMm3 = (Math.PI * (size.x / 2.0) * (size.z / 2.0) * size.y) / 3.0;
        else if ("Пирамида".equals(sketchShape)) vMm3 = (size.x * size.z * size.y) / 3.0;
        else if ("Сфера".equals(sketchShape)) vMm3 = (4.0 / 3.0) * Math.PI * (size.x / 2.0) * (size.y / 2.0) * (size.z / 2.0);
        return vMm3 / 1000.0;
    }

    void buildMesh() {
        verts.clear(); faces.clear();
        if ("Прямоугольник".equals(sketchShape)) {
            verts.addAll(Arrays.asList(
                new Vec3(-0.5,-0.5,-0.5), new Vec3(0.5,-0.5,-0.5), new Vec3(0.5,0.5,-0.5), new Vec3(-0.5,0.5,-0.5),
                new Vec3(-0.5,-0.5, 0.5), new Vec3(0.5,-0.5, 0.5), new Vec3(0.5,0.5, 0.5), new Vec3(-0.5,0.5, 0.5)
            ));
            faces.add(new Face3D(0,3,2,1)); faces.add(new Face3D(4,5,6,7)); faces.add(new Face3D(0,1,5,4));
            faces.add(new Face3D(2,3,7,6)); faces.add(new Face3D(0,4,7,3)); faces.add(new Face3D(1,2,6,5));
        } else if ("Окружность".equals(sketchShape) || "Шестигранник".equals(sketchShape)) {
            int segs = "Шестигранник".equals(sketchShape) ? 6 : 24;
            for (int i = 0; i < segs; i++) {
                double a = 2 * Math.PI * i / segs;
                double x = Math.cos(a) * 0.5, z = Math.sin(a) * 0.5;
                verts.add(new Vec3(x, -0.5, z)); verts.add(new Vec3(x, 0.5, z));
            }
            int[] bot = new int[segs], top = new int[segs];
            for (int i = 0; i < segs; i++) {
                int n = (i + 1) % segs;
                faces.add(new Face3D(i * 2, i * 2 + 1, n * 2 + 1, n * 2));
                bot[segs - 1 - i] = i * 2; top[i] = i * 2 + 1;
            }
            faces.add(new Face3D(bot)); faces.add(new Face3D(top));
        } else if ("Конус".equals(sketchShape) || "Пирамида".equals(sketchShape)) {
            int segs = "Пирамида".equals(sketchShape) ? 4 : 24;
            verts.add(new Vec3(0, 0.5, 0));
            int[] bot = new int[segs];
            for (int i = 0; i < segs; i++) {
                double a = 2 * Math.PI * i / segs + (segs == 4 ? Math.PI / 4 : 0);
                verts.add(new Vec3(Math.cos(a) * 0.5, -0.5, Math.sin(a) * 0.5));
                bot[segs - 1 - i] = i + 1;
            }
            for (int i = 0; i < segs; i++) faces.add(new Face3D(0, (i + 1) % segs + 1, i + 1));
            faces.add(new Face3D(bot));
        } else if ("Сфера".equals(sketchShape)) {
            int rings = 10, sectors = 16;
            for (int r = 0; r <= rings; r++) {
                double v = Math.PI * r / rings, y = Math.cos(v) * 0.5, rad = Math.sin(v) * 0.5;
                for (int s = 0; s < sectors; s++) {
                    double u = 2 * Math.PI * s / sectors;
                    verts.add(new Vec3(Math.cos(u) * rad, y, Math.sin(u) * rad));
                }
            }
            for (int r = 0; r < rings; r++)
                for (int s = 0; s < sectors; s++) {
                    int ns = (s + 1) % sectors;
                    faces.add(new Face3D(r * sectors + s, r * sectors + ns, (r + 1) * sectors + ns, (r + 1) * sectors + s));
                }
        }
    }

    Vec3 transform(Vec3 v) {
        double px = v.x * size.x, py = v.y * size.y, pz = v.z * size.z;
        double rx = Math.toRadians(rot.x), ry = Math.toRadians(rot.y), rz = Math.toRadians(rot.z);
        double y1 = py * Math.cos(rx) - pz * Math.sin(rx), z1 = py * Math.sin(rx) + pz * Math.cos(rx);
        py = y1; pz = z1;
        double x2 = px * Math.cos(ry) + pz * Math.sin(ry), z2 = -px * Math.sin(ry) + pz * Math.cos(ry);
        px = x2; pz = z2;
        double x3 = px * Math.cos(rz) - py * Math.sin(rz), y3 = px * Math.sin(rz) + py * Math.cos(rz);
        return new Vec3(x3 + pos.x, y3 + pos.y, pz + pos.z);
    }
}

class CadStorage {
    static void save(File f, List<CadObject> objects) throws Exception {
        List<String> lines = new ArrayList<>();
        for (CadObject o : objects) {
            lines.add(String.format(Locale.US, "%s|%s|%s|%b|%.2f|%.2f|%.2f|%.2f|%.2f|%.2f|%.2f|%.2f|%.2f|%d",
                o.name, o.opType, o.sketchShape, o.isCut, o.pos.x, o.pos.y, o.pos.z,
                o.size.x, o.size.y, o.size.z, o.rot.x, o.rot.y, o.rot.z, o.color.getRGB()));
        }
        Files.write(f.toPath(), lines, StandardCharsets.UTF_8);
    }

    static List<CadObject> load(File f) throws Exception {
        List<CadObject> list = new ArrayList<>();
        for (String line : Files.readAllLines(f.toPath(), StandardCharsets.UTF_8)) {
            String[] p = line.split("\\|");
            if (p.length < 14) continue;
            CadObject o = new CadObject(p[0], p[1], p[2], Boolean.parseBoolean(p[3]));
            o.pos = new Vec3(Double.parseDouble(p[4]), Double.parseDouble(p[5]), Double.parseDouble(p[6]));
            o.size = new Vec3(Double.parseDouble(p[7]), Double.parseDouble(p[8]), Double.parseDouble(p[9]));
            o.rot = new Vec3(Double.parseDouble(p[10]), Double.parseDouble(p[11]), Double.parseDouble(p[12]));
            o.color = new Color(Integer.parseInt(p[13]));
            list.add(o);
        }
        return list;
    }

    static void exportStl(File f, List<CadObject> objects) throws Exception {
        StringBuilder sb = new StringBuilder("solid CosmoCAD3D\n");
        for (CadObject o : objects) {
            if (o.isCut) continue;
            List<Vec3> wv = new ArrayList<>();
            for (Vec3 v : o.verts) wv.add(o.transform(v));
            for (Face3D f3 : o.faces) {
                for (int i = 1; i < f3.idx.length - 1; i++) {
                    Vec3 a = wv.get(f3.idx[0]), b = wv.get(f3.idx[i]), c = wv.get(f3.idx[i + 1]);
                    Vec3 n = b.sub(a).cross(c.sub(a)).normalize();
                    sb.append(String.format(Locale.US, "  facet normal %.4f %.4f %.4f\n    outer loop\n", n.x, n.y, n.z));
                    sb.append(String.format(Locale.US, "      vertex %.4f %.4f %.4f\n", a.x, a.y, a.z));
                    sb.append(String.format(Locale.US, "      vertex %.4f %.4f %.4f\n", b.x, b.y, b.z));
                    sb.append(String.format(Locale.US, "      vertex %.4f %.4f %.4f\n    endloop\n  endfacet\n", c.x, c.y, c.z));
                }
            }
        }
        sb.append("endsolid CosmoCAD3D\n");
        Files.write(f.toPath(), sb.toString().getBytes(StandardCharsets.UTF_8));
    }
}
class CosmoViewport extends JPanel {
    final List<CadObject> objects;
    CadObject selected = null;
    double camYaw = 40, camPitch = 28, camZoom = 2.8;
    boolean wireframe = false;
    private Point lastMouse, pressMouse;
    private final Consumer<CadObject> onSelect;
    private final Runnable onDelete;

    class Poly {
        double depth; Path2D path; Color fill; CadObject owner;
        Poly(double d, Path2D p, Color c, CadObject o) { depth = d; path = p; fill = c; owner = o; }
    }
    private List<Poly> lastPolys = new ArrayList<>();

    CosmoViewport(List<CadObject> objects, Consumer<CadObject> onSelect, Runnable onDelete) {
        this.objects = objects; this.onSelect = onSelect; this.onDelete = onDelete;
        setLayout(new FlowLayout(FlowLayout.RIGHT, 8, 8));

        JPanel hud = new JPanel(new FlowLayout(FlowLayout.CENTER, 4, 3));
        hud.setBackground(CadTheme.bgPanel());
        hud.setBorder(new LineBorder(CadTheme.border(), 1, true));
        hud.add(hudBtn("Изометрия", () -> setAngles(40, 28)));
        hud.add(hudBtn("Спереди", () -> setAngles(0, 0)));
        hud.add(hudBtn("Сверху", () -> setAngles(0, 89.9)));
        hud.add(hudBtn("Слева", () -> setAngles(90, 0)));
        hud.add(hudBtn("Каркас", () -> { wireframe = !wireframe; repaint(); }));
        hud.add(hudBtn("Тема", () -> {
            CadTheme.darkMode = !CadTheme.darkMode;
            hud.setBackground(CadTheme.bgPanel());
            hud.setBorder(new LineBorder(CadTheme.border(), 1, true));
            for (Component c : hud.getComponents()) {
                c.setBackground(CadTheme.bgPanel());
                c.setForeground(CadTheme.textMain());
            }
            Window w = SwingUtilities.getWindowAncestor(this);
            if (w instanceof CosmoMainFrame) ((CosmoMainFrame) w).refreshTheme();
        }));
        add(hud);

        addMouseListener(new MouseAdapter() {
            public void mousePressed(MouseEvent e) { lastMouse = e.getPoint(); pressMouse = e.getPoint(); }
            public void mouseReleased(MouseEvent e) {
                if (pressMouse != null && pressMouse.distance(e.getPoint()) < 4) {
                    for (int i = lastPolys.size() - 1; i >= 0; i--) {
                        if (lastPolys.get(i).path.contains(e.getPoint())) { onSelect.accept(lastPolys.get(i).owner); return; }
                    }
                }
            }
        });
        addMouseMotionListener(new MouseMotionAdapter() {
            public void mouseDragged(MouseEvent e) {
                if (lastMouse == null) return;
                camYaw += (e.getX() - lastMouse.x) * 0.5;
                camPitch = Math.max(-89.9, Math.min(89.9, camPitch + (e.getY() - lastMouse.y) * 0.5));
                lastMouse = e.getPoint(); repaint();
            }
        });
        addMouseWheelListener(e -> { camZoom = Math.max(0.5, Math.min(10.0, camZoom - e.getWheelRotation() * 0.25)); repaint(); });
        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(KeyEvent.VK_DELETE, 0), "del");
        getActionMap().put("del", new AbstractAction() { public void actionPerformed(ActionEvent e) { onDelete.run(); } });
    }

    private JButton hudBtn(String text, Runnable r) {
        JButton b = new JButton(text);
        b.setFont(new Font("Tahoma", Font.PLAIN, 11));
        b.setBackground(CadTheme.bgPanel());
        b.setForeground(CadTheme.textMain());
        b.setFocusPainted(false);
        b.setBorder(new EmptyBorder(3, 7, 3, 7));
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.addActionListener(e -> r.run());
        return b;
    }

    void setAngles(double yaw, double pitch) { camYaw = yaw; camPitch = pitch; repaint(); }

    private double[] project(Vec3 p) {
        double yaw = Math.toRadians(camYaw), pitch = Math.toRadians(camPitch);
        double x1 = p.x * Math.cos(yaw) - p.z * Math.sin(yaw), z1 = p.x * Math.sin(yaw) + p.z * Math.cos(yaw);
        double y2 = p.y * Math.cos(pitch) - z1 * Math.sin(pitch), z2 = p.y * Math.sin(pitch) + z1 * Math.cos(pitch);
        return new double[]{getWidth() / 2.0 + x1 * camZoom, getHeight() / 2.0 - y2 * camZoom, z2};
    }

    @Override
    protected void paintComponent(Graphics g0) {
        super.paintComponent(g0);
        Graphics2D g = (Graphics2D) g0;
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setPaint(new GradientPaint(0, 0, CadTheme.vpTop(), 0, getHeight(), CadTheme.vpBottom()));
        g.fillRect(0, 0, getWidth(), getHeight());

        for (int i = -100; i <= 100; i += 10) {
            g.setColor(i % 50 == 0 ? CadTheme.gridMajor() : CadTheme.gridMinor());
            double[] a1 = project(new Vec3(i, 0, -100)), a2 = project(new Vec3(i, 0, 100));
            g.drawLine((int) a1[0], (int) a1[1], (int) a2[0], (int) a2[1]);
            double[] b1 = project(new Vec3(-100, 0, i)), b2 = project(new Vec3(100, 0, i));
            g.drawLine((int) b1[0], (int) b1[1], (int) b2[0], (int) b2[1]);
        }

        List<Poly> polys = new ArrayList<>();
        Vec3 light = new Vec3(0.4, 0.85, 0.5).normalize();
        for (CadObject o : objects) {
            List<Vec3> wv = new ArrayList<>();
            for (Vec3 v : o.verts) wv.add(o.transform(v));
            for (Face3D f : o.faces) {
                Vec3 v0 = wv.get(f.idx[0]), v1 = wv.get(f.idx[1]), v2 = wv.get(f.idx[2]);
                Vec3 norm = v1.sub(v0).cross(v2.sub(v0)).normalize();
                double shade = Math.max(0.5, Math.min(1.0, 0.6 + 0.4 * Math.max(0, norm.dot(light))));
                Color base = (o == selected) ? new Color(130, 215, 145) : o.color;
                int alpha = wireframe ? 35 : (o.isCut ? 170 : 255);
                Color c = new Color((int)(base.getRed() * shade), (int)(base.getGreen() * shade), (int)(base.getBlue() * shade), alpha);
                Path2D path = new Path2D.Double();
                double avgD = 0;
                for (int i = 0; i < f.idx.length; i++) {
                    double[] pr = project(wv.get(f.idx[i]));
                    if (i == 0) path.moveTo(pr[0], pr[1]); else path.lineTo(pr[0], pr[1]);
                    avgD += pr[2];
                }
                path.closePath();
                polys.add(new Poly(avgD / f.idx.length, path, c, o));
            }
        }
        polys.sort(Comparator.comparingDouble(p -> p.depth));
        lastPolys = polys;
        for (Poly p : polys) {
            g.setColor(p.fill); g.fill(p.path);
            g.setColor(p.owner == selected ? new Color(25, 130, 45) : (p.owner.isCut ? new Color(195, 50, 50) : new Color(75, 85, 95)));
            g.draw(p.path);
        }

        int gx = 45, gy = getHeight() - 45;
        double yaw = Math.toRadians(camYaw), pitch = Math.toRadians(camPitch);
        Vec3[] axes = { new Vec3(28, 0, 0), new Vec3(0, 28, 0), new Vec3(0, 0, 28) };
        Color[] cols = { new Color(210, 45, 45), new Color(35, 150, 60), new Color(30, 100, 210) };
        String[] names = { "X", "Y", "Z" };
        g.setStroke(new BasicStroke(2f));
        for (int i = 0; i < 3; i++) {
            double x1 = axes[i].x * Math.cos(yaw) - axes[i].z * Math.sin(yaw);
            double z1 = axes[i].x * Math.sin(yaw) + axes[i].z * Math.cos(yaw);
            double y2 = axes[i].y * Math.cos(pitch) - z1 * Math.sin(pitch);
            int ex = gx + (int) x1, ey = gy - (int) y2;
            g.setColor(cols[i]); g.drawLine(gx, gy, ex, ey); g.drawString(names[i], ex + 3, ey);
        }
    }
}
class SketchDialog extends JDialog {
    boolean confirmed = false;
    String shape = "Прямоугольник";
    double widthMm = 40, depthMm = 40, heightMm = 20;

    SketchDialog(JFrame parent, boolean cutMode) {
        super(parent, cutMode ? "Эскиз -> Вырезать выдавливанием (Отверстие)" : "Эскиз -> Элемент выдавливания", true);
        setSize(560, 400); setLocationRelativeTo(parent); setLayout(new BorderLayout(10, 10));
        JComboBox<String> cbShape = new JComboBox<>(new String[]{"Прямоугольник", "Окружность", "Шестигранник"});
        JSpinner spW = new JSpinner(new SpinnerNumberModel(cutMode ? 12 : 40, 2, 300, 1));
        JSpinner spD = new JSpinner(new SpinnerNumberModel(cutMode ? 12 : 40, 2, 300, 1));
        JSpinner spH = new JSpinner(new SpinnerNumberModel(cutMode ? 30 : 20, 2, 300, 1));

        JPanel preview = new JPanel() {
            @Override
            protected void paintComponent(Graphics g0) {
                super.paintComponent(g0);
                Graphics2D g = (Graphics2D) g0;
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setColor(Color.WHITE); g.fillRect(0, 0, getWidth(), getHeight());
                g.setColor(new Color(230, 235, 242));
                for (int x = 0; x < getWidth(); x += 15) g.drawLine(x, 0, x, getHeight());
                for (int y = 0; y < getHeight(); y += 15) g.drawLine(0, y, getWidth(), y);
                int cx = getWidth() / 2, cy = getHeight() / 2;
                g.setColor(new Color(210, 60, 60)); g.drawLine(0, cy, getWidth(), cy);
                g.setColor(new Color(40, 110, 210)); g.drawLine(cx, 0, cx, getHeight());
                int w = ((Number) spW.getValue()).intValue() * 2, d = ((Number) spD.getValue()).intValue() * 2;
                String sh = (String) cbShape.getSelectedItem();
                g.setStroke(new BasicStroke(2.2f));
                g.setColor(cutMode ? new Color(210, 50, 50) : CadTheme.accent());
                if ("Прямоугольник".equals(sh)) g.drawRect(cx - w / 2, cy - d / 2, w, d);
                else if ("Окружность".equals(sh)) g.drawOval(cx - w / 2, cy - d / 2, w, d);
                else {
                    Polygon poly = new Polygon();
                    for (int i = 0; i < 6; i++) {
                        double a = Math.PI / 3 * i;
                        poly.addPoint(cx + (int)(Math.cos(a) * w / 2), cy + (int)(Math.sin(a) * d / 2));
                    }
                    g.drawPolygon(poly);
                }
            }
        };
        cbShape.addActionListener(e -> preview.repaint());
        spW.addChangeListener(e -> preview.repaint());
        spD.addChangeListener(e -> preview.repaint());

        JPanel right = new JPanel(new GridLayout(9, 1, 4, 4));
        right.setBorder(BorderFactory.createEmptyBorder(10, 5, 10, 10));
        right.add(new JLabel("Контур эскиза:")); right.add(cbShape);
        right.add(new JLabel("Ширина X (мм):")); right.add(spW);
        right.add(new JLabel("Глубина Z (мм):")); right.add(spD);
        right.add(new JLabel(cutMode ? "Глубина выреза Y (мм):" : "Высота Y (мм):")); right.add(spH);
        JButton ok = new JButton(cutMode ? "Вырезать" : "Выдавить");
        ok.setBackground(CadTheme.accent()); ok.setForeground(Color.WHITE);
        ok.addActionListener(e -> {
            shape = (String) cbShape.getSelectedItem();
            widthMm = ((Number) spW.getValue()).doubleValue();
            depthMm = ((Number) spD.getValue()).doubleValue();
            heightMm = ((Number) spH.getValue()).doubleValue();
            confirmed = true; dispose();
        });
        right.add(ok);
        add(preview, BorderLayout.CENTER); add(right, BorderLayout.EAST);
    }
}

class DrawingDialog extends JDialog {
    DrawingDialog(JFrame parent, List<CadObject> objects) {
        super(parent, "Чертёж детали (ГОСТ) — CosmoCAD 3D", true);
        setSize(880, 620); setLocationRelativeTo(parent);
        add(new JPanel() {
            @Override
            protected void paintComponent(Graphics g0) {
                super.paintComponent(g0);
                Graphics2D g = (Graphics2D) g0;
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setColor(Color.WHITE); g.fillRect(0, 0, getWidth(), getHeight());
                g.setColor(Color.BLACK); g.setStroke(new BasicStroke(2f));
                int left = 40, top = 20, w = getWidth() - 60, h = getHeight() - 40;
                g.drawRect(left, top, w, h);
                int sw = 340, sh = 95, sx = left + w - sw, sy = top + h - sh;
                g.drawRect(sx, sy, sw, sh); g.setStroke(new BasicStroke(1f));
                g.drawLine(sx, sy + 30, sx + sw, sy + 30); g.drawLine(sx, sy + 60, sx + sw, sy + 60);
                g.drawLine(sx + 180, sy, sx + 180, sy + sh);
                g.setFont(new Font("Serif", Font.ITALIC, 13));
                g.drawString("Деталь 3D (Модель)", sx + 8, sy + 20);
                g.drawString("Рабочий чертёж", sx + 8, sy + 50);
                g.drawString("Масштаб 2:1", sx + 190, sy + 20);
                g.drawString("Лист 1  Листов 1", sx + 190, sy + 50);
                g.drawString("CosmoCAD 3D v3.0", sx + 190, sy + 82);
                g.drawString("Разработал", sx + 8, sy + 82);
                drawView(g, objects, 230, 180, 0, "Главный вид (спереди)");
                drawView(g, objects, 230, 390, 1, "Вид сверху");
                drawView(g, objects, 540, 180, 2, "Вид слева");
            }
            private void drawView(Graphics2D g, List<CadObject> objs, int cx, int cy, int mode, String title) {
                g.setColor(Color.DARK_GRAY); g.setFont(new Font("SansSerif", Font.PLAIN, 11));
                g.drawString(title, cx - 55, cy - 80);
                double scale = 2.0;
                for (CadObject o : objs) {
                    int x, y, rw, rh;
                    if (mode == 0) { x = cx + (int)((o.pos.x - o.size.x / 2) * scale); y = cy - (int)((o.pos.y + o.size.y / 2) * scale); rw = (int)(o.size.x * scale); rh = (int)(o.size.y * scale); }
                    else if (mode == 1) { x = cx + (int)((o.pos.x - o.size.x / 2) * scale); y = cy + (int)((o.pos.z - o.size.z / 2) * scale); rw = (int)(o.size.x * scale); rh = (int)(o.size.z * scale); }
                    else { x = cx + (int)((o.pos.z - o.size.z / 2) * scale); y = cy - (int)((o.pos.y + o.size.y / 2) * scale); rw = (int)(o.size.z * scale); rh = (int)(o.size.y * scale); }
                    if (o.isCut) { g.setStroke(new BasicStroke(1.2f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f, new float[]{5f, 4f}, 0f)); g.setColor(new Color(180, 40, 40)); }
                    else { g.setStroke(new BasicStroke(1.8f)); g.setColor(Color.BLACK); }
                    if (mode == 1 && ("Окружность".equals(o.sketchShape) || "Конус".equals(o.sketchShape) || "Сфера".equals(o.sketchShape))) g.drawOval(x, y, rw, rh);
                    else g.drawRect(x, y, rw, rh);
                }
            }
        });
    }
}
class CosmoMainFrame extends JFrame {
    private final List<CadObject> objects = new ArrayList<>();
    private CadObject selected = null;
    private DefaultMutableTreeNode rootNode, bodiesNode;
    private JTree tree;
    private JSpinner spPX, spPY, spPZ, spSX, spSY, spSZ, spRX, spRY, spRZ;
    private JButton btnColor;
    private JLabel statusLabel;
    private CosmoViewport canvas;
    private boolean updatingUI = false;
    private int shapeCounter = 1;

    CosmoMainFrame() {
        setTitle("CosmoCAD 3D v3.0 — [Деталь.m3d]");
        setIconImage(createLogo());
        Dimension scr = Toolkit.getDefaultToolkit().getScreenSize();
        setSize(Math.min(1220, scr.width - 20), Math.min(760, scr.height - 40));
        setLocationRelativeTo(null);
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setLayout(new BorderLayout());

        canvas = new CosmoViewport(objects, this::selectObj, this::deleteObj);
        refreshTheme();
        addQuickShape("Выдавливание", "Прямоугольник", false, 40, 15, 40);
    }

    void refreshTheme() {
        getContentPane().removeAll();
        JPanel topArea = new JPanel(new BorderLayout());
        topArea.add(buildMenuBar(), BorderLayout.NORTH);
        topArea.add(buildRibbon(), BorderLayout.CENTER);
        add(topArea, BorderLayout.NORTH);

        JSplitPane leftSplit = new JSplitPane(JSplitPane.VERTICAL_SPLIT, buildTreePanel(), buildParamsPanel());
        leftSplit.setDividerLocation(210);
        leftSplit.setPreferredSize(new Dimension(275, 0));
        leftSplit.setBorder(new MatteBorder(0, 0, 0, 1, CadTheme.border()));
        add(leftSplit, BorderLayout.WEST);

        add(canvas, BorderLayout.CENTER);
        add(buildStatusBar(), BorderLayout.SOUTH);

        CadTheme.applyThemeToTree(this);
        refreshTree();
        selectObj(selected);
        revalidate();
        repaint();
    }

    private Image createLogo() {
        BufferedImage img = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(CadTheme.accent()); g.fillRoundRect(4, 4, 56, 56, 14, 14);
        g.setColor(Color.WHITE); g.setStroke(new BasicStroke(3.5f));
        g.drawPolygon(new int[]{32, 50, 32, 14}, new int[]{12, 22, 32, 22}, 4);
        g.drawPolygon(new int[]{14, 32, 32, 14}, new int[]{22, 32, 50, 40}, 4);
        g.drawPolygon(new int[]{50, 32, 32, 50}, new int[]{22, 32, 50, 40}, 4);
        g.dispose();
        return img;
    }

    private JMenuBar buildMenuBar() {
        JMenuBar mb = new JMenuBar(); mb.setBackground(CadTheme.bgPanel()); mb.setBorder(new MatteBorder(0, 0, 1, 0, CadTheme.border()));
        JMenu mFile = new JMenu("Файл"); mFile.setForeground(CadTheme.textMain());
        mFile.add(menuItem("Создать деталь", () -> { objects.clear(); shapeCounter = 1; refreshTree(); selected = null; canvas.repaint(); }));
        mFile.add(menuItem("Открыть проект (.scad)...", this::loadProject));
        mFile.add(menuItem("Сохранить как (.STL / .OBJ / .PLY / .SCAD)...", this::saveProject));
        mFile.addSeparator();
        mFile.add(menuItem("Подготовка к 3D-печати...", () -> PrintManager.openPrintDialog(this, objects)));
        mFile.add(menuItem("Создать чертёж по ГОСТ...", () -> new DrawingDialog(this, objects).setVisible(true)));
        mFile.addSeparator();
        mFile.add(menuItem("Выход", () -> System.exit(0)));

        JMenu mOps = new JMenu("Операции"); mOps.setForeground(CadTheme.textMain());
        mOps.add(menuItem("Эскиз -> Элемент выдавливания...", () -> openSketch(false)));
        mOps.add(menuItem("Эскиз -> Вырезать выдавливанием...", () -> openSketch(true)));
        mOps.add(menuItem("Оболочка (Полый корпус)...", this::createShell));
        mOps.add(menuItem("Фаска / Надстройка...", this::createChamfer));
        mOps.addSeparator();
        mOps.add(menuItem("Настраиваемый массив...", this::createCustomArray));
        mOps.add(menuItem("Зеркальное отражение...", this::mirrorSelected));

        JMenu mTools = new JMenu("Вид и диагностика"); mTools.setForeground(CadTheme.textMain());
        mTools.add(menuItem("Переключить тему (Светлая / Тёмная)", () -> { CadTheme.darkMode = !CadTheme.darkMode; refreshTheme(); }));
        mTools.add(menuItem("МЦХ модели (Объём и масса)...", this::showMassProps));
        mb.add(mFile); mb.add(mOps); mb.add(mTools);
        return mb;
    }

    private JMenuItem menuItem(String text, Runnable r) { JMenuItem mi = new JMenuItem(text); mi.addActionListener(e -> r.run()); return mi; }

    private JTabbedPane buildRibbon() {
        JTabbedPane tabs = new JTabbedPane();
        tabs.setBackground(CadTheme.bgMain());
        tabs.setForeground(CadTheme.textMain());
        tabs.setFont(new Font("Tahoma", Font.PLAIN, 12));

        JPanel pSolid = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 5)); pSolid.setBackground(CadTheme.bgPanel());
        pSolid.add(CadTheme.modernRibbonBtn("Выдавить", "Из эскиза", 1, false, () -> openSketch(false)));
        pSolid.add(CadTheme.modernRibbonBtn("Вырезать", "Отверстие / паз", 2, true, () -> openSketch(true)));
        pSolid.add(CadTheme.modernRibbonBtn("Оболочка", "Полый корпус", 5, false, this::createShell));
        pSolid.add(CadTheme.modernRibbonBtn("Фаска", "Срез / уступ", 5, false, this::createChamfer));
        pSolid.add(CadTheme.modernRibbonBtn("Массив", "По кругу / ряд", 3, false, this::createCustomArray));
        pSolid.add(CadTheme.modernRibbonBtn("Зеркало", "Отразить", 3, false, this::mirrorSelected));
        pSolid.add(CadTheme.modernRibbonBtn("Конус", "Примитив", 6, false, () -> addQuickShape("Вращение", "Конус", false, 24, 30, 24)));
        pSolid.add(CadTheme.modernRibbonBtn("Пирамида", "Примитив", 6, false, () -> addQuickShape("Пирамида", "Пирамида", false, 24, 30, 24)));
        pSolid.add(CadTheme.modernRibbonBtn("Удалить", "Элемент (Del)", 2, true, this::deleteObj));

        JPanel pDraw = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 5)); pDraw.setBackground(CadTheme.bgPanel());
        pDraw.add(CadTheme.modernRibbonBtn("Чертёж ГОСТ", "3 вида + рамка", 4, false, () -> new DrawingDialog(this, objects).setVisible(true)));
        pDraw.add(CadTheme.modernRibbonBtn("МЦХ модели", "Объём и вес", 4, false, this::showMassProps));

        JPanel pFile = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 5)); pFile.setBackground(CadTheme.bgPanel());
        pFile.add(CadTheme.modernRibbonBtn("Сохранить как", "STL / OBJ / PLY", 1, false, this::saveProject));
        pFile.add(CadTheme.modernRibbonBtn("Открыть", "Проект .scad", 3, false, this::loadProject));
        pFile.add(CadTheme.modernRibbonBtn("3D-Печать", "Выбор принтера", 4, false, () -> PrintManager.openPrintDialog(this, objects)));
        pFile.add(CadTheme.modernRibbonBtn("Экспорт STL", "Быстрый STL", 6, false, this::exportSTL));

        tabs.addTab("Твердотельное моделирование", new JScrollPane(pSolid, JScrollPane.VERTICAL_SCROLLBAR_NEVER, JScrollPane.HORIZONTAL_SCROLLBAR_AS_NEEDED));
        tabs.addTab("Чертёж и МЦХ", pDraw);
        tabs.addTab("Файл и 3D-печать", pFile);
        return tabs;
    }

    private JPanel buildTreePanel() {
        JPanel p = new JPanel(new BorderLayout()); p.setBackground(CadTheme.bgPanel());
        JLabel hdr = new JLabel("  Дерево построения"); hdr.setOpaque(true); hdr.setBackground(CadTheme.bgHeader());
        hdr.setForeground(CadTheme.textMain());
        hdr.setPreferredSize(new Dimension(0, 24)); hdr.setFont(new Font("Tahoma", Font.BOLD, 11));
        p.add(hdr, BorderLayout.NORTH);
        rootNode = new DefaultMutableTreeNode("Деталь.m3d");
        DefaultMutableTreeNode originNode = new DefaultMutableTreeNode("Начало координат");
        originNode.add(new DefaultMutableTreeNode("Плоскость XY")); originNode.add(new DefaultMutableTreeNode("Плоскость XZ")); originNode.add(new DefaultMutableTreeNode("Плоскость YZ"));
        rootNode.add(originNode);
        bodiesNode = new DefaultMutableTreeNode("Операции и тела"); rootNode.add(bodiesNode);
        tree = new JTree(rootNode); tree.setFont(new Font("Tahoma", Font.PLAIN, 12));
        tree.setBackground(CadTheme.bgPanel()); tree.setForeground(CadTheme.textMain());
        tree.addTreeSelectionListener(e -> {
            DefaultMutableTreeNode node = (DefaultMutableTreeNode) tree.getLastSelectedPathComponent();
            if (node != null && node.getParent() == bodiesNode) {
                int idx = bodiesNode.getIndex(node);
                if (idx >= 0 && idx < objects.size()) selectObj(objects.get(idx));
            }
        });
        p.add(new JScrollPane(tree), BorderLayout.CENTER);
        return p;
    }
    private JPanel buildParamsPanel() {
        JPanel p = new JPanel(new BorderLayout()); p.setBackground(CadTheme.bgMain());
        JLabel hdr = new JLabel("  Параметры операции"); hdr.setOpaque(true); hdr.setBackground(CadTheme.bgHeader());
        hdr.setForeground(CadTheme.textMain());
        hdr.setPreferredSize(new Dimension(0, 24)); hdr.setFont(new Font("Tahoma", Font.BOLD, 11));
        p.add(hdr, BorderLayout.NORTH);
        JPanel form = new JPanel(); form.setLayout(new BoxLayout(form, BoxLayout.Y_AXIS));
        form.setBackground(CadTheme.bgMain()); form.setBorder(new EmptyBorder(6, 10, 6, 10));

        addGroup(form, "Размеры (мм)");
        spSX = addRow(form, "Ширина (X):", 1, 500, 40); spSY = addRow(form, "Высота (Y):", 1, 500, 15); spSZ = addRow(form, "Глубина (Z):", 1, 500, 40);
        addGroup(form, "Смещение (мм)");
        spPX = addRow(form, "Ось X:", -500, 500, 0); spPY = addRow(form, "Ось Y:", -500, 500, 7); spPZ = addRow(form, "Ось Z:", -500, 500, 0);
        addGroup(form, "Поворот (градусы)");
        spRX = addRow(form, "Угол X:", -360, 360, 0); spRY = addRow(form, "Угол Y:", -360, 360, 0); spRZ = addRow(form, "Угол Z:", -360, 360, 0);
        addGroup(form, "Материал");
        btnColor = new JButton("Цвет поверхности"); btnColor.setMaximumSize(new Dimension(250, 26)); btnColor.setAlignmentX(Component.LEFT_ALIGNMENT);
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
        JPanel sb = new JPanel(new BorderLayout()); sb.setBackground(CadTheme.bgHeader()); sb.setBorder(new MatteBorder(1, 0, 0, 0, CadTheme.border()));
        statusLabel = new JLabel("  CosmoCAD 3D v3.0 | ЛКМ — выбор | Зажать мышь — вращать | Колёсико — масштаб");
        statusLabel.setForeground(CadTheme.textMain());
        statusLabel.setFont(new Font("Tahoma", Font.PLAIN, 11)); statusLabel.setPreferredSize(new Dimension(0, 22));
        sb.add(statusLabel, BorderLayout.WEST);
        return sb;
    }

    private void addGroup(JPanel p, String title) {
        JLabel l = new JLabel(title); l.setFont(new Font("Tahoma", Font.BOLD, 11)); l.setForeground(CadTheme.accent());
        l.setBorder(new EmptyBorder(5, 0, 2, 0)); l.setAlignmentX(Component.LEFT_ALIGNMENT); p.add(l);
    }

    private JSpinner addRow(JPanel p, String label, int min, int max, int val) {
        JPanel row = new JPanel(new BorderLayout(4, 0)); row.setBackground(CadTheme.bgMain());
        row.setMaximumSize(new Dimension(250, 24)); row.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel l = new JLabel(label); l.setFont(new Font("Tahoma", Font.PLAIN, 11)); l.setForeground(CadTheme.textMain());
        l.setPreferredSize(new Dimension(90, 22));
        JSpinner sp = new JSpinner(new SpinnerNumberModel(val, min, max, 1)); sp.addChangeListener(e -> applyUIToObj());
        row.add(l, BorderLayout.WEST); row.add(sp, BorderLayout.CENTER); p.add(row); p.add(Box.createVerticalStrut(3));
        return sp;
    }

    private void openSketch(boolean cutMode) {
        SketchDialog dlg = new SketchDialog(this, cutMode); dlg.setVisible(true);
        if (!dlg.confirmed) return;
        addQuickShape(cutMode ? "Вырез" : "Выдавливание", dlg.shape, cutMode, dlg.widthMm, dlg.heightMm, dlg.depthMm);
    }

    private void addQuickShape(String opType, String sketchShape, boolean isCut, double w, double h, double d) {
        CadObject obj = new CadObject(opType + ":" + (shapeCounter++), opType, sketchShape, isCut);
        obj.size = new Vec3(w, h, d); obj.pos = new Vec3(0, h / 2.0, 0);
        objects.add(obj); refreshTree(); selectObj(obj);
    }

    private void createShell() {
        if (selected == null || selected.isCut) return;
        String inp = JOptionPane.showInputDialog(this, "Толщина стенки оболочки (мм):", "3");
        if (inp == null) return;
        try {
            double wall = Math.max(1, Double.parseDouble(inp));
            CadObject cavity = new CadObject("Оболочка:" + (shapeCounter++), "Оболочка", selected.sketchShape, true);
            cavity.size = new Vec3(Math.max(2, selected.size.x - wall * 2), selected.size.y, Math.max(2, selected.size.z - wall * 2));
            cavity.pos = new Vec3(selected.pos.x, selected.pos.y + wall, selected.pos.z);
            objects.add(cavity); refreshTree(); selectObj(cavity);
        } catch (Exception ignored) {}
    }

    private void createChamfer() {
        if (selected == null) return;
        CadObject top = new CadObject("Фаска:" + (shapeCounter++), "Фаска", selected.sketchShape, false);
        top.size = new Vec3(selected.size.x * 0.82, 4, selected.size.z * 0.82);
        top.pos = new Vec3(selected.pos.x, selected.pos.y + selected.size.y / 2.0 + 2, selected.pos.z);
        top.color = selected.color;
        objects.add(top); refreshTree(); selectObj(top);
    }
    private void createCustomArray() {
        if (selected == null) return;
        JSpinner spCount = new JSpinner(new SpinnerNumberModel(6, 2, 24, 1));
        JComboBox<String> cbType = new JComboBox<>(new String[]{"Круговой массив (вокруг центра)", "Линейный массив (вдоль оси X)"});
        JPanel p = new JPanel(new GridLayout(2, 2, 6, 6));
        p.add(new JLabel("Тип массива:")); p.add(cbType);
        p.add(new JLabel("Количество элементов:")); p.add(spCount);
        if (JOptionPane.showConfirmDialog(this, p, "Настройка массива", JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;

        int count = ((Number) spCount.getValue()).intValue();
        boolean radial = (cbType.getSelectedIndex() == 0);
        double rad = Math.max(25, Math.hypot(selected.pos.x, selected.pos.z));
        for (int i = 1; i < count; i++) {
            CadObject c = new CadObject("Массив:" + (shapeCounter++), selected.opType, selected.sketchShape, selected.isCut);
            c.size = new Vec3(selected.size.x, selected.size.y, selected.size.z);
            c.color = selected.color;
            if (radial) {
                double ang = 2 * Math.PI * i / count;
                c.pos = new Vec3(Math.cos(ang) * rad, selected.pos.y, Math.sin(ang) * rad);
                c.rot = new Vec3(selected.rot.x, selected.rot.y - Math.toDegrees(ang), selected.rot.z);
            } else {
                c.pos = selected.pos.add(new Vec3((selected.size.x + 8) * i, 0, 0));
                c.rot = new Vec3(selected.rot.x, selected.rot.y, selected.rot.z);
            }
            objects.add(c);
        }
        refreshTree(); canvas.repaint();
    }

    private void mirrorSelected() {
        if (selected == null) return;
        CadObject m = new CadObject("Зеркало:" + (shapeCounter++), selected.opType, selected.sketchShape, selected.isCut);
        m.size = new Vec3(selected.size.x, selected.size.y, selected.size.z);
        m.pos = new Vec3(-selected.pos.x, selected.pos.y, -selected.pos.z);
        m.rot = new Vec3(selected.rot.x, -selected.rot.y, selected.rot.z);
        m.color = selected.color; objects.add(m); refreshTree(); selectObj(m);
    }

    private void showMassProps() {
        double solidVol = 0, cutVol = 0;
        for (CadObject o : objects) { if (o.isCut) cutVol += o.getVolumeCm3(); else solidVol += o.getVolumeCm3(); }
        double netVol = Math.max(0.1, solidVol - cutVol);
        JOptionPane.showMessageDialog(this, String.format(Locale.US,
            "Масс-центровочные характеристики (МЦХ):\n\n• Элементов в сборке: %d шт.\n• Чистый объём модели: %.2f см³\n• Масса пластика PLA: %.1f г",
            objects.size(), netVol, netVol * 1.24), "МЦХ — CosmoCAD 3D", JOptionPane.INFORMATION_MESSAGE);
    }

    private void refreshTree() {
        if (bodiesNode == null) return;
        bodiesNode.removeAllChildren();
        for (CadObject o : objects) bodiesNode.add(new DefaultMutableTreeNode(o.name));
        ((DefaultTreeModel) tree.getModel()).reload();
        for (int i = 0; i < tree.getRowCount(); i++) tree.expandRow(i);
    }

    private void selectObj(CadObject obj) {
        selected = obj; canvas.selected = obj;
        if (obj == null) { canvas.repaint(); return; }
        updatingUI = true;
        spPX.setValue((int) obj.pos.x); spPY.setValue((int) obj.pos.y); spPZ.setValue((int) obj.pos.z);
        spSX.setValue((int) obj.size.x); spSY.setValue((int) obj.size.y); spSZ.setValue((int) obj.size.z);
        spRX.setValue((int) obj.rot.x); spRY.setValue((int) obj.rot.y); spRZ.setValue((int) obj.rot.z);
        btnColor.setBackground(obj.color);
        statusLabel.setText(String.format(Locale.US, "  Выбрано: %s | %d×%d×%d мм | Объём: %.2f см³", obj.name, (int)obj.size.x, (int)obj.size.y, (int)obj.size.z, obj.getVolumeCm3()));
        updatingUI = false; canvas.repaint();
    }

    private void applyUIToObj() {
        if (updatingUI || selected == null) return;
        selected.pos = new Vec3(((Number) spPX.getValue()).doubleValue(), ((Number) spPY.getValue()).doubleValue(), ((Number) spPZ.getValue()).doubleValue());
        selected.size = new Vec3(((Number) spSX.getValue()).doubleValue(), ((Number) spSY.getValue()).doubleValue(), ((Number) spSZ.getValue()).doubleValue());
        selected.rot = new Vec3(((Number) spRX.getValue()).doubleValue(), ((Number) spRY.getValue()).doubleValue(), ((Number) spRZ.getValue()).doubleValue());
        canvas.repaint();
    }

    private void deleteObj() {
        if (selected == null) return;
        objects.remove(selected); selected = objects.isEmpty() ? null : objects.get(objects.size() - 1);
        refreshTree(); selectObj(selected);
    }

    private void saveProject() { PrintManager.saveProject(this, objects, statusLabel); }
    private void loadProject() { PrintManager.loadProject(this, objects, () -> { refreshTree(); selectObj(objects.isEmpty() ? null : objects.get(0)); }); }
    private void exportSTL() { PrintManager.exportStl(this, objects); }
}
