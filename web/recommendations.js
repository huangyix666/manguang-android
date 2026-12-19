(()=>{
 const rows=[],seen=new Set()
 for(const box of document.querySelectorAll('#related_videos,#related_movies,#related-videos,#related-movies,.related-videos,.related-movies,.related_videos,.related_movies')){
  for(const link of box.querySelectorAll('a[href]')){
   const path=link.getAttribute('href'),m=path.match(/^\/(video|video_cosav|movie)\/([\w-]{1,80})(?:\/|$)/)
   if(!m||seen.has(m[2])||path.length>1800)continue
   const img=link.querySelector('img')||link.parentElement.querySelector('img')
   const name=img?.title||img?.alt||link.title
   if(!name)continue
   const poster=img?.dataset.original||img?.dataset.src||img?.src||''
   rows.push({type:['video','video_cosav','movie'].indexOf(m[1]),id:m[2],path,name:name.slice(0,300),posterUrl:poster.slice(0,2048)})
   seen.add(m[2])
   if(rows.length===36)return rows
  }
 }
 return rows
})()
