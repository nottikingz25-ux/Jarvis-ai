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
