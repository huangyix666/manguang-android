'use strict'
const videoSections=['动画','COS 片','小电影']
const clipCache=new Map()
const savedVideos=JSON.parse(localStorage.getItem('savedVideos')||'{}')
const videoId=b=>b.type+':'+b.id
function toggleVideo(b){
 const id=videoId(b), prior=savedVideos[id]
 if(prior)delete savedVideos[id]
 else savedVideos[id]={type:b.type,id:b.id,name:b.name,path:b.path||'',posterUrl:b.posterUrl||'',ts:Date.now()}
 try{localStorage.setItem('savedVideos',JSON.stringify(savedVideos))}
 catch{
  if(prior)savedVideos[id]=prior
  else delete savedVideos[id]
  toast('存储空间不足')
  return
 }
 toast(prior?'已取消视频收藏':'已加入视频收藏')
}
async function videoShelf(token,query,grid,tail){
 const rows=sorted(savedVideos).filter(b=>b.name.toLowerCase().includes(query.toLowerCase()))
 if(!rows.length){tail.innerHTML='<div class="center">'+(query?'未找到收藏的视频':'播放时点击标题旁的收藏按钮')+'</div>';return}
 for(let i=0;i<rows.length&&token===version;i+=8){
  const group=rows.slice(i,i+8)
  const results=await Promise.all(group.map(item=>api('video-open',item).catch(()=>null)))
  if(token!==version)return
  results.forEach((b,j)=>{
   const cell=document.createElement('div')
   cell.innerHTML=(b?.key?videoCard(b):'<b>'+esc(group[j].name)+'</b>')+'<button class="removeClip">取消收藏</button>'
   cell.querySelector('button').onclick=()=>{toggleVideo(group[j]);render()}
   grid.append(cell)
  })
 }
 scrollTo(0,view.y)
}
window.afterVerification=()=>{
 clipOpen=false
 ++clipSequence
 if(view.tab===3){render();return}
 view.retryVideo=true
 render()
}

