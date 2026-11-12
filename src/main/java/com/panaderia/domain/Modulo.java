package com.panaderia.domain;

import java.util.Set;

/** Módulos funcionales de RNF-17. Los obligatorios no se pueden deshabilitar porque sostienen el acceso y la trazabilidad. */
public enum Modulo {
    CONFIGURACION(true), USUARIOS(true), CATALOGO(true), AUDITORIA(true),
    INSUMOS, RECETAS, COMPRAS, PROVEEDORES, INVENTARIO, CLIENTES, VENTAS, PEDIDOS, PLANIFICACION,
    PRODUCCION, CAJA, TRIBUTACION, FACTURACION, DESCUENTOS, DELIVERY, REPORTES;

    private final boolean obligatorio;

    Modulo() {
        this(false);
    }

    Modulo(boolean obligatorio) {
        this.obligatorio = obligatorio;
    }

    public boolean isObligatorio() {
        return obligatorio;
    }

    /** Módulos que deben estar habilitados para que este funcione. */
    public Set<Modulo> requiere() {
        return switch (this) {
            case RECETAS -> Set.of(INSUMOS);
            case PRODUCCION -> Set.of(RECETAS, INSUMOS);
            case PLANIFICACION -> Set.of(PRODUCCION);
            case COMPRAS -> Set.of(PROVEEDORES, INSUMOS);
            case FACTURACION -> Set.of(VENTAS, TRIBUTACION);
            case VENTAS -> Set.of(TRIBUTACION);
            case DESCUENTOS -> Set.of(VENTAS);
            case DELIVERY -> Set.of(PEDIDOS);
            default -> Set.of();
        };
    }
}
