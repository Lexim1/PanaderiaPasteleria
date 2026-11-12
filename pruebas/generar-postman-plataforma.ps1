# Genera postman\Plataforma.postman_collection.json y postman\Plataforma.postman_environment.json
# Uso: powershell -ExecutionPolicy Bypass -File pruebas\generar-postman-plataforma.ps1
$ErrorActionPreference = 'Stop'
$destino = Join-Path $PSScriptRoot '..\postman'

function Auth([string]$u, [string]$p) {
    @{ type = 'basic'; basic = @(@{ key = 'username'; value = $u; type = 'string' }, @{ key = 'password'; value = $p; type = 'string' }) }
}
$SUP = Auth '{{superUser}}' '{{superPassword}}'
$ADM = Auth '{{adminUser}}' '{{adminPass}}'
$ADT = Auth '{{adminUser}}' '{{adminTemp}}'

function Req([string]$nombre, [string]$metodo, [string]$ruta, $auth, $cuerpo = $null, [string[]]$tests = @(), [string[]]$pre = @()) {
    $req = @{ method = $metodo; header = @(@{ key = 'Content-Type'; value = 'application/json' }); url = '{{baseUrl}}' + $ruta }
    if ($auth) { $req['auth'] = $auth } else { $req['auth'] = @{ type = 'noauth' } }
    if ($null -ne $cuerpo) { $req['body'] = @{ mode = 'raw'; raw = ($cuerpo | ConvertTo-Json -Depth 8) } }
    $eventos = @()
    if ($pre.Count) { $eventos += , @{ listen = 'prerequest'; script = @{ type = 'text/javascript'; exec = @($pre) } } }
    if ($tests.Count) { $eventos += , @{ listen = 'test'; script = @{ type = 'text/javascript'; exec = @($tests) } } }
    @{ name = $nombre; event = $eventos; request = $req }
}
function Estado([string]$titulo, [int]$codigo) { "pm.test('$titulo', () => pm.response.to.have.status($codigo));" }
function Carpeta([string]$nombre, [string]$desc, $items) { @{ name = $nombre; description = $desc; item = @($items) } }

$c1 = Carpeta '01 · Plataforma (SUPERADMIN)' 'Alta de empresas y administrador inicial, módulos. Ejecutar en orden.' @(
    (Req 'Quién soy' GET '/api/auth/me' $SUP $null @((Estado 'SUPERADMIN autenticado' 200), "pm.test('rol SUPERADMIN', () => pm.expect(pm.response.json().rol).to.eql('SUPERADMIN'));")),
    (Req 'Registrar empresa + administrador inicial' POST '/api/superadmin/empresas' $SUP @{ ruc = '{{ruc}}'; razonSocial = 'Panadería {{ruc}} SAC'; nombreComercial = 'Pan {{ruc}}'; administrador = @{ username = '{{adminUser}}'; nombres = 'Rosa'; apellidos = 'Quispe'; correo = '{{correo}}' } } @(
        (Estado 'Empresa creada' 201), 'const j = pm.response.json();', "pm.environment.set('empresaId', j.id);", "pm.environment.set('adminTemp', j.administrador.claveTemporal);", "pm.test('clave temporal entregada una vez', () => pm.expect(j.administrador.claveTemporal).to.be.a('string'));") @(
        "const t = Date.now().toString();", "pm.environment.set('ruc', '3' + t.slice(-10));", "pm.environment.set('adminUser', 'admin.' + t.slice(-8));", "pm.environment.set('correo', 'admin.' + t.slice(-8) + '@ejemplo.pe');", "pm.environment.set('adminPass', 'Nueva-Clave-2026');")),
    (Req 'RUC duplicado (409)' POST '/api/superadmin/empresas' $SUP @{ ruc = '{{ruc}}'; razonSocial = 'Otra' } @((Estado 'RUC duplicado rechazado' 409))),
    (Req 'RUC inválido (400)' POST '/api/superadmin/empresas' $SUP @{ ruc = '12'; razonSocial = 'X' } @((Estado 'RUC inválido rechazado' 400))),
    (Req 'Listar empresas por RUC' GET '/api/superadmin/empresas?q={{ruc}}' $SUP $null @((Estado 'OK' 200), "pm.test('una coincidencia', () => pm.expect(pm.response.json().length).to.eql(1));")),
    (Req 'Detalle de empresa' GET '/api/superadmin/empresas/{{empresaId}}' $SUP $null @((Estado 'OK' 200), "pm.test('20 módulos', () => pm.expect(pm.response.json().modulos.length).to.eql(20));")),
    (Req 'Editar datos de empresa' PUT '/api/superadmin/empresas/{{empresaId}}' $SUP @{ razonSocial = 'Panadería {{ruc}} SAC'; nombreComercial = 'Pan Dorado' } @((Estado 'OK' 200))),
    (Req 'Deshabilitar módulo CLIENTES' PUT '/api/superadmin/empresas/{{empresaId}}/modulos' $SUP @{ modulos = @{ CLIENTES = $false } } @((Estado 'OK' 200))),
    (Req 'Módulo obligatorio no se deshabilita (409)' PUT '/api/superadmin/empresas/{{empresaId}}/modulos' $SUP @{ modulos = @{ USUARIOS = $false } } @((Estado 'Rechazado' 409))),
    (Req 'Dependencia: TRIBUTACION lo exige VENTAS (409)' PUT '/api/superadmin/empresas/{{empresaId}}/modulos' $SUP @{ modulos = @{ TRIBUTACION = $false } } @((Estado 'Rechazado' 409))),
    (Req 'Rehabilitar CLIENTES' PUT '/api/superadmin/empresas/{{empresaId}}/modulos' $SUP @{ modulos = @{ CLIENTES = $true } } @((Estado 'OK' 200))))

