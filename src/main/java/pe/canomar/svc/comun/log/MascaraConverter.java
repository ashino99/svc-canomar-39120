package pe.canomar.svc.comun.log;

import ch.qos.logback.classic.pattern.ClassicConverter;
import ch.qos.logback.classic.spi.ILoggingEvent;

/**
 * Escribe el mensaje del log con los datos sensibles enmascarados ({@link Mascara}).
 * Se usa en logback-spring.xml como {@code %msgSeguro}, en lugar de {@code %msg}.
 */
public class MascaraConverter extends ClassicConverter {

    @Override
    public String convert(ILoggingEvent evento) {
        return Mascara.aplicar(evento.getFormattedMessage());
    }
}
