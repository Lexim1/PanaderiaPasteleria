package com.panaderia.service;

import com.panaderia.domain.*;
import com.panaderia.dto.OperacionDto.VentaItem;
import com.panaderia.exception.NegocioException;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.*;
import java.time.LocalDate;
import java.util.*;

@Service @RequiredArgsConstructor @Transactional(readOnly=true)
public class PromocionesService {
    private final OperacionSoporte s;
    private final PoliticaService politicas;
    private final ModulosService modulos;
    private final PermisosService permisos;
    public record Entrada(@NotBlank @Size(max=150) String nombre,@Pattern(regexp="[A-Za-z0-9_-]{3,40}") String codigoCupon,
                          @NotNull Promocion.Tipo tipo,@NotNull @Positive @Digits(integer=9,fraction=2) BigDecimal valor,
                          @NotNull LocalDate desde,@NotNull LocalDate hasta,Long productoId,@Size(max=255) String categoria,Long clienteId,
                          @NotNull @PositiveOrZero BigDecimal minimo,@Positive int cantidadMinima,@Positive Integer limiteUsos,
                          @Min(0) int prioridad,@NotBlank @Pattern(regexp="[1-7](,[1-7])*") String dias,boolean activo) {}
    public record Beneficio(Long id,String nombre,BigDecimal importe) {}
    public record Resultado(BigDecimal descuento,List<Beneficio> beneficios) {}
    public List<Promocion> listar(){s.permiso();return s.listar(Promocion.class);}
    @Transactional public Promocion guardar(Long id,Entrada d){
        s.iniciar();if(d.hasta().isBefore(d.desde()))throw new IllegalArgumentException("Vigencia inválida");
        if(d.tipo()==Promocion.Tipo.PORCENTAJE && d.valor().compareTo(new BigDecimal("100"))>=0)throw new IllegalArgumentException("Use un porcentaje menor que 100");
        var codigo=d.codigoCupon()==null?null:d.codigoCupon().toUpperCase(Locale.ROOT);
        if(codigo!=null && s.listar(Promocion.class).stream().anyMatch(p->!Objects.equals(p.getId(),id)&&codigo.equals(p.getCodigoCupon())))
            throw new NegocioException("Código de cupón existente");
        var p=id==null?new Promocion():s.bloquear(Promocion.class,id);
        if(d.limiteUsos()!=null && d.limiteUsos()<p.getUsos())throw new NegocioException("El límite no puede ser menor que los usos registrados");
        p.setNombre(d.nombre().trim());p.setCodigoCupon(codigo);p.setTipo(d.tipo());p.setValor(d.valor());p.setDesde(d.desde());p.setHasta(d.hasta());
        p.setProducto(d.productoId()==null?null:s.producto(d.productoId()));p.setCategoria(d.categoria()==null||d.categoria().isBlank()?null:d.categoria().trim());
        p.setCliente(d.clienteId()==null?null:s.obtener(Cliente.class,d.clienteId()));p.setMinimo(d.minimo());p.setCantidadMinima(d.cantidadMinima());
        p.setLimiteUsos(d.limiteUsos());p.setPrioridad(d.prioridad());p.setDias(d.dias());p.setActivo(d.activo());if(id==null)s.nuevo(p);
        s.auditar("DESCUENTOS",id==null?"CREAR":"EDITAR",p.getId(),p.getNombre());return p;
    }
    @Transactional public void desactivar(Long id){s.iniciar();var p=s.bloquear(Promocion.class,id);p.setActivo(false);s.auditar("DESCUENTOS","DESACTIVAR",id,p.getNombre());}

