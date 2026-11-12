-- Ejecutar con la base de datos activa de la aplicación seleccionada.
SELECT DATABASE() AS base;

SELECT 'recepciones' AS registro, COUNT(*) AS filas FROM recepcion_compra
UNION ALL SELECT 'planes', COUNT(*) FROM plan_produccion
UNION ALL SELECT 'órdenes', COUNT(*) FROM orden_produccion
UNION ALL SELECT 'lotes', COUNT(*) FROM lote_inventario
UNION ALL SELECT 'movimientos de almacén', COUNT(*) FROM movimiento_existencia
UNION ALL SELECT 'cajas', COUNT(*) FROM caja
UNION ALL SELECT 'ventas', COUNT(*) FROM venta;

-- Las cuatro consultas de diferencias deben devolver cero filas.
-- El saldo histórico sin almacén se compara tras su incorporación al inventario físico.
SELECT p.empresa_id, p.id AS producto, p.stock AS total_catalogo, s.total_almacenes
FROM producto p
JOIN (
    SELECT producto_id, SUM(cantidad) AS total_almacenes
    FROM existencia_almacen WHERE producto_id IS NOT NULL GROUP BY producto_id
) s ON s.producto_id = p.id
WHERE p.stock <> s.total_almacenes;

SELECT i.empresa_id, i.id AS insumo, i.stock_actual AS total_catalogo, s.total_almacenes
FROM insumo i
JOIN (
    SELECT insumo_id, SUM(cantidad) AS total_almacenes
    FROM existencia_almacen WHERE insumo_id IS NOT NULL GROUP BY insumo_id
) s ON s.insumo_id = i.id
WHERE i.stock_actual <> s.total_almacenes;

SELECT e.empresa_id, e.id AS existencia, e.cantidad, COALESCE(l.total_lotes, 0) AS total_lotes
FROM existencia_almacen e
LEFT JOIN producto p ON p.id = e.producto_id
LEFT JOIN insumo i ON i.id = e.insumo_id
LEFT JOIN (
    SELECT existencia_id, SUM(cantidad) AS total_lotes FROM lote_inventario GROUP BY existencia_id
) l ON l.existencia_id = e.id
WHERE (p.controla_lote = 1 OR i.controla_lote = 1) AND e.cantidad <> COALESCE(l.total_lotes, 0);

SELECT e.id AS existencia, e.empresa_id, a.empresa_id AS empresa_almacen
FROM existencia_almacen e
JOIN configuracion_operativa a ON a.id = e.almacen_id
LEFT JOIN producto p ON p.id = e.producto_id
LEFT JOIN insumo i ON i.id = e.insumo_id
WHERE e.empresa_id <> a.empresa_id OR e.empresa_id <> p.empresa_id OR e.empresa_id <> i.empresa_id;
