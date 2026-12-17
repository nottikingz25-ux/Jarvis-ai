(function(){
if(window.__jc)return;window.__jc=1;
const origAsk=ask;
const str=d=>({type:'string',description:d});
const num=d=>({type:'number',description:d});
const P=(props,req)=>{const o={type:'object',properties:props};if(req&&req.length)o.required=req;return o};
const DECL=[
 {name:'call_contact',description:'Call a saved contact or a phone number.',parameters:P({who:str('Contact name or phone digits')},['who'])},
 {name:'send_text',description:'Send a text message to a saved contact or a phone number.',parameters:P({to:str('Contact name or phone digits'),message:str('Message text')},['to'])},
 {name:'open_app',description:'Open an app installed on the phone.',parameters:P({name:str('App name as shown under its icon')},['name'])},
 {name:'set_alarm',description:'Set a clock alarm for a time of day.',parameters:P({hour:num('Hour 0 to 23'),minute:num('Minute 0 to 59'),label:str('Optional label')},['hour'])},
 {name:'set_timer',description:'Start a countdown timer or reminder.',parameters:P({seconds:num('Duration in seconds'),label:str('What to remind the user about')},['seconds'])},
 {name:'get_weather',description:'Get the current weather. Leave place empty for the current location.',parameters:P({place:str('City name')})},
 {name:'navigate',description:'Get directions to a place.',parameters:P({destination:str('Place or address')},['destination'])},
 {name:'search_youtube',description:'Search YouTube.',parameters:P({query:str('Search words')},['query'])},
 {name:'log_income',description:'Record a sale or income in the business ledger.',parameters:P({amount:num('Amount'),note:str('What it was for')},['amount'])},
 {name:'log_expense',description:'Record an expense in the business ledger.',parameters:P({amount:num('Amount'),note:str('What it was for')},['amount'])},
 {name:'business_summary',description:'Summarise income, expenses, profit and open tasks.',parameters:P({period:str('today, week or month')})},
 {name:'add_task',description:'Add an item to the task list.',parameters:P({text:str('Task')},['text'])},
 {name:'list_tasks',description:'Read out the open tasks.'},
 {name:'complete_task',description:'Mark a task as done.',parameters:P({text:str('Part of the task text')},['text'])},
 {name:'save_note',description:'Save a note or content idea.',parameters:P({text:str('Note text')},['text'])},
 {name:'remember_fact',description:'Remember a fact about the user for later.',parameters:P({text:str('The fact')},['text'])},
 {name:'save_contact',description:'Save a phone number under a name.',parameters:P({name:str('Name'),number:str('Digits only')},['name','number'])},
 {name:'log_trade',description:'Add an entry to the trade journal.',parameters:P({text:str('Trade details')},['text'])},
 {name:'research',description:'Research a market, competitors or business topic on the web and show a report.',parameters:P({topic:str('Topic to research')},['topic'])}
];
const viaLocal=async c=>{let r=null;try{r=await local(c)}catch(e){}return r||'FAILED: that action could not run.'};
/* saved Jarvis contacts first, then the phone's own contacts */
function lookup(who){
  const n=findNum(who);if(n)return {name:who,number:n};
  if(window.JP){
    const r=JP.find(who);
    if(r==='perm')return {err:'FAILED: contacts permission is off. Ask the user to allow Contacts for Jarvis.'};
    const l=JSON.parse(r);
    if(l.length===1&&!l[0].guess)return l[0];
    if(l.length)return {err:'NOT_FOUND: ask which one they mean: '+l.slice(0,4).map(c=>c.name).join(', ')};
  }
  return {err:'NOT_FOUND: no contact matches '+who+'.'};
}
const T={
 call_contact:a=>{const c=lookup(a.who||'');if(c.err)return c.err;showAct('Call '+c.name,'tel:'+c.number);return 'A Call button is on screen. The call has NOT started until the user taps it.'},
 send_text:a=>{const c=lookup(a.to||'');if(c.err)return c.err;showAct('Text '+c.name,'sms:'+c.number+(a.message?'?body='+encodeURIComponent(a.message):''));return 'A Text button is on screen. The message has NOT been sent until the user taps it and sends it.'},
 open_app:a=>{const nm=a.name||'';
  if(!window.JN){const u=APPS[nm.toLowerCase()];if(u){showAct('Open '+nm,u);return 'An Open button is on screen for the website of '+nm+'.'}return 'FAILED: apps can only be opened inside the installed Jarvis Android app, not in the browser.'}
  if(typeof JN.openApp!=='function')return 'FAILED: this installed app is an old version. The user must install the newest Jarvis.apk.';
  const r=JN.openApp(nm);return r?'Opened '+r+'.':'FAILED: no installed app matches '+nm+'. Ask the user for the name shown under the app icon.'},
 set_alarm:a=>{const h=Math.round(a.hour),m=Math.round(a.minute||0);if(!(h>=0&&h<24&&m>=0&&m<60))return 'FAILED: invalid time.';
  showAct('Set alarm '+(h%12||12)+':'+(m<10?'0':'')+m+(h<12?' AM':' PM'),'intent:#Intent;action=android.intent.action.SET_ALARM;i.android.intent.extra.alarm.HOUR='+h+';i.android.intent.extra.alarm.MINUTES='+m+';S.android.intent.extra.alarm.MESSAGE='+encodeURIComponent(a.label||'Jarvis')+';end');
  return 'An alarm button is on screen. The alarm is NOT set until the user taps it and confirms in the clock app.'},
 set_timer:a=>{const s=Math.round(a.seconds);if(!(s>0&&s<=86400))return 'FAILED: a timer must be between 1 second and 24 hours.';addTimer(s*1000,a.label||'');return 'Timer set for '+fmt(s*1000)+'. It only rings while Jarvis is open.'},
 get_weather:a=>weather(a.place||''),
 navigate:a=>{showAct('Navigate','https://www.google.com/maps/dir/?api=1&destination='+encodeURIComponent(a.destination));return 'A Navigate button is on screen. Maps opens when the user taps it.'},
 search_youtube:a=>{showAct('Open YouTube','https://www.youtube.com/results?search_query='+encodeURIComponent(a.query));return 'An Open YouTube button is on screen.'},
 log_income:a=>viaLocal('sale '+a.amount+(a.note?' '+a.note:'')),
 log_expense:a=>viaLocal('spent '+a.amount+(a.note?' on '+a.note:'')),
 business_summary:a=>viaLocal(a.period==='week'?'weekly summary':a.period==='month'?'monthly summary':'daily summary'),
 add_task:a=>viaLocal('add task '+a.text),
 list_tasks:a=>viaLocal("what's on my list"),
 complete_task:a=>viaLocal('done with '+a.text),
 save_note:a=>viaLocal('note '+a.text),
 remember_fact:a=>viaLocal('remember that '+a.text),
 save_contact:a=>viaLocal('save '+a.name+' '+String(a.number).replace(/[^\d+]/g,'')),
 log_trade:a=>viaLocal('log trade: '+a.text),
 research:a=>viaLocal('research '+a.topic)
};
async function exec(c){
 const f=T[c.name];if(!f)return {result:'FAILED: unknown tool.'};
 try{return {result:String(await f(c.args||{}))}}catch(e){return {result:'FAILED: '+((e&&e.message)||'error')}}
}
async function post(m,body){
 const c=new AbortController(),t=setTimeout(()=>c.abort(),25000);
 try{return await fetch(API+'/'+encodeURIComponent(m)+':generateContent',{method:'POST',signal:c.signal,headers:{'Content-Type':'application/json','x-goog-api-key':key},body:JSON.stringify(body)})}finally{clearTimeout(t)}
}
const RULES='\n\nYou control the phone only through tools. When the user asks for an action, call the matching tool. Never say an action is done, started, set or sent unless the tool result says so. If a result says a button is on screen, tell the user to tap it. If a result starts with FAILED or NOT_FOUND, explain exactly that in simple words. Reply in one to three short plain sentences.';
ask=async function(text){
 act.hidden=true;txt.textContent='Thinking…';
 let l=null;try{l=await local(text)}catch(e){}
 if(l){txt.textContent=l;say(l);return}
 if(!key){txt.textContent='Tap ⚙ to add your Gemini key.';return}
 if(SEARCH.test(text))return origAsk(text);
 const msgs=hist.slice(-20).concat([{role:'user',parts:[{text:text}]}]);
 try{
  for(let i=0;i<4;i++){
   const body={systemInstruction:{parts:[{text:sysText()+RULES}]},contents:msgs,tools:[{functionDeclarations:DECL}]};
   let r=await post(model,body);
   if(r.status===404||r.status===429){
    txt.textContent='Finding a model that works…';
    for(const m of await candidates()){if(m===model)continue;try{const r2=await post(m,body);if(r2.ok){model=m;ls('jm',m);r=r2;break}}catch(e){}}
   }
   if(!r.ok){
    if(r.status===400)return origAsk(text);
    const c=r.status;
    txt.textContent=c===429?'Rate limit reached. Wait a minute and try again.':c===403?'The key looks wrong. Tap ⚙ to fix it.':c===404?'No working model found for this key.':'Server error ('+c+'). Try again.';
    return;
   }
   const d=await r.json();
   const cd=((d.candidates||[])[0]||{}).content;
   const parts=(cd&&cd.parts)||[];
   const calls=parts.filter(p=>p.functionCall);
   if(!calls.length){
    const a=parts.map(p=>p.text||'').join('').replace(/[*#_`]/g,'').trim()||'I have nothing to say.';
    hist.push({role:'user',parts:[{text:text}]});
    hist.push({role:'model',parts:[{text:a}]});
    save();txt.textContent=a;say(a);return;
   }
   msgs.push(cd);
   const out=[];
   for(const p of calls){const x=await exec(p.functionCall);out.push({functionResponse:{name:p.functionCall.name,response:x}})}
   msgs.push({role:'user',parts:out});
  }
  txt.textContent='That took too many steps. Try again.';
 }catch(e){
  txt.textContent=e&&e.name==='AbortError'?'That took too long. Try again.':'No connection. Check your internet.';
 }
};
})();
