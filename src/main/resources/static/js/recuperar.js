'use strict';
const $ = s => document.querySelector(s);
let correo = '';

async function enviar(url, cuerpo) {
  const r = await fetch(url, { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(cuerpo) });
  const datos = await r.json().catch(() => ({}));
  const detalle = datos.errors ? '\n' + datos.errors.map(e => e.campo + ': ' + e.mensaje).join('\n') : '';
  return { ok: r.ok, datos, mensaje: (datos.message || datos.mensaje || 'No se pudo completar la operación') + detalle };
}

$('#paso1').addEventListener('submit', async e => {
  e.preventDefault();
  correo = new FormData(e.target).get('correo');
  try {
    const r = await enviar('/api/auth/recuperar', { correo });
    $('#resultado').textContent = r.ok ? r.datos.mensaje + (r.datos.codigoDemo ? '\n(Modo desarrollo) Código: ' + r.datos.codigoDemo : '') : r.mensaje;
    if (r.ok) $('#paso2').hidden = false;
  } catch { $('#resultado').textContent = 'No se pudo completar la operación. Revise la conexión.'; }
});

$('#paso2').addEventListener('submit', async e => {
  e.preventDefault();
  try {
    const r = await enviar('/api/auth/recuperar/confirmar', { correo, ...Object.fromEntries(new FormData(e.target)) });
    $('#resultado').textContent = r.ok ? r.datos.mensaje : r.mensaje;
    if (r.ok) { e.target.reset(); $('#paso2').hidden = true; }
  } catch { $('#resultado').textContent = 'No se pudo completar la operación. Revise la conexión.'; }
});
