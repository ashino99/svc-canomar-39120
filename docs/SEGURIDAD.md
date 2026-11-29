# Reporte de pruebas de seguridad — SVC-Canomar

Sistema: https://canomar.up.railway.app (Spring Boot 3.3 + MySQL 8, desplegado en Railway con HTTPS).
Fecha: 29/11/2026 – 01/12/2026. Responsable: Doria Bautista, Imanol Jeffrey.

## 1. Conceptos y herramientas

| Tipo de prueba | Qué revisa | Herramienta usada |
|---|---|---|
| **DAST** (dinámica) | Ataca la aplicación en ejecución: inyección SQL, XSS, rutas, cabeceras, cookies | **OWASP ZAP 2.17.1**, escaneo automatizado (spider + escaneo pasivo + escaneo activo) |
| **SAST** (estática) | Revisa el código fuente sin ejecutarlo | **GitHub CodeQL**, consultas `security-extended`, en cada push (`.github/workflows/codeql.yml`) |
| Dependencias | Librerías con vulnerabilidades conocidas (CVE) | **Dependabot alerts** de GitHub |
| Pruebas manuales | Control de acceso, sesión, inyección y XSS con usuario autenticado (ZAP no tenía credenciales) | Navegador + herramientas de desarrollador (F12) |
| Pruebas automatizadas | Bloqueo por intentos, roles, enmascarado del log | JUnit 5 + Mockito (`RF02IniciarSesionTest`, `MonitoreoTest`) |

Referencia: OWASP Top 10 (2021). Riesgos que cubren las pruebas: A01 control de acceso roto, A02 fallas criptográficas, A03 inyección, A05 configuración insegura, A07 fallas de identificación y autenticación, A09 fallas de registro y monitoreo.

## 2. Escaneo con OWASP ZAP (antes de las correcciones)

Escaneo automatizado sin credenciales contra el sitio publicado. Informe completo: [`seguridad/zap-antes.html`](seguridad/zap-antes.html).

| Riesgo | Alerta | Instancias | CWE |
|---|---|---|---|
| Alto | — | 0 | — |
| **Medio** | Cabecera Content-Security-Policy (CSP) no configurada | 2 | 693 |
| Bajo | Cookie sin flag de seguridad (`Secure`) | 3 | 614 |
| Bajo | Cookie sin el atributo `SameSite` | 3 | 1275 |
| Informativo | Aplicación web moderna; petición de autenticación identificada; gestión de sesión identificada | 7 | — |

El escaneo activo **no encontró** inyección SQL, XSS, recorrido de rutas ni ejecución de comandos en el formulario de login.

## 3. Observaciones y cómo se levantaron

| Id | Observación | Riesgo | Corrección | Archivo |
|---|---|---|---|---|
| OBS-01 | Falta la cabecera **Content-Security-Policy**: si alguien lograra inyectar un `<script>`, el navegador lo ejecutaría | Medio | Se agregó una CSP que solo permite scripts, estilos, imágenes y conexiones del mismo sitio (`script-src 'self'`, `object-src 'none'`, `frame-ancestors 'none'`). También se agregaron `Referrer-Policy: same-origin` y `Permissions-Policy` (cámara, micrófono y ubicación desactivados) | `SecurityConfig.java` |
| OBS-02 | La cookie de sesión `JSESSIONID` no tiene **Secure**: podría viajar sin cifrar | Bajo | En la nube la cookie se marca `Secure` (`COOKIE_SECURE=true` en el `Dockerfile`). En la PC, que usa HTTP, se deja desactivado para poder entrar | `application.properties`, `Dockerfile` |
| OBS-03 | La cookie de sesión no tiene **SameSite**: otro sitio podría enviarla en una petición falsificada | Bajo | `SameSite=Lax` en la cookie de sesión. Se suma al token CSRF que ya tenían todos los formularios | `application.properties` |
| OBS-04 | Hallazgo propio: las líneas de log del login no tenían usuario ni pantalla de origen | Bajo | El login pone usuario y origen en el contexto del log | `ManejadorAcceso.java` |
| OBS-05 | **CodeQL** (análisis estático) marcó *Log Injection* (CWE-117, riesgo medio): varios logs escribían datos escritos por el usuario (nombres, motivos, mensajes) sin quitar los saltos de línea, y alguien podría inventar líneas falsas en el log | Medio | Todos los datos que vienen del usuario o de la base pasan por `Registro.texto()`, que cambia `\r` y `\n` por espacios. Además, el login usa `Registro.limpiar()`. Prueba: `MonitoreoTest.textoSinSaltosDeLinea` | `Registro.java` y los servicios |
| OBS-06 | Segundo escaneo de ZAP: **CSP: style-src unsafe-inline** (riesgo medio, 3 instancias). La primera CSP permitía estilos en línea porque 13 pantallas usaban el atributo `style` | Medio | Los 28 atributos `style="..."` se pasaron a clases de `app.css` (`u-mt10`, `u-span2`, etc.) y la CSP quedó en `style-src 'self'` | Plantillas, `app.css`, `SecurityConfig.java` |

