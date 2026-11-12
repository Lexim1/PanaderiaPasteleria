import assert from 'node:assert/strict';
import {randomUUID} from 'node:crypto';
import {writeFileSync} from 'node:fs';

const base = process.env.TEST_BASE_URL ?? 'http://127.0.0.1:18120';
if (!['http://127.0.0.1:18120','http://localhost:18120'].includes(base))
    throw new Error('Ejecute contra la base aislada panaderia_video_verificacion en el puerto 18120.');
const evidencias = [];
const sufijo = String(Date.now()).slice(-9);
const clavePersonal = 'Video-QA-' + sufijo + '-26';
const admin = 'admin1:admin123';
const otraEmpresa = 'admin2:admin123';
const g = '/api/gestion/';
const fecha = dias => {
    const d = new Date(Date.now() + dias * 86400000);
    return new Intl.DateTimeFormat('sv-SE', {timeZone:'America/Lima'}).format(d);
};

async function req(nombre, metodo, url, body, status=200, cred=admin) {
    const esArchivo = body instanceof FormData;
    const headers = {Authorization:'Basic ' + Buffer.from(cred).toString('base64')};
    if (body !== undefined && !esArchivo) headers['Content-Type']='application/json';
    const respuesta = await fetch(base + url, {method:metodo, headers,
        body:esArchivo ? body : body === undefined ? undefined : JSON.stringify(body)});
    const texto = await respuesta.text();
    let datos;
    try { datos = JSON.parse(texto); } catch { datos = texto; }
    if (respuesta.status !== status) {
        const detalle = typeof datos === 'object' && datos != null ? datos.message ?? datos.error ?? '' : texto.slice(0,300);
        throw new Error(nombre + ' → HTTP ' + respuesta.status + ' (esperado ' + status + '): ' + detalle);
    }
    evidencias.push({nombre, estado:respuesta.status});
    console.log('OK ' + nombre);
    return datos;
}
const get = (nombre, ruta, estado, cred) => req(nombre,'GET',g+ruta,undefined,estado,cred);
const post = (nombre,ruta,body,estado,cred) => req(nombre,'POST',g+ruta,body,estado,cred);
const put = (nombre,ruta,body,estado,cred) => req(nombre,'PUT',g+ruta,body,estado,cred);
const config = (tipo, nombre, opciones={}) => post('Crear '+tipo+' '+nombre,'configuracion',{
    tipo,nombre:nombre+' QA '+sufijo,activo:true,requiereReferencia:false,...opciones
},201);

async function usuario(rol, suf) {
    const u = await post('Alta '+rol+' '+suf,'usuarios',{
        username:'qa'+rol.toLowerCase()+sufijo+suf, nombres:'Control', apellidos:'QA', rol, activo:true
    },201);
    const temporal = u.username+':'+u.claveTemporal;
    await post('Activar '+rol+' '+suf,'clave',{actual:u.claveTemporal,nueva:clavePersonal},204,temporal);
    return {id:u.id, username:u.username, auth:u.username+':'+clavePersonal};
}

const sucursal = await config('SUCURSAL','Principal');
const origen = await config('ALMACEN','Materias y producción',{sucursalId:sucursal.id});
const destino = await config('ALMACEN','Mostrador',{sucursalId:sucursal.id});
const turno = await config('TURNO','Mañana',{sucursalId:sucursal.id,horaInicio:'06:00:00',horaFin:'14:00:00'});
const equipo = await config('RECURSO','Horno',{sucursalId:sucursal.id,capacidadParalela:1});
const medio = await config('MEDIO_PAGO','Efectivo',{clase:'EFECTIVO'});
const categoria = await config('CATEGORIA','Pastelería');
await post('Configurar impuesto vigente','tributacion',{porcentaje:18,incluido:true,vigenteDesde:'2020-01-01T00:00:00',motivo:'Prueba aislada'},201);
const cajero = await usuario('CAJERO','a');
const panadero = await usuario('PANADERO','a');
const otro = await usuario('PANADERO','b');

