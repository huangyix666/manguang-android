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
const code=fs.readFileSync('android/HoldSpeed.java','utf8')
const scripts=[...code.matchAll(/site\.evaluateJavascript\((.*?),(?:result->|null\);)/gs)].map(m=>m[1].replace(/"\s*\+\s*"/g,'').slice(1,-1))
assert.equal(scripts.length,2)
const video={playbackRate:1.25,paused:false,ended:false}
const ctx={document:{querySelector:()=>video},window:{}}
vm.runInNewContext(scripts[0],ctx)
assert.equal(video.playbackRate,2)
vm.runInNewContext(scripts[1],ctx)
assert.equal(video.playbackRate,1.25)
console.log('Favorite persistence, error labels and speed scripts passed')

