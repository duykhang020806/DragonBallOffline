package mod;

import java.util.Vector;
import x.*;

/**
 * Tinh anh: một con quái của map đang đứng được tăng máu, gắn tên và hào quang. Cùng lúc chỉ một con,
 * đổi map là mất. Tự xuất hiện chỉ khi bật trong bảng truy nã (mặc định tắt); việc "Truy tinh anh" dùng
 * chung con này. Quái chỉ được đụng tới ở luồng server (TruyNa.tick gọi vào đây).
 */
public final class TinhAnh {
   /** Bậc thấp nhất có tinh anh. */
   static final int MIN_TIER = 2;
   /** Máu nhân theo phần trăm, bậc 2 đến 8. */
   private static final int[] HP = {250, 300, 500, 600, 700, 800, 1000};
   /** Giây giữa hai lần tự xuất hiện, bậc 2 đến 8. */
   private static final int[] EVERY = {420, 360, 360, 300, 300, 240, 240};
   /** Thưởng khi tự xuất hiện: {vàng, ngọc}, bậc 2 đến 8. Con của việc truy nã chỉ trả thưởng truy nã. */
   private static final int[][] PAY = {{3000, 1}, {10000, 2}, {50000, 3}, {200000, 5}, {800000, 8}, {2000000, 12}, {5000000, 20}};
   /** {id, số lượng, xác suất phần nghìn}, bậc 2 đến 8. */
   private static final int[][][] LOOT = {
      {{13, 3, 1000}, {60, 2, 500}},
      {{61, 3, 1000}, {220, 1, 200}},
      {{62, 3, 1000}, {381, 1, 200}, {382, 1, 200}},
      {{64, 3, 1000}, {441, 1, 150}, {442, 1, 150}},
      {{65, 3, 1000}, {987, 1, 200}},
      {{352, 3, 1000}, {987, 1, 300}, {17, 1, 50}},
      {{523, 3, 1000}, {861, 5, 500}, {16, 1, 50}}
   };
   /** Lượt đầu sau khi vào game hoặc vừa bật. */
   private static final long FIRST_MS = 60000L;
   private static final long LIFE_MS = 180000L;
   /** Sát thương so với con gốc, phần trăm (máu nhân lên không làm đánh đau lên theo). */
   private static final int DAMAGE = 150;
   /** Quái không bao giờ làm tinh anh: mộc nhân và các con đặc biệt. */
   private static final int[] NOT_MOBS = {0, 70, 71, 72, 76, 77, 85, 103, 117};
   private static final long BASE_HP_MAX = 20000000L;
   /** Làng, nhà, phó bản. */
   private static final int[] NOT_MAPS = {0, 7, 14, 21, 22, 23, 42, 43, 44, 53, 54, 55, 56, 57, 58, 59, 60, 61, 62, 135, 136, 137, 138, 141, 142, 143};

   private static volatile x9io mob;
   private static volatile boolean slain;
   private static int map;
   private static long damage;
   private static long effectAt;
   static String name;
   /** Con đang có là con tự xuất hiện (không phải của việc truy nã). */
   private static boolean own;
   private static int tier;
   private static long until;
   private static long nextAt;

   static boolean allowed(int m) {
      return !has(NOT_MAPS, m);
   }

   private static boolean has(int[] l, int v) {
      for (int i = 0; i < l.length; i++) {
         if (l[i] == v) {
            return true;
         }
      }
      return false;
   }

   static boolean active() {
      return mob != null;
   }

   private static boolean alive(x9io m) {
      return m.xaqf_I != 0 && m.xaqf_I != 1 && m.xvkd_J > 0L;
   }

   private static long baseHp(x9io m) {
      return x4jp.xyhq_aJ[m.xira_I & 255];
   }

   /** Chọn con còn sống gần người chơi nhất làm tinh anh, để thấy được ngay. */
   static boolean spawn(int level) {
      if (!allowed(x2qg.xz82_I)) {
         return false;
      }
      xyhq me = xyhq.x3u4_xyhq();
      if (me == null) {
         return false;
      }
      int best = Integer.MAX_VALUE;
      x9io pick = null;
      for (int i = 0; i < x1at.xz82_xfi1.size(); i++) {
         x9io m = (x9io)x1at.xz82_xfi1.elementAt(i);
         if (m != null && alive(m) && !m.xv4z_Z && m.x3u4_B != 1 && !m.x004_Z() && !has(NOT_MOBS, m.x7ug_I)
            && baseHp(m) > 0L && baseHp(m) <= BASE_HP_MAX) {
            int far = Math.abs(m.x1oh_I - me.xvkd_I) + Math.abs(m.xv4z_I - me.xyhq_I);
            if (far < best) {
               best = far;
               pick = m;
            }
         }
      }
      if (pick == null) {
         return false;
      }
      long base = baseHp(pick);
      int t = Math.max(MIN_TIER, level);
      tier = t;
      own = false;
      pick.xyhq_J = base * HP[t - MIN_TIER] / 100L;
      pick.xvkd_J = pick.xyhq_J;
      pick.x9io_V();
      damage = base * DAMAGE / 100L;
      map = x2qg.xz82_I;
      name = TruyNa.mobName(pick.x7ug_I);
      slain = false;
      mob = pick;
      return true;
   }

