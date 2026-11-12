<#
  Prueba de extremo a extremo de la plataforma: SUPERADMIN, ciclo de vida de empresas, módulos, ADMIN (primer acceso,
  correo de recuperación, recuperación de contraseña, baja, exportación, accesos, bloqueo), delivery y respaldos.

  Uso (con la aplicación en marcha):
    powershell -ExecutionPolicy Bypass -File pruebas\plataforma.ps1 -BaseUrl http://localhost:8080

  Requiere app.correo.exponer-codigo=true (APP_CORREO_EXPONER_CODIGO=true) para leer los códigos de verificación de la respuesta.
  Cada ejecución crea datos nuevos (RUC y usuarios con sufijo único); no borra nada.
#>
param(
    [string]$BaseUrl = 'http://localhost:8080',
    [string]$SuperUser = 'superadmin',
    [string]$SuperPassword = $env:APP_SUPERADMIN_PASSWORD,
    [string]$Salida = (Join-Path $PSScriptRoot '..\docs\evidencia\plataforma-evidencia.json')
)
$ErrorActionPreference = 'Stop'
if ([string]::IsNullOrWhiteSpace($SuperPassword)) {
    $secreto = Read-Host 'Contraseña de la cuenta de plataforma de pruebas' -AsSecureString
    $SuperPassword = [Net.NetworkCredential]::new('', $secreto).Password
}
$script:fallos = 0; $script:total = 0; $script:informe = @()

function Llamar([string]$metodo, [string]$ruta, [string]$usuario, [string]$clave, $cuerpo = $null, [switch]$crudo) {
    $h = @{}
    if ($usuario) { $h['Authorization'] = 'Basic ' + [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes("${usuario}:${clave}")) }
    $p = @{ Uri = "$BaseUrl$ruta"; Method = $metodo; Headers = $h; UseBasicParsing = $true; ContentType = 'application/json; charset=utf-8' }
    if ($null -ne $cuerpo) { $p['Body'] = [Text.Encoding]::UTF8.GetBytes(($cuerpo | ConvertTo-Json -Depth 8 -Compress)) }
    try { $r = Invoke-WebRequest @p; $estado = [int]$r.StatusCode; $texto = $r.Content; $tipo = $r.Headers['Content-Type'] }
    catch [System.Net.WebException] {
        $resp = $_.Exception.Response
        if (-not $resp) { throw }
        $estado = [int]$resp.StatusCode; $tipo = $resp.ContentType
        $texto = $_.ErrorDetails.Message
        if (-not $texto) { try { $texto = (New-Object IO.StreamReader($resp.GetResponseStream(), [Text.Encoding]::UTF8)).ReadToEnd() } catch { $texto = '' } }
    }
    $datos = $null
    if (-not $crudo -and $texto -and "$tipo" -like '*json*') { try { $datos = $texto | ConvertFrom-Json } catch { $datos = $null } }
    [pscustomobject]@{ Estado = $estado; Datos = $datos; Texto = $texto; Tipo = "$tipo" }
}

function Verificar([string]$nombre, [bool]$condicion, [string]$detalle = '') {
    $script:total++
    $estado = if ($condicion) { 'OK' } else { 'FALLO' }
    if (-not $condicion) { $script:fallos++ }
    $script:informe += [pscustomobject]@{ prueba = $nombre; resultado = $estado; detalle = $detalle }
    $color = if ($condicion) { 'Green' } else { 'Red' }
    Write-Host ("[{0}] {1}{2}" -f $estado, $nombre, $(if (-not $condicion -and $detalle) { "  -> $detalle" } else { '' })) -ForegroundColor $color
}
function Esperar([string]$nombre, $resp, [int]$esperado) { Verificar $nombre ($resp.Estado -eq $esperado) "HTTP $($resp.Estado), esperado $esperado. $($resp.Texto)" }

$u = [string]([DateTimeOffset]::UtcNow.ToUnixTimeMilliseconds())
$ruc = '3' + $u.Substring($u.Length - 10)
$adminUser = "admin.$($u.Substring($u.Length - 8))"
$claveNueva = 'Nueva-Clave-2026'
$correo = "admin.$($u.Substring($u.Length - 8))@ejemplo.pe"
$S = $SuperUser; $SP = $SuperPassword

Write-Host "`n== 1. Identidad y aislamiento del SUPERADMIN ==" -ForegroundColor Cyan
$r = Llamar GET '/api/auth/me' $S $SP; Esperar 'SUPERADMIN inicia sesión' $r 200
Verificar 'El rol devuelto es SUPERADMIN' ($r.Datos.rol -eq 'SUPERADMIN')
Esperar 'Sin credenciales: 401' (Llamar GET '/api/superadmin/empresas' $null $null) 401
Esperar 'ADMIN de empresa no accede a /api/superadmin (403)' (Llamar GET '/api/superadmin/empresas' 'admin1' 'admin123') 403
Esperar 'SUPERADMIN no opera datos de empresa: clientes (403)' (Llamar GET '/api/gestion/clientes' $S $SP) 403
Esperar 'SUPERADMIN no opera datos de empresa: productos (403)' (Llamar GET '/api/productos' $S $SP) 403

