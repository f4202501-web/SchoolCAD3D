import javax.swing.*;
import javax.swing.border.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.util.*;
import java.util.List;
import java.util.function.Consumer;

class ZBufferViewport extends JPanel {
    final List<CadObject> objects;
    CadObject selected = null;
    double camYaw = 40, camPitch = 28, camZoom = 2.8;
    boolean wireframe = false;
    private Point lastMouse, pressMouse;
    private final Consumer<CadObject> onSelect;
    private final Runnable onDelete;

    private BufferedImage frameBuf;
    private float[] zBuf;

    class Poly {
        double depth; Path2D path; CadObject owner;
        Poly(double d, Path2D p, CadObject o) { depth = d; path = p; owner = o; }
    }
    private List<Poly> lastPolys = new ArrayList<>();

    ZBufferViewport(List<CadObject> objects, Consumer<CadObject> onSelect, Runnable onDelete) {
        this.objects = objects; this.onSelect = onSelect; this.onDelete = onDelete;
        setLayout(new FlowLayout(FlowLayout.RIGHT, 8, 8));

        JPanel hud = new JPanel(new FlowLayout(FlowLayout.CENTER, 4, 3));
        hud.setBackground(CadTheme.bgPanel());
        hud.setBorder(new LineBorder(CadTheme.border(), 1, true));
        hud.add(hudBtn("Изометрия [F4]", () -> setAngles(40, 28)));
        hud.add(hudBtn("Спереди [F1]", () -> setAngles(0, 0)));
        hud.add(hudBtn("Сверху [F3]", () -> setAngles(0, 89.9)));
        hud.add(hudBtn("Слева [F2]", () -> setAngles(90, 0)));
        hud.add(hudBtn("Каркас [Z]", () -> { wireframe = !wireframe; repaint(); }));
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

    private void drawTriZ(int[] pixels, int w, int h, double[] a, double[] b, double[] c, int rgb, int alpha) {
        int minX = Math.max(0, (int) Math.floor(Math.min(a[0], Math.min(b[0], c[0]))));
        int maxX = Math.min(w - 1, (int) Math.ceil(Math.max(a[0], Math.max(b[0], c[0]))));
        int minY = Math.max(0, (int) Math.floor(Math.min(a[1], Math.min(b[1], c[1]))));
        int maxY = Math.min(h - 1, (int) Math.ceil(Math.max(a[1], Math.max(b[1], c[1]))));
        double area = (b[0] - a[0]) * (c[1] - a[1]) - (b[1] - a[1]) * (c[0] - a[0]);
        if (Math.abs(area) < 1e-4) return;
        double inv = 1.0 / area;

        for (int y = minY; y <= maxY; y++) {
            double py = y + 0.5;
            int row = y * w;
            for (int x = minX; x <= maxX; x++) {
                double px = x + 0.5;
                double w0 = ((b[0] - px) * (c[1] - py) - (b[1] - py) * (c[0] - px)) * inv;
                double w1 = ((c[0] - px) * (a[1] - py) - (c[1] - py) * (a[0] - px)) * inv;
                double w2 = 1.0 - w0 - w1;
                if (w0 >= -1e-4 && w1 >= -1e-4 && w2 >= -1e-4) {
                    float z = (float) (w0 * a[2] + w1 * b[2] + w2 * c[2]);
                    int idx = row + x;
                    if (z > zBuf[idx]) {
                        if (alpha >= 250) { zBuf[idx] = z; pixels[idx] = rgb; }
                        else {
                            int bg = pixels[idx];
                            int r = (((rgb >> 16) & 255) * alpha + ((bg >> 16) & 255) * (255 - alpha)) >> 8;
                            int gr = (((rgb >> 8) & 255) * alpha + ((bg >> 8) & 255) * (255 - alpha)) >> 8;
                            int bl = ((rgb & 255) * alpha + (bg & 255) * (255 - alpha)) >> 8;
                            pixels[idx] = (0xFF << 24) | (r << 16) | (gr << 8) | bl;
                        }
                    }
                }
            }
        }
    }

    private void drawLineZ(int[] pixels, int w, int h, double[] p0, double[] p1, int rgb) {
        int steps = (int) Math.max(Math.abs(p1[0] - p0[0]), Math.abs(p1[1] - p0[1]));
        if (steps <= 0) return;
        for (int i = 0; i <= steps; i++) {
            double t = (double) i / steps;
            int x = (int) Math.round(p0[0] + (p1[0] - p0[0]) * t);
            int y = (int) Math.round(p0[1] + (p1[1] - p0[1]) * t);
            if (x < 0 || x >= w || y < 0 || y >= h) continue;
            float z = (float) (p0[2] + (p1[2] - p0[2]) * t) + 0.15f;
            int idx = y * w + x;
            if (z >= zBuf[idx]) { zBuf[idx] = z; pixels[idx] = rgb; }
        }
    }
    @Override
    protected void paintComponent(Graphics g0) {
        super.paintComponent(g0);
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;

        if (frameBuf == null || frameBuf.getWidth() != w || frameBuf.getHeight() != h) {
            frameBuf = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
            zBuf = new float[w * h];
        }
        int[] pixels = ((DataBufferInt) frameBuf.getRaster().getDataBuffer()).getData();
        Arrays.fill(zBuf, -1e9f);

        Graphics2D gb = frameBuf.createGraphics();
        gb.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        gb.setPaint(new GradientPaint(0, 0, CadTheme.vpTop(), 0, h, CadTheme.vpBottom()));
        gb.fillRect(0, 0, w, h);

        for (int i = -100; i <= 100; i += 10) {
            gb.setColor(i % 50 == 0 ? CadTheme.gridMajor() : CadTheme.gridMinor());
            double[] a1 = project(new Vec3(i, 0, -100)), a2 = project(new Vec3(i, 0, 100));
            gb.drawLine((int) a1[0], (int) a1[1], (int) a2[0], (int) a2[1]);
            double[] b1 = project(new Vec3(-100, 0, i)), b2 = project(new Vec3(100, 0, i));
            gb.drawLine((int) b1[0], (int) b1[1], (int) b2[0], (int) b2[1]);
        }
        gb.dispose();

        List<Poly> polys = new ArrayList<>();
        Vec3 light = new Vec3(0.4, 0.85, 0.5).normalize();

        for (CadObject o : objects) {
            List<Vec3> wv = new ArrayList<>();
            List<double[]> pv = new ArrayList<>();
            for (Vec3 v : o.verts) {
                Vec3 world = o.transform(v);
                wv.add(world);
                pv.add(project(world));
            }
            int edgeRgb = (o == selected) ? 0xFF19822D : (o.isCut ? 0xFFC33232 : 0xFF4B555F);

            for (Face3D f : o.faces) {
                Vec3 v0 = wv.get(f.idx[0]), v1 = wv.get(f.idx[1]), v2 = wv.get(f.idx[2]);
                Vec3 norm = v1.sub(v0).cross(v2.sub(v0)).normalize();
                double shade = Math.max(0.5, Math.min(1.0, 0.6 + 0.4 * Math.max(0, norm.dot(light))));
                Color base = (o == selected) ? new Color(130, 215, 145) : o.color;
                int alpha = wireframe ? 35 : (o.isCut ? 165 : 255);
                int r = (int) (base.getRed() * shade), gr = (int) (base.getGreen() * shade), bl = (int) (base.getBlue() * shade);
                int fillRgb = (0xFF << 24) | (r << 16) | (gr << 8) | bl;

                Path2D path = new Path2D.Double();
                double avgD = 0;
                for (int i = 0; i < f.idx.length; i++) {
                    double[] pr = pv.get(f.idx[i]);
                    if (i == 0) path.moveTo(pr[0], pr[1]); else path.lineTo(pr[0], pr[1]);
                    avgD += pr[2];
                }
                path.closePath();
                polys.add(new Poly(avgD / f.idx.length, path, o));

                for (int i = 1; i < f.idx.length - 1; i++) {
                    drawTriZ(pixels, w, h, pv.get(f.idx[0]), pv.get(f.idx[i]), pv.get(f.idx[i + 1]), fillRgb, alpha);
                }
                for (int i = 0; i < f.idx.length; i++) {
                    drawLineZ(pixels, w, h, pv.get(f.idx[i]), pv.get(f.idx[(i + 1) % f.idx.length]), edgeRgb);
                }
            }
        }
        polys.sort(Comparator.comparingDouble(p -> p.depth));
        lastPolys = polys;

        Graphics2D g = (Graphics2D) g0;
        g.drawImage(frameBuf, 0, 0, null);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        int gx = 45, gy = h - 45;
        double yaw = Math.toRadians(camYaw), pitch = Math.toRadians(camPitch);
        Vec3[] axes = { new Vec3(28, 0, 0), new Vec3(0, 28, 0), new Vec3(0, 0, 28) };
        Color[] cols = { new Color(210, 45, 45), new Color(35, 150, 60), new Color(30, 100, 210) };
        String[] names = { "X", "Y", "Z" };
        g.setStroke(new BasicStroke(2f));
        for (int i = 0; i < 3; i++) {
            double x1a = axes[i].x * Math.cos(yaw) - axes[i].z * Math.sin(yaw);
            double z1a = axes[i].x * Math.sin(yaw) + axes[i].z * Math.cos(yaw);
            double y2a = axes[i].y * Math.cos(pitch) - z1a * Math.sin(pitch);
            int ex = gx + (int) x1a, ey = gy - (int) y2a;
            g.setColor(cols[i]); g.drawLine(gx, gy, ex, ey); g.drawString(names[i], ex + 3, ey);
        }
    }
    static void installHotkeys(ZBufferViewport vp, Runnable onSave, Runnable onDelete) {
        KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher(e -> {
            if (e.getID() != KeyEvent.KEY_PRESSED) return false;
            Component f = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
            if (f instanceof JTextField && !(f.getParent() instanceof JSpinner.DefaultEditor)) return false;
            int c = e.getKeyCode();
            if (e.isControlDown() && c == KeyEvent.VK_S) { onSave.run(); return true; }
            if (c == KeyEvent.VK_DELETE) { onDelete.run(); return true; }
            if (c == KeyEvent.VK_Z) { vp.wireframe = !vp.wireframe; vp.repaint(); return true; }
            if (c == KeyEvent.VK_F1) { vp.setAngles(0, 0); return true; }
            if (c == KeyEvent.VK_F2) { vp.setAngles(90, 0); return true; }
            if (c == KeyEvent.VK_F3) { vp.setAngles(0, 89.9); return true; }
            if (c == KeyEvent.VK_F4) { vp.setAngles(40, 28); return true; }
            return false;
        });
    }
}

class GostDrawingDialog extends JDialog {
    GostDrawingDialog(JFrame parent, List<CadObject> objects) {
        super(parent, "Чертёж детали (ГОСТ с размерами) — CosmoCAD 3D", true);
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
                g.drawString("Деталь 3D (Сборка)", sx + 8, sy + 20);
                g.drawString("Рабочий чертёж", sx + 8, sy + 50);
                g.drawString("Масштаб 2:1", sx + 190, sy + 20);
                g.drawString("Лист 1  Листов 1", sx + 190, sy + 50);
                g.drawString("CosmoCAD 3D v3.1", sx + 190, sy + 82);
                g.drawString("Разработал", sx + 8, sy + 82);

                drawView(g, objects, 230, 185, 0, "Главный вид (спереди)");
                drawView(g, objects, 230, 415, 1, "Вид сверху");
                drawView(g, objects, 560, 185, 2, "Вид слева");
            }

