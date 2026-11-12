package com.panaderia.service;

import com.panaderia.domain.*;
import com.panaderia.exception.NegocioException;
import com.panaderia.repository.PedidoRepository;
import com.panaderia.repository.UsuarioRepository;
import com.panaderia.repository.VentaRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.*;
import java.time.*;
import java.util.*;
import java.util.stream.Collectors;

import static com.panaderia.domain.ConfiguracionOperativa.Tipo.*;
import static com.panaderia.domain.Usuario.Rol.PANADERO;
import static com.panaderia.domain.Usuario.Rol.PRODUCCION;
import static com.panaderia.service.ExistenciasService.Articulo;

@Service @RequiredArgsConstructor @Transactional(readOnly=true)
public class PlanificacionService {
    private static final int DIAS_HISTORICOS = 28;
    private static final int DIAS_MINIMOS_CON_VENTA = 7;
    private final OperacionSoporte s;
    private final ProduccionService produccion;
    private final PedidoRepository pedidos;
    private final VentaRepository ventas;
    private final UsuarioRepository usuarios;

    public record Item(@NotNull Long recetaId, @Positive @Max(100_000) int cantidad,
                       @NotNull Long trabajadorId, @NotNull Long equipoId) {}
    public record Entrada(@NotNull LocalDate fecha, @NotNull Long sucursalId, @NotNull Long turnoId,
                          @NotNull Long almacenOrigenId, @NotNull Long almacenDestinoId,
                          @NotEmpty @Size(max=100) List<@NotNull @Valid Item> lineas) {}
    public record Capacidad(String nombre, long requerido, long disponible) {}
    public record InsumoPlan(String nombre, String unidad, BigDecimal requerido, BigDecimal disponible) {}
    public record Evaluacion(List<Capacidad> personal, List<Capacidad> equipos, List<InsumoPlan> insumos,
                             List<String> alertas, BigDecimal costoEstimado) {}
    private record Calculo(PlanProduccion plan, List<DetallePlanProduccion> lineas, Evaluacion evaluacion) {}
    public record Demanda(Long recetaId, String producto, long pedidosConfirmados, long pendientesSinReserva,
                          Long promedio, BigDecimal disponible, long sugerido) {}
    public record Recomendacion(long diasConVenta, List<Demanda> productos) {}
    public record Opcion(Long id, String nombre, Long sucursalId) {}
    public record Datos(List<Opcion> sucursales, List<Opcion> turnos, List<Opcion> almacenes, List<Opcion> equipos,
                        List<Opcion> trabajadores, List<Opcion> recetas) {}

    public Datos datos() {
        s.permiso(PRODUCCION);
        var config = s.listar(ConfiguracionOperativa.class).stream().filter(RegistroEmpresa::isActivo).toList();
        var personal = usuarios.findByEmpresaId(s.ctx.empresaId()).stream()
                .filter(u -> u.isActivo() && (u.getRol() == PANADERO || u.getRol() == PRODUCCION))
                .map(u -> new Opcion(u.getId(), u.getUsername(), null)).toList();
        var recetas = s.listar(Receta.class).stream().filter(r -> r.isActivo() && r.getProducto().isActivo())
                .map(r -> new Opcion(r.getId(), r.getProducto().etiqueta() + " · v" + r.getNumeroVersion(), null)).toList();
        return new Datos(opciones(config, SUCURSAL), opciones(config, TURNO),
                opciones(s.existencias.almacenes(), ALMACEN), opciones(config, RECURSO), personal, recetas);
    }

    private static List<Opcion> opciones(List<ConfiguracionOperativa> datos, ConfiguracionOperativa.Tipo tipo) {
        return datos.stream().filter(x -> x.getTipo() == tipo).sorted(Comparator.comparing(ConfiguracionOperativa::getNombre))
                .map(c -> new Opcion(c.getId(), c.getNombre(), c.getSucursal() == null ? null : c.getSucursal().getId())).toList();
    }

    public Evaluacion revisar(Entrada datos, Long id) {
        s.permiso(PRODUCCION);
        return calcular(datos, id).evaluacion();
    }

