-- Ejecutar en MySQL Workbench. Solo lecturas; no modifica datos.
USE panaderia_verificacion;
SELECT TABLE_NAME FROM information_schema.TABLES WHERE TABLE_SCHEMA=DATABASE() ORDER BY TABLE_NAME;
SELECT TABLE_NAME,COLUMN_NAME,COLUMN_TYPE,IS_NULLABLE,COLUMN_KEY
FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() ORDER BY TABLE_NAME,ORDINAL_POSITION;
SELECT TABLE_NAME,COLUMN_NAME,REFERENCED_TABLE_NAME,REFERENCED_COLUMN_NAME
FROM information_schema.KEY_COLUMN_USAGE WHERE TABLE_SCHEMA=DATABASE() AND REFERENCED_TABLE_NAME IS NOT NULL;
SELECT id,empresa_id,codigo,nombre,stock,precio FROM producto WHERE codigo LIKE 'QA-%' ORDER BY id DESC;
SELECT id,empresa_id,codigo,nombre,stock_actual,costo_unitario FROM insumo WHERE codigo LIKE 'QA-%' ORDER BY id DESC;
SELECT c.id,c.empresa_id,p.nombre AS proveedor,c.estado,c.total,c.pagado,c.total-c.pagado AS saldo
FROM compra c JOIN proveedor p ON p.id=c.proveedor_id ORDER BY c.id DESC;
SELECT id,empresa_id,estado,subtotal,descuento,base_imponible,impuesto,total,pagado FROM venta ORDER BY id DESC;
SELECT id,empresa_id,estado,cantidad,conforme,defectuosa,finalizada FROM orden_produccion ORDER BY id DESC;
SELECT id,empresa_id,fondo_inicial,saldo_esperado,saldo_contado,diferencia,cierre FROM caja ORDER BY id DESC;
SELECT c.id,c.empresa_id,s.serie,c.numero,c.estado,c.total FROM comprobante c JOIN serie_comprobante s ON s.id=c.serie_id ORDER BY c.id DESC;
SELECT id,empresa_id,modulo,accion,registro_id,usuario,creado,detalle FROM auditoria ORDER BY id DESC LIMIT 100;
-- Invariantes: las tres consultas siguientes deben devolver cero filas.
SELECT id,codigo,stock FROM producto WHERE stock<0;
SELECT id,codigo,stock_actual FROM insumo WHERE stock_actual<0;
SELECT v.id FROM venta v JOIN cliente c ON c.id=v.cliente_id WHERE v.empresa_id<>c.empresa_id;
-- Conservación del proyecto original:
SELECT 'empresas' AS tipo,COUNT(*) AS cantidad FROM panaderia_db.empresa
UNION ALL SELECT 'usuarios',COUNT(*) FROM panaderia_db.usuarios
UNION ALL SELECT 'productos',COUNT(*) FROM panaderia_db.producto
UNION ALL SELECT 'insumos',COUNT(*) FROM panaderia_db.insumo;
