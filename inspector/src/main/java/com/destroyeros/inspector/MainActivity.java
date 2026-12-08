package com.destroyeros.inspector;

import android.app.Activity;
import android.os.Bundle;
import android.os.Build;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.PackageInfo;
import android.graphics.Color;
import android.widget.*;
import org.json.*;
import java.io.*;
import java.util.zip.*;
import java.nio.charset.StandardCharsets;

public final class MainActivity extends Activity {
    private static final int EXPORT = 42;
    private static final String FILE = "Destroyer_Inspector_2_2.zip";
    private TextView status;
    private Button scan, export;
    private boolean running;
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(24,24,24,24);
        TextView title = new TextView(this);
        title.setText("Destroyer Inspector 2.2 — BASIC");
        title.setTextSize(24);
        root.addView(title);
        scan = new Button(this);
        scan.setText("СОБРАТЬ ДИАГНОСТИКУ");
        root.addView(scan);
        export = new Button(this);
        export.setText("ЭКСПОРТ ZIP");
        root.addView(export);
        status = new TextView(this);
        status.setText("Только стандартные Android API. Без команд автомобилю.");
        root.addView(status);
        setContentView(root);
        export.setEnabled(new File(getFilesDir(), FILE).isFile());
        scan.setOnClickListener(v -> startScan());
        export.setOnClickListener(v -> {
            try {
                Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                intent.addCategory(Intent.CATEGORY_OPENABLE);
                intent.setType("application/zip");
                intent.putExtra(Intent.EXTRA_TITLE, FILE);
                startActivityForResult(intent, EXPORT);
            } catch (Exception e) { status.setText("Экспорт недоступен: " + e.getClass().getSimpleName()); }
        });
    }
    private void startScan() {
        if (running) return;
        running = true;
        scan.setEnabled(false);
        export.setEnabled(false);
        status.setText("Сканирование Android...");
        new Thread(() -> {
            String result;
            try {
                JSONObject report = new JSONObject();
                report.put("version", "2.2");
                report.put("mode", "basic");
                report.put("sdk", Build.VERSION.SDK_INT);
                report.put("android", Build.VERSION.RELEASE);
                report.put("manufacturer", Build.MANUFACTURER);
                report.put("model", Build.MODEL);
                JSONArray packages = new JSONArray();
                String[] names = {"com.binti.destroyer","com.binti.installer","com.byd.autovoice","com.byd.airconditioning","com.byd.carsettings","com.android.launcher3"};
                for (String name : names) {
                    JSONObject item = new JSONObject();
                    item.put("package", name);
                    try {
                        PackageInfo p = getPackageManager().getPackageInfo(name, 0);
                        item.put("visible", true);
                        item.put("version", p.versionName);
                    } catch (PackageManager.NameNotFoundException e) { item.put("visible", false); }
                    catch (RuntimeException e) { item.put("error", e.getClass().getSimpleName()); }
                    packages.put(item);
                }
                report.put("packages", packages);
                File tmp = new File(getFilesDir(), FILE + ".tmp");
                try (ZipOutputStream zip = new ZipOutputStream(new FileOutputStream(tmp))) {
                    zip.putNextEntry(new ZipEntry("diagnostic_report.json"));
                    zip.write(report.toString(2).getBytes(StandardCharsets.UTF_8));
                    zip.closeEntry();
                }
                if (!tmp.renameTo(new File(getFilesDir(), FILE))) throw new IOException("rename failed");
                result = "Отчёт готов. Нажмите ЭКСПОРТ ZIP.";
            } catch (Exception e) {
                result = "Ошибка: " + e.getClass().getSimpleName() + ": " + e.getMessage();
            }
            final String message = result;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                running = false;
                status.setText(message);
                scan.setEnabled(true);
                export.setEnabled(new File(getFilesDir(), FILE).isFile());
            });
        }, "basic-scan").start();
    }
    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request,result,data);
        if (request != EXPORT || result != RESULT_OK || data == null || data.getData() == null) return;
        try (InputStream in = new FileInputStream(new File(getFilesDir(), FILE));
             OutputStream out = getContentResolver().openOutputStream(data.getData())) {
            if (out == null) throw new IOException("output unavailable");
            byte[] buffer = new byte[4096];
            int n;
            while ((n = in.read(buffer)) != -1) out.write(buffer,0,n);
            status.setText("ZIP сохранён.");
        } catch (Exception e) { status.setText("Ошибка экспорта: " + e.getClass().getSimpleName()); }
    }
}
