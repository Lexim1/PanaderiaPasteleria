'use strict';
const q = ui.q;
const admin = document.body.dataset.admin === 'true';
let productos = [];
let categorias = [];
let seleccionado;

async function cargar() {
    productos = await ui.api('catalogo-productos');
    if (admin) categorias = (await ui.api('configuracion')).filter(c => c.activo && c.tipo === 'CATEGORIA');
    const nombres = [...new Set(productos.map(p => p.categoria).filter(Boolean))].sort();
    ui.opciones(q('#categoria'), nombres.map(nombre => ({id: nombre, nombre})), 'Todas las categorías');
    renderizar();
}

function renderizar() {
    const filtro = ui.textoBusqueda(q('#buscar').value);
    const categoria = q('#categoria').value;
    const rejilla = q('#productos');
    const lista = productos.filter(p => (!categoria || p.categoria === categoria)
        && ui.textoBusqueda(p.codigo + ' ' + p.etiqueta).includes(filtro));
    q('#conteo').textContent = lista.length + ' productos y presentaciones';
    rejilla.replaceChildren();
    for (const p of lista) {
        const tarjeta = ui.node('article', null, 'producto-tarjeta');
        tarjeta.append(ui.imagen(p), ui.node('strong', p.etiqueta),
            ui.node('small', p.codigo + (p.categoria ? ' · ' + p.categoria : '')),
            ui.node('strong', ui.moneda(p.precio)),
            ui.node('small', 'Stock ' + p.stock + ' · ' + (p.unidadVenta || 'unidad')));
        if (!p.activo) tarjeta.append(ui.node('span', 'Inactivo', 'insignia DESACTIVADA'));
        if (p.stockMinimo != null && p.stock <= p.stockMinimo)
            tarjeta.append(ui.node('span', 'Stock bajo', 'insignia PENDIENTE'));
        if (p.descripcion) tarjeta.append(ui.node('small', p.descripcion));
        if (p.alergenos) tarjeta.append(ui.node('small', 'Alérgenos: ' + p.alergenos));
        if (admin) {
            const enlace = ui.node('a', 'Editar código y precio');
            enlace.href = '/productos/' + p.id + '/editar';
            tarjeta.append(enlace, boton('Editar ficha y foto', () => ficha(p)));
            if (p.activo && !p.padreId) tarjeta.append(boton('Agregar presentación', () => variante(p)));
        }
        rejilla.append(tarjeta);
    }
    if (!lista.length) rejilla.append(ui.node('p', 'No se encontraron productos.'));
}

function boton(etiqueta, accion) {
    const b = ui.node('button', etiqueta, 'secundario pequeno');
    b.type = 'button';
    b.onclick = accion;
    return b;
}

function ficha(p) {
    seleccionado = p;
    q('#form-ficha').reset();
    q('#titulo-ficha').textContent = p.etiqueta;
    ui.mensaje('', false, '#aviso-ficha');
    ui.opciones(q('#ficha-categoria'), categorias, 'Conservar categoría de texto');
    q('#ficha-categoria').value = p.categoriaId ?? '';
    q('#descripcion').value = p.descripcion ?? '';
    q('#alergenos').value = p.alergenos ?? '';
    q('#minimo').value = p.stockMinimo ?? '';
    q('#ficha').showModal();
}

function variante(p) {
    seleccionado = p;
    q('#form-variante').reset();
    q('#titulo-variante').textContent = 'Presentación de ' + p.nombre;
    ui.mensaje('', false, '#aviso-variante');
    q('#variante').showModal();
}

q('#form-ficha').onsubmit = e => {
    e.preventDefault();
    ui.ejecutar(async () => {
        const id = seleccionado.id;
        const foto = q('#foto').files[0];
        if (foto) {
            const archivo = new FormData();
            archivo.append('archivo', foto);
            await ui.api('catalogo-productos/' + id + '/imagen', 'POST', archivo);
        }
        await ui.api('catalogo-productos/' + id + '/ficha', 'PUT', {
            categoriaId: ui.id(q('#ficha-categoria').value), descripcion: q('#descripcion').value.trim() || null,
            alergenos: q('#alergenos').value.trim() || null, stockMinimo: ui.id(q('#minimo').value)
        });
        q('#ficha').close();
        await cargar();
        ui.mensaje('Ficha guardada.');
    }, e.submitter, '#aviso-ficha');
};

q('#form-variante').onsubmit = e => {
    e.preventDefault();
    ui.ejecutar(async () => {
        await ui.api('catalogo-productos/' + seleccionado.id + '/variantes', 'POST', {
            codigo: q('#codigo-variante').value.trim(), presentacion: q('#nombre-variante').value.trim(),
            unidadVenta: q('#unidad-variante').value.trim(), precio: Number(q('#precio-variante').value)
        });
        q('#variante').close();
        await cargar();
        ui.mensaje('Presentación guardada. Registra su existencias en el módulo de inventario.');
    }, e.submitter, '#aviso-variante');
};

for (const cerrar of document.querySelectorAll('[data-cerrar]'))
    cerrar.onclick = () => q('#' + cerrar.dataset.cerrar).close();
q('#buscar').oninput = renderizar;
q('#categoria').onchange = renderizar;
ui.ejecutar(cargar);
