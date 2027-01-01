package mod;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.Enumeration;
import java.util.Hashtable;
import java.util.Random;
import java.util.Vector;
import javax.microedition.rms.RecordStore;
import x.*;

/**
 * Bảng truy nã: chào 3 việc, chọn 1. Xong thì có thưởng, thắng liên tiếp thưởng nhân lên.
 * Tiến độ lưu riêng theo từng nhân vật. Chưa mở bảng thì không có gì xảy ra.
 * Mọi thay đổi chạy ở luồng server; màn hình chỉ đọc. Máy khách LAN không dùng được.
 */
public final class TruyNa {
   static final int HUNT = 0;

   static final String[] KIND = {"Săn có giờ"};
   /** Số việc phải xong mới mở kiểu này. */
   private static final int[] UNLOCK = {0};
   /** Bậc thấp nhất được chào kiểu này. */
   private static final int[] MIN_TIER = {1};
   /** Thưởng nhân theo kiểu việc, phần trăm. */
   private static final int[] KIND_PAY = {100};
   static final int OFFERS = 3;

   /** Sức mạnh bắt đầu của bậc 1 đến 8. */
   private static final long[] TIER_POWER = {0L, 40000L, 340000L, 1500000L, 150000000L, 5000000000L, 40000000000L, 100000000000L};
   /** Việc săn theo bậc: {map, loại quái, số con, giây}. */
   private static final int[][][] HUNTS = {
      {{1, 1, 20, 240}, {8, 2, 20, 240}, {15, 3, 20, 240}, {2, 4, 20, 240}},
      {{3, 7, 25, 270}, {4, 10, 24, 270}, {11, 8, 25, 270}, {12, 11, 24, 270}, {17, 9, 25, 270}, {18, 12, 24, 270}},
      {{27, 16, 30, 300}, {28, 16, 30, 300}, {31, 17, 30, 300}, {32, 17, 30, 300}, {35, 18, 30, 300}, {29, 13, 30, 300}, {33, 14, 30, 300}, {37, 15, 30, 300}},
      {{30, 22, 35, 330}, {34, 23, 35, 330}, {38, 24, 35, 330}, {68, 39, 35, 330}, {69, 40, 24, 330}, {71, 41, 35, 330}, {72, 42, 12, 330}},
      {{64, 43, 40, 360}, {65, 44, 36, 360}, {63, 45, 40, 360}, {66, 46, 40, 360}, {73, 48, 40, 360}, {92, 58, 40, 360}},
      {{74, 51, 45, 390}, {75, 52, 45, 390}, {77, 53, 45, 390}, {81, 50, 45, 390}, {82, 54, 45, 390}, {94, 60, 45, 390}},
      {{79, 56, 50, 420}, {80, 57, 50, 420}, {83, 55, 50, 420}, {98, 63, 50, 420}, {99, 64, 50, 420}, {100, 65, 50, 420}},
      {{107, 67, 50, 450}, {109, 68, 50, 450}, {110, 69, 50, 450}, {159, 68, 50, 450}, {161, 80, 50, 450}, {162, 81, 50, 450}}
   };
   /** Thưởng theo bậc: {vàng, ngọc, sức mạnh + tiềm năng, giá đổi lượt}. */
   private static final long[][] PAY = {
      {5000L, 1L, 300L, 1000L}, {15000L, 2L, 1000L, 3000L}, {40000L, 3L, 5000L, 8000L}, {150000L, 5L, 30000L, 30000L},
      {600000L, 8L, 200000L, 120000L}, {2000000L, 12L, 1000000L, 400000L}, {5000000L, 18L, 3000000L, 1000000L}, {12000000L, 30L, 8000000L, 2400000L}
   };
   /** Đồ thưởng theo bậc: {id, số lượng, xác suất phần nghìn}. */
   private static final int[][][] LOOT = {
      {{13, 5, 1000}, {60, 2, 300}},
      {{60, 5, 1000}, {220, 1, 150}, {225, 3, 300}},
      {{61, 5, 1000}, {221, 1, 200}, {222, 1, 200}},
      {{62, 5, 1000}, {381, 1, 250}, {383, 1, 250}},
      {{64, 5, 1000}, {382, 1, 300}, {384, 1, 300}, {443, 1, 200}},
      {{65, 5, 1000}, {987, 1, 250}, {446, 1, 200}},
      {{352, 5, 1000}, {987, 1, 300}, {18, 1, 50}},
      {{523, 5, 1000}, {861, 10, 500}, {14, 1, 20}}
   };
   /** Chuỗi thắng: thưởng vàng, ngọc, sức mạnh nhân theo phần trăm này; đồ không nhân. */
   private static final int[] STREAK_PAY = {100, 120, 140, 170, 200};
   /** Cứ đủ ngần này việc liên tiếp thì tặng thêm một Đá bảo vệ. */
   private static final int STREAK_GIFT_EVERY = 5;
   private static final int STREAK_GIFT = 987;