function videoCard(item){
 clipCache.set(item.key,item)
 if(clipCache.size>2400)clipCache.delete(clipCache.keys().next().value)
 const img=item.poster?'<img loading="lazy" alt="" src="/api/poster?id='+encodeURIComponent(item.key)+'">':''
 return '<a class="clip" href="/play/'+encodeURIComponent(item.key)+'"><span class="poster">'+img+'<i>'+icon('play')+'</i></span><b>'+esc(item.name)+'</b></a>'
}
function videoError(codes){
 const labels={DNS:'无法解析站点域名',TIMEOUT:'连接站点超时',TLS:'安全连接失败，请检查系统时间',
  CONNECT:'无法连接站点',IO:'网络传输中断',RUNTIME:'系统组件不兼容',PARSE:'视频页面解析失败',
  NO_LIST:'站点没有返回视频列表',HTTP_403:'站点拒绝访问（403）',VERIFY:'请先完成原站验证',HTTP_429:'请求太频繁，请稍后再试',
  HTTP_451:'站点限制访问',BRIDGE:'应用内请求失败',FORMAT:'视频列表格式异常'}
 const first=codes.includes('VERIFY')?'VERIFY':codes.includes('HTTP_403')?'HTTP_403':codes.split(',')[0].split(':').pop()
 if(first.startsWith('REDIRECT'))return '站点跳到了未确认的地址'
 if(first==='LOOP')return '站点重复跳转'
 if(first==='ROUTE')return '站点跳转到了其他页面'
 if(first==='EXPIRED')return '链接已过期，请刷新列表'
 return labels[first]||(first.startsWith('HTTP_3')?'站点要求跳转':'站点响应异常')
}
function bindVideoPull(area,busy,refresh){
 const bar=area.querySelector('.pullStatus'),label=bar.querySelector('span')
 let start=null,drag=false,ready=false,running=false
 function reset(){
  start=null
  drag=ready=false
  bar.classList.remove('dragging','refreshing')
  bar.style.height='0px'
  label.textContent=''
 }
 area.addEventListener('touchstart',e=>{
  if(running)return
  if(e.touches.length!==1||busy()||scrollY>0||e.target.closest('input,textarea')){reset();return}
  start=e.touches[0]
 },{passive:true})
 area.addEventListener('touchmove',e=>{
  if(!start)return
  if(e.touches.length!==1||scrollY>0||!e.cancelable){reset();return}
  const dx=e.touches[0].clientX-start.clientX,dy=e.touches[0].clientY-start.clientY
  if(!drag){
   if(Math.max(Math.abs(dx),Math.abs(dy))<7)return
   if(dy<=Math.abs(dx)){reset();return}
   drag=true
   bar.classList.add('dragging')
  }
  e.preventDefault()
  const distance=Math.min(86,Math.max(0,dy)*0.55)
  ready=distance>=50
  bar.style.height=distance+'px'
  bar.style.setProperty('--turn',distance*4+'deg')
  label.textContent=ready?'松开刷新':'下拉刷新'
 },{passive:false})
 area.addEventListener('touchcancel',()=>{if(!running)reset()})
 area.addEventListener('touchend',async()=>{
  if(!start)return
  if(!ready||busy()){reset();return}
  start=null
  running=true
  bar.classList.remove('dragging')
  bar.classList.add('refreshing')
  bar.style.height='52px'
  label.textContent='正在刷新…'
  try{await Promise.all([refresh(),new Promise(resolve=>setTimeout(resolve,420))])}
  finally{running=false;reset()}
 })
}
function videoScreen(token){
 const v=view
 const favorites=v.tab===3
 const title=favorites?'视频收藏':videoSections[v.filter]
 main.innerHTML='<section class="videoPull"><div class="pullStatus" role="status"><div class="glass">'+icon('refresh')+'<span></span></div></div>'+
 (favorites?head(labels[v.tab])+tabs(shelfSections,v.filter):
  '<header><h1>'+icon('video')+'视频</h1></header>'+tabs(videoSections,v.filter,'section'))+
 '<form class="glass videoSearch">'+icon('search')+'<input type="search" maxlength="100" placeholder="搜索'+title+'" value="'+esc(v.q)+'"><button class="action">搜索</button></form>'+
 '<h2>'+(v.q?'搜索结果 <button id="resetVideo">清除搜索</button>':favorites?'我的视频收藏':title+'推荐')+'</h2>'+
 '<div class="clips"></div><div id="videoTail"></div></section>'
 const input=main.querySelector('input')
 const reset=(filter,q='')=>{
  if(favorites)Object.assign(v,{q,y:0})
  else view={...state(6),filter,q}
  render()
 }
 main.querySelector('form').onsubmit=e=>{e.preventDefault();reset(v.filter,input.value.trim())}
 main.querySelectorAll('[data-section]').forEach(b=>b.onclick=()=>reset(+b.dataset.section))
 const clear=main.querySelector('#resetVideo')
 if(clear)clear.onclick=()=>reset(v.filter)
 const grid=main.querySelector('.clips'),tail=main.querySelector('#videoTail')
 grid.classList.toggle('wide',v.filter===1)
 grid.addEventListener('error',e=>{if(e.target.tagName==='IMG')e.target.remove()},true)
 let loading=false
 async function shelf(){
  loading=true
  grid.innerHTML=tail.innerHTML=''
  try{await videoShelf(token,v.q||'',grid,tail)}
  finally{loading=false}
 }
 bindVideoPull(main.querySelector('.videoPull'),()=>loading,()=>favorites?shelf():nextPage(true))
 if(favorites){shelf();return}
 function showMore(){
  tail.innerHTML=v.more?'<button class="more glass action">加载更多</button>':''
  if(v.more)tail.firstChild.onclick=()=>nextPage()
 }
 async function nextPage(refresh=false){
  if(loading)return
  loading=true
  tail.innerHTML='<div class="center">正在加载…</div>'
  let codes='BRIDGE'
  try{
   const result=await api('videos',{type:v.filter,q:v.q||'',page:refresh?1:v.page+1})
   if(token!==version)return
   codes=result?.error||'FORMAT'
   if(!Array.isArray(result?.items))throw Error()
   if(refresh){
    Object.assign(v,{items:[],page:0,y:0})
    grid.innerHTML=''
    scrollTo(0,0)
   }
   v.retryMore=false
   const ids=new Set(v.items.map(b=>b.id))
   const added=result.items.filter(b=>!ids.has(b.id))
   v.items.push(...added)
   v.page++
   v.more=result.more&&added.length>0
   grid.insertAdjacentHTML('beforeend',added.map(videoCard).join(''))
   showMore()
   if(!v.items.length)tail.innerHTML='<div class="center">没有找到相关视频</div>'
  }catch{
   if(token!==version)return
   v.retryMore=!refresh&&v.items.length>0
   if(v.items.length)toast(videoError(codes)+'，保留已加载的视频')
   const tip=/VERIFY|HTTP_403/.test(codes)?'若开启 VPN 后一直验证，可关闭 VPN 后重试。等原站显示内容后再点「返回重试」。':'请检查网络后重试。'
   tail.innerHTML='<div class="center">'+esc(videoError(codes))+
    '<p class="muted" style="margin-top:8px">'+esc(codes)+'</p>'+
    '<div class="videoRetry"><button class="action glass">重新加载</button>'+
    '<a class="action hot" href="/verify/section-'+v.filter+'">检查原站</a></div>'+
    '<p class="muted">'+tip+'</p></div>'
   tail.querySelector('button').onclick=()=>nextPage(refresh)
  }finally{loading=false}
 }
 const retry=v.retryVideo
 v.retryVideo=false
 if(v.items.length){
  grid.innerHTML=v.items.map(videoCard).join('')
  showMore()
  scrollTo(0,v.y)
  if(retry)nextPage(!v.retryMore)
 }else nextPage()
}

