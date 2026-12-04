package com.panaderia.service;

import com.panaderia.domain.*;
import com.panaderia.dto.PlataformaDto.*;
import com.panaderia.dto.OperacionDto.*;
import com.panaderia.repository.*;
import com.panaderia.exception.NegocioException;
import org.junit.jupiter.api.*;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ClavesAdministradasTest {
    final EmpresaContexto ctx=mock(EmpresaContexto.class);
    final OperacionSoporte soporte=mock(OperacionSoporte.class);
    final UsuarioRepository usuarios=mock(UsuarioRepository.class);
    final TokenSeguridadRepository tokens=mock(TokenSeguridadRepository.class);
    final ServicioCorreo correo=mock(ServicioCorreo.class);
    final SesionesCuenta sesiones=mock(SesionesCuenta.class);
    final AccesoService accesos=mock(AccesoService.class);
    final BCryptPasswordEncoder encoder=new BCryptPasswordEncoder(4);
    final CuentaService cuenta=new CuentaService(ctx,soporte,usuarios,mock(EmpresaRepository.class),tokens,mock(SolicitudBajaRepository.class),encoder,correo,accesos,mock(AuditoriaGlobalService.class),sesiones);
    Empresa empresa; Usuario admin,personal;
    @BeforeEach void preparar(){
        empresa=new Empresa();empresa.setId(1L);empresa.setEstado(true);
        admin=usuario(1L,Usuario.Rol.ADMIN,empresa);personal=usuario(2L,Usuario.Rol.CAJERO,empresa);
        when(ctx.usuario()).thenReturn(admin);when(ctx.empresaId()).thenReturn(1L);
        when(usuarios.findById(2L)).thenReturn(Optional.of(personal));
    }
    static Usuario usuario(Long id,Usuario.Rol rol,Empresa e){var u=new Usuario();u.setId(id);u.setEmpresa(e);u.setRol(rol);u.setUsername("usuario"+id);u.setPassword("hashAnterior");return u;}
    @Test void soloPersonalTieneClaveAdministrada(){
        for(var rol:Usuario.Rol.values())assertEquals(rol!=Usuario.Rol.ADMIN&&rol!=Usuario.Rol.SUPERADMIN,usuario(3L,rol,empresa).claveAdministrada());
    }
    @Test void adminDefineClaveFinalHasheadaSinCorreoNiDevolverla(){
        personal.setCambioClavePendiente(true);personal.setRequiereCorreo(true);personal.setIntentosFallidos(4);
        var r=cuenta.restablecerClave(2L,new ClaveAdministradaEntrada("AccesoPrueba2026!","AccesoPrueba2026!"));
        assertTrue(encoder.matches("AccesoPrueba2026!",personal.getPassword()));assertFalse(personal.isCambioClavePendiente());assertFalse(personal.isRequiereCorreo());assertEquals(0,personal.getIntentosFallidos());
        assertNotNull(personal.getClaveActualizadaEn());assertFalse(r.containsKey("claveTemporal"));assertFalse(r.toString().contains("AccesoPrueba2026!"));
        verify(tokens).invalidar(2L,TokenSeguridad.Tipo.RECUPERAR_CLAVE);verify(tokens).invalidar(2L,TokenSeguridad.Tipo.VERIFICAR_CORREO);verify(sesiones).invalidarTrasConfirmar(personal.getUsername());verifyNoInteractions(correo);
    }
    @Test void clavesDistintasNoCambianCredenciales(){assertThrows(IllegalArgumentException.class,()->cuenta.restablecerClave(2L,new ClaveAdministradaEntrada("AccesoPrueba2026!","OtroAcceso2026!")));assertEquals("hashAnterior",personal.getPassword());verifyNoInteractions(sesiones);}
    @Test void noAdmiteCuerpoVacioParaPersonal(){assertThrows(IllegalArgumentException.class,()->cuenta.restablecerClave(2L));assertEquals("hashAnterior",personal.getPassword());}
    @Test void personalNoPuedeRestablecerNiSuplantarAlAdmin(){when(ctx.usuario()).thenReturn(personal);assertThrows(AccessDeniedException.class,()->cuenta.restablecerClave(2L,new ClaveAdministradaEntrada("AccesoPrueba2026!","AccesoPrueba2026!")));}
    @Test void adminNoPuedeCambiarOtraEmpresa(){var otra=new Empresa();otra.setId(9L);personal.setEmpresa(otra);assertThrows(NoSuchElementException.class,()->cuenta.restablecerClave(2L,new ClaveAdministradaEntrada("AccesoPrueba2026!","AccesoPrueba2026!")));assertEquals("hashAnterior",personal.getPassword());}
    @Test void noRestablecePrincipalNiCuentaPropia(){personal.setPrincipal(true);assertThrows(NegocioException.class,()->cuenta.restablecerClave(2L));personal.setPrincipal(false);when(ctx.usuario()).thenReturn(personal);personal.setRol(Usuario.Rol.ADMIN);assertThrows(NegocioException.class,()->cuenta.restablecerClave(2L));}
    @Test void otroAdminConservaSuClaveTemporal(){personal.setRol(Usuario.Rol.ADMIN);var r=cuenta.restablecerClave(2L);assertTrue(personal.isCambioClavePendiente());assertTrue(encoder.matches((String)r.get("claveTemporal"),personal.getPassword()));}
    @Test void personalNoPuedeRecuperarAunqueTengaCorreoVerificado(){
        when(usuarios.findByCorreoRecuperacionIgnoreCaseAndCorreoVerificadoTrue("persona@example.test")).thenReturn(List.of(personal));
        var r=cuenta.iniciarRecuperacion(new RecuperarEntrada("persona@example.test"));
        assertTrue(r.containsKey("mensaje"));verifyNoInteractions(correo,tokens);
        assertThrows(NegocioException.class,()->cuenta.confirmarRecuperacion(new RecuperarConfirmar("persona@example.test","123456","AccesoPrueba2026!")));
    }
    @Test void personalNoPuedeVerificarCorreoNiCambiarSuClavePorApi(){
        when(ctx.usuario()).thenReturn(personal);ReflectionTestUtils.setField(soporte,"ctx",ctx);
        assertThrows(AccessDeniedException.class,()->cuenta.solicitarVerificacionCorreo(new CorreoEntrada("persona@example.test")));
        var maestros=new MaestrosService(soporte,usuarios,encoder,accesos,mock(ModulosService.class),mock(CatalogosMaestrosService.class));
        assertThrows(AccessDeniedException.class,()->maestros.cambiarClave(new ClaveEntrada("Anterior2026!","NuevaPrueba2026!")));
    }
    @Test void estadoDelPersonalNoExigeCorreoAntiguo(){when(ctx.usuario()).thenReturn(personal);personal.setRequiereCorreo(true);var r=cuenta.estadoCuenta();assertEquals(true,r.get("claveAdministrada"));assertEquals(false,r.get("requiereCorreo"));}
    @Test void altaPersonalUsaClaveDelAdminYNoUnaTemporal(){
        ReflectionTestUtils.setField(soporte,"ctx",ctx);when(usuarios.save(any())).thenAnswer(i->{Usuario u=i.getArgument(0);u.setId(3L);return u;});
        var maestros=new MaestrosService(soporte,usuarios,encoder,accesos,mock(ModulosService.class),mock(CatalogosMaestrosService.class));
        var r=maestros.usuario(null,new UsuarioEntrada("nuevo.cajero","Nuevo","Cajero",Usuario.Rol.CAJERO,true,"AccesoPrueba2026!","AccesoPrueba2026!"));
        var cap=org.mockito.ArgumentCaptor.forClass(Usuario.class);verify(usuarios).save(cap.capture());assertTrue(encoder.matches("AccesoPrueba2026!",cap.getValue().getPassword()));assertFalse(cap.getValue().isCambioClavePendiente());assertFalse(r.containsKey("claveTemporal"));
    }
    @Test void bcryptRechazaTextoQueSupera72Bytes(){assertThrows(IllegalArgumentException.class,()->CuentaService.validarClaveAdministrada("ñ".repeat(40),"ñ".repeat(40)));}
}
