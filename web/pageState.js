(()=>{
 if(document.readyState==='loading')return 'waiting'
 const visible=el=>el.getBoundingClientRect().height>0&&getComputedStyle(el).visibility!=='hidden'
 const gated=[...document.querySelectorAll('[role="dialog"],.modal,.popup,button,a,iframe[src*="challenges.cloudflare.com"]')].some(el=>
  visible(el)&&(el.tagName==='IFRAME'||/我.{0,8}(满|滿)\s*18|未满18|未滿18|年齡驗證|年龄验证/.test(el.textContent)||
  (el.matches('[role="dialog"],.modal,.popup')&&/登入|登录|验证|驗證|18歲|18岁/.test(el.textContent))))
 if(gated||document.querySelector('#challenge-form,#challenge-running,#cf-challenge-running')||
    /正在进行安全验证|正在進行安全驗證|just a moment|checking your browser/i.test(document.title+' '+(document.body?.innerText||'').slice(0,300)))return 'verify'
 const routes=['video','video_cosav','movie']
 const section=['videos','videos_cosav','movies'].indexOf(location.pathname.split('/')[1])
 if(section>=0)return 'section-'+section
 const type=routes.indexOf(location.pathname.split('/')[1])
 if(type<0||!document.querySelector('video#vplayer,video#vplayer_html5_api,#vplayer video,.video-js video'))return 'waiting'
 return 'player'
})()
