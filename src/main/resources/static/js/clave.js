'use strict';
const $ = s => document.querySelector(s);
const headers = () => ({ 'Content-Type': 'application/json', [$('meta[name=csrf-header]').content]: $('meta[name=csrf]').content });

async function enviar(url, cuerpo) {
  const r = await fetch(url, { method: 'POST', headers: headers(), body: JSON.stringify(cuerpo) });
  if (r.status === 204) return { ok: true, datos: null };
  const datos = await r.json().catch(() => ({}));
  const detalle = datos.errors ? '\n' + datos.errors.map(e => e.campo + ': ' + e.mensaje).join('\n') : '';
  return { ok: r.ok, datos, mensaje: (datos.message || datos.mensaje || 'No se pudo completar la operación') + detalle };
}

// ---- Cambio de contraseña (RF-AL-03) ----
$('#clave').addEventListener('submit', async e => {
  e.preventDefault();
  try {
    const r = await enviar('/gestion/api/clave', Object.fromEntries(new FormData(e.target)));
    $('#resultado').textContent = r.ok ? 'Contraseña actualizada. Si es su primer ingreso, continúe verificando su correo de recuperación.' : r.mensaje;
    if (r.ok) e.target.reset();
  } catch { $('#resultado').textContent = 'No se pudo completar la operación. Revise la conexión.'; }
});

// ---- Correo de recuperación (RF-AL-04) ----
async function estadoCorreo() {
  try {
    const r = await fetch('/gestion/api/cuenta');
    if (!r.ok) { $('#estado-correo').textContent = 'Cambie primero su contraseña temporal.'; return; }
    const c = await r.json();
    $('#estado-correo').textContent = c.correoVerificado ? 'Correo verificado: ' + c.correoRecuperacion
      : c.requiereCorreo ? 'Debe verificar un correo de recuperación para habilitar los módulos de su empresa.'
      : 'Aún no tiene un correo de recuperación verificado.';
  } catch { $('#estado-correo').textContent = ''; }
}
$('#correo-form').addEventListener('submit', async e => {
  e.preventDefault();
  try {
    const r = await enviar('/gestion/api/correo-recuperacion', Object.fromEntries(new FormData(e.target)));
    $('#resultado-correo').textContent = r.ok ? r.datos.mensaje + (r.datos.codigoDemo ? '\n(Modo desarrollo) Código: ' + r.datos.codigoDemo : '\nRevise su bandeja de entrada.') : r.mensaje;
    if (r.ok) $('#codigo-form').hidden = false;
  } catch { $('#resultado-correo').textContent = 'No se pudo completar la operación.'; }
});
$('#codigo-form').addEventListener('submit', async e => {
  e.preventDefault();
  try {
    const r = await enviar('/gestion/api/correo-recuperacion/verificar', Object.fromEntries(new FormData(e.target)));
    $('#resultado-correo').textContent = r.ok ? 'Correo verificado. Ya puede ingresar a Gestión.' : r.mensaje;
    if (r.ok) { e.target.reset(); $('#codigo-form').hidden = true; estadoCorreo(); }
  } catch { $('#resultado-correo').textContent = 'No se pudo completar la operación.'; }
});
estadoCorreo();
