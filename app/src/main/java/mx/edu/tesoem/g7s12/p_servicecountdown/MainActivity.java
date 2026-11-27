package mx.edu.tesoem.g7s12.p_servicecountdown;

import android.Manifest;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.os.IBinder;
import android.text.Editable;
import android.text.TextWatcher;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.progressindicator.CircularProgressIndicator;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

/**
 * Pantalla del cronómetro. La Activity NO cuenta el tiempo: lee el valor inicial, da órdenes
 * al Service y muestra lo que este publica. Implementa CountDownService.Oyente para
 * recibir avisos. AppCompatActivity usa el inflador Material del tema: cada <Button>
 * del XML se crea como MaterialButton.
 */
public class MainActivity extends AppCompatActivity implements CountDownService.Oyente {

    // Vistas del layout (se buscan una sola vez con findViewById)
    private TextInputLayout tilSegundos;
    private TextInputEditText etSegundos;
    private CircularProgressIndicator progresoConteo;
    private TextView tvTiempo;
    private TextView tvEstado;
    private MaterialButton btnIniciarPausar;
    private MaterialButton btnReiniciar;

    private CountDownService servicio;   // instancia obtenida del LocalBinder
    private boolean vinculado;           // true entre onServiceConnected() y unbindService()
    private long segundosPendientes;     // valor a iniciar después de responder el permiso
    private ActivityResultLauncher<String> pedirPermisoNotificaciones;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // Edge-to-edge: la app se dibuja detrás de las barras del sistema
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_main);
        // Relleno igual al tamaño de las barras para que el contenido no quede debajo de ellas
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });
        // Un método por sección del layout
        configurarValorInicial();
        configurarBotones(); // antes que el cronómetro: mostrar() cambia texto e icono del botón
        configurarCronometro();
        configurarPermisoNotificaciones();
    }

    // ------------------------------------------------------------------ Valor inicial (TextNumber)
    private void configurarValorInicial() {
        // Contenedor del campo: etiqueta, ayuda, contador y mensaje de error
        tilSegundos = findViewById(R.id.tilSegundos);
        etSegundos = findViewById(R.id.etSegundos);   // campo numérico donde se escribe
        etSegundos.addTextChangedListener(new TextWatcher() { // al escribir se borra el error
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {
                tilSegundos.setError(null);
            }
            @Override public void afterTextChanged(Editable s) { }
        });
    }

    /** Segundos escritos (> 0) o -1 si el valor no es válido, mostrando el error. */
    private long leerSegundos() {
        String texto = etSegundos.getText() == null ? "" : etSegundos.getText().toString().trim();
        // Regla 1: el campo no puede estar vacío
        if (texto.isEmpty()) {
            tilSegundos.setError(getString(R.string.error_vacio));
            return -1;
        }
        // Regla 2: solo dígitos (\d+): sin signo ni punto decimal
        if (!texto.matches("\\d+")) {
            tilSegundos.setError(getString(R.string.error_numero));
            return -1;
        }
        // Regla 3: positivo, es decir, mayor que 0 (maxLength=5 garantiza que cabe en long)
        long segundos = Long.parseLong(texto);
        if (segundos <= 0) {
            tilSegundos.setError(getString(R.string.error_positivo));
            return -1;
        }
        return segundos;
    }

    // ------------------------------------------------------------------ Cronómetro en pantalla
    private void configurarCronometro() {
        progresoConteo = findViewById(R.id.progresoConteo);
        tvTiempo = findViewById(R.id.tvTiempo);
        tvEstado = findViewById(R.id.tvEstado);
        progresoConteo.setMax(1000); // escala fina: el anillo avanza suave
        mostrar(CountDownService.Estado.DETENIDO, 0, 0);
    }

    /** Refleja en la interfaz el estado que publica el servicio (único método que pinta). */
    private void mostrar(CountDownService.Estado estado, long restanteMs, long totalMs) {
        tvTiempo.setText(CountDownService.formatear(restanteMs));
        // Proporción del tiempo restante: el anillo se vacía conforme avanza el conteo
        int avance = totalMs > 0 ? (int) (restanteMs * 1000 / totalMs) : 0;
        progresoConteo.setProgressCompat(avance, true); // true: animado
        boolean corriendo = estado == CountDownService.Estado.CORRIENDO;
        boolean pausado = estado == CountDownService.Estado.PAUSADO;
        tvEstado.setText(corriendo ? R.string.estado_corriendo
                : pausado ? R.string.estado_pausado : R.string.estado_detenido);
        // Un solo botón cambia de función: Iniciar → Pausar → Reanudar
        btnIniciarPausar.setText(corriendo ? R.string.btn_pausar
                : pausado ? R.string.btn_reanudar : R.string.btn_iniciar);
        btnIniciarPausar.setIconResource(
                corriendo ? R.drawable.ic_pause : R.drawable.ic_play_arrow);
        // El valor inicial solo se puede editar con el cronómetro detenido
        tilSegundos.setEnabled(estado == CountDownService.Estado.DETENIDO);
    }

    // ------------------------------------------------------------------ Botones de control
    private void configurarBotones() {
        btnIniciarPausar = findViewById(R.id.btnIniciarPausar);
        btnReiniciar = findViewById(R.id.btnReiniciar);

        // Iniciar/Pausar: la acción depende del estado que tiene el servicio
        btnIniciarPausar.setOnClickListener(v -> {
            if (!vinculado) return; // aún no llega onServiceConnected()
            switch (servicio.getEstado()) {
                case CORRIENDO:
                    servicio.pausar();
                    break;
                case PAUSADO:
                    servicio.reanudar();
                    break;
                default: // DETENIDO: validar el TextNumber y arrancar
                    long segundos = leerSegundos();
                    if (segundos > 0) solicitarPermisoEIniciar(segundos);
            }
        });

        // Reiniciar: contador a 0 y TextNumber vacío
        btnReiniciar.setOnClickListener(v -> {
            if (vinculado) servicio.reiniciar();
            etSegundos.setText("");
            tilSegundos.setError(null);
            mostrar(CountDownService.Estado.DETENIDO, 0, 0);
        });
    }

    /** El servicio queda INICIADO y sigue aunque la Activity se cierre. */
    private void iniciarConteo(long segundos) {
        Intent intent = new Intent(this, CountDownService.class) // Intent explícito
                .setAction(CountDownService.ACCION_INICIAR)
                .putExtra(CountDownService.EXTRA_SEGUNDOS, segundos);
        // El servicio debe llamar a startForeground() poco después de iniciarse
        ContextCompat.startForegroundService(this, intent);
    }

    // ------------------------------------------------------------------ Permiso de notificaciones
    /** Android 13 (API 33) o superior pide POST_NOTIFICATIONS en tiempo de ejecución. */
    private void configurarPermisoNotificaciones() {
        // Se registra en onCreate(); el resultado llega a esta lambda
        pedirPermisoNotificaciones = registerForActivityResult(
                new ActivityResultContracts.RequestPermission(), concedido -> {
                    if (!concedido) {
                        Snackbar.make(findViewById(R.id.main), R.string.permiso_denegado,
                                Snackbar.LENGTH_LONG).show();
                    }
                    iniciarConteo(segundosPendientes); // el servicio funciona con o sin permiso
                });
    }

    private void solicitarPermisoEIniciar(long segundos) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            segundosPendientes = segundos; // se guarda mientras se responde el diálogo
            pedirPermisoNotificaciones.launch(Manifest.permission.POST_NOTIFICATIONS);
        } else {
            iniciarConteo(segundos);           // API < 33 o permiso ya concedido
        }
    }

    // ------------------------------------------------------------------ Conexión con el servicio
    private final ServiceConnection conexion = new ServiceConnection() {
        /** El sistema entrega el IBinder que devolvió onBind() del servicio. */
        @Override
        public void onServiceConnected(ComponentName nombre, IBinder binder) {
            servicio = ((CountDownService.LocalBinder) binder).getServicio();
            vinculado = true;
            servicio.setOyente(MainActivity.this); // recibe de inmediato el estado actual
        }

        @Override
        public void onServiceDisconnected(ComponentName nombre) { // solo si el proceso muere
            vinculado = false;
            servicio = null;
        }
    };

    /** Pantalla visible: se vincula; BIND_AUTO_CREATE crea el servicio si no existe. */
    @Override
    protected void onStart() {
        super.onStart();
        bindService(new Intent(this, CountDownService.class), conexion, Context.BIND_AUTO_CREATE);
    }

    /** Pantalla oculta: deja de escuchar y se desvincula
     *  (el conteo sigue si el servicio está iniciado). */
    @Override
    protected void onStop() {
        if (vinculado) {
            servicio.setOyente(null);
            unbindService(conexion);
            vinculado = false;
        }
        super.onStop();
    }

    // ------------------------------------------------------------------ Avisos del servicio (Oyente)
    /** Cada cambio del servicio (tic, pausa, reinicio) se pinta en pantalla. */
    @Override
    public void alCambiar(CountDownService.Estado estado, long restanteMs, long totalMs) {
        mostrar(estado, restanteMs, totalMs);
    }

    /** Fin del conteo con la app visible: Snackbar anclado sobre los botones. */
    @Override
    public void alTerminar() {
        Snackbar.make(findViewById(R.id.main), R.string.conteo_terminado, Snackbar.LENGTH_LONG)
                .setAnchorView(btnIniciarPausar)
                .show();
    }
}
