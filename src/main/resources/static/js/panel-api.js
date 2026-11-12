'use strict';
const ui = {
    q: selector => document.querySelector(selector),
    node(tag, texto, clase) {
        const elemento = document.createElement(tag);
        if (texto != null) elemento.textContent = texto;
        if (clase) elemento.className = clase;
        return elemento;
    },
    async api(ruta, metodo = 'GET', cuerpo) {
        const headers = {Accept: 'application/json'};
        if (metodo !== 'GET') headers[ui.q('meta[name=csrf-header]').content] = ui.q('meta[name=csrf]').content;
        const esFormulario = cuerpo instanceof FormData;
        if (cuerpo != null && !esFormulario) headers['Content-Type'] = 'application/json';
        const respuesta = await fetch('/gestion/api/' + ruta, {
            method: metodo, headers, body: esFormulario ? cuerpo : cuerpo == null ? undefined : JSON.stringify(cuerpo)
        });
        if (respuesta.redirected || respuesta.status === 401) {
            throw Object.assign(new Error('Inicie sesión de nuevo para continuar.'), {status: 401});
        }
        if (respuesta.status === 204) return null;
        const datos = await respuesta.json().catch(() => null);
        if (!respuesta.ok) {
            const detalle = datos?.errors?.map(e => e.campo + ': ' + e.mensaje).join(', ');
            throw Object.assign(new Error(detalle || datos?.message || 'No se pudo realizar la operación.'), {status: respuesta.status});
        }
        if (datos == null) throw new Error('El servidor devolvió una respuesta incompleta.');
        return datos;
    },
    mensaje(texto = '', error = false, destino = '#aviso') {
        const nodo = ui.q(destino);
        nodo.textContent = texto;
        nodo.classList.toggle('error', error);
    },
    async ejecutar(accion, boton, destino = '#aviso') {
        if (boton) boton.disabled = true;
        ui.mensaje('', false, destino);
        try { return await accion(); }
        catch (e) { ui.mensaje(e.message, true, destino); }
        finally { if (boton) boton.disabled = false; }
    },
    opciones(select, opciones, vacio) {
        const anterior = select.value;
        select.replaceChildren();
        if (vacio != null) select.add(new Option(vacio, ''));
        for (const o of opciones) select.add(new Option(o.nombre, o.id));
        if (Array.from(select.options).some(o => o.value === anterior)) select.value = anterior;
    },
    moneda: importe => new Intl.NumberFormat('es-PE', {style: 'currency', currency: 'PEN'}).format(Number(importe)),
    id: valor => valor ? Number(valor) : null,
    fecha: valor => valor ? valor.replace('T', ' ').slice(0, 16) : '—',
    textoBusqueda: valor => String(valor ?? '').normalize('NFD').replace(/\p{Diacritic}/gu, '').toLowerCase(),
    imagen(producto) {
        if (!producto.imagenId) return ui.node('div', 'Sin foto', 'producto-foto');
        const img = ui.node('img');
        img.src = '/gestion/api/catalogo-productos/' + producto.imagenId + '/imagen';
        img.alt = '';
        img.loading = 'lazy';
        return img;
    }
};
