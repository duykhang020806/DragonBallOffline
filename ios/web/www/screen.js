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

  /** Cả màn hình, tính bằng pt, luôn theo chiều ngang; side: phần mép bị tai thỏ và góc bo che. */
  function layout() {
    const safe = getComputedStyle(document.getElementById('safe'));
    return {
      w: Math.max(window.innerWidth, window.innerHeight),
      h: Math.min(window.innerWidth, window.innerHeight),
      side: Math.max(parseFloat(safe.paddingLeft) || 0, parseFloat(safe.paddingRight) || 0),
    };
  }

  const density = () => window.devicePixelRatio || 1;

  /** Canvas phải chia hết cho zoom (tọa độ game) và cho mật độ màn hình (để cỡ CSS là số nguyên). */
  function commonStep(zoom) {
    const d = density();
    return Number.isInteger(d) && zoom % d ? zoom * d : zoom;
  }

  /** Cảnh game vẽ tràn cả màn hình; bảng và menu thì chừa NRO.side (đơn vị của game) ở hai bên. */
  sys.pickZoom = function () {
    const area = layout(), w = Math.round(area.w * density()), h = Math.round(area.h * density());
    for (const zoom of [4, 3, 2]) {
      const step = commonStep(zoom), [minW, minH] = MIN_SIZE[zoom];
      // Làm tròn lên: dư vài điểm ảnh ngoài mép còn hơn hở viền đen
      NRO.W = Math.ceil(w / step) * step;
      NRO.H = Math.ceil(h / step) * step;
      if (sys.index[`x${zoom}/graphics.ready`] && w >= minW && h >= minH) {
        NRO.zoom = zoom;
        NRO.side = Math.ceil((area.side * density()) / zoom);
        return;
      }
    }
    pixelScale = Math.max(1, Math.round(h / ZOOM1_HEIGHT));
    NRO.zoom = 1;
    NRO.side = Math.ceil((area.side * density()) / pixelScale);
    NRO.W = Math.ceil(w / pixelScale);
    NRO.H = Math.ceil(h / pixelScale);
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
    const d = density();
    canvas.style.width = (NRO.W * pixelScale) / d + 'px';
    canvas.style.height = (NRO.H * pixelScale) / d + 'px';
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
