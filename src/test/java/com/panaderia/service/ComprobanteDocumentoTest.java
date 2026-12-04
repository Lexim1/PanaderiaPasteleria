package com.panaderia.service;

import com.panaderia.domain.*;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class ComprobanteDocumentoTest {
    @Test void importeEnLetrasConCentavosYApocope(){
        assertEquals("VEINTE CON 00/100 SOLES",ImporteLetras.soles(new BigDecimal("20.00")));
        assertEquals("CINCUENTA Y NUEVE CON 77/100 SOLES",ImporteLetras.soles(new BigDecimal("59.77")));
        assertEquals("VEINTIÚN CON 05/100 SOLES",ImporteLetras.soles(new BigDecimal("21.05")));
        assertEquals("CIEN CON 00/100 SOLES",ImporteLetras.soles(new BigDecimal("100")));
        assertEquals("UN MILLÓN MIL UN CON 01/100 SOLES",ImporteLetras.soles(new BigDecimal("1001001.01")));
    }
    @Test void consumidorFinalHasta700YDocumentoObligatorioSobreLimite(){
        assertDoesNotThrow(()->ComprobanteService.validarReceptor(SerieComprobante.Tipo.BOLETA,new BigDecimal("700"),null));
        assertThrows(IllegalArgumentException.class,()->ComprobanteService.validarReceptor(SerieComprobante.Tipo.BOLETA,new BigDecimal("700.01"),null));
        assertDoesNotThrow(()->ComprobanteService.validarReceptor(SerieComprobante.Tipo.BOLETA,new BigDecimal("700.01"),"12345678"));
    }
    @Test void facturaExigeRuc(){assertThrows(IllegalArgumentException.class,()->ComprobanteService.validarReceptor(SerieComprobante.Tipo.FACTURA,BigDecimal.TEN,"12345678"));}
    @Test void huellaDetectaCambiosYToleraEscalaDecimalPersistida(){
        var c=new Comprobante();var s=new SerieComprobante();s.setTipo(SerieComprobante.Tipo.BOLETA);s.setSerie("B001");c.setSerie(s);c.setTotal(BigDecimal.TEN);
        String h=ComprobanteService.huella(c);c.setTotal(new BigDecimal("10.00"));assertEquals(h,ComprobanteService.huella(c));
        c.setClienteNombre("Otro cliente");assertNotEquals(h,ComprobanteService.huella(c));
    }
    @Test void pdfContieneDetalleTotalYAdvierteAusenciaDeAceptacion()throws Exception{
        var lineas=new ArrayList<DocumentoComprobanteService.Linea>();
        for(int i=0;i<100;i++)lineas.add(new DocumentoComprobanteService.Linea("P"+i,"Pan de exposición con descripción extensa "+"integral ".repeat(15),"unidad",2,BigDecimal.TEN,new BigDecimal("20.00")));
        var d=new DocumentoComprobanteService.Documento(1L,2L,"BOLETA","B001-00000001",java.time.LocalDateTime.now(),"DEMO-LOCAL","Panadería de prueba","Mi negocio","Calle 123","Principal","Consumidor final",null,null,"cajero","EMITIDO_LOCAL",null,lineas,new BigDecimal("2000"),BigDecimal.ZERO,new BigDecimal("1694.92"),new BigDecimal("305.08"),new BigDecimal("2000"),"PEN","NO_ENVIADO",false,true,true,"abc","Documento interno. NO enviado a SUNAT; no tiene aceptación tributaria ni CDR.");
        byte[] bytes=ComprobantePdf.generar(d);
        try(var pdf=Loader.loadPDF(bytes)){
            assertTrue(pdf.getNumberOfPages()>1);String texto=new PDFTextStripper().getText(pdf);
            assertTrue(texto.contains("P99"));assertTrue(texto.contains("2000.00"));assertTrue(texto.contains("NO enviado a SUNAT"));assertTrue(texto.contains("Panadería"));
        }
    }
}
