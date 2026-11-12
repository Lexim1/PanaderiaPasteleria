'use strict';
const q = ui.q;
const rol = document.body.dataset.rol;
let ordenes = [];
let opciones;
let orden;
let planId;
let puedeOperar = true;
const estado = v => v.replaceAll('_', ' ').toLowerCase();
const boton = (etiqueta, accion, clase = 'secundario pequeno') => {
    const b = ui.node('button', etiqueta, clase);
    b.type = 'button';
    b.onclick = e => accion(e.currentTarget);
    return b;
};
const filaVacia = (cuerpo, columnas, texto) => {
    const fila = ui.node('tr');
    const celda = ui.node('td', texto);
    celda.colSpan = columnas;
    fila.append(celda);
    cuerpo.append(fila);
};
const hoy = () => new Intl.DateTimeFormat('sv-SE', {timeZone: 'America/Lima'}).format(new Date());

async function cargarOrdenes() {
    ordenes = await ui.api('produccion');
    const indicadores = q('#indicadores-taller');
    indicadores.replaceChildren();
    for (const [nombre, predicado] of [
        ['Pendientes', o => o.estado === 'PENDIENTE'],
        ['En proceso', o => o.estado === 'EN_PROCESO'],
        ['Finalizadas hoy', o => o.finalizada?.slice(0, 10) === hoy()]
    ]) {
        const a = ui.node('article', null, 'indicador');
        a.append(ui.node('span', nombre), ui.node('strong', ordenes.filter(predicado).length));
        indicadores.append(a);
    }
    dibujarOrdenes();
}

function dibujarOrdenes() {
    const cuerpo = q('#ordenes');
    const filtro = q('#estado-filtro').value;
    const lista = ordenes.filter(o => !filtro || o.estado === filtro);
    cuerpo.replaceChildren();
    for (const o of lista) {
        const fila = ui.node('tr');
        for (const valor of ['#' + o.id, o.receta.producto.nombre, o.fecha, o.cantidad, o.responsable, estado(o.estado)])
            fila.append(ui.node('td', valor));
        const accion = ui.node('td');
        accion.append(boton('Ver orden', b => ui.ejecutar(() => abrirOrden(o.id), b)));
        fila.append(accion);
        cuerpo.append(fila);
    }
    if (!lista.length) filaVacia(cuerpo, 7, 'No hay órdenes para este estado.');
}

async function abrirOrden(id) {
    const [datos, avances] = await Promise.all([ui.api('produccion/' + id), ui.api('produccion/' + id + '/avances')]);
    orden = datos;
    q('#orden-titulo').textContent = 'Orden #' + id + ' · ' + orden.receta.producto.nombre;
    q('#detalle-orden').replaceChildren(
        ui.node('p', orden.cantidad + ' unidades · ' + estado(orden.estado) + ' · ' + orden.responsable),
        ui.node('p', 'Receta v' + orden.receta.numeroVersion + ' · ' + orden.receta.minutos + ' min por tanda'
            + (orden.receta.minutosHorneado ? ' · Horneado ' + orden.receta.minutosHorneado + ' min' : '')),
        ui.node('p', orden.receta.procedimiento || 'Sin instrucciones de preparación.')
    );
    if (orden.consumos.length) {
        const lista = ui.node('ul');
        for (const c of orden.consumos) lista.append(ui.node('li',
            c.insumo.nombre + ' · ' + c.cantidad + ' ' + c.insumo.unidadMedida + (c.lote ? ' · Lote ' + c.lote.codigo : '')));
        q('#detalle-orden').append(ui.node('h3', 'Insumos consumidos'), lista);
    }
    if (avances.length) {
        const detalle = ui.node('details');
        detalle.append(ui.node('summary', 'Historial de avances'));
        for (const a of avances) detalle.append(ui.node('p', ui.fecha(a.creado) + ' · ' + estado(a.estado) + ' · ' + a.usuario
            + (a.observaciones ? ' · ' + a.observaciones : '')));
        q('#detalle-orden').append(detalle);
    }
    const transiciones = {
        PENDIENTE: [['EN_PROCESO', 'Iniciar y consumir insumos'], ['CANCELADA', 'Cancelar']],
        EN_PROCESO: [['PAUSADA', 'Pausar'], ['INCIDENCIA', 'Registrar incidencia']],
        PAUSADA: [['EN_PROCESO', 'Reanudar']], INCIDENCIA: [['EN_PROCESO', 'Reanudar']]
    };
    q('#avanzar').reset();
    q('#finalizar').reset();
    const siguientes = transiciones[orden.estado] ?? [];
    ui.opciones(q('#nuevo-estado'), siguientes.map(([id, nombre]) => ({id, nombre})), 'Seleccionar');
    q('#avanzar').hidden = !puedeOperar || !siguientes.length;
    q('#finalizar').hidden = !puedeOperar || orden.estado !== 'EN_PROCESO';
    q('#conformes').value = orden.cantidad;
    q('#defectuosas').value = 0;
    ui.mensaje('', false, '#aviso-orden');
    if (!q('#dialogo-orden').open) q('#dialogo-orden').showModal();
}

