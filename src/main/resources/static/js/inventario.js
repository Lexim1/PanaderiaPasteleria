'use strict';
const q = ui.q;
const rol = document.body.dataset.rol;
let vista;
let modo;
const formato = new Intl.NumberFormat('es-PE', {maximumFractionDigits: 3});
const cantidad = n => formato.format(n);
const llave = a => a.tipo + ':' + a.id;
const articulo = () => vista.articulos.find(a => llave(a) === q('#articulo').value);

async function cargar() {
    vista = await ui.api('inventario');
    ui.opciones(q('#almacen'), vista.almacenes.map(a => ({id: a.id, nombre: a.sucursal + ' · ' + a.nombre})), 'Todos');
    const operador = rol === 'ADMIN' || rol === 'ALMACEN';
    q('#nuevo-ajuste').hidden = !operador || !vista.almacenes.length;
    q('#nuevo-traslado').hidden = !operador || vista.almacenes.length < 2;
    renderizar();
    if (!vista.almacenes.length) ui.mensaje('Registra un almacén en una sucursal para distribuir las existencias.');
}

function renderizar() {
    if (!vista) return;
    const almacen = ui.id(q('#almacen').value);
    const texto = ui.textoBusqueda(q('#buscar').value);
    const cuerpo = q('#saldos');
    const lista = vista.existencias.filter(e => (!almacen || e.almacenId === almacen)
        && ui.textoBusqueda(e.articulo.nombre + ' ' + e.articulo.codigo).includes(texto));
    cuerpo.replaceChildren();
    q('#conteo').textContent = lista.length + ' saldos';
    for (const e of lista) {
        const fila = ui.node('tr');
        const nombre = ui.node('td', e.articulo.nombre + ' · ' + e.articulo.codigo);
        if (e.saldoPrevio) nombre.append(ui.node('small', ' (saldo anterior)'));
        const a = vista.almacenes.find(x => x.id === e.almacenId);
        const minimo = e.articulo.minimo;
        fila.append(nombre, ui.node('td', a ? a.sucursal + ' · ' + a.nombre : 'Sin ubicación'),
            ui.node('td', cantidad(e.cantidad) + ' ' + (e.articulo.unidad ?? '')),
            ui.node('td', cantidad(e.disponible)),
            ui.node('td', minimo == null ? '—' : cantidad(minimo) + (e.articulo.total <= minimo ? ' · Bajo stock' : '')));
        const celda = ui.node('td');
        if (e.lotes.length) {
            const detalle = ui.node('details');
            detalle.append(ui.node('summary', e.lotes.length + (e.lotes.length === 1 ? ' lote' : ' lotes')));
            const sugerido = e.lotes.find(l => !l.vencido);
            for (const l of e.lotes) detalle.append(ui.node('p',
                l.codigo + ' · ' + l.vencimiento + ' · ' + cantidad(l.cantidad)
                + (l.vencido ? ' · Vencido' : l === sugerido ? ' · Sugerido FEFO' : '')));
            celda.append(detalle);
        } else celda.textContent = e.articulo.controlaLote ? 'Sin lotes con saldo' : '—';
        fila.append(celda);
        cuerpo.append(fila);
    }
    if (!lista.length) {
        const fila = ui.node('tr');
        const celda = ui.node('td', 'No hay existencias para esta búsqueda.');
        celda.colSpan = 6;
        fila.append(celda);
        cuerpo.append(fila);
    }
}

