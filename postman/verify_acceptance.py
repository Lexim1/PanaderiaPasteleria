from urllib.request import Request,urlopen
from urllib.error import HTTPError
import json,base64,time,sys
BASE='http://localhost:8082'; rows=[]
def call(method,path,user='admin1',password='admin123',body=None,ctype='application/json'):
 h={}
 if user: h['Authorization']='Basic '+base64.b64encode(f'{user}:{password}'.encode()).decode()
 data=None
 if body is not None:
  data=body if isinstance(body,bytes) else json.dumps(body).encode()
  h['Content-Type']=ctype
 rq=Request(BASE+path,data=data,headers=h,method=method)
 try:
  with urlopen(rq,timeout=10) as r: status=r.status; headers=r.headers; raw=r.read().decode()
 except HTTPError as e: status=e.code;headers=e.headers;raw=e.read().decode()
 try: payload=json.loads(raw) if raw else None
 except Exception: payload=raw
 return status,payload,headers
def check(label,expected,actual,ok=True):
 rows.append((label,expected,actual,'OK' if expected==actual and ok else 'ERROR'))
def expect(label,expected,method,path,**kw):
 s,j,h=call(method,path,**kw);check(label,expected,s);return j,h
# Authentication
j,_=expect('1 Sin credenciales',401,'GET','/api/auth/me',user=None);check('1 JSON 401',401,401,isinstance(j,dict) and j.get('path')=='/api/auth/me' and 'errors' not in j)
j,_=expect('2 ADMIN /me',200,'GET','/api/auth/me');check('2 contrato me',200,200,isinstance(j,dict) and set(j)=={'username','rol','empresa'} and j['rol']=='ADMIN')
expect('3 Clave errónea',401,'GET','/api/auth/me',password='mal')
# Product API
lst,_=expect('4 Lista productos paginada',200,'GET','/api/productos?page=0&size=100');check('4 formato paginado',200,200,all(k in lst for k in ('content','page','size','totalElements','totalPages')))
seed={x['codigo']:x for x in lst['content']};p1,p2,p3=(seed['P101'],seed['P102'],seed['P103']);stock1,stock2=p1['stock'],p2['stock'];price1,price2=float(p1['precio']),float(p2['precio']);tag=str(int(time.time()*1000));code='AUD-'+tag
new,newHeaders=expect('5 Crear producto',201,'POST','/api/productos',body={'codigo':code,'nombre':'Producto audit','categoria':'Prueba','unidadVenta':'unidad','precio':7.25,'activo':True});pid=new['id'];check('5 cabecera Location',201,201,'Location' in newHeaders)
check('5 Location',201,201,bool(_get:=None)) if False else None
j,_=expect('6 Validar nombre/precio',400,'POST','/api/productos',body={'codigo':'BAD-'+tag,'nombre':'','precio':-5,'activo':True});check('6 errors por campo',400,400,isinstance(j,dict) and {e['campo'] for e in j.get('errors',[])} >= {'nombre','precio'} and 'errors' in j)
expect('7 Código duplicado',409,'POST','/api/productos',body={'codigo':'P101','nombre':'Duplicado','precio':1,'activo':True})
j,_=expect('8 PUT válido (ignora stock)',200,'PUT',f'/api/productos/{pid}',body={'codigo':code,'nombre':'Producto audit editado','categoria':'Prueba','unidadVenta':'unidad','precio':8.5,'activo':True,'stock':999});check('8 stock ignorado',200,200,j['stock']==0 and j['nombre']=='Producto audit editado')
expect('8 PUT inexistente',404,'PUT','/api/productos/99999999',body={'codigo':'MISSING','nombre':'M','precio':1})
j,_=expect('9 Desactivar',200,'PATCH',f'/api/productos/{pid}/estado',body={'activo':False});check('9 off',200,200,j['activo'] is False)
j,_=expect('9 Reactivar',200,'PATCH',f'/api/productos/{pid}/estado',body={'activo':True});check('9 on',200,200,j['activo'] is True)
j,_=expect('10 Cajero solo lectura productos',200,'GET','/api/productos?page=0&size=100',user='cajero1',password='cajero1123');check('10 solo activos',200,200,all(x['activo'] for x in j['content']))
expect('10 Cajero POST producto',403,'POST','/api/productos',user='cajero1',password='cajero1123',body={'codigo':'D','nombre':'D','precio':1})
expect('10 Cajero PUT producto',403,'PUT',f'/api/productos/{pid}',user='cajero1',password='cajero1123',body={'codigo':code,'nombre':'X','precio':1})
expect('10 Cajero PATCH producto',403,'PATCH',f'/api/productos/{pid}/estado',user='cajero1',password='cajero1123',body={'activo':False})
expect('11 Aislamiento producto empresa 2',404,'GET',f"/api/productos/{p1['id']}",user='admin2')
# Insumos
j,_=expect('12 Lista insumos paginada',200,'GET','/api/insumos?page=0&size=100');check('12 indicador bajo mínimo',200,200,isinstance(j,dict) and all('bajoMinimo' in x for x in j['content']))
iCode='AUD-I-'+tag
ins,insHeaders=expect('Crear insumo para pruebas',201,'POST','/api/insumos',body={'codigo':iCode,'nombre':'Insumo audit','unidadMedida':'kg','stockActual':10,'stockMinimo':2,'activo':True});iid=ins['id'];check('Insumo cabecera Location',201,201,'Location' in insHeaders)
j,_=expect('GET insumo',200,'GET',f'/api/insumos/{iid}');check('GET insumo DTO',200,200,j['codigo']==iCode)
j,_=expect('PUT insumo',200,'PUT',f'/api/insumos/{iid}',body={'codigo':iCode,'nombre':'Insumo audit editado','unidadMedida':'kg','stockActual':10,'stockMinimo':2,'activo':True});check('PUT insumo DTO',200,200,j['nombre']=='Insumo audit editado')
j,mHeaders=expect('13 Entrada de insumo',201,'POST',f'/api/insumos/{iid}/movimientos',body={'tipo':'ENTRADA','cantidad':5,'motivo':'auditoría'});check('13 movimiento DTO',201,201,j['tipo']=='ENTRADA');check('13 movimiento cabecera Location',201,201,'Location' in mHeaders)
j,_=expect('13 historial de movimientos',200,'GET',f'/api/insumos/{iid}/movimientos?page=0&size=20');check('13 entrada en historial',200,200,any(x['tipo']=='ENTRADA' and float(x['cantidad'])==5 for x in j['content']))
j,_=expect('14 Salida excesiva',409,'POST',f'/api/insumos/{iid}/movimientos',body={'tipo':'SALIDA','cantidad':999,'motivo':'exceso'});check('14 error español específico',409,409,'Stock insuficiente' in j.get('message',''))
j,_=expect('14 Stock no cambió',200,'GET',f'/api/insumos/{iid}');check('14 stock preservado',200,200,float(j['stockActual'])==15)
j,_=expect('15 Cantidad cero',400,'POST',f'/api/insumos/{iid}/movimientos',body={'tipo':'ENTRADA','cantidad':0,'motivo':'inválido'});check('15 cero errors',400,400,'errors' in j)
expect('15 Cantidad negativa',400,'POST',f'/api/insumos/{iid}/movimientos',body={'tipo':'ENTRADA','cantidad':-1,'motivo':'inválido'})
expect('15 Enum movimiento inválido',400,'POST',f'/api/insumos/{iid}/movimientos',body={'tipo':'INVALIDO','cantidad':1,'motivo':'inválido'})
expect('16 Cajero lee insumos',200,'GET','/api/insumos?page=0&size=10',user='cajero1',password='cajero1123')
expect('16 Cajero crea insumo',403,'POST','/api/insumos',user='cajero1',password='cajero1123',body={'codigo':'NO','nombre':'No','unidadMedida':'kg','stockActual':1,'stockMinimo':0})
expect('16 Cajero edita insumo',403,'PUT',f'/api/insumos/{iid}',user='cajero1',password='cajero1123',body={'codigo':iCode,'nombre':'No','unidadMedida':'kg','stockActual':10,'stockMinimo':2})
expect('16 Cajero movimiento',403,'POST',f'/api/insumos/{iid}/movimientos',user='cajero1',password='cajero1123',body={'tipo':'ENTRADA','cantidad':1,'motivo':'denied'})
# Orders
ord={'nombreCliente':'Auditoría API','contacto':'300','modalidad':'LOCAL','items':[{'productoId':p1['id'],'cantidad':2},{'productoId':p2['id'],'cantidad':1}]}
o,oHeaders=expect('17 Cajero crea pedido con dos productos',201,'POST','/api/pedidos',user='cajero1',password='cajero1123',body=ord);oid=o['id'];check('17 pedido cabecera Location',201,201,'Location' in oHeaders);check('17 total calculado',201,201,float(o['total'])==price1*2+price2 and len(o['items'])==2)
fake,_=expect('18 Campos falsos ignorados',201,'POST','/api/pedidos',user='cajero1',password='cajero1123',body={'nombreCliente':'Fake','modalidad':'LOCAL','total':0,'items':[{'productoId':p1['id'],'cantidad':1,'precioUnitario':0,'subtotal':0}]});check('18 precio server',201,201,float(fake['total'])==price1 and float(fake['items'][0]['precioUnitario'])==price1)
rb,_=expect('19 Falla segundo ítem',409,'POST','/api/pedidos',user='cajero1',password='cajero1123',body={'nombreCliente':'Rollback','modalidad':'LOCAL','items':[{'productoId':p1['id'],'cantidad':1},{'productoId':p2['id'],'cantidad':99999}]})
now,_=expect('19 Stock del primer ítem tras rollback',200,'GET',f"/api/productos/{p1['id']}");check('19 rollback primer stock',200,200,now['stock']==stock1-3)
now2,_=expect('19 Stock del segundo ítem tras rollback',200,'GET',f"/api/productos/{p2['id']}");check('19 rollback segundo stock',200,200,now2['stock']==stock2-1)
# inactive product 409
call('PATCH',f'/api/productos/{pid}/estado',body={'activo':False})
j,_=expect('20 Producto inactivo',409,'POST','/api/pedidos',user='cajero1',password='cajero1123',body={'nombreCliente':'Inactivo','modalidad':'LOCAL','items':[{'productoId':pid,'cantidad':1}]});check('20 mensaje inactivo',409,409,'inactivo' in j.get('message','').lower())
expect('20 Producto inexistente',404,'POST','/api/pedidos',user='cajero1',password='cajero1123',body={'nombreCliente':'Missing','modalidad':'LOCAL','items':[{'productoId':99999999,'cantidad':1}]})
call('PATCH',f'/api/productos/{pid}/estado',body={'activo':True})
j,_=expect('21 Ítems vacíos',400,'POST','/api/pedidos',user='cajero1',password='cajero1123',body={'nombreCliente':'Empty','modalidad':'LOCAL','items':[]});check('21 validation errors',400,400,'errors' in j)
expect('21 Cantidad cero',400,'POST','/api/pedidos',user='cajero1',password='cajero1123',body={'nombreCliente':'Zero','modalidad':'LOCAL','items':[{'productoId':p1['id'],'cantidad':0}]})
expect('22 DELIVERY sin dirección',400,'POST','/api/pedidos',user='cajero1',password='cajero1123',body={'nombreCliente':'Delivery','modalidad':'DELIVERY','items':[{'productoId':p1['id'],'cantidad':1}]})
local,_=expect('22 LOCAL sin dirección',201,'POST','/api/pedidos',user='cajero1',password='cajero1123',body={'nombreCliente':'Local','modalidad':'LOCAL','items':[{'productoId':p1['id'],'cantidad':1}]});localid=local['id']
j,_=expect('23 Filtro PENDIENTE',200,'GET','/api/pedidos?estado=PENDIENTE&page=0&size=100');check('23 filtro combinado',200,200,all(x['estado']=='PENDIENTE' for x in j['content']))
j,_=expect('23 Detalle pedido',200,'GET',f'/api/pedidos/{oid}');check('23 detalle items',200,200,len(j['items'])==2)
for state in ('CONFIRMADO','EN_PREPARACION','LISTO','ENTREGADO'):
 j,_=expect('24 Transición '+state,200,'PATCH',f'/api/pedidos/{oid}/estado',body={'estado':state});check('24 estado correcto '+state,200,200,j.get('estado')==state)