            private void drawView(Graphics2D g, List<CadObject> objs, int cx, int cy, int mode, String title) {
                g.setColor(Color.DARK_GRAY); g.setFont(new Font("SansSerif", Font.PLAIN, 11));
                g.drawString(title, cx - 55, cy - 95);
                double scale = 2.0;
                int minX = 9999, maxX = -9999, minY = 9999, maxY = -9999;

                for (CadObject o : objs) {
                    int x, y, rw, rh;
                    if (mode == 0) { x = cx + (int)((o.pos.x - o.size.x / 2) * scale); y = cy - (int)((o.pos.y + o.size.y / 2) * scale); rw = (int)(o.size.x * scale); rh = (int)(o.size.y * scale); }
                    else if (mode == 1) { x = cx + (int)((o.pos.x - o.size.x / 2) * scale); y = cy + (int)((o.pos.z - o.size.z / 2) * scale); rw = (int)(o.size.x * scale); rh = (int)(o.size.z * scale); }
                    else { x = cx + (int)((o.pos.z - o.size.z / 2) * scale); y = cy - (int)((o.pos.y + o.size.y / 2) * scale); rw = (int)(o.size.z * scale); rh = (int)(o.size.y * scale); }

                    if (!o.isCut) {
                        minX = Math.min(minX, x); maxX = Math.max(maxX, x + rw);
                        minY = Math.min(minY, y); maxY = Math.max(maxY, y + rh);
                    }
                    if (o.isCut) { g.setStroke(new BasicStroke(1.2f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f, new float[]{5f, 4f}, 0f)); g.setColor(new Color(180, 40, 40)); }
                    else { g.setStroke(new BasicStroke(1.8f)); g.setColor(Color.BLACK); }
                    if (mode == 1 && ("Окружность".equals(o.sketchShape) || "Конус".equals(o.sketchShape) || "Сфера".equals(o.sketchShape))) g.drawOval(x, y, rw, rh);
                    else g.drawRect(x, y, rw, rh);
                }

                if (minX < maxX && minY < maxY) {
                    g.setColor(new Color(20, 75, 165));
                    g.setStroke(new BasicStroke(1f));
                    int dimW = (int) Math.round((maxX - minX) / scale);
                    int dimH = (int) Math.round((maxY - minY) / scale);
                    int dy = maxY + 18;
                    g.drawLine(minX, maxY, minX, dy + 4);
                    g.drawLine(maxX, maxY, maxX, dy + 4);
                    g.drawLine(minX, dy, maxX, dy);
                    g.drawString(dimW + " мм", (minX + maxX) / 2 - 16, dy - 3);

                    int dx = maxX + 18;
                    g.drawLine(maxX, minY, dx + 4, minY);
                    g.drawLine(maxX, maxY, dx + 4, maxY);
                    g.drawLine(dx, minY, dx, maxY);
                    g.drawString(dimH + " мм", dx + 4, (minY + maxY) / 2 + 4);
                }
            }
        });
    }
}
