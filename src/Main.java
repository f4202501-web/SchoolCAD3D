import javax.swing.*;
import javax.swing.border.*;
import javax.swing.tree.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.Path2D;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import java.util.List;
import java.util.function.Consumer;

public class Main {
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new KompasMainFrame().setVisible(true));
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
    String opType;
    String sketchShape;
    boolean isCut;

    Vec3 pos = new Vec3(0, 10, 0);
    Vec3 size = new Vec3(30, 20, 30);
    Vec3 rot = new Vec3(0, 0, 0);
    Color color = new Color(165, 185, 205);

    List<Vec3> verts = new ArrayList<>();
    List<Face3D> faces = new ArrayList<>();

    CadObject(String name, String opType, String sketchShape, boolean isCut) {
        this.name = name;
        this.opType = opType;
        this.sketchShape = sketchShape;
        this.isCut = isCut;
        if (isCut) {
            this.color = new Color(235, 110, 100);
            this.size = new Vec3(12, 26, 12);
        }
        buildMesh();
    }

    void buildMesh() {
        verts.clear();
        faces.clear();
        switch (sketchShape) {
            case "Прямоугольник" -> {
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
            case "Окружность", "Шестигранник" -> {
                int segs = sketchShape.equals("Шестигранник") ? 6 : 24;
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
                int segs = sketchShape.equals("Пирамида") ? 4 : 24;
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
class CadStorage {
    static void save(File f, List<CadObject> objects) throws Exception {
        List<String> lines = new ArrayList<>();
        for (CadObject o : objects) {
            lines.add(String.format(Locale.US, "%s|%s|%s|%b|%.2f|%.2f|%.2f|%.2f|%.2f|%.2f|%.2f|%.2f|%.2f|%d",
                o.name, o.opType, o.sketchShape, o.isCut,
                o.pos.x, o.pos.y, o.pos.z, o.size.x, o.size.y, o.size.z,
                o.rot.x, o.rot.y, o.rot.z, o.color.getRGB()));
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
        StringBuilder sb = new StringBuilder("solid KompasEdu3D\n");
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
        sb.append("endsolid KompasEdu3D\n");
        Files.writeString(f.toPath(), sb.toString(), StandardCharsets.UTF_8);
    }
}

class KompasViewport extends JPanel {
    final List<CadObject> objects;
    CadObject selected = null;
    double camYaw = 40, camPitch = 28, camZoom = 2.8;
    private Point lastMouse, pressMouse;
    private final Consumer<CadObject> onSelect;
    private final Runnable onDelete;

    class Poly {
        double depth; Path2D path; Color fill; CadObject owner;
        Poly(double d, Path2D p, Color c, CadObject o) { depth = d; path = p; fill = c; owner = o; }
    }
    private List<Poly> lastPolys = new ArrayList<>();

    KompasViewport(List<CadObject> objects, Consumer<CadObject> onSelect, Runnable onDelete) {
        this.objects = objects;
        this.onSelect = onSelect;
        this.onDelete = onDelete;

        addMouseListener(new MouseAdapter() {
            public void mousePressed(MouseEvent e) { lastMouse = e.getPoint(); pressMouse = e.getPoint(); }
            public void mouseReleased(MouseEvent e) {
                if (pressMouse != null && pressMouse.distance(e.getPoint()) < 4) {
                    for (int i = lastPolys.size() - 1; i >= 0; i--) {
                        if (lastPolys.get(i).path.contains(e.getPoint())) {
                            onSelect.accept(lastPolys.get(i).owner);
                            return;
                        }
                    }
                }
            }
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
        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(KeyEvent.VK_DELETE, 0), "del");
        getActionMap().put("del", new AbstractAction() {
            public void actionPerformed(ActionEvent e) { onDelete.run(); }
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

        g.setPaint(new GradientPaint(0, 0, new Color(228, 235, 245), 0, getHeight(), Color.WHITE));
        g.fillRect(0, 0, getWidth(), getHeight());

        for (int i = -100; i <= 100; i += 10) {
            g.setColor(i % 50 == 0 ? new Color(180, 192, 208) : new Color(216, 222, 232));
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
                Color base = (o == selected) ? new Color(135, 215, 145) : o.color;
                Color c = new Color(
                    (int)(base.getRed() * shade),
                    (int)(base.getGreen() * shade),
                    (int)(base.getBlue() * shade),
                    o.isCut ? 175 : 255
                );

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
            g.setColor(p.fill);
            g.fill(p.path);
            g.setColor(p.owner == selected ? new Color(30, 130, 45) : (p.owner.isCut ? new Color(190, 50, 50) : new Color(75, 85, 95)));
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
            g.setColor(cols[i]);
            g.drawLine(gx, gy, ex, ey);
            g.drawString(names[i], ex + 3, ey);
        }
    }
}
class SketchDialog extends JDialog {
    boolean confirmed = false;
    String shape = "Прямоугольник";
    double widthMm = 40, depthMm = 40, heightMm = 20;
    boolean isCut = false;

    SketchDialog(JFrame parent, boolean cutMode) {
        super(parent, cutMode ? "Эскиз -> Вырезать выдавливанием (Отверстие)" : "Эскиз -> Элемент выдавливания", true);
        this.isCut = cutMode;
        setSize(560, 400);
        setLocationRelativeTo(parent);
        setLayout(new BorderLayout(10, 10));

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
                g.setColor(Color.WHITE);
                g.fillRect(0, 0, getWidth(), getHeight());

                g.setColor(new Color(230, 235, 242));
                for (int x = 0; x < getWidth(); x += 15) g.drawLine(x, 0, x, getHeight());
                for (int y = 0; y < getHeight(); y += 15) g.drawLine(0, y, getWidth(), y);

                int cx = getWidth() / 2, cy = getHeight() / 2;
                g.setColor(new Color(210, 60, 60));
                g.drawLine(0, cy, getWidth(), cy);
                g.setColor(new Color(40, 110, 210));
                g.drawLine(cx, 0, cx, getHeight());

                int w = ((Number) spW.getValue()).intValue() * 2;
                int d = ((Number) spD.getValue()).intValue() * 2;
                String sh = (String) cbShape.getSelectedItem();

                g.setStroke(new BasicStroke(2.2f));
                g.setColor(cutMode ? new Color(210, 50, 50) : new Color(0, 110, 210));
                if ("Прямоугольник".equals(sh)) {
                    g.drawRect(cx - w / 2, cy - d / 2, w, d);
                } else if ("Окружность".equals(sh)) {
                    g.drawOval(cx - w / 2, cy - d / 2, w, d);
                } else {
                    Polygon poly = new Polygon();
                    for (int i = 0; i < 6; i++) {
                        double a = Math.PI / 3 * i;
                        poly.addPoint(cx + (int)(Math.cos(a) * w / 2), cy + (int)(Math.sin(a) * d / 2));
                    }
                    g.drawPolygon(poly);
                }
                g.setColor(Color.DARK_GRAY);
                g.drawString("Плоскость эскиза XZ (шаг сетки 5 мм)", 10, 18);
            }
        };

        cbShape.addActionListener(e -> preview.repaint());
        spW.addChangeListener(e -> preview.repaint());
        spD.addChangeListener(e -> preview.repaint());

        JPanel right = new JPanel(new GridLayout(9, 1, 4, 4));
        right.setBorder(BorderFactory.createEmptyBorder(10, 5, 10, 10));
        right.add(new JLabel("Контур эскиза:"));
        right.add(cbShape);
        right.add(new JLabel("Ширина X (мм):"));
        right.add(spW);
        right.add(new JLabel("Глубина Z (мм):"));
        right.add(spD);
        right.add(new JLabel(cutMode ? "Глубина выреза Y (мм):" : "Высота выдавливания Y (мм):"));
        right.add(spH);

        JButton ok = new JButton(cutMode ? "Вырезать" : "Выдавить");
        ok.setBackground(new Color(0, 120, 215));
        ok.setForeground(Color.WHITE);
        ok.addActionListener(e -> {
            shape = (String) cbShape.getSelectedItem();
            widthMm = ((Number) spW.getValue()).doubleValue();
            depthMm = ((Number) spD.getValue()).doubleValue();
            heightMm = ((Number) spH.getValue()).doubleValue();
            confirmed = true;
            dispose();
        });
        right.add(ok);

        add(preview, BorderLayout.CENTER);
        add(right, BorderLayout.EAST);
    }
}

class DrawingDialog extends JDialog {
    DrawingDialog(JFrame parent, List<CadObject> objects) {
        super(parent, "Чертёж детали (ГОСТ)", true);
        setSize(900, 650);
        setLocationRelativeTo(parent);

        add(new JPanel() {
            @Override
            protected void paintComponent(Graphics g0) {
                super.paintComponent(g0);
                Graphics2D g = (Graphics2D) g0;
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setColor(Color.WHITE);
                g.fillRect(0, 0, getWidth(), getHeight());

                g.setColor(Color.BLACK);
                g.setStroke(new BasicStroke(2f));
                int left = 40, top = 20, w = getWidth() - 60, h = getHeight() - 40;
                g.drawRect(left, top, w, h);

                int sw = 340, sh = 95;
                int sx = left + w - sw, sy = top + h - sh;
                g.drawRect(sx, sy, sw, sh);
                g.setStroke(new BasicStroke(1f));
                g.drawLine(sx, sy + 30, sx + sw, sy + 30);
                g.drawLine(sx, sy + 60, sx + sw, sy + 60);
                g.drawLine(sx + 180, sy, sx + 180, sy + sh);
                g.setFont(new Font("Serif", Font.ITALIC, 13));
                g.drawString("Школьный проект (3D-Модель)", sx + 8, sy + 20);
                g.drawString("Учебная деталь", sx + 8, sy + 50);
                g.drawString("Масштаб 2:1", sx + 190, sy + 20);
                g.drawString("Лист 1  Листов 1", sx + 190, sy + 50);
                g.drawString("КОМПАС-3D Учебный", sx + 190, sy + 82);
                g.drawString("Выполнил: Ученик", sx + 8, sy + 82);

                drawView(g, objects, 230, 190, 0, "Главный вид (спереди)");
                drawView(g, objects, 230, 410, 1, "Вид сверху");
                drawView(g, objects, 540, 190, 2, "Вид слева");
            }

            private void drawView(Graphics2D g, List<CadObject> objs, int cx, int cy, int mode, String title) {
                g.setColor(Color.DARK_GRAY);
                g.setFont(new Font("SansSerif", Font.PLAIN, 11));
                g.drawString(title, cx - 55, cy - 85);

                double scale = 2.0;
                for (CadObject o : objs) {
                    int x = cx, y = cy, rw = 20, rh = 20;
                    if (mode == 0) {
                        x = cx + (int)((o.pos.x - o.size.x / 2) * scale);
                        y = cy - (int)((o.pos.y + o.size.y / 2) * scale);
                        rw = (int)(o.size.x * scale);
                        rh = (int)(o.size.y * scale);
                    } else if (mode == 1) {
                        x = cx + (int)((o.pos.x - o.size.x / 2) * scale);
                        y = cy + (int)((o.pos.z - o.size.z / 2) * scale);
                        rw = (int)(o.size.x * scale);
                        rh = (int)(o.size.z * scale);
                    } else {
                        x = cx + (int)((o.pos.z - o.size.z / 2) * scale);
                        y = cy - (int)((o.pos.y + o.size.y / 2) * scale);
                        rw = (int)(o.size.z * scale);
                        rh = (int)(o.size.y * scale);
                    }

                    if (o.isCut) {
                        g.setStroke(new BasicStroke(1.2f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f, new float[]{5f, 4f}, 0f));
                        g.setColor(new Color(180, 40, 40));
                    } else {
                        g.setStroke(new BasicStroke(1.8f));
                        g.setColor(Color.BLACK);
                    }

                    if (mode == 1 && ("Окружность".equals(o.sketchShape) || "Конус".equals(o.sketchShape) || "Сфера".equals(o.sketchShape))) {
                        g.drawOval(x, y, rw, rh);
                    } else {
                        g.drawRect(x, y, rw, rh);
                    }
                }
            }
        });
    }
}
class SketchDialog extends JDialog {
    boolean confirmed = false;
    String shape = "Прямоугольник";
    double widthMm = 40, depthMm = 40, heightMm = 20;
    boolean isCut = false;

    SketchDialog(JFrame parent, boolean cutMode) {
        super(parent, cutMode ? "Эскиз -> Вырезать выдавливанием (Отверстие)" : "Эскиз -> Элемент выдавливания", true);
        this.isCut = cutMode;
        setSize(560, 400);
        setLocationRelativeTo(parent);
        setLayout(new BorderLayout(10, 10));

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
                g.setColor(Color.WHITE);
                g.fillRect(0, 0, getWidth(), getHeight());

                g.setColor(new Color(230, 235, 242));
                for (int x = 0; x < getWidth(); x += 15) g.drawLine(x, 0, x, getHeight());
                for (int y = 0; y < getHeight(); y += 15) g.drawLine(0, y, getWidth(), y);

                int cx = getWidth() / 2, cy = getHeight() / 2;
                g.setColor(new Color(210, 60, 60));
                g.drawLine(0, cy, getWidth(), cy);
                g.setColor(new Color(40, 110, 210));
                g.drawLine(cx, 0, cx, getHeight());

                int w = ((Number) spW.getValue()).intValue() * 2;
                int d = ((Number) spD.getValue()).intValue() * 2;
                String sh = (String) cbShape.getSelectedItem();

                g.setStroke(new BasicStroke(2.2f));
                g.setColor(cutMode ? new Color(210, 50, 50) : new Color(0, 110, 210));
                if ("Прямоугольник".equals(sh)) {
                    g.drawRect(cx - w / 2, cy - d / 2, w, d);
                } else if ("Окружность".equals(sh)) {
                    g.drawOval(cx - w / 2, cy - d / 2, w, d);
                } else {
                    Polygon poly = new Polygon();
                    for (int i = 0; i < 6; i++) {
                        double a = Math.PI / 3 * i;
                        poly.addPoint(cx + (int)(Math.cos(a) * w / 2), cy + (int)(Math.sin(a) * d / 2));
                    }
                    g.drawPolygon(poly);
                }
                g.setColor(Color.DARK_GRAY);
                g.drawString("Плоскость эскиза XZ (шаг сетки 5 мм)", 10, 18);
            }
        };

        cbShape.addActionListener(e -> preview.repaint());
        spW.addChangeListener(e -> preview.repaint());
        spD.addChangeListener(e -> preview.repaint());

        JPanel right = new JPanel(new GridLayout(9, 1, 4, 4));
        right.setBorder(BorderFactory.createEmptyBorder(10, 5, 10, 10));
        right.add(new JLabel("Контур эскиза:"));
        right.add(cbShape);
        right.add(new JLabel("Ширина X (мм):"));
        right.add(spW);
        right.add(new JLabel("Глубина Z (мм):"));
        right.add(spD);
        right.add(new JLabel(cutMode ? "Глубина выреза Y (мм):" : "Высота выдавливания Y (мм):"));
        right.add(spH);

        JButton ok = new JButton(cutMode ? "Вырезать" : "Выдавить");
        ok.setBackground(new Color(0, 120, 215));
        ok.setForeground(Color.WHITE);
        ok.addActionListener(e -> {
            shape = (String) cbShape.getSelectedItem();
            widthMm = ((Number) spW.getValue()).doubleValue();
            depthMm = ((Number) spD.getValue()).doubleValue();
            heightMm = ((Number) spH.getValue()).doubleValue();
            confirmed = true;
            dispose();
        });
        right.add(ok);

        add(preview, BorderLayout.CENTER);
        add(right, BorderLayout.EAST);
    }
}

class DrawingDialog extends JDialog {
    DrawingDialog(JFrame parent, List<CadObject> objects) {
        super(parent, "Чертёж детали (ГОСТ)", true);
        setSize(900, 650);
        setLocationRelativeTo(parent);

        add(new JPanel() {
            @Override
            protected void paintComponent(Graphics g0) {
                super.paintComponent(g0);
                Graphics2D g = (Graphics2D) g0;
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setColor(Color.WHITE);
                g.fillRect(0, 0, getWidth(), getHeight());

                g.setColor(Color.BLACK);
                g.setStroke(new BasicStroke(2f));
                int left = 40, top = 20, w = getWidth() - 60, h = getHeight() - 40;
                g.drawRect(left, top, w, h);

                int sw = 340, sh = 95;
                int sx = left + w - sw, sy = top + h - sh;
                g.drawRect(sx, sy, sw, sh);
                g.setStroke(new BasicStroke(1f));
                g.drawLine(sx, sy + 30, sx + sw, sy + 30);
                g.drawLine(sx, sy + 60, sx + sw, sy + 60);
                g.drawLine(sx + 180, sy, sx + 180, sy + sh);
                g.setFont(new Font("Serif", Font.ITALIC, 13));
                g.drawString("Школьный проект (3D-Модель)", sx + 8, sy + 20);
                g.drawString("Учебная деталь", sx + 8, sy + 50);
                g.drawString("Масштаб 2:1", sx + 190, sy + 20);
                g.drawString("Лист 1  Листов 1", sx + 190, sy + 50);
                g.drawString("КОМПАС-3D Учебный", sx + 190, sy + 82);
                g.drawString("Выполнил: Ученик", sx + 8, sy + 82);

                drawView(g, objects, 230, 190, 0, "Главный вид (спереди)");
                drawView(g, objects, 230, 410, 1, "Вид сверху");
                drawView(g, objects, 540, 190, 2, "Вид слева");
            }

            private void drawView(Graphics2D g, List<CadObject> objs, int cx, int cy, int mode, String title) {
                g.setColor(Color.DARK_GRAY);
                g.setFont(new Font("SansSerif", Font.PLAIN, 11));
                g.drawString(title, cx - 55, cy - 85);

                double scale = 2.0;
                for (CadObject o : objs) {
                    int x = cx, y = cy, rw = 20, rh = 20;
                    if (mode == 0) {
                        x = cx + (int)((o.pos.x - o.size.x / 2) * scale);
                        y = cy - (int)((o.pos.y + o.size.y / 2) * scale);
                        rw = (int)(o.size.x * scale);
                        rh = (int)(o.size.y * scale);
                    } else if (mode == 1) {
                        x = cx + (int)((o.pos.x - o.size.x / 2) * scale);
                        y = cy + (int)((o.pos.z - o.size.z / 2) * scale);
                        rw = (int)(o.size.x * scale);
                        rh = (int)(o.size.z * scale);
                    } else {
                        x = cx + (int)((o.pos.z - o.size.z / 2) * scale);
                        y = cy - (int)((o.pos.y + o.size.y / 2) * scale);
                        rw = (int)(o.size.z * scale);
                        rh = (int)(o.size.y * scale);
                    }

                    if (o.isCut) {
                        g.setStroke(new BasicStroke(1.2f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f, new float[]{5f, 4f}, 0f));
                        g.setColor(new Color(180, 40, 40));
                    } else {
                        g.setStroke(new BasicStroke(1.8f));
                        g.setColor(Color.BLACK);
                    }

                    if (mode == 1 && ("Окружность".equals(o.sketchShape) || "Конус".equals(o.sketchShape) || "Сфера".equals(o.sketchShape))) {
                        g.drawOval(x, y, rw, rh);
                    } else {
                        g.drawRect(x, y, rw, rh);
                    }
                }
            }
        });
    }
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
