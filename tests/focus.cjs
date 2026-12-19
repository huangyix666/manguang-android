const assert=require('node:assert/strict'),vm=require('node:vm'),fs=require('node:fs')
function node(tagName,parentElement){
 const n={tagName,parentElement,children:[],controls:false,hasAttribute(){return false},getAttribute(){return null},removeAttribute(k){if(k==="style")this.style={};else delete this[k]},style:{setProperty(k,v){this[k]=v}},setAttribute(k,v){this[k]=v}}
 if(parentElement)parentElement.children.push(n)
 return n
}
const html=node('HTML'),body=node('BODY',html),ad=node('DIV',body),player=node('DIV',body),video=node('VIDEO',player),banner=node('IMG',player)
const ctx={window:{},document:{documentElement:html,body,querySelector:()=>video,querySelectorAll:()=>[]},MutationObserver:class{observe(){} disconnect(){}}}
const run=()=>vm.runInNewContext(fs.readFileSync('web/focus.js','utf8'),ctx)
assert.equal(run(),true)
assert.equal(video.controls,true)
assert.equal(video.style.visibility,'visible')
assert.equal(banner.style.display,'none')
assert.equal(ad.style.display,'none')
ctx.window.__mgControls(false)
assert.equal(video.controls,false)
ctx.window.__mgControls(true)
assert.equal(video.controls,true)
ctx.window.__mgExitWide()
assert.equal(video.controls,false)
assert.equal(banner.style.display,undefined)
assert.equal(video.style.position,undefined)
ctx.document.querySelectorAll=()=>[{textContent:'登录',getBoundingClientRect:()=>({height:10})}]
assert.equal(run(),false)
ctx.document.querySelector=()=>null
assert.equal(run(),false)
console.log('Player isolation cases passed')
