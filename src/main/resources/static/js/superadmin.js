'use strict';
/* Panel básico de la plataforma. Todo el contenido dinámico se inserta con textContent (nunca innerHTML),
   y las llamadas usan /superadmin/api con la sesión y el token CSRF. */
const $ = s => document.querySelector(s);
const ESTADOS = ['PENDIENTE', 'ACTIVA', 'SUSPENDIDA', 'DESACTIVADA', 'SOLICITUD_DE_BAJA', 'ARCHIVADA'];

function el(tag, props = {}, ...hijos) {
  const n = document.createElement(tag);
  for (const [k, v] of Object.entries(props)) {
    if (k === 'class') n.className = v;
    else if (k === 'onclick' || k === 'onsubmit' || k === 'onchange') n[k] = v;
    else if (v !== undefined && v !== null && v !== false) n.setAttribute(k, v === true ? '' : v);
  }
  for (const h of hijos.flat()) if (h !== null && h !== undefined && h !== false) n.append(h.nodeType ? h : document.createTextNode(String(h)));
  return n;
}
const insignia = estado => el('span', { class: 'insignia ' + estado }, estado);
const fecha = v => (v ? String(v).replace('T', ' ').slice(0, 19) : '');

async function api(ruta, metodo = 'GET', cuerpo) {
  const headers = { 'Content-Type': 'application/json', [$('meta[name=csrf-header]').content]: $('meta[name=csrf]').content };
  const r = await fetch('/superadmin/api/' + ruta, { method: metodo, headers, body: cuerpo === undefined ? undefined : JSON.stringify(cuerpo) });
  if (r.status === 204) return null;
  const datos = await r.json().catch(() => ({}));
  if (!r.ok) throw new Error((datos.message || 'No se pudo completar la operación') + (datos.errors ? '\n' + datos.errors.map(e => e.campo + ': ' + e.mensaje).join('\n') : ''));
  return datos;
}
function aviso(texto, error = false, claveTemporal = null) {
  const caja = $('#mensaje');
  caja.className = 'mensaje' + (error ? ' error' : '');
  caja.replaceChildren(texto);
  if (claveTemporal) caja.append(el('br'), 'Contraseña temporal (se muestra una sola vez; cópiela ahora):', el('br'), el('span', { class: 'clave-temporal' }, claveTemporal));
  caja.scrollIntoView({ behavior: 'smooth', block: 'nearest' });
}
const seguro = fn => async (...a) => { try { await fn(...a); } catch (e) { aviso(e.message, true); } };
const campo = (etiqueta, nombre, tipo = 'text', requerido = false, extra = {}) => el('label', {}, etiqueta, el('input', { name: nombre, type: tipo, required: requerido, ...extra }));
const seleccion = (etiqueta, nombre, opciones, requerido = false) => el('label', {}, etiqueta, el('select', { name: nombre, required: requerido }, opciones.map(o => Array.isArray(o) ? el('option', { value: o[0] }, o[1]) : el('option', { value: o }, o))));
const datosForm = f => { const o = {}; for (const [k, v] of new FormData(f)) o[k] = v === '' ? null : v; return o; };
const tabla = (cabeceras, filas) => el('div', { class: 'scroll' }, el('table', {}, el('thead', {}, el('tr', {}, cabeceras.map(c => el('th', {}, c)))), el('tbody', {}, filas.length ? filas : el('tr', {}, el('td', { colspan: cabeceras.length }, 'Sin registros para mostrar.')))));

