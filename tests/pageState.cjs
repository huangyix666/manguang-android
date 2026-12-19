const assert=require('node:assert/strict'),vm=require('node:vm'),fs=require('node:fs')
const read=name=>fs.readFileSync('web/'+name+'.js','utf8')
const doc={title:'',body:{innerText:''},querySelectorAll:()=>[],querySelector:()=>({})}
const context={document:doc,location:{pathname:'/video/42'},getComputedStyle:()=>({visibility:'visible'})}
const check=()=>vm.runInNewContext(read('pageState'),context)
assert.equal(check(),'verify')
doc.querySelector=s=>s.startsWith('#challenge')?null:{querySelector:()=>true}
assert.equal(check(),'player')
doc.querySelectorAll=()=>[{getBoundingClientRect:()=>({height:30}),textContent:'我保证我已满18岁！'}]
assert.equal(check(),'verify')
doc.querySelectorAll=()=>[]
context.location.pathname='/videos/cartoon'
assert.equal(check(),'section-0')
context.location.pathname='/videos_cosav'
assert.equal(check(),'section-1')
context.location.pathname='/movies'
assert.equal(check(),'section-2')
context.location.pathname='/'
assert.equal(check(),'waiting')
doc.querySelectorAll=()=>[{querySelectorAll:()=>['/video/42','/video/42','https://example.org/video/43','/album/1'].map(path=>({
 getAttribute:()=>path,querySelector:()=>({alt:'test',dataset:{}})
}))}]
const rows=vm.runInNewContext(read('recommendations'),context)
assert.equal(rows.length,1)
assert.equal(rows[0].id,'42')
console.log('Challenge, age prompt, list, detail and recommendation checks passed')