expect('25 Transición inválida',409,'PATCH',f'/api/pedidos/{oid}/estado',body={'estado':'PENDIENTE'})
pre,_=expect('26 stock antes cancelación',200,'GET',f'/api/productos/{p1["id"]}');sc=pre['stock']
j,_=expect('26 Cancelar pendiente',200,'PATCH',f'/api/pedidos/{localid}/estado',body={'estado':'CANCELADO'});check('26 cancelado',200,200,j.get('estado')=='CANCELADO')
after,_=expect('26 stock después cancelación',200,'GET',f'/api/productos/{p1["id"]}');check('26 stock devuelto',200,200,after['stock']==sc+1)
beforeBadCancel,_=expect('26 stock antes rechazar cancelación',200,'GET',f"/api/productos/{p1['id']}");expect('26 Cancelar entregado',409,'PATCH',f'/api/pedidos/{oid}/estado',body={'estado':'CANCELADO'});afterBadCancel,_=expect('26 stock tras rechazar cancelación',200,'GET',f"/api/productos/{p1['id']}");check('26 entregado no repone stock',200,200,afterBadCancel['stock']==beforeBadCancel['stock'])
co,_=expect('27 Crear pedido cajero',201,'POST','/api/pedidos',user='cajero1',password='cajero1123',body={'nombreCliente':'Cajero cancel','modalidad':'LOCAL','items':[{'productoId':p3['id'],'cantidad':1}]});coid=co['id']
expect('27 Cajero confirma',200,'PATCH',f'/api/pedidos/{coid}/estado',user='cajero1',password='cajero1123',body={'estado':'CONFIRMADO'})
expect('27 Cajero cancelar confirmado',403,'PATCH',f'/api/pedidos/{coid}/estado',user='cajero1',password='cajero1123',body={'estado':'CANCELADO'})
expect('27 Limpieza pedido de prueba',200,'PATCH',f'/api/pedidos/{coid}/estado',body={'estado':'CANCELADO'})
expect('28 Pedido empresa 2 aislado',404,'GET',f'/api/pedidos/{oid}',user='admin2')
# Errors
expect('Error ID no numérico',400,'GET','/api/productos/nope')
expect('Error estado enum',400,'PATCH',f'/api/pedidos/{oid}/estado',body={'estado':'INVALIDO'})
expect('Error JSON mal formado',400,'POST','/api/productos',body=b'{"codigo":')
expect('Error media type',415,'POST','/api/productos',body={'codigo':'X','nombre':'X','precio':1},ctype='text/plain')
expect('Error método',405,'DELETE','/api/productos')
expect('401 credenciales invalidas',401,'GET','/api/auth/me',password='incorrecta')
# Panel still public/login reachable
s,_,_=call('GET','/login',user=None);check('Panel login intacto',200,s)
for row in rows:print(f'{row[0]} | {row[1]} | {row[2]} | {row[3]}')
print(f'TOTAL={len(rows)} FAIL={sum(1 for r in rows if r[3]!="OK")} PRODUCT_ID={pid}')
if any(r[3]!='OK' for r in rows):sys.exit(1)
