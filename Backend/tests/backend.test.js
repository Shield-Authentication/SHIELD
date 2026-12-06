import {test} from 'node:test';import assert from 'node:assert/strict';import {DatabaseSync} from 'node:sqlite';import {readFileSync} from 'node:fs';import sourceWorker,{b64,risk} from '../worker/index.js';
const worker=process.env.SHIELD_COMPILED?(await import('../dist/server/index.js')).default:sourceWorker;
class D1 {
 constructor(){this.db=new DatabaseSync(':memory:');for(const name of ['0000_shield.sql','0001_generator.sql'])this.db.exec(readFileSync(new URL('../drizzle/'+name,import.meta.url),'utf8').replaceAll('--> statement-breakpoint',''));}
 prepare(q){const db=this.db;return {bind(...v){return {
   async first(){return db.prepare(q).get(...v)||null;},
   async all(){return {results:db.prepare(q).all(...v)};},
   async run(){return {meta:db.prepare(q).run(...v)};}
 };}};}
 async batch(ss){this.db.exec('BEGIN');try{const v=await Promise.all(ss.map(s=>s.run()));this.db.exec('COMMIT');return v;}catch(e){this.db.exec('ROLLBACK');throw e;}}
}

class Bucket {
 constructor(){this.objects=new Map();}
 async put(key,data){this.objects.set(key,new Uint8Array(data).slice());}
 async get(key){const a=this.objects.get(key);return a?{arrayBuffer:async()=>a.slice().buffer,body:a.slice()}:null;}
 async delete(key){this.objects.delete(key);}
}

