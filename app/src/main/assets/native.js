(function(){
if(!window.JN||window.__jnr)return;
window.__jnr=1;
window.confirm=function(){return false};

let pend='',pt=0;
function flush(){clearTimeout(pt);if(pend){txt.textContent=pend;pend=''}}

window.__jn=function(type,p){
  if(type==='start'){setActive(true);act.hidden=true;txt.textContent='Listening…'}
  else if(type==='partial'){txt.textContent=p}
  else if(type==='final'){setActive(false);if(p)ask(p);else resumeWake()}
  else if(type==='wakefinal'){heard(p)}
  else if(type==='error'){
    setActive(false);
    if(p==='perm'||p==='unavail'){
      wake=false;updWake();
      txt.textContent=p==='perm'?'Microphone blocked. Allow it in Android settings.':'Speech recognition isn’t available on this phone.';
      return;
    }
    txt.textContent='Didn’t catch that. Tap and try again.';
    resumeWake();
  }
  else if(type==='ttsstart'){flush();speaking=true;app.classList.add('listening')}
  else if(type==='ttsend'){flush();speaking=false;app.classList.remove('listening');resumeWake()}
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
  if(speaking){JN.stopSpeak();speaking=false;app.classList.remove('listening');resumeWake();return}
  if(on){JN.finishListen();return}
  stopWake();
  JN.listen(false);
};
window.toggleWake=function(){
  wake=!wake;updWake();
  if(wake){txt.textContent='Say “Hey Jarvis”…';JN.keepAwake(true);startWake()}
  else{stopWake();armed=false;clearTimeout(armT);JN.keepAwake(false);txt.textContent='Tap to talk'}
};
document.getElementById('reactor').onclick=window.toggle;
document.getElementById('mic').onclick=window.toggle;
wakeBtn.onclick=window.toggleWake;
})();
