package uy.lumentv.app;

import android.app.Activity;
import android.graphics.Color;
import android.content.Intent;
import android.net.Uri;
import android.webkit.WebResourceRequest;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.webkit.ConsoleMessage;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.webkit.ValueCallback;
import android.widget.Toast;
import android.app.AlertDialog;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Build;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {

    private WebView web;
    private long ultimoAtras = 0;
    private ValueCallback<Uri[]> cargaArchivoCallback;
    private static final int FILE_CHOOSER_REQUEST = 7412;
    private static final String VERSION_URL = "https://raw.githubusercontent.com/manu2030suarez-hub/Lumen-TV/main/version.json";
    private final ExecutorService comprobadorVersion = Executors.newSingleThreadExecutor();
    private boolean avisoActualizacionMostrado = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        web = new WebView(this);
        web.setBackgroundColor(Color.parseColor("#08111c"));
        setContentView(web);

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setAllowFileAccess(true);
        // La página se carga desde assets (file://) y necesita leer la lista M3U y
        // los streams de otros dominios sin restricciones CORS.
        s.setAllowUniversalAccessFromFileURLs(true);
        s.setAllowFileAccessFromFileURLs(true);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);
        s.setCacheMode(WebSettings.LOAD_DEFAULT);

        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                return abrirEnlaceExterno(url);
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return abrirEnlaceExterno(request.getUrl().toString());
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onConsoleMessage(ConsoleMessage m) {
                return true;
            }

            @Override
            public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> filePathCallback,
                                              FileChooserParams fileChooserParams) {
                if (cargaArchivoCallback != null) {
                    cargaArchivoCallback.onReceiveValue(null);
                }
                cargaArchivoCallback = filePathCallback;
                Intent intent;
                try {
                    intent = fileChooserParams.createIntent();
                } catch (Exception e) {
                    intent = new Intent(Intent.ACTION_GET_CONTENT);
                    intent.addCategory(Intent.CATEGORY_OPENABLE);
                    intent.setType("image/*");
                }
                try {
                    startActivityForResult(intent, FILE_CHOOSER_REQUEST);
                    return true;
                } catch (Exception e) {
                    cargaArchivoCallback.onReceiveValue(null);
                    cargaArchivoCallback = null;
                    Toast.makeText(MainActivity.this, "No se pudo abrir la galería", Toast.LENGTH_LONG).show();
                    return false;
                }
            }
        });

        web.setFocusable(true);
        web.setFocusableInTouchMode(true);
        web.requestFocus();
        web.loadUrl("file:///android_asset/index.html");
        comprobarActualizacion();
    }


    /**
     * Consulta version.json en GitHub. La comprobación se hace fuera del hilo
     * principal y solo avisa cuando la versión publicada es superior a la instalada.
     */
    private void comprobarActualizacion() {
        comprobadorVersion.execute(() -> {
            HttpURLConnection conexion = null;
            try {
                URL url = new URL(VERSION_URL + "?t=" + System.currentTimeMillis());
                conexion = (HttpURLConnection) url.openConnection();
                conexion.setRequestMethod("GET");
                conexion.setConnectTimeout(7000);
                conexion.setReadTimeout(7000);
                conexion.setRequestProperty("Cache-Control", "no-cache");
                conexion.setRequestProperty("Accept", "application/json");
                if (conexion.getResponseCode() != HttpURLConnection.HTTP_OK) return;
                StringBuilder json = new StringBuilder();
                try (BufferedReader lector = new BufferedReader(
                        new InputStreamReader(conexion.getInputStream(), "UTF-8"))) {
                    String linea;
                    while ((linea = lector.readLine()) != null) json.append(linea);
                }
                JSONObject datos = new JSONObject(json.toString());
                int versionRemota = datos.optInt("versionCode", 0);
                String nombreRemoto = datos.optString("versionName", "");
                String enlace = datos.optString("downloadUrl", "");
                long versionInstalada;
                if (Build.VERSION.SDK_INT >= 28) {
                    PackageInfo info = getPackageManager().getPackageInfo(getPackageName(), 0);
                    versionInstalada = info.getLongVersionCode();
                } else {
                    PackageInfo info = getPackageManager().getPackageInfo(getPackageName(), 0);
                    versionInstalada = info.versionCode;
                }
                if (versionRemota > versionInstalada && !enlace.isEmpty()) {
                    runOnUiThread(() -> mostrarAvisoActualizacion(nombreRemoto, enlace));
                }
            } catch (Exception ignored) {
                // Sin conexión o sin versión publicada: la aplicación sigue funcionando.
            } finally {
                if (conexion != null) conexion.disconnect();
            }
        });
    }

    private void mostrarAvisoActualizacion(String version, String enlace) {
        if (isFinishing() || avisoActualizacionMostrado) return;
        avisoActualizacionMostrado = true;
        new AlertDialog.Builder(this)
                .setTitle("Nueva versión de Lumen TV")
                .setMessage("Ya está disponible Lumen TV " + version
                        + ". Actualizá la aplicación para disfrutar de las últimas mejoras.")
                .setPositiveButton("Descargar actualización", (dialog, which) -> {
                    try {
                        Intent abrir = new Intent(Intent.ACTION_VIEW, Uri.parse(enlace));
                        startActivity(abrir);
                    } catch (Exception e) {
                        Toast.makeText(this, "No se pudo abrir el enlace de actualización", Toast.LENGTH_LONG).show();
                    }
                })
                .setNegativeButton("Más tarde", (dialog, which) -> dialog.dismiss())
                .setCancelable(true)
                .show();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode == FILE_CHOOSER_REQUEST) {
            if (cargaArchivoCallback != null) {
                Uri[] results = WebChromeClient.FileChooserParams.parseResult(resultCode, data);
                cargaArchivoCallback.onReceiveValue(results);
                cargaArchivoCallback = null;
            }
            return;
        }
        super.onActivityResult(requestCode, resultCode, data);
    }

    private boolean abrirEnlaceExterno(String url) {
        if (url.startsWith("file:///android_asset/")) return false;
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Exception e) {
            Toast.makeText(this, "No se pudo abrir el enlace de actualización", Toast.LENGTH_LONG).show();
        }
        return true;
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) {
            getWindow().getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                            | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
        }
    }

    /**
     * El botón Atrás del control remoto no llega a la página como tecla,
     * así que le mandamos un Escape si hay algo para cerrar (reproductor o
     * una sección que no sea Inicio). Si no, pide pulsar dos veces para salir.
     */
    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_BACK) {
            web.evaluateJavascript(
                    "(function(){try{return document.getElementById('player').style.display==='flex'"
                            + "||seccion!=='inicio'||!!document.getElementById('digitos')&&!document.getElementById('digitos').hidden}"
                            + "catch(e){return false}})()",
                    value -> {
                        if ("true".equals(value)) {
                            web.evaluateJavascript(
                                    "window.dispatchEvent(new KeyboardEvent('keydown',{key:'Escape',keyCode:27,bubbles:true,cancelable:true}))",
                                    null);
                        } else {
                            long ahora = System.currentTimeMillis();
                            if (ahora - ultimoAtras < 2000) {
                                finish();
                            } else {
                                ultimoAtras = ahora;
                                Toast.makeText(this, "Presioná Atrás otra vez para salir", Toast.LENGTH_SHORT).show();
                            }
                        }
                    });
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override
    protected void onPause() {
        super.onPause();
        web.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        web.onResume();
    }

    @Override
    protected void onDestroy() {
        if (cargaArchivoCallback != null) { cargaArchivoCallback.onReceiveValue(null); cargaArchivoCallback = null; }
        comprobadorVersion.shutdownNow();
        if (web != null) {
            web.destroy();
        }
        super.onDestroy();
    }
}