    @Transactional
    public PlanProduccion guardar(Long id, Entrada datos) {
        s.iniciar(PRODUCCION);
        var calculo = calcular(datos, id);
        var cambios = calculo.plan();
        var plan = id == null ? new PlanProduccion() : s.bloquear(PlanProduccion.class, id);
        plan.setFecha(cambios.getFecha());
        plan.setSucursal(cambios.getSucursal());
        plan.setTurno(cambios.getTurno());
        plan.setAlmacenOrigen(cambios.getAlmacenOrigen());
        plan.setAlmacenDestino(cambios.getAlmacenDestino());
        if (plan.getId() == null) s.nuevo(plan);
        plan.getLineas().clear();
        for (var linea : calculo.lineas()) {
            linea.setEmpresa(plan.getEmpresa());
            linea.setPlan(plan);
            plan.getLineas().add(linea);
        }
        s.auditar("PLANIFICACION", id == null ? "CREAR" : "EDITAR", plan.getId(), "Borrador con " + plan.getLineas().size() + " líneas");
        return plan;
    }

    @Transactional
    public List<OrdenProduccion> aprobar(Long id) {
        s.iniciar(PRODUCCION);
        var plan = s.bloquear(PlanProduccion.class, id);
        if (plan.getEstado() != PlanProduccion.Estado.BORRADOR) throw new NegocioException("El plan ya está aprobado");
        var d = new Entrada(plan.getFecha(), plan.getSucursal().getId(), plan.getTurno().getId(),
                plan.getAlmacenOrigen().getId(), plan.getAlmacenDestino().getId(),
                plan.getLineas().stream().map(l -> new Item(l.getReceta().getId(), l.getCantidad(), l.getTrabajadorId(), l.getEquipo().getId())).toList());
        var calculo = calcular(d, id);
        if (!calculo.evaluacion().alertas().isEmpty())
            throw new NegocioException(String.join(" · ", calculo.evaluacion().alertas()));
        for (int i = 0; i < plan.getLineas().size(); i++)
            plan.getLineas().get(i).setMinutos(calculo.lineas().get(i).getMinutos());
        plan.setEstado(PlanProduccion.Estado.APROBADO);
        plan.setAprobadoEn(LocalDateTime.now());
        plan.setAprobadoPor(s.ctx.usuario().getUsername());
        var ordenes = plan.getLineas().stream().map(produccion::desdePlan).toList();
        s.auditar("PLANIFICACION", "APROBAR", id, "Órdenes generadas: " + ordenes.size());
        return ordenes;
    }

    public List<PlanProduccion> listar() {
        s.permiso(PRODUCCION);
        var planes = s.listar(PlanProduccion.class);
        planes.forEach(p -> {
            for (var linea : p.getLineas()) linea.getReceta().getIngredientes().size();
        });
        return planes;
    }

