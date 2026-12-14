(function(){
if(window.__jt)return;window.__jt=1;
const J=(k,d)=>{try{const v=JSON.parse(ls(k));return v==null?d:v}catch(e){return d}};
const S=(k,v)=>ls(k,JSON.stringify(v));
let led=J('jl',[]),tasks=J('jtk',[]),notes=J('jn',[]),trades=J('jtr',[]),reps=J('jr',[]);
const f0=n=>(Math.round(n*100)/100).toLocaleString();
const CUR=/\b(?:naira|dollars?|usd|ngn|bucks|pounds?|euros?)\b|[₦$£€]/gi;
const AMT=/(\d[\d,]*(?:\.\d+)?)\s*(k|thousand|million|m)?\b/i;
function amt(s){const m=s.match(AMT);if(!m)return null;let n=parseFloat(m[1].replace(/,/g,''));const u=(m[2]||'').toLowerCase();if(u==='k'||u==='thousand')n*=1e3;else if(u==='m'||u==='million')n*=1e6;return isNaN(n)?null:{n:n,m:m[0]}}
function since(p){const d=new Date();d.setHours(0,0,0,0);if(p==='week')d.setDate(d.getDate()-((d.getDay()+6)%7));else if(p==='month')d.setDate(1);return d.getTime()}
function tot(p){const t0=since(p);let i=0,o=0,c=0;led.forEach(e=>{if(e.ts>=t0){if(e.t==='in')i+=e.n;else o+=e.n;c++}});return{i:i,o:o,c:c,p:i-o}}
function per(s){return /\bmonth/i.test(s)?'month':/\bweek/i.test(s)?'week':'today'}
function lab(p){return p==='today'?'Today':p==='week'?'This week':'This month'}
function line(p){const t=tot(p);return t.c?lab(p)+': income '+f0(t.i)+', expenses '+f0(t.o)+', profit '+f0(t.p)+', from '+t.c+(t.c===1?' entry.':' entries.'):'Nothing logged '+(p==='today'?'today':p==='week'?'this week':'this month')+' yet.'}
function summary(p){
  const open=tasks.filter(t=>!t.done);
  let r=line(p);
  r+=open.length?' You have '+open.length+(open.length===1?' open task: ':' open tasks, including ')+open.slice(0,3).map(t=>t.text).join(', ')+'.':' No open tasks.';
  const t0=since(p),tr=trades.filter(t=>t.ts>=t0).length;
  if(tr)r+=' You logged '+tr+(tr===1?' trade.':' trades.');
  return r;
}

/* report screen */
const ov=document.createElement('div');
ov.style.cssText='position:fixed;inset:0;background:rgba(0,0,0,.96);z-index:50;display:none;flex-direction:column;padding:calc(env(safe-area-inset-top,0px) + 16px) 16px calc(env(safe-area-inset-bottom,0px) + 16px);box-sizing:border-box';
ov.innerHTML='<div id="rv" style="flex:1;overflow:auto;white-space:pre-wrap;font-size:17px;line-height:1.5;color:#9ee9f7;user-select:text;-webkit-user-select:text"></div><div style="display:flex;gap:10px;padding-top:12px"><button id="rc"></button><button id="rx"></button></div>';
document.body.appendChild(ov);
const rv=ov.querySelector('#rv'),rc=ov.querySelector('#rc'),rx=ov.querySelector('#rx');
[rc,rx].forEach(b=>{b.style.cssText='flex:1;padding:12px;border:1.5px solid #4fd8f0;border-radius:24px;background:rgba(79,216,240,.12);color:#9ee9f7;font-size:18px;font-family:inherit'});
rc.textContent='Copy';rx.textContent='Close';
rc.onclick=()=>{try{navigator.clipboard.writeText(rv.textContent);rc.textContent='Copied'}catch(e){}setTimeout(()=>{rc.textContent='Copy'},1500)};
rx.onclick=()=>{ov.style.display='none'};
function show(t){rv.textContent=t;ov.style.display='flex'}

/* research */
const RS='You are a sharp business analyst. Start with a 2-sentence plain spoken summary, then a blank line, then a concise report under 350 words using short headings in CAPS and hyphen bullets. Be specific, use figures only when you found them, and say when something is uncertain. Plain text only, no asterisks or hashes.';
async function research(q){
  if(!key)return 'Tap the gear to add your Gemini key first.';
  txt.textContent='Researching…';
  const post=async(useS)=>{
    const c=new AbortController(),tm=setTimeout(()=>c.abort(),50000);
    try{
      return await fetch(API+'/'+encodeURIComponent(model)+':generateContent',{
        method:'POST',signal:c.signal,
        headers:{'Content-Type':'application/json','x-goog-api-key':key},
        body:JSON.stringify(Object.assign({systemInstruction:{parts:[{text:RS}]},contents:[{role:'user',parts:[{text:q}]}]},useS?{tools:[{google_search:{}}]}:{}))
      });
    }finally{clearTimeout(tm)}
  };
  try{
    let r=await post(true);
    if(r.status===400)r=await post(false);
    if(!r.ok)return r.status===429?'Rate limit reached. Wait a minute and try again.':'Research failed ('+r.status+'). Ask a normal question first so I can find a working model, then try again.';
    const d=await r.json();
    let a=(((d.candidates||[])[0]||{}).content||{}).parts;
    a=(a||[]).map(p=>p.text||'').join('').replace(/[*#]/g,'').trim();
    if(!a)return 'I couldn’t find anything useful on that.';
    const i=a.indexOf('\n\n');
    const sum=(i>0?a.slice(0,i):a.slice(0,220)).replace(/\s+/g,' ');
    reps.unshift({ts:Date.now(),q:q,text:a});reps=reps.slice(0,10);S('jr',reps);
    show(a);
    return sum+' The full report is on screen.';
  }catch(e){return e&&e.name==='AbortError'?'That took too long. Try a narrower topic.':'No connection. Check your internet.'}
}

const LR=/^(?:please )?(?:i |we )?(?:just )?(?:(?:log|record|add|enter)(?: a| an)? )?(sale|sales|income|revenue|expense|expenses|spent|sold|earned|received|paid)\b(.*)$/i;

function tool(raw){
  const s=raw.trim().replace(/[’‘]/g,"'").replace(/[.!?]+$/,'');
  let m;

  if(/^(?:what can you do|help|help me|what are your (?:tools|abilities|features)|what tools do you have)$/i.test(s))
    return 'I can tell the time, do maths, check the weather, set timers, remember things, call and text, navigate, log sales and expenses, give daily summaries, keep a task list and notes, journal trades, work out position sizes, and research markets and competitors.';

  /* sales and expenses */
  if(m=s.match(LR)){
    const a=amt(m[2]);
    if(a){
      const t=/^(sale|sales|income|revenue|sold|earned|received)$/i.test(m[1])?'in':'out';
      let note=m[2].replace(a.m,' ').replace(CUR,' ').replace(/\s+/g,' ').trim().replace(/^(?:of|for|from|on|about|worth|to|at|in|a|an)\b\s*/i,'').replace(/\s+(?:of|for|from|on|to|at)$/i,'').trim();
      led.push({t:t,n:a.n,note:note,ts:Date.now()});S('jl',led);
      return (t==='in'?'Logged income of ':'Logged an expense of ')+f0(a.n)+(note?' for '+note:'')+'. '+line('today');
    }
  }
  if(/^(?:undo|delete|remove)(?: the)? last (?:sale|expense|entry|transaction|income)$/i.test(s)){
    if(!led.length)return 'There is nothing to undo.';
    const e=led.pop();S('jl',led);
    return 'Removed the last entry of '+f0(e.n)+'.';
  }
  if(/^(?:how was my (?:day|business|week|month)|(?:give me |read |what(?:'s| is) )?(?:my |the )?(?:daily|day|business|end of day|weekly|monthly) (?:summary|report|update)|business summary|end of day(?: report)?|daily summary)$/i.test(s))
    return summary(per(s));
  if(s.length<90&&/\b(?:how much|total|what(?:'s| is| are| were| was| did)|show)\b.*\b(?:sales|revenue|income|earned|spent|spend|expenses?|profit|made)\b/i.test(s)&&/\b(?:my|i|we|our|today|this week|this month|so far)\b/i.test(s)&&!/\b(?:timer|weather)\b/i.test(s))
    return line(per(s));

  /* tasks */
  if((m=s.match(/^(?:please )?(?:add|create|new|put)\s+(?:a\s+)?(?:task|todo|to-do|to do)(?:\s+to)?[:\s]+(.+)$/i))||(m=s.match(/^add\s+(.+?)\s+to\s+(?:my\s+)?(?:tasks?|to-?do(?:\s+list)?|list)$/i))){
    tasks.push({text:m[1].trim(),done:false,ts:Date.now()});S('jtk',tasks);
    return 'Added to your tasks: '+m[1].trim()+'.';
  }
  if(/^(?:what(?:'s| is| are)\s+(?:on\s+)?my\s+(?:tasks?|to-?do(?:s| list)?|list)|(?:my|read my|show my|list my)\s+(?:tasks?|to-?do(?: list)?|list))(?:\s+today)?$/i.test(s)){
    const o=tasks.filter(t=>!t.done);
    return o.length?'You have '+o.length+(o.length===1?' task: ':' tasks: ')+o.map((t,i)=>(i+1)+', '+t.text).join('. ')+'.':'Your task list is empty.';
  }
  if(/^clear (?:my )?(?:done|completed|finished) tasks$/i.test(s)){
    tasks=tasks.filter(t=>!t.done);S('jtk',tasks);return 'Cleared your finished tasks.';
  }
  if(m=s.match(/^(?:done with|finished|completed?|mark)\s+(.+?)(?:\s+(?:as\s+)?done)?$/i)){
    const k=m[1].toLowerCase().replace(/^(?:my |the |task )/,'');
    const t=tasks.find(x=>!x.done&&(x.text.toLowerCase().includes(k)||k.includes(x.text.toLowerCase())));
    if(t){t.done=true;S('jtk',tasks);return 'Marked done: '+t.text+'.'}
  }

  /* notes and content ideas */
  if(m=s.match(/^(?:please )?(note(?: down)?|save (?:a )?note|jot down|content idea|idea|write down)(?:\s*(?:that|:|-))?\s+(.+)$/i)){
    notes.push({tag:/idea/i.test(m[1])?'idea':'note',text:m[2].trim(),ts:Date.now()});S('jn',notes);
    return 'Saved.';
  }
  if(/^(?:read|show|what are|list)\s+(?:my\s+)?(?:notes|ideas|content ideas)$/i.test(s)){
    if(!notes.length)return 'You have no notes yet.';
    return 'Your latest notes. '+notes.slice(-5).reverse().map(n=>n.text).join('. ')+'.';
  }

  /* trade journal */
  if(m=s.match(/^(?:log|record|journal)\s+(?:a\s+)?trade[:\s]+(.+)$/i)){
    trades.push({text:m[1].trim(),ts:Date.now()});S('jtr',trades);
    return 'Trade logged.';
  }
  if(/^(?:read|show|list)?\s*(?:my\s+)?(?:trade journal|trade log|trades)$/i.test(s)&&/journal|log|my/i.test(s)){
    if(!trades.length)return 'Your trade journal is empty.';
    return 'You have logged '+trades.length+' trades. The latest. '+trades.slice(-3).reverse().map(t=>t.text).join('. ')+'.';
  }

  /* position size */
  if(/\b(?:position size|lot size|how many lots)\b/i.test(s)){
    const b=s.match(/(?:balance|account)(?: is| of)?\s*\$?\s*(\d[\d,]*(?:\.\d+)?)(\s*k)?/i);
    const r=s.match(/risk(?:ing)?\s*(\d+(?:\.\d+)?)\s*(?:%|percent|per cent)/i);
    const l=s.match(/(?:stop(?: loss)?|sl)(?: of| is)?\s*(\d+(?:\.\d+)?)/i);
    if(!b||!r||!l)return 'Say it like this. Lot size, balance 1000, risk 1 percent, stop loss 20 pips.';
    const bal=parseFloat(b[1].replace(/,/g,''))*(b[2]?1000:1),risk=bal*parseFloat(r[1])/100,pips=parseFloat(l[1]);
    return 'You would risk '+f0(risk)+'. That is about '+(Math.round(risk/(pips*10)*100)/100)+' lots, assuming ten dollars per pip per lot. Check it against your broker.';
  }

  /* research */
  if(/^(?:show|open|read)\s+(?:my\s+)?(?:last|latest)\s+(?:report|research)$/i.test(s)){
    if(!reps.length)return 'You have no saved reports yet.';
    show(reps[0].text);return 'Here is your last report.';
  }
  if(/^(?:research\b|competitor analysis|analy[sz]e (?:the )?(?:market|competitors?|competition)|find (?:me )?(?:customers|clients|buyers|leads) for|business (?:ideas|opportunities) (?:in|for)|who are (?:my |the )?competitors)/i.test(s))
    return research(s+'. Use current web information and focus on practical, actionable findings.');

  return null;
}

const _l=local;
local=async function(raw){
  let r=tool(raw);
  if(r&&typeof r.then==='function')r=await r;
  return r||_l(raw);
};
})();
