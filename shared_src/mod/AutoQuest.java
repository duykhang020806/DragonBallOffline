package mod;

import x.*;

/**
 * Auto nhiệm vụ: đọc bước hiện tại của nhiệm vụ chính rồi tự tới map, đánh quái, nhặt đồ, gặp NPC.
 * Đánh và nhặt do AutoHunt làm; lớp này chỉ cho biết cần con nào, món nào.
 */
final class AutoQuest {
   private static final int FIRST = 1;
   private static final int LAST = 8;

   private static final int DRUMSTICK = 73;
   private static final int STRANGE_CHILD = 78;
   private static final int BALL_7 = 20;
   /** Đùi gà nướng ở nhà, có từ nhiệm vụ 3, ăn vào hồi HP và KI. */
   private static final int ROAST = 74;

   /**
    * Bãi lên sức mạnh theo hành tinh: quái cấp 2, 200 HP. Sức mạnh nhận được tính theo sát thương và chênh lệch cấp,
    * nên dưới 40.000 sức mạnh đánh quái yếu này cũng nhanh bằng quái trâu mà không gục.
    */
   private static final int[] SPOT = {1, 8, 15};

   /** Nho tím hồi 100% thể lực, nho xanh 20%. */
   private static final int[] GRAPES = {211, 212};
   /** Làng có Bunma, Dende, Appule: bán Nho tím giá 1 ngọc. Số cửa hàng là hành tinh + 1. */
   private static final int[] VILLAGE = {0, 7, 14};
   private static final int GEM = 1;
   /** Mỗi đòn tốn 1 thể lực, mỗi phút hồi 30: cạn thì nghỉ tới mức này rồi mới đi đánh tiếp. */
   private static final int RESTED = 150;

   private static final int MAX_TRY = 5;
   private static final int MAX_DEATH = 3;

   private static int stepKey = -1;
   private static int tries;
   private static int deaths;
   private static long goAt;
   private static long talkAt;
   private static long homeAt;
   private static long deadAt;
   private static boolean wasDead;
   /** Đã ở đúng map của bước này, AutoHunt được đánh và nhặt. */
   private static boolean ready;
   /** Đang về nhà ăn đùi gà cho đầy máu. */
   private static boolean healing;
   /** Đang ở nhà chờ hồi thể lực. */
   private static boolean resting;
   private static long shopWait;
   /** Map vừa thấy boss thì tránh tới lúc này, theo số map. */
   private static long[] bossUntil = new long[256];
   private static long healAt;
   private static long healWait;
   private static long pickAt;
   /** Số lần phải bỏ dở (về hồi máu hoặc gục) từ lúc bước này tiến thêm lần cuối. */
   private static int fails;
   private static int count;
   /** Chưa đủ sức cho bước này thì luyện tới mức sức mạnh này rồi làm tiếp, 0 = không cần. */
   private static long trainTo;
   /** Lời thoại do chính auto bấm ra, tự đóng sau một lúc. */
   private static x004 talk;
   private static long talkShownAt;

   static boolean on() {
      return AutoSet.on[AutoSet.QUEST];
   }

   /** Lý do chưa bật được, null = bật được. */
   static String why(x7cd p) {
      if (p.xi3g_I < FIRST) {
         return "Hãy làm xong nhiệm vụ đầu tiên rồi bật Auto nhiệm vụ";
      }
      return p.xi3g_I > LAST ? "Auto nhiệm vụ mới làm được tới nhiệm vụ " + LAST : null;
   }

   static void reset() {
      stepKey = -1;
      tries = 0;
      deaths = 0;
      wasDead = false;
      ready = false;
      healing = false;
      resting = false;
      shopWait = 0L;
      bossUntil = new long[256];
      healWait = 0L;
      fails = 0;
      trainTo = 0L;
      talk = null;
   }

   private static void stop(String why) {
      reset();
      AutoSet.stop(AutoSet.QUEST, "Dừng Auto nhiệm vụ: " + why);
   }

   // ---------------------------------------------------------------- AutoHunt hỏi

