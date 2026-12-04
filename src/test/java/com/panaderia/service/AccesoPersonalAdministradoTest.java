package com.panaderia.service;
import com.panaderia.config.CuentaVigenteConfig;
import com.panaderia.domain.*;
import com.panaderia.repository.UsuarioRepository;
import org.junit.jupiter.api.*;
import org.springframework.mock.web.*;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.handler.MappedInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class AccesoPersonalAdministradoTest {
 final UsuarioRepository usuarios=mock(UsuarioRepository.class);final ModulosService modulos=mock(ModulosService.class);final PermisosService permisos=mock(PermisosService.class);Usuario u; HandlerInterceptor interceptor;
 static class Registro extends InterceptorRegistry {List<Object> todos(){return super.getInterceptors();}}
 @BeforeEach void iniciar(){
  var e=new Empresa();e.setId(1L);e.setEstado(true);u=new Usuario();u.setEmpresa(e);u.setUsername("cajero");u.setRol(Usuario.Rol.CAJERO);u.setRequiereCorreo(true);
  when(usuarios.findByUsername("cajero")).thenReturn(Optional.of(u));when(modulos.habilitado(anyLong(),any())).thenReturn(true);when(permisos.permite(any(),any(),anyBoolean())).thenReturn(true);
  SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("cajero","",List.of()));
  var registro=new Registro();new CuentaVigenteConfig(usuarios,modulos,permisos).addInterceptors(registro);var objeto=registro.todos().get(0);interceptor=objeto instanceof MappedInterceptor mi?mi.getInterceptor():(HandlerInterceptor)objeto;
 }
 @AfterEach void limpiar(){SecurityContextHolder.clearContext();}
 @Test void personalSinCorreoPuedeTrabajarEnAmbasRutas()throws Exception{for(String uri:List.of("/gestion/api/cajas","/api/gestion/cajas")){var res=new MockHttpServletResponse();assertTrue(interceptor.preHandle(new MockHttpServletRequest("GET",uri),res,new Object()));}}
 @Test void claveTemporalAntiguaNoSeAceptaParaOperar()throws Exception{u.setCambioClavePendiente(true);var res=new MockHttpServletResponse();assertFalse(interceptor.preHandle(new MockHttpServletRequest("GET","/api/gestion/cajas"),res,new Object()));assertEquals(403,res.getStatus());assertTrue(res.getContentAsString().contains("Solicite al administrador"));}
 @Test void cuentaPendientePuedeConsultarComoResolverAcceso()throws Exception{u.setCambioClavePendiente(true);for(String uri:List.of("/gestion/api/cuenta","/api/gestion/cuenta","/cambiar-clave"))assertTrue(interceptor.preHandle(new MockHttpServletRequest("GET",uri),new MockHttpServletResponse(),new Object()));}
 @Test void adminConservaLaExigenciaDeCorreo()throws Exception{u.setRol(Usuario.Rol.ADMIN);var res=new MockHttpServletResponse();assertFalse(interceptor.preHandle(new MockHttpServletRequest("GET","/api/gestion/cajas"),res,new Object()));assertEquals(403,res.getStatus());}
 private String plantillaClave() throws Exception {
  try(var recurso=getClass().getResourceAsStream("/templates/clave.html")) {
   assertNotNull(recurso,"Instale primero el módulo panaderia-frontend");
   return new String(recurso.readAllBytes(),java.nio.charset.StandardCharsets.UTF_8);
  }
 }
 @Test void pantallaDelPersonalNoRenderizaFormulariosDeCambioNiCorreo()throws Exception{
  var engine=new org.thymeleaf.spring6.SpringTemplateEngine();engine.setTemplateResolver(new org.thymeleaf.templateresolver.StringTemplateResolver());
  var c=new org.thymeleaf.context.Context();c.setVariable("claveAdministrada",true);c.setVariable("_csrf",new org.springframework.security.web.csrf.DefaultCsrfToken("X-CSRF-TOKEN","_csrf","prueba"));
  String html=engine.process(plantillaClave(),c);
  assertTrue(html.contains("Acceso del personal"));assertFalse(html.contains("id=\"clave\""));assertFalse(html.contains("id=\"correo-form\""));
  c.setVariable("claveAdministrada",false);html=engine.process(plantillaClave(),c);assertTrue(html.contains("id=\"clave\""));assertTrue(html.contains("id=\"correo-form\""));
 }
}
