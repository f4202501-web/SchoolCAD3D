import javax.print.*;
import javax.swing.*;
import java.awt.*;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import java.util.List;

class PrintManager {
    static File nativeDialog(Frame parent, String title, String defName, boolean saveMode) {
        FileDialog fd = new FileDialog(parent, title, saveMode ? FileDialog.SAVE : FileDialog.LOAD);
        if (defName != null) fd.setFile(defName);
        fd.setVisible(true);
        if (fd.getFile() == null) return null;
        return new File(fd.getDirectory(), fd.getFile());
    }

    static void saveProject(CosmoMainFrame frame, List<CadObject> objects, JLabel status) {
        String[] formats = {
            "STL (.stl) — Мировой стандарт для 3D-печати и слайсеров",
            "OBJ (.obj) — Мировой стандарт для Blender, 3ds Max и игр",
            "PLY (.ply) — Инженерный стандарт 3D-сканирования и САПР",
            "SCAD (.scad) — Файл проекта CosmoCAD 3D (сохраняет дерево)"
        };
        String choice = (String) JOptionPane.showInputDialog(
            frame,
            "Выберите формат файла для сохранения модели:",
            "Сохранить модель как... (Выбор стандарта)",
            JOptionPane.QUESTION_MESSAGE,
            null,
            formats,
            formats[0]
        );
        if (choice == null) return;

        String ext = ".stl";
        if (choice.startsWith("OBJ")) ext = ".obj";
        else if (choice.startsWith("PLY")) ext = ".ply";
        else if (choice.startsWith("SCAD")) ext = ".scad";

        File f = nativeDialog(frame, "Сохранить файл (" + ext.toUpperCase() + ")", "Detal_1" + ext, true);
        if (f == null) return;
        if (!f.getName().toLowerCase().endsWith(ext)) {
            f = new File(f.getParentFile(), f.getName() + ext);
        }

        try {
            if (ext.equals(".scad")) CadStorage.save(f, objects);
            else if (ext.equals(".stl")) CadStorage.exportStl(f, objects);
            else if (ext.equals(".obj")) exportObj(f, objects);
            else if (ext.equals(".ply")) exportPly(f, objects);

            status.setText("  Файл сохранён (" + ext.toUpperCase() + "): " + f.getAbsolutePath());
            JOptionPane.showMessageDialog(frame, "Модель успешно сохранена в формате " + ext.toUpperCase() + ":\n" + f.getAbsolutePath());
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(frame, "Ошибка сохранения: " + ex.getMessage());
        }
    }
    static void exportObj(File f, List<CadObject> objects) throws Exception {
        StringBuilder sb = new StringBuilder("# CosmoCAD 3D Wavefront OBJ\n");
        int vOffset = 1;
        for (CadObject o : objects) {
            if (o.isCut) continue;
            sb.append("o ").append(o.name.replace(' ', '_').replace(':', '_')).append("\n");
            for (Vec3 v : o.verts) {
                Vec3 w = o.transform(v);
                sb.append(String.format(Locale.US, "v %.4f %.4f %.4f\n", w.x, w.y, w.z));
            }
            for (Face3D face : o.faces) {
                sb.append("f");
                for (int idx : face.idx) sb.append(" ").append(idx + vOffset);
                sb.append("\n");
            }
            vOffset += o.verts.size();
        }
        Files.write(f.toPath(), sb.toString().getBytes(StandardCharsets.UTF_8));
    }

    static void exportPly(File f, List<CadObject> objects) throws Exception {
        List<Vec3> allVerts = new ArrayList<>();
        List<int[]> allFaces = new ArrayList<>();
        int vOffset = 0;
        for (CadObject o : objects) {
            if (o.isCut) continue;
            for (Vec3 v : o.verts) allVerts.add(o.transform(v));
            for (Face3D face : o.faces) {
                int[] fIdx = new int[face.idx.length];
                for (int i = 0; i < face.idx.length; i++) fIdx[i] = face.idx[i] + vOffset;
                allFaces.add(fIdx);
            }
            vOffset += o.verts.size();
        }
        StringBuilder sb = new StringBuilder();
        sb.append("ply\nformat ascii 1.0\ncomment Exported from CosmoCAD 3D\n");
        sb.append("element vertex ").append(allVerts.size()).append("\n");
        sb.append("property float x\nproperty float y\nproperty float z\n");
        sb.append("element face ").append(allFaces.size()).append("\n");
        sb.append("property list uchar int vertex_indices\nend_header\n");
        for (Vec3 v : allVerts) {
            sb.append(String.format(Locale.US, "%.4f %.4f %.4f\n", v.x, v.y, v.z));
        }
        for (int[] face : allFaces) {
            sb.append(face.length);
            for (int idx : face) sb.append(" ").append(idx);
            sb.append("\n");
        }
        Files.write(f.toPath(), sb.toString().getBytes(StandardCharsets.UTF_8));
    }