   /** Đang cần đánh quái. */
   static boolean hunting() {
      return on() && ready;
   }

   /** Món nhiệm vụ cần nhặt ở bước này, -1 = không có. */
   static int item() {
      if (on() && healing) {
         return ROAST;
      }
      x7cd p = on() && ready ? AdminBuff.now() : null;
      if (p == null) {
         return -1;
      }
      int q = p.xi3g_I;
      int s = p.x3u4_S;
      return q == 2 && s == 0 ? DRUMSTICK : (q == 3 && s == 1 ? STRANGE_CHILD : (q == 8 && s == 1 ? BALL_7 : -1));
   }

   static boolean wants(x9io m) {
      x7cd p = AdminBuff.now();
      if (p == null) {
         return false;
      }
      if (training(p)) {
         return m.x7ug_I != 0;
      }
      // Quái được tính cho bước này, hoặc quái rơi ra món của bước này
      return xeor.x3u4_Z(p, m) || xeor.x3u4_I(p, m.x7ug_I) >= 0;
   }

   // ---------------------------------------------------------------- bước hiện tại

   /** Sức mạnh bước này đòi, -1 = không phải bước luyện sức mạnh. */
   private static long power(x7cd p) {
      return xeor.x3u4_J(p.xi3g_I, p.x3u4_S);
   }

   private static boolean training(x7cd p) {
      return power(p) >= 0L || p.x4qd_J < trainTo || isSpendStep(p) && p.xz82_J < cost(p, hitNext(p)) || xeor.x3u4_I(p) < 0 && avoided(Quest.map(p));
   }

   private static void fail(x7cd p) {
      if (!training(p) && ++fails >= 3) {
         fails = 0;
         trainTo = p.x4qd_J + Math.max(1000L, p.x4qd_J / 10L);
         AutoMod.say("Chưa đủ sức, luyện tới " + Num.brief(trainTo) + " sức mạnh rồi làm tiếp");
      }
   }

   private static int map(x7cd p) {
      if (!training(p)) {
         return Quest.map(p);
      }
      if (waiting(p) && avoided(Quest.map(p))) {
         return AutoMod.home(p);
      }
      for (int i = 0; i < SPOT.length; i++) {
         int spot = SPOT[(p.x3u4_B + i) % SPOT.length];
         if (!avoided(spot)) {
            return spot;
         }
      }
      return AutoMod.home(p);
   }

   /** Trước nhiệm vụ 3 chưa có đùi gà để hồi máu, ra bãi luyện là gục: có boss thì về nhà đợi. */
   private static boolean waiting(x7cd p) {
      return p.xi3g_I < 3;
   }

   private static boolean avoided(int map) {
      return map >= 0 && map < bossUntil.length && System.currentTimeMillis() < bossUntil[map];
   }

   /** Có boss quá sức ở map này. Bọn Pi láp (100 HP), Virut (2000 HP) cũng là boss nhưng yếu và ở lì một chỗ, không tránh. */
   private static boolean danger(xyhq me) {
      for (int i = 0; i < x1at.x004_xfi1.size(); i++) {
         xyhq c = (xyhq)x1at.x004_xfi1.elementAt(i);
         if (AutoHunt.isBoss(me, c) && AutoMod.alive(c) && c.x004_J > Math.max(5000L, me.x004_J * 10L)) {
            return true;
         }
      }
      return false;
   }

   /** Boss đánh một đòn là gục, mà auto cứ quay lại bãi cũ: thấy boss thì bỏ map này một lúc. */
   private static void watchBoss(x7cd p, xyhq me, long now) {
      int here = p.xvkd_I;
      if (here == map(p) && here < bossUntil.length && xeor.x3u4_I(p) < 0 && danger(me)) {
         bossUntil[here] = now + (waiting(p) ? 60000L : 300000L);
         goAt = 0L;
         tries = 0;
         AutoMod.say("Có boss ở " + AdminTool.mapName(here) + (waiting(p) ? ", về nhà đợi 1 phút" : ", đi luyện chỗ khác 5 phút"));
      }
   }