const env=()=>({email:'test-'+crypto.randomUUID()+'@example.com',...(process.env.SHIELD_LIVE?{BASE_URL:process.env.SHIELD_LIVE}:{DB:new D1(),BUCKET:new Bucket(),OTP_KEY:b64(crypto.getRandomValues(new Uint8Array(32))),STORAGE_KEY:b64(crypto.getRandomValues(new Uint8Array(32)))})});
async function device(){const keys=await crypto.subtle.generateKey({name:'ECDSA',namedCurve:'P-256'},true,['sign','verify']);return {publicKey:JSON.stringify(await crypto.subtle.exportKey('jwk',keys.publicKey)),key:keys.privateKey,label:'Test phone',context:{transport:'wifi',timezone:'Asia/Kolkata'},deviceVerificationAvailable:true};}
async function call(e,path,b,token){const request=new Request((e.BASE_URL||'https://shield.test')+'/api/'+path,{method:b?'POST':'GET',headers:{...(b?{'Content-Type':'application/json'}:{}),...(token?{Authorization:'Bearer '+token}:{})},body:b?JSON.stringify(b):undefined});const r=e.BASE_URL?await fetch(request):await worker.fetch(request,e);return {status:r.status,...await r.json()};}
async function register(e,d){const r=await call(e,'register',{...d,email:e.email,password:'Strong-pass-123!'});assert.equal(r.status,201,JSON.stringify(r));return r.session;}
async function sign(d,nonce){return b64(await crypto.subtle.sign({name:'ECDSA',hash:'SHA-256'},d.key,new TextEncoder().encode(nonce)));}
test('automatic risk: weak network change alone does not force HIGH',()=>{const d={trusted:1,context:JSON.stringify({network:'1',transport:'wifi',timezone:'T'})};assert.equal(risk(d,{network:'2',transport:'wifi',timezone:'T'},0).band,'LOW');assert.equal(risk(null,{},0).band,'MEDIUM');assert.equal(risk(d,{},3).band,'HIGH');assert.equal(risk({...d,flagged:1},{},0).band,'HIGH');});
test('registered returning device needs signed challenge; replay rejected',async()=>{const e=env(),d=await device();await register(e,d);const f=(await call(e,'start',{...d,email:e.email})).flow;assert.equal(f.band,'LOW');const r=await call(e,'verify',{flowId:f.flowId,step:'BIOMETRIC',value:await sign(d,f.nonce)});assert.equal(r.session.scope,'FULL');assert.equal((await call(e,'verify',{flowId:f.flowId,step:'BIOMETRIC',value:await sign(d,f.nonce)})).status,401);});
test('new device password + code from trusted session; remote revocation effective',async()=>{const e=env(),a=await device(),b=await device();const owner=await register(e,a);let f=(await call(e,'start',{...b,email:e.email})).flow;assert.equal(f.band,'MEDIUM');assert.equal((await call(e,'pending',undefined,owner.token)).requests.length,0);const pw=await call(e,'verify',{flowId:f.flowId,step:'PASSWORD',value:'Strong-pass-123!'});assert.equal(pw.flow.nextStep,'CODE');const pending=await call(e,'pending',undefined,owner.token);const code=pending.requests[0].code;const r=await call(e,'verify',{flowId:f.flowId,step:'CODE',value:code});assert.equal(r.session.scope,'FULL');await call(e,'action',{action:'signout',sessionId:r.session.sessionId},owner.token);assert.equal((await call(e,'session',undefined,r.session.token)).status,401);});
test('secondary credential produces restricted session; sensitive content and controls denied',async()=>{const e=env(),d=await device(),owner=await register(e,d);assert.equal((await call(e,'duress',{password:'Strong-pass-123!',credential:'Quiet-pass-456!'},owner.token)).status,200);const secret=await call(e,'items',{title:'Sensitive file',kind:'DOCUMENT',body:'private',sensitive:true},owner.token);await call(e,'items',{title:'Public note',kind:'NOTE',body:'ordinary',sensitive:false},owner.token);const f=(await call(e,'start',{...d,email:e.email})).flow;const s=(await call(e,'verify',{flowId:f.flowId,step:'PASSWORD',value:'Quiet-pass-456!'})).session;assert.equal(s.scope,'RESTRICTED');assert.equal((await call(e,'items',undefined,s.token)).items.length,1);assert.equal((await call(e,'item?id='+secret.id,undefined,s.token)).status,404);assert.equal((await call(e,'security',undefined,s.token)).status,403);assert.equal((await call(e,'items',{title:'x',body:'x',kind:'NOTE'},s.token)).status,403);});
test('failed attempts automatically escalate; high cannot skip CODE or signed verification',async()=>{const e=env(),a=await device(),b=await device(),owner=await register(e,a);let f;for(let i=0;i<3;i++){f=(await call(e,'start',{...b,email:e.email})).flow;assert.equal((await call(e,'verify',{flowId:f.flowId,step:'PASSWORD',value:'wrong-password'})).status,401);}f=(await call(e,'start',{...b,email:e.email})).flow;assert.equal(f.band,'HIGH');assert.equal((await call(e,'verify',{flowId:f.flowId,step:'BIOMETRIC',value:await sign(b,f.nonce)})).status,400);await call(e,'verify',{flowId:f.flowId,step:'PASSWORD',value:'Strong-pass-123!'});const code=(await call(e,'pending',undefined,owner.token)).requests.find(r=>r.flowId===f.flowId).code;const c=await call(e,'verify',{flowId:f.flowId,step:'CODE',value:code});assert.equal(c.flow.nextStep,'BIOMETRIC');assert.equal(c.session,undefined);const r=await call(e,'verify',{flowId:f.flowId,step:'BIOMETRIC',value:await sign(b,f.nonce)});assert.equal(r.session.scope,'FULL');});

