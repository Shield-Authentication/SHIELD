// Server adapters for the selected document-vault UI. No third-party auth services.
const enc=new TextEncoder();
const un64=s=>Uint8Array.from(atob(s),c=>c.charCodeAt(0));
const MAX_PDF=20*1024*1024;
async function bounded(request,max){
 if(Number(request.headers.get('Content-Length')||0)>max)throw Object.assign(new Error('The file is larger than 20 MB.'),{status:413});
 const reader=request.body?.getReader();if(!reader)return new Uint8Array();
 let size=0;const chunks=[];
 try{while(true){const {done,value}=await reader.read();if(done)break;size+=value.length;if(size>max){await reader.cancel();throw Object.assign(new Error('The request exceeds the allowed size.'),{status:413});}chunks.push(value);}}
 finally{reader.releaseLock();}
 const out=new Uint8Array(size);let pos=0;for(const chunk of chunks){out.set(chunk,pos);pos+=chunk.length;}return out;
}
async function smallJson(request){try{return JSON.parse(new TextDecoder().decode(await bounded(request,16384)));}catch(e){if(e.status)throw e;throw Object.assign(new Error('Invalid request.'),{status:400});}}
async function encryptBytes(env,data){
 const key=await crypto.subtle.importKey('raw',un64(env.STORAGE_KEY),'AES-GCM',false,['encrypt']);
 const iv=crypto.getRandomValues(new Uint8Array(12));const ciphertext=new Uint8Array(await crypto.subtle.encrypt({name:'AES-GCM',iv},key,data));
 const out=new Uint8Array(12+ciphertext.length);out.set(iv);out.set(ciphertext,12);return out;
}
async function decryptBytes(env,blob){
 const data=new Uint8Array(blob);const key=await crypto.subtle.importKey('raw',un64(env.STORAGE_KEY),'AES-GCM',false,['decrypt']);
 return crypto.subtle.decrypt({name:'AES-GCM',iv:data.subarray(0,12)},key,data.subarray(12));
}
function metadata(body){try{const m=JSON.parse(body);if(m&&typeof m.objectKey==='string')return m;}catch{}return null;}