   private static boolean isSpendStep(x7cd p) {
      return p.xi3g_I == 3 && p.x3u4_S == 0;
   }

   // ---------------------------------------------------------------- mỗi nhịp

   static void tick(x7cd p, xyhq me, long now) {
      if (!on()) {
         return;
      }
      wasDead = false;
      ready = false;
      closeTalk(now);
      if (why(p) != null) {
         reset();
         AutoSet.stop(AutoSet.QUEST, p.xi3g_I > LAST ? "Auto nhiệm vụ đã làm xong tới nhiệm vụ " + LAST : why(p));
         return;
      }
      int key = p.xi3g_I * 100 + p.x3u4_S;
      if (key != stepKey) {
         stepKey = key;
         tries = 0;
         deaths = 0;
         fails = 0;
         trainTo = 0L;
         goAt = 0L;
         talkAt = now;
         full[0] = false;
         full[1] = false;
         AutoMod.say("Nhiệm vụ " + p.xi3g_I + ": " + Quest.brief(p));
      }
      if (p.xvkd_S != count) {
         count = p.xvkd_S;
         fails = 0;
      }
      // Đang đổi map, đang đáp xuống (đổi map lúc này thì game không mở khóa nhân vật nữa),
      // hoặc người chơi đang mở bảng, menu, lời thoại khác
      if (x6uu.xvkd_Z() || me.xvkd_Z) {
         return;
      }
      if (!AutoMenu.free() || AutoMod.held(me)) {
         // Mở ô chat hay bảng thì quái vẫn đánh, không ăn đậu là gục trong lúc đang gõ
         if (me.xyhq_J * 2L <= me.x004_J && AutoMod.beans(p.x004_axe73) > 0) {
            AutoMod.bean(p, now);
         }
         return;
      }
      watchBoss(p, me, now);
      spend(p, now);
      if (isSpendStep(p) && !training(p) || heal(p, me, now)) {
         return;
      }
      int m = map(p);
      if (m >= 0 && m != p.xvkd_I) {
         travel(m, now);
         return;
      }
      int npc = xeor.x3u4_I(p);
      if (npc >= 0 && !training(p)) {
         talk(p, me, npc, now);
      } else {
         tries = 0;
         ready = true;
      }
   }

   /** Có nho thì ăn. Ngưỡng của game: thể lực còn trên 50% thì không ăn được. */
   private static boolean eatGrape(x7cd p) {
      for (int i = 0; i < GRAPES.length; i++) {
         if (AutoMod.find(p, GRAPES[i]) >= 0) {
            AutoMod.use(GRAPES[i]);
            return true;
         }
      }
      return false;
   }

   /** Ghé làng mua 1 quả Nho tím. True = đang lo việc này, false = không mua được thì nghỉ. */
   private static boolean buyGrape(x7cd p, long now) {
      if (p.x4qd_I < 1 || now < shopWait) {
         return false;
      }
      int village = VILLAGE[p.x3u4_B];
      if (p.xvkd_I != village) {
         travel(village, now);
         return true;
      }
      int shop = xzri.xvkd_I;
      boolean special = xzri.x3u4_Z;
      xzri.xvkd_I = p.x3u4_B + 1;
      xzri.x3u4_Z = false;
      try {
         AutoMod.say(BuyDlg.buy(GRAPES[0], GEM, 1));
      } finally {
         xzri.xvkd_I = shop;
         xzri.x3u4_Z = special;
      }
      if (AutoMod.find(p, GRAPES[0]) < 0) {
         // Hành trang đầy hoặc hết ngọc: về nghỉ, lát nữa mới thử mua lại
         shopWait = now + 600000L;
         return false;
      }
      tries = 0;
      return true;
   }

   private static void harvest(x7cd p) {
      xbmw.x3u4_V(p);
      if (p.x2qg_I > 0 && AutoMod.beans(p.x004_axe73) < 10) {
         xbmw.xvkd_V();
      }
   }

