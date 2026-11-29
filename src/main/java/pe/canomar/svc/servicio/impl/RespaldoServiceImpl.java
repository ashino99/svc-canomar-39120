package pe.canomar.svc.servicio.impl;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import pe.canomar.svc.comun.log.Registro;
import pe.canomar.svc.dao.RespaldoDao;
import pe.canomar.svc.servicio.AuditoriaService;
import pe.canomar.svc.servicio.RespaldoService;

import java.nio.charset.StandardCharsets;

@Service
public class RespaldoServiceImpl implements RespaldoService {

    private static final Logger log = LoggerFactory.getLogger(RespaldoServiceImpl.class);

    private final RespaldoDao dao;
    private final AuditoriaService auditoria;

    public RespaldoServiceImpl(RespaldoDao dao, AuditoriaService auditoria) {
        this.dao = dao;
        this.auditoria = auditoria;
    }

    @Override
    public byte[] generar(int idActor) {
        byte[] sql;
        try {
            sql = dao.exportarSql().getBytes(StandardCharsets.UTF_8);
        } catch (RuntimeException e) {
            log.error(Registro.CRITICAL, "RF49 generarRespaldo: no se pudo exportar la base de datos; el negocio queda sin respaldo", e);
            throw e;
        }
        auditoria.registrar(idActor, "RESPALDO", "Respaldo generado (" + (sql.length / 1024) + " KB)");
        log.info("RF49 generarRespaldo: respaldo SQL de {} KB descargado", sql.length / 1024);
        return sql;
    }
}