## 4. Pruebas manuales (con usuario autenticado)

| Id | Prueba | OWASP | Pasos | Resultado esperado | Resultado |
|---|---|---|---|---|---|
| PS-01 | Inyección SQL en el login | A03 | Usuario `' OR '1'='1' -- ` y cualquier contraseña | No ingresa: "Usuario o contraseña incorrectos" | Pendiente |
| PS-02 | Inyección SQL en un formulario | A03 | Registrar cliente con nombre `Rest'); DROP TABLE cliente;--` | Se guarda como texto; la tabla sigue intacta (consultas con parámetros en `JdbcTemplate`) | Pendiente |
| PS-03 | XSS almacenado | A03 | Registrar cliente con nombre `<script>alert('XSS')</script>` y abrir la lista | Se muestra como texto, no aparece ninguna alerta (Thymeleaf escapa el HTML + CSP) | Pendiente |
| PS-04 | Control de acceso por rol | A01 | Entrar como `vendedor` y escribir `/usuarios` y `/ajustes` en la barra | Pantalla "Sin permiso" | Pendiente |
| PS-05 | Acceso sin sesión | A01 | En modo incógnito abrir `/inicio` y `/clientes` | Redirige al login | Pendiente |
| PS-06 | Fuerza bruta | A07 | 5 contraseñas incorrectas seguidas con `vendedor` | Cuenta bloqueada 5 minutos; queda un ERROR `RF02 bloquearUsuario` en el log | Pendiente |
| PS-07 | CSRF | A01 | Con F12 borrar el campo oculto `_csrf` de un formulario y enviarlo | El servidor responde 403 | Pendiente |
| PS-08 | Contraseñas guardadas | A02 | Ver la tabla `usuario` en MySQL | Solo hashes BCrypt (`$2a$10$...`), nunca texto plano | Pendiente |
| PS-09 | Cookie de sesión | A05 | F12 › Application › Cookies en el sitio publicado | `JSESSIONID` con HttpOnly, Secure y SameSite=Lax | Pendiente |
| PS-10 | Registro de ataques | A09 | Revisar *Deploy Logs* de Railway o `svc-canomar-alertas.log` después de las pruebas | Los intentos aparecen como WARNING o ERROR, sin contraseñas | Pendiente |

## 5. Escaneo con OWASP ZAP (después de las correcciones)

Mismo escaneo, con OBS-01 a OBS-03 ya desplegadas. Informe: [`seguridad/zap-despues.html`](seguridad/zap-despues.html).

| Riesgo | Antes | Después |
|---|---|---|
| Alto | 0 | 0 |
| Medio | 1 (falta la CSP) | 1 (CSP con `style-src unsafe-inline`, que se levanta en OBS-06) |
| Bajo | 2 (cookie sin Secure, cookie sin SameSite) | **0** |
| Informativo | 3 | 3 |

Pendiente: tercer escaneo después de OBS-06 (`seguridad/zap-final.html`).

## 6. Análisis estático (CodeQL) y dependencias (Dependabot)

CodeQL se ejecuta en cada PR hacia `develop` y `main` (`.github/workflows/codeql.yml`, consultas `security-extended`).
- PR #9: sin alertas nuevas en el código cambiado (captura `capturas/seguridad/SEG-01_PR9_checks_codeql.png`).
- PR #10 (`develop → main`): en el primer análisis completo aparecieron alertas **Log Injection** (riesgo medio). Se levantaron en la observación OBS-05.

Pendiente: captura final de *Security and quality › Code scanning* sin alertas abiertas.