   /** Một việc, đang chào hoặc đang làm. */
   static final class Job {
      int kind;
      int tier;
      int map;
      int mob;
      int need;
      int have;
      int secs;
      /** Giờ thật phải xong, tính cả lúc tắt game. */
      long until;

      void write(DataOutputStream d) throws IOException {
         d.writeInt(this.kind);
         d.writeInt(this.tier);
         d.writeInt(this.map);
         d.writeInt(this.mob);
         d.writeInt(this.need);
         d.writeInt(this.have);
         d.writeInt(this.secs);
         d.writeLong(this.until);
      }

      static Job read(DataInputStream d) throws IOException {
         Job j = new Job();
         j.kind = d.readInt();
         j.tier = d.readInt();
         j.map = d.readInt();
         j.mob = d.readInt();
         j.need = d.readInt();
         j.have = d.readInt();
         j.secs = d.readInt();
         j.until = d.readLong();
         return j;
      }
   }

   /** Phần lưu của một nhân vật. */
   static final class Record {
      int done;
      int streak;
      Job job;
      final Vector offers = new Vector();
   }

   private static final String STORE = "truyna";
   private static final int VERSION = 1;
   /** "ô/tên" -> Record. */
   private static final Hashtable records = new Hashtable();
   private static final Random random = new Random();
   private static boolean loaded;

   /** Nhân vật đang chơi; null khi chưa vào game. */
   private static volatile Record now;
   private static String owner;
   private static boolean dirty;
   private static long savedAt;

   /** Chữ báo giữa màn hình, mỗi phần tử một dòng. */
   private static volatile String[] banner;
   private static long bannerUntil;
   private static volatile String status;

   // ---------------------------------------------------------------- lưu

   private static void load() {
      if (loaded) {
         return;
      }
      loaded = true;
      try {
         RecordStore s = RecordStore.openRecordStore(STORE, true);
         byte[] b = s.getNumRecords() > 0 ? s.getRecord(1) : null;
         s.closeRecordStore();
         if (b == null) {
            return;
         }
         DataInputStream d = new DataInputStream(new ByteArrayInputStream(b));
         if (d.readInt() != VERSION) {
            return;
         }
         for (int n = d.readInt(); n > 0; n--) {
            String key = d.readUTF();
            Record r = new Record();
            r.done = d.readInt();
            r.streak = d.readInt();
            r.job = d.readBoolean() ? Job.read(d) : null;
            for (int k = d.readInt(); k > 0; k--) {
               r.offers.addElement(Job.read(d));
            }
            records.put(key, r);
         }
      } catch (Exception e) {
         e.printStackTrace();
      }
   }