test('untrusted caller cannot read codes, security or another user content',async()=>{const e=env(),d=await device(),owner=await register(e,d);assert.equal((await call(e,'pending')).status,401);const f=(await call(e,'start',{...await device(),email:e.email})).flow;assert.equal((await call(e,'verify',{flowId:f.flowId,step:'CODE',value:'123456'})).status,400);assert.equal((await call(e,'security')).status,401);});
test('uploaded content round-trips and deletion is enforced',async()=>{const e=env(),owner=await register(e,await device());const body=b64(new Uint8Array(70000).fill(65));const x=await call(e,'items',{title:'Test file',kind:'FILE',mime:'application/octet-stream',body,sensitive:true},owner.token);assert.equal(x.status,201);assert.equal((await call(e,'item?id='+x.id,undefined,owner.token)).item.body,body);await call(e,'item/delete',{id:x.id},owner.token);assert.equal((await call(e,'item?id='+x.id,undefined,owner.token)).status,404);});
test('recovery key rotates and old sessions are revoked',async()=>{const e=env(),d=await device();const r=await call(e,'register',{...d,email:e.email,password:'Strong-pass-123!'});assert.equal(r.status,201);const recovered=await call(e,'recover',{...d,email:e.email,recoveryKey:r.recoveryKey,password:'New-strong-pass-456!'});assert.equal(recovered.status,200);assert.notEqual(recovered.recoveryKey,r.recoveryKey);assert.equal((await call(e,'session',undefined,r.session.token)).status,401);assert.equal((await call(e,'recover',{...d,email:e.email,recoveryKey:r.recoveryKey,password:'New-strong-pass-789!'})).status,400);});
test('session context escalation revokes full access before re-verification',async()=>{const e=env(),d=await device(),owner=await register(e,d);const r=await call(e,'reassess',{context:{transport:'cellular',timezone:'Pacific/Auckland',vpn:true}},owner.token);assert.equal(r.verifyAgain,true);assert.equal((await call(e,'items',undefined,owner.token)).status,401);});

test('password alternative requests a stronger real flow without a biometric bypass',async()=>{const e=env(),d=await device();await register(e,d);const f=(await call(e,'start',{...d,email:e.email,passwordAlternative:true})).flow;assert.equal(f.band,'MEDIUM');assert.deepEqual(f.steps,['PASSWORD','CODE']);});

test('failed attempts on a new device preserve the trusted code-delivery session',async()=>{
 const e=env(),trusted=await device(),newDevice=await device(),owner=await register(e,trusted);
 for(let i=0;i<3;i++){
  const f=(await call(e,'start',{...newDevice,email:e.email})).flow;
  assert.equal((await call(e,'verify',{flowId:f.flowId,step:'PASSWORD',value:'incorrect'})).status,401);
 }
 const reassessment=await call(e,'reassess',{context:trusted.context},owner.token);
 assert.equal(reassessment.verifyAgain,false);
 assert.equal((await call(e,'session',undefined,owner.token)).status,200);
 const f=(await call(e,'start',{...newDevice,email:e.email})).flow;
 assert.equal(f.band,'HIGH');
 await call(e,'verify',{flowId:f.flowId,step:'PASSWORD',value:'Strong-pass-123!'});
 const requests=(await call(e,'pending',undefined,owner.token)).requests;
 assert.ok(requests.some(r=>r.flowId===f.flowId&&/^\d{6}$/.test(r.code)));
});

test('separate accounts cannot read files or revoke each other’s sessions',async()=>{
 const a=env(),b=env(),ownerA=await register(a,await device()),ownerB=await register(b,await device());
 // Local calls must share the same database, as independent users do in production.
 if(!a.BASE_URL){b.DB=a.DB;b.email='other-'+crypto.randomUUID()+'@example.com';}
 const actualB=b.BASE_URL?ownerB:await register(b,await device());
 const item=await call(a,'items',{title:'Private A',kind:'NOTE',body:'Only account A',sensitive:false},ownerA.token);
 assert.equal((await call(b,'item?id='+item.id,undefined,actualB.token)).status,404);
 await call(b,'item/delete',{id:item.id},actualB.token);
 assert.equal((await call(a,'item?id='+item.id,undefined,ownerA.token)).item.body,'Only account A');
 await call(b,'action',{action:'signout',sessionId:ownerA.sessionId},actualB.token);
 assert.equal((await call(a,'session',undefined,ownerA.token)).status,200);
 assert.equal((await call(b,'action',{action:'report',sessionId:ownerA.sessionId},actualB.token)).status,404);
});

