const enc=new TextEncoder();
export async function saveGeneratorPin(env,userId,pin,h){
 const value=String(pin||'');if(!/^\d{6}$/.test(value))h.fail('Choose a separate six-digit authenticator PIN.');
 const salt=h.b64(crypto.getRandomValues(new Uint8Array(16)));
 await h.run(env,'INSERT INTO authenticator_pins VALUES(?,?,?,0,0,?) ON CONFLICT(user_id) DO UPDATE SET pin_hash=excluded.pin_hash,salt=excluded.salt,failures=0,locked_until=0,updated_at=excluded.updated_at',userId,await h.derive(value,salt),salt,Date.now());
}

export async function generatorRoutes(request,env,b,h){
 const path=new URL(request.url).pathname;
 if(request.method!=='POST')return null;
 if(path==='/api/generator/setup'){
  const s=await h.session(env,request,true);await h.limit(env,'generator-setup:'+s.user_id,8);
  const u=await h.first(env,'SELECT * FROM users WHERE id=?',s.user_id);
  if(!h.equal(await h.derive(String(b.password||''),u.salt),u.password_hash))h.fail('Your current password was not accepted.',400);
  if(String(b.pin)===String(b.password))h.fail('Choose a PIN different from your password.');
  await saveGeneratorPin(env,u.id,b.pin,h);return h.json({ok:true});
 }
 if(path!=='/api/generator')return null;
 const f=await h.flow(env,b);
 if(!JSON.parse(f.completed).includes('PASSWORD')||JSON.parse(f.completed).includes('CODE'))h.fail('Enter your normal password first, then open the code generator.',403);
 const p=await h.first(env,'SELECT * FROM authenticator_pins WHERE user_id=?',f.user_id);
 if(!p)h.fail('Set up your authenticator PIN in Security & Access after a normal sign-in. If you cannot sign in, use your saved recovery key to set a PIN.',409);
 if(p.locked_until>Date.now())h.fail('The generator is temporarily locked after incorrect PINs. Wait ten minutes, or use account recovery.',429);
 const pin=String(b.pin||'');
 if(!/^\d{6}$/.test(pin)||!h.equal(await h.derive(pin,p.salt),p.pin_hash)){
  const count=(p.locked_until&&p.locked_until<=Date.now()?0:p.failures)+1;
  await h.run(env,'UPDATE authenticator_pins SET failures=?,locked_until=? WHERE user_id=?',count,count>=5?Date.now()+600000:0,f.user_id);
  h.fail(count>=5?'Too many incorrect PINs. The generator is locked for ten minutes.':'That authenticator PIN was not accepted. Use the PIN you chose, not your Android screen-lock PIN.',count>=5?429:400);
 }
 await h.run(env,'UPDATE authenticator_pins SET failures=0,locked_until=0 WHERE user_id=?',f.user_id);
 return h.json({code:await h.codeFor(env,f),flowId:f.id,expiresAt:f.expires_at});
}
