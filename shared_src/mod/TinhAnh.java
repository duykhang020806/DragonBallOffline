package mod;

import x.*;

/**
 * Tinh anh: một con quái của map đang đứng được tăng máu, gắn tên và hào quang. Cùng lúc chỉ một con,
 * đổi map là mất. Quái chỉ được đụng tới ở luồng server (TruyNa.tick gọi vào đây).
 */
public final class TinhAnh {
   /** Bậc thấp nhất có tinh anh. */
   static final int MIN_TIER = 2;
   /** Máu nhân theo phần trăm, bậc 2 đến 8. */
   private static final int[] HP = {250, 300, 500, 600, 700, 800, 1000};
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

   /** Chọn một con còn sống trên map đang đứng làm tinh anh. */
   static boolean spawn(int tier) {
      if (!allowed(x2qg.xz82_I)) {
         return false;
      }
      int n = 0;
      x9io pick = null;
      for (int i = 0; i < x1at.xz82_xfi1.size(); i++) {
         x9io m = (x9io)x1at.xz82_xfi1.elementAt(i);
         if (m != null && alive(m) && !m.xv4z_Z && m.x3u4_B != 1 && !m.x004_Z() && !has(NOT_MOBS, m.x7ug_I)
            && baseHp(m) > 0L && baseHp(m) <= BASE_HP_MAX && TruyNa.random.nextInt(++n) == 0) {
            pick = m;
         }
      }
      if (pick == null) {
         return false;
      }
      long base = baseHp(pick);
      int t = Math.max(MIN_TIER, tier);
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
