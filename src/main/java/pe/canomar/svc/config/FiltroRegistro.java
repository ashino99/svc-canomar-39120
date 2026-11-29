package pe.canomar.svc.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import pe.canomar.svc.comun.log.Registro;
import pe.canomar.svc.seguridad.UsuarioSesion;

import java.io.IOException;

/**
 * Monitoreo: pone en el contexto del log (MDC) quién hace la petición y desde qué pantalla,
 * para que cada línea del log tenga el identificador del usuario y el origen sin repetirlo en cada mensaje.
 * También avisa las peticiones lentas (WARNING) y las que terminan con error del servidor (ERROR).
 * Se ejecuta después de Spring Security, cuando el usuario ya está autenticado.
 */
@Component
public class FiltroRegistro extends OncePerRequestFilter {

    /** Una pantalla que tarda más que esto se considera lenta. */
    static final long MILISEGUNDOS_LENTO = 3000;

    private static final Logger log = LoggerFactory.getLogger(FiltroRegistro.class);

    @Override
    protected boolean shouldNotFilter(HttpServletRequest req) {
        String ruta = req.getRequestURI().substring(req.getContextPath().length());
        return ruta.startsWith("/css/") || ruta.startsWith("/js/") || ruta.startsWith("/img/")
                || ruta.equals("/sw.js") || ruta.equals("/manifest.webmanifest") || ruta.equals("/favicon.ico");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain cadena)
            throws ServletException, IOException {
        MDC.put(Registro.MDC_USUARIO, usuarioActual());
        MDC.put(Registro.MDC_ORIGEN, req.getMethod() + " " + req.getRequestURI());
        long inicio = System.currentTimeMillis();
        try {
            cadena.doFilter(req, res);
        } catch (IOException | ServletException | RuntimeException e) {
            if (esBaseDeDatosCaida(e)) {
                log.error(Registro.CRITICAL, "accederBaseDatos: la base de datos no responde, el sistema no puede atender", e);
            } else {
                log.error("atenderPeticion: error no controlado", e);
            }
            throw e;
        } finally {
            long ms = System.currentTimeMillis() - inicio;
            if (res.getStatus() >= 500) {
                log.error("atenderPeticion: respondió {} en {} ms", res.getStatus(), ms);
            } else if (ms > MILISEGUNDOS_LENTO) {
                log.warn("atenderPeticion: respuesta lenta, {} ms", ms);
            }
            MDC.remove(Registro.MDC_USUARIO);
            MDC.remove(Registro.MDC_ORIGEN);
        }
    }

    /** true si la falla viene de no poder conectarse con MySQL (servidor caído, sin conexiones libres). */
    static boolean esBaseDeDatosCaida(Throwable e) {
        for (Throwable t = e; t != null; t = t.getCause()) {
            if (t instanceof DataAccessResourceFailureException || t instanceof java.sql.SQLTransientConnectionException
                    || t instanceof java.net.ConnectException) {
                return true;
            }
        }
        return false;
    }

    private static String usuarioActual() {
        Authentication a = SecurityContextHolder.getContext().getAuthentication();
        if (a != null && a.getPrincipal() instanceof UsuarioSesion u) {
            return Registro.usuario(u.getId(), u.getUsername());
        }
        return "anonimo";
    }
}
