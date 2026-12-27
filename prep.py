s=open('site/public/index.html').read()
probe='''<script>
const T=Date.now();const L=m=>navigator.sendBeacon('/log',((Date.now()-T)/1000).toFixed(1)+' '+m);
addEventListener('error',e=>L('ERROR '+e.message+' '+(e.error&&e.error.stack||'')));addEventListener('unhandledrejection',e=>L('REJECT '+e.reason+' '+(e.reason&&e.reason.stack||'')));
for(const k of ['error','warn','log']){const o=console[k];console[k]=(...a)=>{L(k+' '+a.map(String).join(' '));o(...a)}}
L(navigator.userAgent+' standalone='+navigator.standalone+' '+innerWidth+'x'+innerHeight+' dpr'+devicePixelRatio);
const F=r=>{let o=[];for(const e of r.querySelectorAll('*')){if(e.tagName==='CANVAS')o.push(e.width+'x'+e.height+' css '+JSON.stringify(e.getBoundingClientRect()));if(e.shadowRoot)o=o.concat(F(e.shadowRoot))}return o};
let n=0;const I=setInterval(()=>{const c=document.createElement('canvas').getContext('webgl2');L('loading='+!!document.getElementById('loading')+' app='+document.getElementById('app').getBoundingClientRect().height+' canvas='+F(document)+' gl='+(!!c));if(++n>8)clearInterval(I)},3000);
addEventListener('load',()=>{document.getElementById('install').hidden=true});
</script>'''
open('site/public/t.html','w').write(s.replace('<head>','<head>'+probe,1))