Write-Host "`n== 2. RF-PL-01 Registrar empresa + RF-AL-01 administrador inicial ==" -ForegroundColor Cyan
Esperar 'RUC inválido se rechaza (400)' (Llamar POST '/api/superadmin/empresas' $S $SP @{ ruc = '12'; razonSocial = 'X' }) 400
$cuerpo = @{ ruc = $ruc; razonSocial = "Panadería Prueba $u SAC"; nombreComercial = "Pan Prueba $u"; administrador = @{ username = $adminUser; nombres = 'Rosa'; apellidos = 'Quispe Vela'; correo = $correo } }
$r = Llamar POST '/api/superadmin/empresas' $S $SP $cuerpo; Esperar 'Empresa registrada con administrador inicial (201)' $r 201
$empresaId = $r.Datos.id; $claveTemporal = $r.Datos.administrador.claveTemporal
Verificar 'La empresa nace ACTIVA' ($r.Datos.estadoEmpresa -eq 'ACTIVA')
Verificar 'La contraseña temporal se entrega una vez' (-not [string]::IsNullOrEmpty($claveTemporal))
Verificar 'El administrador es principal' ($r.Datos.administrador.principal -eq $true)
Esperar 'RUC duplicado se rechaza (409)' (Llamar POST '/api/superadmin/empresas' $S $SP @{ ruc = $ruc; razonSocial = 'Otra' }) 409
Esperar 'Usuario duplicado se rechaza (409)' (Llamar POST "/api/superadmin/empresas/$empresaId/administrador" $S $SP @{ username = $adminUser; nombres = 'A'; apellidos = 'B' }) 409
$r = Llamar GET "/api/superadmin/empresas/$empresaId" $S $SP; Esperar 'Detalle de la empresa' $r 200
Verificar 'El detalle lista 20 módulos' ($r.Datos.modulos.Count -eq 20) "$($r.Datos.modulos.Count)"
$r = Llamar GET "/api/superadmin/empresas?q=$ruc" $S $SP; Verificar 'Búsqueda por RUC encuentra la empresa' ($r.Datos.Count -eq 1)
$r = Llamar POST '/api/superadmin/empresas' $S $SP @{ ruc = "4$($u.Substring($u.Length - 10))"; razonSocial = "Pendiente $u"; estadoInicial = 'PENDIENTE' }; Esperar 'Empresa PENDIENTE (201)' $r 201
$pendienteId = $r.Datos.id
Esperar 'No se crea administrador en empresa PENDIENTE (409)' (Llamar POST "/api/superadmin/empresas/$pendienteId/administrador" $S $SP @{ username = "pend.$u"; nombres = 'A'; apellidos = 'B' }) 409

Write-Host "`n== 3. RF-AL-03 / RF-AL-04 Primer acceso del administrador ==" -ForegroundColor Cyan
Esperar 'Con clave temporal no se accede a módulos (403)' (Llamar GET '/api/gestion/clientes' $adminUser $claveTemporal) 403
Esperar 'Clave nueva igual a la actual se rechaza (400)' (Llamar POST '/api/gestion/clave' $adminUser $claveTemporal @{ actual = $claveTemporal; nueva = $claveTemporal }) 400
Esperar 'Cambio de contraseña (204)' (Llamar POST '/api/gestion/clave' $adminUser $claveTemporal @{ actual = $claveTemporal; nueva = $claveNueva }) 204
Esperar 'La clave temporal queda invalidada (401)' (Llamar GET '/api/gestion/cuenta' $adminUser $claveTemporal) 401
Esperar 'Sin correo verificado no se opera (403)' (Llamar GET '/api/gestion/clientes' $adminUser $claveNueva) 403
$r = Llamar GET '/api/gestion/cuenta' $adminUser $claveNueva; Verificar 'La cuenta indica correo pendiente' ($r.Datos.requiereCorreo -eq $true -and $r.Datos.correoVerificado -eq $false)
Esperar 'Correo con formato inválido (400)' (Llamar POST '/api/gestion/correo-recuperacion' $adminUser $claveNueva @{ correo = 'no-es-correo' }) 400
$r = Llamar POST '/api/gestion/correo-recuperacion' $adminUser $claveNueva @{ correo = $correo }; Esperar 'Se envía código al correo (200)' $r 200
$codigo = $r.Datos.codigoDemo
Verificar 'El código tiene 6 dígitos (modo desarrollo)' ($codigo -match '^\d{6}$') "codigo=$codigo"
$mal = if ($codigo -eq '000000') { '111111' } else { '000000' }
Esperar 'Código incorrecto se rechaza (409)' (Llamar POST '/api/gestion/correo-recuperacion/verificar' $adminUser $claveNueva @{ codigo = $mal }) 409
Esperar 'Código verificado (200)' (Llamar POST '/api/gestion/correo-recuperacion/verificar' $adminUser $claveNueva @{ codigo = $codigo }) 200
Esperar 'Un código usado no sirve otra vez (409)' (Llamar POST '/api/gestion/correo-recuperacion/verificar' $adminUser $claveNueva @{ codigo = $codigo }) 409
Esperar 'Con correo verificado ya opera (200)' (Llamar GET '/api/gestion/clientes' $adminUser $claveNueva) 200

