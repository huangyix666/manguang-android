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
        button:active{background:#ffffff3a}button:disabled{opacity:.38}
        .row{display:flex;align-items:center;justify-content:space-between;gap:8px}
        input{flex:1;min-width:0;margin:0}
        output{font-size:13px;font-variant-numeric:tabular-nums;white-space:nowrap}
        #mode,.retry{color:#101116;background:var(--accent);font-weight:600}
        #close{width:44px;padding:0;display:grid;place-items:center}
        .end{display:block;margin:22px auto 0}
        .tail{padding-bottom:155px}
        @media(max-width:330px){button,select{padding:0 8px;font-size:13px}}
      </style>
      <section role="dialog" aria-label="漫画阅读器" aria-modal="true">
        <main></main>
        <header>
          <button id="close" aria-label="返回"><svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M15 5l-7 7 7 7"/></svg></button>
          <div class="info"><b></b><small></small></div>
          <select aria-label="切换章节"></select>
        </header>
        <footer>
          <div class="row"><input type="range" min="0" max="0" value="0" aria-label="阅读进度"><output></output></div>
          <div class="row"><button id="prev">上一章</button><button id="mode"></button><button id="next">下一章</button></div>
        </footer>
      </section>`;
    const $ = selector => root.querySelector(selector);
    const main = $('main'), select = $('select'), slider = $('input');
    const clamp = (n, length) => Math.max(0,Math.min(length - 1, Math.trunc(n) || 0));
    let paged = false;
    try { paged = localStorage.getItem('mg.reader.mode') === 'paged'; } catch {}
    let files = [], slots = [], controller, observer, frame, lastSaved, dragging = false;
    const oldOverflow = document.body.style.overflow;
    document.body.style.overflow = 'hidden';
    document.body.append(host);
    $('b').textContent = title;
    chapters.forEach((chapter, i) => select.add(new Option(chapter.name || '第 ' + (i+1) + ' 章', i)));
    select.hidden = chapters.length < 2;
    $('#close').onclick = window.closeReader;
    $('#prev').onclick = () => load(index-1,0);
    $('#next').onclick = () => load(index+1,0);
    select.onchange = () => load(select.selectedIndex,0);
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
      img.onload = () => {
        if (slot.isConnected && img.parentNode === slot && !paged) {
          const above = slot.getBoundingClientRect().bottom <= 0;
          const before = slot.offsetHeight;
          slot.style.aspectRatio = img.naturalWidth + '/' + img.naturalHeight;
          if (above) main.scrollTop += slot.offsetHeight - before;
        }
      };
      img.onerror = () => {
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
      select.selectedIndex = index;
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
      host.remove();
      document.body.style.overflow = oldOverflow;
      onClose?.();
    };
    load(index,page);
  };
})();
