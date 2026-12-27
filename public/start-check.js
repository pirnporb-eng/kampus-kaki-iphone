// Finds out why the app stays empty, and says so on the page. An empty page helps nobody.
(() => {
  const DRAW_CALLS = ['drawArrays', 'drawElements', 'drawArraysInstanced', 'drawElementsInstanced'];
  const RELOAD_NOTE = 'lastReload';
  const canvases = new WeakSet();
  let screen = null; // the WebGL part of the canvas that the app draws on
  let draws = 0;
  let hasPicture = false;

  function show(text) {
    let box = document.getElementById('loading');
    if (!box) {
      box = document.createElement('div');
      box.id = 'loading';
      document.body.append(box);
    }
    box.textContent = text;
  }

  addEventListener('error', (event) => { if (!hasPicture) show('Kampus Kaki could not start. ' + (event.error ?? event.message)); });
  addEventListener('unhandledrejection', (event) => { if (!hasPicture) show('Kampus Kaki could not start. ' + event.reason); });

  const getContext = HTMLCanvasElement.prototype.getContext;
  HTMLCanvasElement.prototype.getContext = function (type, ...rest) {
    const context = getContext.call(this, type, ...rest);
    if (type === 'webgl2' && context && !canvases.has(this)) {
      canvases.add(this);
      screen ??= context;
      for (const name of DRAW_CALLS) {
        const draw = context[name];
        context[name] = function (...values) { draws++; screen = this; return draw.apply(this, values); };
      }
      // An iPhone can take the drawing memory away while the app is in the background. Then only a new start helps.
      this.addEventListener('webglcontextlost', () => {
        const last = Number(sessionStorage.getItem(RELOAD_NOTE));
        if (Date.now() - last < 10000) return show('This phone has no memory left to draw Kampus Kaki. Close other apps and try again.');
        sessionStorage.setItem(RELOAD_NOTE, Date.now());
        location.reload();
      });
    }
    return context;
  };

  /** True when some points on the canvas have different colours. */
  function isPicture(gl) {
    const oldFrame = gl.getParameter(gl.READ_FRAMEBUFFER_BINDING);
    const oldBuffer = gl.getParameter(gl.PIXEL_PACK_BUFFER_BINDING);
    gl.bindFramebuffer(gl.READ_FRAMEBUFFER, null);
    gl.bindBuffer(gl.PIXEL_PACK_BUFFER, null);
    const colours = new Set();
    const line = new Uint8Array(gl.drawingBufferWidth * 4);
    for (let i = 1; i < 12; i++) {
      gl.readPixels(0, Math.floor(gl.drawingBufferHeight * i / 12), gl.drawingBufferWidth, 1, gl.RGBA, gl.UNSIGNED_BYTE, line);
      for (let x = 0; x < line.length; x += 16) colours.add(line[x] + ',' + line[x + 1] + ',' + line[x + 2]);
    }
    gl.bindFramebuffer(gl.READ_FRAMEBUFFER, oldFrame);
    gl.bindBuffer(gl.PIXEL_PACK_BUFFER, oldBuffer);
    return colours.size > 1;
  }

  // The picture can only be read right after the app drew it
  const nextFrame = window.requestAnimationFrame.bind(window);
  window.requestAnimationFrame = (callback) => nextFrame((time) => {
    const before = draws;
    callback(time);
    if (!hasPicture && draws > before) hasPicture = isPicture(screen);
  });

  window.addEventListener('load', () => setTimeout(() => {
    if (hasPicture || document.hidden || document.getElementById('loading')) return;
    const size = screen ? `${screen.drawingBufferWidth}x${screen.drawingBufferHeight}` : 'none';
    show(`Kampus Kaki started, but the screen stays empty. Please send this to the developer: ` +
      `canvas ${size}, page ${innerWidth}x${innerHeight}, draws ${draws}, error ${screen?.getError()}, ` +
      `lost ${screen?.isContextLost()}, ${navigator.userAgent}`);
  }, 12000));
})();