test('removing device trust preserves its active vault session but stops code delivery',async()=>{
 const e=env(),d=await device(),owner=await register(e,d);
 const security=await call(e,'security',undefined,owner.token);
 await call(e,'action',{action:'removeTrust',deviceId:security.devices[0].id},owner.token);
 assert.equal((await call(e,'items',undefined,owner.token)).status,200);
 assert.equal((await call(e,'reassess',{context:d.context},owner.token)).verifyAgain,false);
 const f=(await call(e,'start',{...await device(),email:e.email})).flow;
 await call(e,'verify',{flowId:f.flowId,step:'PASSWORD',value:'Strong-pass-123!'});
 const pending=await call(e,'pending',undefined,owner.token);
 assert.equal(pending.status,200);assert.deepEqual(pending.requests,[]);
});

async function raw(e,path,token,body,headers={}){
 const request=new Request((e.BASE_URL||'https://shield.test')+'/api/'+path,{method:body?'POST':'GET',headers:{Authorization:'Bearer '+token,...headers},body});
 return e.BASE_URL?fetch(request):worker.fetch(request,e);
}

test('chosen UI receives eight stored examples and restricted vault omits private ones',async()=>{
 const e=env(),d=await device();const r=await call(e,'register',{...d,email:e.email,password:'Strong-pass-123!',seedExamples:true});
 assert.equal(r.status,201);const owner=r.session;
 const vault=await call(e,'vault',undefined,owner.token);assert.equal(vault.documents.length,8);
 await call(e,'duress',{password:'Strong-pass-123!',credential:'Quiet-pass-456!'},owner.token);
 const f=(await call(e,'start',{...d,email:e.email})).flow;
 const restricted=(await call(e,'verify',{flowId:f.flowId,step:'PASSWORD',value:'Quiet-pass-456!'})).session;
 const limited=await call(e,'vault',undefined,restricted.token);assert.equal(limited.documents.length,2);assert.ok(limited.documents.every(x=>x.sensitive===0));
});

test('PDF vault streams encrypted storage, enforces size/scope and deletes backing object',async()=>{
 const e=env(),d=await device(),owner=await register(e,d);
 // The local run checks the full 20 MB boundary; live uses a PDF exceeding the old 1 MB limit.
 const data=new Uint8Array(e.BASE_URL?1500000:20*1024*1024).fill(65);data.set(new TextEncoder().encode('%PDF-1.7\n'));
 const response=await raw(e,'files',owner.token,data,{'Content-Type':'application/pdf','X-SHIELD-Title':encodeURIComponent('Example ID PDF'),'X-SHIELD-Sensitive':'1','X-SHIELD-Pages':'2'});
 const result=await response.json();assert.equal(response.status,201,JSON.stringify(result));
 const vault=await call(e,'vault',undefined,owner.token);assert.equal(vault.files[0].size,data.length);assert.equal(vault.files[0].pages,2);
 const item=await call(e,'item?id='+result.id,undefined,owner.token);assert.equal(item.item.body,undefined);assert.equal(item.item.size,data.length);
 const downloaded=await raw(e,'file?id='+result.id,owner.token);assert.equal(downloaded.status,200);assert.deepEqual(new Uint8Array(await downloaded.arrayBuffer()),data);
 await call(e,'duress',{password:'Strong-pass-123!',credential:'Quiet-pass-456!'},owner.token);
 const f=(await call(e,'start',{...d,email:e.email})).flow;
 const restricted=(await call(e,'verify',{flowId:f.flowId,step:'PASSWORD',value:'Quiet-pass-456!'})).session;
 assert.equal((await call(e,'vault',undefined,restricted.token)).files.length,0);
 assert.equal((await raw(e,'file?id='+result.id,restricted.token)).status,404);
 assert.equal((await raw(e,'files',restricted.token,data,{'X-SHIELD-Title':'blocked'})).status,403);
 const other=env();if(!e.BASE_URL)other.DB=e.DB;
 const stranger=await register(other,await device());assert.equal((await raw(e,'file?id='+result.id,stranger.token)).status,404);
 await call(e,'item/delete',{id:result.id},owner.token);
 assert.equal((await raw(e,'file?id='+result.id,owner.token)).status,404);
 if(!e.BASE_URL){assert.equal(e.BUCKET.objects.size,0);const tooLarge=new Uint8Array(20*1024*1024+1);assert.equal((await raw(e,'files',owner.token,tooLarge,{'X-SHIELD-Title':'TooLarge'})).status,413);}
});

