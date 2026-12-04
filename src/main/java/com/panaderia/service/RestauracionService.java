package com.panaderia.service;

import com.panaderia.domain.*;
import com.panaderia.repository.*;
import com.panaderia.exception.NegocioException;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import java.io.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.sql.*;
import java.net.URI;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.zip.GZIPInputStream;

/** Restaura únicamente respaldos propios verificados en una base NUEVA. Nunca borra ni reemplaza la base en uso. */
@Service @RequiredArgsConstructor
public class RestauracionService {
    private final EmpresaContexto ctx;
    private final RespaldoService respaldos;
    private final RespaldoSistemaRepository archivos;
    private final RestauracionSistemaRepository restauraciones;
    private final AuditoriaGlobalService auditoria;
    @Value("${app.restauracion.habilitada:false}") private boolean habilitada;
    @Value("${app.respaldo.directorio:respaldos}") private String directorio;
    @Value("${spring.datasource.url}") private String url;
    @Value("${spring.datasource.username}") private String usuarioDb;
    @Value("${spring.datasource.password}") private String claveDb;
    public record Confirmacion(@NotBlank @Pattern(regexp="panaderia_restore_[0-9]{17}") String baseDestino,@NotBlank String confirmacion) {}
    private void permiso(){if(!ctx.usuario().isSuperadmin())throw new AccessDeniedException("Solo SUPERADMIN restaura respaldos");}
    public Map<String,Object> preparar(Long id){
        permiso();if(!habilitada)throw new NegocioException("La restauración requiere habilitar APP_RESTAURACION_HABILITADA en el servidor autorizado");
        var verificacion=respaldos.verificar(id);if(!Boolean.TRUE.equals(verificacion.get("integro")))throw new NegocioException("El respaldo no es íntegro");
        return Map.of("respaldoId",id,"baseDestino","panaderia_restore_"+LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmssSSS")),"advertencia","Se creará una copia separada. La base activa no se reemplaza. El usuario MySQL necesita permiso CREATE DATABASE.");
    }
    public List<RestauracionSistema> listar(){permiso();return restauraciones.findTop100ByOrderByIdDesc();}
    public synchronized RestauracionSistema restaurar(Long id,Confirmacion d){
        permiso();if(!habilitada)throw new NegocioException("Restauración no habilitada");
        if(!d.baseDestino().equals(d.confirmacion()))throw new NegocioException("Escriba exactamente el nombre de la base destino para confirmar");
        if(!Boolean.TRUE.equals(respaldos.verificar(id).get("integro")))throw new NegocioException("El respaldo no supera la verificación de integridad");
        var respaldo=archivos.findById(id).orElseThrow();var r=new RestauracionSistema();r.setRespaldo(respaldo);r.setBaseDestino(d.baseDestino());r.setUsuario(ctx.usuario().getUsername());r.setEstado("EN_PROCESO");restauraciones.saveAndFlush(r);
        try{
            var uri=URI.create(url.substring(5));if(!Set.of("mysql","mariadb").contains(uri.getScheme()))throw new IllegalArgumentException("Motor no soportado");
            String prefijo="jdbc:"+uri.getScheme()+"://"+uri.getRawAuthority()+"/";
            String consulta=uri.getRawQuery()==null?"":"?"+uri.getRawQuery();
            try(var con=DriverManager.getConnection(prefijo+consulta,usuarioDb,claveDb);var st=con.createStatement()){
                st.executeUpdate("CREATE DATABASE `"+d.baseDestino()+"` CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci");
            }
            Path raiz=Path.of(directorio).toAbsolutePath().toRealPath(),archivo=raiz.resolve(respaldo.getArchivo()).toRealPath();
            if(!archivo.startsWith(raiz))throw new IllegalArgumentException("Archivo fuera de la carpeta de respaldos");
            try(var con=DriverManager.getConnection(prefijo+d.baseDestino()+consulta,usuarioDb,claveDb);
                var lector=new BufferedReader(new InputStreamReader(new GZIPInputStream(Files.newInputStream(archivo)),StandardCharsets.UTF_8))){
                ejecutar(lector,sql->{try(var st=con.createStatement()){st.execute(sql);}catch(SQLException e){throw new IllegalStateException("Error SQL al restaurar; código "+e.getErrorCode(),e);}});
                try(var st=con.createStatement();var rs=st.executeQuery("SELECT COUNT(*) FROM information_schema.tables WHERE table_schema=DATABASE() AND table_type='BASE TABLE'")){rs.next();r.setTablas(rs.getInt(1));}
                if(r.getTablas()!=respaldo.getTablas())throw new IllegalStateException("La cantidad de tablas no coincide con el respaldo");
                comprobarRelaciones(con,d.baseDestino());
            }
            r.setEstado("EXITOSA");r.setDetalle("Restauración en base separada; tablas y relaciones comprobadas. La conexión de la aplicación conserva su base activa.");
        }catch(Exception e){r.setEstado("FALLIDA");r.setDetalle("No se completó la restauración. La copia parcial se conserva para diagnóstico; la base activa permanece intacta. "+e.getClass().getSimpleName());}
        r.setFinalizada(LocalDateTime.now());restauraciones.save(r);auditoria.registrar(r.getUsuario(),"RESPALDO","RESTAURACION_"+r.getEstado(),null,"Respaldo #"+id+" -> "+r.getBaseDestino()+"; "+r.getDetalle());return r;
    }
    static void ejecutar(BufferedReader lector,java.util.function.Consumer<String> ejecutor)throws IOException{
        var sql=new StringBuilder();char comilla=0;boolean escape=false;long caracteres=0;
        for(String linea;(linea=lector.readLine())!=null;){if(comilla==0&&linea.stripLeading().startsWith("--"))continue;
            for(char c:(linea+"\n").toCharArray()){
                if(++caracteres>500_000_000L)throw new IOException("Respaldo superior al límite de restauración");
                sql.append(c);
                if(escape){escape=false;continue;}
                if(comilla!=0&&c=='\\'&&comilla!='`'){escape=true;continue;}
                if(comilla==0&&(c=='\''||c=='"'||c=='`'))comilla=c;else if(c==comilla)comilla=0;
                if(c==';'&&comilla==0){String sentencia=sql.toString().trim();sql.setLength(0);
                    if(!sentencia.matches("(?is)^(SET (NAMES|FOREIGN_KEY_CHECKS|UNIQUE_CHECKS).*|DROP TABLE IF EXISTS .*|CREATE TABLE .*|INSERT INTO .*);$"))throw new IOException("Sentencia ajena al formato de respaldo propio");
                    ejecutor.accept(sentencia);
                }
            }
        }
        if(comilla!=0||!sql.toString().isBlank())throw new IOException("Respaldo SQL incompleto");
    }
    private static void comprobarRelaciones(Connection con,String base)throws SQLException{
        var relaciones=new ArrayList<String[]>();
        try(var st=con.prepareStatement("SELECT TABLE_NAME,COLUMN_NAME,REFERENCED_TABLE_NAME,REFERENCED_COLUMN_NAME,REFERENCED_TABLE_SCHEMA FROM information_schema.KEY_COLUMN_USAGE WHERE TABLE_SCHEMA=? AND REFERENCED_TABLE_NAME IS NOT NULL")){
            st.setString(1,base);try(var rs=st.executeQuery()){while(rs.next()){if(!base.equals(rs.getString(5)))throw new SQLException("Referencia a otra base de datos");relaciones.add(new String[]{rs.getString(1),rs.getString(2),rs.getString(3),rs.getString(4)});}}
        }
        for(var f:relaciones){String consulta="SELECT COUNT(*) FROM "+id(f[0])+" h LEFT JOIN "+id(f[2])+" p ON h."+id(f[1])+"=p."+id(f[3])+" WHERE h."+id(f[1])+" IS NOT NULL AND p."+id(f[3])+" IS NULL";
            try(var st=con.createStatement();var rs=st.executeQuery(consulta)){rs.next();if(rs.getLong(1)>0)throw new SQLException("Relación incompleta en "+f[0]);}}
    }
    private static String id(String s){return "`"+s.replace("`","``")+"`";}
}
