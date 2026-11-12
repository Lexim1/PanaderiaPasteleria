'use strict';
const q = ui.q;
let datos;
let cotizacion;
let stockPorAlmacen;
let revisionStock = 0;
const stock = p => stockPorAlmacen == null ? p.stock : stockPorAlmacen[p.id] ?? 0;
let firmaCotizacion;
let revision = 0;
let temporizador;
const carrito = new Map();
const clavePendiente = 'cobro-pos:' + document.body.dataset.usuario;
let cobroPendiente = leerPendiente();

function leerPendiente() {
    try { return JSON.parse(sessionStorage.getItem(clavePendiente)); } catch { return null; }
}

function guardarPendiente(cobro) {
    cobroPendiente = cobro;
    if (cobro) sessionStorage.setItem(clavePendiente, JSON.stringify(cobro));
    else sessionStorage.removeItem(clavePendiente);
}

function formularioCotizacion() {
    return {
        sucursalId: ui.id(q('#sucursal').value), almacenId: ui.id(q('#almacen').value),
        items: [...carrito].map(([productoId, cantidad]) => ({productoId, cantidad})),
        descuento: Number(q('#descuento').value || 0)
    };
}

function cargarOpciones() {
    ui.opciones(q('#sucursal'), datos.sucursales, 'Seleccionar sucursal');
    ui.opciones(q('#medio'), datos.medios, 'Seleccionar medio');
    ui.opciones(q('#cliente'), datos.clientes.map(c => ({
        id: c.id, nombre: c.nombre + (c.documento ? ' · ' + c.documento : '')
    })), 'Público general');
    ui.opciones(q('#categoria'), [...new Set(datos.productos.map(p => p.categoria).filter(Boolean))]
        .sort().map(nombre => ({id: nombre, nombre})), 'Todas las categorías');
    if (datos.sucursales.length === 1) q('#sucursal').value = datos.sucursales[0].id;
    if (datos.medios.length === 1) q('#medio').value = datos.medios[0].id;
    q('#campo-descuento').hidden = !datos.permiteDescuento;
    q('#administrar-caja').hidden = !datos.controlaCaja;
    actualizarSucursal();
    actualizarPago();
}

function actualizarSucursal() {
    const sucursalId = ui.id(q('#sucursal').value);
    const almacenes = datos.almacenes.filter(a => a.sucursalId === sucursalId);
    ui.opciones(q('#almacen'), almacenes, 'Almacén de la sucursal');
    q('#campo-almacen').hidden = almacenes.length === 0;
    if (almacenes.length === 1) q('#almacen').value = almacenes[0].id;
    const cajas = datos.cajas.filter(c => c.sucursalId === sucursalId);
    ui.opciones(q('#caja'), cajas, 'Seleccionar caja');
    if (cajas.length === 1) q('#caja').value = cajas[0].id;
    actualizarPago();
}

function actualizarPago() {
    const medio = datos?.medios.find(m => m.id === ui.id(q('#medio').value));
    const efectivo = Boolean(medio?.efectivo);
    q('#campo-caja').hidden = !(efectivo && datos.controlaCaja);
    q('#caja').required = !q('#campo-caja').hidden;
    q('#campo-recibido').hidden = !efectivo;
    q('#recibido').required = efectivo;
    q('#campo-referencia').hidden = !medio?.requiereReferencia && (efectivo || !medio);
    q('#referencia').required = Boolean(medio?.requiereReferencia);
    const conDescuento = Number(q('#descuento').value) > 0;
    q('#campo-motivo').hidden = !conDescuento;
    q('#motivo').required = conDescuento;
    q('#etiqueta-vuelto').hidden = !efectivo;
    q('#vuelto').hidden = !efectivo;
    const recibido = Number(q('#recibido').value);
    q('#vuelto').textContent = efectivo && cotizacion && recibido >= cotizacion.total
        ? ui.moneda(recibido - cotizacion.total) : '—';
}

