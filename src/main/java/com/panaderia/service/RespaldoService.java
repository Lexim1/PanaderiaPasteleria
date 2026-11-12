package com.panaderia.service;

import com.panaderia.domain.RespaldoSistema;
import com.panaderia.repository.RespaldoSistemaRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import javax.sql.DataSource;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.*;
import java.sql.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.zip.*;

/**
 * Respaldos lógicos de toda la base (RF-AU-02, RF-AU-03). Genera un volcado SQL comprimido con la estructura y los datos,
 * calcula su SHA-256 y deja constancia de fecha, tamaño y resultado. La restauración (RF-AU-04) no está implementada: el archivo
 * puede cargarse manualmente con MySQL Workbench o el cliente mysql. El periodo lo define app.respaldo.cron ("-" lo desactiva).
 * Los archivos contienen hashes de contraseñas: la carpeta no debe versionarse ni compartirse.
 */
@Service @RequiredArgsConstructor
public class RespaldoService {
    private static final Logger log = LoggerFactory.getLogger(RespaldoService.class);
    private static final String FIN = "-- FIN DEL RESPALDO";
    private final DataSource dataSource;
    private final RespaldoSistemaRepository repo;
    private final AuditoriaGlobalService global;
    private final EmpresaContexto ctx;
    @Value("${app.respaldo.directorio:respaldos}") private String directorio;

    public Map<String, Object> generarManual() {
        var u = ctx.usuario();
        if (!u.isSuperadmin()) throw new AccessDeniedException("Solo el superadministrador puede generar respaldos");
        return vista(generar("MANUAL", u.getUsername()));
    }

    @Scheduled(cron = "${app.respaldo.cron:-}")
    public void programado() {
        generar("PROGRAMADO", "SISTEMA");
    }

