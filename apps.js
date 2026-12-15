(function(){
var prev=local;
local=async function(raw){
  var s=raw.trim().replace(/[’‘]/g,"'").replace(/[.!?]+$/,'');
  s=s.replace(/^(?:hey |ok |okay )?jarvis[\s,.:!?-]*/i,'').replace(/^(?:(?:can|could|will|would) you(?: please)?|please|i (?:want|need|would like) you to|i (?:want|need|would like) to|go ahead and)\s+/i,'');
  var m=s.match(/^(?:open|launch|start)(?: up)?(?: the)?\s+(.+?)(?:\s+app)?$/i);
  if(m){
    var name=m[1].trim();
    if(!window.JN)return 'I can only open apps inside the Jarvis app. You are on the web page, so open the Jarvis app from your home screen.';
    if(typeof JN.openApp!=='function')return 'Your installed Jarvis app is an old version. Delete the old file, uninstall Jarvis, and install the newest Jarvis.apk.';
    var r='';
    try{r=JN.openApp(name)}catch(e){}
    if(r)return 'Opening '+r+'.';
    return 'I couldn’t find an app called '+name+' on your phone. Say the name exactly as it appears under the app icon.';
  }
  return prev(raw);
};
})();