async function cargarStock() {
    const id = q('#sucursal').value;
    const almacenId = q('#almacen').value;
    const consulta = ++revisionStock;
    stockPorAlmacen = null;
    if (!id) { dibujarCatalogo(); return; }
    try {
        const s = await ui.api('pos/stock?sucursalId='+id+(almacenId?'&almacenId='+almacenId:''));
        if (consulta !== revisionStock) return;
        stockPorAlmacen = s;
    } catch(e) {
        if (consulta !== revisionStock) return;
        stockPorAlmacen = {};
        ui.mensaje(e.message,true);
    }
    dibujarCatalogo();
    dibujarCarrito();
}
function dibujarCatalogo() {
    const texto = ui.textoBusqueda(q('#buscar-producto').value);
    const categoria = q('#categoria').value;
    const lista = datos.productos.filter(p => (!categoria || p.categoria === categoria)
        && ui.textoBusqueda(p.etiqueta + ' ' + p.codigo).includes(texto));
    q('#contador-productos').textContent = lista.length + ' productos';
    const rejilla = q('#catalogo-pos');
    rejilla.replaceChildren();
    for (const producto of lista) {
        const tarjeta = ui.node('article', null, 'producto-tarjeta');
        const agregar = ui.node('button', 'Agregar');
        agregar.type = 'button';
        agregar.disabled = !datos.puedeCobrar || stock(producto) <= (carrito.get(producto.id) ?? 0) || Boolean(cobroPendiente);
        agregar.setAttribute('aria-label', 'Agregar ' + producto.etiqueta);
        agregar.onclick = () => cambiarCantidad(producto, 1);
        tarjeta.append(ui.imagen(producto), ui.node('strong', producto.etiqueta),
            ui.node('small', producto.codigo + ' · Disponible ' + stock(producto)),
            ui.node('strong', ui.moneda(producto.precio)), agregar);
        rejilla.append(tarjeta);
    }
    if (!lista.length) rejilla.append(ui.node('p', 'No se encontraron productos.'));
}

function cambiarCantidad(producto, diferencia) {
    if (cobroPendiente) return;
    const cantidad = (carrito.get(producto.id) ?? 0) + diferencia;
    if (diferencia > 0 && cantidad > stock(producto)) return;
    if (cantidad <= 0) carrito.delete(producto.id);
    else carrito.set(producto.id, cantidad);
    dibujarCarrito();
    dibujarCatalogo();
    pedirCotizacion();
}

function dibujarCarrito() {
    const lista = q('#carrito');
    lista.replaceChildren();
    q('#carrito-vacio').hidden = carrito.size > 0;
    q('#vaciar').disabled = carrito.size === 0 || Boolean(cobroPendiente);
    for (const [id, cantidad] of carrito) {
        const p = datos.productos.find(producto => producto.id === id);
        if (!p) continue;
        const fila = ui.node('li', null, 'carrito-item');
        const acciones = ui.node('div', null, 'cantidad-control');
        const restar = ui.node('button', '−', 'secundario pequeno');
        const sumar = ui.node('button', '+', 'secundario pequeno');
        restar.type = sumar.type = 'button';
        restar.setAttribute('aria-label', 'Quitar una unidad de ' + p.etiqueta);
        sumar.setAttribute('aria-label', 'Añadir una unidad de ' + p.etiqueta);
        restar.disabled = Boolean(cobroPendiente);
        sumar.disabled = cantidad >= stock(p) || Boolean(cobroPendiente);
        restar.onclick = () => cambiarCantidad(p, -1);
        sumar.onclick = () => cambiarCantidad(p, 1);
        acciones.append(restar, ui.node('strong', cantidad), sumar);
        fila.append(ui.node('strong', p.etiqueta), ui.node('small', ui.moneda(p.precio) + ' por unidad'), acciones);
        lista.append(fila);
    }
}

function mostrarTotal() {
    q('#subtotal').textContent = cotizacion ? ui.moneda(cotizacion.subtotal) : '—';
    q('#impuesto').textContent = cotizacion ? ui.moneda(cotizacion.impuesto) : '—';
    q('#descuento-total').textContent = cotizacion ? ui.moneda(cotizacion.descuento) : '—';
    q('#total').textContent = cotizacion ? ui.moneda(cotizacion.total) : '—';
    q('#confirmar-cobro').disabled = !datos?.puedeCobrar || !cotizacion || Boolean(cobroPendiente);
    actualizarPago();
}

function pedirCotizacion() {
    clearTimeout(temporizador);
    const miRevision = ++revision;
    cotizacion = null;
    mostrarTotal();
    const carritoActual = formularioCotizacion();
    if (!carritoActual.items.length || !carritoActual.sucursalId || cobroPendiente) return;
    temporizador = setTimeout(async () => {
        try {
            const resultado = await ui.api('pos/cotizar', 'POST', carritoActual);
            if (miRevision !== revision) return;
            cotizacion = resultado;
            firmaCotizacion = JSON.stringify(carritoActual);
            ui.mensaje('');
            mostrarTotal();
        } catch (e) {
            if (miRevision === revision) ui.mensaje(e.message, true);
        }
    }, 180);
}

function uuid() {
    const bytes = crypto.getRandomValues(new Uint8Array(16));
    bytes[6] = bytes[6] & 15 | 64;
    bytes[8] = bytes[8] & 63 | 128;
    const hex = Array.from(bytes, b => b.toString(16).padStart(2, '0')).join('');
    return [hex.slice(0, 8), hex.slice(8, 12), hex.slice(12, 16), hex.slice(16, 20), hex.slice(20)].join('-');
}

function bloquearEdicion() {
    for (const campo of q('#cobro').querySelectorAll('input, select')) campo.disabled = Boolean(cobroPendiente);
    q('#reintentar-cobro').hidden = !cobroPendiente;
    dibujarCarrito();
    dibujarCatalogo();
    mostrarTotal();
}

