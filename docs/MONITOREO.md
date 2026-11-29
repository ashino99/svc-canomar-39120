# Plan de monitoreo — SVC-Canomar

El sistema registra sus eventos con **SLF4J + Logback**, la herramienta de logging de Spring Boot.
La configuración está en `src/main/resources/logback-spring.xml` y las clases de apoyo en `pe.canomar.svc.comun.log`.

## 1. Formato de cada línea

```
2026-12-01 09:15:42.318 INFO     [2:vendedor] [POST /vender] p.c.s.servicio.impl.VentaServiceImpl - RF17 registrarVenta: venta 0123 · S/ 59.20 calculado por peso (RF19) · CONTADO · EFECTIVO
```

| Campo | Ejemplo | De dónde sale |
|---|---|---|
| Timestamp | `2026-12-01 09:15:42.318` | Logback, en hora de Lima (`TZ=America/Lima`) |
| Nivel | `INFO`, `WARNING`, `ERROR`, `CRITICAL` | `NivelConverter` (`%nivel`) |
| Usuario | `2:vendedor` (id:usuario), `anonimo` o `sistema` | `FiltroRegistro` lo pone en el MDC en cada petición |
| Origen | `POST /vender` | `FiltroRegistro`: método y pantalla de la petición |
| Módulo | `VentaServiceImpl` | Nombre de la clase (componente) que escribe el log |
| Mensaje | `RF17 registrarVenta: ...` | RF + operación interna (verbo + sustantivo) + detalle |

## 2. Niveles de severidad

| Nivel | Cuándo se usa | Ejemplos |
|---|---|---|
| **INFO** | La operación terminó bien | `RF17 registrarVenta`, `RF31 registrarAbono`, `RF39 realizarCuadre` |
| **WARNING** | Se rechazó una regla del negocio o hay una situación anómala que alguien debe revisar | Supera el límite de crédito, venta con más kilos que el saldo, diferencia en el cuadre de caja, contraseña incorrecta, venta duplicada al sincronizar |
| **ERROR** | Una operación falló o hay un evento de seguridad grave | No se pudo generar el Excel o el PDF, falla al guardar una venta sincronizada, usuario bloqueado por fuerza bruta, respuesta 5xx |
| **CRITICAL** | El sistema no puede atender a nadie o se pierde información | La base de datos no responde, no se pudo generar el respaldo |

SLF4J no tiene nivel CRITICAL: se registra como `ERROR` con el marcador `Registro.CRITICAL`, y `NivelConverter` lo muestra como `CRITICAL`.

## 3. Datos sensibles

| Dato | Qué se hace | Dónde |
|---|---|---|
| Contraseñas, claves y tokens | Nunca se pasan al log. Si aparecen por error (`clave=...`), se reemplazan por `****` | `Mascara` + `%msgSeguro` |
| RUC, DNI y celular (8 a 11 dígitos) | Solo se ven los 3 últimos dígitos: `********678` | `Mascara` + `%msgSeguro` |
| Texto escrito por el usuario (nombre de usuario en el login) | Se quitan los saltos de línea y se corta a 40 caracteres, para que nadie pueda inventar líneas falsas en el log (*log injection*) | `Registro.limpiar` |
| Hash BCrypt de la contraseña | No se registra nunca | — |

Las pruebas de esto están en `MonitoreoTest`.

## 4. Archivos de log

| Archivo | Contenido | Se guarda |
|---|---|---|
| `logs/svc-canomar.log` | Todos los eventos | 30 días, máximo 200 MB |
| `logs/svc-canomar-alertas.log` | Solo WARNING, ERROR y CRITICAL: lo primero que se revisa cuando algo falla | 90 días |
| Consola | Lo mismo que el primero; en producción se ve en el panel **Deploy Logs** de Railway | Según Railway |

## 5. Catálogo: componente y operaciones por requerimiento

