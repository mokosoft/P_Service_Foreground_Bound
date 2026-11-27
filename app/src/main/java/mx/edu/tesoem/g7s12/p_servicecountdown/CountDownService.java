package mx.edu.tesoem.g7s12.p_servicecountdown;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Binder;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.SystemClock;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;

import java.util.Locale;

/**
 * Servicio en primer plano (foreground service) que lleva la cuenta regresiva.
 * - INICIADO: la Activity lo arranca con startForegroundService(); sigue aunque la app se cierre.
 * - VINCULADO: la Activity se conecta con bindService() para controlarlo y mostrar su avance.
 * Un Service NO crea un hilo propio: todo este código corre en el hilo principal de la app.
 */
public class CountDownService extends Service {

    // ------------------------------------------------------------------ Constantes y estado
    // Acciones: órdenes que llegan dentro de un Intent a onStartCommand()
    public static final String ACCION_INICIAR = "mx.edu.tesoem.countdown.INICIAR";
    public static final String ACCION_ALTERNAR = "mx.edu.tesoem.countdown.ALTERNAR";
    public static final String ACCION_REINICIAR = "mx.edu.tesoem.countdown.REINICIAR";
    // Clave del dato extra (segundos iniciales) que acompaña a ACCION_INICIAR
    public static final String EXTRA_SEGUNDOS = "segundos";

    // Canales de notificación (obligatorios desde Android 8) e id de cada notificación
    private static final String CANAL_CONTEO = "canal_conteo";
    private static final String CANAL_FIN = "canal_fin";
    private static final int ID_NOTIFICACION_CONTEO = 1; // no puede ser 0 en startForeground()
    private static final int ID_NOTIFICACION_FIN = 2;
    private static final long UN_SEGUNDO_MS = 1000L;

    /** Estados posibles del cronómetro (máquina de estados). */
    public enum Estado { DETENIDO, CORRIENDO, PAUSADO }

    /** Contrato que implementa la Activity para enterarse de los cambios
     *  sin que el servicio dependa de ella. */
    public interface Oyente {
        // Se llama en cada tic, al pausar, reanudar o reiniciar
        void alCambiar(Estado estado, long restanteMs, long totalMs);

        // Se llama una sola vez, cuando el conteo llega a cero
        void alTerminar();
    }

    // Se entrega a la Activity en onBind()
    private final IBinder binder = new LocalBinder();
    // Programa tareas (el tic de cada segundo) en el hilo principal
    private final Handler handler = new Handler(Looper.getMainLooper());
    // Servicio del sistema que publica las notificaciones
    private NotificationManager notificaciones;
    // Activity conectada (o null si no hay ninguna)
    private Oyente oyente;

    private Estado estado = Estado.DETENIDO;
    private long totalMs;    // duración total programada
    private long restanteMs; // tiempo que falta
    private long finEnMs;    // instante (reloj monotónico) en que el conteo llega a cero

    // ------------------------------------------------------------------ Ciclo de vida del servicio
    /** Se ejecuta una sola vez, al crearse el servicio
     *  (por startForegroundService() o por bindService()). */
    @Override
    public void onCreate() {
        super.onCreate();
        notificaciones = getSystemService(NotificationManager.class);
        crearCanales();
    }

