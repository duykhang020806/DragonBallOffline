'use strict';
/**
 * Cỡ màn hình: chọn mức zoom và đặt canvas vừa khít màn hình, 1 điểm canvas = đúng 1 điểm ảnh thật nên hình không bị nhòe.
 * NRO.W, NRO.H là cỡ báo cho game: chia hết cho zoom nên có thể dư vài điểm ảnh, phần dư nằm ngoài mép phải và mép dưới.
 */
(function () {
  const { sys } = NRO;
  /** Cỡ màn hình nhỏ nhất (điểm ảnh) cho từng mức zoom, cùng bảng với MotherCanvas của game (lớp x.xgta). */
  const MIN_SIZE = { 4: [1706, 960], 3: [1280, 720], 2: [856, 480] };
  /** Zoom 1 trên màn hình nét: phóng nguyên lần để chiều cao còn khoảng 360 điểm. */
  const ZOOM1_HEIGHT = 360;
  const SETTLE_STEP = 50, SETTLE_SAME = 4, SETTLE_MAX = 4000;
  let canvas, screenW, screenH, pixelScale = 1;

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

  /** Người chơi chọn Pixel trong game (mod.GfxMode): kho "nrogfx" có một bản ghi một byte nằm cuối file, 2 = Pixel. */
  const GFX_STORE = [...'nrogfx'].map((c) => c.charCodeAt(0).toString(16).padStart(4, '0')).join('');
  function wantsPixel() {
    if (!NRO.saveKeys().split(' ').includes(GFX_STORE)) return false;
    const bytes = NRO.saveGet(GFX_STORE);
    return bytes[bytes.length - 1] === 2;
  }

  /** Cảnh game vẽ tràn cả màn hình; bảng và menu thì chừa NRO.side (đơn vị của game) ở hai bên. */
  sys.pickZoom = function () {
    const area = layout(), w = Math.round(area.w * density()), h = Math.round(area.h * density());
    screenW = w;
    screenH = h;
    let scale = Math.max(1, Math.round(h / ZOOM1_HEIGHT));
    NRO.gfx = null;   // thuộc tính "nro.gfx" của game: null = chỉ có ảnh pixel, không đổi được
    for (const zoom of [4, 3, 2]) {
      const [minW, minH] = MIN_SIZE[zoom];
      if (sys.index[`x${zoom}/graphics.ready`] && w >= minW && h >= minH) {
        NRO.gfx = wantsPixel() ? 'pixel' : 'hd';
        if (NRO.gfx === 'pixel') {
          scale = zoom;   // nút và chữ giữ cỡ như lúc chơi HD
          break;
        }
        NRO.zoom = zoom;
        NRO.side = Math.ceil((area.side * density()) / zoom);
        NRO.W = Math.ceil(w / zoom) * zoom;
        NRO.H = Math.ceil(h / zoom) * zoom;
        return;
      }
    }
    // game tự chọn lại zoom theo cỡ khung: giữ khung nhỏ hơn mức zoom 2
    while (w / scale >= MIN_SIZE[2][0] && h / scale >= MIN_SIZE[2][1]) scale++;
    pixelScale = scale;
    NRO.zoom = 1;
    NRO.side = Math.ceil((area.side * density()) / pixelScale);
    screenW = NRO.W = Math.ceil(w / pixelScale);
    screenH = NRO.H = Math.ceil(h / pixelScale);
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
    canvas.style.width = (screenW * pixelScale) / d + 'px';
    canvas.style.height = (screenH * pixelScale) / d + 'px';
  }

  sys.openScreen = function () {
    canvas = document.getElementById('cv');
    canvas.width = screenW;
    canvas.height = screenH;
    placeCanvas();
    window.addEventListener('resize', placeCanvas);
    sys.openRenderer(canvas);
    return canvas;
  };
})();