    private Calculo calcular(Entrada datos, Long id) {
        var sucursal = s.configuracion(datos.sucursalId(), SUCURSAL);
        var turno = s.configuracion(datos.turnoId(), TURNO);
        if (turno.getSucursal() == null || !turno.getSucursal().getId().equals(sucursal.getId()))
            throw new IllegalArgumentException("El turno debe pertenecer a la sucursal");
        var origen = s.existencias.almacen(datos.almacenOrigenId(), sucursal.getId());
        var destino = s.existencias.almacen(datos.almacenDestinoId(), sucursal.getId());
        if (datos.fecha().isBefore(LocalDate.now())) throw new IllegalArgumentException("La fecha de planificación ya pasó");
        var plan = id == null ? new PlanProduccion() : s.obtener(PlanProduccion.class, id);
        if (plan.getEstado() != PlanProduccion.Estado.BORRADOR) throw new NegocioException("El plan aprobado no se puede editar");
        var otrosPlanes = s.listar(PlanProduccion.class).stream()
                .filter(p -> !p.getId().equals(id) && p.getFecha().equals(datos.fecha())).toList();
        if (otrosPlanes.stream().anyMatch(p -> p.getSucursal().getId().equals(sucursal.getId())
                && p.getTurno().getId().equals(turno.getId())))
            throw new NegocioException("Ya existe un plan para la fecha, sucursal y turno. Abra ese plan.");
        long duracion = duracionTurno(turno);
        var lineas = new ArrayList<DetallePlanProduccion>();
        var personal = new LinkedHashMap<Long,Capacidad>();
        var equipos = new LinkedHashMap<Long,Capacidad>();
        var cantidades = new LinkedHashMap<Insumo,BigDecimal>();
        var alertas = new ArrayList<String>();
        for (var item : datos.lineas()) {
            var receta = s.obtener(Receta.class, item.recetaId());
            s.activo(receta);
            if (!receta.getProducto().isActivo()) throw new NegocioException("Producto inactivo: " + receta.getProducto().etiqueta());
            if (receta.getMinutos() <= 0) alertas.add("Configure la duración de " + receta.getProducto().etiqueta());
            var trabajador = produccion.trabajador(item.trabajadorId());
            var equipo = s.configuracion(item.equipoId(), RECURSO);
            if (equipo.getSucursal() == null || !equipo.getSucursal().getId().equals(sucursal.getId()))
                throw new IllegalArgumentException("El recurso debe pertenecer a la sucursal");
            var cantidad = BigDecimal.valueOf(item.cantidad());
            long tandas = cantidad.divide(receta.getRendimiento(), 0, RoundingMode.CEILING).longValueExact();
            long minutos = Math.multiplyExact(tandas, receta.getMinutos());
            var linea = new DetallePlanProduccion();
            linea.setReceta(receta);
            linea.setTrabajador(trabajador);
            linea.setEquipo(equipo);
            linea.setCantidad(item.cantidad());
            linea.setMinutos(minutos);
            lineas.add(linea);
            acumular(personal, trabajador.getId(), trabajador.getUsername(), minutos, duracion);
            acumular(equipos, equipo.getId(), equipo.getNombre(), minutos, duracion * Objects.requireNonNullElse(equipo.getCapacidadParalela(), 1));
            for (var ingrediente : receta.getIngredientes())
                cantidades.merge(ingrediente.getInsumo(), ProduccionService.consumo(ingrediente.getCantidad(), cantidad, receta.getRendimiento()), BigDecimal::add);
        }
        for (var otro : otrosPlanes) {
            if (otro.getEstado() != PlanProduccion.Estado.APROBADO || !seSolapan(turno, otro.getTurno())) continue;
            for (var linea : otro.getLineas()) {
                var trabajador = personal.get(linea.getTrabajadorId());
                if (trabajador != null) acumular(personal, linea.getTrabajadorId(), trabajador.nombre(), linea.getMinutos(), trabajador.disponible());
                var equipo = equipos.get(linea.getEquipo().getId());
                if (equipo != null) acumular(equipos, linea.getEquipo().getId(), equipo.nombre(), linea.getMinutos(), equipo.disponible());
            }
        }
        personal.values().forEach(c -> sobrecarga(c, alertas));
        equipos.values().forEach(c -> sobrecarga(c, alertas));
        var insumos = new ArrayList<InsumoPlan>();
        BigDecimal costo = BigDecimal.ZERO;
        for (var e : cantidades.entrySet()) {
            var i = e.getKey();
            var disponible = i.isActivo() ? s.existencias.disponible(Articulo.de(i), origen) : BigDecimal.ZERO;
            insumos.add(new InsumoPlan(i.getNombre(), i.getUnidadMedida(), e.getValue(), disponible));
            if (disponible.compareTo(e.getValue()) < 0) alertas.add("Insumo vigente insuficiente: " + i.getNombre());
            costo = costo.add(e.getValue().multiply(Objects.requireNonNullElse(i.getCostoUnitario(), BigDecimal.ZERO)));
        }
        // En revisión no se muta el borrador existente. Solo la operación guardar copia estos campos.
        var vistaPlan = new PlanProduccion();
        vistaPlan.setId(plan.getId());
        vistaPlan.setFecha(datos.fecha());
        vistaPlan.setSucursal(sucursal);
        vistaPlan.setTurno(turno);
        vistaPlan.setAlmacenOrigen(origen);
        vistaPlan.setAlmacenDestino(destino);
        var evaluacion = new Evaluacion(List.copyOf(personal.values()), List.copyOf(equipos.values()), insumos,
                alertas.stream().distinct().toList(), OperacionSoporte.dinero(costo));
        return new Calculo(vistaPlan, lineas, evaluacion);
    }