Write-Host "`n== 4. RF-AL-06 Asistente de configuración ==" -ForegroundColor Cyan
$r = Llamar GET '/api/gestion/asistente' $adminUser $claveNueva; Esperar 'Asistente de configuración' $r 200
Verificar 'Indica pendientes con acceso directo' ($r.Datos.pendientes.Count -gt 0 -and $r.Datos.pendientes[0].accesoDirecto)

Write-Host "`n== 5. RF-PL-03 Módulos por empresa ==" -ForegroundColor Cyan
$r = Llamar GET "/api/superadmin/empresas/$empresaId/modulos" $S $SP; Esperar 'Lista de módulos' $r 200
Esperar 'Un módulo obligatorio no se deshabilita (409)' (Llamar PUT "/api/superadmin/empresas/$empresaId/modulos" $S $SP @{ modulos = @{ USUARIOS = $false } }) 409
Esperar 'Respeta dependencias: VENTAS exige TRIBUTACION (409)' (Llamar PUT "/api/superadmin/empresas/$empresaId/modulos" $S $SP @{ modulos = @{ TRIBUTACION = $false } }) 409
Esperar 'Módulo inexistente se rechaza (400)' (Llamar PUT "/api/superadmin/empresas/$empresaId/modulos" $S $SP @{ modulos = @{ NO_EXISTE = $false } }) 400
Esperar 'Deshabilita CLIENTES (200)' (Llamar PUT "/api/superadmin/empresas/$empresaId/modulos" $S $SP @{ modulos = @{ CLIENTES = $false } }) 200
$r = Llamar GET '/api/gestion/clientes' $adminUser $claveNueva; Esperar 'Módulo deshabilitado responde 403' $r 403
Verificar 'El mensaje nombra el módulo' ("$($r.Texto)" -like '*CLIENTES*deshabilitado*')
$m = (Llamar GET '/api/gestion/modulos' $adminUser $claveNueva).Datos | Where-Object { $_.modulo -eq 'CLIENTES' }; Verificar 'La empresa ve CLIENTES como deshabilitado' ($m.habilitado -eq $false)
Esperar 'Rehabilita CLIENTES (200)' (Llamar PUT "/api/superadmin/empresas/$empresaId/modulos" $S $SP @{ modulos = @{ CLIENTES = $true } }) 200
Esperar 'Los datos del módulo siguen accesibles (200)' (Llamar GET '/api/gestion/clientes' $adminUser $claveNueva) 200