// ------------------------------------------------------------ Empresas
async function vistaEmpresas() {
  const estado = el('select', { id: 'f-estado' }, el('option', { value: '' }, 'Todos los estados'), ESTADOS.map(e => el('option', { value: e }, e)));
  const q = el('input', { id: 'f-q', type: 'search', placeholder: 'RUC o razón social' });
  const lista = el('div');
  const buscar = seguro(async () => {
    const datos = await api('empresas?' + new URLSearchParams({ ...(estado.value && { estado: estado.value }), ...(q.value && { q: q.value }) }));
    lista.replaceChildren(tabla(['ID', 'RUC', 'Razón social', 'Estado', 'Administrador principal', 'Usuarios', ''], datos.map(e => el('tr', {},
      el('td', {}, e.id), el('td', {}, e.ruc), el('td', {}, e.razonSocial), el('td', {}, insignia(e.estadoEmpresa)),
      el('td', {}, e.administradorPrincipal ?? '— sin administrador —'), el('td', {}, e.totalUsuarios),
      el('td', {}, el('button', { class: 'pequeno', onclick: seguro(() => abrir(e.id)) }, 'Abrir'))))));
  });
  $('#contenido').replaceChildren(
    el('section', {}, el('h2', {}, 'Empresas registradas'), el('div', { class: 'toolbar' }, el('label', {}, 'Estado', estado), el('label', {}, 'Buscar', q), el('button', { onclick: buscar }, 'Buscar')), lista),
    el('div', { id: 'detalle' }));
  q.addEventListener('keydown', e => { if (e.key === 'Enter') buscar(); });
  await buscar();
}

