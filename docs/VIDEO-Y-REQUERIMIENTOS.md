# Video de referencia y requerimientos de operación

Fuente visual: `videoplayback.mp4`, 19 min 57,59 s. La revisión cubrió el inicio, los cambios de módulo y el cierre mediante fotogramas cada cinco segundos, con capturas adicionales de las operaciones principales. El análisis de requerimientos corresponde al documento `MG-PANAEDRÍA PASTELERÍA.docx`. Los tiempos son aproximados y marcan el inicio de cada bloque visible.

| Tiempo | Flujo observado | Requerimientos relacionados | Correspondencia con el proyecto |
|---|---|---|---|
| 00:00–00:59 | Inicio de sesión, panel con ventas e ingresos, y configuración de empresa. | RF-AL-03, RF-CF-01, RF-RP-01, RNF-01 | Paneles según el rol, indicadores del día y gráficos de siete días con datos del servidor. Se conserva el tema azul y blanco. |
| 01:00–03:00 | Almacenes y categorías con listado y altas. | RF-CF-02, RF-CF-03, RF-PR-02, RF-IN-02 | Los almacenes pertenecen a una sucursal de la empresa. La ficha de producto puede referenciar una categoría administrada. |
| 03:05–04:40 | Alta y consulta de proveedores. | RF-PV-01 a RF-PV-04 | Se usa el módulo existente. La orden y sus recepciones conservan la referencia al proveedor. |
| 04:45–06:50 | Insumos con unidad, proveedor, stock mínimo, existencia y costo. | RF-IS-01 a RF-IS-04, RF-IN-04, RF-RP-04 | Insumos existentes y vista de saldo físico por ubicación. La relación con el proveedor se registra en las compras. Los insumos que lo requieren se gestionan por lote. |
| 06:55–10:10 | Catálogo visual, ficha, foto y presentaciones con precio. | RF-PR-01 a RF-PR-04 | La ficha admite foto, descripción, alérgenos y mínimo. Cada presentación usa código, precio y stock propios y se vincula a su producto base. |
| 10:15–13:50 | Receta por producto con instrucciones, rendimiento y cantidades de insumos. | RF-RE-01 a RF-RE-05 | Se conservan versiones y escalado. Se puede registrar nombre y tiempo de horneado dentro de la duración total. |
| 13:55–15:55 | Compra con proveedor, almacén destino, líneas, costo y recepción de mercancía. | RF-CO-01 a RF-CO-05, RF-IN-01 | Solicitud, orden y una o más recepciones. Se registra el rechazo con su motivo y el saldo por pagar corresponde a lo aceptado. |
| 16:00–17:05 | Consulta de stock y reposición de un insumo. | RF-IN-01 a RF-IN-08 | Conteo, ajustes, movimientos, lotes y traslados. El consumo de artículos controlados usa primero el lote vigente que vence antes. |
| 17:10–18:15 | Selección de productos en una lista de producción, cantidades, costo y confirmación. | RF-PP-01 a RF-PP-07, RF-EP-01 a RF-EP-06 | La lista se guarda como plan por fecha, sucursal y turno. La revisión muestra insumos y sobrecarga de trabajador/equipo. La aprobación genera las órdenes asignadas y cada inicio registra consumos y lotes. |
| 18:20–18:45 | POS con catálogo, búsqueda, cliente general, carrito y cobro. | RF-CL-01, RF-CL-02, RF-VE-01 a RF-VE-04, RF-CJ-01 a RF-CJ-03 | El POS permite consultar stock por almacén y cobra con el total calculado en servidor. El efectivo registra recibido, vuelto y monto aplicado a caja. |
| 18:45–19:57 | Ticket, historial, detalle y reimpresión. | RF-VE-03, RF-FC-02, RF-FC-03, RF-RP-02 | El historial abre el ticket interno de la venta guardada. La emisión de comprobantes locales permanece en su flujo de series. |

## Accesos por rol