const producto = await req('Crear producto para receta','POST','/api/productos',{
    codigo:'QA-T-'+sufijo,nombre:'Torta del video QA '+sufijo,categoria:'Pastelería',unidadVenta:'unidad',precio:10,activo:true
},201);
await put('Asignar categoría y ficha','catalogo-productos/'+producto.id+'/ficha',{
    categoriaId:categoria.id, descripcion:'Torta para pruebas', alergenos:'Gluten', stockMinimo:3
});
const imagen = new FormData();
const png = Buffer.from('iVBORw0KGgoAAAANSUhEUgAAAAIAAAACCAYAAABytg0kAAAAAXNSR0IArs4c6QAAAARnQU1BAACxjwv8YQUAAAAJcEhZcwAADsMAAA7DAcdvqGQAAAAQSURBVBhXY0iZ+vY/AzIAACvbAubXrJiuAAAAAElFTkSuQmCC','base64');
imagen.append('archivo',new Blob([png],{type:'image/png'}),'producto.png');
const rutaImagen = 'catalogo-productos/'+producto.id+'/imagen';
await post('Guardar foto PNG del producto',rutaImagen,imagen,204);
const foto = await fetch(base+g+rutaImagen,{headers:{Authorization:'Basic '+Buffer.from(cajero.auth).toString('base64')}});
assert.equal(foto.status,200);
assert.equal(foto.headers.get('content-type'),'image/png');
assert.deepEqual(Buffer.from(await foto.arrayBuffer()),png);
evidencias.push({nombre:'Recuperar la foto persistida desde caja',estado:foto.status});
await get('Bloquear foto de otra empresa',rutaImagen,404,otraEmpresa);
await put('Configurar vida útil','productos/'+producto.id+'/configuracion',{tipo:'ELABORADO',vidaUtilDias:4,precio:10,motivo:'Trazabilidad'});
const variante = await post('Crear presentación con SKU propio','catalogo-productos/'+producto.id+'/variantes',{
    codigo:'QA-P-'+sufijo,presentacion:'Porción',unidadVenta:'porción',precio:2.5
},201);
assert.equal(variante.padreId,producto.id);
assert.equal(variante.stock,0);
assert.equal(variante.precio,2.5);
await post('Bloquear variante de otra empresa','catalogo-productos/'+producto.id+'/variantes',{
    codigo:'QA-OTRO-'+sufijo,presentacion:'Porción',unidadVenta:'unidad',precio:1
},404,otraEmpresa);
await put('Activar lote en producto sin stock','inventario/control-lote',{
    tipo:'PRODUCTO',articuloId:producto.id,habilitado:true
},204);

const insumo = await req('Crear insumo','POST','/api/insumos',{
    codigo:'QA-I-'+sufijo,nombre:'Harina QA '+sufijo,unidadMedida:'kg',stockActual:0,stockMinimo:1,activo:true
},201);
await put('Activar lote en insumo','inventario/control-lote',{tipo:'INSUMO',articuloId:insumo.id,habilitado:true},204);
const prov = await post('Crear proveedor','proveedores',{
    tipoDocumento:'RUC',documento:'20'+sufijo,nombre:'Proveedor QA '+sufijo,condicionPago:'Crédito',activo:true
},201);
const compra = await post('Crear solicitud con almacén destino','compras',{
    proveedorId:prov.id,almacenId:origen.id,motivo:'Prueba recepción parcial',
    items:[{insumoId:insumo.id,cantidad:20,costoUnitario:2}]
},201);
await post('Ordenar compra','compras/'+compra.id+'/ordenar',{});
const compraDetalle = await get('Leer detalle de orden de compra','compras/'+compra.id);
const detalleId = compraDetalle.detalles[0].id;
const recibir = (aceptada,rechazada,lote,vencimiento,motivoRechazo=null) => ({
    almacenId:origen.id,items:[{detalleId,aceptada,rechazada,lote,vencimiento,motivoRechazo}]
});
await post('Bloquear lote vencido y revertir recepción','compras/'+compra.id+'/recibir',recibir(1,0,'VENCIDO',fecha(-1)),409);
const parcial = await post('Recibir primera parte en lote A','compras/'+compra.id+'/recibir',recibir(5,0,'A-'+sufijo,fecha(10)));
assert.equal(parcial.estado,'PARCIAL');
assert.equal(parcial.saldo,10);
const recepcion = {...recibir(3,1,'B-'+sufijo,fecha(5),'Empaque abierto'),solicitudId:randomUUID()};
const segunda = await post('Aceptar lote B y rechazar una unidad','compras/'+compra.id+'/recibir',recepcion);
assert.equal(segunda.detalles[0].pendiente,11);
assert.equal(segunda.totalAceptado,16);
assert.equal(segunda.detalles[0].rechazada,1);
const repetida = await post('Reintentar recepción sin ingresar dos veces','compras/'+compra.id+'/recibir',recepcion);
assert.equal(repetida.detalles[0].pendiente,11);
assert.equal((await get('Consultar historial de recepción','compras/'+compra.id+'/recepciones')).length,2);
await post('Bloquear recepción por encima del pedido','compras/'+compra.id+'/recibir',recibir(12,0,'C-'+sufijo,fecha(20)),409);