    static void loadProject(CosmoMainFrame frame, List<CadObject> objects, Runnable onLoaded) {
        File f = nativeDialog(frame, "Открыть проект CosmoCAD 3D", "*.scad", false);
        if (f == null) return;
        try {
            objects.clear();
            objects.addAll(CadStorage.load(f));
            onLoaded.run();
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(frame, "Ошибка открытия: " + ex.getMessage());
        }
    }
    static void exportStl(Frame frame, List<CadObject> objects) {
        if (objects.isEmpty()) return;
        File f = nativeDialog(frame, "Экспорт .STL для 3D-принтера", "Detal_1.stl", true);
        if (f == null) return;
        if (!f.getName().toLowerCase().endsWith(".stl")) f = new File(f.getParentFile(), f.getName() + ".stl");
        try {
            CadStorage.exportStl(f, objects);
            JOptionPane.showMessageDialog(frame, "Модель успешно сохранена:\n" + f.getAbsolutePath());
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(frame, "Ошибка экспорта: " + ex.getMessage());
        }
    }

    static void openPrintDialog(Frame parent, List<CadObject> objects) {
        JDialog dlg = new JDialog(parent, "Подготовка к 3D-печати — CosmoCAD 3D", true);
        dlg.setSize(580, 440);
        dlg.setLocationRelativeTo(parent);
        dlg.setLayout(new BorderLayout(10, 10));

        DefaultComboBoxModel<String> printerModel = new DefaultComboBoxModel<>();
        JComboBox<String> cbPrinter = new JComboBox<>(printerModel);
        cbPrinter.setEditable(true);

        JSpinner spBedX = new JSpinner(new SpinnerNumberModel(220, 50, 1000, 10));
        JSpinner spBedZ = new JSpinner(new SpinnerNumberModel(220, 50, 1000, 10));
        JComboBox<String> cbPlastic = new JComboBox<>(new String[]{
            "PLA (Сопло 200°C / Стол 60°C — для старых и новых принтеров)",
            "PETG (Сопло 235°C / Стол 80°C)",
            "ABS (Сопло 245°C / Стол 100°C)"
        });
        JSpinner spInfill = new JSpinner(new SpinnerNumberModel(20, 5, 100, 5));
        JLabel lblDetect = new JLabel("Поиск подключённых 3D-принтеров...");
        Runnable scan = () -> {
            printerModel.removeAllElements();
            List<String> found = new ArrayList<>();
            try {
                Process p = new ProcessBuilder("cmd.exe", "/c", "wmic path Win32_PnPEntity where \"Name like '%(COM%'\" get Name").start();
                Scanner sc = new Scanner(p.getInputStream(), "CP866");
                while (sc.hasNextLine()) {
                    String s = sc.nextLine().trim();
                    if (!s.isEmpty() && !s.equalsIgnoreCase("Name")) found.add("[Автообнаружен USB] " + s);
                }
                sc.close();
            } catch (Exception ignored) {}

            for (PrintService ps : PrintServiceLookup.lookupPrintServices(null, null)) {
                String n = ps.getName();
                if (n.toLowerCase().matches(".*(3d|maker|anycubic|creality|prusa|picaso).*")) {
                    found.add("[Системный 3D-принтер] " + n);
                }
            }

            if (!found.isEmpty()) {
                for (String s : found) printerModel.addElement(s);
                lblDetect.setText("Найдено устройств: " + found.size() + " (можно выбрать другое или вписать вручную)");
                lblDetect.setForeground(new Color(30, 140, 60));
            } else {
                lblDetect.setText("USB-принтер не подключён — выберите старую или новую модель из списка:");
                lblDetect.setForeground(new Color(160, 95, 20));
            }

            printerModel.addElement("Creality Ender-3 / V3 (220×220 мм)");
            printerModel.addElement("Старый Prusa i3 / Anet A8 / RepRap (200×200 мм)");
            printerModel.addElement("Anycubic i3 Mega / Kobra (210×210 мм)");
            printerModel.addElement("Flying Bear Ghost 5 / 6 (255×210 мм)");
            printerModel.addElement("Picaso Designer / Старый принтер 150×150 мм");
        };
        scan.run();

        cbPrinter.addActionListener(e -> {
            String sel = String.valueOf(cbPrinter.getSelectedItem());
            if (sel.contains("200×200")) { spBedX.setValue(200); spBedZ.setValue(200); }
            else if (sel.contains("210×210")) { spBedX.setValue(210); spBedZ.setValue(210); }
            else if (sel.contains("150×150")) { spBedX.setValue(150); spBedZ.setValue(150); }
            else if (sel.contains("255×210")) { spBedX.setValue(255); spBedZ.setValue(210); }
            else { spBedX.setValue(220); spBedZ.setValue(220); }
        });
        double solidVol = 0, cutVol = 0, maxX = 0, maxZ = 0;
        for (CadObject o : objects) {
            if (o.isCut) cutVol += o.getVolumeCm3();
            else {
                solidVol += o.getVolumeCm3();
                maxX = Math.max(maxX, Math.abs(o.pos.x) * 2 + o.size.x);
                maxZ = Math.max(maxZ, Math.abs(o.pos.z) * 2 + o.size.z);
            }
        }
        final double netVol = Math.max(0.2, solidVol - cutVol), reqX = maxX, reqZ = maxZ;

        JLabel lblStats = new JLabel();
        lblStats.setBorder(BorderFactory.createTitledBorder("Проверка стола и расчёт пластика"));

        Runnable recalc = () -> {
            int infill = ((Number) spInfill.getValue()).intValue();
            int bx = ((Number) spBedX.getValue()).intValue();
            int bz = ((Number) spBedZ.getValue()).intValue();
            boolean fits = (reqX <= bx && reqZ <= bz);
            double effVol = netVol * (0.25 + 0.75 * (infill / 100.0));
            double grams = effVol * 1.24;
            int mins = Math.max(8, (int)(effVol * 4.2));
            String fitHtml = fits
                ? "<font color='#1e8c3c'><b>Помещается на стол (" + (int)reqX + "×" + (int)reqZ + " мм из " + bx + "×" + bz + " мм) ✓</b></font>"
                : "<font color='#cc2222'><b>ВНИМАНИЕ: Деталь больше стола принтера (" + (int)reqX + "×" + (int)reqZ + " мм)!</b></font>";

            lblStats.setText(String.format(Locale.US,
                "<html>• Чистый объём модели: <b>%.2f см³</b><br>" +
                "• Расход пластика (%d%% заполнение): <b>%.1f г</b><br>" +
                "• Примерное время печати: <b>%d ч %02d мин</b><br>" +
                "• Проверка стола принтера: %s</html>",
                netVol, infill, grams, mins / 60, mins % 60, fitHtml));
        };
        recalc.run();
        spInfill.addChangeListener(e -> recalc.run());
        spBedX.addChangeListener(e -> recalc.run());
        spBedZ.addChangeListener(e -> recalc.run());

        JPanel top = new JPanel(new BorderLayout(6, 6));
        top.setBorder(BorderFactory.createEmptyBorder(10, 12, 0, 12));
        JButton btnScan = new JButton("Обновить поиск");
        btnScan.addActionListener(e -> { scan.run(); recalc.run(); });
        top.add(lblDetect, BorderLayout.CENTER);
        top.add(btnScan, BorderLayout.EAST);

        JPanel form = new JPanel(new GridLayout(5, 2, 8, 8));
        form.setBorder(BorderFactory.createEmptyBorder(8, 12, 4, 12));
        form.add(new JLabel("Принтер (авто или вручную):")); form.add(cbPrinter);
        form.add(new JLabel("Ширина стола X (мм):")); form.add(spBedX);
        form.add(new JLabel("Глубина стола Z (мм):")); form.add(spBedZ);
        form.add(new JLabel("Пластик и температура:")); form.add(cbPlastic);
        form.add(new JLabel("Заполнение детали (%):")); form.add(spInfill);

        JPanel center = new JPanel(new BorderLayout(8, 8));
        center.add(form, BorderLayout.NORTH);
        center.add(lblStats, BorderLayout.CENTER);

        JPanel bottom = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 10));
        JButton btnStl = new JButton("Сохранить .STL для печати...");
        btnStl.setBackground(new Color(0, 120, 215)); btnStl.setForeground(Color.WHITE);
        btnStl.addActionListener(e -> { dlg.dispose(); exportStl(parent, objects); });
        JButton btnClose = new JButton("Закрыть");
        btnClose.addActionListener(e -> dlg.dispose());
        bottom.add(btnClose); bottom.add(btnStl);

        dlg.add(top, BorderLayout.NORTH);
        dlg.add(center, BorderLayout.CENTER);
        dlg.add(bottom, BorderLayout.SOUTH);
        dlg.setVisible(true);
    }
}
