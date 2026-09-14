package com.ipm.launcherdemo;

import android.app.Activity;
import android.app.role.RoleManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.google.android.material.bottomsheet.BottomSheetBehavior;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

public class MainActivity extends AppCompatActivity {

    private static final int REQUEST_ROLE_LAUNCHER = 1;

    // Zona horaria fija de Argentina (UTC-3, sin horario de verano)
    private static final TimeZone TZ_AR   = TimeZone.getTimeZone("America/Argentina/Buenos_Aires");
    private static final Locale   LOCALE_AR = new Locale("es", "AR");

    private TextView tvHora;
    private TextView tvFecha;
    private AppAdapter appAdapter;
    private BottomSheetBehavior<View> bottomSheet;

    private final Handler relojHandler = new Handler(Looper.getMainLooper());
    private final Runnable relojRunnable = new Runnable() {
        @Override public void run() {
            actualizarReloj();
            relojHandler.postDelayed(this, 1000);
        }
    };

    // ── Ciclo de vida ─────────────────────────────────────────────────────────

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        tvHora  = findViewById(R.id.tvHora);
        tvFecha = findViewById(R.id.tvFecha);

        configurarBottomSheet();
        configurarGrillaApps();
        verificarLauncherPredeterminado();
        verificarPermisoUsageStats();
    }

    @Override
    protected void onResume() {
        super.onResume();
        relojHandler.post(relojRunnable);
        // Refrescar stats de uso cada vez que el usuario vuelve al launcher
        if (appAdapter != null && UsageStatsHelper.tienePermiso(this)) {
            Map<String, Long> stats = UsageStatsHelper.obtenerUsoHoy(this);
            appAdapter.actualizarUsageStats(stats);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        relojHandler.removeCallbacks(relojRunnable);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        // nada extra necesario
    }

    @Override
    public void onBackPressed() {
        // Cerrar el panel si está abierto; si no, no hacer nada (launcher no sale)
        if (bottomSheet != null &&
                bottomSheet.getState() == BottomSheetBehavior.STATE_EXPANDED) {
            bottomSheet.setState(BottomSheetBehavior.STATE_COLLAPSED);
        }
    }

    // ── Reloj con hora Argentina ──────────────────────────────────────────────

    private void actualizarReloj() {
        Date ahora = new Date();

        SimpleDateFormat fmtHora  = new SimpleDateFormat("HH:mm", LOCALE_AR);
        SimpleDateFormat fmtFecha = new SimpleDateFormat("EEEE, d 'de' MMMM", LOCALE_AR);
        fmtHora.setTimeZone(TZ_AR);
        fmtFecha.setTimeZone(TZ_AR);

        tvHora.setText(fmtHora.format(ahora));
        // Primera letra en mayúscula
        String fecha = fmtFecha.format(ahora);
        tvFecha.setText(fecha.substring(0, 1).toUpperCase(LOCALE_AR) + fecha.substring(1));
    }

    // ── Bottom Sheet ──────────────────────────────────────────────────────────

    private void configurarBottomSheet() {
        View sheet = findViewById(R.id.bottomSheetApps);
        bottomSheet = BottomSheetBehavior.from(sheet);
        bottomSheet.setState(BottomSheetBehavior.STATE_COLLAPSED);
        bottomSheet.setHideable(false);
        bottomSheet.setDraggable(true);
    }

    // ── Grilla de apps instaladas ─────────────────────────────────────────────

    private void configurarGrillaApps() {
        Intent filtro = new Intent(Intent.ACTION_MAIN, null);
        filtro.addCategory(Intent.CATEGORY_LAUNCHER);

        PackageManager pm = getPackageManager();
        List<ResolveInfo> todas;

        // API 33+ usa la nueva firma con ResolveInfoFlags
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            todas = pm.queryIntentActivities(
                filtro, PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_ALL));
        } else {
            todas = pm.queryIntentActivities(filtro, PackageManager.MATCH_ALL);
        }

        // Excluir el propio launcher de la lista
        String miPaquete = getPackageName();
        List<ResolveInfo> apps = new ArrayList<>();
        for (ResolveInfo r : todas) {
            if (!r.activityInfo.packageName.equals(miPaquete)) apps.add(r);
        }

        // Orden alfabético por nombre
        apps.sort((a, b) ->
            a.loadLabel(pm).toString().compareToIgnoreCase(b.loadLabel(pm).toString()));

        // Stats de uso (si ya tenemos permiso)
        Map<String, Long> stats = UsageStatsHelper.tienePermiso(this)
                ? UsageStatsHelper.obtenerUsoHoy(this) : null;

        RecyclerView rv = findViewById(R.id.recyclerApps);
        rv.setLayoutManager(new GridLayoutManager(this, 4));
        appAdapter = new AppAdapter(this, apps, stats);
        rv.setAdapter(appAdapter);

        // Filtrado en tiempo real desde la barra de búsqueda
        EditText etBuscar = findViewById(R.id.etBuscarApp);
        etBuscar.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable s) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {
                appAdapter.filtrar(s.toString());
            }
        });
    }

    // ── Launcher predeterminado ───────────────────────────────────────────────

    private void verificarLauncherPredeterminado() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            RoleManager rm = (RoleManager) getSystemService(ROLE_SERVICE);
            if (rm.isRoleHeld(RoleManager.ROLE_HOME)) return;

            new AlertDialog.Builder(this)
                .setTitle("Establecer como pantalla de inicio")
                .setMessage("Para funcionar correctamente, esta app necesita ser "
                    + "la pantalla de inicio del sistema.\n\n"
                    + "En el siguiente paso, elegí \"Launcher Demo\" y tocá \"Siempre\".")
                .setPositiveButton("Configurar ahora", (d, w) ->
                    startActivityForResult(
                        rm.createRequestRoleIntent(RoleManager.ROLE_HOME),
                        REQUEST_ROLE_LAUNCHER))
                .setNegativeButton("Ahora no", null)
                .setCancelable(false)
                .show();
        }
    }

    // ── Permiso de uso de apps ────────────────────────────────────────────────

    private void verificarPermisoUsageStats() {
        if (UsageStatsHelper.tienePermiso(this)) return;

        new AlertDialog.Builder(this)
            .setTitle("Ver tiempo de uso de apps")
            .setMessage("Para mostrar cuánto tiempo usás cada app, necesitamos "
                + "acceso a los datos de uso.\n\n"
                + "Tocá \"Permitir\", buscá \"Launcher Demo\" y activá el interruptor.")
            .setPositiveButton("Permitir", (d, w) ->
                startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)))
            .setNegativeButton("Ahora no", null)
            .show();
    }
}