Write-Host "`n== 6. Configuración, personal y delivery (ADMIN) ==" -ForegroundColor Cyan
$r = Llamar POST '/api/gestion/configuracion' $adminUser $claveNueva @{ tipo = 'SUCURSAL'; nombre = 'Sede Central'; activo = $true; requiereReferencia = $false; deliveryHabilitado = $true }; Esperar 'Sucursal con delivery habilitado (RF-DE-01)' $r 201
$sucId = $r.Datos.id
$r = Llamar POST '/api/gestion/ventas' $adminUser $claveNueva @{ sucursalId = $sucId; items = @(@{ productoId = 1; cantidad = 1 }); descuento = 0; pago = @{ medioId = 1; monto = 1 } }
Verificar 'Vender sin impuestos configurados: mensaje claro (409)' ($r.Estado -eq 409 -and "$($r.Texto)" -like '*Configure los impuestos*') "HTTP $($r.Estado) $($r.Texto)"
$r = Llamar POST '/api/gestion/configuracion' $adminUser $claveNueva @{ tipo = 'ZONA_DELIVERY'; nombre = 'Centro'; sucursalId = $sucId; tarifa = 3.5; activo = $true; requiereReferencia = $false }; Esperar 'Zona de delivery con tarifa (RF-DE-02)' $r 201
Verificar 'La zona guarda su tarifa' ([decimal]$r.Datos.tarifa -eq 3.5)
Esperar 'Zona sin tarifa se rechaza (400)' (Llamar POST '/api/gestion/configuracion' $adminUser $claveNueva @{ tipo = 'ZONA_DELIVERY'; nombre = 'Sin tarifa'; sucursalId = $sucId; activo = $true; requiereReferencia = $false }) 400
$r = Llamar POST '/api/gestion/configuracion' $adminUser $claveNueva @{ tipo = 'SUCURSAL'; nombre = 'Sede Sin Delivery'; activo = $true; requiereReferencia = $false }; $sucSinId = $r.Datos.id
Esperar 'Zona en sucursal sin delivery se rechaza (409)' (Llamar POST '/api/gestion/configuracion' $adminUser $claveNueva @{ tipo = 'ZONA_DELIVERY'; nombre = 'Norte'; sucursalId = $sucSinId; tarifa = 2; activo = $true; requiereReferencia = $false }) 409
$cajeroUser = "cajero.$($u.Substring($u.Length - 8))"
$r = Llamar POST '/api/gestion/usuarios' $adminUser $claveNueva @{ username = $cajeroUser; nombres = 'Luis'; apellidos = 'Soto'; rol = 'CAJERO'; activo = $true }; Esperar 'Alta de cajero (201)' $r 201
$cajeroId = $r.Datos.id; $cajeroTemp = $r.Datos.claveTemporal
Esperar 'No se puede asignar SUPERADMIN (409)' (Llamar POST '/api/gestion/usuarios' $adminUser $claveNueva @{ username = "x.$u"; nombres = 'A'; apellidos = 'B'; rol = 'SUPERADMIN'; activo = $true }) 409
$r = Llamar GET '/api/gestion/usuarios' $adminUser $claveNueva; $p = $r.Datos | Where-Object { $_.username -eq $adminUser }
Verificar 'El administrador inicial figura como principal' ($p.principal -eq $true)
Esperar 'El principal no puede desactivarse (409)' (Llamar PUT "/api/gestion/usuarios/$($p.id)" $adminUser $claveNueva @{ username = $adminUser; nombres = 'Rosa'; apellidos = 'Quispe Vela'; rol = 'ADMIN'; activo = $false }) 409

Write-Host "`n== 7. RF-US-05 Bloqueo por intentos y historial de accesos ==" -ForegroundColor Cyan
Esperar 'Cajero cambia su clave temporal (204)' (Llamar POST '/api/gestion/clave' $cajeroUser $cajeroTemp @{ actual = $cajeroTemp; nueva = $claveNueva }) 204
1..5 | ForEach-Object { $null = Llamar GET '/api/auth/me' $cajeroUser 'incorrecta-xyz' }
Esperar 'Tras 5 fallos la cuenta se bloquea aunque la clave sea correcta (401)' (Llamar GET '/api/auth/me' $cajeroUser $claveNueva) 401
$r = Llamar GET "/api/gestion/accesos?usuario=$cajeroUser" $adminUser $claveNueva; Esperar 'Historial de accesos del cajero' $r 200
$eventos = @($r.Datos | ForEach-Object { $_.evento })
Verificar 'Registra intentos fallidos' ($eventos -contains 'INGRESO_FALLIDO')
Verificar 'Registra el bloqueo' ($eventos -contains 'BLOQUEO')
Verificar 'Registra el cambio de clave' ($eventos -contains 'CLAVE_CAMBIADA')
Esperar 'ADMIN desbloquea al cajero (200)' (Llamar POST "/api/gestion/usuarios/$cajeroId/desbloquear" $adminUser $claveNueva) 200
Esperar 'El cajero vuelve a ingresar (200)' (Llamar GET '/api/auth/me' $cajeroUser $claveNueva) 200
Esperar 'Cajero no consulta accesos de la empresa (403)' (Llamar GET '/api/gestion/accesos' $cajeroUser $claveNueva) 403
Esperar 'Cajero no exporta datos de la empresa (403)' (Llamar GET '/api/gestion/exportacion?tipo=productos' $cajeroUser $claveNueva) 403
Esperar 'Cajero no gestiona la baja del servicio (403)' (Llamar GET '/api/gestion/baja' $cajeroUser $claveNueva) 403
$r = Llamar POST "/api/gestion/usuarios/$cajeroId/restablecer-clave" $adminUser $claveNueva; Esperar 'ADMIN restablece la clave del cajero (200)' $r 200
Esperar 'La clave anterior del cajero deja de servir (401)' (Llamar GET '/api/auth/me' $cajeroUser $claveNueva) 401
Verificar 'Se entrega una nueva clave temporal una vez' (-not [string]::IsNullOrEmpty($r.Datos.claveTemporal))