   private static boolean onMap(x9io m) {
      for (int i = 0; i < x1at.xz82_xfi1.size(); i++) {
         if (x1at.xz82_xfi1.elementAt(i) == m) {
            return true;
         }
      }
      return false;
   }

   /** 1 = người chơi vừa hạ, -1 = đã mất (người khác hạ hoặc đổi map), 0 = còn đó. */
   static int check(long now) {
      x9io m = mob;
      if (m == null) {
         return 0;
      }
      if (slain) {
         mob = null;
         return 1;
      }
      if (x2qg.xz82_I != map || !onMap(m) || !alive(m)) {
         mob = null;
         return -1;
      }
      if (now - effectAt >= 1000L) {
         effectAt = now;
         xiji.x3u4_V(114, m, 1);
      }
      return 0;
   }

   /** Gỡ con đang có, trả máu về như cũ. */
   static void drop() {
      x9io m = mob;
      mob = null;
      if (m != null && x2qg.xz82_I == map && onMap(m) && alive(m)) {
         m.xyhq_J = baseHp(m);
         m.xvkd_J = Math.min(m.xvkd_J, m.xyhq_J);
         m.x9io_V();
      }
   }

   /** Đặt lại đồng hồ: lượt tự xuất hiện kế tiếp sau một phút. */
   static void rest(long now) {
      nextAt = now + FIRST_MS;
   }

   /** Dòng theo dõi con tự xuất hiện; null nếu không có. */
   static String line(long now) {
      return mob != null && own ? "Tinh anh " + name + " " + TruyNa.clock(until - now) : null;
   }

   /** Một nhịp của tinh anh tự xuất hiện. */
   static void roam(x7cd p, long now) {
      if (mob != null && !own) {
         drop();
      }
      if (mob != null) {
         boolean here = x2qg.xz82_I == map;
         int c = check(now);
         if (c == 1) {
            reward(p);
         } else if (c == -1 && here) {
            TruyNa.show(new String[]{"Tinh anh " + name + " bị người khác hạ"}, 4000);
         } else if (c == 0 && now >= until) {
            drop();
            TruyNa.show(new String[]{"Tinh anh " + name + " đã bỏ đi"}, 4000);
         }
         return;
      }
      int t = TruyNa.tier(p);
      if (t < MIN_TIER || now < nextAt) {
         return;
      }
      if (!spawn(t)) {
         nextAt = now + 5000L;
         return;
      }
      own = true;
      until = now + LIFE_MS;
      nextAt = now + EVERY[t - MIN_TIER] * 1000L;
      TruyNa.show(new String[]{"TINH ANH: " + name + " xuất hiện ở " + AutoPaint.mapName(map) + "!"}, 5000);
   }

   private static void reward(x7cd p) {
      int[] pay = PAY[tier - MIN_TIER];
      Vector got = new Vector();
      for (int i = 0; i < LOOT[tier - MIN_TIER].length; i++) {
         int[] l = LOOT[tier - MIN_TIER][i];
         if (TruyNa.random.nextInt(1000) < l[2]) {
            TruyNa.give(p, l[0], l[1], got);
         }
      }
      p.x3u4_J = GameMod.capGold(p.x3u4_J + pay[0]);
      p.x4qd_I = (int)Math.min((long)AdminBuff.MAX_MONEY, (long)p.x4qd_I + pay[1]);
      GameMod.money(p);
      AdminBuff.refresh(p);
      TruyNa.show(TruyNa.report("Hạ tinh anh " + name + "!", "+" + Num.brief((long)pay[0]) + " vàng, +" + pay[1] + " ngọc", got), 6000);
   }

   static void killed(x9io m) {
      if (m == mob) {
         slain = true;
      }
   }

   /** x4jp gọi khi quái ra đòn, thay cho máu đầy của nó (xem patch_game.py). */
   public static long damageHp(x9io m) {
      return m != null && m == mob ? damage : m.xyhq_J;
   }

   /** Tên trên đầu con tinh anh. */
   static void paint(xrin g) {
      x9io m = mob;
      if (m != null && x2qg.xz82_I == map && alive(m)) {
         TruyNa.label(g, xfp4.xa7i_xfp4, "Tinh anh " + name, m.x1oh_I - x1at.x9xs_I, m.xv4z_I - x1at.x1oh_I - 56);
      }
   }
}
