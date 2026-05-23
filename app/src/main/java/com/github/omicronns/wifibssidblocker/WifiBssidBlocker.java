package com.github.omicronns.wifibssidblocker;

import android.net.wifi.ScanResult;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

public class WifiBssidBlocker implements IXposedHookLoadPackage {

    private static final String MODULE_PACKAGE = "com.github.omicronns.wifibssidblocker";

    private static final String PROP_BLOCKED_BSSIDS =
            "persist.wifibssidblocker.bssids";

    @Override
    public void handleLoadPackage(final XC_LoadPackage.LoadPackageParam lpparam) {
        if (MODULE_PACKAGE.equals(lpparam.packageName)) {
            XposedBridge.log("WifiBssidBlocker: skipping own config app");
            return;
        }
        XposedBridge.log("WifiBssidBlocker: hooking " + lpparam.packageName);

        try {
            XposedHelpers.findAndHookMethod(
                    "android.net.wifi.WifiManager",
                    lpparam.classLoader,
                    "getScanResults",
                    new XC_MethodHook() {
                        @Override
                        protected void afterHookedMethod(MethodHookParam param) {
                            Object result = param.getResult();

                            if (!(result instanceof List<?>)) {
                                return;
                            }

                            Set<String> blockedBssids = loadBlockedBssids();

                            if (blockedBssids.isEmpty()) {
                                return;
                            }

                            List<?> original = (List<?>) result;
                            ArrayList<ScanResult> filtered = new ArrayList<>();

                            for (Object item : original) {
                                if (!(item instanceof ScanResult)) {
                                    continue;
                                }

                                ScanResult scan = (ScanResult) item;
                                String bssid = normalize(scan.BSSID);

                                if (!blockedBssids.contains(bssid)) {
                                    filtered.add(scan);
                                }
                            }

                            if (filtered.size() != original.size()) {
                                XposedBridge.log(
                                        "WifiBssidBlocker: filtered "
                                                + (original.size() - filtered.size())
                                                + " scan result(s) in "
                                                + lpparam.packageName
                                );
                            }

                            param.setResult(filtered);
                        }
                    }
            );

            XposedBridge.log(
                    "WifiBssidBlocker: hooked WifiManager.getScanResults in "
                            + lpparam.packageName
            );

        } catch (Throwable t) {
            XposedBridge.log(
                    "WifiBssidBlocker error in "
                            + lpparam.packageName
                            + ": "
                            + t
            );
        }
    }

    private static Set<String> loadBlockedBssids() {
        Set<String> out = new HashSet<>();

        try {
            String raw = getSystemProperty(PROP_BLOCKED_BSSIDS, "");

            XposedBridge.log("WifiBssidBlocker: prop raw=[" + raw + "]");

            for (String part : raw.split("[,;\\s]+")) {
                String bssid = normalize(part);

                if (isValidBssid(bssid)) {
                    out.add(bssid);
                }
            }

            XposedBridge.log("WifiBssidBlocker: prop parsed=" + out);

        } catch (Throwable t) {
            XposedBridge.log("WifiBssidBlocker: failed to read property: " + t);
        }

        return out;
    }

    private static String getSystemProperty(String key, String def) {
        try {
            Class<?> sp = Class.forName("android.os.SystemProperties");
            return (String) sp
                    .getMethod("get", String.class, String.class)
                    .invoke(null, key, def);
        } catch (Throwable t) {
            XposedBridge.log("WifiBssidBlocker: SystemProperties.get failed: " + t);
            return def;
        }
    }

    private static boolean isValidBssid(String bssid) {
        return bssid.matches("^[0-9A-F]{2}(:[0-9A-F]{2}){5}$");
    }

    private static String normalize(String bssid) {
        if (bssid == null) return "";
        return bssid.trim().toUpperCase(Locale.US);
    }
}
