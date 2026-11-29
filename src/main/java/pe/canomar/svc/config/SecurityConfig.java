package pe.canomar.svc.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;
import org.springframework.security.web.header.writers.StaticHeadersWriter;
import pe.canomar.svc.comun.log.Registro;
import pe.canomar.svc.seguridad.ManejadorAcceso;

/**
 * Seguridad (RNF15–RNF20): contraseñas con BCrypt, acceso por rol, protección CSRF en formularios
 * y cabeceras seguras. Las rutas se limitan por rol aquí y, además, en cada controlador con @PreAuthorize.
 */
@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    private static final Logger log = LoggerFactory.getLogger(SecurityConfig.class);

    /** Política de contenido: todo desde el mismo sitio; ningún script en línea ni de otros dominios. */
    static final String POLITICA_CSP = "default-src 'self'; script-src 'self'; style-src 'self' 'unsafe-inline'; "
            + "img-src 'self' data: blob:; connect-src 'self'; font-src 'self'; manifest-src 'self'; worker-src 'self'; "
            + "object-src 'none'; base-uri 'self'; form-action 'self'; frame-ancestors 'none'";

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(10);
    }

    @Bean
    public SecurityFilterChain filtro(HttpSecurity http, ManejadorAcceso manejador) throws Exception {
        http.authorizeHttpRequests(a -> a
                        .requestMatchers("/login", "/css/**", "/js/**", "/img/**", "/manifest.webmanifest", "/sw.js", "/offline.html", "/error").permitAll()
                        .requestMatchers("/usuarios/**", "/productos/**", "/ajustes/**").hasRole("ADMINISTRADOR")
                        .requestMatchers("/facturas/**").hasAnyRole("CONTADOR", "ADMINISTRADOR")
                        .requestMatchers("/reportes/**").hasAnyRole("CONTADOR", "ADMINISTRADOR")
                        .requestMatchers("/cobranza/**", "/ganancia/**", "/proveedores/**").hasRole("ADMINISTRADOR")
                        .requestMatchers("/vender/**", "/ventas/**", "/compras/**", "/precios/**", "/saldo/**", "/api/**").hasAnyRole("VENDEDOR", "ADMINISTRADOR")
                        .anyRequest().authenticated())
                .formLogin(f -> f.loginPage("/login").successHandler(manejador).failureHandler(manejador).permitAll())
                .logout(l -> l.logoutUrl("/logout").logoutSuccessUrl("/login?salida").deleteCookies("JSESSIONID")
                        .addLogoutHandler((req, res, auth) -> {
                            if (auth != null) {
                                log.info("RF03 cerrarSesion: {} cerró su sesión", Registro.texto(auth.getName()));
                            }
                        })
                        .permitAll())
                // Cabeceras de seguridad (observaciones del escaneo OWASP ZAP, ver docs/SEGURIDAD.md)
                .headers(h -> h
                        .frameOptions(fo -> fo.deny())
                        // OBS-01: Content-Security-Policy. Solo se cargan scripts, estilos e imágenes del propio sitio.
                        // Los estilos en línea (atributo style) se permiten: no ejecutan código.
                        .contentSecurityPolicy(csp -> csp.policyDirectives(POLITICA_CSP))
                        .referrerPolicy(r -> r.policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.SAME_ORIGIN))
                        .addHeaderWriter(new StaticHeadersWriter("Permissions-Policy", "camera=(), microphone=(), geolocation=(), payment=()")))
                .exceptionHandling(e -> e.accessDeniedPage("/sin-permiso"));
        return http.build();
    }
}
