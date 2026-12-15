(function(){
if(window.__jp)return;
window.__jp=1;
var D={zero:0,oh:0,one:1,two:2,three:3,four:4,five:5,six:6,seven:7,eight:8,nine:9};
function norm(raw){
  var s=raw.trim().replace(/[’‘]/g,"'");
  s=s.replace(/^(?:hey |hi |ok |okay )?jarvis[\s,.:!?-]*/i,'');
  s=s.replace(/^(?:(?:can|could|will|would) you(?: please)?|please|i (?:want|need|would like) you to|i (?:want|need|would like) to|i'd like to|go ahead and|kindly)\s+/i,'');
  s=s.replace(/^(?:make|place) a (?:phone )?call(?: to)?\s+/i,'call ');
  s=s.replace(/^send (?:a )?(?:text|message|sms)(?: to)?\s+/i,'text ');
  s=s.replace(/^(call|phone|dial|ring)\s+(?:this |the )?number\s+/i,'$1 ');
  if(/^(?:call|phone|dial|ring|text|message|sms)\b/i.test(s)){
    s=s.replace(/\b(zero|oh|one|two|three|four|five|six|seven|eight|nine)\b/gi,function(w){return D[w.toLowerCase()]});
  }
  return s.replace(/[.!?]+$/,'');
}
var prev=local;
local=async function(raw){
  var s=norm(raw);
  var m=s.match(/^(?:open|launch)(?: up)?(?: the)?\s+(.+?)(?:\s+app)?$/i);
  if(m&&window.JN&&JN.openApp){
    var r='';
    try{r=JN.openApp(m[1])}catch(e){}
    if(r)return 'Opening '+r+'.';
  }
  return prev(s);
};
})();