q('#avanzar').onsubmit = e => {
    e.preventDefault();
    ui.ejecutar(async () => {
        await ui.api('produccion/' + orden.id + '/estado', 'PATCH', {
            estado: q('#nuevo-estado').value, observaciones: q('#observacion-avance').value.trim() || null
        });
        await cargarOrdenes();
        await abrirOrden(orden.id);
    }, e.submitter, '#aviso-orden');
};

q('#finalizar').onsubmit = e => {
    e.preventDefault();
    ui.ejecutar(async () => {
        await ui.api('produccion/' + orden.id + '/finalizar', 'POST', {
            conforme: Number(q('#conformes').value), defectuosa: Number(q('#defectuosas').value),
            observaciones: q('#observacion-resultado').value.trim() || null
        });
        q('#dialogo-orden').close();
        await cargarOrdenes();
        ui.mensaje('Producción finalizada y existencias actualizadas.');
    }, e.submitter, '#aviso-orden');
};

async function cargarPlanes() {
    const lista = await ui.api('planificacion');
    const cuerpo = q('#lista-planes');
    cuerpo.replaceChildren();
    for (const p of lista) {
        const fila = ui.node('tr');
        for (const valor of ['#' + p.id, p.fecha, p.sucursal.nombre + ' · ' + p.turno.nombre, p.lineas.length, estado(p.estado)])
            fila.append(ui.node('td', valor));
        const td = ui.node('td');
        if (p.estado === 'BORRADOR') {
            td.append(boton('Editar', () => editarPlan(p)), ' ', boton('Aprobar y generar órdenes', b => ui.ejecutar(async () => {
                const nuevas = await ui.api('planificacion/' + p.id + '/aprobar', 'POST');
                await Promise.all([cargarPlanes(), cargarOrdenes()]);
                ui.mensaje('Plan aprobado. Órdenes generadas: ' + nuevas.length + '.');
            }, b)));
        } else td.textContent = 'Órdenes generadas';
        fila.append(td);
        cuerpo.append(fila);
    }
    if (!lista.length) filaVacia(cuerpo, 6, 'Aún no hay planes.');
    q('#planes').hidden = false;
}

function editarPlan(p) {
    planId = p?.id;
    q('#form-plan').reset();
    q('#titulo-plan').textContent = p ? 'Editar plan #' + p.id : 'Nuevo plan de producción';
    q('#fecha-plan').value = p?.fecha ?? hoy();
    ui.opciones(q('#sucursal-plan'), opciones.sucursales, 'Seleccionar sucursal');
    q('#sucursal-plan').value = p?.sucursal.id ?? (opciones.sucursales.length === 1 ? opciones.sucursales[0].id : '');
    cambiarSucursal();
    if (p) {
        q('#turno-plan').value = p.turno.id;
        q('#origen-plan').value = p.almacenOrigen.id;
        q('#destino-plan').value = p.almacenDestino.id;
    }
    q('#lineas').replaceChildren();
    q('#revision-plan').replaceChildren();
    q('#demanda-detalle').replaceChildren();
    ui.mensaje('', false, '#aviso-plan');
    for (const l of p?.lineas ?? [{}]) agregarLinea(l);
    q('#dialogo-plan').showModal();
}

function cambiarSucursal() {
    const id = ui.id(q('#sucursal-plan').value);
    ui.opciones(q('#turno-plan'), opciones.turnos.filter(t => t.sucursalId === id), 'Seleccionar turno');
    for (const campo of ['#origen-plan','#destino-plan']) {
        const almacenes = opciones.almacenes.filter(a => a.sucursalId === id);
        ui.opciones(q(campo), almacenes, 'Seleccionar almacén');
        if (almacenes.length === 1) q(campo).value = almacenes[0].id;
    }
    for (const sel of q('#lineas').querySelectorAll('[name=equipoId]')) cargarEquipos(sel);
}

function cargarEquipos(select) {
    const id = ui.id(q('#sucursal-plan').value);
    ui.opciones(select, opciones.equipos.filter(x => x.sucursalId === id), 'Seleccionar equipo');
}

function agregarLinea(datos = {}) {
    const linea = ui.node('fieldset', null, 'linea');
    const agregarSelect = (nombre, titulo, lista, valor) => {
        const label = ui.node('label', titulo);
        const select = ui.node('select');
        select.name = nombre;
        select.required = true;
        if (lista) ui.opciones(select, lista, 'Seleccionar');
        else cargarEquipos(select);
        select.value = valor ?? '';
        label.append(select);
        linea.append(label);
    };
    agregarSelect('recetaId', 'Receta', opciones.recetas, datos.receta?.id ?? datos.recetaId);
    const etiqueta = ui.node('label', 'Unidades');
    const cantidad = ui.node('input');
    cantidad.type = 'number';
    cantidad.name = 'cantidad';
    cantidad.min = 1;
    cantidad.max = 100000;
    cantidad.value = datos.cantidad ?? 1;
    cantidad.required = true;
    etiqueta.append(cantidad);
    linea.append(etiqueta);
    agregarSelect('trabajadorId', 'Panadero asignado', opciones.trabajadores, datos.trabajadorId);
    agregarSelect('equipoId', 'Equipo', null, datos.equipo?.id);
    linea.append(boton('Quitar', () => linea.remove()));
    q('#lineas').append(linea);
}

