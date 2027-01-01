package mod;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import javax.microedition.rms.RecordStore;
import x.*;

/**
 * Hai công tắc trong menu mod, mặc định như game gốc:
 *  - Boss xuất hiện: tắt thì boss theo lịch, Broly, mini boss, Fide Vàng 21 giờ không ra. Boss mà bước nhiệm vụ đang cần,
 *    boss người chơi tự gọi, boss phó bản, đại hội và boss có chỗ ở riêng (Cumber, Chilled, Baby) vẫn ra.
 *  - Lá rơi: tắt thì không vẽ lá, hoa rơi.
 * Khách trong phòng LAN theo boss của chủ phòng.
 */
public final class Mute {
   private static final String STORE = "mute";
   private static final int NO_BOSS = 1;
   private static final int NO_LEAF = 2;
   private static final int NOBODY = Integer.MIN_VALUE;
   /** Tàu Pảy Pảy ở Tháp Karin, dùng chung cờ với mini boss. */
   private static final int TOWER = -308;

   private static int flags = -1;
   /** Mã mini boss người chơi vừa tự gọi. */
   private static int called = NOBODY;

   private Mute() {
   }

   private static boolean has(int f) {
      if (flags < 0) {
         flags = load();
      }
      return (flags & f) != 0;
   }

   private static int load() {
      try {
         RecordStore s = RecordStore.openRecordStore(STORE, true);
         byte[] b = s.getNumRecords() > 0 ? s.getRecord(1) : null;
         s.closeRecordStore();
         return b == null ? 0 : new DataInputStream(new ByteArrayInputStream(b)).readInt() & (NO_BOSS | NO_LEAF);
      } catch (Exception e) {
         return 0;
      }
   }

   private static void flip(int f) {
      boolean was = has(f);
      flags = was ? flags & ~f : flags | f;
      try {
         ByteArrayOutputStream o = new ByteArrayOutputStream();
         new DataOutputStream(o).writeInt(flags);
         byte[] b = o.toByteArray();
         RecordStore s = RecordStore.openRecordStore(STORE, true);
         if (s.getNumRecords() > 0) {
            s.setRecord(1, b, 0, b.length);
         } else {
            s.addRecord(b, 0, b.length);
         }
         s.closeRecordStore();
      } catch (Exception e) {
         e.printStackTrace();
      }
   }

   static boolean bossOn() {
      return !has(NO_BOSS);
   }

   static boolean leafOn() {
      return !has(NO_LEAF);
   }

   static void flipBoss() {
      flip(NO_BOSS);
      called = NOBODY;
      AutoMod.say(bossOn() ? "Boss xuất hiện: Bật" : "Boss xuất hiện: Tắt. Boss của nhiệm vụ đang làm vẫn ra.");
   }

   static void flipLeaf() {
      flip(NO_LEAF);
      AutoMod.say("Lá rơi: " + (leafOn() ? "Bật" : "Tắt"));
   }

   /** Người chơi tự gọi mini boss này từ menu. */
   static void call(int tpl) {
      called = tpl;
   }

   /** Boss tự ra đang bị tắt (xm4j hỏi trước khi cho Super Broly, mini boss, Fide Vàng ra). */
   public static boolean quiet() {
      return has(NO_BOSS) && !x391.xyhq_Z();
   }

   /** Đợt boss của nhóm này không được ra. */
   static boolean group(int group) {
      if (!quiet()) {
         return false;
      }
      int want = xm4j.x3u4_I(x15f.x3u4_x15f().x3u4_x7cd);
      return want < 0 || xm4j.x3u4_axv8p[want].x3u4_I != group;
   }

   /** xm4j hỏi trước khi cho một boss có mặt ở map. True = vắng mặt, kể cả con đang đứng đó. */
   public static boolean gone(xzs3 b) {
      if (b == null || !quiet() || b.x004_I == called || b.x004_I == TOWER) {
         return false;
      }
      int g = xm4j.x3u4_I(b);
      if (g >= 0) {
         return !xm4j.x3u4_axv8p[g].xvkd_Z && group(xm4j.x3u4_axv8p[g].x3u4_I);
      }
      if (b.xqdt_Z || b.xrin_Z) {
         return !xm4j.x9xs_Z();
      }
      return b.x9io_Z || b.xfxq_Z && !b.xe1a_Z || b.xt2k_I >= 0;
   }

   /** Loại hiệu ứng nền x4j7 sẽ vẽ; -1 = bỏ qua. Các loại dưới là lá và hoa rơi, mưa và tuyết giữ nguyên. */
   public static int effect(int kind) {
      if ((kind == 1 || kind == 2 || kind == 5 || kind == 6 || kind == 7 || kind == 11 || kind == 15) && has(NO_LEAF)) {
         return -1;
      }
      return kind;
   }
}
