package com.panaderia.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.panaderia.exception.ConsultaSunatException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import java.net.URI;
import java.net.http.*;
import java.math.BigDecimal;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.TimeUnit;
import static com.panaderia.domain.Usuario.Rol.*;

/** Adaptador de las consultas públicas indicadas por el usuario. No emite comprobantes electrónicos. */
@Service @RequiredArgsConstructor
public class ConsultaSunatService {
    private final OperacionSoporte s;
    private final ObjectMapper json;
    private final HttpClient http=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(4)).followRedirects(HttpClient.Redirect.NEVER).build();
    public record Documento(String tipo,String documento,String nombre,String direccion,String departamento,String provincia,String distrito,String fuente) {}
    public record TipoCambio(LocalDate fecha,BigDecimal compra,BigDecimal venta,boolean publicadoHoy,String fuente) {}
    public Documento documento(String numero){
        s.permiso(CAJERO,COMPRADOR);
        if(numero==null||!numero.matches("(?:[0-9]{8}|[0-9]{11})"))throw new IllegalArgumentException("Ingrese DNI de 8 dígitos o RUC de 11 dígitos");
        boolean ruc=numero.length()==11;
        if(ruc&&!rucValido(numero))throw new IllegalArgumentException("El dígito de verificación del RUC no es válido");
        String fuente="https://ww1.sunat.gob.pe/ol-ti-itfisdenreg/itfisdenreg.htm?accion="+(ruc?"obtenerDatosRuc&nroRuc=":"obtenerDatosDni&numDocumento=")+numero;
        return interpretarDocumento(respuesta(fuente),numero,fuente,json);
    }
    public TipoCambio tipoCambio(){
        s.permiso(CAJERO,COMPRADOR);String fuente="https://www.sunat.gob.pe/a/txt/tipoCambio.txt";return interpretarCambio(respuesta(fuente),fuente);
    }
    private String respuesta(String url){
        var solicitud=HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(8)).header("Accept","application/json,text/plain").header("User-Agent","PanaderiaLocal/1.0").GET().build();
        var futuro=http.sendAsync(solicitud,HttpResponse.BodyHandlers.ofString(java.nio.charset.StandardCharsets.UTF_8));
        try{var r=futuro.get(9,TimeUnit.SECONDS);if(r.statusCode()!=200||r.body().length()>128_000)throw new ConsultaSunatException("SUNAT no devolvió una respuesta válida. Complete los datos manualmente.");return r.body();}
        catch(ConsultaSunatException e){throw e;}catch(InterruptedException e){futuro.cancel(true);Thread.currentThread().interrupt();throw new ConsultaSunatException("Consulta interrumpida. Complete los datos manualmente.");}
        catch(Exception e){futuro.cancel(true);throw new ConsultaSunatException("SUNAT no está disponible en este momento. Puede completar los datos manualmente.");}
    }
    static Documento interpretarDocumento(String texto,String numero,String fuente,ObjectMapper json){
        try{var raiz=json.readTree(texto);var lista=raiz.path("lista");if(!lista.isArray()||lista.isEmpty())throw new NoSuchElementException("SUNAT no encontró datos para el documento indicado");
            var dato=lista.get(0);boolean ruc=numero.length()==11;String nombre=dato.path(ruc?"apenomdenunciado":"nombresapellidos").asText("").trim().replaceAll("\\s+"," ");
            if(nombre.isBlank())throw new NoSuchElementException("SUNAT no encontró un nombre para el documento indicado");
            return new Documento(ruc?"RUC":"DNI",numero,nombre,dato.path("direstablecimiento").asText("").trim(),dato.path("desdepartamento").asText("").trim(),dato.path("desprovincia").asText("").trim(),dato.path("desdistrito").asText("").trim(),fuente);
        }catch(NoSuchElementException e){throw e;}catch(Exception e){throw new ConsultaSunatException("El formato de la respuesta de SUNAT cambió. Complete los datos manualmente.");}
    }
    static TipoCambio interpretarCambio(String texto,String fuente){
        try{String[] partes=texto.strip().split("\\|");LocalDate fecha=LocalDate.parse(partes[0],DateTimeFormatter.ofPattern("dd/MM/uuuu"));var compra=new BigDecimal(partes[1]);var venta=new BigDecimal(partes[2]);if(compra.signum()<=0||venta.signum()<=0)throw new IllegalArgumentException();
            return new TipoCambio(fecha,compra,venta,fecha.equals(LocalDate.now(ZoneId.of("America/Lima"))),fuente);
        }catch(Exception e){throw new ConsultaSunatException("SUNAT no devolvió un tipo de cambio válido");}
    }
    static boolean rucValido(String ruc){int[] pesos={5,4,3,2,7,6,5,4,3,2};int suma=0;for(int i=0;i<10;i++)suma+=(ruc.charAt(i)-'0')*pesos[i];int verificador=11-suma%11;verificador=verificador==10?0:verificador==11?1:verificador;return verificador==ruc.charAt(10)-'0';}
}
