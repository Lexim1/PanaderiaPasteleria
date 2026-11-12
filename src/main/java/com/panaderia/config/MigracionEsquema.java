package com.panaderia.config;

import jakarta.persistence.EntityManagerFactory;
import org.slf4j.*;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import java.util.List;
import java.util.Map;

/**
 * Ajusta bases creadas por versiones anteriores, que Hibernate (ddl-auto=update) no sabe modificar. Es idempotente.
 * Depende de EntityManagerFactory para ejecutarse justo después de la creación/actualización de tablas y antes de atender solicitudes.
 * <ul>
 *   <li>Las columnas enum de MySQL pasan a VARCHAR: un enum de MySQL rechaza valores nuevos (p. ej. el rol PANADERO o SUPERADMIN).</li>
 *   <li>usuarios.empresa_id admite NULL: la cuenta de plataforma no pertenece a ninguna empresa.</li>
 *   <li>Empresas anteriores reciben su estado de ciclo de vida y un administrador principal.</li>
 * </ul>
 */
@Component
public class MigracionEsquema implements InitializingBean {
    private static final Logger log = LoggerFactory.getLogger(MigracionEsquema.class);
    private final JdbcTemplate jdbc;

    public MigracionEsquema(JdbcTemplate jdbc, EntityManagerFactory emf) {
        this.jdbc = jdbc;
    }

    @Override
    public void afterPropertiesSet() {
        enumsAVarchar();
        empresaDeUsuarioOpcional();
        estadoDeEmpresasAnteriores();
        administradorPrincipal();
    }

    private void enumsAVarchar() {
        List<Map<String, Object>> columnas = jdbc.queryForList(
                "SELECT table_name AS t, column_name AS c, is_nullable AS n FROM information_schema.columns WHERE table_schema=DATABASE() AND data_type='enum'");
        for (var f : columnas) {
            String sql = "ALTER TABLE `" + f.get("t") + "` MODIFY `" + f.get("c") + "` VARCHAR(40) " + ("YES".equals(f.get("n")) ? "NULL" : "NOT NULL");
            jdbc.execute(sql);
            log.info("Migración: {}", sql);
        }
    }

    private void empresaDeUsuarioOpcional() {
        var n = jdbc.queryForList("SELECT is_nullable FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='usuarios' AND column_name='empresa_id'", String.class);
        if (!n.isEmpty() && "NO".equals(n.get(0))) {
            jdbc.execute("ALTER TABLE usuarios MODIFY empresa_id BIGINT NULL");
            log.info("Migración: usuarios.empresa_id ahora admite NULL (cuenta de plataforma)");
        }
    }

    private void estadoDeEmpresasAnteriores() {
        int n = jdbc.update("UPDATE empresa SET estado_empresa = CASE WHEN estado = 1 THEN 'ACTIVA' ELSE 'DESACTIVADA' END WHERE estado_empresa IS NULL");
        if (n > 0) log.info("Migración: {} empresa(s) recibieron su estado de ciclo de vida", n);
    }

    private void administradorPrincipal() {
        var ids = jdbc.queryForList("""
                SELECT MIN(u.id) FROM usuarios u
                WHERE u.rol='ADMIN' AND u.empresa_id IS NOT NULL
                  AND u.empresa_id NOT IN (SELECT p.empresa_id FROM usuarios p WHERE p.principal=1 AND p.empresa_id IS NOT NULL)
                GROUP BY u.empresa_id""", Long.class);
        for (Long id : ids) {
            jdbc.update("UPDATE usuarios SET principal=1 WHERE id=?", id);
            log.info("Migración: usuario #{} designado administrador principal de su empresa", id);
        }
    }
}