$c2 = Carpeta '02 · Primer acceso del ADMIN' 'Cambio de contraseña temporal y verificación del correo de recuperación.' @(
    (Req 'Con clave temporal no opera (403)' GET '/api/gestion/clientes' $ADT $null @((Estado 'Bloqueado hasta cambiar clave' 403))),
    (Req 'Cambiar contraseña temporal' POST '/api/gestion/clave' $ADT @{ actual = '{{adminTemp}}'; nueva = '{{adminPass}}' } @((Estado 'Clave cambiada' 204))),
    (Req 'Sin correo verificado no opera (403)' GET '/api/gestion/clientes' $ADM $null @((Estado 'Bloqueado hasta verificar correo' 403))),
    (Req 'Registrar correo de recuperación' POST '/api/gestion/correo-recuperacion' $ADM @{ correo = '{{correo}}' } @((Estado 'Código enviado' 200), "const j = pm.response.json(); if (j.codigoDemo) pm.environment.set('codigo', j.codigoDemo);")),
    (Req 'Código incorrecto (409)' POST '/api/gestion/correo-recuperacion/verificar' $ADM @{ codigo = '000000' } @((Estado 'Rechazado' 409))),
    (Req 'Verificar correo' POST '/api/gestion/correo-recuperacion/verificar' $ADM @{ codigo = '{{codigo}}' } @((Estado 'Verificado' 200))),
    (Req 'Ya opera' GET '/api/gestion/clientes' $ADM $null @((Estado 'OK' 200))),
    (Req 'Asistente de configuración' GET '/api/gestion/asistente' $ADM $null @((Estado 'OK' 200), "pm.test('hay pendientes', () => pm.expect(pm.response.json().pendientes.length).to.be.above(0));")),
    (Req 'Módulos habilitados' GET '/api/gestion/modulos' $ADM $null @((Estado 'OK' 200))))

$c3 = Carpeta '03 · Configuración, delivery y personal (ADMIN)' 'Sucursal con delivery, zona con tarifa, personal, bloqueo y accesos.' @(
    (Req 'Sucursal con delivery' POST '/api/gestion/configuracion' $ADM @{ tipo = 'SUCURSAL'; nombre = 'Sede Central'; activo = $true; requiereReferencia = $false; deliveryHabilitado = $true } @((Estado 'Creada' 201), "pm.environment.set('sucId', pm.response.json().id);")),
    (Req 'Zona de delivery con tarifa' POST '/api/gestion/configuracion' $ADM @{ tipo = 'ZONA_DELIVERY'; nombre = 'Centro'; sucursalId = '{{sucId}}'; tarifa = 3.5; activo = $true; requiereReferencia = $false } @((Estado 'Creada' 201))),
    (Req 'Zona sin tarifa (400)' POST '/api/gestion/configuracion' $ADM @{ tipo = 'ZONA_DELIVERY'; nombre = 'Sin tarifa'; sucursalId = '{{sucId}}'; activo = $true; requiereReferencia = $false } @((Estado 'Rechazada' 400))),
    (Req 'Alta de cajero' POST '/api/gestion/usuarios' $ADM @{ username = 'cajero.{{ruc}}'; nombres = 'Luis'; apellidos = 'Soto'; rol = 'CAJERO'; activo = $true } @((Estado 'Creado' 201), "pm.environment.set('cajeroId', pm.response.json().id);")),
    (Req 'Listar personal' GET '/api/gestion/usuarios' $ADM $null @((Estado 'OK' 200), "pm.test('hay un principal', () => pm.expect(pm.response.json().some(u => u.principal)).to.be.true);")),
    (Req 'Restablecer clave del cajero' POST '/api/gestion/usuarios/{{cajeroId}}/restablecer-clave' $ADM $null @((Estado 'OK' 200))),
    (Req 'Desbloquear cajero' POST '/api/gestion/usuarios/{{cajeroId}}/desbloquear' $ADM $null @((Estado 'OK' 200))),
    (Req 'Historial de accesos' GET '/api/gestion/accesos' $ADM $null @((Estado 'OK' 200))))

