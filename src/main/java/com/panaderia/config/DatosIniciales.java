package com.panaderia.config;
import com.panaderia.domain.*;import com.panaderia.repository.*;import org.springframework.boot.CommandLineRunner;import org.springframework.context.annotation.*;import org.springframework.security.crypto.password.PasswordEncoder;import java.math.BigDecimal;
@Configuration @org.springframework.boot.autoconfigure.condition.ConditionalOnProperty(name="app.demo-data",havingValue="true") public class DatosIniciales{
 @Bean CommandLineRunner iniciar(EmpresaRepository empresas,UsuarioRepository usuarios,ProductoRepository productos,InsumoRepository insumos,PasswordEncoder encoder){return args->{
 String[] nombres={"Pan francés","Pan integral","Croissant","Empanada","Torta de chocolate","Torta de vainilla","Alfajor","Galletas","Brownie","Café","Jugo de naranja","Pan de queso"};
 for(int n=1;n<=2;n++){final int numeroEmpresa=n;String ruc="2010000000"+n;Empresa e=empresas.findAll().stream().filter(x->x.getRuc().equals(ruc)).findFirst().orElseGet(()->{Empresa x=new Empresa();x.setRuc(ruc);x.setRazonSocial("Panadería Demo "+numeroEmpresa);x.setEstado(true);return empresas.save(x);});
 for(String rol:new String[]{"admin","cajero"}){String username=rol+n;if(usuarios.findByUsername(username).isEmpty()){Usuario u=new Usuario();u.setEmpresa(e);u.setUsername(username);u.setPassword(encoder.encode(rol.equals("admin")?"admin123":"cajero"+n+"123"));u.setNombres(rol.toUpperCase());u.setApellidos("Demo");u.setRol(rol.equals("admin")?Usuario.Rol.ADMIN:Usuario.Rol.CAJERO);u.setActivo(true);usuarios.save(u);}}
 for(int i=0;i<nombres.length;i++){String codigo="P"+n+String.format("%02d",i+1);if(!productos.existsByEmpresaIdAndCodigoIgnoreCase(e.getId(),codigo)){Producto p=new Producto();p.setEmpresa(e);p.setCodigo(codigo);p.setNombre(nombres[i]);p.setCategoria(i<4?"Panadería":i<9?"Pastelería":"Bebidas");p.setUnidadVenta("unidad");p.setPrecio(BigDecimal.valueOf(1.5+i));p.setStock(40);p.setActivo(true);productos.save(p);}}
 String[] insumoNombres={"Harina","Azúcar","Sal","Levadura","Mantequilla","Leche","Huevos","Chocolate","Aceite","Esencia de vainilla"};String[] unidades={"kg","kg","kg","g","kg","l","unidad","kg","l","ml"};
 for(int i=0;i<insumoNombres.length;i++){String codigo="I"+n+String.format("%02d",i+1);if(!insumos.existsByEmpresaIdAndCodigoIgnoreCase(e.getId(),codigo)){Insumo x=new Insumo();x.setEmpresa(e);x.setCodigo(codigo);x.setNombre(insumoNombres[i]);x.setUnidadMedida(unidades[i]);x.setStockActual(BigDecimal.valueOf(i==0?3:25));x.setStockMinimo(BigDecimal.valueOf(i==0?5:4));x.setActivo(true);insumos.save(x);}}
 }
 };}
}