let clipSequence=0,clipOpen=false
window.showClip=async key=>{
 const seq=++clipSequence
 if(!clipOpen)view.y=scrollY
 clipOpen=true
 ++version
 nav.hidden=true
 const fallback=[...main.querySelectorAll('.clip')].find(a=>a.getAttribute('href')==='/play/'+key)?.textContent||''
 const current=clipCache.get(key)
 main.innerHTML='<div class="clipHeading"><h2 id="clipTitle"></h2><button class="action glass" id="starVideo"></button></div><div class="row"><span class="muted" style="flex:1">长按画面 2 倍速，松开恢复</span><a class="verifyLink" href="/verify/'+encodeURIComponent(key)+'">检查原站</a></div><section id="related"></section>'
 const star=main.querySelector('#starVideo')
 if(current){
  const update=()=>{
   const active=!!savedVideos[videoId(current)]
   star.innerHTML=icon('save')+(active?'已收藏':'收藏')
   star.classList.toggle('marked',active)
   star.setAttribute('aria-pressed',String(active))
  }
  star.onclick=()=>{toggleVideo(current);update()}
  update()
 }else star.hidden=true
 const title=main.querySelector('#clipTitle'),box=main.querySelector('#related')
 title.textContent=current?.name||fallback
 scrollTo(0,0)
 try{
  const data=await api('video-detail',{id:key})
  if(seq!==clipSequence)return
  if(data.error){
   if(/VERIFY|HTTP_403/.test(data.error)){
    box.textContent='原站未返回视频详情，暂时无法获取播放地址和推荐。请检查原站。'
    return
   }
   throw Error()
  }
  title.textContent=data.title||current?.name||fallback
  if(data.related?.length){
   box.innerHTML='<h2>相关推荐</h2><div class="clips wide"></div><button class="action glass more">更多推荐</button>'
   const grid=box.querySelector('.clips'),more=box.querySelector('button')
   let shown=0
   const append=()=>{
    const batch=data.related.slice(shown,shown+6)
    grid.insertAdjacentHTML('beforeend',batch.map(videoCard).join(''))
    shown+=batch.length
    more.hidden=shown>=data.related.length
   }
   more.onclick=append
   append()
   box.addEventListener('error',e=>{if(e.target.tagName==='IMG')e.target.remove()},true)
  }
 }catch{
  if(seq!==clipSequence)return
  box.innerHTML='<button class="action glass more">重新加载推荐</button>'
  box.firstChild.onclick=()=>window.showClip(key)
 }
}
window.hideClip=()=>{
 clipOpen=false
 ++clipSequence
 render()
}