const receta = await post('Crear receta con duración y horneado','recetas',{
    productoId:producto.id,nombre:'Receta de torta',rendimiento:4,minutos:45,minutosHorneado:30,
    procedimiento:'Mezclar y hornear',recursos:'Horno',ingredientes:[{insumoId:insumo.id,cantidad:4}]
},201);
const futuro = await req('Registrar encargo sin reservar stock','POST','/api/pedidos',{
    nombreCliente:'Cliente de prueba',contacto:'000000000',modalidad:'ENCARGO',fechaEntrega:fecha(1)+'T12:00:00',
    items:[{productoId:producto.id,cantidad:2}],reservarStock:false,sucursalId:sucursal.id,almacenId:origen.id
},201);
await req('Confirmar encargo para producción','PATCH','/api/pedidos/'+futuro.id+'/estado',{estado:'CONFIRMADO'});
const demanda = await get('Incluir encargo confirmado en demanda','planificacion/demanda?fecha='+fecha(1)
    +'&sucursalId='+sucursal.id+'&almacenId='+origen.id);
assert.equal(demanda.productos.find(x=>x.recetaId===receta.id).pendientesSinReserva,2);
const linea = {recetaId:receta.id,cantidad:4,trabajadorId:panadero.id,equipoId:equipo.id};
const planDatos = {fecha:fecha(0),sucursalId:sucursal.id,turnoId:turno.id,almacenOrigenId:origen.id,almacenDestinoId:origen.id,lineas:[linea]};
const sobrecarga = await post('Detectar sobrecarga y falta de insumos','planificacion/revisar',{
    ...planDatos,lineas:[{...linea,cantidad:100}]
});
assert(sobrecarga.alertas.some(a=>a.includes('Sobrecarga')));
assert(sobrecarga.alertas.some(a=>a.includes('insuficiente')));
const plan = await post('Guardar plan por fecha, turno y sucursal','planificacion',planDatos,201);
await put('Editar borrador sin crear duplicado','planificacion/'+plan.id,planDatos);
const ordenes = await post('Aprobar y generar orden','planificacion/'+plan.id+'/aprobar');
assert.equal(ordenes.length,1);
const orden = ordenes[0];
assert.equal(orden.trabajadorId,panadero.id);
await post('Evitar segunda aprobación','planificacion/'+plan.id+'/aprobar',undefined,409);
assert((await get('Panadero consulta sus órdenes','produccion',200,panadero.auth)).some(o=>o.id===orden.id));
await get('Panadero ajeno no accede a la orden','produccion/'+orden.id,404,otro.auth);
await req('Impedir avance por otro panadero','PATCH',g+'produccion/'+orden.id+'/estado',{estado:'EN_PROCESO'},404,otro.auth);
const proceso = await req('Consumir insumos por FEFO','PATCH',g+'produccion/'+orden.id+'/estado',
    {estado:'EN_PROCESO'},200,panadero.auth);
assert.equal(proceso.consumos.find(x=>x.lote.codigo==='B-'+sufijo).cantidad,3);
assert.equal(proceso.consumos.find(x=>x.lote.codigo==='A-'+sufijo).cantidad,1);
const fin = await post('Finalizar con conformes y defectos','produccion/'+orden.id+'/finalizar',{
    conforme:3,defectuosa:1,observaciones:'Se descartó una unidad'
},200,panadero.auth);
assert.equal(fin.estado,'FINALIZADA');
assert.equal((await get('Consultar historial de avances','produccion/'+orden.id+'/avances',200,panadero.auth)).length,2);
const saldoInicial = (await get('Ver producto terminado en almacén','inventario')).existencias
    .find(x=>x.articulo.tipo==='PRODUCTO'&&x.articulo.id===producto.id&&x.almacenId===origen.id);
