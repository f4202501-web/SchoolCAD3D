import java.awt.Color;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;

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
    String opType; // "Выдавливание", "Вращение", "Вырез", "Пирамида", "Сфера"
    String sketchShape; // "Прямоугольник", "Окружность", "Шестигранник", "Конус", "Сфера"
    boolean isCut; // true = операция "Вырезать выдавливанием" (отверстие/паз)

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
            if (o.isCut) continue; // вырезы не экспортируются как сплошное тело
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
