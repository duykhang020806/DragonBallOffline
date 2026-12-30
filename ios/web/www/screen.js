'use strict';
/** Cỡ màn hình: chọn mức zoom và đặt canvas sao cho 1 điểm canvas = đúng K điểm ảnh thật, hình không bị nhòe. */
(function () {
  const { sys } = NRO;
  /** Cỡ màn hình nhỏ nhất (điểm ảnh) cho từng mức zoom, cùng bảng với MotherCanvas của game (lớp x.xgta). */
  const MIN_SIZE = { 4: [1706, 960], 3: [1280, 720], 2: [856, 480] };
  /** Zoom 1 trên màn hình nét: phóng nguyên lần để chiều cao còn khoảng 360 điểm. */
  const ZOOM1_HEIGHT = 360;
  const SETTLE_STEP = 50, SETTLE_SAME = 4, SETTLE_MAX = 4000;
  let canvas, pixelScale = 1;

  /** Vùng dùng được, tính bằng pt, luôn theo chiều ngang và đã trừ tai thỏ. */
  function layout() {
    const style = getComputedStyle(document.getElementById('safe'));
    const left = parseFloat(style.paddingLeft) || 0, right = parseFloat(style.paddingRight) || 0;
    const w = Math.max(window.innerWidth, window.innerHeight), h = Math.min(window.innerWidth, window.innerHeight);
    return { w: w - left - right, h, left };
  }

  const density = () => window.devicePixelRatio || 1;

  /** Canvas phải chia hết cho zoom (tọa độ game) và cho mật độ màn hình (để cỡ CSS là số nguyên). */
  function commonStep(zoom) {
    const d = density();
    return Number.isInteger(d) && zoom % d ? zoom * d : zoom;
  }

  sys.pickZoom = function () {
    const area = layout(), w = Math.round(area.w * density()), h = Math.round(area.h * density());
    for (const zoom of [4, 3, 2]) {
      const step = commonStep(zoom), [minW, minH] = MIN_SIZE[zoom];
      NRO.W = Math.floor(w / step) * step;
      NRO.H = Math.floor(h / step) * step;
      if (sys.index[`x${zoom}/graphics.ready`] && NRO.W >= minW && NRO.H >= minH) {
        NRO.zoom = zoom;
        return;
      }
    }
    pixelScale = Math.max(1, Math.round(h / ZOOM1_HEIGHT));
    NRO.zoom = 1;
    NRO.W = Math.floor(w / pixelScale);
    NRO.H = Math.floor(h / pixelScale);
  };

  /** Lúc app đang mở, iPhone có thể còn báo màn hình dọc và chưa có vùng tai thỏ: đợi nằm ngang và ổn định. */
  sys.settle = () => new Promise((resolve) => {
    const start = Date.now();
    let last = '', same = 0;
    (function look() {
      const now = Object.values(layout()).join();
      same = now === last ? same + 1 : 0;
      last = now;
      const ready = same >= SETTLE_SAME && window.innerWidth > window.innerHeight;
      if (ready || Date.now() - start > SETTLE_MAX) resolve();
      else setTimeout(look, SETTLE_STEP);
    })();
  });

  function placeCanvas() {
    const area = layout(), d = density(), w = NRO.W * pixelScale, h = NRO.H * pixelScale;
    canvas.style.left = area.left + Math.floor((area.w * d - w) / 2) / d + 'px';
    canvas.style.width = w / d + 'px';
    canvas.style.height = h / d + 'px';
  }

  sys.openScreen = function () {
    canvas = document.getElementById('cv');
    canvas.width = NRO.W;
    canvas.height = NRO.H;
    placeCanvas();
    window.addEventListener('resize', placeCanvas);
    sys.openRenderer(canvas);
    return canvas;
  };
})();
