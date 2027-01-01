'use strict';
/**
 * Phần riêng của bản macOS, thêm vào trang web của bản iOS (ios/web/www), nạp sau start.js.
 * Bàn phím, cỡ cửa sổ và lúc đóng app khác điện thoại nên xử lý ở đây; các file dùng chung giữ nguyên.
 */
(function () {
  const { sys } = NRO;

  // ---------- cửa sổ đổi cỡ ----------
  /** Game chỉ nhận cỡ màn hình lúc mở, nên đổi cỡ cửa sổ thì phóng cả canvas cho vừa và đặt vào giữa. */
  function fit(canvas, width, height) {
    const scale = Math.min(window.innerWidth / width, window.innerHeight / height), w = width * scale, h = height * scale;
    const sharp = Math.abs(w * window.devicePixelRatio - canvas.width) < 1;
    canvas.style.width = w + 'px';
    canvas.style.height = h + 'px';
    canvas.style.left = (window.innerWidth - w) / 2 + 'px';
    canvas.style.top = (window.innerHeight - h) / 2 + 'px';
    canvas.style.imageRendering = sharp ? 'pixelated' : 'auto';   // phóng lẻ mà giữ pixelated thì điểm ảnh to nhỏ không đều
  }

  const openScreen = sys.openScreen;
  sys.openScreen = function () {
    const canvas = openScreen(), width = parseFloat(canvas.style.width), height = parseFloat(canvas.style.height);
    window.addEventListener('resize', () => fit(canvas, width, height));   // chạy sau placeCanvas của screen.js
    return canvas;
  };

  // ---------- bàn phím ----------
  const held = new Set();
  const key = (type, name) => window.dispatchEvent(new KeyboardEvent(type, { key: name }));

  function releaseAll() {
    for (const name of [...held]) key('keyup', name);
    held.clear();
    for (const code of [...sent.keys()]) up(code);
  }

  // Phím chữ và Tab gửi thẳng cho game thay vì qua input.js
  /** Mã riêng báo cho game biết Shift (mod.AutoInput): nhấn = đang giữ, nhả = không. */
  const SHIFT = -200, TAB = 9;
  const sent = new Map();   // e.code -> mã đã gửi
  const typing = () => document.getElementById('box').style.display === 'flex';

  /** Mã của phím chữ hoặc Tab, 0 nếu không phải. Bộ gõ đổi mất chữ thì lấy theo phím vừa bấm (e.code). */
  function gameCode(e) {
    if (e.code === 'Tab') return TAB;
    if (!/^Key[A-Z]$/.test(e.code)) return 0;
    if (/^[a-z]$/i.test(e.key)) return e.key.charCodeAt(0);
    return (e.shiftKey ? e.code[3] : e.code[3].toLowerCase()).charCodeAt(0);
  }

  function down(e) {
    const code = gameCode(e);
    if (!code || !NRO.on) return false;
    e.preventDefault();
    e.stopImmediatePropagation();
    sys.wakeAudio();
    if (e.repeat || sent.has(e.code)) return true;
    // Caps Lock cũng ra chữ hoa, nên báo riêng Shift để đi bộ không thành lướt
    if (code !== TAB) NRO.on(e.shiftKey ? NRO.EVENT.KEYDOWN : NRO.EVENT.KEYUP, SHIFT, 0, null);
    sent.set(e.code, code);
    NRO.on(NRO.EVENT.KEYDOWN, code, 0, null);
    return true;
  }

  function up(name) {
    const code = sent.get(name);
    if (code === undefined) return false;
    sent.delete(name);
    NRO.on(NRO.EVENT.KEYUP, code, 0, null);
    return true;
  }

  // Bắt trước input.js: phím tắt ⌘ và ⌃ là của app, không phải của game
  window.addEventListener('keydown', (e) => {
    if (e.metaKey || e.ctrlKey) {
      e.stopImmediatePropagation();
      return;
    }
    if (e.key === 'Escape') {
      e.preventDefault();
      escape(e.repeat);
      return;
    }
    if (!typing() && down(e)) return;
    held.add(e.key);
  }, true);
  window.addEventListener('keyup', (e) => {
    if (up(e.code)) e.stopImmediatePropagation();
    held.delete(e.key);
    if (e.key === 'Meta') releaseAll();   // đang giữ ⌘ thì macOS không báo nhả các phím khác
  }, true);
  // Chuyển sang app khác lúc đang giữ phím: không nhả thì nhân vật chạy mãi
  window.addEventListener('blur', releaseAll);

  /** Esc: hủy ô nhập chữ, còn lại là phím mềm phải (F2: đóng, quay lại). */
  function escape(repeat) {
    const cancel = document.getElementById('cc');
    if (document.getElementById('box').style.display === 'flex') {
      if (cancel.style.display !== 'none') cancel.click();
    } else if (!repeat) {
      key('keydown', 'F2');
      key('keyup', 'F2');
    }
  }

  // ---------- chơi LAN lúc cửa sổ bị che ----------
  // Trang bị che thì WebKit cho setTimeout chạy thưa hẳn, máy khách chờ lâu không thấy tin sẽ bị ngắt. Worker không bị
  // vậy nên lúc đó nhờ Worker đếm giờ. Game chạy tiếp mà không vẽ (Canvas.hideNotify).
  const clock = new Worker(URL.createObjectURL(new Blob(['onmessage = (e) => setTimeout(postMessage, e.data.ms, e.data.id)'])));
  const waiting = new Map(), { setTimeout: startTimer, clearTimeout: stopTimer } = window;
  let lastTimer = 0;
  clock.onmessage = (e) => {
    const run = waiting.get(e.data);
    waiting.delete(e.data);
    if (run) run();
  };
  window.setTimeout = function (run, ms, ...args) {
    if (!document.hidden || !NRO.netActive()) return startTimer(run, ms, ...args);
    const id = --lastTimer;   // số âm để không trùng với số của trình duyệt
    waiting.set(id, () => run(...args));
    clock.postMessage({ id, ms });
    return id;
  };
  window.clearTimeout = (id) => (id < 0 ? waiting.delete(id) : stopTimer(id));

  // ---------- lưu và thoát ----------
  const STEP = 50, QUIET = 300, LIMIT = 3000;
  let savedAt = 0;
  for (const name of ['save', 'saveDel']) {
    const original = NRO[name];
    NRO[name] = function (...args) {
      savedAt = Date.now();
      original(...args);
    };
  }

  /** Báo game tạm dừng để nó lưu, đợi tới khi không còn ghi gì nữa. main.m gọi trước khi đóng app. */
  NRO.saveAll = () => new Promise((resolve) => {
    const start = Date.now();
    NRO.hide(true);
    (function look() {
      const now = Date.now();
      if (now - Math.max(start, savedAt) >= QUIET || now - start >= LIMIT) resolve();
      else setTimeout(look, STEP);
    })();
  });

  /** Game lưu xong mới gọi hàm này (nút thoát trong game). */
  NRO.quit = () => sys.post({ op: 'quit' });
})();
