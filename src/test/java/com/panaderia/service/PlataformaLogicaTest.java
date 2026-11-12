package com.panaderia.service;

import com.panaderia.domain.*;
import com.panaderia.exception.NegocioException;
import com.panaderia.repository.ModuloEmpresaRepository;
import org.junit.jupiter.api.*;
import org.mockito.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** Reglas de plataforma que no necesitan base de datos: estados, módulos, rutas y exportación segura. */
class PlataformaLogicaTest {
    @Mock ModuloEmpresaRepository repo;
    ModulosService modulos;
    Empresa empresa;

    @BeforeEach void preparar() {
        MockitoAnnotations.openMocks(this);
        modulos = new ModulosService(repo);
        empresa = new Empresa();
        empresa.setId(7L);
        when(repo.findByEmpresaId(7L)).thenReturn(List.of());
        when(repo.findByEmpresaIdAndModulo(eq(7L), any())).thenReturn(Optional.empty());
    }

    // ---- Ciclo de vida de la empresa ----
    @Test void soloLasEmpresasOperativasPermitenIngresar() {
        assertTrue(EstadoEmpresa.ACTIVA.isOperativa());
        assertTrue(EstadoEmpresa.SOLICITUD_DE_BAJA.isOperativa(), "en baja solicitada aún debe poder exportar sus datos");
        for (var e : List.of(EstadoEmpresa.PENDIENTE, EstadoEmpresa.SUSPENDIDA, EstadoEmpresa.DESACTIVADA, EstadoEmpresa.ARCHIVADA)) assertFalse(e.isOperativa(), e.name());
    }

    @Test void aplicarEstadoMantieneSincronizadoElIndicadorOperativo() {
        empresa.aplicarEstado(EstadoEmpresa.SUSPENDIDA, "Falta de pago");
        assertFalse(empresa.isEstado());
        assertEquals(EstadoEmpresa.SUSPENDIDA, empresa.getEstadoEmpresa());
        assertEquals("Falta de pago", empresa.getMotivoEstado());
        empresa.aplicarEstado(EstadoEmpresa.ACTIVA, null);
        assertTrue(empresa.isEstado());
    }

    @Test void empresaAnteriorSinEstadoDeCicloDeVidaSeDeduceDelIndicador() {
        var antigua = new Empresa();
        antigua.setEstadoEmpresa(null);
        antigua.setEstado(true);
        assertEquals(EstadoEmpresa.ACTIVA, antigua.getEstadoEmpresa());
        antigua.setEstado(false);
        assertEquals(EstadoEmpresa.DESACTIVADA, antigua.getEstadoEmpresa());
    }

    // ---- Módulos ----
    @Test void unModuloObligatorioNoSeDeshabilita() {
        var ex = assertThrows(NegocioException.class, () -> modulos.actualizar(empresa, Map.of(Modulo.USUARIOS, false)));
        assertTrue(ex.getMessage().contains("obligatorio"));
    }

    @Test void deshabilitarUnModuloRequeridoPorOtroSeRechaza() {
        var ex = assertThrows(NegocioException.class, () -> modulos.actualizar(empresa, Map.of(Modulo.TRIBUTACION, false)));
        assertTrue(ex.getMessage().contains("VENTAS"), "VENTAS requiere TRIBUTACION: " + ex.getMessage());
    }

    @Test void sePuedeDeshabilitarUnModuloSinDependientesYSeConservaElHistorial() {
        var cambios = modulos.actualizar(empresa, Map.of(Modulo.CLIENTES, false));
        assertEquals(List.of("CLIENTES deshabilitado"), cambios);
        var captura = ArgumentCaptor.forClass(ModuloEmpresa.class);
        verify(repo).save(captura.capture());
        assertFalse(captura.getValue().isActivo());
        assertEquals(Modulo.CLIENTES, captura.getValue().getModulo());
    }

    @Test void deshabilitarVariosModulosDependientesAlMismoTiempoEsValido() {
        var cambios = modulos.actualizar(empresa, Map.of(Modulo.FACTURACION, false, Modulo.DESCUENTOS, false, Modulo.VENTAS, false));
        assertEquals(3, cambios.size());
    }

    @Test void sinCambiosNoSeEscribeNada() {
        assertTrue(modulos.actualizar(empresa, Map.of(Modulo.CLIENTES, true)).isEmpty());
        verify(repo, never()).save(any());
    }

    @Test void unModuloObligatorioSiempreEstaHabilitadoAunqueExistaUnaFilaInactiva() {
        when(repo.existsByEmpresaIdAndModuloAndActivoFalse(7L, Modulo.CLIENTES)).thenReturn(true);
        assertFalse(modulos.habilitado(7L, Modulo.CLIENTES));
        assertTrue(modulos.habilitado(7L, Modulo.CONFIGURACION));
    }

    @Test void cadaRutaSeAsociaAlModuloCorrecto() {
        assertEquals(Modulo.CLIENTES, ModulosService.deRuta("/api/gestion/clientes/5"));
        assertEquals(Modulo.CLIENTES, ModulosService.deRuta("/gestion/api/clientes"));
        assertEquals(Modulo.CAJA, ModulosService.deRuta("/api/gestion/cajas/3/cerrar"));
        assertEquals(Modulo.FACTURACION, ModulosService.deRuta("/api/gestion/comprobantes"));
        assertEquals(Modulo.PEDIDOS, ModulosService.deRuta("/api/pedidos"));
        assertEquals(Modulo.PEDIDOS, ModulosService.deRuta("/pedidos/nuevo"));
        assertEquals(Modulo.INSUMOS, ModulosService.deRuta("/api/insumos"));
        assertNull(ModulosService.deRuta("/api/gestion/catalogos/productos"), "los catálogos de apoyo no dependen de un módulo opcional");
        assertNull(ModulosService.deRuta("/api/gestion/exportacion"), "exportar debe seguir disponible aunque se oculte un módulo");
        assertNull(ModulosService.deRuta("/api/superadmin/empresas"));
        assertNull(ModulosService.deRuta("/dashboard"));
    }

    // ---- Exportación segura ----
    @Test void elCsvNeutralizaFormulasYEscapaSeparadores() {
        var fila = new LinkedHashMap<String, Object>();
        fila.put("nombre", "=HYPERLINK(\"http://x\")");
        fila.put("nota", "pan; con \"comillas\"");
        fila.put("stock", -5);
        fila.put("vacio", null);
        var csv = ExportacionService.aCsv(new ExportacionService.Resultado("productos", List.of("nombre", "nota", "stock", "vacio"), List.of(fila)));
        assertTrue(csv.startsWith("﻿"), "BOM para que Excel lea UTF-8");
        var datos = csv.split("\r\n")[1];
        assertTrue(datos.startsWith("\"'=HYPERLINK(\"\"http://x\"\")\";"), datos);
        assertTrue(datos.contains("\"pan; con \"\"comillas\"\"\""), datos);
        assertTrue(datos.contains(";-5;"), "los números negativos no son fórmulas: " + datos);
        assertTrue(datos.endsWith(";"));
    }

    // ---- Credenciales temporales ----
    @Test void lasContrasenasTemporalesSonAleatoriasYLargas() {
        var vistas = new HashSet<String>();
        for (int i = 0; i < 50; i++) {
            var t = CuentaService.temporal();
            assertTrue(t.length() >= 24, t);
            assertTrue(vistas.add(t), "no debe repetirse");
        }
    }
}
