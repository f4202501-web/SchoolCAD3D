import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.Path2D;
import java.util.*;
import java.util.List;
import java.util.function.Consumer;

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
        super(parent, "Чертёж детали (Единая система конструкторской документации — ГОСТ)", true);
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
