package pe.canomar.svc.comun.log;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.pattern.ClassicConverter;
import ch.qos.logback.classic.spi.ILoggingEvent;
import org.slf4j.Marker;

import java.util.List;

/**
 * Muestra el nivel con los nombres pedidos en el plan de monitoreo: INFO, WARNING, ERROR y CRITICAL.
 * Se usa en logback-spring.xml como {@code %nivel}.
 */
public class NivelConverter extends ClassicConverter {

    @Override
    public String convert(ILoggingEvent evento) {
        List<Marker> marcadores = evento.getMarkerList();
        if (marcadores != null) {
            for (Marker m : marcadores) {
                if (m.contains(Registro.CRITICAL)) {
                    return "CRITICAL";
                }
            }
        }
        Level nivel = evento.getLevel();
        if (Level.WARN.equals(nivel)) {
            return "WARNING";
        }
        return nivel.toString();
    }
}
