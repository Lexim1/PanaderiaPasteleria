package com.panaderia.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.panaderia.config.SecurityConfig;
import com.panaderia.security.*;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.*;
import org.springframework.mock.web.*;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class PanelSesionesSeguridadTest {
    @Configuration @EnableWebMvc @org.springframework.security.config.annotation.web.configuration.EnableWebSecurity @Import(SecurityConfig.class)
    static class Config {
        @Bean ObjectMapper mapper(){return new ObjectMapper();}
        @Bean UsuarioDetailsService usuarios(PasswordEncoder encoder){
            var servicio=mock(UsuarioDetailsService.class);
            String hash=encoder.encode("PruebaLocal2026!");
            when(servicio.loadUserByUsername(anyString())).thenAnswer(i->User.withUsername(i.getArgument(0,String.class)).password(hash).roles("CAJERO").build());
            return servicio;
        }
        @Bean AccesoService accesos(){return mock(AccesoService.class);}
        @Bean TokenService tokens(){var t=mock(TokenService.class);when(t.decoder()).thenReturn(mock(JwtDecoder.class));return t;}
        @Bean Ping ping(){return new Ping();}
    }
    @RestController static class Ping { @GetMapping("/gestion/ping") String ping(){return "ok";} }

    @Test void inicioNormalCsrfYExpiracionDeSesionFuncionan()throws Exception{
        try(var contexto=new AnnotationConfigWebApplicationContext()){
            contexto.setServletContext(new MockServletContext());contexto.register(Config.class);contexto.refresh();
            var mvc=MockMvcBuilders.webAppContextSetup(contexto).apply(springSecurity()).build();
            mvc.perform(post("/login").param("username","cajero").param("password","PruebaLocal2026!")).andExpect(status().isForbidden());
            var respuesta=mvc.perform(post("/login").with(csrf()).param("username","cajero").param("password","PruebaLocal2026!")).andExpect(status().is3xxRedirection()).andReturn();
            var sesion=(MockHttpSession)respuesta.getRequest().getSession(false);
            mvc.perform(get("/gestion/ping").session(sesion)).andExpect(status().isOk()).andExpect(content().string("ok"));
            new SesionesCuenta(contexto.getBean(SessionRegistry.class)).invalidarTrasConfirmar("cajero");
            mvc.perform(get("/gestion/ping").session(sesion)).andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/login?credencialesActualizadas"));
        }
    }
}