async function abrir(id) {
  const e = await api('empresas/' + id);
  const cuadro = $('#detalle');
  const permitidos = ['ACTIVA', 'SUSPENDIDA', 'DESACTIVADA'].filter(s => s !== e.estadoEmpresa);
  const tieneAdmin = e.usuarios.some(u => u.principal);
  const bloques = [];

  bloques.push(el('h2', {}, e.razonSocial, ' ', insignia(e.estadoEmpresa)),
    el('dl', {}, el('dt', {}, 'ID'), el('dd', {}, e.id), el('dt', {}, 'RUC'), el('dd', {}, e.ruc), el('dt', {}, 'Nombre comercial'), el('dd', {}, e.nombreComercial ?? ''),
      el('dt', {}, 'Motivo del estado'), el('dd', {}, e.motivoEstado ?? '—'), el('dt', {}, 'Creada'), el('dd', {}, fecha(e.creadaEn) || '—')));

  // ARCHIVADA se restablece solo con "Reactivar"; en SOLICITUD_DE_BAJA, volver a ACTIVA equivale a rechazar la solicitud.
  const opciones = e.estadoEmpresa === 'ARCHIVADA' ? [] : e.estadoEmpresa === 'PENDIENTE' ? ['ACTIVA', 'DESACTIVADA'] : e.estadoEmpresa === 'SOLICITUD_DE_BAJA' ? ['ACTIVA'] : permitidos;
  if (opciones.length) {
    bloques.push(el('h3', {}, 'Cambiar estado (RF-PL-02)'), el('form', { class: 'toolbar', onsubmit: seguro(async ev => {
      ev.preventDefault(); const d = datosForm(ev.target);
      await api(`empresas/${id}/estado`, 'POST', { estado: d.estado, motivo: d.motivo }); aviso('Estado actualizado.'); await abrir(id);
    }) }, seleccion('Nuevo estado', 'estado', opciones), campo('Motivo (obligatorio al suspender o desactivar)', 'motivo'), el('button', { type: 'submit' }, 'Aplicar')));
  }

  if (e.estadoEmpresa === 'ARCHIVADA') {
    bloques.push(el('h3', {}, 'Reactivar empresa archivada (RF-PL-08)'), el('form', { class: 'toolbar', onsubmit: seguro(async ev => {
      ev.preventDefault(); const d = datosForm(ev.target);
      const r = await api(`empresas/${id}/reactivar`, 'POST', { motivo: d.motivo });
      aviso('Empresa reactivada.' + (r.personalDesactivadoPendienteDeAutorizar ? ` ${r.personalDesactivadoPendienteDeAutorizar} usuario(s) del personal quedan inactivos hasta que el administrador los autorice.` : ''), false, r.administrador?.claveTemporal);
      await abrir(id);
    }) }, campo('Motivo', 'motivo', 'text', true), el('button', { type: 'submit' }, 'Reactivar')));
  }

  if (e.estadoEmpresa === 'SOLICITUD_DE_BAJA') {
    const pendiente = e.solicitudesBaja.find(s => s.estado === 'PENDIENTE');
    bloques.push(el('h3', {}, 'Solicitud de baja (RF-PL-07)'),
      pendiente ? el('p', {}, `Solicitada por ${pendiente.solicitadaPor} el ${fecha(pendiente.fecha)}. Motivo: ${pendiente.motivo ?? '(no indicado)'}`) : null,
      el('form', { class: 'toolbar', onsubmit: seguro(async ev => {
        ev.preventDefault(); const d = datosForm(ev.target);
        if (!confirm('Se bloquearán los accesos de toda la empresa. ¿Procesar la baja?')) return;
        await api(`empresas/${id}/baja/procesar`, 'POST', { estadoFinal: d.estadoFinal, motivo: d.motivo }); aviso('Baja procesada.'); await abrir(id);
      }) }, seleccion('Estado final', 'estadoFinal', ['SUSPENDIDA', 'ARCHIVADA']), campo('Motivo / comentario', 'motivo', 'text', true), el('button', { type: 'submit', class: 'peligro' }, 'Procesar baja')));
  }

  if (!tieneAdmin && e.estadoEmpresa === 'ACTIVA') {
    bloques.push(el('h3', {}, 'Crear administrador inicial (RF-AL-01)'), el('form', { class: 'grid', onsubmit: seguro(async ev => {
      ev.preventDefault();
      const r = await api(`empresas/${id}/administrador`, 'POST', datosForm(ev.target));
      aviso(`Administrador ${r.username} creado. Entregue la contraseña por un canal seguro.`, false, r.claveTemporal); await abrir(id);
    }) }, campo('Usuario de acceso', 'username', 'text', true), campo('Nombres', 'nombres', 'text', true), campo('Apellidos', 'apellidos', 'text', true), campo('Correo (instrucciones de acceso)', 'correo', 'email'), el('button', { type: 'submit' }, 'Crear administrador')));
  }

  bloques.push(el('h3', {}, 'Usuarios de la empresa'), tabla(['Usuario', 'Nombre', 'Rol', 'Activo', 'Principal', 'Correo verificado', 'Bloqueado', 'Último acceso', ''],
    e.usuarios.map(u => el('tr', {}, el('td', {}, u.username), el('td', {}, `${u.nombres ?? ''} ${u.apellidos ?? ''}`), el('td', {}, u.rol), el('td', {}, u.activo ? 'Sí' : 'No'),
      el('td', {}, u.principal ? 'Sí' : ''), el('td', {}, u.correoVerificado ? 'Sí' : 'No'), el('td', {}, u.bloqueado ? 'Sí' : 'No'), el('td', {}, fecha(u.ultimoAcceso)),
      el('td', {}, u.rol === 'ADMIN' ? el('button', { class: 'pequeno secundario', onclick: seguro(async () => {
        if (!confirm('Se emitirá una nueva contraseña temporal para ' + u.username + '. ¿Continuar?')) return;
        const r = await api(`empresas/${id}/usuarios/${u.id}/restablecer-clave`, 'POST'); aviso('Nueva contraseña temporal para ' + u.username + '.', false, r.claveTemporal);
      }) }, 'Restablecer clave') : null, u.bloqueado ? el('button', { class: 'pequeno secundario', onclick: seguro(async () => { await api(`usuarios/${u.id}/desbloquear`, 'POST'); aviso('Usuario desbloqueado.'); await abrir(id); }) }, 'Desbloquear') : null))));

  const casillas = e.modulos.map(m => el('label', {}, el('span', {}, el('input', { type: 'checkbox', name: m.modulo, checked: m.habilitado, disabled: m.obligatorio }), ' ', m.modulo, m.obligatorio ? ' (obligatorio)' : '', m.requiere.length ? el('small', {}, ' · requiere ' + m.requiere.join(', ')) : null)));
  bloques.push(el('h3', {}, 'Módulos habilitados (RF-PL-03)'), el('form', { onsubmit: seguro(async ev => {
    ev.preventDefault(); const cambios = {};
    for (const i of ev.target.querySelectorAll('input[type=checkbox]:not([disabled])')) cambios[i.name] = i.checked;
    await api(`empresas/${id}/modulos`, 'PUT', { modulos: cambios }); aviso('Módulos actualizados. Los datos históricos de un módulo oculto se conservan.'); await abrir(id);
  }) }, el('div', { class: 'grid' }, casillas), el('button', { type: 'submit' }, 'Guardar módulos')));

  bloques.push(el('h3', {}, 'Datos de la empresa'), el('form', { class: 'toolbar', onsubmit: seguro(async ev => {
    ev.preventDefault(); await api('empresas/' + id, 'PUT', datosForm(ev.target)); aviso('Datos actualizados.'); await abrir(id);
  }) }, campo('Razón social', 'razonSocial', 'text', true, { value: e.razonSocial }), campo('Nombre comercial', 'nombreComercial', 'text', false, { value: e.nombreComercial ?? '' }), el('button', { type: 'submit' }, 'Guardar')));

  cuadro.replaceChildren(el('section', {}, bloques));
  cuadro.scrollIntoView({ behavior: 'smooth' });
}

// ------------------------------------------------------------ Nueva empresa
function vistaNueva() {
  $('#contenido').replaceChildren(el('section', {}, el('h2', {}, 'Registrar empresa (RF-PL-01) y administrador inicial (RF-AL-01)'),
    el('form', { class: 'grid', onsubmit: seguro(async ev => {
      ev.preventDefault(); const d = datosForm(ev.target);
      const cuerpo = { ruc: d.ruc, razonSocial: d.razonSocial, nombreComercial: d.nombreComercial, estadoInicial: d.estadoInicial };
      if (d.username) cuerpo.administrador = { username: d.username, nombres: d.nombres, apellidos: d.apellidos, correo: d.correo };
      const r = await api('empresas', 'POST', cuerpo);
      aviso(`Empresa #${r.id} registrada (${r.estadoEmpresa}).` + (r.administrador ? ` Administrador ${r.administrador.username} creado: debe cambiar la contraseña en su primer ingreso.` : ''), false, r.administrador?.claveTemporal);
      ev.target.reset();
    }) },
    campo('RUC o identificador tributario', 'ruc', 'text', true, { pattern: '[0-9A-Za-z-]{6,20}', title: '6 a 20 caracteres alfanuméricos' }), campo('Razón social', 'razonSocial', 'text', true), campo('Nombre comercial', 'nombreComercial'),
    seleccion('Estado inicial', 'estadoInicial', [['', 'Según configuración del proveedor'], 'ACTIVA', 'PENDIENTE']),
    el('h3', { class: 'full' }, 'Administrador inicial (opcional: puede crearse después)'),
    campo('Usuario de acceso', 'username', 'text', false, { pattern: '[A-Za-z0-9._@-]{4,100}' }), campo('Nombres', 'nombres'), campo('Apellidos', 'apellidos'), campo('Correo (instrucciones de acceso)', 'correo', 'email'),
    el('button', { type: 'submit' }, 'Registrar empresa'))));
}

// ------------------------------------------------------------ Auditoría
async function vistaAuditoria() {
  const filtros = el('form', { class: 'toolbar' }, campo('Empresa (ID)', 'empresaId', 'number'), seleccion('Categoría', 'categoria', [['', 'Todas'], 'EMPRESA', 'CUENTA', 'MODULOS', 'SEGURIDAD', 'EXPORTACION', 'RESPALDO']), campo('Acción', 'accion'), campo('Desde', 'desde', 'date'), campo('Hasta', 'hasta', 'date'), el('button', { type: 'submit' }, 'Consultar'));
  const lista = el('div');
  filtros.onsubmit = seguro(async ev => {
    ev.preventDefault(); const d = datosForm(ev.target);
    const datos = await api('auditoria?' + new URLSearchParams(Object.fromEntries(Object.entries(d).filter(([, v]) => v))));
    lista.replaceChildren(tabla(['Fecha', 'Usuario', 'Categoría', 'Acción', 'Empresa', 'Detalle'], datos.map(a => el('tr', {}, el('td', {}, fecha(a.creado)), el('td', {}, a.usuario), el('td', {}, a.categoria ?? ''), el('td', {}, a.accion), el('td', {}, a.empresaNombre ?? ''), el('td', { style: 'white-space:normal;min-width:320px' }, a.detalle ?? '')))));
  });
  $('#contenido').replaceChildren(el('section', {}, el('h2', {}, 'Auditoría global (RF-PL-04)'), filtros, lista));
  filtros.requestSubmit();
}

// ------------------------------------------------------------ Respaldos
async function vistaRespaldos() {
  const lista = el('div');
  const cargar = seguro(async () => {
    const datos = await api('respaldos');
    lista.replaceChildren(tabla(['ID', 'Fecha', 'Origen', 'Resultado', 'Tamaño (bytes)', 'Tablas', 'Filas', 'SHA-256', 'Integridad', ''], datos.map(r => el('tr', {}, el('td', {}, r.id), el('td', {}, fecha(r.fecha)), el('td', {}, r.origen), el('td', {}, insignia(r.resultado)), el('td', {}, r.tamanoBytes), el('td', {}, r.tablas), el('td', {}, r.filas),
      el('td', {}, (r.sha256 ?? '').slice(0, 16) + (r.sha256 ? '…' : '')), el('td', {}, r.integro === null || r.integro === undefined ? 'sin verificar' : r.integro ? 'íntegro' : 'ALTERADO'),
      el('td', {}, r.resultado === 'EXITOSO' ? el('button', { class: 'pequeno secundario', onclick: seguro(async () => { const v = await api(`respaldos/${r.id}/verificar`, 'POST'); aviso(v.resultadoVerificacion, !v.integro); await cargar(); }) }, 'Verificar') : null)))));
  });
  $('#contenido').replaceChildren(el('section', {}, el('h2', {}, 'Respaldos (RF-AU-02, RF-AU-03)'),
    el('p', { class: 'nota' }, 'Volcado SQL comprimido de toda la base, con SHA-256. Se genera automáticamente según app.respaldo.cron y puede generarse a demanda. La restauración se hace manualmente con MySQL Workbench o el cliente mysql.'),
    el('div', { class: 'toolbar' }, el('button', { onclick: seguro(async () => { const r = await api('respaldos', 'POST'); aviso(`Respaldo #${r.id}: ${r.resultado}. ${r.detalle ?? ''}`, r.resultado !== 'EXITOSO'); await cargar(); }) }, 'Generar respaldo ahora')), lista));
  await cargar();
}

// ------------------------------------------------------------ Mi cuenta
function vistaCuenta() {
  $('#contenido').replaceChildren(el('section', {}, el('h2', {}, 'Cambiar mi contraseña'), el('form', { class: 'grid', onsubmit: seguro(async ev => {
    ev.preventDefault(); await api('clave', 'POST', datosForm(ev.target)); ev.target.reset(); aviso('Contraseña actualizada.');
  }) }, campo('Contraseña actual', 'actual', 'password', true, { autocomplete: 'current-password' }), campo('Nueva contraseña (10 a 72 caracteres)', 'nueva', 'password', true, { minlength: 10, maxlength: 72, autocomplete: 'new-password' }), el('button', { type: 'submit' }, 'Actualizar'))));
}

const vistas = { empresas: ['Empresas', vistaEmpresas], nueva: ['Registrar empresa', vistaNueva], auditoria: ['Auditoría global', vistaAuditoria], respaldos: ['Respaldos', vistaRespaldos], cuenta: ['Mi cuenta', vistaCuenta] };
for (const [clave, [titulo, fn]] of Object.entries(vistas)) {
  const b = el('button', { onclick: seguro(async () => { document.querySelectorAll('#pestanas button').forEach(x => x.classList.toggle('selected', x === b)); $('#mensaje').replaceChildren(); await fn(); }) }, titulo);
  $('#pestanas').append(b);
}
$('#pestanas button').click();