assert.equal(saldoInicial.cantidad,3);
const lote = saldoInicial.lotes[0];
await post('Trasladar lote al mostrador','inventario/traslados',{
    tipo:'PRODUCTO',articuloId:producto.id,origenId:origen.id,destinoId:destino.id,cantidad:1,
    lote:lote.codigo,vencimiento:lote.vencimiento,motivo:'Abastecer POS'
},204);
await req('Bloquear desactivar un almacén con saldo','DELETE',g+'configuracion/'+destino.id,undefined,409);

const caja = await post('Abrir caja del cajero','cajas',{
    sucursalId:sucursal.id,turnoId:turno.id,fondoInicial:50
},201,cajero.auth);
const carrito = {sucursalId:sucursal.id,almacenId:destino.id,items:[{productoId:producto.id,cantidad:1}],descuento:0};
const cotizacion = await post('Cotizar precio e impuesto en servidor','pos/cotizar',carrito,200,cajero.auth);
assert.equal(cotizacion.total,10);
const cobro = {carrito,solicitudId:randomUUID(),medioId:medio.id,cajaId:caja.id,totalEsperado:cotizacion.total,efectivoRecibido:20};
await post('Bloquear cobro por importe cambiado','pos/cobrar',{...cobro,totalEsperado:9},409,cajero.auth);
const [ticket, simultaneo] = await Promise.all([
    post('Cobrar venta y emitir ticket interno','pos/cobrar',cobro,200,cajero.auth),
    post('Evitar segundo cobro simultáneo','pos/cobrar',cobro,200,cajero.auth)
]);
assert.equal(simultaneo.id,ticket.id);
assert.equal(ticket.vuelto,10);
assert.equal(ticket.total,10);
assert.equal((await post('Reintentar el cobro sin duplicar','pos/cobrar',cobro,200,cajero.auth)).id,ticket.id);
const stock = await get('Verificar stock por almacén tras cobro','pos/stock?sucursalId='+sucursal.id+'&almacenId='+destino.id,200,cajero.auth);
assert.equal(stock[producto.id],0);
assert.equal((await get('Verificar saldo exacto en caja','cajas/'+caja.id,200,cajero.auth)).saldoEsperado,60);
assert((await get('Verificar historial de ventas del cajero','pos/ventas',200,cajero.auth)).some(v=>v.id===ticket.id));
await get('Bloquear ticket de otra empresa','pos/ventas/'+ticket.id,404,otraEmpresa);
await get('Panadero no entra a POS','pos/datos',403,panadero.auth);
await put('Limitar POS a consulta','usuarios/'+cajero.id+'/permisos',{reglas:[{modulo:'VENTAS',consultar:true,operar:false}]});
assert.equal((await get('Lectura POS permitida','pos/datos',200,cajero.auth)).puedeCobrar,false);
await post('Permiso de escritura rechazado en servidor','pos/cobrar',cobro,403,cajero.auth);
await put('Restaurar operación POS del usuario de prueba','usuarios/'+cajero.id+'/permisos',{reglas:[{modulo:'VENTAS',consultar:true,operar:true}]});
await post('Cerrar caja con saldo exacto','cajas/'+caja.id+'/cerrar',{saldoContado:60,observacion:'Prueba'},200,cajero.auth);
await get('Exportar existencias a CSV','exportacion?tipo=existencias&formato=csv');
const datos = {sucursal:sucursal.id,origen:origen.id,destino:destino.id,turno:turno.id,medio:medio.id,
    producto:producto.id,insumo:insumo.id,compra:compra.id,orden:orden.id,ticket:ticket.id,
    usuarioCajero:cajero.username, usuarioPanadero:panadero.username, sufijo};
const archivo = process.env.TEST_EVIDENCE ?? new URL('./operacion-video-evidencia.json',import.meta.url);
writeFileSync(archivo,JSON.stringify({pruebas:evidencias.length,resultados:evidencias,datos},null,2));
console.log('TOTAL '+evidencias.length+' verificaciones HTTP y de negocio satisfactorias');
