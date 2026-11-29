package pe.canomar.svc.comun.log;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.spi.LoggingEvent;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Pruebas del monitoreo: niveles del log y protección de datos sensibles. */
class MonitoreoTest {

    @Test
    @DisplayName("Monitoreo: las contraseñas y tokens nunca se escriben en el log")
    void ocultaContrasenas() {
        assertEquals("clave=**** usuario vendedor", Mascara.aplicar("clave=Canomar2026 usuario vendedor"));
        assertEquals("password: ****", Mascara.aplicar("password: secreta123"));
        assertEquals("token=****", Mascara.aplicar("token=abc.def.ghi"));
    }

    @Test
    @DisplayName("Monitoreo: RUC, DNI y celular se enmascaran dejando los 3 últimos dígitos")
    void enmascaraDocumentos() {
        assertEquals("RUC ********678", Mascara.aplicar("RUC 20512345678"));
        assertEquals("DNI *****912", Mascara.aplicar("DNI 45678912"));
        assertEquals("cel ******321", Mascara.aplicar("cel 987654321"));
        assertEquals("********678", Mascara.documento("20512345678"));
    }

    @Test
    @DisplayName("Monitoreo: importes, kilos, fechas y números de venta se mantienen")
    void noAlteraDatosDelNegocio() {
        String msg = "RF17 registrarVenta: venta 0123 · S/ 59.20 · 1.855 kg · 2026-12-01";
        assertEquals(msg, Mascara.aplicar(msg));
    }

    @Test
    @DisplayName("Monitoreo: el texto escrito por el usuario no puede agregar líneas falsas al log")
    void evitaLogInjection() {
        String limpio = Registro.limpiar("vendedor\nINFO RF02 iniciarSesion: ingreso correcto de admin");
        assertFalse(limpio.contains("\n"));
        assertTrue(limpio.length() <= 41);
    }

    @Test
    @DisplayName("Seguridad (CodeQL log injection): los datos del usuario no pueden partir una línea del log")
    void textoSinSaltosDeLinea() {
        assertEquals("Rest  INFO falso", Registro.texto("Rest\r\nINFO falso"));
        assertEquals("-", Registro.texto(null));
    }

    @Test
    @DisplayName("Monitoreo: niveles INFO, WARNING, ERROR y CRITICAL")
    void niveles() {
        NivelConverter conv = new NivelConverter();
        assertEquals("INFO", conv.convert(evento(Level.INFO, false)));
        assertEquals("WARNING", conv.convert(evento(Level.WARN, false)));
        assertEquals("ERROR", conv.convert(evento(Level.ERROR, false)));
        assertEquals("CRITICAL", conv.convert(evento(Level.ERROR, true)));
    }

    private static LoggingEvent evento(Level nivel, boolean critico) {
        LoggingEvent e = new LoggingEvent();
        e.setLevel(nivel);
        e.setMessage("prueba");
        if (critico) {
            e.addMarker(Registro.CRITICAL);
        }
        return e;
    }
}