   private static void save() {
      dirty = false;
      savedAt = System.currentTimeMillis();
      try {
         ByteArrayOutputStream o = new ByteArrayOutputStream();
         DataOutputStream d = new DataOutputStream(o);
         d.writeInt(VERSION);
         d.writeInt(records.size());
         for (Enumeration e = records.keys(); e.hasMoreElements();) {
            String key = (String)e.nextElement();
            Record r = (Record)records.get(key);
            d.writeUTF(key);
            d.writeInt(r.done);
            d.writeInt(r.streak);
            d.writeBoolean(r.job != null);
            if (r.job != null) {
               r.job.write(d);
            }
            d.writeInt(r.offers.size());
            for (int i = 0; i < r.offers.size(); i++) {
               ((Job)r.offers.elementAt(i)).write(d);
            }
         }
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

   // ---------------------------------------------------------------- trạng thái

   static Record record() {
      return now;
   }

   /** Máy khách LAN: quái và boss thuộc máy chủ phòng, mod không đụng. */
   static boolean guest() {
      return x391.xyhq_Z();
   }

   static int tier(x7cd p) {
      int t = 1;
      for (int i = 1; i < TIER_POWER.length; i++) {
         if (p.x4qd_J >= TIER_POWER[i]) {
            t = i + 1;
         }
      }
      return t;
   }

   static long rerollCost(x7cd p) {
      return PAY[tier(p) - 1][3];
   }

   private static void enter(x7cd p) {
      String key = x15f.x3u4_x15f().x3u4_I() + "/" + p.x3u4_String;
      Record r = (Record)records.get(key);
      // Nhân vật mới tạo trùng tên người cũ: còn ở bước đầu tiên thì bỏ tiến độ cũ
      boolean fresh = p.xi3g_I == 0 && p.x3u4_S == 0 && p.x4qd_J <= 5000L;
      if (r != null && fresh && (r.done > 0 || r.job != null)) {
         records.remove(key);
         r = null;
         dirty = true;
      }
      if (key.equals(owner) && r == now && r != null) {
         return;
      }
      owner = key;
      banner = null;
      status = null;
      if (r == null) {
         // Chưa ghi gì cho tới khi người chơi mở bảng
         r = new Record();
      } else if (r.job != null && System.currentTimeMillis() >= r.job.until) {
         now = r;
         fail(r, "Hết giờ trong lúc vắng mặt");
         return;
      }
      now = r;
   }

   /** Ghi nhân vật đang chơi vào kho. */
   private static void keep() {
      records.put(owner, now);
      save();
   }

   // ---------------------------------------------------------------- mỗi nhịp

   /** GameMod.tick gọi. */
   static void tick(x7cd p) {
      if (guest() || p.x3u4_String == null || p.x3u4_String.length() == 0) {
         now = null;
         status = null;
         return;
      }
      load();
      enter(p);
      Record r = now;
      Job j = r.job;
      long time = System.currentTimeMillis();
      if (j != null) {
         if (j.have >= j.need) {
            win(p, r);
         } else if (time >= j.until) {
            fail(r, "Hết giờ");
         }
      }
      status = r.job == null ? null : line(r.job, time);
      if (dirty && time - savedAt > 1000L) {
         save();
      }
   }

   /** x6uu gọi khi người chơi hạ một con quái (bot hạ thì không tới đây). */
   public static void killed(x9io mob) {
      try {
         Record r = now;
         Job j = r == null || guest() ? null : r.job;
         if (j != null && j.kind == HUNT && mob.x7ug_I == j.mob && x2qg.xz82_I == j.map && j.have < j.need) {
            j.have++;
            dirty = true;
         }
      } catch (Exception e) {
         e.printStackTrace();
      }
   }

   // ---------------------------------------------------------------- thắng, thua

   private static void finish(Record r) {
      r.job = null;
      r.offers.removeAllElements();
      status = null;
   }

   private static void fail(Record r, String why) {
      Job j = r.job;
      finish(r);
      r.streak = 0;
      keep();
      show(new String[]{"TRUY NÃ THẤT BẠI", KIND[j.kind] + ": " + why, "Chuỗi thắng về 0"}, 6000);
   }

   private static void win(x7cd p, Record r) {
      Job j = r.job;
      finish(r);
      r.done++;
      r.streak++;
      long[] pay = PAY[j.tier - 1];
      long mul = (long)KIND_PAY[j.kind] * streakPay(r.streak);
      long gold = pay[0] * mul / 10000L;
      int gem = (int)(pay[1] * mul / 10000L);
      Vector got = new Vector();
      for (int i = 0; i < LOOT[j.tier - 1].length; i++) {
         int[] l = LOOT[j.tier - 1][i];
         if (random.nextInt(1000) < l[2]) {
            give(p, l[0], l[1], got);
         }
      }
      if (r.streak % STREAK_GIFT_EVERY == 0) {
         give(p, STREAK_GIFT, 1, got);
      }
      p.x3u4_J = GameMod.capGold(p.x3u4_J + gold);
      p.x4qd_I = (int)Math.min((long)AdminBuff.MAX_MONEY, (long)p.x4qd_I + gem);
      GameMod.money(p);
      long exp = pay[2] * mul / 10000L;
      xc6c.x3u4_V(p, exp);
      keep();
      AdminBuff.refresh(p);

      Vector lines = new Vector();
      lines.addElement("HOÀN THÀNH TRUY NÃ - chuỗi " + r.streak);
      lines.addElement("+" + Num.brief(gold) + " vàng, +" + gem + " ngọc, +" + Num.brief(exp) + " sức mạnh");
      for (int i = 0; i < got.size(); i += 2) {
         String s = (String)got.elementAt(i);
         lines.addElement(i + 1 < got.size() ? s + ", " + got.elementAt(i + 1) : s);
      }
      String[] s = new String[lines.size()];
      lines.copyInto(s);
      show(s, 8000);
   }

   static int streakPay(int streak) {
      return STREAK_PAY[Math.max(1, Math.min(streak, STREAK_PAY.length)) - 1];
   }

   /** Bỏ một món vào hành trang; ghi tên vào danh sách đã nhận. */
   static void give(x7cd p, int id, int qty, Vector got) {
      xkok t = AdminBuff.item(id);
      if (t == null) {
         return;
      }
      boolean fit = true;
      if (t.x3u4_Z) {
         fit = AdminBuff.put(p, AdminBuff.make(p, t, qty, null));
      } else {
         for (int i = 0; i < qty && fit; i++) {
            fit = AdminBuff.put(p, AdminBuff.make(p, t, 1, null));
         }
      }
      got.addElement(AdminBuff.itemName(t) + (fit ? " x" + qty : " (hành trang đầy)"));
   }

   // ---------------------------------------------------------------- chào việc, nhận, bỏ

   /** Bổ sung cho đủ 3 việc đang chào, bỏ việc không còn hợp. */
   static void refill(x7cd p) {
      Record r = now;
      if (r == null || r.job != null) {
         return;
      }
      int tier = tier(p);
      for (int i = r.offers.size() - 1; i >= 0; i--) {
         Job j = (Job)r.offers.elementAt(i);
         if (j.tier != tier || !doable(p, j)) {
            r.offers.removeElementAt(i);
         }
      }
      Vector kinds = new Vector();
      for (int k = 0; k < KIND.length; k++) {
         if (r.done >= UNLOCK[k] && tier >= MIN_TIER[k]) {
            kinds.insertElementAt(new Integer(k), random.nextInt(kinds.size() + 1));
         }
      }
      // Vòng đầu mỗi kiểu một việc; thiếu thì cùng kiểu khác mục tiêu
      for (int round = 0; round < 8 && r.offers.size() < OFFERS; round++) {
         for (int i = 0; i < kinds.size() && r.offers.size() < OFFERS; i++) {
            int k = ((Integer)kinds.elementAt(i)).intValue();
            if (round == 0 && offered(r, k)) {
               continue;
            }
            Job j = make(p, k, tier, r.offers);
            if (j != null) {
               r.offers.addElement(j);
            }
         }
      }
      keep();
   }

   private static boolean offered(Record r, int kind) {
      for (int i = 0; i < r.offers.size(); i++) {
         if (((Job)r.offers.elementAt(i)).kind == kind) {
            return true;
         }
      }
      return false;
   }

   private static boolean doable(x7cd p, Job j) {
      return xeor.xvkd_Z(p, j.map);
   }

   private static Job make(x7cd p, int kind, int tier, Vector taken) {
      Vector pick = new Vector();
      // Bậc không còn map nào đã mở thì lấy bậc dưới
      for (int b = tier; b >= 1 && pick.size() == 0; b--) {
         for (int i = 0; i < HUNTS[b - 1].length; i++) {
            int[] h = HUNTS[b - 1][i];
            Job j = new Job();
            j.map = h[0];
            j.mob = h[1];
            j.need = h[2];
            j.secs = h[3];
            add(p, j, kind, tier, taken, pick);
         }
      }
      return pick.size() == 0 ? null : (Job)pick.elementAt(random.nextInt(pick.size()));
   }

   private static void add(x7cd p, Job j, int kind, int tier, Vector taken, Vector pick) {
      j.kind = kind;
      j.tier = tier;
      if (!doable(p, j)) {
         return;
      }
      for (int i = 0; i < taken.size(); i++) {
         Job o = (Job)taken.elementAt(i);
         if (o.kind == j.kind && o.map == j.map && o.mob == j.mob) {
            return;
         }
      }
      pick.addElement(j);
   }

   static void take(Job j) {
      Record r = now;
      if (r == null || r.job != null || !r.offers.contains(j)) {
         return;
      }
      j.have = 0;
      j.until = System.currentTimeMillis() + j.secs * 1000L;
      r.job = j;
      r.offers.removeAllElements();
      keep();
      show(new String[]{"Đã nhận: " + KIND[j.kind]}, 3000);
   }

   static void giveUp() {
      Record r = now;
      if (r != null && r.job != null) {
         fail(r, "Tự bỏ việc");
      }
   }

   static void reroll(x7cd p) {
      Record r = now;
      long cost = rerollCost(p);
      if (r == null || r.job != null) {
         return;
      }
      if (p.x3u4_J < cost) {
         BuffScr.note("Không đủ " + Num.brief(cost) + " vàng để đổi lượt");
         return;
      }
      p.x3u4_J -= cost;
      GameMod.money(p);
      AdminBuff.save();
      r.offers.removeAllElements();
      refill(p);
   }

   // ---------------------------------------------------------------- chữ

   static String clock(long ms) {
      long s = Math.max(0L, (ms + 999L) / 1000L);
      return s / 60L + (s % 60L < 10L ? ":0" : ":") + s % 60L;
   }

   static String mobName(int id) {
      String[][] t = xist.x3u4_aaString;
      String s = String.valueOf(id);
      for (int i = 0; i < t.length; i++) {
         if (t[i] != null && t[i].length > 2 && s.equals(t[i][0])) {
            return t[i][2];
         }
      }
      return "quái " + id;
   }

   static String title(Job j) {
      return KIND[j.kind] + ": " + j.need + " " + mobName(j.mob);
   }

   static String detail(Job j) {
      return AutoPaint.mapName(j.map) + " - " + clock(j.secs * 1000L) + ". Thua khi hết giờ";
   }

   /** Dòng theo dõi việc đang làm. */
   static String line(Job j, long time) {
      return "Truy nã " + j.have + "/" + j.need + " " + mobName(j.mob) + " (" + AutoPaint.mapName(j.map) + ") " + clock(j.until - time);
   }

   static String payText(Job j, int streak) {
      long[] pay = PAY[j.tier - 1];
      long mul = (long)KIND_PAY[j.kind] * streakPay(streak + 1);
      return Num.brief(pay[0] * mul / 10000L) + " vàng, " + pay[1] * mul / 10000L + " ngọc, đồ";
   }

   // ---------------------------------------------------------------- vẽ

   private static void show(String[] lines, long ms) {
      bannerUntil = System.currentTimeMillis() + ms;
      banner = lines;
   }

   /** AutoPaint gọi sau khi vẽ cảnh. */
   static void paint(xrin g) {
      int x = xjcx.x652_I / 2;
      int y = 44;
      String s = status;
      if (s != null) {
         label(g, xfp4.x38g_xfp4, s, x, y);
         y += 16;
      }
      String[] b = banner;
      if (b != null && System.currentTimeMillis() < bannerUntil) {
         for (int i = 0; i < b.length; i++) {
            label(g, i == 0 ? xfp4.xa7i_xfp4 : xfp4.x38g_xfp4, b[i], x, y);
            y += 15;
         }
      }
   }

   /** Chữ canh giữa trên nền tối cho dễ đọc. */
   static void label(xrin g, xfp4 f, String s, int x, int y) {
      int w = f.x3u4_I(s) + 8;
      g.x3u4_V(2758152);
      g.x004_V(x - w / 2, y - 2, w, 15);
      f.x3u4_V(g, s, x, y, 2, xfp4.x5p9_xfp4);
   }
}