export async function connectedRoutes(request,env,h){
 const {session,first,rows,run,sql,seal,open,event,id,json,fail,derive,equal,limit}=h;
 const url=new URL(request.url),path=url.pathname,method=request.method;
 if(path==='/api/files'&&method==='POST'){
  const s=await session(env,request,true);await limit(env,'file-upload:'+s.user_id,15);
  if(!env.BUCKET)fail('File storage is unavailable.',503);
  if((await first(env,'SELECT COUNT(*) AS n FROM items WHERE user_id=?',s.user_id)).n>=100)fail('Account limit is 100 items.');
  let title;try{title=decodeURIComponent((request.headers.get('X-SHIELD-Title')||'').replaceAll('+',' ')).trim();}catch{fail('Invalid document title.');}
  if(!title||title.length>120)fail('Use a document name of at most 120 characters.');
  const data=await bounded(request,MAX_PDF);if(!data.length)fail('Choose a nonempty PDF.');
  if(new TextDecoder().decode(data.subarray(0,5))!=='%PDF-')fail('Choose a PDF file.');
  const item=id(),objectKey='documents/'+s.user_id+'/'+item;
  const pages=Math.max(0,Math.min(1000,Number(request.headers.get('X-SHIELD-Pages'))||0));
  const sensitive=request.headers.get('X-SHIELD-Sensitive')==='1'?1:0;
  const meta=await seal(env,JSON.stringify({objectKey,size:data.length,pages}));
  await env.BUCKET.put(objectKey,await encryptBytes(env,data),{httpMetadata:{contentType:'application/octet-stream'}});
  try{await run(env,'INSERT INTO items VALUES(?,?,?,?,?,?,?,?)',item,s.user_id,title,'FILE','application/pdf',sensitive,meta,Date.now());}
  catch(e){await env.BUCKET.delete(objectKey);throw e;}
  return json({id:item,size:data.length,pages},201);
 }
 if(path==='/api/vault'&&method==='GET'){
  const s=await session(env,request);const items=await rows(env,'SELECT * FROM items WHERE user_id=? AND (?=\'FULL\' OR sensitive=0) ORDER BY created_at DESC',s.user_id,s.scope);
  const documents=[],notes=[],files=[];
  for(const item of items){
   const body=await open(env,item.body),base={id:item.id,title:item.title,mime:item.mime,sensitive:item.sensitive,created_at:item.created_at};
   if(item.kind==='FILE'){const m=metadata(body);files.push({...base,size:m?.size||Math.floor(body.length*3/4),pages:m?.pages||0});}
   else (item.kind==='NOTE'?notes:documents).push({...base,body});
  }
  return json({documents,notes,files});
 }
 if(path==='/api/file'&&method==='GET'){
  const s=await session(env,request);const x=await first(env,'SELECT * FROM items WHERE id=? AND user_id=? AND kind=\'FILE\' AND (?=\'FULL\' OR sensitive=0)',url.searchParams.get('id'),s.user_id,s.scope);
  if(!x)fail('Document not found.',404);
  const body=await open(env,x.body),m=metadata(body);let data;
  if(m){const object=await env.BUCKET.get(m.objectKey);if(!object)fail('Stored document not found.',404);data=await decryptBytes(env,await object.arrayBuffer());}
  else data=un64(body);
  return new Response(data,{headers:{'Content-Type':x.mime,'Cache-Control':'no-store','X-Content-Type-Options':'nosniff','Content-Disposition':'attachment; filename="document.pdf"'}});
 }
 if(path==='/api/item/delete'&&method==='POST'){
  const s=await session(env,request,true),b=await smallJson(request);
  const x=await first(env,'SELECT * FROM items WHERE id=? AND user_id=?',b.id,s.user_id);
  if(x?.kind==='FILE'){const m=metadata(await open(env,x.body));if(m)await env.BUCKET.delete(m.objectKey);}
  await run(env,'DELETE FROM items WHERE id=? AND user_id=?',b.id,s.user_id);return json({ok:true});
 }
 if(path==='/api/duress/remove'&&method==='POST'){
  const s=await session(env,request,true),b=await smallJson(request);await limit(env,'duress:'+s.user_id,8);
  const u=await first(env,'SELECT * FROM users WHERE id=?',s.user_id);
  if(!equal(await derive(String(b.password||''),u.salt),u.password_hash))fail('Your current password was not accepted.',400);
  await run(env,'UPDATE users SET duress_hash=NULL,duress_salt=NULL WHERE id=?',s.user_id);
  await event(env,s.user_id,s.device_id,'DURESS_REMOVED');return json({ok:true});
 }
 if(path==='/api/action'&&method==='POST'){
  const b=await smallJson(request.clone());
  if(!['trust','signoutDevice','reportDevice','signoutOthers'].includes(b.action))return null;
  const s=await session(env,request,true);
  if(b.action==='signoutOthers'){
   await run(env,'UPDATE sessions SET revoked=1 WHERE user_id=? AND id<>?',s.user_id,s.id);
   await event(env,s.user_id,s.device_id,'OTHER_SESSIONS_REVOKED');
  }else{
   const d=await first(env,'SELECT * FROM devices WHERE id=? AND user_id=?',b.deviceId,s.user_id);if(!d)fail('Device not found.',404);
   if(b.action==='trust'){
    // A target must already have completed full authentication. Merely knowing
    // a device id is never enough to enroll a new key.
    await run(env,'UPDATE devices SET trusted=1,flagged=0 WHERE id=? AND user_id=?',d.id,s.user_id);
    await event(env,s.user_id,d.id,'TRUST_GRANTED');
   }else{
    await run(env,'UPDATE sessions SET revoked=1 WHERE user_id=? AND device_id=?',s.user_id,d.id);
    if(b.action==='reportDevice')await run(env,'UPDATE devices SET trusted=0,flagged=1 WHERE user_id=? AND id=?',s.user_id,d.id);
    await event(env,s.user_id,d.id,b.action==='reportDevice'?'DEVICE_REPORTED':'SESSION_REVOKED');
   }
  }
  return json({ok:true});
 }
 return null;
}

export async function seedExamples(env,u,h){
 const examples=[
  ['Insurance policy','Example policy. Renewal due in March.',1],
  ['Bank statement','Example statement. Fictional balance: 1,84,220.',1],
  ['Medical record','Example medical record. Fictional patient data.',1],
  ['Tax filing','Example FY 2025-26 acknowledgement.',1],
  ['Property deed','Example property deed. Fictional address.',1],
  ['Passport scan','Example passport details. Add your own study PDF if needed.',1],
  ['Reading list','Papers to read this week.',0],
  ['Meeting notes','Project sync, Tuesday 11:00.',0]
 ];
 const statements=[];
 for(const [title,body,sensitive]of examples)statements.push(h.sql(env,'INSERT INTO items VALUES(?,?,?,?,?,?,?,?)',h.id(),u,title,'DOCUMENT','text/plain',sensitive,await h.seal(env,body),Date.now()));
 await env.DB.batch(statements);
}
