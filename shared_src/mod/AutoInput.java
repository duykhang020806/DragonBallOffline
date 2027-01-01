package mod;

import x.*;

/**
 * Chơi bằng bàn phím: đổi W A S D, Space, Tab, R, Enter thành mã phím sẵn có của game tùy đang ở màn nào.
 * Đang gõ chữ thì không đổi gì. Móc ở đầu keyPressed / keyReleased, chung cho mọi bản.
 */
public final class AutoInput {
   /** Mã riêng do cửa sổ Windows / macOS gửi trước mỗi phím chữ: nhấn = đang giữ Shift, nhả = không. */
   private static final int SHIFT = -200;
   private static final int TAB = 9;
   /** Chỗ nhớ của phím Enter trong held. */
   private static final int ENTER = 13;

   /** Mã đã đổi của từng phím đang giữ, để nhả đúng mã dù lúc đó đã sang màn khác. */
   private static final int[] held = new int[128];
   private static boolean shift;
   /** Cửa sổ có báo Shift thì theo đó (Caps Lock không thành lướt), không thì đoán theo chữ hoa. */
   private static boolean hasShift;
   private static int frame;
   private static int fieldFrame = -10;
   /** Hộp hỏi vừa bật lên thì chờ chừng này mới nhận, kẻo đang bấm đánh mà thành Đồng ý. */
   private static final long ASK_WAIT = 600L;
   private static xvcv asked;
   private static long askedAt;

   /** Mã game sẽ nhận thay cho k; 0 = bỏ qua. */
   public static int press(int k) {
      if (k == SHIFT) {
         hasShift = true;
         shift = true;
         return 0;
      }
      int key = slot(k);
      if (key == 0) {
         return k;
      }
      int to = translate(k, key);
      held[key] = to == k ? 0 : to;
      return to;
   }

   public static int release(int k) {
      if (k == SHIFT) {
         hasShift = true;
         shift = false;
         return 0;
      }
      int key = slot(k);
      if (key == 0 || held[key] == 0) {
         return k;
      }
      int to = held[key];
      held[key] = 0;
      return to;
   }

   /** Phím có thể bị đổi: chữ (hoa thường như nhau), Space, Tab, Enter. */
   private static int slot(int k) {
      if (k >= 'A' && k <= 'Z') {
         return k + 32;
      }
      if (k == -5) {
         return ENTER;
      }
      return k >= 'a' && k <= 'z' || k == ' ' || k == TAB ? k : 0;
   }

   private static int translate(int k, int key) {
      // Tab trên bản Windows vẫn là nút mềm trái, trừ lúc đang chơi trong map (đổi mục tiêu)
      if (key == TAB) {
         return !typing() && AutoMenu.free() ? TAB : -6;
      }
      if (key == ENTER) {
         return fire();
      }
      if (typing()) {
         return k;
      }
      int arrow = key == 'w' ? -1 : (key == 's' ? -2 : (key == 'a' ? -3 : (key == 'd' ? -4 : 0)));
      if (arrow != 0) {
         boolean dash = hasShift ? shift : k != key;
         // Trong map, Shift là lướt: đưa chữ hoa cho AutoKeys
         return dash && AutoMenu.free() ? key - 32 : arrow;
      }
      if (key == ' ') {
         return fire();
      }
      // Nút ăn đậu trên màn hình cũng bấm đúng phím * này
      if (key == 'r' && AutoMenu.free()) {
         return '*';
      }
      return k;
   }

   /** Nút giữa; hộp hỏi chỉ có hai nút (Đồng ý / Hủy) thì là nút trái, không thì phải bấm chuột. */
   private static int fire() {
      xvcv dialog = xjcx.x3u4_xvcv;
      if (dialog == null || dialog.xvkd_xav5 != null || dialog.x3u4_xav5 == null) {
         return -5;
      }
      return dialog == asked && System.currentTimeMillis() - askedAt >= ASK_WAIT ? -6 : 0;
   }

   private static boolean typing() {
      x36u chat = x36u.x3u4_x36u();
      return chat.x3u4_Z || frame - fieldFrame <= 1;
   }

   /** Đầu mỗi khung hình. */
   public static void frame() {
      frame++;
      xvcv dialog = xjcx.x3u4_xvcv;
      if (dialog != asked) {
         asked = dialog;
         askedAt = System.currentTimeMillis();
      }
   }

   /** Mỗi khi một ô chữ của game được vẽ: ô đang được chọn thì các phím là chữ. */
   public static void painted(xj8y field) {
      if (field.x3u4_Z) {
         fieldFrame = frame;
      }
   }
}