function abrir(nuevoModo) {
    modo = nuevoModo;
    q('#form-movimiento').reset();
    ui.mensaje('', false, '#aviso-movimiento');
    q('#titulo-movimiento').textContent = {ajuste: 'Movimiento de inventario', traslado: 'Trasladar existencias', lote: 'Control de lotes'}[modo];
    ui.opciones(q('#articulo'), vista.articulos.map(a => ({id: llave(a), nombre: a.nombre + ' · ' + a.codigo})), 'Seleccionar artículo');
    ui.opciones(q('#origen'), vista.almacenes, 'Seleccionar almacén');
    ui.opciones(q('#destino'), vista.almacenes, 'Seleccionar destino');
    q('#origen').value = q('#almacen').value;
    q('#texto-origen').textContent = modo === 'traslado' ? 'Almacén origen' : 'Almacén';
    q('#campo-operacion').hidden = modo !== 'ajuste';
    q('#campo-destino').hidden = modo !== 'traslado';
    q('#destino').required = modo === 'traslado';
    q('#etiqueta-origen').hidden = modo === 'lote';
    q('#campo-cantidad').hidden = modo === 'lote';
    q('#campo-motivo').hidden = modo === 'lote';
    q('#campo-control').hidden = modo !== 'lote';
    for (const id of ['#origen','#cantidad','#motivo']) q(id).required = modo !== 'lote';
    prepararArticulo();
    q('#movimiento').showModal();
}

function prepararArticulo() {
    const a = articulo();
    q('#control').checked = Boolean(a?.controlaLote);
    q('#cantidad').step = a?.tipo === 'PRODUCTO' ? '1' : '0.001';
    const requiere = a?.controlaLote && modo !== 'lote';
    q('#campos-lote').hidden = !requiere;
    q('#lote').required = Boolean(requiere && (modo === 'traslado' || q('#operacion').value !== 'SALIDA'));
    q('#vencimiento').required = q('#lote').required;
    if (!requiere) q('#lote').value = q('#vencimiento').value = '';
}

q('#form-movimiento').onsubmit = e => {
    e.preventDefault();
    ui.ejecutar(async () => {
        const a = articulo();
        if (!a) throw new Error('Selecciona un artículo.');
        const datos = {tipo: a.tipo, articuloId: a.id};
        if (modo === 'lote') await ui.api('inventario/control-lote', 'PUT', {...datos, habilitado: q('#control').checked});
        else {
            Object.assign(datos, {cantidad: Number(q('#cantidad').value), motivo: q('#motivo').value.trim(),
                lote: q('#lote').value.trim() || null, vencimiento: q('#vencimiento').value || null});
            if (modo === 'traslado') await ui.api('inventario/traslados', 'POST', {
                ...datos, origenId: ui.id(q('#origen').value), destinoId: ui.id(q('#destino').value)
            });
            else await ui.api('inventario/ajustes', 'POST', {
                ...datos, almacenId: ui.id(q('#origen').value), operacion: q('#operacion').value
            });
        }
        q('#movimiento').close();
        await cargar();
        ui.mensaje('Operación registrada.');
    }, e.submitter, '#aviso-movimiento');
};
q('#nuevo-ajuste').onclick = () => abrir('ajuste');
q('#nuevo-traslado').onclick = () => abrir('traslado');
if (q('#configurar-lote')) q('#configurar-lote').onclick = () => abrir('lote');
q('#cancelar-movimiento').onclick = () => q('#movimiento').close();
q('#buscar').oninput = renderizar;
q('#almacen').onchange = () => { renderizar(); q('#historial').hidden = true; };
q('#articulo').onchange = prepararArticulo;
q('#operacion').onchange = prepararArticulo;
q('#cargar-movimientos').onclick = e => ui.ejecutar(async () => {
    const id = ui.id(q('#almacen').value);
    const lista = await ui.api('inventario/movimientos' + (id ? '?almacenId=' + id : ''));
    const cuerpo = q('#movimientos');
    cuerpo.replaceChildren();
    for (const m of lista) {
        const fila = ui.node('tr');
        for (const valor of [ui.fecha(m.fecha), m.articulo, m.almacen, m.tipo, cantidad(m.diferencia),
            m.lote || '—', m.motivo, m.usuario]) fila.append(ui.node('td', valor));
        cuerpo.append(fila);
    }
    if (!lista.length) {
        const fila = ui.node('tr');
        const celda = ui.node('td', 'Aún no se registran movimientos.');
        celda.colSpan = 8;
        fila.append(celda);
        cuerpo.append(fila);
    }
    q('#historial').hidden = false;
}, e.currentTarget);
ui.ejecutar(cargar);
