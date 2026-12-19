(() => {
  'use strict';
  let active;
  window.closeReader = () => {
    if (!active) return false;
    const close = active;
    active = null;
    close();
    return true;
  };

  window.openReader = ({title, chapters, index = 0, page = 0, onProgress, onClose}) => {
    window.closeReader();
    const host = document.createElement('div');
    host.style.cssText = 'position:fixed;inset:0;z-index:2147483647;display:block;background:#08090c;';
    const root = host.attachShadow({mode:'open'});
    root.innerHTML = `
      <style>
        *{box-sizing:border-box;-webkit-tap-highlight-color:transparent}
        section{position:absolute;inset:0;color:white;font:14px/1.4 system-ui,sans-serif;user-select:none;--accent:#ff785f}
        main{height:100%;overflow:auto;overflow-x:hidden;overscroll-behavior:none;scrollbar-width:none;touch-action:pan-y pinch-zoom}
        main.paged{overflow:hidden;touch-action:pan-y pinch-zoom}
        article,.message{margin:auto;display:grid;place-items:center;position:relative;width:min(100%,900px);aspect-ratio:5/7}
        .message,.paged article{aspect-ratio:auto;width:100%;height:100%}
        .message{display:flex;justify-content:center;flex-direction:column;gap:16px;text-align:center;padding:26px}
        article:empty:after{content:attr(data-number);opacity:.4;font-variant-numeric:tabular-nums}
        .pageStatus{position:absolute;inset:0;display:grid;place-items:center;padding:24px;text-align:center;color:#ffffffc7;font-size:14px;pointer-events:none}
        .pageStatus span{padding:10px 15px;border:1px solid #ffffff18;border-radius:22px;background:#17181dcc;box-shadow:0 4px 18px #0005}
        .pageStatus.slow{color:#ffd5a0}
        img{position:absolute;inset:0;width:100%;height:100%;object-fit:contain;pointer-events:none}
        header,footer{position:absolute;left:50%;width:min(calc(100% - 24px),580px);display:flex;align-items:center;gap:8px;padding:8px;border-radius:30px;background:linear-gradient(140deg,#393941b8,#101114cb);border:1px solid #ffffff39;box-shadow:0 6px 26px #0005,inset 0 1px #ffffff30,inset 0 -1px #ffffff0c;backdrop-filter:blur(24px) saturate(155%);-webkit-backdrop-filter:blur(24px) saturate(155%);transform:translateX(-50%);transition:opacity .2s,translate .2s}
        header{top:calc(10px + env(safe-area-inset-top))}
        footer{bottom:calc(12px + env(safe-area-inset-bottom));display:block;padding:4px 14px 10px}
        section.hide :is(header,footer){opacity:0;pointer-events:none}
        .hide header{translate:0 -16px}.hide footer{translate:0 16px}
        b,small{display:block;overflow:hidden;text-overflow:ellipsis;white-space:nowrap}
        small{opacity:.74;margin-top:2px}
        .info{flex:1;min-width:0}
        button,select,input{font:inherit;color:inherit;border:0;outline-offset:2px;accent-color:var(--accent);min-height:44px}
        button,select{border-radius:24px;background:#ffffff18;padding:0 13px;cursor:pointer;white-space:nowrap}
        select{max-width:34%;text-overflow:ellipsis;background:#33343bcc}
        #chapterPicker{max-width:42%;display:flex;align-items:center;gap:7px;overflow:hidden;text-overflow:ellipsis;background:linear-gradient(135deg,#ffffff25,#ffffff0b);border:1px solid #ffffff26;font-weight:600}
        #chapterPicker span{min-width:0;overflow:hidden;text-overflow:ellipsis;white-space:nowrap}
        #chapterPicker svg{width:15px;height:15px;opacity:.7;flex:none}
        button:active{background:#ffffff3a}button:disabled{opacity:.38}
        .row{display:flex;align-items:center;justify-content:space-between;gap:8px}
        input{flex:1;min-width:0;margin:0}
        output{font-size:13px;font-variant-numeric:tabular-nums;white-space:nowrap}
        #mode,.retry{color:#101116;background:var(--accent);font-weight:600}
        #close{width:44px;padding:0;display:grid;place-items:center}
        .end{display:block;margin:22px auto 0}
        .tail{padding-bottom:155px}
        .chapterShade{position:absolute;inset:0;z-index:5;display:flex;align-items:flex-end;justify-content:center;padding:16px 12px calc(12px + env(safe-area-inset-bottom));background:#0009;backdrop-filter:blur(8px);-webkit-backdrop-filter:blur(8px);opacity:0;visibility:hidden;pointer-events:none;transition:opacity .22s,visibility .22s}
        .chapterShade.open{opacity:1;visibility:visible;pointer-events:auto}
        .chapterPanel{width:min(100%,520px);max-height:72vh;max-height:min(72dvh,680px);display:flex;flex-direction:column;overflow:hidden;border:1px solid #ffffff20;border-radius:25px 25px 18px 18px;background:linear-gradient(155deg,#272831fa,#15161dfc);box-shadow:0 24px 80px #000b,inset 0 1px #ffffff20;transform:translateY(32px);transition:transform .25s cubic-bezier(.2,.8,.2,1)}
        .open .chapterPanel{transform:translateY(0)}
        .chapterHandle{width:38px;height:4px;border-radius:9px;background:#ffffff3d;margin:10px auto 0}
        .chapterTop{display:flex;align-items:center;gap:12px;padding:14px 18px 15px;border-bottom:1px solid #ffffff12}
        .chapterHeading{min-width:0;flex:1}
        .chapterTop .eyebrow{color:var(--accent);font-size:10px;letter-spacing:1.7px;font-weight:750}
        .chapterTop h2{font-size:18px;margin:3px 0 0;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}
        .chapterCount{color:#aaaab5;font-size:12px;white-space:nowrap;margin-top:3px}
        #chapterClose{width:40px;min-height:40px;display:grid;place-items:center;padding:0;border-radius:50%;background:#ffffff10;color:#e8e8ed}
        .chapterList{overflow:auto;padding:7px 10px 12px;overscroll-behavior:contain;scrollbar-width:thin;scrollbar-color:#ffffff30 transparent}
        .chapterItem{width:100%;min-height:50px;display:flex;align-items:center;gap:11px;padding:0 12px;text-align:left;border-radius:14px;background:transparent;color:#e8e8ed}
        .chapterItem+.chapterItem{margin-top:2px}
        .chapterItem .chapterNo{width:30px;height:30px;display:grid;place-items:center;border-radius:10px;background:#ffffff0c;color:#a9aab4;font-size:11px;font-variant-numeric:tabular-nums;flex:none}
        .chapterItem .chapterName{min-width:0;overflow:hidden;text-overflow:ellipsis;white-space:nowrap;flex:1;font-size:14px}
        .chapterItem .chapterMark{width:21px;height:21px;border:1.5px solid #ffffff40;border-radius:50%;display:grid;place-items:center;color:transparent;flex:none}
        .chapterItem.current{background:linear-gradient(100deg,#ff806a22,#ff806a08);color:#ffb19f}
        .chapterItem.current .chapterNo{background:#ff806a;color:#26110d;font-weight:750}
        .chapterItem.current .chapterMark{border-color:#ff806a;background:#ff806a;color:#24100d}
        .chapterItem:active{background:#ffffff1a}
        @media(min-width:700px){.chapterShade{align-items:center}.chapterPanel{max-height:78vh;max-height:78dvh;border-radius:25px;transform:translateY(12px) scale(.98)}.open .chapterPanel{transform:none}}
        @media(max-width:330px){button,select{padding:0 8px;font-size:13px}}
      </style>
      <section role="dialog" aria-label="漫画阅读器" aria-modal="true">
        <main></main>
        <header>
          <button id="close" aria-label="返回"><svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M15 5l-7 7 7 7"/></svg></button>
          <div class="info"><b></b><small></small></div>
          <button id="chapterPicker" aria-label="选择章节" aria-haspopup="dialog"><span></span><svg viewBox="0 0 24 24" aria-hidden="true" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="m6 9 6 6 6-6"/></svg></button>
        </header>
        <footer>
          <div class="row"><input type="range" min="0" max="0" value="0" aria-label="阅读进度"><output></output></div>
          <div class="row"><button id="prev">上一章</button><button id="mode"></button><button id="next">下一章</button></div>
        </footer>
        <div class="chapterShade" role="presentation"><div class="chapterPanel" role="dialog" aria-modal="true" aria-label="选择章节"><div class="chapterHandle"></div><div class="chapterTop"><div class="chapterHeading"><div class="eyebrow">章节目录</div><h2></h2><div class="chapterCount"></div></div><button id="chapterClose" aria-label="关闭章节列表"><svg viewBox="0 0 24 24" aria-hidden="true" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round"><path d="m6 6 12 12M18 6 6 18"/></svg></button></div><div class="chapterList"></div></div></div>
      </section>`;
    const $ = selector => root.querySelector(selector);
    const main = $('main'), picker = $('#chapterPicker'), shade = $('.chapterShade'), slider = $('input');
    const clamp = (n, length) => Math.max(0,Math.min(length - 1, Math.trunc(n) || 0));
    let paged = false;
    try { paged = localStorage.getItem('mg.reader.mode') === 'paged'; } catch {}
    let files = [], slots = [], controller, observer, frame, lastSaved, dragging = false;
    const oldOverflow = document.body.style.overflow;
    document.body.style.overflow = 'hidden';
    document.body.append(host);
    $('b').textContent = title;
    picker.hidden = chapters.length < 2;
    function chapterLabel(chapter,i){return chapter.name || '第 '+(i+1)+' 章'}
    function closePicker(){shade.classList.remove('open');picker.setAttribute('aria-expanded','false');picker.focus()}
    function drawChapters(){
      const list=$('.chapterList');list.replaceChildren();
      $('.chapterTop h2').textContent=title;
      $('.chapterCount').textContent='共 '+chapters.length+' 章 · 当前第 '+(index+1)+' 章';
      chapters.forEach((chapter,i)=>{
        const item=document.createElement('button');item.className='chapterItem'+(i===index?' current':'');item.setAttribute('aria-current',i===index?'true':'false');
        const no=document.createElement('span');no.className='chapterNo';no.textContent=String(i+1).padStart(2,'0');
        const name=document.createElement('span');name.className='chapterName';name.textContent=chapterLabel(chapter,i);
        const mark=document.createElement('span');mark.className='chapterMark';mark.setAttribute('aria-hidden','true');mark.textContent='✓';
        item.append(no,name,mark);item.onclick=()=>{closePicker();load(i,0)};list.append(item)
      });
    }
    picker.setAttribute('aria-expanded','false');
    picker.onclick=()=>{drawChapters();shade.classList.add('open');picker.setAttribute('aria-expanded','true');$('.chapterItem.current')?.scrollIntoView({block:'center'})};
    window.readerBack=()=>{if(!shade.classList.contains('open'))return false;closePicker();return true};
    $('#chapterClose').onclick=closePicker;
    shade.onclick=e=>{if(e.target===shade)closePicker()};
    root.addEventListener('keydown',e=>{if(e.key==='Escape'&&shade.classList.contains('open'))closePicker()});
    $('#close').onclick = window.closeReader;
    $('#prev').onclick = () => load(index-1,0);
    $('#next').onclick = () => load(index+1,0);
    $('#mode').onclick = () => {
      paged = !paged;
      try { localStorage.setItem('mg.reader.mode',paged ? 'paged' : 'scroll'); } catch {}
      render();
    };
    function display(p) {
      $('output').textContent = (files.length ? p+1 : 0) + ' / ' + files.length;
      slider.value = p;
    }
    function save(p) {
      page = p;
      display(p);
      if (files.length && lastSaved !== index + ':' + page) {
        lastSaved = index + ':' + page;
        onProgress?.(index,page);
      }
    }
    slider.oninput = () => { dragging = true; display(+slider.value); };
    slider.onchange = () => { dragging = false; jump(+slider.value); };
    slider.onpointerup = () => { dragging = false; };
    slider.onpointercancel = () => { dragging = false; display(page); };
    function retry(container,label,fn) {
      const btn = document.createElement('button');
      btn.className = 'retry';
      btn.textContent = label;
      btn.onclick = fn;
      container.replaceChildren(btn);
    }
    function mount(slot) {
      if (slot.childElementCount) return;
      const p = +slot.dataset.number - 1;
      const img = new Image();
      img.alt = '第 ' + (p+1) + ' 页';
      img.decoding = 'async';
      const status = document.createElement('div');
      status.className = 'pageStatus';
      status.setAttribute('role','status');
      const statusText = document.createElement('span');
      statusText.textContent = '正在加载第 ' + (p+1) + ' 页…';
      status.append(statusText);
      slot.append(status);
      const slowTimer = setTimeout(() => {
        if (img.parentNode === slot && slot.isConnected) {
          status.classList.add('slow');
          statusText.textContent = '图片仍在加载，网络可能较慢…';
        }
      }, 6000);
      img.onload = () => {
        clearTimeout(slowTimer);
        status.remove();
        if (slot.isConnected && img.parentNode === slot && !paged) {
          const above = slot.getBoundingClientRect().bottom <= 0;
          const before = slot.offsetHeight;
          slot.style.aspectRatio = img.naturalWidth + '/' + img.naturalHeight;
          if (above) main.scrollTop += slot.offsetHeight - before;
        }
      };
      img.onerror = () => {
        clearTimeout(slowTimer);
        if (img.parentNode === slot) retry(slot,'第 ' + (p+1) + ' 页加载失败 · 重试', () => {
          slot.replaceChildren();
          mount(slot);
        });
      };
      slot.append(img);
      img.src = '/api/page?id=' + encodeURIComponent(chapters[index].id) + '&file=' + encodeURIComponent(files[p]);
    }
    function release(slot) {
      const img = slot.querySelector('img');
      if (img) {
        img.onload = img.onerror = null;
        img.removeAttribute('src');
        img.remove();
      }
      slot.querySelector('.pageStatus')?.remove();
    }
    function clear() {
      observer?.disconnect();
      cancelAnimationFrame(frame);
      frame = 0;
      main.querySelectorAll('article').forEach(release);
      main.replaceChildren();
      slots = [];
    }
    function makeSlot(p) {
      const slot = document.createElement('article');
      slot.dataset.number = p+1;
      return slot;
    }
    function jump(p) {
      if (!files.length) return;
      p = clamp(p,files.length);
      if (paged) {
        clear();
        const slot = makeSlot(p);
        main.append(slot);
        mount(slot);
        if (p === files.length-1 && index === chapters.length-1) {
          slot.setAttribute('aria-label','最后一页');
        }
      } else {
        main.scrollTop = slots[p].offsetTop;
        mount(slots[p]);
      }
      save(p);
    }
    function render() {
      clear();
      main.classList.toggle('paged',paged);
      main.style.overflowAnchor = 'none';
      $('#mode').textContent = paged ? '切换滚动' : '切换翻页';
      if (!paged) {
        observer = new IntersectionObserver(entries => {
          for (const {target,isIntersecting} of entries) {
            if (target.isConnected) isIntersecting ? mount(target) : release(target);
          }
        }, {root: main,rootMargin:'100% 0px'});
        const fragment = document.createDocumentFragment();
        slots = files.map((_,p) => {
          const slot = makeSlot(p);
          fragment.append(slot);
          observer.observe(slot);
          return slot;
        });
        const tail = document.createElement('div');
        tail.className = 'tail';
        const end = document.createElement('button');
        end.className = 'end';
        end.textContent = index+1 < chapters.length ? '继续下一章' : '已读完 · 返回';
        end.onclick = index+1 < chapters.length ? () => load(index+1,0) : window.closeReader;
        tail.append(end);
        fragment.append(tail);
        main.append(fragment);
      }
      jump(page);
    }
    main.onscroll = () => {
      if (frame || paged || !slots.length) return;
      frame = requestAnimationFrame(() => {
        frame = 0;
        if (dragging || paged || !slots.length) return;
        let lo = 0, hi = slots.length;
        const y = main.scrollTop + main.clientHeight * .34;
        while (lo+1 < hi) {
          const mid = (lo+hi) >> 1;
          if (slots[mid].offsetTop <= y) lo = mid;
          else hi = mid;
        }
        if (main.scrollTop + main.clientHeight >= main.scrollHeight - 2) lo = slots.length-1;
        save(lo);
      });
    };
    async function load(i,p) {
      controller?.abort();
      controller = new AbortController();
      const {signal} = controller;
      clear();
      dragging = false;
      files = [];
      index = clamp(i,chapters.length);
      $('#chapterPicker span').textContent=chapterLabel(chapters[index],index);
      $('small').textContent = chapters[index]?.name || '第 ' + (index+1) + ' 章';
      $('#prev').disabled = !index;
      $('#next').disabled = index+1 >= chapters.length;
      $('#mode').disabled = slider.disabled = true;
      $('#mode').textContent = paged ? '切换滚动' : '切换翻页';
      display(0);
      $('section').classList.remove('hide');
      const message = document.createElement('div');
      message.className = 'message';
      message.textContent = '正在加载章节…';
      main.append(message);
      try {
        const response = await fetch('/api/chapter?id=' + encodeURIComponent(chapters[index].id),{signal});
        if (!response.ok) throw Error();
        const data = await response.json();
        if (signal.aborted) return;
        if (!Array.isArray(data.images) || !data.images.length) throw Error();
        files = data.images;
      } catch {
        if (!signal.aborted) retry(message,'章节加载失败 · 重试',() => load(i,p));
        return;
      }
      page = clamp(p, files.length);
      slider.max = files.length-1;
      slider.disabled = files.length < 2;
      $('#mode').disabled = false;
      render();
    }
    function turn(step) {
      if (!files.length) return;
      const p = page+step;
      if (p >= 0 && p < files.length) jump(p);
      else if (index+step >= 0 && index+step < chapters.length) load(index+step,step<0 ? Number.MAX_SAFE_INTEGER : 0);
      else $('section').classList.remove('hide');
    }
    let start, suppressUntil = 0;
    main.ontouchstart = e => { start = e.touches.length === 1 ? e.touches[0] : null; };
    main.ontouchend = e => {
      if (!paged || !start || e.touches.length) return;
      const end = e.changedTouches[0], dx = end.clientX-start.clientX;
      if (Math.abs(dx) > Math.max(38,Math.abs(end.clientY-start.clientY)*1.4)) {
        suppressUntil = performance.now()+320;
        turn(dx < 0 ? 1 : -1);
      }
      start = null;
    };
    main.onclick = e => {
      if (e.target.closest('button') || !files.length || performance.now() < suppressUntil) return;
      const x = e.clientX/main.clientWidth;
      if (paged && (x < .3 || x > .7)) turn(x < .3 ? -1 : 1);
      else $('section').classList.toggle('hide');
    };
    function resize() { if (!paged && slots.length) jump(page); }
    window.addEventListener('resize',resize);
    active = () => {
      controller?.abort();
      clear();
      window.removeEventListener('resize',resize);
      window.readerBack=null;
      host.remove();
      document.body.style.overflow = oldOverflow;
      onClose?.();
    };
    load(index,page);
  };
})();
