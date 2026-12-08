package com.destroyeros.inspector;

import android.app.Activity;
import android.os.Bundle;
import android.os.Build;
import android.content.Intent;
import android.content.pm.*;
import android.content.Context;
import android.graphics.Color;
import android.view.View;
import android.widget.*;
import org.json.*;
import java.io.*;
import java.lang.reflect.*;
import java.util.*;
import java.util.zip.*;

public final class MainActivity extends Activity {
    private static final int EXPORT_ZIP = 42;
    private TextView status;
    private byte[] zipBytes;
    private File reportFile;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(28,28,28,28);
        root.setBackgroundColor(Color.rgb(16,22,30));
        TextView head = new TextView(this);
        head.setText("DESTROYER INSPECTOR 2.1");
        head.setTextColor(Color.rgb(220,185,115));
        head.setTextSize(24);
        root.addView(head);
        TextView info = new TextView(this);
        info.setText("READ ONLY • No root • No CAN/ECU/BMS commands\nAll reports stay on this device until you export them.");
        info.setTextColor(Color.WHITE);
        info.setPadding(0,16,0,16);
        root.addView(info);
        Button scan = new Button(this);
        scan.setText("СОБРАТЬ ДИАГНОСТИКУ");
        root.addView(scan);
        status = new TextView(this);
        status.setTextColor(Color.WHITE);
        status.setPadding(0,18,0,0);
        root.addView(status);
        Button export = new Button(this);
        export.setText("ЭКСПОРТ ZIP");
        export.setEnabled(false);
        root.addView(export);
        export.setOnClickListener(v -> {
            try {
                Intent save = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                save.addCategory(Intent.CATEGORY_OPENABLE);
                save.setType("application/zip");
                save.putExtra(Intent.EXTRA_TITLE, "Destroyer_Inspector_2_1.zip");
                startActivityForResult(save, EXPORT_ZIP);
            } catch (Exception ex) { status.setText("Экспорт недоступен: " + ex + "\nЛокальный файл: " + reportFile); }
        });
        setContentView(root);
        scan.setOnClickListener(v -> {
            scan.setEnabled(false);
            status.setText("Собираю локальный отчёт…");
            new Thread(() -> {
                try {
                    byte[] result = buildZip();
                    File local = new File(getExternalFilesDir(null) != null ? getExternalFilesDir(null) : getFilesDir(), "Destroyer_Inspector_2_1.zip");
                    try (FileOutputStream out = new FileOutputStream(local)) { out.write(result); }
                    runOnUiThread(() -> {
                        zipBytes = result;
                        reportFile = local;
                        status.setText("Готово: " + result.length + " байт. ZIP сохранён: " + local.getAbsolutePath());
                        scan.setEnabled(true);
                        export.setEnabled(true);
                    });
                } catch (Throwable ex) {
                    runOnUiThread(() -> {
                        scan.setEnabled(true);
                        status.setText("Ошибка диагностики: " + ex.getClass().getSimpleName() + ": " + ex.getMessage());
                    });
                }
            }).start();
        });
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request,result,data);
        if (request != EXPORT_ZIP || result != RESULT_OK || data == null || zipBytes == null) return;
        try (OutputStream out = getContentResolver().openOutputStream(data.getData())) {
            if (out == null) throw new IOException("output unavailable");
            out.write(zipBytes);
            status.setText("ZIP сохранён. Просмотри его перед передачей: отчёт содержит сведения об устройстве.");
        } catch (Exception ex) { status.setText("Не удалось сохранить: " + ex.getMessage()); }
    }

    private byte[] buildZip() throws Exception {
        JSONObject device = new JSONObject();
        device.put("android_release", Build.VERSION.RELEASE);
        device.put("sdk", Build.VERSION.SDK_INT);
        device.put("manufacturer", Build.MANUFACTURER);
        device.put("model", Build.MODEL);
        device.put("board", Build.BOARD);
        device.put("hardware", Build.HARDWARE);
        device.put("fingerprint", Build.FINGERPRINT);
        device.put("screen_width_pixels", getResources().getDisplayMetrics().widthPixels);
        device.put("screen_height_pixels", getResources().getDisplayMetrics().heightPixels);
        device.put("density", getResources().getDisplayMetrics().density);

        PackageManager pm = getPackageManager();
        JSONArray applications = new JSONArray();
        JSONArray permissions = new JSONArray();
        String[] targetPackages = {
            "com.binti.destroyer", "com.binti.installer", "com.byd.autovoice",
            "com.byd.autovoice.aispeech", "com.byd.airconditioning", "com.byd.carsettings",
            "com.byd.providers.carstatus", "com.byd.providers.carsettings",
            "com.android.launcher3", "com.byd.mediacenter", "com.byd.systemsettings"
        };
        for (String p : targetPackages) {
            JSONObject obj = new JSONObject();
            obj.put("package", p);
            try {
                PackageInfo pkg = pm.getPackageInfo(p, PackageManager.GET_PERMISSIONS |
                    PackageManager.GET_ACTIVITIES | PackageManager.GET_SERVICES |
                    PackageManager.GET_PROVIDERS | PackageManager.GET_RECEIVERS);
                obj.put("installed", true);
                obj.put("version", pkg.versionName == null ? "" : pkg.versionName);
                obj.put("firstInstallTime", pkg.firstInstallTime);
                obj.put("requestedPermissions", strings(pkg.requestedPermissions));
                JSONArray permissionStates = new JSONArray();
                if (pkg.requestedPermissions != null) {
                    for (int i=0; i<pkg.requestedPermissions.length; i++) {
                        JSONObject item = new JSONObject();
                        item.put("name", pkg.requestedPermissions[i]);
                        int f = pkg.requestedPermissionsFlags == null ? 0 : pkg.requestedPermissionsFlags[i];
                        item.put("granted_flag", (f & PackageInfo.REQUESTED_PERMISSION_GRANTED) != 0);
                        permissionStates.put(item);
                    }
                }
                obj.put("permissionStates", permissionStates);
                obj.put("activities", components(pkg.activities));
                obj.put("services", components(pkg.services));
                obj.put("providers", components(pkg.providers));
                obj.put("receivers", components(pkg.receivers));
            } catch (Throwable error) { obj.put("installed", false); obj.put("error", error.getClass().getSimpleName()); }
            applications.put(obj);
        }

        try {
            for (PermissionInfo p : pm.queryPermissionsByGroup(null, 0)) {
                if (p.name != null && p.name.toUpperCase(Locale.US).contains("BYD")) {
                    JSONObject x = new JSONObject();
                    x.put("name", p.name);
                    x.put("protectionLevel", p.protectionLevel);
                    x.put("packageName", p.packageName);
                    permissions.put(x);
                }
            }
        } catch (Throwable ignored) { }
        // Also resolve known permission names individually; Android may not list private groups.
        String[] names = {"BYDAUTO_ENERGY_GET","BYDAUTO_TYRE_GET","BYDAUTO_POWER_GET",
            "BYDAUTO_CHARGING_GET","BYDAUTO_ENGINE_GET","BYDAUTO_VEHICLE_DATA_GET",
            "BYDAUTO_SENSOR_GET","BYDAUTO_AC_GET","BYDAUTO_AC_SET",
            "BYDAUTO_BODYWORK_GET","BYDAUTO_BODYWORK_SET"};
        for (String n : names) {
            try {
                PermissionInfo pi = pm.getPermissionInfo("android.permission." + n, 0);
                JSONObject x = new JSONObject();
                x.put("name", pi.name);
                x.put("protectionLevel", pi.protectionLevel);
                x.put("packageName", pi.packageName);
                permissions.put(x);
            } catch (Throwable ignored) {}
        }

        JSONArray api = new JSONArray();
        String[] classes = {
            "android.hardware.bydauto.BYDAutoEnergyDevice",
            "android.hardware.bydauto.BYDAutoTyreDevice",
            "android.hardware.bydauto.BYDAutoAcDevice",
            "android.hardware.bydauto.BYDAutoPowerDevice",
            "android.hardware.bydauto.BYDAutoVehicleDataDevice",
            "android.hardware.bydauto.BYDAutoChargingDevice",
            "android.hardware.bydauto.BYDAutoBodyworkDevice",
            "android.hardware.bydauto.BYDAutoDoorLockDevice",
            "android.hardware.bydauto.BYDAutoSpeedDevice",
            "android.hardware.bydauto.BYDAutoEngineDevice",
            "android.hardware.bydauto.BYDAutoMotorDevice"
        };
        for (String name : classes) {
            JSONObject o = new JSONObject();
            o.put("class",name);
            try {
                Class<?> c = Class.forName(name, false, getClassLoader());
                o.put("found", true);
                JSONArray signatures = new JSONArray();
                for (Method method : c.getDeclaredMethods()) signatures.put(method.toGenericString());
                o.put("method_signatures",signatures);
            } catch (Throwable e) { o.put("found",false); o.put("error",e.getClass().getSimpleName()); }
            api.put(o);
        }

        JSONObject report = new JSONObject();
        report.put("app","Destroyer Inspector 2.1");
        report.put("policy","No automotive method invocation. Introspection only.");
        report.put("device",device);
        report.put("applications",applications);
        report.put("permissions",permissions);
        report.put("byd_api",api);

        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(buffer)) {
            addEntry(zip,"diagnostic_report.json",report.toString(2));
            addEntry(zip,"README.txt","Destroyer Inspector 2.1. Read-only local inspection.\nNo network access, root, or vehicle commands.\nReview report before sharing because device fingerprint and package metadata can identify your unit.\nAn absent package or class can mean visibility restrictions, not necessarily that it is missing.\n");
        }
        return buffer.toByteArray();
    }

    private static JSONArray strings(String[] data) {
        JSONArray a = new JSONArray();
        if(data != null) for (String s : data) a.put(s);
        return a;
    }
    private static JSONArray components(ComponentInfo[] data) {
        JSONArray a = new JSONArray();
        if (data != null) for (ComponentInfo c : data) {
            JSONObject x = new JSONObject();
            try {
                x.put("name", c.name);
                x.put("exported", c.exported);
                String permission = c instanceof ActivityInfo ? ((ActivityInfo)c).permission : c instanceof ServiceInfo ? ((ServiceInfo)c).permission : null;
                x.put("permission", permission == null ? "" : permission);
                if (c instanceof ProviderInfo) {
                    ProviderInfo provider = (ProviderInfo)c;
                    x.put("authority", provider.authority);
                    x.put("readPermission", provider.readPermission);
                    x.put("writePermission", provider.writePermission);
                }
            } catch (JSONException ignored) {}
            a.put(x);
        }
        return a;
    }
    private static void addEntry(ZipOutputStream zip, String name, String value) throws IOException {
        zip.putNextEntry(new ZipEntry(name));
        zip.write(value.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        zip.closeEntry();
    }
}