function entradaPlan() {
    const lineas = [...q('#lineas').children].map(fila => Object.fromEntries(
        [...fila.querySelectorAll('input,select')].map(c => [c.name, ui.id(c.value)])
    ));
    if (!lineas.length) throw new Error('Agrega al menos un producto al plan.');
    return {fecha: q('#fecha-plan').value, sucursalId: ui.id(q('#sucursal-plan').value), turnoId: ui.id(q('#turno-plan').value),
        almacenOrigenId: ui.id(q('#origen-plan').value), almacenDestinoId: ui.id(q('#destino-plan').value), lineas};
}

function mostrarRevision(r) {
    const panel = q('#revision-plan');
    panel.replaceChildren(ui.node('h3', 'Capacidad y existencias'));
    panel.append(ui.node('p', 'Costo estimado de insumos: ' + ui.moneda(r.costoEstimado)));
    for (const c of [...r.personal, ...r.equipos]) panel.append(ui.node('p', c.nombre + ': ' + c.requerido + ' de ' + c.disponible + ' min'));
    for (const i of r.insumos) panel.append(ui.node('p', i.nombre + ': ' + i.requerido + ' de ' + i.disponible + ' ' + i.unidad));
    if (r.alertas.length) {
        const lista = ui.node('ul', null, 'mensaje error');
        for (const a of r.alertas) lista.append(ui.node('li', a));
        panel.append(lista);
    } else panel.append(ui.node('p', 'La capacidad y los insumos alcanzan para este plan.'));
}

q('#form-plan').onsubmit = e => {
    e.preventDefault();
    ui.ejecutar(async () => {
        await ui.api('planificacion' + (planId ? '/' + planId : ''), planId ? 'PUT' : 'POST', entradaPlan());
        q('#dialogo-plan').close();
        await cargarPlanes();
        ui.mensaje('Borrador guardado.');
    }, e.submitter, '#aviso-plan');
};
q('#validar-plan').onclick = e => {
    if (!q('#form-plan').reportValidity()) return;
    ui.ejecutar(async () => mostrarRevision(await ui.api('planificacion/revisar' + (planId ? '?id=' + planId : ''), 'POST', entradaPlan())),
        e.currentTarget, '#aviso-plan');
};
q('#demanda').onclick = e => ui.ejecutar(async () => {
    if (!q('#fecha-plan').value || !q('#sucursal-plan').value || !q('#destino-plan').value)
        throw new Error('Selecciona fecha, sucursal y almacén de producto terminado.');
    const params = new URLSearchParams({fecha: q('#fecha-plan').value, sucursalId: q('#sucursal-plan').value, almacenId: q('#destino-plan').value});
    const d = await ui.api('planificacion/demanda?' + params);
    const panel = q('#demanda-detalle');
    panel.replaceChildren(ui.node('h3', 'Demanda por producto'));
    if (d.diasConVenta < 7) panel.append(ui.node('p', 'Historial insuficiente para estimar ventas. Se consideran los pedidos confirmados.'));
    for (const r of d.productos.filter(x => x.sugerido > 0 || x.pedidosConfirmados > 0)) {
        const fila = ui.node('div', null, 'fila-acciones');
        fila.append(ui.node('p', r.producto + ' · ' + r.pedidosConfirmados + ' confirmados · Sugerido: ' + r.sugerido));
        if (r.sugerido > 0) fila.append(boton('Agregar al plan', () => agregarLinea({recetaId:r.recetaId, cantidad:r.sugerido})));
        panel.append(fila);
    }
}, e.currentTarget, '#aviso-plan');
q('#nuevo-plan').onclick = () => editarPlan();
q('#agregar-linea').onclick = () => agregarLinea();
q('#sucursal-plan').onchange = cambiarSucursal;
q('#estado-filtro').onchange = dibujarOrdenes;
q('#ver-planes').onclick = e => ui.ejecutar(cargarPlanes, e.currentTarget);
for (const b of document.querySelectorAll('[data-cerrar]')) b.onclick = () => q('#' + b.dataset.cerrar).close();

ui.ejecutar(async () => {
    const modulos = await ui.api('modulos');
    puedeOperar = modulos.find(m=>m.modulo==='PRODUCCION')?.operable !== false;
    await cargarOrdenes();
    if (rol === 'ADMIN' || rol === 'PRODUCCION') {
        if (modulos.some(m => m.modulo === 'PLANIFICACION' && m.habilitado && m.operable !== false)) {
            opciones = await ui.api('planificacion/datos');
            q('#ver-planes').hidden = false;
        }
    }
});