Write-Host "`n== 8. RF-AL-05 Recuperar contraseña ==" -ForegroundColor Cyan
$r1 = Llamar POST '/api/auth/recuperar' $null $null @{ correo = 'no.existe@ejemplo.pe' }; Esperar 'Correo inexistente: respuesta genérica (200)' $r1 200
$r2 = Llamar POST '/api/auth/recuperar' $null $null @{ correo = $correo }; Esperar 'Correo verificado: respuesta (200)' $r2 200
Verificar 'No revela si el correo existe (mismo mensaje)' ($r1.Datos.mensaje -eq $r2.Datos.mensaje)
Verificar 'No se emite código para correos inexistentes' ($null -eq $r1.Datos.codigoDemo)
$cod = $r2.Datos.codigoDemo; Verificar 'Se emite código para el correo verificado' ($cod -match '^\d{6}$')
$mal = if ($cod -eq '000000') { '111111' } else { '000000' }
Esperar 'Código incorrecto (409)' (Llamar POST '/api/auth/recuperar/confirmar' $null $null @{ correo = $correo; codigo = $mal; nueva = 'Otra-Clave-2027x' }) 409
Esperar 'Contraseña débil (400)' (Llamar POST '/api/auth/recuperar/confirmar' $null $null @{ correo = $correo; codigo = $cod; nueva = 'corta' }) 400
$claveRec = 'Recuperada-2026!'
Esperar 'Recuperación con código correcto (200)' (Llamar POST '/api/auth/recuperar/confirmar' $null $null @{ correo = $correo; codigo = $cod; nueva = $claveRec }) 200
Esperar 'El código no se reutiliza (409)' (Llamar POST '/api/auth/recuperar/confirmar' $null $null @{ correo = $correo; codigo = $cod; nueva = 'Reuso-Clave-2026z' }) 409
Esperar 'Ingresa con la contraseña recuperada (200)' (Llamar GET '/api/gestion/cuenta' $adminUser $claveRec) 200
Esperar 'La contraseña anterior ya no sirve (401)' (Llamar GET '/api/gestion/cuenta' $adminUser $claveNueva) 401
$claveNueva = $claveRec

Write-Host "`n== 9. RF-PL-02 Estado de la empresa ==" -ForegroundColor Cyan
Esperar 'Suspender exige motivo (400)' (Llamar POST "/api/superadmin/empresas/$empresaId/estado" $S $SP @{ estado = 'SUSPENDIDA' }) 400
Esperar 'No se pasa a ARCHIVADA por esta vía (409)' (Llamar POST "/api/superadmin/empresas/$empresaId/estado" $S $SP @{ estado = 'ARCHIVADA'; motivo = 'x' }) 409
Esperar 'Suspende la empresa (200)' (Llamar POST "/api/superadmin/empresas/$empresaId/estado" $S $SP @{ estado = 'SUSPENDIDA'; motivo = 'Falta de pago' }) 200
Esperar 'Usuarios de empresa suspendida no ingresan (401)' (Llamar GET '/api/gestion/cuenta' $adminUser $claveNueva) 401
Esperar 'Reactiva la empresa (200)' (Llamar POST "/api/superadmin/empresas/$empresaId/estado" $S $SP @{ estado = 'ACTIVA'; motivo = 'Pago regularizado' }) 200
Esperar 'Vuelven a ingresar (200)' (Llamar GET '/api/gestion/cuenta' $adminUser $claveNueva) 200
Esperar 'Activa la empresa PENDIENTE (200)' (Llamar POST "/api/superadmin/empresas/$pendienteId/estado" $S $SP @{ estado = 'ACTIVA' }) 200
Esperar 'Ahora sí se crea su administrador (201)' (Llamar POST "/api/superadmin/empresas/$pendienteId/administrador" $S $SP @{ username = "pend.$u"; nombres = 'Ana'; apellidos = 'Ruiz' }) 201

