# Genera docs\Manual-Sistema-Panaderia.docx (WordprocessingML escrito a mano: no requiere Word ni librerías)
# Uso: powershell -ExecutionPolicy Bypass -File pruebas\generar-manual-word.ps1
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.IO.Compression, System.IO.Compression.FileSystem
$salida = Join-Path $PSScriptRoot '..\docs\Manual-Sistema-Panaderia.docx'
$cuerpo = New-Object System.Text.StringBuilder

function Esc([string]$t) { $t.Replace('&', '&amp;').Replace('<', '&lt;').Replace('>', '&gt;') }
# **negrita** dentro del texto
function Runs([string]$t, [int]$size = 0, [string]$color = '', [bool]$bold = $false) {
    $sb = New-Object System.Text.StringBuilder
    $t = $t.Replace('`', '')   # las comillas invertidas son solo marcas de formato del texto fuente
    $partes = $t -split '\*\*'
    for ($i = 0; $i -lt $partes.Count; $i++) {
        if ($partes[$i] -eq '') { continue }
        $rpr = ''
        if ($bold -or ($i % 2 -eq 1)) { $rpr += '<w:b/>' }
        if ($color) { $rpr += "<w:color w:val=`"$color`"/>" }
        if ($size) { $rpr += "<w:sz w:val=`"$size`"/>" }
        $null = $sb.Append("<w:r><w:rPr>$rpr</w:rPr><w:t xml:space=`"preserve`">$(Esc $partes[$i])</w:t></w:r>")
    }
    $sb.ToString()
}
function P([string]$t, [string]$style = '') {
    $ppr = if ($style) { "<w:pPr><w:pStyle w:val=`"$style`"/></w:pPr>" } else { '' }
    $null = $cuerpo.Append("<w:p>$ppr$(Runs $t)</w:p>")
}
function H1([string]$t) { P $t 'Heading1' }
function H2([string]$t) { P $t 'Heading2' }
function H3([string]$t) { P $t 'Heading3' }
function B([string[]]$items) { foreach ($i in $items) { $null = $cuerpo.Append("<w:p><w:pPr><w:pStyle w:val=`"ListParagraph`"/><w:numPr><w:ilvl w:val=`"0`"/><w:numId w:val=`"1`"/></w:numPr></w:pPr>$(Runs $i)</w:p>") } }
$script:listas = 0
# Cada lista numerada usa su propio w:num (con reinicio en 1); si no, el conteo continuaría entre listas.
function N([string[]]$items) {
    $script:listas++; $id = 10 + $script:listas
    foreach ($i in $items) { $null = $cuerpo.Append("<w:p><w:pPr><w:pStyle w:val=`"ListParagraph`"/><w:numPr><w:ilvl w:val=`"0`"/><w:numId w:val=`"$id`"/></w:numPr></w:pPr>$(Runs $i)</w:p>") }
}
function C([string[]]$lineas) {
    foreach ($l in $lineas) { $null = $cuerpo.Append("<w:p><w:pPr><w:pStyle w:val=`"Codigo`"/></w:pPr><w:r><w:t xml:space=`"preserve`">$(Esc $l)</w:t></w:r></w:p>") }
    $null = $cuerpo.Append('<w:p><w:pPr><w:spacing w:after="60"/></w:pPr></w:p>')
}
function Nota([string]$t) { $null = $cuerpo.Append("<w:p><w:pPr><w:pStyle w:val=`"Nota`"/></w:pPr>$(Runs $t)</w:p>") }
function T([string[]]$cab, [object[]]$filas, [int[]]$anchos) {
    $total = ($anchos | Measure-Object -Sum).Sum
    $x = "<w:tbl><w:tblPr><w:tblW w:w=`"$total`" w:type=`"dxa`"/><w:tblBorders>"
    foreach ($b in 'top', 'left', 'bottom', 'right', 'insideH', 'insideV') { $x += "<w:$b w:val=`"single`" w:sz=`"4`" w:space=`"0`" w:color=`"C9D9EE`"/>" }
    $x += '</w:tblBorders><w:tblLayout w:type="fixed"/><w:tblCellMar><w:top w:w="60" w:type="dxa"/><w:left w:w="100" w:type="dxa"/><w:bottom w:w="60" w:type="dxa"/><w:right w:w="100" w:type="dxa"/></w:tblCellMar></w:tblPr><w:tblGrid>'
    foreach ($a in $anchos) { $x += "<w:gridCol w:w=`"$a`"/>" }
    $x += '</w:tblGrid><w:tr><w:trPr><w:cantSplit/><w:tblHeader/></w:trPr>'
    for ($i = 0; $i -lt $cab.Count; $i++) { $x += "<w:tc><w:tcPr><w:tcW w:w=`"$($anchos[$i])`" w:type=`"dxa`"/><w:shd w:val=`"clear`" w:color=`"auto`" w:fill=`"0D47A1`"/></w:tcPr><w:p><w:pPr><w:spacing w:before=`"0`" w:after=`"0`"/></w:pPr>$(Runs $cab[$i] 18 'FFFFFF' $true)</w:p></w:tc>" }
    $x += '</w:tr>'
    $n = 0
    foreach ($f in $filas) {
        $fill = if ($n % 2 -eq 1) { 'F5F9FF' } else { 'FFFFFF' }
        $x += '<w:tr><w:trPr><w:cantSplit/></w:trPr>'
        for ($i = 0; $i -lt $cab.Count; $i++) { $x += "<w:tc><w:tcPr><w:tcW w:w=`"$($anchos[$i])`" w:type=`"dxa`"/><w:shd w:val=`"clear`" w:color=`"auto`" w:fill=`"$fill`"/></w:tcPr><w:p><w:pPr><w:spacing w:before=`"0`" w:after=`"0`"/></w:pPr>$(Runs ([string]$f[$i]) 18)</w:p></w:tc>" }
        $x += '</w:tr>'; $n++
    }
    $x += '</w:tbl>'
    $null = $cuerpo.Append($x)
    $null = $cuerpo.Append('<w:p><w:pPr><w:spacing w:after="80"/></w:pPr></w:p>')
}
function Salto { $null = $cuerpo.Append('<w:p><w:r><w:br w:type="page"/></w:r></w:p>') }

# ======================================================================= PORTADA
$null = $cuerpo.Append('<w:p><w:pPr><w:spacing w:before="2400"/></w:pPr></w:p>')
P 'Sistema de gestión integral para panadería y pastelería' 'Title'
P 'Manual de uso, funcionamiento de la gestión integral y pruebas con Postman' 'Subtitle'
P 'Universidad Nacional de San Martín · Facultad de Ingeniería de Sistemas e Informática · Lenguaje de Programación III' 'Nota'
P 'Proyecto grupal: Escudero Rengifo Sergio Alexander, Huansi Sinarahua Tony Martin, Pérez Saldaña Alexia Fabiana, Ramírez Baca Brayton Ramón' 'Nota'
P 'Versión del documento: noviembre de 2026 · Cobertura funcional verificada: 82 de 125 requerimientos (65,6 %)' 'Nota'
Salto

# ======================================================================= CONTENIDO
H1 'Contenido'
N @('Resumen de lo realizado', 'Puesta en marcha del sistema', 'Roles y accesos', 'Panel de plataforma (SUPERADMIN)', 'Administrador de empresa (ADMIN)', 'La gestión integral, módulo por módulo', 'Circuito recomendado de trabajo', 'Reglas de seguridad y de negocio', 'Postman: importar, configurar y ejecutar', 'Postman: crear tus propias peticiones', 'Cómo comprobar los datos en MySQL', 'Pruebas automáticas', 'Cobertura de requerimientos y pendientes', 'Problemas frecuentes', 'Avisos importantes')
Nota 'El texto de cada sección explica qué hace el sistema y cómo comprobarlo; las referencias RF-XX corresponden al documento de análisis de requerimientos.'
Salto

# ======================================================================= 1
H1 '1. Resumen de lo realizado'
P 'Se partió de un proyecto Spring Boot con 64 de 125 requerimientos funcionales. Sin reescribir lo que ya funcionaba, se analizó el código y la base de datos, se corrigieron inconsistencias y se implementaron los módulos de **administración de la plataforma** y del **administrador de empresa**. El resultado es un backend robusto con vistas básicas en azul y blanco para insertar y visualizar los datos.'
H2 '1.1 Diagnóstico'
B @('**Arquitectura:** monolito Spring Boot 4.1.2 con Java 17, JPA/Hibernate, MySQL 8, Thymeleaf y JavaScript. Capas: dominio, repositorio, servicio, DTO y controlador. Se conservó.',
    '**Hallazgo en la base de datos:** la columna `usuarios.rol` de `panaderia_db` solo aceptaba ADMIN y CAJERO, por lo que crear un PANADERO, ALMACEN, etc. fallaba. Se corrigió con una migración automática al arrancar.',
    '**Cuenta de plataforma inexistente:** no había un usuario sin empresa que pudiera registrar empresas. Se creó el rol SUPERADMIN.',
    '**Contraseña de MySQL en `application.properties`:** quedó como valor por defecto y se versiona; se recomienda moverla a una variable de entorno.')
H2 '1.2 Lo que se implementó'
T @('Área', 'Funcionalidad', 'Requerimientos') @(
    @('SUPERADMIN', 'Registrar empresas, estados (activa, pendiente, suspendida, desactivada), baja y reactivación, módulos por empresa, auditoría global', 'RF-PL-01 a RF-PL-04, RF-PL-07, RF-PL-08'),
    @('Cuentas', 'Administrador inicial con contraseña temporal, cambio obligatorio, correo de recuperación verificado, recuperación de contraseña', 'RF-AL-01 a RF-AL-06'),
    @('ADMIN', 'Solicitud de baja, exportación de datos (CSV/JSON), historial de accesos con bloqueo, restablecer clave del personal, asistente de configuración', 'RF-PL-05, RF-PL-06, RF-US-05, RF-AL-06'),
    @('Delivery', 'Habilitar delivery por sucursal y zonas con tarifa', 'RF-DE-01, RF-DE-02'),
    @('Respaldos', 'Volcado SQL comprimido con SHA-256, manual y programado, verificación de integridad', 'RF-AU-02, RF-AU-03'),
    @('Interfaz', 'Tema único azul y blanco; panel de plataforma; página de recuperación; página Mi cuenta', 'Transversal')) @(1500, 5326, 2200)
P 'Resultado: **82 de 125 requerimientos implementados (65,6 %)**. Los parciales no se cuentan. El detalle por requerimiento está en `docs/MATRIZ-REQUERIMIENTOS.md`.'
H2 '1.3 Verificación realizada'
B @('**160 verificaciones automáticas** de extremo a extremo (script PowerShell), con 0 fallos. Incluyen una regresión del circuito original: configuración, impuestos, caja, venta y descuento de stock.',
    '**21 pruebas Java** (unitarias y de arranque del contexto) en verde.',
    'Pruebas web: login por formulario, panel de plataforma, CSRF y aislamiento entre roles.',
    'Arranque sobre una copia de la base de datos real y sobre una base vacía, para validar la migración.')
Salto

# ======================================================================= 2
H1 '2. Puesta en marcha del sistema'
H2 '2.1 Requisitos'
B @('Java 17 o superior (se usó Java 21).', 'MySQL 8 en ejecución con usuario `root` (servicio `MySQL80`). Sirve el MySQL instalado con Workbench: **no hace falta XAMPP ni importar ningún archivo**.', 'Postman para las pruebas de API.')
Nota 'Sobre XAMPP: phpMyAdmin (la pantalla "MyAdmin" de tu compañero) es solo una página para ver la base. La base de datos real es MySQL. Cada integrante usa su propio MySQL; el proyecto crea las tablas solo.'
H2 '2.2 Configuración'
P 'Archivo `src/main/resources/application.properties`:'
T @('Propiedad', 'Para qué sirve', 'Valor actual') @(
    @('spring.datasource.url', 'Base de datos a la que se conecta', 'jdbc:mysql://localhost:3306/panaderia_db'),
    @('spring.datasource.username / password', 'Usuario y clave de MySQL (variables DB_USER y DB_PASSWORD)', 'root / ver archivo'),
    @('app.superadmin.username / password', 'Cuenta de plataforma (APP_SUPERADMIN_USER y APP_SUPERADMIN_PASSWORD)', 'superadmin / (clave configurada en APP_SUPERADMIN_PASSWORD) (en .env)'),
    @('app.correo.exponer-codigo', 'Solo desarrollo: devuelve el código de verificación en la respuesta', 'false (true en .env)'),
    @('app.respaldo.cron', 'Periodicidad de respaldos automáticos; "-" los desactiva', 'Diario 02:00'),
    @('app.seguridad.max-intentos / bloqueo-minutos', 'Bloqueo por intentos fallidos', '5 intentos / 15 minutos'),
    @('app.empresa.estado-inicial', 'Estado con el que nace una empresa nueva', 'ACTIVA')) @(3000, 3626, 2400)
H2 '2.3 Arranque'
N @('Detener la aplicación antigua que pudiera estar usando el puerto 8081 (es la versión previa).', 'Iniciar `PanaderiaApplication` desde VS Code. El archivo `.env` define las variables de desarrollo.', 'Esperar el mensaje `Started PanaderiaApplication` en la consola. La aplicación atiende en **http://localhost:2450**.', 'Abrir http://localhost:2450/login.')
P 'Al iniciar, dos componentes preparan la base automáticamente:'
B @('**MigracionEsquema:** convierte las columnas ENUM de MySQL a VARCHAR, permite empresa nula para la cuenta de plataforma y asigna estado y administrador principal a las empresas anteriores. Es idempotente: se ejecuta en cada arranque sin dañar nada.',
    '**SuperadminInicial:** crea la cuenta `superadmin` si no existe. Con `APP_SUPERADMIN_PASSWORD` usa esa clave; si no, genera una aleatoria y la imprime **una sola vez** en la consola.')
H2 '2.4 Cuentas de demostración existentes'
T @('Usuario', 'Contraseña', 'Rol / empresa') @(@('admin1', 'admin123', 'ADMIN · empresa 1'), @('cajero1', 'cajero1123', 'CAJERO · empresa 1'), @('admin2', 'admin123', 'ADMIN · empresa 2'), @('cajero2', 'cajero2123', 'CAJERO · empresa 2'), @('superadmin', '(clave configurada en APP_SUPERADMIN_PASSWORD)', 'SUPERADMIN (sin empresa)')) @(2500, 3000, 3526)
Nota 'Cambie la contraseña del superadministrador desde el panel (pestaña Mi cuenta) antes de presentar o compartir el proyecto.'
Salto

# ======================================================================= 3
H1 '3. Roles y accesos'
T @('Rol', 'Qué puede hacer', 'Pantalla de entrada') @(
    @('SUPERADMIN', 'Registra empresas, controla su estado y módulos, procesa bajas, consulta auditoría global y respaldos. **No ve ni modifica datos operativos de ninguna empresa.**', '/superadmin'),
    @('ADMIN', 'Configura su empresa, personal, productos, impuestos, reportes, auditoría, exportación y baja. El administrador **principal** es el único que puede solicitar la baja.', '/gestion'),
    @('CAJERO', 'Clientes, ventas, caja, pedidos y comprobantes.', '/gestion'),
    @('PRODUCCION / PANADERO', 'Recetas, órdenes de producción y mermas.', '/gestion'),
    @('ALMACEN', 'Recepción de compras, ajustes de stock y mermas.', '/gestion'),
    @('COMPRADOR', 'Proveedores y compras.', '/gestion'),
    @('REPARTIDOR', 'Reservado para entregas (módulo de delivery en evolución).', '/gestion')) @(1900, 5326, 1800)
P 'Cada empresa solo ve sus propios datos: toda consulta se filtra por la empresa del usuario autenticado (RNF-01). El sistema revalida en cada solicitud, contra la base de datos, que el usuario siga activo, que su empresa esté operativa y que el módulo esté habilitado (RNF-08, sin caché de permisos).'
Salto

# ======================================================================= 4
H1 '4. Panel de plataforma (SUPERADMIN)'
P 'Dirección: **http://localhost:2450/superadmin**. Al iniciar sesión con la cuenta de plataforma, el sistema redirige solo a este panel. Tiene cinco pestañas.'
H2 '4.1 Registrar empresa'
N @('Pestaña **Registrar empresa**.', 'Complete RUC (6 a 20 caracteres alfanuméricos), razón social, nombre comercial y estado inicial (activa o pendiente).', 'Opcional: complete el administrador inicial (usuario, nombres, apellidos, correo). También puede crearse después desde el detalle de la empresa.', 'Pulse **Registrar empresa**. Aparece un recuadro amarillo con la **contraseña temporal**. Cópiela: se muestra una sola vez y en la base solo queda su hash.')
P 'Reglas: el RUC no puede repetirse; el administrador solo se crea en empresas ACTIVAS; cada empresa tiene un único administrador principal.'
H2 '4.2 Gestionar una empresa'
P 'En la pestaña **Empresas**, busque por RUC o razón social, filtre por estado y pulse **Abrir**. El detalle permite:'
T @('Acción', 'Efecto') @(
    @('Cambiar estado', 'ACTIVA, SUSPENDIDA o DESACTIVADA (el motivo es obligatorio al suspender o desactivar). Los usuarios pierden el acceso de inmediato; los datos se conservan.'),
    @('Módulos habilitados', '20 módulos. Los obligatorios (configuración, usuarios, catálogo, auditoría) no se apagan. Hay dependencias: por ejemplo, FACTURACION exige VENTAS y TRIBUTACION. Un módulo oculto responde 403 y conserva su historial.'),
    @('Crear administrador', 'Solo si la empresa no tiene administrador principal.'),
    @('Restablecer clave', 'Emite una nueva contraseña temporal para un administrador que perdió el acceso.'),
    @('Desbloquear', 'Quita el bloqueo por intentos fallidos.'),
    @('Procesar baja', 'Cuando la empresa solicitó la baja: pasa a SUSPENDIDA o ARCHIVADA y se bloquean todos sus accesos. Los datos no se borran.'),
    @('Reactivar', 'Solo para empresas ARCHIVADAS. Genera nueva clave temporal para el administrador principal y deja inactivo al resto del personal hasta que el administrador lo autorice de nuevo.'),
    @('Datos de la empresa', 'Editar razón social y nombre comercial. El RUC no se modifica.')) @(2200, 6826)
H2 '4.3 Estados de una empresa'
T @('Estado', '¿Puede ingresar?', 'Cómo se llega') @(
    @('PENDIENTE', 'No', 'Alta con estado inicial pendiente'), @('ACTIVA', 'Sí', 'Alta, activación o reactivación'), @('SUSPENDIDA', 'No', 'SUPERADMIN, con motivo'), @('DESACTIVADA', 'No', 'SUPERADMIN, con motivo'),
    @('SOLICITUD_DE_BAJA', 'Sí (puede exportar sus datos)', 'El administrador principal solicita la baja'), @('ARCHIVADA', 'No', 'SUPERADMIN procesa la baja')) @(2400, 3000, 3626)
H2 '4.4 Auditoría y respaldos'
B @('**Auditoría global:** lista cada acción de plataforma (crear empresa, cambiar estado, módulos, bajas, exportaciones, respaldos) con usuario, fecha y detalle. Es inmutable: no existe operación para editarla.',
    '**Respaldos:** el botón *Generar respaldo ahora* crea un volcado SQL comprimido en la carpeta `respaldos/` con su SHA-256. *Verificar* recalcula el hash y lee el archivo completo. La restauración se hace manualmente con MySQL Workbench o el cliente `mysql`.')
Salto

# ======================================================================= 5
H1 '5. Administrador de empresa (ADMIN)'
H2 '5.1 Primer acceso'
N @('Iniciar sesión en /login con el usuario y la contraseña temporal que entregó el proveedor.', 'El sistema obliga a ir a **/cambiar-clave** (10 a 72 caracteres). Mientras la clave sea temporal, ningún módulo está disponible.', 'En la misma página, registrar el **correo de recuperación**: llega un código de 6 dígitos (vence en 15 minutos, 5 intentos). En desarrollo el código aparece en la consola con la etiqueta `[CORREO SIMULADO]`.', 'Ingresar el código. Con el correo verificado se habilitan los módulos.', 'Entrar a **/gestion** y abrir **Primeros pasos** para ver qué falta configurar.')
H2 '5.2 Recuperar la contraseña'
P 'En la pantalla de login, enlace **¿Olvidó su contraseña?** (/recuperar). Se escribe el correo verificado, se recibe el código y se define la nueva clave. La respuesta es la misma exista o no el correo, para no revelar qué correos están registrados. El código es de un solo uso y se pueden pedir como máximo 5 por hora.'
H2 '5.3 Seguridad de la cuenta'
B @('**Bloqueo:** 5 intentos fallidos bloquean la cuenta 15 minutos. El ADMIN la desbloquea en *Personal*.', '**Historial de accesos:** módulo *Accesos* con ingresos, fallos, bloqueos, cierres de sesión y cambios de clave.', '**Restablecer clave del personal:** en *Personal*, seleccionar un usuario y *Restablecer contraseña*; se muestra una clave temporal una sola vez.', '**Administrador principal:** no puede desactivarse ni cambiar de rol por otro administrador.')
H2 '5.4 Exportar datos y solicitar la baja'
B @('**Exportar datos:** elegir el tipo (productos, insumos, clientes, proveedores, ventas, compras, pedidos, producción, inventario, mermas) y descargar en CSV (abre en Excel) o ver el JSON. Cada descarga queda auditada. No se exportan usuarios ni credenciales.',
    '**Baja del servicio:** solo el administrador principal. Exige contraseña y confirmación; el sistema muestra primero las consecuencias. La empresa pasa a SOLICITUD_DE_BAJA, sigue operando para exportar sus datos y el proveedor decide la suspensión o el archivado. La solicitud puede retirarse mientras esté pendiente.')
Salto

# ======================================================================= 6
H1 '6. La gestión integral, módulo por módulo'
P 'Dirección: **http://localhost:2450/gestion**. Es una sola pantalla con una barra de botones (uno por módulo). Cada botón muestra una tabla con búsqueda, el botón **Nuevo registro** para insertar datos y, al pulsar **Ver / operar** en una fila, las acciones disponibles (editar, desactivar, anular, etc.). Los botones se filtran por rol y por los módulos que la plataforma habilitó para la empresa.'
H2 '6.1 Cómo se usa cualquier módulo'
N @('Pulsar el botón del módulo en la barra superior.', 'Para insertar: **Nuevo registro**, completar el formulario y **Guardar operación**. El dato queda guardado en MySQL.', 'Para operar sobre un registro: **Ver / operar** y elegir la acción (editar, ordenar, recibir, anular…). Abajo se ve el detalle completo en JSON como evidencia.', 'Los maestros (clientes, proveedores, configuración) no se borran: se **desactivan** conservando el historial. Las operaciones confirmadas (ventas, comprobantes) se **anulan** con motivo.')
H2 '6.2 Módulos disponibles'
T @('Botón', 'Roles', 'Qué hace') @(
    @('Primeros pasos', 'ADMIN', 'Lista de configuración pendiente con acceso directo a cada módulo.'),
    @('Clientes', 'ADMIN, CAJERO', 'Registro y búsqueda de clientes; solo datos necesarios. Historial de ventas por cliente.'),
    @('Proveedores', 'ADMIN, COMPRADOR', 'Alta, edición y desactivación; historial de compras.'),
    @('Configuración', 'ADMIN', 'Sucursales (con delivery), almacenes, unidades de medida, turnos, medios de pago, categorías y zonas de delivery con tarifa.'),
    @('Empresa', 'ADMIN', 'Razón social y nombre comercial.'),
    @('Personal', 'ADMIN', 'Alta de usuarios con rol, desactivación, restablecer clave, desbloqueo.'),
    @('Compras', 'ADMIN, COMPRADOR, ALMACEN', 'Solicitud, orden, recepción completa (actualiza stock y costo promedio) y pagos al proveedor.'),
    @('Recetas', 'ADMIN, PRODUCCION, PANADERO', 'Receta por producto con ingredientes; editar crea una versión nueva; escalar cantidades y costo estimado.'),
    @('Producción', 'ADMIN, PRODUCCION, PANADERO', 'Órdenes de producción: pendiente, en proceso (consume insumos), finalizar con cantidad conforme y defectuosa.'),
    @('Ventas', 'ADMIN, CAJERO', 'Venta rápida; el servidor calcula subtotal, impuesto y total; pago exacto; anulación con motivo.'),
    @('Caja', 'ADMIN, CAJERO', 'Apertura con fondo, ingresos y egresos, cierre con saldo esperado y diferencia.'),
    @('Impuestos', 'ADMIN', 'Tasa vigente versionada, precio con impuesto incluido o separado. No hay tasa fija en el código.'),
    @('Series locales / Comprobantes locales', 'ADMIN, CAJERO', 'Series y emisión local de boleta o factura. No es facturación electrónica de SUNAT.'),
    @('Mermas', 'ADMIN, ALMACEN, PRODUCCION', 'Registro de pérdidas con motivo y destino; descuenta stock.'),
    @('Ajustar producto', 'ADMIN, ALMACEN', 'Conteo físico y ajuste de stock con motivo; precio con motivo e historial.'),
    @('Encargos y anticipos', 'ADMIN, CAJERO', 'Pedidos por encargo: reprogramar, registrar anticipos, cancelar (sin anticipos).'),
    @('Conversiones', 'ADMIN', 'Conversión entre unidades (por ejemplo sacos a kilogramos).'),
    @('Reportes', 'ADMIN', 'Ventas, impuestos, descuentos, compras, producción, mermas y cajas.'),
    @('Auditoría', 'ADMIN', 'Registro de cada operación de la empresa: usuario, módulo, acción y detalle.'),
    @('Accesos', 'ADMIN', 'Historial de ingresos, fallos y bloqueos.'),
    @('Exportar datos', 'ADMIN', 'Descarga CSV o JSON por tipo de dato.'),
    @('Baja del servicio', 'ADMIN principal', 'Solicitar o retirar la baja.')) @(2300, 2000, 4726)
P 'Además existen pantallas propias para **Productos**, **Insumos** (con movimientos de inventario) y **Pedidos**, accesibles desde el panel (/dashboard).'
Salto

# ======================================================================= 7
H1 '7. Circuito recomendado de trabajo'
P 'Para una empresa nueva, siga este orden. El sistema indica con un mensaje claro qué configuración falta cuando una operación la necesita.'
N @('**Configuración:** registrar sucursal, almacén, unidades, turno y medio de pago (clase EFECTIVO para pagos que afectan la caja; DIGITAL para los demás; marcar referencia si corresponde).',
    '**Impuestos:** crear la configuración vigente (tasa, precio incluido o separado y motivo).',
    '**Proveedor e insumo:** crear proveedor e insumos; solicitud de compra, ordenar y recibir. La recepción incrementa el inventario.',
    '**Producto y receta:** crear el producto y su receta; crear la orden de producción, pasarla a EN_PROCESO (consume insumos) y finalizar con cantidades conforme y defectuosa. Solo lo conforme suma al stock.',
    '**Caja y venta:** abrir caja con sucursal, turno y fondo; registrar la venta con el pago exacto. El cliente es opcional en la venta rápida; los descuentos requieren ADMIN y motivo.',
    '**Comprobante:** identificar cliente y documento, registrar la serie y emitir el comprobante local.',
    '**Cierre:** registrar mermas si las hay, revisar movimientos y cerrar caja con el efectivo contado.',
    '**Encargos:** crear el pedido con contacto y fecha de entrega y registrar anticipos desde *Encargos y anticipos*.')
Salto

# ======================================================================= 8
H1 '8. Reglas de seguridad y de negocio'
T @('Regla', 'Cómo se aplica') @(
    @('Aislamiento por empresa', 'Toda consulta se filtra por la empresa del usuario. El SUPERADMIN no puede abrir datos operativos (responde 403).'),
    @('Contraseñas', 'Se guardan con BCrypt. Las temporales son aleatorias, se muestran una vez y deben cambiarse en el primer ingreso.'),
    @('Control de acceso', 'Se valida en la interfaz y en el servidor, en cada solicitud, contra la base de datos.'),
    @('Bloqueo', '5 intentos fallidos bloquean la cuenta 15 minutos; queda en el historial de accesos.'),
    @('Módulos', 'Un módulo deshabilitado responde 403; sus datos se conservan.'),
    @('Eliminación lógica', 'Los datos no se borran: se desactivan o anulan. Una empresa dada de baja se archiva.'),
    @('Auditoría', 'La auditoría de empresa y la global registran quién hizo qué y cuándo; la global no se puede editar.'),
    @('Cálculos', 'Subtotal, descuento, base imponible, impuesto y total se calculan en el servidor y se guardan.'),
    @('Stock', 'Se bloquea el registro durante la operación para impedir stock negativo en operaciones simultáneas.'),
    @('CSRF', 'El panel web exige token CSRF en operaciones de escritura; la API de Postman usa HTTP Basic sin sesión.'),
    @('Correo', 'No hay servidor SMTP: los correos se simulan en la consola. En la base solo se guarda destino, asunto y estado, nunca el código.')) @(2600, 6426)
Salto

# ======================================================================= 9
H1 '9. Postman: importar, configurar y ejecutar'
H2 '9.1 Archivos'
P 'Están en `D:\UNSM\LP3\proyecto grupal\PanaderiaPasteleria\postman\`:'
T @('Archivo', 'Contenido') @(
    @('Plataforma.postman_collection.json', 'Colección nueva: plataforma (SUPERADMIN) y administrador. 6 carpetas, 52 peticiones con pruebas automáticas.'),
    @('Plataforma.postman_environment.json', 'Entorno nuevo con las variables de la colección nueva.'),
    @('Panaderia.postman_collection.json y Panaderia.postman_environment.json', 'Colección anterior (circuito de negocio). Sigue vigente.')) @(3600, 5426)
H2 '9.2 Importar'
N @('En Postman pulsar **Import** (arriba a la izquierda).', 'Arrastrar los dos archivos `Plataforma.*` (colección y entorno) o elegirlos con *Files*.', 'Comprobar que en *Collections* aparece **Panadería · Plataforma (SUPERADMIN y ADMIN)** y en *Environments* **Panadería · Plataforma**.', 'Seleccionar el entorno en el selector de arriba a la derecha (por defecto dice "No environment").')
Nota 'Si importó la colección con nombres de caracteres extraños, elimínela e impórtela de nuevo: los archivos ya fueron regenerados con la codificación correcta.'
H2 '9.3 Variables del entorno'
T @('Variable', 'Uso', 'Quién la llena') @(
    @('baseUrl', 'Dirección de la aplicación (http://localhost:2450)', 'Usted'),
    @('superUser / superPassword', 'Credenciales del SUPERADMIN (superadmin / (clave configurada en APP_SUPERADMIN_PASSWORD))', 'Usted; deben coincidir con la aplicación'),
    @('ruc, adminUser, correo, adminPass', 'Datos únicos de la empresa de prueba', 'Se generan solos en la petición 01-02'),
    @('empresaId, adminTemp', 'ID de la empresa creada y clave temporal del administrador', 'Se guardan solos'),
    @('codigo, codigoRec', 'Códigos de verificación y recuperación', 'Se guardan solos si `APP_CORREO_EXPONER_CODIGO=true`; si no, cópielos de la consola'),
    @('sucId, cajeroId, respaldoId', 'IDs usados por pasos posteriores', 'Se guardan solos')) @(2700, 3926, 2400)
H2 '9.4 Antes de ejecutar'
N @('Reiniciar la aplicación con la versión nueva (la de 8081 es la antigua y no tiene `/api/superadmin`).', 'Verificar que el puerto de `baseUrl` coincida con el de la aplicación.', 'Enviar **01 · Plataforma → Quién soy**. Debe responder 200. Un 401 indica contraseña distinta; un error de conexión o 404 indica aplicación apagada o versión vieja.')
H2 '9.5 Ejecutar la colección'
P '**Todo de una vez:** clic derecho en la colección, *Run collection*, dejar las carpetas 01 a 06 en orden y pulsar *Run*. Cada petición muestra sus pruebas en verde o rojo.'
P '**Paso a paso (recomendado para exponer):** abrir cada petición y pulsar *Send*, en el orden de las carpetas.'
H2 '9.6 Qué hace cada carpeta'
T @('Carpeta', 'Peticiones principales', 'Qué demuestra') @(
    @('01 · Plataforma (SUPERADMIN)', 'Quién soy; registrar empresa con administrador; RUC duplicado (409) e inválido (400); listar; detalle; editar; deshabilitar y rehabilitar módulo; módulo obligatorio (409); dependencia (409)', 'Alta de empresas y administrador inicial; control de módulos'),
    @('02 · Primer acceso del ADMIN', 'Operar con clave temporal (403); cambiar clave (204); operar sin correo verificado (403); registrar correo; código incorrecto (409); verificar; operar; asistente; módulos', 'Cambio obligatorio de contraseña y verificación del correo'),
    @('03 · Configuración, delivery y personal', 'Sucursal con delivery; zona con tarifa; zona sin tarifa (400); alta de cajero; listar personal; restablecer clave; desbloquear; accesos', 'Delivery, personal y seguridad de cuenta'),
    @('04 · Recuperar contraseña (público)', 'Solicitar código con correo desconocido y con correo verificado; código incorrecto (409); confirmar; ingresar con la nueva clave', 'Recuperación sin revelar qué correos existen'),
    @('05 · Estado, baja y exportación', 'Suspender (sin motivo 400, con motivo 200); ADMIN sin acceso (401); reactivar; consecuencias de la baja; solicitar baja; ver solicitudes; exportar CSV y JSON; procesar baja a ARCHIVADA; reactivar; cambiar clave', 'Ciclo de vida completo de una empresa'),
    @('06 · Auditoría y respaldos', 'Auditoría de la empresa y por categoría; generar respaldo; listar; verificar integridad; ADMIN sin acceso a plataforma (403)', 'Trazabilidad y respaldos')) @(2400, 4326, 2300)
H2 '9.7 Códigos de respuesta'
T @('Código', 'Significado en este sistema') @(
    @('200 / 201 / 204', 'Operación correcta / registro creado / correcta sin contenido'),
    @('400', 'Datos inválidos o faltantes. La respuesta indica el campo.'),
    @('401', 'Credenciales incorrectas, cuenta bloqueada o empresa sin acceso.'),
    @('403', 'Sin permiso por rol, contraseña temporal pendiente, correo sin verificar o módulo deshabilitado.'),
    @('404', 'Registro inexistente o de otra empresa.'),
    @('409', 'Regla de negocio incumplida: duplicado, estado no permitido, código inválido.')) @(2200, 6826)
Salto

# ======================================================================= 10
H1 '10. Postman: crear tus propias peticiones'
H2 '10.1 Pasos'
N @('Clic derecho en la colección, **Add request**, y darle nombre.', 'Elegir el método (GET, POST, PUT, DELETE) y escribir la URL, por ejemplo `{{baseUrl}}/api/gestion/clientes`.', 'Pestaña **Authorization**: tipo *Basic Auth*, usuario y contraseña (`admin1` / `admin123`, o `{{superUser}}` / `{{superPassword}}`).', 'En POST o PUT, pestaña **Body**: *raw* y formato *JSON*, y escribir el cuerpo.', 'Pulsar **Send**. 201 significa creado; 400 trae el motivo en la respuesta.')
Nota 'Importante: algunos formularios exigen enviar todos los campos booleanos (por ejemplo activo y requiereReferencia). Si falta alguno, el servidor responde 400 "JSON mal formado".'
H2 '10.2 Ejemplos'
P '**Crear un cliente** (ADMIN):'
C @('POST {{baseUrl}}/api/gestion/clientes   (Basic: admin1 / admin123)', '{ "nombre": "Cliente de prueba", "documento": "12345678", "contacto": "999111222", "activo": true }')
P '**Crear una sucursal**:'
C @('POST {{baseUrl}}/api/gestion/configuracion', '{ "tipo": "SUCURSAL", "nombre": "Sede Norte", "activo": true, "requiereReferencia": false }')
P '**Registrar una empresa** (SUPERADMIN):'
C @('POST {{baseUrl}}/api/superadmin/empresas   (Basic: superadmin)', '{ "ruc": "20999888777", "razonSocial": "Panadería Mi Prueba SAC" }')
H2 '10.3 Escribir pruebas automáticas en una petición'
P 'En la pestaña **Tests** de una petición se puede validar la respuesta y guardar datos para la siguiente:'
C @("pm.test('Creado', () => pm.response.to.have.status(201));", "pm.environment.set('miId', pm.response.json().id);")
P 'Luego, en otra petición, se usa `{{miId}}` en la URL o el cuerpo.'
H2 '10.4 Endpoints principales'
T @('Método y ruta', 'Rol', 'Función') @(
    @('GET /api/auth/me', 'Cualquiera', 'Quién soy'),
    @('POST /api/auth/recuperar', 'Público', 'Solicitar código de recuperación'),
    @('POST /api/auth/recuperar/confirmar', 'Público', 'Definir nueva contraseña con el código'),
    @('GET, POST /api/superadmin/empresas', 'SUPERADMIN', 'Listar y registrar empresas'),
    @('GET, PUT /api/superadmin/empresas/{id}', 'SUPERADMIN', 'Detalle y edición'),
    @('POST /api/superadmin/empresas/{id}/estado', 'SUPERADMIN', 'Cambiar estado'),
    @('GET, PUT /api/superadmin/empresas/{id}/modulos', 'SUPERADMIN', 'Consultar y cambiar módulos'),
    @('POST /api/superadmin/empresas/{id}/administrador', 'SUPERADMIN', 'Crear administrador inicial'),
    @('POST /api/superadmin/empresas/{id}/baja/procesar', 'SUPERADMIN', 'Procesar baja'),
    @('POST /api/superadmin/empresas/{id}/reactivar', 'SUPERADMIN', 'Reactivar empresa archivada'),
    @('GET /api/superadmin/auditoria', 'SUPERADMIN', 'Auditoría global con filtros'),
    @('POST, GET /api/superadmin/respaldos', 'SUPERADMIN', 'Generar y listar respaldos'),
    @('POST /api/gestion/clave', 'Usuario de empresa', 'Cambiar contraseña'),
    @('POST /api/gestion/correo-recuperacion y /verificar', 'Usuario de empresa', 'Registrar y verificar correo'),
    @('GET /api/gestion/asistente', 'ADMIN', 'Configuración pendiente'),
    @('GET, POST, DELETE /api/gestion/baja', 'ADMIN principal', 'Consultar, solicitar o retirar la baja'),
    @('GET /api/gestion/exportacion?tipo=&formato=', 'ADMIN', 'Exportar datos en csv o json'),
    @('GET /api/gestion/accesos', 'ADMIN', 'Historial de accesos'),
    @('GET /api/gestion/{modulo}', 'Según rol', 'Listar: clientes, proveedores, configuracion, compras, recetas, produccion, ventas, cajas, comprobantes, mermas, auditoria'),
    @('POST /api/gestion/{modulo}', 'Según rol', 'Crear en ese módulo'),
    @('GET, POST /api/productos, /api/insumos, /api/pedidos', 'ADMIN / CAJERO', 'API original de productos, insumos y pedidos')) @(3900, 1700, 3426)
Nota 'La documentación interactiva de productos, insumos y pedidos está en http://localhost:2450/swagger-ui.html (pide usuario y contraseña).'
Salto

# ======================================================================= 11
H1 '11. Cómo comprobar los datos en MySQL'
P 'Abra MySQL Workbench, conéctese al servidor local y ejecute las consultas sobre `panaderia_db`. Después de cada petición, vuelva a ejecutar la consulta para refrescar.'
C @('USE panaderia_db;', 'SELECT id, ruc, razon_social, estado_empresa FROM empresa ORDER BY id DESC;', 'SELECT username, rol, principal, correo_verificado, activo FROM usuarios ORDER BY id DESC;', 'SELECT modulo, activo FROM modulo_empresa WHERE empresa_id = 3;', 'SELECT accion, usuario, empresa_nombre, creado FROM auditoria_global ORDER BY id DESC;', 'SELECT evento, usuario, creado FROM acceso_usuario ORDER BY id DESC;', 'SELECT estado, solicitada_por, estado_final FROM solicitud_baja;', 'SELECT archivo, tamano_bytes, resultado, integro FROM respaldo_sistema;')
T @('Tabla', 'Contiene') @(
    @('empresa', 'Empresas y su estado de ciclo de vida'),
    @('usuarios', 'Usuarios de todas las empresas y la cuenta de plataforma (empresa_id nulo)'),
    @('modulo_empresa', 'Módulos habilitados o deshabilitados por empresa'),
    @('solicitud_baja', 'Solicitudes de baja y su resolución'),
    @('auditoria_global', 'Auditoría de plataforma (inmutable)'),
    @('auditoria', 'Auditoría por empresa'),
    @('acceso_usuario', 'Historial de accesos'),
    @('token_seguridad', 'Códigos de verificación y recuperación (solo hash)'),
    @('notificacion_correo', 'Correos emitidos (sin cuerpo)'),
    @('respaldo_sistema', 'Constancia de cada respaldo'),
    @('producto, insumo, cliente, proveedor, compra, venta, caja, comprobante, orden_produccion, merma, pedido…', 'Datos operativos de las empresas')) @(3300, 5726)
P 'Para ver todas las tablas: `SHOW TABLES;`. Para ver las columnas de una: `DESCRIBE cliente;`.'
Salto

# ======================================================================= 12
H1 '12. Pruebas automáticas'
T @('Prueba', 'Cómo ejecutarla', 'Qué cubre') @(
    @('Extremo a extremo (PowerShell)', 'powershell -ExecutionPolicy Bypass -File pruebas\plataforma.ps1 -BaseUrl http://localhost:2450 -SuperPassword "..."', '160 verificaciones: plataforma, cuentas, módulos, bajas, respaldos y regresión de venta. Escribe docs\evidencia\plataforma-evidencia.json.'),
    @('Java (JUnit)', './mvnw test', '21 pruebas: cálculo de ventas, pedidos, estados, módulos, exportación CSV segura y arranque del contexto.'),
    @('Postman', 'Collection Runner', '52 peticiones con pruebas por respuesta.')) @(2300, 3600, 3126)
Nota 'Estas pruebas crean datos nuevos. Ejecútelas en una base de pruebas, no en la base de la presentación. Para Java, apunte la variable DB_URL a una base de pruebas porque el contexto se conecta a MySQL.'

# ======================================================================= 13
H1 '13. Cobertura de requerimientos y pendientes'
P '**82 de 125 requerimientos implementados (65,6 %)**; 17 parciales y 27 pendientes. El detalle por requerimiento está en `docs/MATRIZ-REQUERIMIENTOS.md`.'
H2 '13.1 Pendientes principales'
B @('Restauración de respaldos (RF-AU-04).', 'Lotes, vencimientos y FEFO (RF-IS-02, RF-IN-03, RF-IN-08).', 'Promociones y cupones (RF-DS-02 a RF-DS-05).', 'Planificación de producción por capacidad (RF-PP-01 a RF-PP-07).', 'Devoluciones y ventas al crédito (RF-VE-06, RF-VE-07).', 'Notas de crédito e integración de facturación electrónica (RF-FC-05, RF-FC-06).', 'Asignación y confirmación de entregas (RF-DE-03, RF-DE-04).', 'Exportación en PDF, envío real de correos (SMTP) y permisos personalizados por usuario.')
H2 '13.2 Alcances parciales que conviene decir en la exposición'
B @('El comprobante es **local**: no tiene validez tributaria electrónica.', 'Los correos se **simulan** en consola; el envío real requiere un servidor SMTP.', 'Al procesar una baja no hay catálogo público, notificaciones ni integraciones que desactivar, porque esas funciones aún no existen.')

# ======================================================================= 14
H1 '14. Problemas frecuentes'
T @('Síntoma', 'Causa probable', 'Solución') @(
    @('Error al iniciar: Access denied for user root', 'La contraseña de MySQL no coincide con la de application.properties', 'Poner la clave correcta en DB_PASSWORD o en el archivo'),
    @('Communications link failure', 'MySQL apagado o puerto distinto', 'Iniciar el servicio MySQL80; revisar el puerto 3306'),
    @('Postman: 401 en Quién soy', 'superPassword distinta a la de la aplicación', 'Igualar el valor en el entorno'),
    @('Postman: 404 en /api/superadmin', 'Se está usando la aplicación antigua (puerto 8081)', 'Detenerla y arrancar la nueva en 8080'),
    @('Postman: variables vacías ({{adminTemp}})', 'Se saltó una petición anterior', 'Volver a ejecutar desde la carpeta 01'),
    @('403 "Cambie su contraseña temporal"', 'Cuenta con clave temporal pendiente', 'Cambiarla con POST /api/gestion/clave'),
    @('403 "Verifique su correo de recuperación"', 'Administrador nuevo sin correo verificado', 'Registrar y verificar el correo'),
    @('403 "módulo deshabilitado"', 'El SUPERADMIN apagó ese módulo', 'Habilitarlo en /superadmin → empresa → Módulos'),
    @('400 "JSON mal formado"', 'Falta un campo booleano obligatorio o hay una coma de más', 'Enviar todos los campos del formulario'),
    @('Cuenta bloqueada (401 con clave correcta)', '5 intentos fallidos', 'Esperar 15 minutos o desbloquear desde el panel'),
    @('No llega el código de verificación', 'No hay SMTP: se simula', 'Leerlo en la consola ([CORREO SIMULADO]) o activar APP_CORREO_EXPONER_CODIGO')) @(2700, 3200, 3126)

# ======================================================================= 15
H1 '15. Avisos importantes'
B @('**Contraseña de MySQL versionada:** `application.properties` contiene la clave por defecto de la base. Antes de compartir o publicar el repositorio, muévala a una variable de entorno.',
    '**Contraseña del SUPERADMIN:** `(clave configurada en APP_SUPERADMIN_PASSWORD)` es solo de desarrollo y está en `.env` (ignorado por git) y en el entorno de Postman. Cámbiela antes de presentar.',
    '**`APP_CORREO_EXPONER_CODIGO=true` es solo para desarrollo:** con esa opción, quien conozca un correo verificado podría restablecer esa cuenta. En producción debe ser false.',
    '**Respaldos:** la carpeta `respaldos/` contiene hashes de contraseñas y está excluida de git. No la comparta.',
    '**Bases de datos de prueba:** durante la verificación se crearon `panaderia_copia`, `panaderia_nueva` y `panaderia_nueva2`. Pueden eliminarse desde Workbench (`DROP DATABASE`).',
    '**Aplicación antigua en el puerto 8081:** corresponde a la versión previa; deténgala antes de usar la nueva.',
    '**Migración:** al primer arranque sobre `panaderia_db` se aplica la migración automática (columnas, estados y administrador principal de las empresas existentes). Se recomienda un respaldo previo.')

# ======================================================================= ARCHIVO
$ns = 'xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"'
$sect = '<w:sectPr><w:footerReference w:type="default" r:id="rId3"/><w:pgSz w:w="11906" w:h="16838"/><w:pgMar w:top="1440" w:right="1440" w:bottom="1440" w:left="1440" w:header="708" w:footer="708" w:gutter="0"/></w:sectPr>'
$document = "<?xml version=`"1.0`" encoding=`"UTF-8`" standalone=`"yes`"?><w:document $ns><w:body>$($cuerpo.ToString())$sect</w:body></w:document>"

function Estilo([string]$id, [string]$nombre, [string]$ppr, [string]$rpr, [string]$base = 'Normal', [string]$extra = '') {
    "<w:style w:type=`"paragraph`" w:styleId=`"$id`"><w:name w:val=`"$nombre`"/><w:basedOn w:val=`"$base`"/>$extra<w:qFormat/><w:pPr>$ppr</w:pPr><w:rPr>$rpr</w:rPr></w:style>"
}
$fuente = '<w:rFonts w:ascii="Arial" w:hAnsi="Arial" w:cs="Arial"/>'
$styles = "<?xml version=`"1.0`" encoding=`"UTF-8`" standalone=`"yes`"?><w:styles $ns><w:docDefaults><w:rPrDefault><w:rPr>$fuente<w:sz w:val=`"21`"/><w:szCs w:val=`"21`"/><w:lang w:val=`"es-PE`"/></w:rPr></w:rPrDefault><w:pPrDefault><w:pPr><w:spacing w:after=`"120`" w:line=`"276`" w:lineRule=`"auto`"/></w:pPr></w:pPrDefault></w:docDefaults>" +
    '<w:style w:type="paragraph" w:default="1" w:styleId="Normal"><w:name w:val="Normal"/><w:qFormat/></w:style>' +
    (Estilo 'Title' 'Title' '<w:spacing w:before="0" w:after="240"/>' "$fuente<w:b/><w:color w:val=`"0D47A1`"/><w:sz w:val=`"56`"/>") +
    (Estilo 'Subtitle' 'Subtitle' '<w:spacing w:after="480"/>' "$fuente<w:color w:val=`"1565C0`"/><w:sz w:val=`"30`"/>") +
    (Estilo 'Heading1' 'heading 1' '<w:keepNext/><w:spacing w:before="360" w:after="160"/><w:pBdr><w:bottom w:val="single" w:sz="8" w:space="2" w:color="1565C0"/></w:pBdr><w:outlineLvl w:val="0"/>' "$fuente<w:b/><w:color w:val=`"0D47A1`"/><w:sz w:val=`"34`"/>") +
    (Estilo 'Heading2' 'heading 2' '<w:keepNext/><w:spacing w:before="260" w:after="100"/><w:outlineLvl w:val="1"/>' "$fuente<w:b/><w:color w:val=`"1565C0`"/><w:sz w:val=`"26`"/>") +
    (Estilo 'Heading3' 'heading 3' '<w:keepNext/><w:spacing w:before="200" w:after="80"/><w:outlineLvl w:val="2"/>' "$fuente<w:b/><w:color w:val=`"16243A`"/><w:sz w:val=`"22`"/>") +
    (Estilo 'ListParagraph' 'List Paragraph' '<w:spacing w:after="60"/><w:ind w:left="720"/>' '') +
    (Estilo 'Codigo' 'Codigo' '<w:shd w:val="clear" w:color="auto" w:fill="F0F5FC"/><w:spacing w:before="0" w:after="0" w:line="240" w:lineRule="auto"/><w:ind w:left="240" w:right="240"/>' '<w:rFonts w:ascii="Consolas" w:hAnsi="Consolas" w:cs="Consolas"/><w:sz w:val="18"/>') +
    (Estilo 'Nota' 'Nota' '<w:pBdr><w:left w:val="single" w:sz="18" w:space="8" w:color="90B8EA"/></w:pBdr><w:spacing w:before="80" w:after="120"/><w:ind w:left="240"/>' '<w:i/><w:color w:val="4A5F7D"/><w:sz w:val="19"/>') +
    '</w:styles>'

function Nivel([string]$fmt, [string]$texto) { "<w:lvl w:ilvl=`"0`"><w:start w:val=`"1`"/><w:numFmt w:val=`"$fmt`"/><w:lvlText w:val=`"$texto`"/><w:lvlJc w:val=`"left`"/><w:pPr><w:ind w:left=`"720`" w:hanging=`"360`"/></w:pPr></w:lvl>" }
$numbering = "<?xml version=`"1.0`" encoding=`"UTF-8`" standalone=`"yes`"?><w:numbering $ns>" +
    "<w:abstractNum w:abstractNumId=`"0`"><w:multiLevelType w:val=`"hybridMultilevel`"/>$(Nivel 'bullet' ([string][char]0x2022))</w:abstractNum>" +
    "<w:abstractNum w:abstractNumId=`"1`"><w:multiLevelType w:val=`"hybridMultilevel`"/>$(Nivel 'decimal' '%1.')</w:abstractNum>" +
    '<w:num w:numId="1"><w:abstractNumId w:val="0"/></w:num>' +
    ((1..$script:listas | ForEach-Object { "<w:num w:numId=`"$(10 + $_)`"><w:abstractNumId w:val=`"1`"/><w:lvlOverride w:ilvl=`"0`"><w:startOverride w:val=`"1`"/></w:lvlOverride></w:num>" }) -join '') +
    '</w:numbering>'
# Las listas numeradas deben reiniciar su conteo: cada bloque N usa un num propio
$footer = "<?xml version=`"1.0`" encoding=`"UTF-8`" standalone=`"yes`"?><w:ftr $ns><w:p><w:pPr><w:jc w:val=`"center`"/></w:pPr><w:r><w:rPr><w:sz w:val=`"18`"/><w:color w:val=`"4A5F7D`"/></w:rPr><w:t xml:space=`"preserve`">Sistema de panadería y pastelería · Manual · Página </w:t></w:r><w:r><w:rPr><w:sz w:val=`"18`"/><w:color w:val=`"4A5F7D`"/></w:rPr><w:fldChar w:fldCharType=`"begin`"/></w:r><w:r><w:rPr><w:sz w:val=`"18`"/></w:rPr><w:instrText xml:space=`"preserve`"> PAGE </w:instrText></w:r><w:r><w:rPr><w:sz w:val=`"18`"/></w:rPr><w:fldChar w:fldCharType=`"separate`"/></w:r><w:r><w:rPr><w:sz w:val=`"18`"/></w:rPr><w:t>1</w:t></w:r><w:r><w:rPr><w:sz w:val=`"18`"/></w:rPr><w:fldChar w:fldCharType=`"end`"/></w:r></w:p></w:ftr>"
$tipos = '<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/><Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/><Override PartName="/word/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.styles+xml"/><Override PartName="/word/numbering.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.numbering+xml"/><Override PartName="/word/footer1.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.footer+xml"/></Types>'
$relsRaiz = '<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/></Relationships>'
$relsDoc = '<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/><Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/numbering" Target="numbering.xml"/><Relationship Id="rId3" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/footer" Target="footer1.xml"/></Relationships>'

foreach ($x in $document, $styles, $numbering, $footer) { $null = [xml]$x }   # falla aquí si algún XML está mal formado

if (Test-Path $salida) { Remove-Item $salida }
$zip = [IO.Compression.ZipFile]::Open($salida, 'Create')
$utf8 = New-Object Text.UTF8Encoding($false)
foreach ($par in @(@('[Content_Types].xml', $tipos), @('_rels/.rels', $relsRaiz), @('word/document.xml', $document), @('word/styles.xml', $styles), @('word/numbering.xml', $numbering), @('word/footer1.xml', $footer), @('word/_rels/document.xml.rels', $relsDoc))) {
    $e = $zip.CreateEntry($par[0]); $s = $e.Open(); $b = $utf8.GetBytes($par[1]); $s.Write($b, 0, $b.Length); $s.Dispose()
}
$zip.Dispose()
Write-Host "Generado: $((Resolve-Path $salida).Path)"
