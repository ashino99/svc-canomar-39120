package pe.canomar.svc.seguridad;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;
import pe.canomar.svc.comun.Fechas;
import pe.canomar.svc.comun.log.Registro;
import pe.canomar.svc.dao.AuditoriaDao;
import pe.canomar.svc.dao.UsuarioDao;

import java.io.IOException;

/**
 * RF02 / RNF18: cuenta los intentos fallidos y bloquea el acceso 5 minutos al quinto intento.
 * Al ingresar correctamente reinicia el contador y registra el acceso en la bitácora.
 */
@Component
public class ManejadorAcceso implements AuthenticationSuccessHandler, AuthenticationFailureHandler {

    public static final int MAX_INTENTOS = 5;
    public static final int MINUTOS_BLOQUEO = 5;
    private static final Logger log = LoggerFactory.getLogger(ManejadorAcceso.class);

    private final UsuarioDao usuarioDao;
    private final AuditoriaDao auditoriaDao;

    public ManejadorAcceso(UsuarioDao usuarioDao, AuditoriaDao auditoriaDao) {
        this.usuarioDao = usuarioDao;
        this.auditoriaDao = auditoriaDao;
    }

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response, Authentication auth) throws IOException {
        UsuarioSesion u = (UsuarioSesion) auth.getPrincipal();
        usuarioDao.actualizarIntentos(u.getId(), 0, null);
        auditoriaDao.registrar(u.getId(), "INICIAR_SESION", "Ingreso de " + u.getUsername());
        try (MDC.MDCCloseable a = MDC.putCloseable(Registro.MDC_USUARIO, Registro.usuario(u.getId(), u.getUsername()));
             MDC.MDCCloseable b = MDC.putCloseable(Registro.MDC_ORIGEN, "POST /login")) {
            log.info("RF02 iniciarSesion: ingreso correcto de {} con rol {}", Registro.usuario(u.getId(), u.getUsername()), Registro.texto(u.getRol()));
        }
        response.sendRedirect(request.getContextPath() + "/inicio");
    }

    @Override
    public void onAuthenticationFailure(HttpServletRequest request, HttpServletResponse response, AuthenticationException ex) throws IOException {
        String usuario = request.getParameter("username");
        String quien = Registro.limpiar(usuario);
        MDC.put(Registro.MDC_USUARIO, "anonimo");
        MDC.put(Registro.MDC_ORIGEN, "POST /login");
        try {
            registrarFallo(ex, usuario, quien);
        } finally {
            MDC.remove(Registro.MDC_USUARIO);
            MDC.remove(Registro.MDC_ORIGEN);
        }
        response.sendRedirect(request.getContextPath() + "/login?error=" + codigoError(ex));
    }

    private static String codigoError(AuthenticationException ex) {
        if (ex instanceof LockedException) {
            return "bloqueado";
        }
        return ex instanceof DisabledException ? "inactivo" : "credenciales";
    }

    private void registrarFallo(AuthenticationException ex, String usuario, String quien) {
        if (ex instanceof LockedException) {
            log.warn("RF02 validarBloqueo: {} intentó ingresar con la cuenta bloqueada", quien);
        } else if (ex instanceof DisabledException) {
            log.warn("RF02 validarEstadoUsuario: {} intentó ingresar con la cuenta desactivada", quien);
        } else if (usuario != null) {
            var encontrado = usuarioDao.buscarPorUsuario(usuario.trim());
            if (encontrado.isEmpty()) {
                log.warn("RF02 iniciarSesion: intento con un usuario que no existe ({})", quien);
            }
            encontrado.ifPresent(u -> {
                int intentos = u.intentosFallidos() + 1;
                if (intentos >= MAX_INTENTOS) {
                    usuarioDao.actualizarIntentos(u.id(), 0, Fechas.ahora().plusMinutes(MINUTOS_BLOQUEO));
                    auditoriaDao.registrar(u.id(), "BLOQUEO_ACCESO", "Bloqueado " + MINUTOS_BLOQUEO + " min por intentos fallidos");
                    log.error("RF02 bloquearUsuario: {} bloqueado {} minutos tras {} intentos fallidos (posible ataque de fuerza bruta)",
                            Registro.texto(u.usuario()), MINUTOS_BLOQUEO, MAX_INTENTOS);
                } else {
                    usuarioDao.actualizarIntentos(u.id(), intentos, null);
                    log.warn("RF02 contarIntentos: contraseña incorrecta para {}, intento {} de {}", Registro.texto(u.usuario()), intentos, MAX_INTENTOS);
                }
            });
        }
    }
}
