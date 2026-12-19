const fs=require('node:fs'),vm=require('node:vm'),assert=require('node:assert/strict')

const observers=[]
class Observer{
 constructor(callback,options){this.callback=callback;this.options=options;this.targets=[];this.disconnected=false;observers.push(this)}
 observe(target){this.targets.push(target)}
 disconnect(){this.disconnected=true}
 trigger(){this.callback([{isIntersecting:true}])}
}
class Element{
 constructor(){this._html='';this.classList={toggle(){},add(){},remove(){}};this.style={setProperty(){}};this.listeners={}}
 set innerHTML(value){this._html=value;this.firstChild=value.includes('<button')?{onclick:null}:null}
 get innerHTML(){return this._html}
 addEventListener(name,handler){this.listeners[name]=handler}
 querySelector(name){
  if(name==='.pullStatus')return bar
  if(name==='span')return label
  if(name==='button')return this.firstChild
  return null
 }
 querySelectorAll(){return []}
 insertAdjacentHTML(where,value){this._html+=value}
}
const label=new Element(),bar=new Element(),input={value:'',},form=new Element(),grid=new Element(),tail=new Element(),pull=new Element()
const main=new Element()
main.querySelector=selector=>({input,form,'.clips':grid,'#videoTail':tail,'.videoPull':pull,'#resetVideo':null}[selector]??null)
const data=new Map()
const view={tab:6,filter:0,q:'',items:[],page:0,y:0,more:false}
const ctx={
 window:{},IntersectionObserver:Observer,localStorage:{getItem:key=>data.get(key),setItem:(key,value)=>data.set(key,value)},
 main,nav:{hidden:false,style:{setProperty(){}}},view,version:1,
 api:async(route,args)=>{
  assert.equal(route,'videos')
  ctx.pages.push(args.page)
  return args.page===1?{items:[{type:0,id:'1',name:'one',key:'k1'}],more:true}:
   {items:[{type:0,id:'2',name:'two',key:'k2'}],more:false}
 },pages:[],icon:()=>'',tabs:()=>'',scrollTo(){},esc:value=>String(value),labels:[],shelfSections:[]
}
vm.runInNewContext(fs.readFileSync('web/videos.js','utf8'),ctx)
ctx.videoScreen(1)

async function check(){
 await new Promise(resolve=>setImmediate(resolve))
 assert.deepEqual(ctx.pages,[1])
 assert.equal(view.items.length,1)
 assert.equal(tail.innerHTML.includes('加载更多'),false,'manual load-more button is removed')
 assert.equal(observers.length,1)
 assert.equal(observers[0].options.rootMargin,'320px 0px')
 observers[0].trigger()
 observers[0].trigger()
 await new Promise(resolve=>setImmediate(resolve))
 assert.deepEqual(ctx.pages,[1,2],'intersection loads one next page and ignores duplicate notifications')
 assert.equal(view.items.length,2)
 assert.equal(view.page,2)
 assert.equal(view.more,false)
 assert.equal(tail.innerHTML,'')
 console.log('Video list auto-loads one next page near the bottom without a manual load-more button')
}
check().catch(error=>{console.error(error);process.exitCode=1})