async function enviarCobro() {
    const reintentar = q('#reintentar-cobro');
    reintentar.disabled = true;
    let ticket;
    try {
        ticket = await ui.api('pos/cobrar', 'POST', cobroPendiente);
    } catch (e) {
        if (e.status >= 400 && e.status < 500 && e.status !== 401) {
            guardarPendiente(null);
            pedirCotizacion();
            ui.mensaje(e.message, true);
        } else {
            ui.mensaje(e.message + ' Reintenta este cobro para recuperar el resultado.', true);
        }
        return;
    } finally {
        reintentar.disabled = false;
        if (!ticket) bloquearEdicion();
    }
    guardarPendiente(null);
    carrito.clear();
    q('#descuento').value = '0';
    q('#motivo').value = q('#referencia').value = q('#recibido').value = '';
    q('#ticket-confirmado').textContent = 'Venta #' + ticket.id + ' registrada · ' + ui.moneda(ticket.total) + '. ';
    q('#ticket-enlace').href = '/pos/ticket/' + ticket.id;
    q('#ticket-listo').hidden = false;
    pedirCotizacion();
    bloquearEdicion();
    try {
        datos = await ui.api('pos/datos');
        cargarOpciones();
        await cargarStock();
        dibujarCatalogo();
    } catch (e) {
        ui.mensaje('El cobro se registró. No se pudo actualizar el catálogo: ' + e.message, true);
    }
}

q('#cobro').addEventListener('submit', e => {
    e.preventDefault();
    const d = formularioCotizacion();
    if (!cotizacion || firmaCotizacion !== JSON.stringify(d) || cobroPendiente) return;
    const medio = datos.medios.find(m => m.id === ui.id(q('#medio').value));
    if (!medio) return;
    guardarPendiente({
        carrito: d, solicitudId: uuid(), clienteId: ui.id(q('#cliente').value), medioId: medio.id,
        cajaId: medio.efectivo ? ui.id(q('#caja').value) : null, referencia: q('#referencia').value.trim() || null,
        motivoDescuento: q('#motivo').value.trim() || null, totalEsperado: cotizacion.total,
        efectivoRecibido: medio.efectivo ? Number(q('#recibido').value) : null
    });
    bloquearEdicion();
    enviarCobro();
});
q('#reintentar-cobro').onclick = enviarCobro;
q('#buscar-producto').oninput = () => datos && dibujarCatalogo();
q('#categoria').onchange = () => datos && dibujarCatalogo();
q('#sucursal').onchange = () => { actualizarSucursal(); cargarStock(); pedirCotizacion(); };
q('#almacen').onchange = () => { cargarStock(); pedirCotizacion(); };
q('#medio').onchange = actualizarPago;
q('#recibido').oninput = actualizarPago;
q('#descuento').oninput = pedirCotizacion;
q('#vaciar').onclick = () => { carrito.clear(); dibujarCarrito(); dibujarCatalogo(); pedirCotizacion(); };
q('#volver-pos').onclick = () => { q('#historial').hidden = true; q('#pos-operacion').hidden = false; };
q('#ver-historial').onclick = e => ui.ejecutar(async () => {
    const historial = await ui.api('pos/ventas');
    const cuerpo = q('#ventas-recientes');
    cuerpo.replaceChildren();
    for (const v of historial) {
        const fila = ui.node('tr');
        for (const valor of ['#' + v.id, ui.fecha(v.fecha), v.cliente, v.sucursal, v.estado, ui.moneda(v.total)])
            fila.append(ui.node('td', valor));
        const celda = ui.node('td');
        const enlace = ui.node('a', 'Abrir ticket');
        enlace.href = '/pos/ticket/' + v.id;
        enlace.target = '_blank';
        enlace.rel = 'noopener';
        celda.append(enlace);
        fila.append(celda);
        cuerpo.append(fila);
    }
    if (!historial.length) {
        const celda = ui.node('td', 'Aún no hay ventas.');
        celda.colSpan = 7;
        const fila = ui.node('tr');
        fila.append(celda);
        cuerpo.append(fila);
    }
    q('#historial').hidden = false;
    q('#pos-operacion').hidden = true;
}, e.currentTarget);

ui.ejecutar(async () => {
    datos = await ui.api('pos/datos');
    cargarOpciones();
        await cargarStock();
    bloquearEdicion();
    if (cobroPendiente) ui.mensaje('Hay un cobro por confirmar. Reintenta para recuperar su resultado.');
    else if (!datos.puedeCobrar) ui.mensaje("Tu permiso para el POS es de consulta.");
    else if (!datos.sucursales.length || !datos.medios.length) ui.mensaje('Configura una sucursal y un medio de pago antes de cobrar.');
});