    /** Recibe cada Intent enviado con startForegroundService() o desde los botones
     *  de la notificación. */
    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String accion = intent != null ? intent.getAction() : null;
        if (ACCION_INICIAR.equals(accion)) iniciar(intent.getLongExtra(EXTRA_SEGUNDOS, 0));
        else if (ACCION_ALTERNAR.equals(accion)) alternar();
        else if (ACCION_REINICIAR.equals(accion)) reiniciar();
        // START_NOT_STICKY: si el sistema destruye el proceso, NO recrea el servicio
        return START_NOT_STICKY;
    }

    /** Se ejecuta cuando la Activity llama a bindService(): devuelve la "puerta"
     *  (IBinder) para hablar con el servicio. */
    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return binder;
    }

    /** Última llamada que recibe el servicio: se cancela el tic pendiente
     *  para no dejar trabajo huérfano. */
    @Override
    public void onDestroy() {
        handler.removeCallbacks(tic);
        super.onDestroy();
    }

    // ------------------------------------------------------------------ Comandos del cronómetro
    /** Arranca un conteo nuevo y pasa el servicio a primer plano (muestra la notificación). */
    public void iniciar(long segundos) {
        if (segundos <= 0) { // defensa extra: solo valores positivos
            stopSelf();
            return;
        }
        totalMs = segundos * UN_SEGUNDO_MS;
        restanteMs = totalMs;
        entrarEnPrimerPlano();
        reanudar();
    }

    /** Detiene el avance y guarda cuánto tiempo faltaba. */
    public void pausar() {
        if (estado != Estado.CORRIENDO) return;
        handler.removeCallbacks(tic); // cancela el próximo tic programado
        restanteMs = Math.max(0, finEnMs - SystemClock.elapsedRealtime());
        estado = Estado.PAUSADO;
        publicar();
    }

    /** Continúa: calcula un nuevo instante final a partir del tiempo restante. */
    public void reanudar() {
        if (restanteMs <= 0) return;
        finEnMs = SystemClock.elapsedRealtime() + restanteMs;
        estado = Estado.CORRIENDO;
        handler.removeCallbacks(tic); // evita dos bucles a la vez
        handler.post(tic);            // primer tic inmediato
    }

    /** Botón «Pausar/Reanudar» de la notificación: cambia entre ambos estados. */
    public void alternar() {
        if (estado == Estado.CORRIENDO) pausar();
        else if (estado == Estado.PAUSADO) reanudar();
    }

    /** Contador a 0, quita la notificación y deja de estar iniciado. */
    public void reiniciar() {
        handler.removeCallbacks(tic);
        estado = Estado.DETENIDO;
        totalMs = 0;
        restanteMs = 0;
        stopForeground(STOP_FOREGROUND_REMOVE); // sale de primer plano y borra su notificación
        publicar();
        // Si la Activity sigue vinculada, el servicio vive hasta que ella se desvincule
        stopSelf();
    }

    public Estado getEstado() {
        return estado;
    }

    // ------------------------------------------------------------------ Bucle de conteo
    /** Se repite en el hilo principal; el restante se mide contra el reloj monotónico. */
    private final Runnable tic = new Runnable() {
        @Override
        public void run() {
            // elapsedRealtime() no cambia si el usuario ajusta la hora del teléfono;
            // así los retrasos del Handler no se acumulan
            restanteMs = Math.max(0, finEnMs - SystemClock.elapsedRealtime());
            if (restanteMs == 0) {
                terminar();
                return;
            }
            publicar();
            // Programa el siguiente tic justo para el próximo cambio de segundo
            long hastaSiguiente = restanteMs % UN_SEGUNDO_MS;
            handler.postDelayed(this, hastaSiguiente == 0 ? UN_SEGUNDO_MS : hastaSiguiente);
        }
    };

    /** Fin del conteo: notificación de aviso, Snackbar (vía Activity) o Toast,
     *  y fin del servicio. */
    private void terminar() {
        handler.removeCallbacks(tic);
        estado = Estado.DETENIDO;
        restanteMs = 0;
        stopForeground(STOP_FOREGROUND_REMOVE);
        notificaciones.notify(ID_NOTIFICACION_FIN, construirNotificacionFin());
        publicar();
        if (oyente != null) {
            oyente.alTerminar(); // Activity visible: muestra un Snackbar
        } else {
            // App en segundo plano: no hay Activity conectada, se usa un Toast
            Toast.makeText(this, R.string.conteo_terminado, Toast.LENGTH_LONG).show();
        }
        stopSelf();
    }

    /** Avisa a la Activity (si está conectada) y actualiza la notificación en curso. */
    private void publicar() {
        if (oyente != null) oyente.alCambiar(estado, restanteMs, totalMs);
        if (estado != Estado.DETENIDO) {
            // Mismo id: se reemplaza la notificación existente en lugar de crear otra
            notificaciones.notify(ID_NOTIFICACION_CONTEO, construirNotificacionConteo());
        }
    }

    /** MM:SS, o HH:MM:SS desde una hora; 4.2 s restantes se muestran como 00:05. */
    public static String formatear(long ms) {
        long s = (ms + UN_SEGUNDO_MS - 1) / UN_SEGUNDO_MS; // redondeo hacia arriba
        long h = s / 3600;
        long m = (s % 3600) / 60;
        return h > 0
                ? String.format(Locale.getDefault(), "%02d:%02d:%02d", h, m, s % 60)
                : String.format(Locale.getDefault(), "%02d:%02d", m, s % 60);
    }

    // ------------------------------------------------------------------ Notificaciones
    /** Crea los dos canales; volver a crear un canal existente no hace nada. */
    private void crearCanales() {
        // IMPORTANCE_LOW: sin sonido, adecuado para un aviso que se actualiza cada segundo
        NotificationChannel conteo = new NotificationChannel(CANAL_CONTEO,
                getString(R.string.canal_conteo_nombre), NotificationManager.IMPORTANCE_LOW);
        conteo.setDescription(getString(R.string.canal_conteo_descripcion));
        // IMPORTANCE_HIGH: sonido y notificación emergente (heads-up) para el fin del conteo
        NotificationChannel fin = new NotificationChannel(CANAL_FIN,
                getString(R.string.canal_fin_nombre), NotificationManager.IMPORTANCE_HIGH);
        fin.setDescription(getString(R.string.canal_fin_descripcion));
        notificaciones.createNotificationChannel(conteo);
        notificaciones.createNotificationChannel(fin);
    }

    /** Android 14 (API 34) o superior exige pasar el tipo declarado en el manifiesto. */
    private void entrarEnPrimerPlano() {
        Notification notificacion = construirNotificacionConteo();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(ID_NOTIFICACION_CONTEO, notificacion,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(ID_NOTIFICACION_CONTEO, notificacion);
        }
    }

    /** Notificación en curso: tiempo restante, barra de progreso y botones
     *  Pausar/Reanudar y Reiniciar. */
    private Notification construirNotificacionConteo() {
        boolean corriendo = estado == Estado.CORRIENDO;
        int titulo = corriendo ? R.string.notif_corriendo : R.string.notif_pausado;
        return new NotificationCompat.Builder(this, CANAL_CONTEO)
                .setSmallIcon(R.drawable.ic_timer)
                .setContentTitle(getString(titulo))
                .setContentText(getString(R.string.notif_restante, formatear(restanteMs)))
                .setContentIntent(abrirActivity()) // al tocarla abre la app
                .setOngoing(true)                  // notificación en curso
                .setOnlyAlertOnce(true)            // no vuelve a sonar/vibrar al actualizarse
                .setSilent(true)
                .setCategory(NotificationCompat.CATEGORY_PROGRESS)
                .setProgress((int) totalMs, (int) restanteMs, false)
                .addAction(corriendo ? R.drawable.ic_pause : R.drawable.ic_play_arrow,
                        getString(corriendo ? R.string.btn_pausar : R.string.btn_reanudar),
                        accionServicio(ACCION_ALTERNAR, 1))
                .addAction(R.drawable.ic_replay, getString(R.string.btn_reiniciar),
                        accionServicio(ACCION_REINICIAR, 2))
                .build();
    }

    /** Notificación de fin: canal de importancia alta y se borra sola al tocarla. */
    private Notification construirNotificacionFin() {
        return new NotificationCompat.Builder(this, CANAL_FIN)
                .setSmallIcon(R.drawable.ic_timer)
                .setContentTitle(getString(R.string.conteo_terminado))
                .setContentText(getString(R.string.notif_fin_texto))
                .setContentIntent(abrirActivity())
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setAutoCancel(true)
                .build();
    }

    /** Tocar la notificación abre (o trae al frente) la Activity. */
    private PendingIntent abrirActivity() {
        Intent intent = new Intent(this, MainActivity.class)
                .setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        // Desde Android 12 todo PendingIntent declara su mutabilidad
        return PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE);
    }

    /** Botones de la notificación: envían una acción a onStartCommand() de este servicio. */
    private PendingIntent accionServicio(String accion, int codigo) {
        Intent intent = new Intent(this, CountDownService.class).setAction(accion);
        // Android trata como el mismo PendingIntent a los de igual requestCode e Intent
        // equivalente; aquí la acción ya los distingue y el código por botón lo refuerza
        return PendingIntent.getService(this, codigo, intent, PendingIntent.FLAG_IMMUTABLE);
    }

    // ------------------------------------------------------------------ Comunicación con la Activity
    /** Binder local: la Activity (mismo proceso) obtiene la instancia del servicio. */
    public class LocalBinder extends Binder {
        public CountDownService getServicio() {
            return CountDownService.this;
        }
    }

    /** Registra (o quita, con null) a la Activity y le envía el estado actual. */
    public void setOyente(@Nullable Oyente nuevo) {
        oyente = nuevo;
        // Al conectarse (p. ej. tras rotar la pantalla) la Activity recibe de inmediato
        // el estado real del conteo
        if (oyente != null) oyente.alCambiar(estado, restanteMs, totalMs);
    }
}