Write-Host "`n== 10. RF-PL-05/06/07/08 Baja, exportación y reactivación ==" -ForegroundColor Cyan
$r = Llamar POST "/api/gestion/usuarios" $adminUser $claveNueva @{ username = "admin2.$u"; nombres = 'Pedro'; apellidos = 'Mori'; rol = 'ADMIN'; activo = $true }; $adm2 = "admin2.$u"; $adm2Temp = $r.Datos.claveTemporal
Esperar 'Segundo administrador cambia clave' (Llamar POST '/api/gestion/clave' $adm2 $adm2Temp @{ actual = $adm2Temp; nueva = $claveNueva }) 204
Esperar 'Un admin NO principal no solicita la baja (403)' (Llamar POST '/api/gestion/baja' $adm2 $claveNueva @{ password = $claveNueva; confirmar = $true; motivo = 'x' }) 403
$r = Llamar GET '/api/gestion/baja' $adminUser $claveNueva; Esperar 'Consulta de consecuencias de la baja' $r 200
Verificar 'Muestra las consecuencias antes de confirmar' ($r.Datos.consecuencias.Count -ge 5)
Esperar 'Sin confirmación explícita se rechaza (400)' (Llamar POST '/api/gestion/baja' $adminUser $claveNueva @{ password = $claveNueva; confirmar = $false }) 400
Esperar 'Contraseña actual incorrecta (409)' (Llamar POST '/api/gestion/baja' $adminUser $claveNueva @{ password = 'incorrecta-123'; confirmar = $true }) 409
$r = Llamar POST '/api/gestion/baja' $adminUser $claveNueva @{ password = $claveNueva; confirmar = $true; motivo = 'Cierre del negocio' }; Esperar 'Solicitud de baja registrada (201)' $r 201
Verificar 'La empresa queda en SOLICITUD_DE_BAJA' ($r.Datos.estadoEmpresa -eq 'SOLICITUD_DE_BAJA')
Esperar 'Segunda solicitud se rechaza (409)' (Llamar POST '/api/gestion/baja' $adminUser $claveNueva @{ password = $claveNueva; confirmar = $true }) 409
$r = Llamar GET '/api/superadmin/bajas' $S $SP; Verificar 'El proveedor ve la solicitud pendiente' (@($r.Datos | Where-Object { $_.empresaId -eq $empresaId }).Count -eq 1)
Esperar 'En baja solicitada aún puede operar (200)' (Llamar GET '/api/gestion/configuracion' $adminUser $claveNueva) 200
Esperar 'Tipo de exportación inválido (400)' (Llamar GET '/api/gestion/exportacion?tipo=inexistente' $adminUser $claveNueva) 400
$r = Llamar GET '/api/gestion/exportacion?tipo=ventas&formato=json' $adminUser $claveNueva; Esperar 'Exporta ventas en JSON (200)' $r 200
$r = Llamar GET '/api/gestion/exportacion?tipo=usuarios' $adminUser $claveNueva; Esperar 'Exportación no permitida de usuarios/claves (400)' $r 400
$r = Llamar GET '/api/gestion/exportacion?tipo=productos&formato=csv' $adminUser $claveNueva -crudo; Esperar 'Exporta productos en CSV (200)' $r 200
Verificar 'El contenido es CSV' ($r.Tipo -like 'text/csv*')
Esperar 'Formato inválido (400)' (Llamar GET '/api/gestion/exportacion?tipo=productos&formato=xml' $adminUser $claveNueva) 400
Esperar 'Procesar baja: estado final inválido (400)' (Llamar POST "/api/superadmin/empresas/$empresaId/baja/procesar" $S $SP @{ estadoFinal = 'ACTIVA'; motivo = 'x' }) 400
$r = Llamar POST "/api/superadmin/empresas/$empresaId/baja/procesar" $S $SP @{ estadoFinal = 'ARCHIVADA'; motivo = 'Baja aprobada tras exportar datos' }; Esperar 'Baja procesada: empresa ARCHIVADA (200)' $r 200
Verificar 'La solicitud queda PROCESADA' ($r.Datos.solicitud.estado -eq 'PROCESADA')
Esperar 'Usuarios de empresa archivada no ingresan (401)' (Llamar GET '/api/gestion/cuenta' $adminUser $claveNueva) 401
Esperar 'Una empresa archivada no cambia de estado por la vía común (409)' (Llamar POST "/api/superadmin/empresas/$empresaId/estado" $S $SP @{ estado = 'ACTIVA'; motivo = 'x' }) 409
Esperar 'Procesar otra vez se rechaza (409)' (Llamar POST "/api/superadmin/empresas/$empresaId/baja/procesar" $S $SP @{ estadoFinal = 'ARCHIVADA'; motivo = 'x' }) 409
$r = Llamar POST "/api/superadmin/empresas/$empresaId/reactivar" $S $SP @{ motivo = 'Vuelve a contratar el servicio' }; Esperar 'Reactivación de empresa archivada (200)' $r 200
Verificar 'Estado ACTIVA tras reactivar' ($r.Datos.estadoEmpresa -eq 'ACTIVA')
$nuevaTemp = $r.Datos.administrador.claveTemporal
Verificar 'El administrador principal recibe credenciales nuevas' (-not [string]::IsNullOrEmpty($nuevaTemp))
Verificar 'El resto del personal queda inactivo' ($r.Datos.personalDesactivadoPendienteDeAutorizar -ge 1) "$($r.Datos.personalDesactivadoPendienteDeAutorizar)"
Esperar 'La clave anterior no sirve (401)' (Llamar GET '/api/gestion/cuenta' $adminUser $claveNueva) 401
Esperar 'Con la temporal debe cambiarla (403)' (Llamar GET '/api/gestion/clientes' $adminUser $nuevaTemp) 403
Esperar 'Cambia la contraseña (204)' (Llamar POST '/api/gestion/clave' $adminUser $nuevaTemp @{ actual = $nuevaTemp; nueva = $claveNueva }) 204
Esperar 'Opera de nuevo (200)' (Llamar GET '/api/gestion/clientes' $adminUser $claveNueva) 200
$r = Llamar GET '/api/gestion/usuarios' $adminUser $claveNueva; $inact = @($r.Datos | Where-Object { -not $_.activo }).Count; Verificar 'Reautorización del personal pendiente en el listado' ($inact -ge 1) "inactivos=$inact"
Esperar 'Reactivar una empresa no archivada se rechaza (409)' (Llamar POST "/api/superadmin/empresas/$empresaId/reactivar" $S $SP @{ motivo = 'x' }) 409

