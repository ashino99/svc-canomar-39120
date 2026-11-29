package pe.canomar.svc.comun.log;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Protege los datos sensibles antes de escribirlos en el log.
 * <ul>
 *   <li>Contraseñas, claves y tokens: {@code clave=Canomar2026} → {@code clave=****}.</li>
 *   <li>Números de documento o teléfono de 8 a 11 dígitos (DNI, RUC, celular): solo quedan los 3 últimos,
 *       {@code 20512345678} → {@code ********678}.</li>
 * </ul>
 * Los importes (con decimales) y los números de venta (4 dígitos) no se alteran.
 */
public final class Mascara {

    private static final Pattern SECRETO = Pattern.compile(
            "(?i)\\b(clave|contrase(?:ñ|n)a|password|passwd|pwd|token|secret|secreto)(\\s*[=:]\\s*)(\\S+)");
    private static final Pattern DOCUMENTO = Pattern.compile("(?<![\\d.,/-])(\\d{5,8})(\\d{3})(?![\\d.,/-])");

    private Mascara() {
    }

    /** Devuelve el texto con los datos sensibles enmascarados. */
    public static String aplicar(String texto) {
        if (texto == null || texto.isEmpty()) {
            return texto;
        }
        String sinSecretos = SECRETO.matcher(texto).replaceAll("$1$2****");
        Matcher m = DOCUMENTO.matcher(sinSecretos);
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            m.appendReplacement(sb, "*".repeat(m.group(1).length()) + m.group(2));
        }
        m.appendTail(sb);
        return sb.toString();
    }

    /** Enmascara un documento o teléfono suelto dejando visibles los 3 últimos caracteres. */
    public static String documento(String valor) {
        if (valor == null || valor.isBlank()) {
            return "-";
        }
        String v = valor.trim();
        return v.length() <= 3 ? "***" : "*".repeat(v.length() - 3) + v.substring(v.length() - 3);
    }
}