$c4 = Carpeta '04 · Recuperar contraseña (público)' 'No revela si el correo existe. El código se devuelve solo si app.correo.exponer-codigo=true; si no, está en la consola.' @(
    (Req 'Solicitar código (correo desconocido)' POST '/api/auth/recuperar' $null @{ correo = 'no.existe@ejemplo.pe' } @((Estado 'Respuesta genérica' 200))),
    (Req 'Solicitar código (correo verificado)' POST '/api/auth/recuperar' $null @{ correo = '{{correo}}' } @((Estado 'OK' 200), "const j = pm.response.json(); if (j.codigoDemo) pm.environment.set('codigoRec', j.codigoDemo);")),
    (Req 'Confirmar con código incorrecto (409)' POST '/api/auth/recuperar/confirmar' $null @{ correo = '{{correo}}'; codigo = '000000'; nueva = 'Recuperada-2026!' } @((Estado 'Rechazado' 409))),
    (Req 'Confirmar recuperación' POST '/api/auth/recuperar/confirmar' $null @{ correo = '{{correo}}'; codigo = '{{codigoRec}}'; nueva = 'Recuperada-2026!' } @((Estado 'Contraseña restablecida' 200), "pm.environment.set('adminPass', 'Recuperada-2026!');")),
    (Req 'Ingresa con la nueva contraseña' GET '/api/gestion/cuenta' $ADM $null @((Estado 'OK' 200))))

$c5 = Carpeta '05 · Estado, baja y exportación' 'Suspensión, baja del servicio, exportación de datos y reactivación.' @(
    (Req 'Suspender sin motivo (400)' POST '/api/superadmin/empresas/{{empresaId}}/estado' $SUP @{ estado = 'SUSPENDIDA' } @((Estado 'Rechazado' 400))),
    (Req 'Suspender empresa' POST '/api/superadmin/empresas/{{empresaId}}/estado' $SUP @{ estado = 'SUSPENDIDA'; motivo = 'Falta de pago' } @((Estado 'OK' 200))),
    (Req 'ADMIN de empresa suspendida no ingresa (401)' GET '/api/gestion/cuenta' $ADM $null @((Estado 'Sin acceso' 401))),
    (Req 'Reactivar (ACTIVA)' POST '/api/superadmin/empresas/{{empresaId}}/estado' $SUP @{ estado = 'ACTIVA'; motivo = 'Pago regularizado' } @((Estado 'OK' 200))),
    (Req 'Consecuencias de la baja' GET '/api/gestion/baja' $ADM $null @((Estado 'OK' 200))),
    (Req 'Solicitar baja del servicio' POST '/api/gestion/baja' $ADM @{ password = '{{adminPass}}'; confirmar = $true; motivo = 'Cierre del negocio' } @((Estado 'Solicitud registrada' 201))),
    (Req 'SUPERADMIN ve solicitudes de baja' GET '/api/superadmin/bajas' $SUP $null @((Estado 'OK' 200))),
    (Req 'Exportar productos (CSV)' GET '/api/gestion/exportacion?tipo=productos&formato=csv' $ADM $null @((Estado 'OK' 200), "pm.test('es CSV', () => pm.expect(pm.response.headers.get('Content-Type')).to.include('text/csv'));")),
    (Req 'Exportar ventas (JSON)' GET '/api/gestion/exportacion?tipo=ventas&formato=json' $ADM $null @((Estado 'OK' 200))),
    (Req 'Procesar baja: ARCHIVADA' POST '/api/superadmin/empresas/{{empresaId}}/baja/procesar' $SUP @{ estadoFinal = 'ARCHIVADA'; motivo = 'Baja aprobada tras exportar datos' } @((Estado 'OK' 200))),
    (Req 'ADMIN de empresa archivada no ingresa (401)' GET '/api/gestion/cuenta' $ADM $null @((Estado 'Sin acceso' 401))),
    (Req 'Reactivar empresa archivada' POST '/api/superadmin/empresas/{{empresaId}}/reactivar' $SUP @{ motivo = 'Vuelve a contratar el servicio' } @((Estado 'OK' 200), "pm.environment.set('adminTemp', pm.response.json().administrador.claveTemporal);")),
    (Req 'ADMIN cambia la nueva clave temporal' POST '/api/gestion/clave' $ADT @{ actual = '{{adminTemp}}'; nueva = 'Final-Clave-2026!' } @((Estado 'OK' 204), "pm.environment.set('adminPass', 'Final-Clave-2026!');")))

