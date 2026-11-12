import {steps} from './scenario.mjs';
import fs from 'node:fs';
import assert from 'node:assert/strict';
const vars={run:String(Date.now()),serieRun:String(Date.now()).slice(-7),fecha:new Date().toISOString().slice(0,10)};
const auth={admin:'admin1:admin123',admin2:'admin2:admin123',cajero:'cajero1:cajero1123'};
const sub=s=>s.replace(/\{\{(\w+)\}\}/g,(_,k)=>vars[k]??'');
const report=[];
for(const step of steps){
 const headers={'Content-Type':'application/json'};if(step.auth!=='none')headers.Authorization='Basic '+Buffer.from(auth[step.auth]).toString('base64');
 const r=await fetch((process.env.TEST_BASE_URL||'http://localhost:18080')+sub(step.url),{method:step.method,headers,body:step.body===undefined?undefined:sub(JSON.stringify(step.body))});const text=await r.text();let data;try{data=JSON.parse(text);}catch{data=text;}
 try{assert.equal(r.status,step.status,JSON.stringify(data));if(step.save)vars[step.save]=data.id;if(step.check){const pm={response:{json:()=>data},expect:v=>({to:{eql:x=>assert.deepEqual(v,x)}})};new Function('pm',step.check)(pm);}report.push({prueba:step.name,estado:'OK',http:r.status});console.log('OK '+step.name);}catch(e){console.error('FAIL '+step.name+' '+e.message);report.push({prueba:step.name,estado:'ERROR',http:r.status,detalle:data});fs.writeFileSync(new URL('./api-evidencia.json',import.meta.url),JSON.stringify({vars,report},null,2));process.exit(1);}
}
fs.writeFileSync(new URL('./api-evidencia.json',import.meta.url),JSON.stringify({vars,report},null,2));console.log('TOTAL '+report.length+' verificaciones correctas');
