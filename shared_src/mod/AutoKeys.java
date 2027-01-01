package mod;

import java.util.Vector;
import x.*;

/** Phím tắt trên máy tính: bảng phím, việc của từng phím và màn xem bảng (H). */
final class AutoKeys extends Page {
   /** Phím và việc, đúng như hiện trong game; gộp dòng cho vừa một màn. J, K, L ở AutoMap, M ở AutoMenu. */
   private static final String[][] TABLE = {
      {"W A S D / mũi tên", "Đi, chọn mục trong menu"},
      {"Shift + W A S D", "Lướt nhanh, không xuyên tường"},
      {"Space / Enter", "Đánh, nói chuyện, đồng ý"},
      {"Tab  /  1 - 9", "Đổi mục tiêu / Chiêu"},
      {"R  /  B", "Ăn đậu / Mở hành trang"},
      {"J  K  L", "Qua map trái / giữa / phải"},
      {"T  /  Q", "Tàn sát mọi quái trong map / Tự đánh"},
      {"E  /  N", "Auto hồi sinh / Auto nhặt"},
      {"I  /  V", "Focus boss / Bay tới boss"},
      {"F  /  C  /  G", "Bông tai / Capsule / Giao dịch"},
      {"M  /  H  /  0", "Menu mod / Bảng phím này / Chat"},
      {"Esc", "Đóng, quay lại"}
   };
   /** Những phím file này nhận (chữ W A S D tới đây là đã giữ Shift, xem AutoInput). */
   private static final String OWN = "wasdtqenivfcghb\t";

   /** Một lần dịch chuyển đi xa nhất chừng này, dò từng bước nhỏ để không lọt qua tường. */
   private static final int DASH = 96;
   private static final int STEP = 4;
   private static final long DASH_WAIT = 300L;
   /** Mã lệnh "Giao dịch" mà game gắn vào menu thương nhân. */
   private static final int TRADE = 19074;

   private static volatile int wanted;
   private static long dashAt;
   private static int lastBoss = -1;

   /** Luồng giao diện: chỉ ghi lại, nhịp game sau mới làm. True = đã nhận. */
   static boolean key(int k) {
      int c = k >= 'A' && k <= 'Z' ? k + 32 : k;
      if (OWN.indexOf(c) < 0 || !AutoMenu.free()) {
         return false;
      }
      wanted = c;
      return true;
   }

   static void tick(x7cd p) {
      int c = wanted;
      if (c == 0) {
         return;
      }
      wanted = 0;
      xyhq me = xyhq.x3u4_xyhq();
      if (me == null || !AutoMenu.free()) {
         return;
      }
      switch (c) {
         case 'w': dash(me, 0, -1); break;
         case 'a': dash(me, -1, 0); break;
         case 's': dash(me, 0, 1); break;
         case 'd': dash(me, 1, 0); break;
         case 't':
            if (!AutoSet.on[AutoSet.HUNT]) {
               AutoHunt.stop();
            }
            AutoMod.flip(AutoSet.HUNT);
            break;
         case 'q': AutoMod.flip(AutoSet.HIT); break;
         case 'e': AutoMod.flip(AutoSet.REVIVE); break;
         case 'n': AutoMod.flip(AutoSet.PICK); break;
         case 'i': AutoMod.flip(AutoSet.FOCUS_BOSS); break;
         case 'v': boss(me); break;
         case 'f': earring(me); break;
         case 'c': capsule(me); break;
         case 'g': trade(me); break;
         case 'h': help(); break;
         case 'b': bag(); break;
         case '\t': me.xmrf_V(); break; // như bấm nút đổi mục tiêu
         default:
      }
   }

   // ---------------------------------------------------------------- dịch chuyển

   private static void dash(xyhq me, int dx, int dy) {
      if (!ready(me)) {
         return;
      }
      if (x6uu.xvkd_Z() || xcu2.xvkd_Z()) {
         AutoMod.say("Đang chuyển map, chưa dịch chuyển được");
         return;
      }
      if (AutoMod.held(me)) {
         AutoMod.say("Đang bị khống chế, chưa dịch chuyển được");
         return;
      }
      long now = System.currentTimeMillis();
      if (now - dashAt < DASH_WAIT) {
         return;
      }
      int x = me.xvkd_I;
      int y = me.xyhq_I;
      String stop = null;
      for (int gone = 0; gone < DASH && stop == null; gone += STEP) {
         if (dx != 0) {
            int nx = x + dx * STEP;
            if (nx < 24 || nx > x2qg.xyhq_I - 24) {
               stop = "Tới mép map rồi";
            } else if (dx > 0 ? x2qg.x3u4_Z(nx + me.x5e6_I, y - me.x8mt_I, 4) : x2qg.x3u4_Z(nx - me.x5e6_I - 1, y - me.x8mt_I, 8)) {
               // Cùng chỗ dò tường như lúc đi bộ
               stop = "Vướng tường";
            } else {
               x = nx;
            }
         } else if (dy > 0) {
            if (x2qg.x3u4_Z(x, y, 2)) {
               stop = "Đang đứng trên đất";
            } else {
               y += STEP;
               if (x2qg.x3u4_Z(x, y, 2)) {
                  y = x2qg.x3u4_I(y);
               }
            }
         } else if (y - STEP < me.x4f0_I || x2qg.x3u4_Z(x, y - STEP - me.x4f0_I + 24, 8192)) {
            stop = "Phía trên bị chặn";
         } else {
            y -= STEP;
         }
      }
      if (x == me.xvkd_I && y == me.xyhq_I) {
         AutoMod.say(stop);
         return;
      }
      dashAt = now;
      AutoMod.jump(me, x, y);
   }