- **Administrador**. Panel con ventas, compras, stock, mermas y producción. Acceso a catálogo, proveedores, recepciones, planificación, caja, clientes, configuración, permisos y reportes.
- **Cajero**. Panel de su operación, POS, historial, caja, pedidos, clientes y comprobantes según permisos de la empresa. La venta a público general permite omitir el cliente. El administrador configura consulta y operación en Personal → Permisos.
- **Panadero**. Panel con sus órdenes, recetas y taller. Puede revisar instrucciones y lotes, iniciar, pausar, registrar incidencias, reanudar y finalizar sus órdenes. Al terminar se incorpora la cantidad conforme y se registra la defectuosa como merma.
- La plataforma de superadministración mantiene sus accesos existentes.

## Prueba de un ciclo

1. Crear sucursal, almacenes, turno, medio de pago, equipo de producción y un usuario panadero activo. Configurar el impuesto vigente.
2. Registrar categoría, producto y foto. Opcionalmente, agregar una presentación con su código propio. Registrar el insumo y habilitar el lote cuando su saldo inicial sea cero.
3. Crear y ordenar una compra con almacén destino. Registrar una recepción con cantidades aceptadas/rechazadas y vencimiento si el insumo controla lotes.
4. Crear una receta vigente con rendimiento y minutos. En Taller, elegir fecha, turno, almacenes, trabajador, equipo y cantidad. Validar y aprobar el borrador.
5. Desde el usuario panadero, iniciar la orden y finalizar registrando conformes y defectuosos. Consultar los lotes consumidos y el saldo disponible.
6. Trasladar producto al almacén de venta si corresponde. Abrir caja como cajero, añadir el producto al carrito, seleccionar sucursal, almacén y medio, cobrar e imprimir o reabrir el ticket.
7. En Reportes, elegir el período y el tipo. Descargar CSV o elegir **Imprimir o guardar PDF** en el diálogo del navegador.

Los flujos que solo aparecen como nombres de menú en el video se cotejan con el documento. La matriz `MATRIZ-REQUERIMIENTOS.md` conserva la evaluación por requerimiento. La consulta externa de datos por RUC requiere la documentación del proveedor cuando se decida activarla. El ticket interno registra la venta y su pago.

## Arquitectura e integración

El servidor conserva los controladores Spring MVC para las vistas Thymeleaf y los controladores REST para pruebas. Los servicios aplican permisos y transacciones, y los repositorios JPA trabajan sobre MySQL. Las vistas conservan la sesión y el token CSRF. La API para Postman utiliza las cuentas de la aplicación mediante autenticación Basic.

Las compras, órdenes y ventas comparten el servicio de existencias. Por eso primero se incorporaron almacenes y lotes, después se conectaron las recepciones y los consumos, y finalmente el POS pudo descontar del almacén elegido y registrar el pago en caja. Los nuevos paneles utilizan esos mismos registros para las consultas.

## Inicio y pruebas

Desde la carpeta del proyecto, ejecutar en PowerShell:

```powershell
.\iniciar.ps1 -Puerto 2450
```

El script solicita la contraseña de MySQL local. En [Inicio de sesión](http://localhost:2450/login) se usan las credenciales del sistema para el rol correspondiente. El nombre de base predeterminado del script es `panaderia_db`.

La colección `postman/OperacionVideo.postman_collection.json` complementa las colecciones anteriores. Su variable `baseUrl` apunta a `http://localhost:2450`. Completar las cuentas de aplicación y los IDs de la empresa de pruebas en Variables. La colección captura los IDs de órdenes, recetas, caja y ventas al crearlas. Para verificar la persistencia, ejecutar `pruebas/VERIFICAR-OPERACION-VIDEO.sql` en la misma base seleccionada en Workbench. Las cuatro consultas de diferencias deben devolver cero filas.

El guion automatizado `pruebas/operacion-video.mjs` utiliza el puerto 18120 y requiere un servidor configurado con una copia de pruebas y datos demo. `pruebas/pantallas-video.cjs` usa la evidencia de ese guion para repetir los recorridos con las cuentas de los tres roles.

## Datos existentes

El esquema añade relaciones y conserva los saldos previos. El primer almacén activo de la empresa recibe el saldo anterior al primer movimiento de cada artículo. Cuando aún no se ha configurado un almacén, los flujos previos pueden conservar el saldo general. Al habilitar lotes se exige saldo cero para que cada existencia posterior tenga vencimiento registrado. Los traslados preservan el código y la fecha del lote.
