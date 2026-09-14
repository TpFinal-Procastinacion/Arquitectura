package com.ipm.launcherdemo;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * AppAdapter — muestra ícono + nombre + tiempo de uso de cada app instalada.
 * Soporta filtrado en tiempo real desde la barra de búsqueda del drawer.
 */
public class AppAdapter extends RecyclerView.Adapter<AppAdapter.AppViewHolder> {

    private final Context            context;
    private final List<ResolveInfo>  todasLasApps;
    private       List<ResolveInfo>  appsMostradas;
    private final PackageManager     pm;
    private       Map<String, Long>  usageStats;

    public AppAdapter(Context context, List<ResolveInfo> apps, Map<String, Long> usageStats) {
        this.context       = context;
        this.todasLasApps  = apps;
        this.appsMostradas = new ArrayList<>(apps);
        this.pm            = context.getPackageManager();
        this.usageStats    = usageStats;
    }

    /** Filtra la lista según lo que escribe el usuario. */
    public void filtrar(String query) {
        appsMostradas = new ArrayList<>();
        if (query == null || query.trim().isEmpty()) {
            appsMostradas.addAll(todasLasApps);
        } else {
            String q = query.toLowerCase().trim();
            for (ResolveInfo app : todasLasApps) {
                if (app.loadLabel(pm).toString().toLowerCase().contains(q))
                    appsMostradas.add(app);
            }
        }
        notifyDataSetChanged();
    }

    /** Actualiza el mapa de stats cuando el usuario vuelve de Configuración. */
    public void actualizarUsageStats(Map<String, Long> nuevoStats) {
        this.usageStats = nuevoStats;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public AppViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(context).inflate(R.layout.item_app, parent, false);
        return new AppViewHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull AppViewHolder h, int position) {
        ResolveInfo app     = appsMostradas.get(position);
        String      pkg     = app.activityInfo.packageName;

        h.icono.setImageDrawable(app.loadIcon(pm));
        h.nombre.setText(app.loadLabel(pm).toString());

        // Tiempo de uso (solo si tenemos permiso y datos)
        if (usageStats != null && usageStats.containsKey(pkg)) {
            long ms = usageStats.get(pkg);
            h.tiempoUso.setText(UsageStatsHelper.formatearTiempo(ms));

            // Color según tiempo de uso:
            //  < 10 min  → azul  (normal)
            //  10-15 min → amarillo (moderado)
            //  > 15 min  → rojo  (alto)
            long minutos = ms / (60 * 1000);
            if (minutos >= 15) {
                h.tiempoUso.setTextColor(0xFFFF4444); // rojo
            } else if (minutos >= 10) {
                h.tiempoUso.setTextColor(0xFFFFCC00); // amarillo
            } else {
                h.tiempoUso.setTextColor(0xFF3D8BFF); // azul (acento)
            }

            h.tiempoUso.setVisibility(View.VISIBLE);
        } else {
            h.tiempoUso.setVisibility(View.GONE);
        }

        // Lanzar la app al tocar
        h.itemView.setOnClickListener(v -> {
            Intent intent = pm.getLaunchIntentForPackage(pkg);
            if (intent != null) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                context.startActivity(intent);
            }
        });
    }

    @Override
    public int getItemCount() { return appsMostradas.size(); }

    static class AppViewHolder extends RecyclerView.ViewHolder {
        ImageView icono;
        TextView  nombre;
        TextView  tiempoUso;

        AppViewHolder(@NonNull View v) {
            super(v);
            icono     = v.findViewById(R.id.ivIconoApp);
            nombre    = v.findViewById(R.id.tvNombreApp);
            tiempoUso = v.findViewById(R.id.tvTiempoUso);
        }
    }
}
