const assert = require('node:assert/strict');
const path = require('node:path');
const fs = require('node:fs');
const {chromium} = require(process.env.PLAYWRIGHT_DIR || 'playwright');
const base = 'http://127.0.0.1:18120';
const salida = process.env.PANTALLAS_DIR || path.resolve('target','pantallas');
const {datos: d} = JSON.parse(fs.readFileSync(process.env.TEST_EVIDENCE || 'pruebas/operacion-video-evidencia.json','utf8'));
const clave = 'Video-QA-' + d.sufijo + '-26';
const nombre = 'Torta del video QA ' + d.sufijo;

async function acceso(browser, usuario, password) {
    const page = await browser.newPage({viewport:{width:1440,height:1000}});
    const errores = [];
    page.on('pageerror', e => errores.push(e.message));
    await page.goto(base + '/login');
    await page.locator('[name=username]').fill(usuario);
    await page.locator('[name=password]').fill(password);
    await page.locator('form button[type=submit],form button').first().click();
    await page.waitForURL('**/dashboard', {timeout:12000});
    await page.getByRole('heading',{name:'Panel de control',exact:true}).waitFor();
    return {page, errores};
}

async function ir(page, ruta) {
    const r = await page.goto(base+ruta);
    assert.equal(r.status(),200,ruta);
}
async function movil(page, ruta) {
    await page.setViewportSize({width:390,height:844});
    await ir(page,ruta);
    assert(await page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth+2),
        'Desbordamiento en ' + ruta);
}
async function screenshot(page, nombre) {
    await page.screenshot({path:path.join(salida,nombre+'.png'),fullPage:false});
}

(async () => {
    fs.mkdirSync(salida,{recursive:true});
    const browser = await chromium.launch({headless:true,channel:process.env.BROWSER_CHANNEL || 'msedge'});
    const r = [];
    try {
        const administrador = await acceso(browser,'admin1','admin123');
        const ap = administrador.page;
        assert(await ap.getByText('Ingresos de los últimos 7 días',{exact:true}).isVisible());
        await screenshot(ap,'administrador');
        await ir(ap,'/catalogo');
        await ap.locator('#buscar').fill(nombre);
        await ap.locator('.producto-tarjeta').first().waitFor();
        assert(await ap.getByText('Agregar presentación',{exact:true}).first().isVisible());
        await ir(ap,'/inventario');
        await ap.locator('#buscar').fill(nombre);
        await ap.getByText(nombre + ' · QA-T-' + d.sufijo,{exact:true}).first().waitFor();
        await ap.locator('#saldos details summary').first().click();
        assert(await ap.getByText(/Sugerido FEFO/).first().isVisible());
        await screenshot(ap,'inventario');
        await ir(ap,'/gestion?modulo=compras');
        await ap.getByRole('heading',{name:'Compras',exact:true}).waitFor();
        await ap.locator('#registros tr').first().waitFor();
        await ap.locator('#buscar').fill(String(d.compra));
        await ap.locator('#actualizar').click();
        await ap.locator('#registros tr').filter({has:ap.getByText('PARCIAL',{exact:true})}).first()
            .getByRole('button',{name:'Ver / operar'}).click();
        await ap.getByRole('button',{name:'Registrar recepción',exact:true}).click();
        await ap.locator('[name=aceptada]').first().waitFor({state:'visible'});
        assert(await ap.locator('[name=motivoRechazo]').first().isVisible());
        await ir(ap,'/reportes/exportacion?tipo=ventas');
        assert(await ap.getByRole('button',{name:'Imprimir o guardar PDF'}).isVisible());
        assert(await ap.locator('tbody tr').first().getByText('CONFIRMADA',{exact:true}).isVisible());
        await ap.pdf({path:path.join(salida,'reporte-ventas.pdf'),preferCSSPageSize:true,printBackground:true});
        r.push('Administrador: dashboard, catálogo, lotes, recepción y reporte PDF');

        const cajero = await acceso(browser,d.usuarioCajero,clave);
        const cp = cajero.page;
        assert.equal(await cp.getByRole('link',{name:'Personal y permisos',exact:true}).count(),0);
        await ir(cp,'/gestion?modulo=cajas');
        await cp.getByRole('heading',{name:'Caja',exact:true}).waitFor();
        await cp.locator('#registros tr').first().waitFor();
        const cajas = await (await cp.request.get(base+'/gestion/api/cajas')).json();
        if (!cajas.some(c => !c.cierre && c.sucursal.id === d.sucursal)) {
            await cp.locator('#nuevo').click();
            await cp.locator('[name=sucursalId]').selectOption(String(d.sucursal));
            await cp.locator('[name=turnoId]').selectOption(String(d.turno));
            await cp.locator('[name=fondoInicial]').fill('40');
            await cp.getByRole('button',{name:'Guardar operación'}).click();
            await cp.locator('#mensaje').filter({hasText:'Operación guardada'}).waitFor();
        }
        await ir(cp,'/pos');
        await cp.locator('#sucursal').selectOption(String(d.sucursal));
        await cp.locator('#almacen').selectOption(String(d.origen));
        await cp.locator('#medio').selectOption(String(d.medio));
        await cp.locator('#buscar-producto').fill(nombre);
        const agregar = cp.getByRole('button',{name:'Agregar '+nombre,exact:true});
        await agregar.click();
        await cp.locator('#total').filter({hasText:/10[.,]00/}).waitFor();
        await cp.locator('#recibido').fill('20');
        await screenshot(cp,'cajero-pos');
        await cp.getByRole('button',{name:'Cobrar',exact:true}).click();
        await cp.locator('#ticket-listo').waitFor({state:'visible'});
        const enlace = await cp.locator('#ticket-enlace').getAttribute('href');
        await ir(cp,enlace);
        assert(await cp.getByText(/Ticket interno #/).isVisible());
        assert(await cp.getByText('Vuelto',{exact:true}).isVisible());
        await screenshot(cp,'ticket');
        await movil(cp,'/pos');
        r.push('Cajero: caja y cobro real desde la interfaz, ticket y POS en móvil');

        const panadero = await acceso(browser,d.usuarioPanadero,clave);
        const pp = panadero.page;
        assert.equal(await pp.getByRole('link',{name:'Punto de venta',exact:true}).count(),0);
        await ir(pp,'/taller');
        const fila = pp.locator('#ordenes tr').filter({hasText:'#'+d.orden});
        await fila.getByRole('button',{name:'Ver orden'}).click();
        await pp.getByText('Insumos consumidos',{exact:true}).waitFor();
        assert(await pp.getByText(/Lote B-/).isVisible());
        await pp.getByRole('button',{name:'Cerrar',exact:true}).click();
        await screenshot(pp,'panadero');
        await movil(pp,'/taller');
        r.push('Panadero: panel propio, orden y lotes consumidos, taller en móvil');
        assert.deepEqual([...administrador.errores,...cajero.errores,...panadero.errores],[]);
        fs.writeFileSync(path.join(salida,'pantallas-evidencia.json'),JSON.stringify({resultados:r},null,2));
        r.forEach(x=>console.log('OK '+x));
    } finally { await browser.close(); }
})().catch(e=>{console.error(e.message);process.exitCode=1;});
