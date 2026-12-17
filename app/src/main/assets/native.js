(function(){
if(!window.JN||window.__jnr)return;
window.__jnr=1;
window.confirm=function(){return false};

var bg=false;
function bgp(){if(bg){try{JW.resume()}catch(e){}}}
var pend='',pt=0;
function flush(){clearTimeout(pt);if(pend){txt.textContent=pend;pend=''}}

window.__jn=function(type,p){
  if(type==='start'){setActive(true);act.hidden=true;txt.textContent='Listening…'}
  else if(type==='partial'){txt.textContent=p}
  else if(type==='final'){setActive(false);if(p)ask(p);else{resumeWake();bgp()}}
  else if(type==='wakefinal'){heard(p)}
  else if(type==='error'){
    setActive(false);
    if(p==='perm'||p==='unavail'){
      wake=false;updWake();
      txt.textContent=p==='perm'?'Microphone blocked. Allow it in Android settings.':'Speech recognition isn’t available on this phone.';
      bgp();return;
    }
    txt.textContent='Didn’t catch that. Tap and try again.';
    resumeWake();bgp();
  }
  else if(type==='ttsstart'){flush();speaking=true;app.classList.add('listening')}
  else if(type==='ttsend'){flush();speaking=false;app.classList.remove('listening');resumeWake();bgp()}
};

window.say=function(t){
  stopWake();
  pend=t;txt.textContent='…';
  clearTimeout(pt);pt=setTimeout(flush,4000);
  JN.speak(t);
};
window.startWake=function(){if(wake&&!speaking&&!on)JN.listen(true)};
window.stopWake=function(){JN.stopLoop()};
window.resumeWake=function(){if(wake)setTimeout(window.startWake,300)};
window.toggle=function(){
  if(speaking){JN.stopSpeak();speaking=false;app.classList.remove('listening');resumeWake();bgp();return}
  if(on){JN.finishListen();return}
  stopWake();
  if(bg){try{JW.pause()}catch(e){}}
  JN.listen(false);
};
window.toggleWake=function(){
  if(bg){bg=false;try{JW.stop()}catch(e){}wakeBtn.classList.remove('on');txt.textContent='Tap to talk';return}
  var r='';
  try{r=JW.start()}catch(e){r='Background wake needs the newest Jarvis app.'}
  if(r!=='ok'){txt.textContent=r;return}
  bg=true;wakeBtn.classList.add('on');txt.textContent='Say “Jarvis”…';
  setTimeout(function(){
    try{var e=JW.lastError();if(e){bg=false;wakeBtn.classList.remove('on');txt.textContent='Wake word error: '+e}}catch(x){}
  },4000);
};
var s0=settings;
settings=function(){
  s0();
  try{var k=prompt('Picovoice AccessKey (for the Jarvis wake word)',JW.getKey());if(k!==null)JW.setKey(k)}catch(e){}
};
document.getElementById('gear').onclick=settings;
document.getElementById('reactor').onclick=window.toggle;
document.getElementById('mic').onclick=window.toggle;
wakeBtn.onclick=window.toggleWake;

setInterval(function(){
  try{if(bg&&JW.consumeWake()&&!on&&!speaking)window.toggle()}catch(e){}
},500);

setInterval(async function(){
  try{
    if(on||speaking||!JN.consumeCheckIn())return;
    var s=await local('daily summary'),t=await local("what's on my list");
    window.say('Good evening. Here is your check-in. '+(s||'')+' '+(t||'')+' Tap the mic to add any sales or expenses.');
  }catch(e){}
},1000);

var prev=local;
local=async function(raw){
  var m=raw.trim().replace(/[.!?]+$/,'').match(/^(?:please )?(?:open|launch|start|run)(?: up)?(?: the)?\s+(.+?)(?:\s+app)?$/i);
  if(m){
    var r='';
    try{r=JN.openApp(m[1])}catch(e){}
    if(r)return 'Opening '+r+'.';
    var x=await prev(raw);
    if(x&&/^I only know/.test(x))return 'I couldn’t find an app called '+m[1]+' on your phone.';
    return x;
  }
  return prev(raw);
};
})();
(function(){
if(!window.JP||window.__jpc)return;
window.__jpc=1;
var prev=local,draft=null;
var PERM='I need that permission. Open Android settings, Apps, Jarvis, Permissions, and allow it.';
function pick(who){
  var d=who.replace(/[\s()-]/g,'');
  if(/^\+?\d{3,}$/.test(d))return {name:who,number:d};
  var r=JP.find(who);
  if(r==='perm')return PERM;
  var l=JSON.parse(r);
  if(!l.length)return 'I couldn’t find '+who+' in your contacts.';
  if(l.length&&l[0].guess)return 'Did you mean '+l.slice(0,3).map(function(c){return c.name}).join(' or ')+'? Say the command again with that name.';
  if(l.length>1)return 'I found several: '+l.slice(0,4).map(function(c){return c.name+' ending '+c.number.slice(-4)}).join(', ')+'. Say the full name or the number.';
  return l[0];
}
local=async function(raw){
  var s=raw.trim().replace(/[.!?]+$/,'').replace(/^(?:hey |ok |okay )?jarvis[\s,.:!-]*/i,'').replace(/^(?:(?:can|could|will|would) you |please )+/i,'');
  var m,c,r;
  if(draft){
    var d=draft;draft=null;
    if(/^(?:yes|yeah|yep|send|send it|confirm)$/i.test(s)){
      r=JP.sms(d.number,d.text);
      return r==='ok'?'Sending it to '+d.name+'.':r==='perm'?PERM:'The message could not be sent.';
    }
    if(/^(?:no|cancel|stop|don'?t send(?: it)?)$/i.test(s))return 'Cancelled.';
  }
  if(m=s.match(/^(?:send (?:a )?(?:whats ?app(?: message)?|text|message) to|whats ?app|text|message)\s+(.+?)\s+(?:saying|that says|that|say)\s+(.+)$/i)){
    c=pick(m[1]);
    if(typeof c==='string')return c;
    r=JP.whatsapp(c.number,m[2]);
    return r==='ok'?'WhatsApp is opening for '+c.name+'. Tap send.':r==='code'?'Save that number with its country code, then try again.':'I couldn’t open WhatsApp.';
  }
  if(m=s.match(/^(?:send (?:an )?sms to|sms)\s+(.+?)\s+(?:saying|that says|that|say)\s+(.+)$/i)){
    c=pick(m[1]);
    if(typeof c==='string')return c;
    draft={name:c.name,number:c.number,text:m[2]};
    return 'To '+c.name+': '+m[2]+'. Tap the mic and say yes to send, or no to cancel.';
  }
  if(m=s.match(/^(?:call|phone|dial|ring)\s+(.+)$/i)){
    c=pick(m[1]);
    if(typeof c==='string')return c;
    return JP.call(c.number)==='ok'?'Calling '+c.name+'.':'The dialer is open. Tap call.';
  }
  if(/^(?:lock)(?: (?:the|my))?(?: phone| screen)?$/i.test(s))return JP.lock()==='ok'?'Locking.':'Tap Activate, then ask me again.';
  if(/^(?:(?:switch|turn|power|shut) (?:off|down)(?: (?:the|my))? phone|(?:switch|turn) (?:the |my )?phone off|power off|shut ?down)$/i.test(s))return JP.powerMenu()==='ok'?'Tap Power off.':'Turn on Jarvis in Accessibility, then ask me again.';
  if(/^unlock/i.test(s))return 'Android does not let apps unlock your phone. Use your fingerprint or PIN.';
  if(/^(?:answer|pick up)(?: the)?(?: call| phone)?$/i.test(s)){r=JP.answer();return r==='ok'?'Answering.':r==='perm'?PERM:'I couldn’t answer it.'}
  if(/^(?:hang up|(?:end|decline|reject)(?: the)? call)$/i.test(s)){r=JP.hangUp();return r==='ok'?'Call ended.':r==='perm'?PERM:'I couldn’t end a call.'}
  if(/\b(?:flash ?light|torch)\b/i.test(s)&&/\b(?:on|off)\b/i.test(s)){
    var on=!/\boff\b/i.test(s);
    r=JP.torch(on);
    return r==='ok'?'Flashlight '+(on?'on.':'off.'):'I couldn’t control the flashlight.';
  }
  var v=null,p=0;
  if(m=s.match(/volume (?:to|at) (\d{1,3})/i)){v='set';p=+m[1]}
  else if(/^(?:mute|silence)(?: (?:the |my )?(?:phone|volume))?$/i.test(s))v='mute';
  else if(/\b(?:max|full) volume\b|volume.*\bmax/i.test(s)){v='set';p=100}
  else if(/volume up|(?:increase|raise|turn up).*volume|turn (?:it|the volume) up|^louder$/i.test(s))v='up';
  else if(/volume down|(?:decrease|reduce|lower|turn down).*volume|turn (?:it|the volume) down|^quieter$/i.test(s))v='down';
  if(v){r=JP.volume(v,p);return r<0?'I couldn’t change the volume.':'Volume is at '+r+' percent.'}
  return prev(raw);
};
})();
