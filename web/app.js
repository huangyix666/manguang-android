'use strict'
const main=document.querySelector('main'),nav=document.querySelector('nav')
const paths={
 video:'M3 6Q3 4 5 4H19Q21 4 21 6V18Q21 20 19 20H5Q3 20 3 18Z M10 8L16 12L10 16Z',
 play:'M7 4L20 12L7 20Z',
 logo:'M3 4Q8 3 12 7Q16 3 21 4V18Q16 17 12 21Q8 17 3 18Z M12 7V21',
 home:'M3 10L12 3L21 10V19Q21 21 19 21H15V14H9V21H5Q3 21 3 19Z',
 grid:'M3 3H10V10H3Z M14 3H21V10H14Z M3 14H10V21H3Z M14 14H21V21H14Z',
 chart:'M4 20V11H9V20Z M9 20V4H15V20Z M15 20V8H20V20Z',
 shelf:'M4 4V20M9 4V20M14 5L20 20',
 search:'M10 2A8 8 0 1 0 10 18A8 8 0 1 0 10 2M16 16L22 22',
 time:'M3 10A9 9 0 1 1 4 17M3 4V10H9M12 7V12L16 14',
 next:'M9 5L16 12L9 19',back:'M15 5L8 12L15 19',
 refresh:'M20 10A8 8 0 1 0 19 17M20 4V10H14',
 save:'M6 3H18V21L12 17L6 21Z'
}
const icon=k=>'<svg viewBox="0 0 24 24" aria-hidden="true"><path d="'+paths[k]+'"/></svg>'
const esc=x=>String(x??'').replaceAll('&','&amp;').replaceAll('<','&lt;').replaceAll('>','&gt;').replaceAll('"','&quot;')
const round=(k,label)=>'<button class="round glass" data-do="'+k+'" aria-label="'+label+'">'+icon(k)+'</button>'
const shelfSections=['漫画收藏','阅读历史','视频收藏']
const labels=['首页','分类','排行','书架']
const tabIds=[0,1,6,2,3]
nav.innerHTML=['home','grid','video','chart','shelf'].map((k,i)=>'<button data-tab="'+tabIds[i]+'">'+icon(k)+(tabIds[i]===6?'视频':labels[tabIds[i]])+'</button>').join('')
const tabs=(arr,index,key='filter')=>'<div class="tabs">'+arr.map((t,i)=>'<button data-'+key+'="'+i+'" class="'+(i===index?'active':'')+'">'+esc(t)+'</button>').join('')+'</div>'
const load=k=>JSON.parse(localStorage.getItem(k)||'{}')
const saved=load('saved'),recent=load('recent')
let timer,listLoading=false,lastNavTab=-1,lastNavAt=0
function isNavDoubleTap(tab,now=performance.now()){
 const matched=lastNavTab===tab&&now-lastNavAt<=420
 lastNavTab=matched?-1:tab
 lastNavAt=now
 return matched
}
function toast(text){
 const t=document.querySelector('#toast');t.textContent=text
 clearTimeout(timer);timer=setTimeout(()=>t.textContent='',1800)
}
function store(k,v){
 try{localStorage.setItem(k,JSON.stringify(v))}catch{toast('本机存储已满，无法保存')}
}
const state=tab=>({tab,filter:0,order:0,items:[],page:0,y:0})
const roots=labels.map((_,i)=>state(i))
let view=roots[0],stack=[],version=0,categories=[],album,chapters
const sorted=obj=>Object.values(obj).sort((a,b)=>b.ts-a.ts)
function move(next,push=true){
 view.y=scrollY
 if(push)stack.push(view)
 view=next;render()
}
window.goBack=()=>{
 if(window.readerBack?.())return true
 if(window.closeReader())return true
 if(stack.length)move(stack.pop(),false)
 else if(view.tab!==0)move(roots[0],false)
 else return false
 return true
}
async function api(route,params={}){
 const resp=await fetch('/api/'+route+'?'+new URLSearchParams(params))
 if(!resp.ok)throw Error('接口暂时不可用')
 return resp.json()
}
const author=b=>esc([b.author].flat().filter(Boolean).join(' / ')||b.category?.title||'作者未标注')
const cover=(b,hero=false)=>'<img '+(hero?'':'class="cover" loading="lazy"')+' alt="" src="/api/cover?id='+Number(b.id)+'">'
const card=b=>'<button class="card" data-id="'+Number(b.id)+'">'+cover(b)+'<b>'+esc(b.name)+'</b><small>'+author(b)+'</small></button>'
const head=(title,back=false)=>'<header>'+(back?round('back','返回'):'')+'<h1>'+(!back&&view.tab===0?icon('logo'):'')+title+'</h1>'+(!back?round('time','阅读历史'):'')+round('search','搜索')+'</header>'
function failure(el,msg='加载失败，请检查网络'){
 el.innerHTML='<div class="center">'+msg+'<button data-do="refresh" class="action glass">'+icon('refresh')+'重新加载</button></div>'
}
function listing(){
 const v=view,box=main.querySelector('#results')
 if(v.tab===3)v.items=sorted(v.filter?recent:saved)
 if(!v.items.length){
  box.innerHTML='<div class="center">'+(v.tab===3?(v.filter?'读过的漫画会保存在这里':'在漫画详情页点收藏，加入你的书架'):'没有找到相关漫画')+'</div>';return
 }
 let list=v.items,html=''
 if(v.tab===0){
  const b=list[0]
  html='<button class="hero" data-id="'+Number(b.id)+'">'+cover(b,true)+'<span class="glass">'+['今日人气','最新上架','随机发现'][v.filter]+'</span><span style="min-width:0;flex:1"><b>'+esc(b.name)+'</b><small>'+author(b)+'</small></span><span class="round hot">'+icon('next')+'</span></button><h2>'+['人气精选','最新更新','发现更多'][v.filter]+'<small><button data-do="refresh" class="row">'+icon('refresh')+'刷新</button></small></h2>'
  list=list.slice(1)
 }
 if(v.tab===4)html+='<h2>搜索结果<small>共 '+Number(v.total||list.length)+' 条</small></h2>'
 box.innerHTML=html+'<div class="grid">'+list.map(card).join('')+'</div><div id="tail"></div>'
 moreButton()
}
function moreButton(){
 const tail=document.querySelector('#tail')
 if(tail)tail.innerHTML=view.more?'<button class="more glass action" data-do="more">加载更多</button>':''
}
async function fetchList(token,refresh=false){
 const v=view,p=refresh?1:v.page+1
 listLoading=true
 const el=main.querySelector(p===1?'#results':'#tail')
 if(!refresh)el.innerHTML='<div class="center">正在加载…</div>'
 try{
  let data
  if(v.tab===0&&v.filter===1)data=await api('latest',{page:p-1})
  else if(v.tab===0&&v.filter===2)data=await api('random_recommend')
  else if(v.tab===4)data=await api('search',{search_query:v.q,main_tag:0,o:'mr',page:p,t:'a'})
  else data=await api('categories/filter',{page:p,c:v.tab===1?categories[v.filter].slug||'0':'0',order:'',o:v.tab===2?['mv_t','mv_w','mv_m','mv'][v.filter]:v.tab===1?['mr','mv','tf','mp'][v.order]:'mv_t'})
  if(token!==version)return
  if(data.redirect_aid){move({...state(5),id:String(data.redirect_aid)},false);return}
  const rows=Array.isArray(data)?data:data.content
  if(!Array.isArray(rows))throw Error()
  if(refresh){v.items=[];v.page=0;v.y=0;scrollTo(0,0)}
  const ids=new Set(v.items.map(x=>String(x.id)))
  const fresh=rows.filter(b=>b&&/^\d+$/.test(b.id)&&!ids.has(String(b.id))&&ids.add(String(b.id)))
  v.items.push(...fresh);v.total=data.total;v.page=p
  v.more=!!fresh.length&&!(v.tab===0&&v.filter===2)&&(data.total?v.items.length<Number(data.total):rows.length>=80)
  if(p===1)listing()
  else{main.querySelector('.grid').insertAdjacentHTML('beforeend',fresh.map(card).join(''));moreButton()}
 }catch{if(token===version){
  if(refresh){toast('刷新失败，保留当前列表');listing();scrollTo(0,v.y)}
  else failure(el)
 }}finally{listLoading=false}
}
async function render(){
 const token=++version,v=view
 scrollTo(0,0)
 nav.hidden=!tabIds.includes(v.tab)
 nav.style.setProperty('--i',tabIds.indexOf(v.tab))
 Array.from(nav.children).forEach((b,i)=>b.classList.toggle('active',tabIds[i]===v.tab))
 if(v.tab===6||(v.tab===3&&v.filter===2))return videoScreen(token)
 if(v.tab===5)return detail(token)
 if(v.tab===4){
  main.innerHTML='<header>'+round('back','返回')+'<form class="glass">'+icon('search')+'<input type="search" placeholder="搜漫画、作者、标签或编号" maxlength="100" value="'+esc(v.q)+'"><button class="action">搜索</button></form></header><div id="results"></div>'
  main.querySelector('form').onsubmit=e=>{e.preventDefault();search(main.querySelector('input').value)}
  if(!v.q){
   main.querySelector('input').focus()
   try{
    const tags=await api('hot_tags')
    if(version===token)main.querySelector('#results').innerHTML='<h2>热门标签</h2>'+tagList(tags)
   }catch{if(version===token)failure(main.querySelector('#results'),'热门标签加载失败，仍可搜索')}
   return
  }
 }else{
  main.innerHTML='<div class="pullStatus" role="status"><div class="glass">'+icon('refresh')+'<span></span></div></div>'+head(v.tab===0?'漫光':labels[v.tab])+'<div id="filters"></div><div id="results"></div>'
  if(v.tab===1&&!categories.length){
   try{
    const data=await api('categories')
    if(version!==token)return
    categories=[{name:'全部',slug:'0'},...data.categories.filter(x=>x.slug&&x.name)]
   }catch{return version===token&&failure(main.querySelector('#results'),'分类加载失败')}
  }
  const options=[['精选','最新','随机'],categories.map(c=>c.name),['日榜','周榜','月榜','总榜'],shelfSections]
  main.querySelector('#filters').innerHTML=tabs(options[v.tab],v.filter)+(v.tab===1?tabs(['最新','浏览','点赞','图片数'],v.order,'order'):'')
  main.querySelectorAll('.tabs .active').forEach(b=>b.parentElement.scrollLeft=b.offsetLeft-35)
  bindPullRefresh(main,()=>listLoading,()=>fetchList(token,true))
 }
 if(v.tab===3||v.page){listing();scrollTo(0,v.y)}
 else await fetchList(token)
}
function search(q){
 q=q.trim()
 if(!q)return
 move({...state(4),q},false)
}
const tagList=tags=>'<div class="tags">'+tags.map(t=>'<button data-tag="'+esc(t)+'"># '+esc(t)+'</button>').join('')+'</div>'
const snapshot=()=>({id:album.id,name:album.name,author:album.author,ts:Date.now()})
function detailButtons(){
 const progress=recent[album.id]
 document.querySelector('#actions').innerHTML='<button data-do="read" class="hot action" style="flex:1">'+icon('logo')+(progress?'继续阅读 · 第 '+(progress.page+1)+' 页':'开始阅读')+'</button><button data-do="save" class="glass action">'+icon('save')+(saved[album.id]?'已收藏':'收藏')+'</button>'
}
async function detail(token){
 main.innerHTML=head('漫画详情',true)+'<section class="center">正在获取详情…</section>'
 try{
  const a=view.data||await api('album',{id:view.id})
  if(version!==token)return
  if(!a.name||!a.id)throw Error()
  album=view.data=a
  chapters=a.series?.length?[...a.series].sort((x,y)=>x.sort-y.sort):[{id:a.id,name:'全一话'}]
  main.innerHTML=head('漫画详情',true)+'<div class="row info">'+cover(a)+'<div><h2>'+esc(a.name)+'</h2><p>'+author(a)+'</p><p class="muted">'+Number(a.total_photos)+' 页 · '+Number(a.likes||0)+' 赞</p></div></div>'+tagList(a.tags||[])+'<div id="actions" class="row"></div><h2>章节目录<small>共 '+chapters.length+' 话</small></h2>'+chapters.map((c,i)=>'<button class="chapter" data-read="'+i+'">'+(i+1)+'　'+esc(c.name||'第 '+(i+1)+' 话')+icon('next')+'</button>').join('')+(a.description?'<h2>简介</h2><p class="desc">'+esc(a.description)+'</p>':'')+(a.related_list?.length?'<h2>相关推荐</h2><div class="grid">'+a.related_list.map(card).join('')+'</div>':'')
  detailButtons();scrollTo(0,view.y)
 }catch{if(token===version)failure(main.querySelector('section')||main,'暂时无法获取这部漫画，可能已下架或网络异常')}
}
function read(index){
 const b=snapshot(),last=recent[b.id]
 const pos=chapters.findIndex(c=>String(c.id)===String(last?.chapter))
 window.openReader({title:b.name,chapters,index:index??Math.max(0,pos),page:index==null&&pos>=0?last.page:0,
 onProgress:(i,page)=>{
  recent[b.id]={...b,ts:Date.now(),chapter:chapters[i].id,page}
  for(const old of sorted(recent).slice(200))delete recent[old.id]
  store('recent',recent)
 },onClose:detailButtons})
}
document.addEventListener('click',e=>{
 const b=e.target.closest('button')
 if(!b)return
 const d=b.dataset
 if(d.tab==null)lastNavTab=-1
 if(d.tab!=null){
  const tab=+d.tab
  if(isNavDoubleTap(tab)){
   view.y=0
   scrollTo({top:0,behavior:'smooth'})
   return
  }
  stack=[];move(tab===6?state(6):roots[tab],false);return
 }
 if(d.id)return move({...state(5),id:d.id})
 if(d.tag)return move({...state(4),q:d.tag},view.tab!==4)
 if(d.read!=null)return read(+d.read)
 if(d.do==='refresh')return fetchList(version,true)
 if(d.filter!=null||d.order!=null){
  Object.assign(view,{items:[],page:0,y:0,data:null,order:+(d.order??view.order),filter:+(d.filter??view.filter)})
  return render()
 }
 switch(d.do){
 case 'search':return move(state(4))
 case 'time':return move({...state(3),filter:1})
 case 'back':return goBack()
 case 'more':return fetchList(version)
 case 'read':return read()
 case 'save':
  if(saved[album.id])delete saved[album.id]
  else saved[album.id]=snapshot()
  store('saved',saved);detailButtons();toast(saved[album.id]?'已加入书架':'已移出书架')
 }
})
render()
