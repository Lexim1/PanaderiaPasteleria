package com.panaderia.service;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.panaderia.exception.ConsultaSunatException;
import org.junit.jupiter.api.Test;
import java.util.NoSuchElementException;
import static org.junit.jupiter.api.Assertions.*;
class ConsultaSunatServiceTest {
    @Test void interpretaFormatoPublicoDeRuc(){var d=ConsultaSunatService.interpretarDocumento("{\"message\":\"success\",\"lista\":[{\"apenomdenunciado\":\" PANADERIA PRUEBA SAC  \",\"direstablecimiento\":\"AV. PRINCIPAL 10\"}]}","20100130204","SUNAT",new ObjectMapper());assertEquals("PANADERIA PRUEBA SAC",d.nombre());assertEquals("RUC",d.tipo());}
    @Test void noInventaDatosCuandoNoHayResultado(){assertThrows(NoSuchElementException.class,()->ConsultaSunatService.interpretarDocumento("{\"lista\":[]}","00000000","SUNAT",new ObjectMapper()));}
    @Test void validaRucAntesDeConsultar(){assertTrue(ConsultaSunatService.rucValido("20100130204"));assertFalse(ConsultaSunatService.rucValido("20100130205"));}
    @Test void tipoCambioConservaFechaYPrecision(){var d=ConsultaSunatService.interpretarCambio("03/12/2026|3.471|3.477|\n","SUNAT");assertEquals("3.471",d.compra().toPlainString());assertEquals("2026-12-03",d.fecha().toString());}
    @Test void rechazaHtmlEnLugarDeDatos(){assertThrows(ConsultaSunatException.class,()->ConsultaSunatService.interpretarCambio("<html>Sin servicio</html>","SUNAT"));}
}