   /** Máu hoặc KI cạn mà hết đậu thì về nhà ăn đùi gà, hái đậu; hết thể lực thì về nghỉ. True = đang bận hồi. */
   private static boolean heal(x7cd p, xyhq me, long now) {
      long hp = me.xyhq_J * 100L / Math.max(1L, me.x004_J);
      long ki = me.xvkd_J * 100L / Math.max(1L, me.x4qd_J);
      if (!healing) {
         // Nhân vật mới ít máu, đợi tới mức đậu trong Cài đặt thì không kịp. Bãi luyện dễ thì để dành đậu
         boolean fed = AutoMod.beans(p.x004_axe73) > 0;
         if (fed && (hp <= 50L && !training(p) || ki <= 8L && waiting(p))) {
            AutoMod.bean(p, now);
         }
         // Rời map là cả bãi quái hồi đầy máu, nên con sắp chết thì đánh nốt đã
         boolean fighting = p.xvkd_I == map(p) && p.xvkd_I != AutoMod.home(p);
         if (me.xma4_I <= 0 && xeor.x3u4_I(p) < 0) {
            if (eatGrape(p)) {
               return false;
            }
            if (buyGrape(p, now)) {
               return true;
            }
            resting = true;
         }
         if (resting) {
            AutoMod.say("Hết thể lực, về nhà nghỉ khoảng " + RESTED / 30 + " phút");
         } else if (now < healWait || (fighting ? hp > 20L && (ki > 8L || fed && waiting(p)) || ki > 8L && AutoHunt.finishing(p, hp) : hp >= 80L && ki >= 30L || xeor.x3u4_I(p) >= 0)) {
            return false;
         }
         healing = true;
         healAt = 0L;
         pickAt = now;
         if (fighting && !resting && !waiting(p)) {
            fail(p);
         }
      }
      int home = AutoMod.home(p);
      if (p.xvkd_I != home) {
         travel(home, now);
         return true;
      }
      if (healAt == 0L) {
         healAt = now;
         tries = 0;
         harvest(p);
      }
      if (resting) {
         if (me.xma4_I >= Math.min(RESTED, me.x652_S)) {
            resting = false;
            healAt = now;
            harvest(p);
         }
      } else if (hp >= 80L && ki >= 30L) {
         healing = false;
      } else if (now - healAt > (hp < 50L ? 90000L : 8000L)) {
         // Không hồi thêm được: đánh tiếp, lát nữa mới thử về lại
         healing = false;
         healWait = now + 15000L;
      } else if (waiting(p) || now - healAt > 4000L) {
         // Không có đùi gà: ăn đậu, hết thì đợi cây ở nhà ra hạt (mỗi phút một hạt). Ra bãi lúc này là gục ngay
         if (AutoMod.beans(p.x004_axe73) > 0) {
            AutoMod.bean(p, now);
         } else if (now - pickAt >= 5000L) {
            pickAt = now;
            harvest(p);
         }
      }
      return healing;
   }

   private static void travel(int m, long now) {
      if (now - goAt < 4000L) {
         return;
      }
      if (++tries > MAX_TRY) {
         stop("không tới được " + AdminTool.mapName(m));
         return;
      }
      goAt = now;
      talkAt = now;
      AdminTool.go(m);
   }

   // ---------------------------------------------------------------- NPC

   private static xkb0 find(int npc) {
      for (int i = 0; i < x1at.x9xs_xfi1.size(); i++) {
         xkb0 n = (xkb0)x1at.x9xs_xfi1.elementAt(i);
         if (n != null && n.x3u4_x5p9 != null && n.x3u4_x5p9.x3u4_I == npc) {
            return n;
         }
      }
      return null;
   }

