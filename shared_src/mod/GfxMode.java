package mod;

import javax.microedition.rms.RecordStore;
import x.*;

/**
 * Đồ họa HD (ảnh x3) hay Pixel (ảnh x1). Game tự chọn bộ ảnh theo cỡ khung hình lúc mở, nên ở đây chỉ nhớ lựa chọn;
 * lớp nền của từng bản đọc lại và đặt cỡ khung trước khi game dựng màn hình:
 * Android: HostImpl.screen; iOS, macOS: ios/web/www/screen.js; Windows: windows/src/NgocRong.java.
 * Lớp nền báo lại qua thuộc tính "nro.gfx" ("hd" / "pixel" = đang chạy); không có = bản này không đổi được.
 */
public final class GfxMode implements x5j3 {
   private static final GfxMode me = new GfxMode();
   /** Kho có một bản ghi, một byte. Các lớp nền đọc thẳng kho này: đổi tên hay cách lưu thì sửa cả ở đó. */
   private static final String STORE = "nrogfx";
   public static final int UNSET = 0;
   public static final int HD = 1;
   public static final int PIXEL = 2;
   /** Mã lệnh mở menu con; game bỏ qua lệnh có mã 0. */
   private static final int OPEN = 3;
   static final String[] NAMES = {"", "HD", "Pixel"};

   private static int picked = -1;

   private GfxMode() {
   }

   /** Gọi trước khi game dựng màn hình. */
   public static void start() {
      try {
         Host.it.screen(picked());
      } catch (Throwable t) {
         t.printStackTrace();
      }
   }

   private static int picked() {
      if (picked < 0) {
         picked = UNSET;
         try {
            RecordStore s = RecordStore.openRecordStore(STORE, true);
            byte[] b = s.getNumRecords() > 0 ? s.getRecord(1) : null;
            s.closeRecordStore();
            if (b != null && b.length == 1 && (b[0] == HD || b[0] == PIXEL)) {
               picked = b[0];
            }
         } catch (Exception e) {
            e.printStackTrace();
         }
      }
      return picked;
   }

   private static int running() {
      String s = System.getProperty("nro.gfx");
      return "hd".equals(s) ? HD : ("pixel".equals(s) ? PIXEL : UNSET);
   }

   /** Bản này đổi được đồ họa. */
   static boolean ready() {
      return running() != UNSET;
   }

   /** Lựa chọn cho lần mở sau; chưa chọn thì là bộ đang chạy. */
   static int mode() {
      return picked() == UNSET ? running() : picked();
   }

   /** Đã chọn bộ khác nhưng chưa mở lại game. */
   static boolean waiting() {
      return mode() != running();
   }

   /** Thêm mục đồ họa vào menu dưới màn hình: "Cấu hình" ở màn hình chính, "Tùy chỉnh" của menu mod. */
   public static void menu(xfi1 v) {
      if (ready()) {
         v.x3u4_V(new xav5("Đồ họa\n" + NAMES[mode()], me, OPEN, null));
      }
   }

   public void x3u4_V(int cmd, Object arg) {
      if (cmd != OPEN) {
         set(cmd);
         return;
      }
      xfi1 v = new xfi1("");
      v.x3u4_V(new xav5(NAMES[HD], me, HD, null));
      v.x3u4_V(new xav5(NAMES[PIXEL], me, PIXEL, null));
      AutoMenu.show(v);
   }

   static void set(int m) {
      byte[] b = {(byte)m};
      try {
         RecordStore s = RecordStore.openRecordStore(STORE, true);
         if (s.getNumRecords() > 0) {
            s.setRecord(1, b, 0, 1);
         } else {
            s.addRecord(b, 0, 1);
         }
         s.closeRecordStore();
      } catch (Exception e) {
         e.printStackTrace();
         xjcx.x3u4_V("Chưa lưu được lựa chọn đồ họa");
         return;
      }
      picked = m;
      if (waiting()) {
         // như "Cấu hình thấp / cao" của game: báo khởi động lại, bấm OK thì thoát
         xjcx.x3u4_V(x37m.xm4j_String, 8885, null);
      } else if (AdminBuff.now() != null) {
         AutoMod.say("Đồ họa: " + NAMES[m]);
      }
   }
}
