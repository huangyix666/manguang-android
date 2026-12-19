(()=>{
 const v=document.querySelector('video#vplayer_html5_api, video#vplayer, #vplayer video')||document.querySelector('.video-js video')||document.querySelector('video:not([muted])')||document.querySelector('video')
 if(!v||v.tagName!=='VIDEO')return false
 // Do not expose the surrounding page while the site presents an access prompt.
 if([...document.querySelectorAll('[role="dialog"],.modal.show,.modal.in')].some(el=>
   el.getBoundingClientRect().height>0&&/登录|登入|驗證|验证|年齡|年龄|18歲|18岁/i.test(el.textContent)))return false
 if(window.__mgExitWide)return true
 const originals=new Map(),controls=v.controls,inline=v.hasAttribute('playsinline')
 const fit=(el,name,value)=>{
  if(!originals.has(el))originals.set(el,el.getAttribute('style'))
  el.style.setProperty(name,value,'important')
 }
 let visible=true
 window.__mgControls=show=>{visible=show;v.controls=show}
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
  v.controls=visible
  v.setAttribute('playsinline','')
 }
 apply()
 const observer=new MutationObserver(()=>{if(v.isConnected)apply()})
 observer.observe(document.body,{childList:true,subtree:true})
 window.__mgExitWide=()=>{
  observer.disconnect()
  for(const [el,style] of originals){
   if(style===null)el.removeAttribute('style')
   else el.setAttribute('style',style)
  }
  v.controls=controls
  if(!inline)v.removeAttribute('playsinline')
  delete window.__mgControls
  delete window.__mgExitWide
 }
 return true
})()