$c6 = Carpeta '06 · Auditoría y respaldos (SUPERADMIN)' 'Auditoría global inmutable y respaldos con SHA-256.' @(
    (Req 'Auditoría global de la empresa' GET '/api/superadmin/auditoria?empresaId={{empresaId}}' $SUP $null @((Estado 'OK' 200), "pm.test('registra CREAR_EMPRESA', () => pm.expect(pm.response.json().some(a => a.accion === 'CREAR_EMPRESA')).to.be.true);")),
    (Req 'Auditoría por categoría' GET '/api/superadmin/auditoria?categoria=EMPRESA&limite=50' $SUP $null @((Estado 'OK' 200))),
    (Req 'Generar respaldo' POST '/api/superadmin/respaldos' $SUP $null @((Estado 'Creado' 201), "pm.environment.set('respaldoId', pm.response.json().id);", "pm.test('EXITOSO', () => pm.expect(pm.response.json().resultado).to.eql('EXITOSO'));")),
    (Req 'Listar respaldos' GET '/api/superadmin/respaldos' $SUP $null @((Estado 'OK' 200))),
    (Req 'Verificar integridad' POST '/api/superadmin/respaldos/{{respaldoId}}/verificar' $SUP $null @((Estado 'OK' 200), "pm.test('íntegro', () => pm.expect(pm.response.json().integro).to.be.true);")),
    (Req 'ADMIN no accede a la plataforma (403)' GET '/api/superadmin/empresas' $ADM $null @((Estado 'Prohibido' 403))))

$coleccion = @{
    info = @{ name = 'Panadería · Plataforma (SUPERADMIN y ADMIN)'; schema = 'https://schema.getpostman.com/json/collection/v2.1.0/collection.json'
        description = 'Ejecutar las carpetas 01 a 06 en orden con el Collection Runner. Cada ejecución crea una empresa nueva con RUC único. Requiere el entorno Plataforma y, para leer los códigos de verificación, APP_CORREO_EXPONER_CODIGO=true (o copiarlos de la consola).' }
    item = @($c1, $c2, $c3, $c4, $c5, $c6)
}
$entorno = @{
    name = 'Panadería · Plataforma'; _postman_variable_scope = 'environment'
    values = @(
        @{ key = 'baseUrl'; value = 'http://localhost:2450'; type = 'default'; enabled = $true },
        @{ key = 'superUser'; value = 'superadmin'; type = 'default'; enabled = $true },
        @{ key = 'superPassword'; value = ''; type = 'secret'; enabled = $true }
    ) + (@('empresaId', 'ruc', 'adminUser', 'adminTemp', 'adminPass', 'correo', 'codigo', 'codigoRec', 'sucId', 'cajeroId', 'respaldoId') | ForEach-Object { @{ key = $_; value = ''; type = 'default'; enabled = $true } })
}
$coleccion | ConvertTo-Json -Depth 20 | Set-Content (Join-Path $destino 'Plataforma.postman_collection.json') -Encoding UTF8
$entorno | ConvertTo-Json -Depth 5 | Set-Content (Join-Path $destino 'Plataforma.postman_environment.json') -Encoding UTF8
Write-Host 'Colección y entorno generados en postman\'