    public RespaldoSistema generar(String origen, String usuario) {
        var r = new RespaldoSistema();
        r.setOrigen(origen);
        r.setUsuario(usuario);
        Path archivo = null;
        try {
            Path dir = Paths.get(directorio).toAbsolutePath();
            Files.createDirectories(dir);
            archivo = dir.resolve("respaldo-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss-SSS")) + ".sql.gz");
            var md = MessageDigest.getInstance("SHA-256");
            long[] totales = new long[2];
            try (var salida = new DigestOutputStream(Files.newOutputStream(archivo), md);
                 var escritor = new BufferedWriter(new OutputStreamWriter(new GZIPOutputStream(salida), StandardCharsets.UTF_8));
                 var con = dataSource.getConnection()) {
                volcar(con, escritor, totales);
                escritor.write(FIN + "\n");
            }
            r.setArchivo(archivo.getFileName().toString());
            r.setTamanoBytes(Files.size(archivo));
            r.setSha256(HexFormat.of().formatHex(md.digest()));
            r.setTablas((int) totales[0]);
            r.setFilas(totales[1]);
            r.setResultado("EXITOSO");
            r.setDetalle("Volcado SQL con estructura y datos de " + totales[0] + " tablas");
        } catch (Exception e) {
            log.error("Fallo al generar el respaldo", e);
            r.setResultado("FALLIDO");
            r.setDetalle(String.valueOf(e.getMessage()));
            if (archivo != null) try { Files.deleteIfExists(archivo); } catch (IOException ignorada) { /* el archivo parcial no sirve */ }
        }
        repo.save(r);
        global.registrar(usuario, "RESPALDO", "RESPALDO_" + r.getResultado(), null, "#" + r.getId() + " " + r.getArchivo() + " " + r.getTamanoBytes() + " bytes. " + r.getDetalle());
        return r;
    }

    public List<Map<String, Object>> listar() {
        if (!ctx.usuario().isSuperadmin()) throw new AccessDeniedException("Solo el superadministrador puede consultar respaldos");
        return repo.findTop100ByOrderByIdDesc().stream().map(this::vista).toList();
    }

    /** RF-AU-03: recalcula el SHA-256 del archivo, lo compara con el registrado y comprueba que el gzip se lee completo. */
    public Map<String, Object> verificar(Long id) {
        var u = ctx.usuario();
        if (!u.isSuperadmin()) throw new AccessDeniedException("Solo el superadministrador puede verificar respaldos");
        var r = repo.findById(id).orElseThrow(() -> new NoSuchElementException("Respaldo no encontrado"));
        boolean integro = false;
        String motivo;
        if (!"EXITOSO".equals(r.getResultado()) || r.getArchivo() == null) motivo = "El respaldo no se generó correctamente";
        else {
            Path archivo = Paths.get(directorio).toAbsolutePath().resolve(r.getArchivo()).normalize();
            if (!archivo.startsWith(Paths.get(directorio).toAbsolutePath()) || !Files.exists(archivo)) motivo = "El archivo del respaldo no existe";
            else try {
                var md = MessageDigest.getInstance("SHA-256");
                String ultima = null;
                try (var in = new DigestInputStream(Files.newInputStream(archivo), md)) {
                    var lector = new BufferedReader(new InputStreamReader(new GZIPInputStream(in), StandardCharsets.UTF_8));
                    for (String linea; (linea = lector.readLine()) != null; ) if (!linea.isEmpty()) ultima = linea;
                }
                boolean mismoHash = HexFormat.of().formatHex(md.digest()).equals(r.getSha256());
                integro = mismoHash && FIN.equals(ultima);
                motivo = integro ? "SHA-256 coincide y el archivo se lee completo" : (mismoHash ? "El archivo no termina con la marca de fin" : "El SHA-256 no coincide con el registrado");
            } catch (Exception e) {
                motivo = "No se pudo leer el archivo: " + e.getMessage();
            }
        }
        r.setVerificadoEn(LocalDateTime.now());
        r.setIntegro(integro);
        repo.save(r);
        global.registrar(u.getUsername(), "RESPALDO", "VERIFICAR_RESPALDO", null, "#" + id + ": " + motivo);
        var m = new LinkedHashMap<String, Object>(vista(r));
        m.put("resultadoVerificacion", motivo);
        return m;
    }

    private Map<String, Object> vista(RespaldoSistema r) {
        var m = new LinkedHashMap<String, Object>();
        m.put("id", r.getId());
        m.put("fecha", r.getCreado());
        m.put("origen", r.getOrigen());
        m.put("usuario", r.getUsuario());
        m.put("archivo", r.getArchivo());
        m.put("tamanoBytes", r.getTamanoBytes());
        m.put("sha256", r.getSha256());
        m.put("resultado", r.getResultado());
        m.put("detalle", r.getDetalle());
        m.put("tablas", r.getTablas());
        m.put("filas", r.getFilas());
        m.put("integro", r.getIntegro());
        m.put("verificadoEn", r.getVerificadoEn());
        return m;
    }

    // ---------- Volcado SQL (MySQL) ----------

    private void volcar(Connection con, Writer w, long[] totales) throws SQLException, IOException {
        con.setReadOnly(true);
        con.setAutoCommit(false);
        try (var st = con.createStatement()) {
            st.execute("START TRANSACTION WITH CONSISTENT SNAPSHOT");
        }
        w.write("-- Respaldo lógico de " + con.getCatalog() + " generado " + LocalDateTime.now() + "\n");
        w.write("SET NAMES utf8mb4;\nSET FOREIGN_KEY_CHECKS=0;\nSET UNIQUE_CHECKS=0;\n\n");
        var tablas = new ArrayList<String>();
        try (var st = con.createStatement(); var rs = st.executeQuery("SHOW FULL TABLES WHERE Table_type='BASE TABLE'")) {
            while (rs.next()) tablas.add(rs.getString(1));
        }
        for (String t : tablas) {
            String id = "`" + t.replace("`", "``") + "`";
            try (var st = con.createStatement(); var rs = st.executeQuery("SHOW CREATE TABLE " + id)) {
                rs.next();
                w.write("DROP TABLE IF EXISTS " + id + ";\n" + rs.getString(2) + ";\n\n");
            }
            try (var st = con.createStatement(ResultSet.TYPE_FORWARD_ONLY, ResultSet.CONCUR_READ_ONLY)) {
                st.setFetchSize(Integer.MIN_VALUE);
                try (var rs = st.executeQuery("SELECT * FROM " + id)) {
                    var meta = rs.getMetaData();
                    int n = meta.getColumnCount(), enLote = 0;
                    while (rs.next()) {
                        w.write(enLote == 0 ? "INSERT INTO " + id + " VALUES\n(" : ",\n(");
                        for (int i = 1; i <= n; i++) {
                            if (i > 1) w.write(",");
                            w.write(literal(rs, i, meta.getColumnType(i)));
                        }
                        w.write(")");
                        totales[1]++;
                        if (++enLote == 100) { w.write(";\n"); enLote = 0; }
                    }
                    if (enLote > 0) w.write(";\n");
                }
            }
            w.write("\n");
            totales[0]++;
        }
        w.write("SET FOREIGN_KEY_CHECKS=1;\nSET UNIQUE_CHECKS=1;\n");
        con.rollback();
    }

    private static String literal(ResultSet rs, int i, int tipo) throws SQLException {
        switch (tipo) {
            case Types.BINARY, Types.VARBINARY, Types.LONGVARBINARY, Types.BLOB -> {
                byte[] b = rs.getBytes(i);
                return b == null ? "NULL" : b.length == 0 ? "''" : "0x" + HexFormat.of().formatHex(b);
            }
            case Types.BIT, Types.BOOLEAN -> {
                boolean v = rs.getBoolean(i);
                return rs.wasNull() ? "NULL" : v ? "1" : "0";
            }
            default -> {
                String v = rs.getString(i);
                if (v == null) return "NULL";
                return switch (tipo) {
                    case Types.INTEGER, Types.BIGINT, Types.SMALLINT, Types.TINYINT, Types.DECIMAL, Types.NUMERIC, Types.DOUBLE, Types.FLOAT, Types.REAL -> v;
                    default -> "'" + escapar(v) + "'";
                };
            }
        }
    }

    private static String escapar(String v) {
        var sb = new StringBuilder(v.length() + 8);
        for (char c : v.toCharArray()) {
            switch (c) {
                case '\\' -> sb.append("\\\\");
                case '\'' -> sb.append("\\'");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\0' -> sb.append("\\0");
                case '\u001a' -> sb.append("\\Z");
                default -> sb.append(c);
            }
        }
        return sb.toString();
    }
}