   private static void talk(x7cd p, xyhq me, int npc, long now) {
      if (now - talkAt < 1000L) {
         return;
      }
      talkAt = now;
      xkb0 n = find(npc);
      if (++tries > MAX_TRY) {
         stop(n == null ? "không thấy NPC cần gặp ở map này" : "NPC chưa nhận bước \"" + Quest.brief(p) + "\"");
         return;
      }
      if (n == null) {
         return;
      }
      if (Math.abs(me.xvkd_I - n.xvkd_I) > 40 || Math.abs(me.xyhq_I - n.xyhq_I) > 40) {
         AutoMod.jump(me, n.xvkd_I + 24, n.xyhq_I);
         return;
      }
      x004 old = x004.x3u4_x004;
      xeor.x3u4_Z(npc);
      if (x004.x3u4_x004 != old) {
         talk = x004.x3u4_x004;
         talkShownAt = now;
      }
   }

   private static void closeTalk(long now) {
      if (talk == null || now - talkShownAt < 2500L) {
         return;
      }
      if (x004.x3u4_x004 == talk) {
         BuffScr.closeTalk(talk);
      }
      talk = null;
   }

   // ---------------------------------------------------------------- cộng tiềm năng: 60% sức đánh, 40% HP

   private static final int HP = 0;
   private static final int HIT = 2;
   /** Chỉ số đã tới trần của mức sức mạnh hiện tại: HP, sức đánh. */
   private static final boolean[] full = new boolean[2];
   private static long spendAt;

   /** Lần cộng tới là sức đánh (true) hay HP. */
   private static boolean hitNext(x7cd p) {
      // Tiềm năng đã dồn vào từng chỉ số, tính từ chỉ số lúc mới tạo nhân vật
      long hit0 = p.x3u4_B == 2 ? 15L : 10L;
      long hp0 = p.x3u4_B == 0 ? 200L : 100L;
      long n = Math.max(0L, ((long)p.x9io_I - hp0) / 20L);
      long inHp = n * (hp0 + 1000L) + 10L * n * (n - 1L);
      long inHit = 50L * Math.max(0L, (long)p.x5p9_I * p.x5p9_I - hit0 * hit0);
      return full[0] || !full[1] && inHit * 4L <= inHp * 6L;
   }

   private static long cost(x7cd p, boolean hit) {
      return hit ? 100L * p.x5p9_I : p.x9io_I + 1000L;
   }

   private static void spend(x7cd p, long now) {
      if (now - spendAt < 500L || full[0] && full[1]) {
         return;
      }
      spendAt = now;
      boolean hit = hitNext(p);
      if (p.xz82_J < cost(p, hit)) {
         return;
      }
      long had = p.xz82_J;
      x3l5.x3u4_x3l5().x3u4_V(hit ? HIT : HP, 1);
      if (p.xz82_J == had) {
         full[hit ? 1 : 0] = true;
      }
   }

   // ---------------------------------------------------------------- gục

   /** Đếm số lần gục, kể cả khi Auto hồi sinh lo việc sống lại; gục liên tiếp nhiều lần thì dừng hẳn. */
   static void died(long now) {
      if (wasDead) {
         return;
      }
      wasDead = true;
      ready = false;
      healing = false;
      resting = false;
      homeAt = now;
      x7cd p = AdminBuff.now();
      deaths = now - deadAt < 60000L && training(p) ? deaths + 1 : 1;
      deadAt = now;
      watchBoss(p, xyhq.x3u4_xyhq(), now);
      fail(p);
      // Gục ở bước nhiệm vụ thì đi luyện thêm; bãi luyện dễ nhất mà vẫn gục hoài thì chịu
      if (deaths >= MAX_DEATH) {
         stop("bạn gục " + MAX_DEATH + " lần liên tiếp, hãy mạnh thêm rồi bật lại");
         if (AutoSet.on[AutoSet.REVIVE]) {
            AutoSet.stop(AutoSet.REVIVE, "Tắt luôn Auto hồi sinh để khỏi tốn ngọc");
         }
      }
   }

   /** Về nhà sống lại, không tốn ngọc. */
   static void goHome(long now) {
      if (now - homeAt >= 3000L) {
         homeAt = now;
         x3l5.x3u4_x3l5().xv4z_V();
      }
   }
}
