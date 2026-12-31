// Main document only. Reapplying settings must never stack wrappers.
function pageGuard(host, ads, strict) {
  if (location.hostname.toLowerCase().replace(/\.$/, '') !== host || !host) return;
  const key = Symbol.for('reddy.page.guard.1');
  if (typeof window[key] === 'function') window[key]();
  if (!ads && !strict) return;
  const restore = [];
  window[key] = () => {
    for (const undo of restore) undo();
    delete window[key];
  };
  function wrap(object, name, make) {
    if (!object) return;
    const desc = Object.getOwnPropertyDescriptor(object, name);
    if (!desc?.configurable || typeof desc.value !== 'function') return;
    const value = make(desc.value);
    Object.defineProperty(object, name, {...desc, value});
    restore.push(() => {
      if (object[name] === value) Object.defineProperty(object, name, desc);
    });
  }
  if (ads) {
    // A gesture on Play is not permission to open an unrelated advertiser.
    // Native anchor navigation is unchanged. Scripted new windows require
    // a matching trusted link, or a same-origin gesture outside Strict.
    let link = '';
    const capture = event => {
      link = event.isTrusted ? event.target?.closest?.('a[href]')?.href || '' : '';
      setTimeout(() => { link = ''; }, 0);
    };
    window.addEventListener('click', capture, true);
    restore.push(() => window.removeEventListener('click', capture, true));
    wrap(window, 'open', original => function(url, target, ...rest) {
      let to;
      try { to = new URL(url || 'about:blank', location.href); } catch { return null; }
      if (!/^https?:$/.test(to.protocol) || navigator.userActivation?.isActive === false ||
          (to.href !== link && (strict || to.origin !== location.origin))) return null;
      link = '';
      return original.call(window, to.href, target, ...rest);
    });
    const stopSynthetic = event => {
      const anchor = event.target?.closest?.('a[href]');
      if (!anchor) return;
      if (anchor.hasAttribute('download') && anchor.origin === location.origin) return;
      if (event.isTrusted) {
        if (anchor.origin === location.origin || !event.detail) return;
        // A transparent full-window anchor over the player steals real taps.
        const box = anchor.getBoundingClientRect();
        if (box.width >= innerWidth * .8 && box.height >= innerHeight * .7 &&
            Number(getComputedStyle(anchor).opacity) < .1) {
          link = '';
          event.preventDefault();
          event.stopImmediatePropagation();
        }
        return;
      }
      if (anchor.origin !== location.origin &&
          (anchor.hasAttribute('download') || !['', '_self', '_parent', '_top'].includes((anchor.target || '').toLowerCase())))
        event.preventDefault();
    };
    window.addEventListener('click', stopSynthetic, true);
    restore.push(() => window.removeEventListener('click', stopSynthetic, true));
  }
  if (!strict) return;
  for (const api of [window.WebGLRenderingContext, window.WebGL2RenderingContext]) {
    wrap(api?.prototype, 'getExtension', original => function(name) {
      if (String(name).toLowerCase() === 'webgl_debug_renderer_info') return null;
      return original.apply(this, arguments);
    });
  }
  // Leave drawing intact. Permit user-initiated canvas exports.
  for (const name of ['toDataURL', 'toBlob']) {
    wrap(window.HTMLCanvasElement?.prototype, name, original => function() {
      if (!navigator.userActivation?.isActive)
        throw new DOMException('Canvas export restricted by Strict mode', 'SecurityError');
      return original.apply(this, arguments);
    });
  }
  // Require TURN for new calls in Strict. Sites without a relay may need a pause.
  for (const name of ['RTCPeerConnection', 'webkitRTCPeerConnection']) {
    wrap(window, name, Original => new Proxy(Original, {
      construct(type, args, ctor) {
        return Reflect.construct(type, [{...args[0], iceTransportPolicy:'relay'}, ...args.slice(1)], ctor);
      }
    }));
  }
}