Write-Host "`n== 11. RF-PL-04 Auditoría global ==" -ForegroundColor Cyan
$r = Llamar GET "/api/superadmin/auditoria?empresaId=$empresaId" $S $SP; Esperar 'Consulta de auditoría global' $r 200
$acciones = @($r.Datos | ForEach-Object { $_.accion })
foreach ($a in 'CREAR_EMPRESA', 'CREAR_ADMIN_INICIAL', 'ACTUALIZAR_MODULOS', 'ESTADO_SUSPENDIDA', 'SOLICITUD_BAJA', 'PROCESAR_BAJA', 'REACTIVAR_EMPRESA', 'EXPORTAR_PRODUCTOS') { Verificar "Auditoría registra $a" ($acciones -contains $a) }
Esperar 'Rango de fechas inválido (400)' (Llamar GET '/api/superadmin/auditoria?desde=2026-12-31&hasta=2026-01-01' $S $SP) 400
Esperar 'La auditoría global no tiene operación de edición (404)' (Llamar PUT '/api/superadmin/auditoria/1' $S $SP @{ accion = 'x' }) 404
Esperar 'ADMIN no consulta la auditoría global (403)' (Llamar GET '/api/superadmin/auditoria' $adminUser $claveNueva) 403

Write-Host "`n== 12. RF-AU-02/03 Respaldos ==" -ForegroundColor Cyan
$r = Llamar POST '/api/superadmin/respaldos' $S $SP; Esperar 'Genera respaldo (201)' $r 201
Verificar 'Resultado EXITOSO con tamaño y SHA-256' ($r.Datos.resultado -eq 'EXITOSO' -and $r.Datos.tamanoBytes -gt 0 -and $r.Datos.sha256.Length -eq 64) "$($r.Datos | ConvertTo-Json -Compress)"
$resId = $r.Datos.id
$r = Llamar POST "/api/superadmin/respaldos/$resId/verificar" $S $SP; Esperar 'Verifica integridad (200)' $r 200
Verificar 'El respaldo es íntegro' ($r.Datos.integro -eq $true) "$($r.Datos.resultadoVerificacion)"
$r = Llamar GET '/api/superadmin/respaldos' $S $SP; Verificar 'Lista respaldos con fecha y tamaño' ($r.Datos.Count -ge 1 -and $r.Datos[0].fecha)
Esperar 'ADMIN no genera respaldos (403)' (Llamar POST '/api/superadmin/respaldos' $adminUser $claveNueva) 403

Write-Host "`n== 13. Regresión: las cuentas y rutas existentes siguen funcionando ==" -ForegroundColor Cyan
Esperar 'admin1 sigue ingresando' (Llamar GET '/api/auth/me' 'admin1' 'admin123') 200
Esperar 'admin1 lista productos' (Llamar GET '/api/productos' 'admin1' 'admin123') 200
Esperar 'admin1 (principal migrado) consulta el asistente' (Llamar GET '/api/gestion/asistente' 'admin1' 'admin123') 200
$r = Llamar GET '/api/gestion/usuarios' 'admin1' 'admin123'; Esperar 'admin1 lista su personal' $r 200
Verificar 'admin1 no ve usuarios de la empresa nueva (aislamiento)' (@($r.Datos | Where-Object { $_.username -eq $adminUser }).Count -eq 0)
Esperar 'admin1 no consulta la baja de otra empresa: solo la propia' (Llamar GET '/api/gestion/baja' 'admin1' 'admin123') 200

