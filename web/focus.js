(()=>{
 const v=document.querySelector('video#vplayer_html5_api, video#vplayer, #vplayer video')||document.querySelector('.video-js video')||document.querySelector('video:not([muted])')||document.querySelector('video')
 if(!v||v.tagName!=='VIDEO')return false
 // Do not expose the surrounding page while the site presents an access prompt.
 if([...document.querySelectorAll('[role="dialog"],.modal.show,.modal.in')].some(el=>
   el.getBoundingClientRect().height>0&&/登录|登入|驗證|验证|年齡|年龄|18歲|18岁/i.test(el.textContent)))return false
 const fit=(el,name,value)=>el.style.setProperty(name,value,'important')
 const apply=()=>{
  for(let node=v;node&&node!==document.documentElement;node=node.parentElement){
   for(const sibling of node.parentElement.children){
    if(sibling!==node&&sibling.tagName!=='HEAD'&&sibling.style.display!=='none')fit(sibling,'display','none')
   }
   if(node!==v){
    fit(node,'display','block')
    fit(node,'transform','none')
    fit(node,'position','static')
    fit(node,'visibility','hidden')
   }
  }
  fit(document.documentElement,'background','#000')
  fit(document.documentElement,'overflow','hidden')
  for(const [k,x] of Object.entries({position:'fixed',left:'0',top:'0',width:'100vw',height:'100vh',
   'max-width':'none','max-height':'none','z-index':'2147483647',display:'block',visibility:'visible',
   opacity:'1','object-fit':'contain','pointer-events':'auto',background:'#000'}))fit(v,k,x)
  v.controls=true
  v.setAttribute('playsinline','')
 }
 apply()
 if(!v.dataset.mgReady){
  v.dataset.mgReady='1'
  const observer=new MutationObserver(()=>{if(v.isConnected)apply()})
  observer.observe(document.body,{childList:true,subtree:true})
 }
 return true
})()
