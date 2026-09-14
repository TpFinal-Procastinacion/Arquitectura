package com.ipm.launcherdemo;

import android.app.AppOpsManager;
import android.app.usage.UsageStats;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.os.Process;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * UsageStatsHelper — lee cuánto tiempo estuvo en primer plano cada app hoy.
 *
 * Requiere el permiso especial PACKAGE_USAGE_STATS.
 * No es un runtime permission: hay que ir a
 * Configuración → Apps → Acceso especial → Acceso a datos de uso.
 */
public class UsageStatsHelper {

    /** true si el usuario ya concedió el permiso de uso. */
    public static boolean tienePermiso(Context ctx) {
        AppOpsManager appOps = (AppOpsManager) ctx.getSystemService(Context.APP_OPS_SERVICE);
        int modo = appOps.checkOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            Process.myUid(),
            ctx.getPackageName());
        return modo == AppOpsManager.MODE_ALLOWED;
    }

    /**
     * Retorna mapa packageName → milisegundos en primer plano en las últimas 24 h.
     * Si no hay permiso, retorna mapa vacío.
     */
    public static Map<String, Long> obtenerUsoHoy(Context ctx) {
        Map<String, Long> result = new HashMap<>();
        if (!tienePermiso(ctx)) return result;

        UsageStatsManager usm =
            (UsageStatsManager) ctx.getSystemService(Context.USAGE_STATS_SERVICE);

        long ahora    = System.currentTimeMillis();
        long hace24hs = ahora - 24L * 60 * 60 * 1000;

        List<UsageStats> stats = usm.queryUsageStats(
            UsageStatsManager.INTERVAL_DAILY, hace24hs, ahora);

        if (stats != null) {
            for (UsageStats s : stats) {
                long t = s.getTotalTimeInForeground();
                if (t > 0) {
                    Long prev = result.get(s.getPackageName());
                    result.put(s.getPackageName(), (prev != null ? prev : 0L) + t);
                }
            }
        }
        return result;
    }

    /** Convierte ms en texto legible: "< 1 min" / "5 min" / "1h 20m" */
    public static String formatearTiempo(long ms) {
        long horas   = ms / (60L * 60 * 1000);
        long minutos = (ms % (60L * 60 * 1000)) / (60 * 1000);
        if (horas > 0)   return horas + "h " + minutos + "m";
        if (minutos > 0) return minutos + " min";
        return "< 1 min";
    }
}