Write-Host "`n== 14. Regresión del circuito original: configuración -> impuestos -> caja -> venta (admin1) ==" -ForegroundColor Cyan
$A = 'admin1'; $AP = 'admin123'; $s8 = $u.Substring($u.Length - 8)
$r = Llamar POST '/api/gestion/configuracion' $A $AP @{ tipo = 'SUCURSAL'; nombre = "Sucursal $s8"; activo = $true; requiereReferencia = $false }; Esperar 'Alta de sucursal' $r 201; $suc = $r.Datos.id
$r = Llamar POST '/api/gestion/configuracion' $A $AP @{ tipo = 'ALMACEN'; nombre = "Almacén $s8"; sucursalId = $suc; activo = $true; requiereReferencia = $false }; Esperar 'Alta de almacén' $r 201
$r = Llamar POST '/api/gestion/configuracion' $A $AP @{ tipo = 'UNIDAD'; nombre = "Kilo $s8"; abreviatura = 'kg'; clase = 'masa'; activo = $true; requiereReferencia = $false }; Esperar 'Alta de unidad de medida' $r 201
$r = Llamar POST '/api/gestion/configuracion' $A $AP @{ tipo = 'CATEGORIA'; nombre = "Categoría $s8"; activo = $true; requiereReferencia = $false }; Esperar 'Alta de categoría' $r 201
$r = Llamar POST '/api/gestion/configuracion' $A $AP @{ tipo = 'TURNO'; nombre = "Mañana $s8"; sucursalId = $suc; horaInicio = '06:00'; horaFin = '14:00'; activo = $true; requiereReferencia = $false }; Esperar 'Alta de turno' $r 201; $turno = $r.Datos.id
$r = Llamar POST '/api/gestion/configuracion' $A $AP @{ tipo = 'MEDIO_PAGO'; nombre = "Efectivo $s8"; clase = 'EFECTIVO'; activo = $true; requiereReferencia = $false }; Esperar 'Alta de medio de pago' $r 201; $medio = $r.Datos.id
$r = Llamar POST '/api/gestion/tributacion' $A $AP @{ porcentaje = 18; incluido = $true; vigenteDesde = '2026-01-01T00:00:00'; motivo = 'Prueba de regresión' }; Esperar 'Configuración tributaria versionada' $r 201
$r = Llamar POST '/api/gestion/clientes' $A $AP @{ nombre = "Cliente $s8"; documento = "D$s8"; activo = $true }; Esperar 'Alta de cliente' $r 201
$r = Llamar POST '/api/gestion/proveedores' $A $AP @{ tipoDocumento = 'RUC'; documento = "2$s8" + '001'; nombre = "Proveedor $s8"; activo = $true }; Esperar 'Alta de proveedor' $r 201
$prod = (Llamar GET '/api/gestion/catalogos/productos' $A $AP).Datos | Where-Object { $_.stock -ge 2 -and $_.precio -gt 0 } | Select-Object -First 1
Verificar 'Hay un producto con stock para vender' ($null -ne $prod)
$r = Llamar POST '/api/gestion/cajas' $A $AP @{ sucursalId = $suc; turnoId = $turno; fondoInicial = 50 }; Esperar 'Apertura de caja' $r 201; $caja = $r.Datos.id
$stockAntes = $prod.stock
$r = Llamar POST '/api/gestion/ventas' $A $AP @{ sucursalId = $suc; items = @(@{ productoId = $prod.id; cantidad = 1 }); descuento = 0; pago = @{ medioId = $medio; monto = $prod.precio; cajaId = $caja } }; Esperar 'Venta rápida registrada' $r 201
Verificar 'El total coincide con el precio (impuesto incluido)' ([decimal]$r.Datos.total -eq [decimal]$prod.precio) "total=$($r.Datos.total) precio=$($prod.precio)"
$stockDespues = ((Llamar GET '/api/gestion/catalogos/productos' $A $AP).Datos | Where-Object { $_.id -eq $prod.id }).stock
Verificar 'La venta descuenta el stock' ($stockDespues -eq $stockAntes - 1) "$stockAntes -> $stockDespues"
$r = Llamar POST "/api/gestion/cajas/$caja/cerrar" $A $AP @{ saldoContado = (50 + [decimal]$prod.precio); observacion = 'Cierre de prueba' }; Esperar 'Cierre de caja' $r 200
Esperar 'Auditoría de empresa disponible para el ADMIN' (Llamar GET '/api/gestion/auditoria' $A $AP) 200
Esperar 'Reporte de ventas disponible' (Llamar GET '/api/gestion/reportes' $A $AP) 200

Write-Host "`n== Resumen ==" -ForegroundColor Cyan
Write-Host ("{0} verificaciones, {1} fallos" -f $script:total, $script:fallos) -ForegroundColor $(if ($script:fallos) { 'Red' } else { 'Green' })
$dir = Split-Path $Salida -Parent; if (-not (Test-Path $dir)) { New-Item -ItemType Directory -Path $dir | Out-Null }
@{ ejecutado = (Get-Date).ToString('s'); baseUrl = $BaseUrl; empresaId = $empresaId; ruc = $ruc; total = $script:total; fallos = $script:fallos; pruebas = $script:informe } | ConvertTo-Json -Depth 5 | Set-Content -Path $Salida -Encoding UTF8
exit $script:fallos