    private static void acumular(Map<Long,Capacidad> acumulado, Long id, String nombre, long minutos, long capacidad) {
        var actual = acumulado.get(id);
        acumulado.put(id, new Capacidad(nombre, (actual == null ? 0 : actual.requerido()) + minutos, capacidad));
    }

    private static void sobrecarga(Capacidad c, List<String> alertas) {
        if (c.requerido() > c.disponible())
            alertas.add("Sobrecarga de " + c.nombre() + ": " + c.requerido() + " de " + c.disponible() + " min");
    }

    private static long duracionTurno(ConfiguracionOperativa turno) {
        long segundos = Duration.between(turno.getHoraInicio(), turno.getHoraFin()).toSeconds();
        return (segundos < 0 ? segundos + 86_400 : segundos) / 60;
    }

    private static boolean seSolapan(ConfiguracionOperativa a, ConfiguracionOperativa b) {
        long inicioA = a.getHoraInicio().toSecondOfDay() / 60;
        long inicioB = b.getHoraInicio().toSecondOfDay() / 60;
        return inicioA < inicioB + duracionTurno(b) && inicioB < inicioA + duracionTurno(a);
    }

    public Recomendacion demanda(LocalDate fecha, Long sucursalId, Long almacenId) {
        s.permiso(PRODUCCION);
        s.configuracion(sucursalId, SUCURSAL);
        var almacen = s.existencias.almacen(almacenId, sucursalId);
        var empresa = s.ctx.empresaId();
        var desde = fecha.minusDays(DIAS_HISTORICOS).atStartOfDay();
        var hasta = fecha.atStartOfDay();
        long dias = ventas.diasConVenta(empresa, sucursalId, desde, hasta);
        var historico = dias < DIAS_MINIMOS_CON_VENTA ? Map.<Long,Long>of()
                : ventas.demanda(empresa, sucursalId, Venta.Estado.CONFIRMADA, desde, hasta).stream()
                .collect(Collectors.toMap(VentaRepository.CantidadProducto::getProductoId, VentaRepository.CantidadProducto::getCantidad));
        var confirmados = new HashMap<Long,Long>();
        var sinReserva = new HashMap<Long,Long>();
        for (var pedido : pedidos.findByEmpresaIdOrderByFechaCreacionDesc(empresa)) {
            if (pedido.getEstado() != Pedido.Estado.CONFIRMADO && pedido.getEstado() != Pedido.Estado.EN_PREPARACION) continue;
            if (pedido.getSucursal() != null && !pedido.getSucursal().getId().equals(sucursalId)) continue;
            if (pedido.getFechaEntrega() == null || pedido.getFechaEntrega().isAfter(fecha.atTime(LocalTime.MAX))) continue;
            for (var detalle : pedido.getDetalles()) {
                confirmados.merge(detalle.getProducto().getId(), (long)detalle.getCantidad(), Long::sum);
                if (Boolean.FALSE.equals(pedido.getReservaActiva())) sinReserva.merge(detalle.getProducto().getId(), (long)detalle.getCantidad(), Long::sum);
            }
        }
        var resultado = new ArrayList<Demanda>();
        for (var r : s.listar(Receta.class)) {
            var p = r.getProducto();
            if (!r.isActivo() || !p.isActivo()) continue;
            Long promedio = dias < DIAS_MINIMOS_CON_VENTA ? null
                    : (long)Math.ceil(historico.getOrDefault(p.getId(),0L) / (double)DIAS_HISTORICOS);
            var stock = s.existencias.disponible(Articulo.de(p), almacen);
            long pendiente = sinReserva.getOrDefault(p.getId(),0L);
            long sugerido = Math.max(0, pendiente + Objects.requireNonNullElse(promedio,0L) - stock.longValueExact());
            resultado.add(new Demanda(r.getId(), p.etiqueta(), confirmados.getOrDefault(p.getId(),0L), pendiente, promedio, stock, sugerido));
        }
        return new Recomendacion(dias, resultado);
    }
}