test('selected UI trust-again, device report, revoke-others and credential removal are real',async()=>{
 const e=env(),a=await device(),b=await device(),owner=await register(e,a);
 const f=(await call(e,'start',{...b,email:e.email})).flow;
 await call(e,'verify',{flowId:f.flowId,step:'PASSWORD',value:'Strong-pass-123!'});
 const code=(await call(e,'pending',undefined,owner.token)).requests.find(x=>x.flowId===f.flowId).code;
 const second=(await call(e,'verify',{flowId:f.flowId,step:'CODE',value:code})).session;
 const security=await call(e,'security',undefined,owner.token),target=security.sessions.find(x=>x.id===second.sessionId).device_id;
 await call(e,'action',{action:'reportDevice',deviceId:target},owner.token);
 assert.equal((await call(e,'session',undefined,second.token)).status,401);
 assert.equal((await call(e,'security',undefined,owner.token)).devices.find(x=>x.id===target).flagged,1);
 await call(e,'action',{action:'trust',deviceId:target},owner.token);
 const trusted=(await call(e,'security',undefined,owner.token)).devices.find(x=>x.id===target);assert.equal(trusted.flagged,0);assert.equal(trusted.trusted,1);
 const f2=(await call(e,'start',{...b,email:e.email})).flow;
 const second2=(await call(e,'verify',{flowId:f2.flowId,step:'BIOMETRIC',value:await sign(b,f2.nonce)})).session;
 await call(e,'action',{action:'signoutOthers'},owner.token);assert.equal((await call(e,'session',undefined,second2.token)).status,401);assert.equal((await call(e,'session',undefined,owner.token)).status,200);
 await call(e,'duress',{password:'Strong-pass-123!',credential:'Quiet-pass-456!'},owner.token);
 assert.equal((await call(e,'duress/remove',{password:'wrong'},owner.token)).status,400);
 assert.equal((await call(e,'duress/remove',{password:'Strong-pass-123!'},owner.token)).status,200);
 assert.equal((await call(e,'security',undefined,owner.token)).configured,false);
});


test('new phone uses PIN-protected generator after phone A signs out; code is single-use',async()=>{
 const e=env(),a=await device(),b=await device();
 const r=await call(e,'register',{...a,email:e.email,password:'Strong-pass-123!',authenticatorPin:'618492'});assert.equal(r.status,201);
 await call(e,'logout',{},r.session.token);
 const f=(await call(e,'start',{...b,email:e.email})).flow;assert.equal(f.band,'MEDIUM');
 assert.equal((await call(e,'generator',{flowId:f.flowId,pin:'618492'})).status,403);
 await call(e,'verify',{flowId:f.flowId,step:'PASSWORD',value:'Strong-pass-123!'});
 assert.equal((await call(e,'generator',{flowId:f.flowId,pin:'111111'})).status,400);
 const generated=await call(e,'generator',{flowId:f.flowId,pin:'618492'});assert.equal(generated.status,200);assert.match(generated.code,/^\d{6}$/);
 const signed=await call(e,'verify',{flowId:f.flowId,step:'CODE',value:generated.code});assert.equal(signed.session.scope,'FULL');
 assert.equal((await call(e,'generator',{flowId:f.flowId,pin:'618492'})).status,401);
 assert.equal((await call(e,'verify',{flowId:f.flowId,step:'CODE',value:generated.code})).status,401);
});