   // ---------------------------------------------------------------- nút tắt

   private static boolean ready(xyhq me) {
      if (AutoMod.alive(me)) {
         return true;
      }
      AutoMod.say("Đang bị hạ, chưa làm được");
      return false;
   }

   /** Bay tới boss còn sống, bấm tiếp thì sang con kế. Cho phép hay không do menu Boss của từng bản quyết định. */
   private static void boss(xyhq me) {
      if (Host.it == null || !ready(me)) {
         return;
      }
      String why = Host.it.bossLock();
      if (why != null) {
         AutoMod.say(why);
         return;
      }
      Vector all = Host.it.bosses(Host.WORLD);
      int world = all.size();
      Vector mini = Host.it.bosses(Host.ALL_MINI);
      for (int i = 0; i < mini.size(); i++) {
         all.addElement(mini.elementAt(i));
      }
      BossRow first = null;
      BossRow next = null;
      boolean passed = false;
      boolean firstMini = false;
      boolean nextMini = false;
      for (int i = 0; i < all.size(); i++) {
         BossRow b = (BossRow)all.elementAt(i);
         if (b.alive) {
            if (first == null) {
               first = b;
               firstMini = i >= world;
            }
            if (passed && next == null) {
               next = b;
               nextMini = i >= world;
            }
         }
         passed |= b.id == lastBoss;
      }
      if (first == null) {
         AutoMod.say("Chưa có boss nào còn sống");
         return;
      }
      BossRow to = next == null ? first : next;
      lastBoss = to.id;
      // goBoss chỉ tìm được boss thuộc danh sách liệt kê gần nhất
      Host.it.bosses((next == null ? firstMini : nextMini) ? Host.ALL_MINI : Host.WORLD);
      Host.it.goBoss(to.id);
   }

   private static void earring(xyhq me) {
      if (!ready(me)) {
         return;
      }
      if (x6gh.xvkd_I() < 0) {
         AutoMod.say("Không có bông tai trong hành trang");
      } else if (!x6gh.xvkd_Z()) {
         // Như bấm nút bông tai; thiếu đệ tử, sức mạnh... thì game tự báo
         AutoMod.say("Chưa dùng được bông tai");
      }
   }

   private static void capsule(xyhq me) {
      if (!ready(me)) {
         return;
      }
      if (x6gh.x3u4_I() < 0) {
         AutoMod.say("Không có capsule trong hành trang");
      } else if (!x6gh.x3u4_Z()) {
         AutoMod.say("Chưa dùng được capsule");
      }
   }

   /** Thương nhân: như bấm "Giao dịch" trong menu của họ. Người chơi LAN: mở thông tin, ở đó có nút "Giao dịch". */
   private static void trade(xyhq me) {
      xyhq c = me.x3u4_xyhq;
      if (c == null || c == me) {
         AutoMod.say("Chọn một người rồi bấm G để giao dịch");
         return;
      }
      if (x391.xvkd_Z(c)) {
         xtut.xvkd_Z(c);
         return;
      }
      xfi1 menu = new xfi1("");
      xle6.x3u4_V(menu, c);
      for (int i = 0; i < menu.size(); i++) {
         xav5 a = (xav5)menu.elementAt(i);
         if (a.x3u4_I == TRADE) {
            a.x3u4_x5j3.x3u4_V(a.x3u4_I, a.x3u4_Object);
            return;
         }
      }
      AutoMod.say(c.x004_String + " không giao dịch được");
   }

   /** Bảng chính của game, mở sẵn thẻ Hành trang. */
   private static void bag() {
      x9jw panel = xjcx.x3u4_x9jw;
      panel.x004_aI[0] = 1;
      panel.xt2k_V();
      panel.xira_V();
   }

   // ---------------------------------------------------------------- màn xem bảng phím

   static void help() {
      // now() nạp nhân vật cho menu; thiếu thì BuffScr lỗi
      if (AdminBuff.now() != null) {
         BuffScr.alone(new AutoKeys());
      }
   }

   public String title() {
      return "PHÍM TẮT";
   }

   public int size() {
      return TABLE.length;
   }

   public String name(int i) {
      return TABLE[i][0];
   }

   public String note(int i) {
      return TABLE[i][1];
   }

   public void press(int i, boolean side) {
   }
}
