package com.panaderia.service;

import com.panaderia.domain.*;
import com.panaderia.repository.PermisoUsuarioRepository;
import com.panaderia.repository.UsuarioRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;
import java.util.stream.Collectors;
import static com.panaderia.domain.Modulo.*;

@Service @RequiredArgsConstructor @Transactional(readOnly=true)
public class PermisosService {
    private final OperacionSoporte s;
    private final UsuarioRepository usuarios;
    private final PermisoUsuarioRepository permisos;

    public record Regla(@NotNull Modulo modulo, boolean consultar, boolean operar) {}
    public record Entrada(@NotNull @Size(max=20) List<@NotNull @Valid Regla> reglas) {}

    private static Set<Modulo> disponibles(Usuario.Rol rol) {
        return switch (rol) {
            case CAJERO -> EnumSet.of(CATALOGO, VENTAS, CAJA, CLIENTES, PEDIDOS, FACTURACION);
            case PANADERO -> EnumSet.of(CATALOGO, RECETAS, PRODUCCION);
            case PRODUCCION -> EnumSet.of(CATALOGO, INSUMOS, RECETAS, PRODUCCION, PLANIFICACION, INVENTARIO);
            case ALMACEN -> EnumSet.of(CATALOGO, INSUMOS, INVENTARIO, PROVEEDORES, COMPRAS);
            case COMPRADOR -> EnumSet.of(CATALOGO, INSUMOS, INVENTARIO, PROVEEDORES, COMPRAS);
            case REPARTIDOR -> EnumSet.of(DELIVERY);
            default -> Set.of();
        };
    }

    public boolean permite(Usuario usuario, Modulo modulo, boolean operar) {
        if (!disponibles(usuario.getRol()).contains(modulo)) return true;
        if (operar && !operacionDelRol(usuario.getRol(), modulo)) return false;
        return permisos.findByEmpresaIdAndUsuarioIdAndModulo(usuario.getEmpresa().getId(), usuario.getId(), modulo)
                .filter(p -> p.getRol() == usuario.getRol())
                .map(p -> p.isConsultar() && (!operar || p.isOperar())).orElse(true);
    }

    private static boolean operacionDelRol(Usuario.Rol rol, Modulo modulo) {
        return switch (rol) {
            case CAJERO -> modulo != CATALOGO;
            case PANADERO -> modulo == PRODUCCION;
            case PRODUCCION -> modulo != CATALOGO && modulo != INSUMOS;
            case ALMACEN -> modulo == INVENTARIO || modulo == COMPRAS;
            case COMPRADOR -> modulo == COMPRAS || modulo == PROVEEDORES;
            default -> true;
        };
    }

    public void exigir(Usuario usuario, Modulo modulo, boolean operar) {
        if (!permite(usuario, modulo, operar)) throw new AccessDeniedException("Permiso individual restringido");
    }

    public List<Regla> listar(Long usuarioId) {
        s.permiso();
        return reglas(trabajador(usuarioId));
    }

    @Transactional
    public List<Regla> actualizar(Long usuarioId, Entrada datos) {
        s.iniciar();
        var u = trabajador(usuarioId);
        var modulos = disponibles(u.getRol());
        var vistos = EnumSet.noneOf(Modulo.class);
        for (var r : datos.reglas()) {
            if (!modulos.contains(r.modulo()) || !vistos.add(r.modulo()))
                throw new IllegalArgumentException("Solo puede configurar módulos del rol actual, sin duplicados");
            if (r.operar() && !r.consultar()) throw new IllegalArgumentException("Operar requiere acceso de consulta");
            if (r.operar() && !operacionDelRol(u.getRol(), r.modulo()))
                throw new IllegalArgumentException("El rol solo puede consultar " + r.modulo());
            var permiso = permisos.findByEmpresaIdAndUsuarioIdAndModulo(s.ctx.empresaId(), usuarioId, r.modulo())
                    .orElseGet(PermisoUsuario::new);
            permiso.setEmpresa(u.getEmpresa());
            permiso.setUsuario(u);
            permiso.setRol(u.getRol());
            permiso.setModulo(r.modulo());
            permiso.setConsultar(r.consultar());
            permiso.setOperar(r.operar());
            permisos.save(permiso);
        }
        s.auditar("USUARIOS", "PERMISOS", u.getId(), datos.reglas().toString());
        return reglas(u);
    }

    private List<Regla> reglas(Usuario u) {
        var guardadas = permisos.findByEmpresaIdAndUsuarioIdAndRol(s.ctx.empresaId(), u.getId(), u.getRol())
                .stream().collect(Collectors.toMap(PermisoUsuario::getModulo, p -> p));
        return disponibles(u.getRol()).stream().sorted().map(m -> {
            var p = guardadas.get(m);
            return new Regla(m, p == null || p.isConsultar(), operacionDelRol(u.getRol(),m) && (p == null || p.isOperar()));
        }).toList();
    }

    private Usuario trabajador(Long id) {
        return usuarios.findById(id).filter(u -> u.getEmpresa() != null && u.getEmpresa().getId().equals(s.ctx.empresaId())
                        && !disponibles(u.getRol()).isEmpty())
                .orElseThrow(() -> new NoSuchElementException("Trabajador operativo no encontrado"));
    }
}
