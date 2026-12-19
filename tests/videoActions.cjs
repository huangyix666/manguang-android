const fs=require('node:fs'),vm=require('node:vm'),assert=require('node:assert/strict')
const data=new Map()
function launch(){
 const ctx={window:{},localStorage:{getItem:k=>data.get(k),setItem:(k,v)=>data.set(k,v)},toast(){}}
 vm.runInNewContext(fs.readFileSync('web/videos.js','utf8')+';this.saved=savedVideos',ctx)
 return ctx
}
const item={id:'13',type:0,name:'sample',key:'temporary',path:'/video/13/test'}
let app=launch()
app.toggleVideo(item)
app=launch()
assert.equal(app.saved['0:13'].path,item.path)
assert.equal(app.saved['0:13'].key,undefined)
app.toggleVideo({...item,type:1})
app.toggleVideo(item)
assert.deepEqual(Object.keys(launch().saved),['1:13'])
assert.notEqual(app.videoError('1:VERIFY'),app.videoError('1:HTTP_403'))
assert.equal(app.window.playerFavorite('missing',true),null)
Object.assign(app,{esc:s=>s,icon:()=>''})
app.videoCard(item)
assert.equal(app.window.playerFavorite(item.key,false),false)
assert.equal(app.window.playerFavorite(item.key,true),true)
assert.equal(launch().saved['0:13'].id,item.id)
assert.equal(app.window.playerFavorite(item.key,true),false)
const code=fs.readFileSync('android/HoldSpeed.java','utf8')
const scripts=[...code.matchAll(/site\.evaluateJavascript\((.*?),(?:result->|null\);)/gs)].map(m=>m[1].replace(/"\s*\+\s*"/g,'').slice(1,-1))
assert.equal(scripts.length,3)
const video={playbackRate:1.25,paused:false,ended:false}
const ctx={document:{querySelector:()=>video},window:{}}
vm.runInNewContext(scripts[0],ctx)
assert.equal(video.playbackRate,2)
vm.runInNewContext(scripts[1],ctx)
assert.equal(video.playbackRate,1.25)
video.paused=true
assert.equal(vm.runInNewContext(scripts[0],ctx),false)
assert.equal(video.playbackRate,1.25)
const seek=delta=>vm.runInNewContext(scripts[2].replace('"+delta+"',String(delta)),ctx)
Object.assign(video,{duration:120,currentTime:45})
seek(-12)
assert.equal(video.currentTime,33)
seek(29)
assert.equal(video.currentTime,62)
seek(-90)
assert.equal(video.currentTime,0)
video.currentTime=80
seek(90)
assert.equal(video.currentTime,120)
video.duration=Infinity
seek(-30)
assert.equal(video.currentTime,120)
console.log('Favorite persistence, error labels, speed restoration and swipe seek scripts passed')


async function retryCheck(){
 const ctx=launch()
 const node={classList:{toggle(){}},addEventListener(){},querySelector(){return node},querySelectorAll(){return []},insertAdjacentHTML(){}}
 const view={tab:6,filter:0,items:[item],page:3,retryVideo:true}
 const opened=[]
 ctx.location={assign:path=>opened.push(path)}
 let result={error:'1:VERIFY'}
 Object.assign(ctx,{view,version:1,main:node,render:()=>ctx.videoScreen(1),api:async(route,args)=>{
  assert.equal(args.page,1)
  return result
 },icon:()=>'',tabs:()=>'',round:()=>'',scrollTo(){},esc:s=>s})
 ctx.render()
 await new Promise(resolve=>setImmediate(resolve))
 assert.deepEqual(opened,['/preflight/section-0'])
 ctx.window.afterVerification()
 await new Promise(resolve=>setImmediate(resolve))
 assert.equal(opened.length,1)
 assert.equal(view.items[0],item)
 assert.equal(view.page,3)
 result={items:[{...item,id:'24'}],more:false}
 ctx.window.afterVerification()
 await new Promise(resolve=>setImmediate(resolve))
 assert.equal(view.items[0].id,'24')
 assert.equal(view.page,1)
 console.log('Verification retry preserves list until success')
}
retryCheck().catch(e=>{console.error(e);process.exitCode=1})
