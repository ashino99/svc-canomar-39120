package pe.canomar.svc.comun.log;

import org.slf4j.Marker;
import org.slf4j.MarkerFactory;

/**
 * Monitoreo (RNF de registro): convenciones comunes del logging del sistema.
 * <ul>
 *   <li>Cada mensaje empieza con el RF y la operación interna en forma verbo + sustantivo, por ejemplo
 *       {@code "RF17 registrarVenta: ..."}, según el catálogo de docs/MONITOREO.md.</li>
 *   <li>Niveles: INFO (operación correcta), WARNING (regla de negocio rechazada o situación anómala),
 *       ERROR (falla de una operación) y CRITICAL (el sistema no puede atender: base de datos caída, respaldo fallido).</li>
 *   <li>SLF4J no tiene nivel CRITICAL: se registra como ERROR con el marcador {@link #CRITICAL}
 *       y {@link NivelConverter} lo muestra como CRITICAL en el archivo de log.</li>
 *   <li>El usuario y el origen de la petición se agregan solos desde el MDC ({@link #MDC_USUARIO}, {@link #MDC_ORIGEN}).</li>
 * </ul>
 */
public final class Registro {

    /** Marcador para eventos críticos (se muestran con nivel CRITICAL). */
    public static final Marker CRITICAL = MarkerFactory.getMarker("CRITICAL");

    /** Clave del MDC con el identificador del usuario: {@code id:usuario}, {@code anonimo} o {@code sistema}. */
    public static final String MDC_USUARIO = "usuario";

    /** Clave del MDC con el origen de la petición: método y ruta, por ejemplo {@code POST /vender}. */
    public static final String MDC_ORIGEN = "origen";

    private Registro() {
    }

    /**
     * Limpia un texto escrito por el usuario antes de ponerlo en el log: quita saltos de línea y tabulaciones
     * (evita que alguien falsifique líneas del log, "log injection") y lo corta a 40 caracteres.
     */
    public static String limpiar(String texto) {
        if (texto == null) {
            return "-";
        }
        String t = texto.replace('\n', '_').replace('\r', '_').replace('\t', '_').trim();
        return t.length() > 40 ? t.substring(0, 40) + "…" : t;
    }

    /**
     * Prepara para el log un dato que viene del usuario o de la base de datos (nombres, motivos, mensajes, fechas):
     * cambia los saltos de línea por espacios para que no se puedan inventar líneas falsas (CodeQL java/log-injection).
     */
    public static String texto(Object valor) {
        if (valor == null) {
            return "-";
        }
        return String.valueOf(valor).replace('\n', ' ').replace('\r', ' ');
    }

    /** Identificador de usuario para el log: id y nombre de usuario, nunca la contraseña. */
    public static String usuario(int id, String login) {
        return texto(id + ":" + login);
    }
}