test('high-risk generator flow still requires final device signature',async()=>{
 const e=env(),a=await device(),b=await device();await call(e,'register',{...a,email:e.email,password:'Strong-pass-123!',authenticatorPin:'618492'});
 for(let i=0;i<3;i++){const f=(await call(e,'start',{...b,email:e.email})).flow;await call(e,'verify',{flowId:f.flowId,step:'PASSWORD',value:'wrong'});}
 const f=(await call(e,'start',{...b,email:e.email})).flow;assert.equal(f.band,'HIGH');
 await call(e,'verify',{flowId:f.flowId,step:'PASSWORD',value:'Strong-pass-123!'});
 const generated=await call(e,'generator',{flowId:f.flowId,pin:'618492'});
 const c=await call(e,'verify',{flowId:f.flowId,step:'CODE',value:generated.code});assert.equal(c.flow.nextStep,'BIOMETRIC');assert.equal(c.session,undefined);
 assert.equal((await call(e,'verify',{flowId:f.flowId,step:'BIOMETRIC',value:'true'})).status,401);
 const result=await call(e,'verify',{flowId:f.flowId,step:'BIOMETRIC',value:await sign(b,f.nonce)});assert.equal(result.session.scope,'FULL');
});

test('generator PIN locks after five wrong attempts and cannot be set with the wrong password',async()=>{
 const e=env(),a=await device(),b=await device(),owner=await register(e,a);
 assert.equal((await call(e,'generator/setup',{password:'wrong',pin:'618492'},owner.token)).status,400);
 assert.equal((await call(e,'generator/setup',{password:'Strong-pass-123!',pin:'618492'},owner.token)).status,200);
 const f=(await call(e,'start',{...b,email:e.email})).flow;await call(e,'verify',{flowId:f.flowId,step:'PASSWORD',value:'Strong-pass-123!'});
 for(let i=0;i<5;i++)assert.equal((await call(e,'generator',{flowId:f.flowId,pin:'000000'})).status,i===4?429:400);
 assert.equal((await call(e,'generator',{flowId:f.flowId,pin:'618492'})).status,429);
});

test('registration and recovery set generator PINs; invalid PIN never partially registers',async()=>{
 const e=env(),a=await device(),b=await device();
 assert.equal((await call(e,'register',{...a,email:e.email,password:'Strong-pass-123!',authenticatorPin:'123'})).status,400);
 const r=await call(e,'register',{...a,email:e.email,password:'Strong-pass-123!',authenticatorPin:'618492'});assert.equal(r.status,201);
 const reset=await call(e,'recover',{...b,email:e.email,recoveryKey:r.recoveryKey,password:'New-strong-pass-123!',authenticatorPin:'947263'});assert.equal(reset.status,200);
 const f=(await call(e,'start',{...await device(),email:e.email})).flow;await call(e,'verify',{flowId:f.flowId,step:'PASSWORD',value:'New-strong-pass-123!'});
 assert.equal((await call(e,'generator',{flowId:f.flowId,pin:'618492'})).status,400);
 assert.equal((await call(e,'generator',{flowId:f.flowId,pin:'947263'})).status,200);
});

test('phone B account lookup normalizes pasted email and unknown account gives actionable help',async()=>{
 const e=env(),a=await device();
 const r=await call(e,'register',{...a,email:'  '+e.email.toUpperCase()+'\u200b  ',password:'Strong-pass-123!',authenticatorPin:'618492'});assert.equal(r.status,201);
 const f=await call(e,'start',{...await device(),email:e.email});assert.equal(f.status,200);assert.equal(f.flow.band,'MEDIUM');
 const missing=await call(e,'start',{...await device(),email:'not-there-'+crypto.randomUUID()+'@example.com'});assert.equal(missing.status,404);assert.match(missing.error,/No online account/);
});