| RF | Requerimiento | Componente | Operaciones internas (verbo + sustantivo) | Nivel |
|---|---|---|---|---|
| RF01 | Registrar usuario | UsuarioServiceImpl | validarDatosUsuario, cifrarClave, **registrarUsuario** | INFO / WARNING |
| RF02 | Iniciar sesión | ManejadorAcceso | **iniciarSesion**, contarIntentos, validarBloqueo, validarEstadoUsuario, bloquearUsuario | INFO / WARNING / ERROR |
| RF03 | Cerrar sesión | SecurityConfig | **cerrarSesion** | INFO |
| RF04 | Cambiar contraseña | UsuarioServiceImpl | verificarClaveActual, **cambiarClave** | INFO / WARNING |
| RF05 | Desactivar usuario | UsuarioServiceImpl | validarUltimoAdministrador, **desactivarUsuario**, activarUsuario | INFO / WARNING |
| RF06 | Registrar producto | ProductoServiceImpl | validarProducto, **registrarProducto** | INFO / WARNING |
| RF07 | Editar producto | ProductoServiceImpl | validarSaldoProducto, **editarProducto** | INFO / WARNING |
| RF08 | Registrar cliente | ClienteServiceImpl | validarRuc, **registrarCliente** | INFO / WARNING |
| RF09 | Editar cliente | ClienteServiceImpl | **editarCliente**, cambiarLimiteCredito, validarLimiteCredito | INFO / WARNING |
| RF10 | Registrar proveedor | CompraServiceImpl | validarRuc, **registrarProveedor** | INFO / WARNING |
| RF11 | Registrar compra del día | CompraServiceImpl | validarItems, crearLote, **registrarCompra** | INFO / WARNING |
| RF12 | Calcular costo promedio | PrecioServiceImpl | **calcularCostoPromedio** | INFO |
| RF13 | Registrar pago a proveedor | CompraServiceImpl | validarDeuda, **registrarPagoProveedor** | INFO / WARNING |
| RF14 | Consultar deuda con proveedores | CompraServiceImpl | consultarDeudas | — (lectura) |
| RF15 | Registrar precios del día | PrecioServiceImpl | detectarPrecioBajoCosto, **guardarPrecios**, copiarPreciosAnteriores | INFO / WARNING |
| RF16 | Consultar precios del día | PrecioServiceImpl | consultarPrecios | — (lectura) |
| RF17 | Venta al contado | VentaServiceImpl | validarItems, validarSaldoDisponible, descontarSaldoFifo, **registrarVenta** | INFO / WARNING |
| RF18 | Venta al crédito | VentaServiceImpl | validarLimiteCredito, **registrarVenta** | INFO / WARNING |
| RF19 | Calcular importe por peso | VentaServiceImpl + Calculos | calcularImporte (va dentro del log de registrarVenta) | INFO |
| RF20 | Anular venta | VentaServiceImpl | validarAbonos, devolverKilos, **anularVenta** | INFO / WARNING |
| RF21 | Venta de remate | VentaServiceImpl | validarPrecioRemate, **registrarVenta** | INFO / WARNING |
| RF22 | Registrar autoconsumo | SaldoServiceImpl | validarSaldoDisponible, **registrarAutoconsumo** | INFO / WARNING |
| RF23 | Consultar ventas del día | VentaServiceImpl | consultarVentas | — (lectura) |
| RF24 | Guardar venta sin conexión | vender.js (celular) | guardarVentaLocal: queda en el navegador y se registra al sincronizar (RF25) | — |
| RF25 | Sincronizar ventas pendientes | VentaServiceImpl | validarUuid, descartarDuplicada, **sincronizarVentas** | INFO / WARNING / ERROR |
| RF26 | Estado de sincronización | app.js (celular) | mostrarEstado | — |
| RF27 | Saldo para el día siguiente | SaldoServiceImpl | detectarDiferenciaSaldo, **registrarCierre** | INFO / WARNING |
| RF28 | Consultar saldo por antigüedad | SaldoServiceImpl | consultarSaldo | — (lectura) |
| RF29 | Alertar mercadería antigua | SaldoServiceImpl | alertarMercaderiaAntigua | DEBUG (se repite en cada carga del inicio) |
| RF30 | Ajuste de saldo | SaldoServiceImpl | validarSaldoDisponible, **registrarAjuste** | INFO / WARNING |
| RF31 | Registrar abono | CreditoServiceImpl | validarMonto, aplicarAbonoFifo, **registrarAbono** | INFO / WARNING |
| RF32 | Consultar saldo por cliente | CreditoServiceImpl | consultarSaldo | — (lectura) |
| RF33 | Antigüedad de la deuda | CreditoServiceImpl | calcularAntiguedad | — (lectura) |
| RF34 | Alertar deudas vencidas | PanelServiceImpl | alertarVencidos (dentro de consultarPanel) | DEBUG |
| RF35 | Compromiso de pago | CreditoServiceImpl | **registrarCompromiso**, verificarCompromisos | INFO / WARNING |
| RF36 | Generar estado de cuenta | CreditoServiceImpl | **generarEstadoCuenta** | INFO |
| RF37 | Compartir estado de cuenta | ReporteServiceImpl | **generarPdfEstadoCuenta** | INFO / ERROR |
| RF38 | Registrar gasto menor | CajaServiceImpl | **registrarGasto** | INFO / WARNING |
| RF39 | Cuadre de caja | CajaServiceImpl | calcularEsperado, detectarDiferenciaCaja, **realizarCuadre** | INFO / WARNING |
| RF40 | Ganancia del día | CajaServiceImpl | calcularGanancia (va en el log de realizarCuadre) | INFO |
| RF41 | Historial de cuadres | CajaServiceImpl | consultarHistorial | — (lectura) |
| RF42 | Registrar factura | FacturaServiceImpl | validarSerie, **registrarFactura** | INFO / WARNING |
| RF43 | Asociar ventas a factura | FacturaServiceImpl | validarImporteFactura, **asociarVentas** | INFO / WARNING |
| RF44 | Ventas pendientes de facturar | FacturaServiceImpl | consultarPendientes | — (lectura) |
| RF45 | Cierre mensual | ReporteServiceImpl | **generarCierreMensual**, detectarDiasSinCuadre | INFO / WARNING |
| RF46 | Panel del negocio | PanelServiceImpl | consultarPanel | DEBUG |
| RF47 | Ganancia por producto | ReporteServiceImpl | **calcularGananciaProducto** | INFO |
| RF48 | Exportar a Excel | ReporteServiceImpl | **exportarExcel** | INFO / ERROR |
| RF49 | Generar respaldo | RespaldoServiceImpl | **generarRespaldo** | INFO / CRITICAL |
| RF50 | Consultar bitácora | AuditoriaServiceImpl | **consultarBitacora** | INFO |
| — | Todas las pantallas | FiltroRegistro | atenderPeticion (lenta o 5xx), accederBaseDatos | WARNING / ERROR / CRITICAL |
| — | Todas las validaciones | ManejadorGlobal | validarReglaNegocio, validarDatos | WARNING |

En negrita: la operación crítica que siempre deja un log al terminar bien.
Las consultas de solo lectura no escriben log para no llenar el archivo; quedan cubiertas por `FiltroRegistro` si fallan o se demoran.
Las reglas rechazadas de cualquier RF quedan registradas como WARNING en `ManejadorGlobal.validarReglaNegocio`, con el usuario y la pantalla de origen.

## 6. Qué revisar y cada cuánto

| Revisión | Frecuencia | Responsable |
|---|---|---|
| Abrir `svc-canomar-alertas.log` o filtrar `WARNING`/`ERROR`/`CRITICAL` en Railway | Diario, al cerrar el puesto | Administrador |
| Buscar `RF02 bloquearUsuario` (posibles ataques) | Semanal | Administrador |
| Buscar `RF39 detectarDiferenciaCaja` (faltantes de caja) | Semanal | Administrador |
| Cualquier `CRITICAL` | Apenas aparezca | Desarrollador |
| Estado del servicio y uso de memoria en el panel de Railway | Semanal | Desarrollador |