    public Resultado calcular(List<VentaItem> items,Long clienteId,String cupon,BigDecimal manual){
        if(manual==null||manual.signum()<0)throw new IllegalArgumentException("Descuento inválido");
        if(manual.signum()>0)s.permiso();
        var productos=new LinkedHashMap<Long,Producto>();var importes=new LinkedHashMap<Long,BigDecimal>();var cantidades=new HashMap<Long,Integer>();
        for(var i:items){var p=s.productos.findById(i.productoId()).filter(x->x.getEmpresa().getId().equals(s.ctx.empresaId())).orElseThrow(()->new NoSuchElementException("Producto no encontrado"));
            productos.put(p.getId(),p);importes.merge(p.getId(),p.getPrecio().multiply(BigDecimal.valueOf(i.cantidad())),BigDecimal::add);cantidades.merge(p.getId(),i.cantidad(),Integer::sum);}
        var subtotal=importes.values().stream().reduce(BigDecimal.ZERO,BigDecimal::add);
        if(manual.compareTo(subtotal)>=0)throw new IllegalArgumentException("El descuento debe ser menor que el subtotal");
        boolean habilitado=modulos.habilitado(s.ctx.empresaId(),Modulo.DESCUENTOS);
        if(cupon!=null&&!cupon.isBlank()&&(!habilitado||!permisos.permite(s.ctx.usuario(),Modulo.DESCUENTOS,false)))throw new NegocioException("Cupones no habilitados");
        if(!habilitado)return new Resultado(manual,List.of());
        String codigo=cupon==null||cupon.isBlank()?null:cupon.trim().toUpperCase(Locale.ROOT);
        var hoy=LocalDate.now();var politica=politicas.actual();var orden=Arrays.asList(politica.getPrioridadDescuentos().split(","));
        var elegibles=s.listar(Promocion.class).stream().filter(Promocion::isActivo)
                .filter(p->!hoy.isBefore(p.getDesde())&&!hoy.isAfter(p.getHasta()))
                .filter(p->p.getLimiteUsos()==null||p.getUsos()<p.getLimiteUsos())
                .filter(p->Arrays.asList(p.getDias().split(",")).contains(""+hoy.getDayOfWeek().getValue()))
                .filter(p->p.getCliente()==null||Objects.equals(p.getCliente().getId(),clienteId))
                .filter(p->p.getCodigoCupon()==null||p.getCodigoCupon().equals(codigo))
                .filter(p->subtotal.compareTo(p.getMinimo())>=0)
                .filter(p->cantidades.entrySet().stream().filter(e->aplica(p,productos.get(e.getKey()))).mapToInt(Map.Entry::getValue).sum()>=p.getCantidadMinima())
                .sorted(Comparator.comparingInt((Promocion p)->orden.indexOf(grupo(p))).thenComparingInt(Promocion::getPrioridad).thenComparing(Promocion::getId)).toList();
        if(codigo!=null&&elegibles.stream().noneMatch(p->codigo.equals(p.getCodigoCupon())))throw new NegocioException("Cupón inexistente, vencido, agotado o no aplicable al carrito y cliente");
        var beneficios=new ArrayList<Beneficio>();BigDecimal acumulado=BigDecimal.ZERO;
        // Un descuento manual participa en el orden configurado y exige permiso ADMIN.
        var pasos=new ArrayList<String>();for(String g:orden){if(g.equals("GENERAL")&&manual.signum()>0)pasos.add("MANUAL");for(var p:elegibles)if(grupo(p).equals(g))pasos.add(p.getId().toString());}
        for(var paso:pasos){
            BigDecimal importe;Promocion p=null;
            if(paso.equals("MANUAL"))importe=manual;
            else{long id=Long.parseLong(paso);p=elegibles.stream().filter(x->x.getId()==id).findFirst().orElseThrow();final var promo=p;
                var base=importes.entrySet().stream().filter(e->aplica(promo,productos.get(e.getKey()))).map(Map.Entry::getValue).reduce(BigDecimal.ZERO,BigDecimal::add);
                importe=p.getTipo()==Promocion.Tipo.PORCENTAJE?base.multiply(p.getValor()).divide(new BigDecimal("100"),2,RoundingMode.HALF_UP):p.getValor().min(base);}
            importe=importe.min(subtotal.subtract(acumulado).subtract(new BigDecimal("0.01"))).max(BigDecimal.ZERO).setScale(2,RoundingMode.HALF_UP);
            if(importe.signum()==0)continue;acumulado=acumulado.add(importe);
            if(p!=null)beneficios.add(new Beneficio(p.getId(),p.getNombre(),importe));
            if(!politica.isAcumularDescuentos())break;
        }
        return new Resultado(acumulado,List.copyOf(beneficios));
    }
    private static String grupo(Promocion p){return p.getCodigoCupon()!=null?"CUPON":p.getProducto()!=null||p.getCategoria()!=null?"PRODUCTO":"PROMOCION";}
    private static boolean aplica(Promocion p,Producto producto){return(p.getProducto()==null||p.getProducto().getId().equals(producto.getId()))&&(p.getCategoria()==null||p.getCategoria().equalsIgnoreCase(producto.getCategoria()));}
    @Transactional public void registrar(Venta v,Resultado resultado){for(var b:resultado.beneficios()){var p=s.bloquear(Promocion.class,b.id());p.setUsos(Math.addExact(p.getUsos(),1));var uso=new BeneficioVenta();uso.setVenta(v);uso.setPromocion(p);uso.setImporte(b.importe());s.nuevo(uso);}}
}
