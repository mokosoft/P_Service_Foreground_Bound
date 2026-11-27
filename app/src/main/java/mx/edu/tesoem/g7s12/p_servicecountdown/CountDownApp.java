package mx.edu.tesoem.g7s12.p_servicecountdown;

import android.app.Application;

import com.google.android.material.color.DynamicColors;

/**
 * Clase Application: se crea una sola vez, antes que cualquier Activity o Service.
 * Se registra en el manifiesto con android:name=".CountDownApp".
 */
public class CountDownApp extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        // Material You: aplica a cada Activity la paleta generada desde el fondo de pantalla
        // (Android 12+ en dispositivos compatibles); si no está disponible, no hace nada
        DynamicColors.applyToActivitiesIfAvailable(this);
    }
}
