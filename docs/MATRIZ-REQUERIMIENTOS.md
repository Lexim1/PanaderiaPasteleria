# Matriz de cobertura funcional

Evaluación de cobertura del código: **100/125 implementados (80.0 %)**, 9 parciales y 16 pendientes. Los parciales no suman al porcentaje. La evidencia de pruebas documenta los flujos verificados en esta revisión.

| RF | Requerimiento | Estado | Alcance y límite |
|---|---|---|---|
| RF-PL-01 | Registrar empresa | Implementado | SUPERADMIN registra empresa; RUC único, id único, estado inicial ACTIVA o PENDIENTE (app.empresa.estado-inicial). |
| RF-PL-02 | Gestionar estado de empresa | Implementado | Activar, suspender o desactivar con motivo; los usuarios pierden el acceso en la siguiente solicitud; historial intacto; auditado. |
| RF-PL-03 | Habilitar módulos por empresa | Implementado | 20 módulos por empresa; obligatorios y dependencias validados; módulo oculto responde 403 y conserva sus datos. |
| RF-PL-04 | Consultar auditoría global | Implementado | Auditoría global inmutable (entidad @Immutable, sin operaciones de edición) con filtros por empresa, categoría, acción y fechas. |
| RF-PL-05 | Solicitar baja del servicio | Implementado | Solo el administrador principal, con contraseña y confirmación explícita; muestra consecuencias; estado SOLICITUD_DE_BAJA; auditado. |
| RF-PL-06 | Exportar datos antes de la baja | Implementado | Exportación en CSV o JSON de 10 tipos de datos, solo ADMIN, auditada; no incluye usuarios ni credenciales. |
| RF-PL-07 | Procesar baja de empresa | Implementado | SUPERADMIN procesa a SUSPENDIDA o ARCHIVADA; accesos bloqueados; datos conservados por archivado lógico. No existen catálogo público, notificaciones ni integraciones que deshabilitar todavía. |
| RF-PL-08 | Reactivar empresa archivada | Implementado | Reactiva solo empresas ARCHIVADAS; con la política activa renueva credenciales del principal y deja inactivo al resto del personal hasta reautorizarlo. |
| RF-AL-01 | Crear cuenta inicial del administrador | Implementado | Cuenta ADMIN principal con contraseña aleatoria (solo hash) y CAMBIO_DE_CLAVE_PENDIENTE; impide el rol SUPERADMIN; requiere empresa ACTIVA. |
| RF-AL-02 | Entregar instrucciones de acceso inicial | Implementado | Contraseña temporal mostrada una sola vez en la respuesta. El correo de instrucciones es simulado (registro en consola): no hay SMTP ni se agregó dependencia. |
| RF-AL-03 | Obligar cambio de contraseña | Implementado | Contraseña temporal de personal: bloqueo de operaciones hasta cambio, hash BCrypt e invalidación de clave anterior. |
| RF-AL-04 | Registrar correo de recuperación | Implementado | Código de 6 dígitos (hash, vence en 15 min, 5 intentos); el correo solo se activa al verificarlo; bloquea módulos hasta verificar. Envío simulado en consola. |
| RF-AL-05 | Recuperar contraseña | Implementado | Código de un solo uso; respuesta idéntica exista o no el correo; límite de 5 códigos por hora. Envío simulado en consola. |
| RF-AL-06 | Configurar empresa | Implementado | Asistente con pendientes y acceso directo; entra al panel sin configuración completa; omite módulos deshabilitados; las ventas indican qué configuración falta. |
| RF-CF-01 | Configurar datos comerciales | Implementado | Datos comerciales editables por ADMIN de la empresa. |
| RF-CF-02 | Registrar sucursal | Implementado | CRUD lógico de sucursales con nombre, estado y dirección opcional. |
| RF-CF-03 | Registrar almacén | Implementado | Registro de almacenes vinculados a sucursal propia. Existencias por almacén pendientes (RF-IN-07). |
| RF-CF-04 | Registrar unidad de medida | Implementado | CRUD de unidades con abreviatura, clase y estado. |
| RF-CF-05 | Configurar turnos | Implementado | Turnos con horarios y sucursal; admite turnos nocturnos. |
| RF-CF-06 | Configurar medios de pago | Parcial | Medios de pago habilitados; referencia condicional; efectivo y digital. Venta al crédito pendiente (RF-VE-07). Falta medio crédito integrado a cuentas por cobrar. |
| RF-US-01 | Registrar personal | Implementado | Personal de empresa con contraseña temporal aleatoria mostrada una vez; sin almacenamiento en texto plano. |
| RF-US-02 | Asignar rol al personal | Implementado | Roles ADMIN, CAJERO, PRODUCCION, PANADERO, ALMACEN, COMPRADOR y REPARTIDOR; permisos de servidor. |
| RF-US-03 | Configurar permisos | Implementado | Personal → Permisos permite consulta y operación por usuario dentro de su rol. Se valida en el servidor y en el menú. |
| RF-US-04 | Cambiar estado de trabajador | Implementado | Desactivación lógica; sesiones consultan estado vigente antes de operar. |
| RF-US-05 | Consultar historial de accesos | Implementado | Historial de ingresos, fallos, bloqueos (5 intentos, 15 min), cierres de sesión y cambios o recuperaciones de clave, por empresa. |
| RF-PR-01 | Registrar producto | Implementado | Catálogo visual con código, categoría vinculada, descripción, foto, alérgenos y presentaciones con precio y stock propios. |
| RF-PR-02 | Registrar categoría | Implementado | Categorías configurables. El catálogo previo conserva su categoría textual. |
| RF-PR-03 | Configurar precio | Implementado | Precio vigente, historial de modificaciones nuevas y motivo obligatorio al cambiar precio; ventas guardan precio aplicado. |
| RF-PR-04 | Configurar vida útil | Implementado | Vida útil opcional en días. No implica implementación de lotes. |
| RF-IS-01 | Registrar insumo | Implementado | CRUD de insumos con unidad y baja lógica. |
| RF-IS-02 | Configurar control de lote | Implementado | Control por lote y vencimiento por artículo. Se configura con existencia cero para mantener la trazabilidad. |
| RF-IS-03 | Configurar stock mínimo | Implementado | Mínimo de stock y señalización de faltantes. |
| RF-IS-04 | Configurar conversiones de unidad | Implementado | Conversiones entre unidades de misma clase con factor positivo y calculadora. |
| RF-RE-01 | Registrar receta | Implementado | Receta por producto, rendimiento e ingredientes en unidad de inventario. |
| RF-RE-02 | Registrar versión de receta | Implementado | Edición genera versión nueva; órdenes conservan versión utilizada. |
| RF-RE-03 | Escalar receta | Implementado | Escalado por rendimiento con precisión de tres decimales. |
| RF-RE-04 | Calcular costo de receta | Implementado | Costeo estimado con costo promedio de recepción de insumos. |
| RF-RE-05 | Registrar tiempos y recursos | Implementado | Tiempo, procedimiento y recursos registrados en receta; planificación de capacidad pendiente. |
| RF-PV-01 | Registrar proveedor | Implementado | Registro con tipo/documento y nombre; unicidad por empresa. |
| RF-PV-02 | Actualizar proveedor | Implementado | Edición de datos y condición de pago. |
| RF-PV-03 | Desactivar proveedor | Implementado | Desactivación sin borrar compras ni pagos. |
| RF-PV-04 | Consultar historial de compras | Implementado | Historial de compras, detalles, recepción, total y pagado por proveedor. |
| RF-CO-01 | Registrar solicitud de compra | Implementado | Solicitud de compra editable antes de ordenar. |
| RF-CO-02 | Registrar orden de compra | Implementado | Aprobación a orden de compra; referencias e importes calculados. |
| RF-CO-03 | Registrar recepción de compra | Implementado | Recepciones totales o parciales por almacén. Solo lo aceptado ingresa a stock y al saldo por pagar. Guarda rechazos, motivos y lotes. |
| RF-CO-04 | Registrar cuenta por pagar | Implementado | Saldo por pagar según las cantidades aceptadas menos pagos. Conserva la condición de pago del proveedor. |
| RF-CO-05 | Registrar pago a proveedor | Implementado | Pagos parciales al proveedor, validación de saldo y medio. |
| RF-IN-01 | Registrar movimiento de inventario | Parcial | Movimientos físicos de entradas, salidas, reservas, consumos, ajustes, traslados, mermas y devoluciones por anulación. La devolución comercial parcial sigue pendiente. |
| RF-IN-02 | Consultar existencias | Implementado | Consulta por empresa, sucursal, almacén y artículo. Distingue saldo físico de saldo vigente. |
| RF-IN-03 | Controlar lote y vencimiento | Implementado | El lote se exige al ingresar un artículo controlado. Consulta de fechas, saldos y lotes vencidos. |
| RF-IN-04 | Alertar stock mínimo | Implementado | Alertas visuales de mínimos de insumos. |
| RF-IN-05 | Realizar inventario físico | Implementado | Conteo físico por artículo mediante ajuste a stock contado, con motivo y registro. Sin jornada masiva de inventario. |
| RF-IN-06 | Ajustar existencias | Implementado | Ajuste de insumos y productos con permisos y motivo; admite stock cero. |
| RF-IN-07 | Transferir inventario | Implementado | Traslado transaccional entre dos almacenes de la misma empresa, con motivo y conservación de lote. |
| RF-IN-08 | Aplicar FEFO | Parcial | El consumo y la venta sugieren y aplican el lote vigente con vencimiento más próximo para artículos controlados. Falta un selector independiente de política por empresa. |
| RF-CL-01 | Registrar cliente necesario para una operación | Implementado | Cliente opcional en venta rápida; datos mínimos para venta identificada. |
| RF-CL-02 | Buscar cliente recurrente | Implementado | Búsqueda por nombre, documento y contacto dentro de empresa. |
| RF-CL-03 | Actualizar datos del cliente | Implementado | Edición de datos opcionales y baja lógica. |
| RF-CL-04 | Consultar historial de cliente | Implementado | Historial de ventas de cliente de la empresa autenticada. |
| RF-VE-01 | Registrar venta rápida | Implementado | POS táctil con catálogo filtrable, cliente general o identificado, carrito, sucursal y almacén. |
| RF-VE-02 | Calcular venta | Implementado | Cotización previa en servidor y recálculo al confirmar. El cobro se rechaza si cambió el total esperado. |
| RF-VE-03 | Registrar pago | Implementado | Registra efectivo, vuelto, pago exacto a caja o referencia digital. El ticket interno se puede reimprimir desde el historial. |
| RF-VE-04 | Aplicar descuento autorizado | Implementado | Descuento monetario autorizado solo a ADMIN con motivo. |
| RF-VE-05 | Anular venta | Implementado | Anulación con motivo, reversión de stock y efectivo; bloqueada si caja cerrada o comprobante vigente. |
| RF-VE-06 | Registrar devolución | Pendiente | Fuera del alcance implementado en esta entrega. |
| RF-VE-07 | Registrar venta al crédito | Pendiente | Fuera del alcance implementado en esta entrega. |
| RF-PE-01 | Registrar pedido | Implementado | Pedidos con fecha, personalización y reserva de existencias. Los encargos que requieren fabricación pueden quedar sin reserva hasta estar listos. |
| RF-PE-02 | Registrar personalización | Implementado | Personalización opcional sin exigir archivo o imagen. |
| RF-PE-03 | Registrar anticipo | Implementado | Anticipos parciales y saldo calculable; no se permite sobrepagar. |
| RF-PE-04 | Gestionar estados del pedido | Implementado | Estados y transiciones; cancelación bloqueada contra repetición concurrente. |
| RF-PE-05 | Reprogramar o cancelar pedido | Parcial | Reprogramación con motivo y cancelación sin anticipos; falta devolución de anticipos. |
| RF-PE-06 | Notificar cambios del pedido | Pendiente | Fuera del alcance implementado en esta entrega. |
| RF-PP-01 | Calcular demanda estimada | Implementado | Promedio diario de ventas de los 28 días previos cuando hay al menos 7 días con ventas confirmadas en la sucursal. |
| RF-PP-02 | Considerar pedidos confirmados | Implementado | Incluye encargos confirmados y en preparación. Distingue los que ya tienen reserva para evitar contar su demanda dos veces. |
| RF-PP-03 | Generar plan de producción | Implementado | Borrador de producción por fecha, sucursal, turno, almacenes y líneas de receta. |
| RF-PP-04 | Validar capacidad | Implementado | Compara minutos de tandas por trabajador y equipo con el tiempo del turno y la capacidad simultánea configurada. |
| RF-PP-05 | Alertar sobrecarga | Implementado | La revisión muestra alertas de sobrecarga y la aprobación vuelve a validar las condiciones. |
| RF-PP-06 | Validar insumos | Implementado | Suma el consumo de todas las líneas y lo compara con la existencia vigente en el almacén de insumos. |
| RF-PP-07 | Aprobar plan | Implementado | El encargado ajusta el borrador y lo aprueba. Se generan órdenes en una sola transacción. |
| RF-EP-01 | Generar orden de producción | Implementado | Órdenes vinculadas a cada línea del plan aprobado o a un encargo confirmado, con acceso desde la API para este último. |
| RF-EP-02 | Asignar trabajador y recurso | Implementado | Asigna trabajador de producción activo y equipo de la sucursal. Cada panadero accede a sus órdenes. |
| RF-EP-03 | Registrar avance | Implementado | Panel de taller con inicio, pausa, reanudación, incidencias, cancelación previa al consumo y finalización. |
| RF-EP-04 | Registrar consumo | Implementado | Al iniciar se descuenta el insumo y se conservan los lotes consumidos. Reanudar no repite el consumo. |
| RF-EP-05 | Registrar resultado | Implementado | Registra conformes, defectuosos y observaciones. Los defectuosos crean una merma vinculada a la orden. |
| RF-EP-06 | Ingresar productos terminados | Implementado | Solo lo conforme ingresa al almacén destino. En productos controlados se crea un lote de producción con su vida útil. |
| RF-EP-07 | Cerrar jornada de producción | Pendiente | Fuera del alcance implementado en esta entrega. |
| RF-ME-01 | Registrar merma | Implementado | Merma de producto o insumo con cantidad, motivo, usuario, fecha y destino; descuenta stock. |
| RF-ME-02 | Registrar sobrante | Pendiente | Fuera del alcance implementado en esta entrega. |
| RF-ME-03 | Registrar reaprovechamiento | Pendiente | Fuera del alcance implementado en esta entrega. |
| RF-CJ-01 | Abrir caja | Implementado | Apertura por sucursal y turno con fondo inicial y usuario. |
| RF-CJ-02 | Registrar movimiento de caja | Implementado | Ingresos/egresos con motivo y restricción de saldo; efectivo de ventas integrado. |
| RF-CJ-03 | Cerrar caja | Implementado | Cierre con esperado, contado, diferencia y observación exigida cuando difiere. |
| RF-CJ-04 | Conciliar pagos digitales | Pendiente | Fuera del alcance implementado en esta entrega. |
| RF-TB-01 | Configurar régimen e impuesto | Implementado | Versiones de tasa, vigencia, precio incluido/separado, usuario y motivo; tasa cero admite no gravado. |
| RF-TB-02 | Configurar tipos de comprobante | Implementado | Tipos locales BOLETA/FACTURA habilitados mediante series activas; validación de cliente. |
| RF-TB-03 | Configurar series y correlativos | Implementado | Serie por tipo y sucursal/punto de emisión; correlativo bloqueado y unicidad en BD. |
| RF-TB-04 | Configurar redondeo y decimales | Parcial | Redondeo HALF_UP a 2 decimales fijo; configuración de regla pendiente. |
| RF-TB-05 | Configurar precios con impuesto incluido | Implementado | Separación de base e impuesto de precio incluido sin alterar total. |
| RF-TB-06 | Configurar precios sin impuesto incluido | Implementado | Impuesto agregado al precio base usando tasa configurada. |
| RF-DS-01 | Registrar descuento manual autorizado | Implementado | Descuento por monto fijo, motivo, usuario y fecha; rechazo de importe que alcanza o supera subtotal. |
| RF-DS-02 | Registrar promoción | Pendiente | Fuera del alcance implementado en esta entrega. |
| RF-DS-03 | Registrar cupón | Pendiente | Fuera del alcance implementado en esta entrega. |
| RF-DS-04 | Aplicar promoción | Pendiente | Fuera del alcance implementado en esta entrega. |
| RF-DS-05 | Configurar prioridad de descuentos | Pendiente | Fuera del alcance implementado en esta entrega. |
| RF-FC-01 | Emitir comprobante | Parcial | Emisión local; no certificación ni integración tributaria. |
| RF-FC-02 | Generar detalle tributario | Implementado | Snapshot de subtotal, descuento, base, impuesto y total en comprobante local. |
| RF-FC-03 | Consultar comprobante | Implementado | Consulta por empresa, fechas y búsqueda por serie, número, cliente o estado. |
| RF-FC-04 | Anular comprobante | Parcial | Anulación interna con motivo; no procedimiento tributario electrónico. |
| RF-FC-05 | Emitir nota de crédito | Pendiente | Fuera del alcance implementado en esta entrega. |
| RF-FC-06 | Integrar servicio de facturación electrónica | Pendiente | Fuera del alcance implementado en esta entrega. |
| RF-DE-01 | Habilitar delivery | Implementado | Delivery habilitado por sucursal; requiere el módulo DELIVERY. |
| RF-DE-02 | Configurar zonas y tarifas | Implementado | Zonas de delivery con tarifa vinculadas a una sucursal con delivery. |
| RF-DE-03 | Asignar entrega | Pendiente | Fuera del alcance implementado en esta entrega. |
| RF-DE-04 | Confirmar entrega | Pendiente | Fuera del alcance implementado en esta entrega. |
| RF-RP-01 | Consultar dashboard | Implementado | Panel por rol con actividad de ventas, ingresos, bajo stock, pedidos, compras por recibir, caja, producción y mermas según acceso. |
| RF-RP-02 | Reportar ventas | Implementado | Reporte por período con subtotales por producto/categoría y totales por usuario, medio y sucursal. |
| RF-RP-03 | Reportar producción | Parcial | Panel de órdenes y planes por fecha, turno y estado. Exporta las órdenes y su resultado. Queda pendiente una clasificación consolidada de atrasos. |
| RF-RP-04 | Reportar inventario | Implementado | Stock por almacén, saldo vigente, lotes, movimientos y mínimos. Exporta la vista de existencias. |
| RF-RP-05 | Reportar compras y proveedores | Implementado | Compras con proveedores, costos, recepciones, pagos y saldos. |
| RF-RP-06 | Reportar descuentos e impuestos | Implementado | Resumen monetario y detalle por venta con base, impuestos y descuentos; promociones/cupones pendientes. |
| RF-RP-07 | Exportar reportes | Implementado | Exportación CSV y vista imprimible que permite guardar PDF desde el navegador. Conserva la auditoría de la consulta. |
| RF-AU-01 | Registrar auditoría | Parcial | Auditoría de módulos nuevos y precios; falta cobertura completa de cambios antiguos y valores previos detallados. |
| RF-AU-02 | Generar respaldo | Implementado | Volcado SQL comprimido con SHA-256, manual y programado por app.respaldo.cron; registra resultado. |
| RF-AU-03 | Consultar estado de respaldo | Implementado | Lista fecha, tamaño, resultado e integridad; verificación recalcula el hash y lee el archivo completo. |
| RF-AU-04 | Restaurar respaldo | Pendiente | Fuera del alcance implementado en esta entrega. |
