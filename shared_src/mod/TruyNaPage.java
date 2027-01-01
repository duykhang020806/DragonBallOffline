package mod;

import java.util.Vector;
import x.*;

/** Màn bảng truy nã, mở từ menu mod (nút mép phải hoặc phím M). */
final class TruyNaPage extends Page {
   private static final int TAKE = 1;
   private static final int GIVE_UP = 2;
   private static final int REROLL = 3;
   private static final int REFILL = 4;

   private long askedAt;

   public String title() {
      TruyNa.Record r = TruyNa.record();
      return r == null ? "BẢNG TRUY NÃ" : "TRUY NÃ: đã xong " + r.done + ", chuỗi " + r.streak;
   }

   public void tick() {
      TruyNa.Record r = TruyNa.record();
      long now = System.currentTimeMillis();
      if (r != null && r.job == null && r.offers.size() < TruyNa.OFFERS && now - this.askedAt > 1500L) {
         this.askedAt = now;
         this.ask(REFILL, 0, null);
      }
   }

   public int size() {
      TruyNa.Record r = TruyNa.record();
      if (r == null) {
         return 1;
      }
      return r.job != null ? 2 : (r.offers.size() == 0 ? 1 : r.offers.size() + 1);
   }

   private static TruyNa.Job offer(TruyNa.Record r, int i) {
      return r.job == null && i < r.offers.size() ? (TruyNa.Job)r.offers.elementAt(i) : null;
   }

   public int icon(int i) {
      TruyNa.Record r = TruyNa.record();
      return r == null || r.job != null || i < r.offers.size() ? 441 : 457;
   }

   public String name(int i) {
      TruyNa.Record r = TruyNa.record();
      if (r == null) {
         return "Chưa dùng được";
      }
      if (r.job == null && r.offers.size() == 0) {
         return "Chưa có việc nào";
      }
      if (r.job != null) {
         return i == 0 ? TruyNa.title(r.job) : "Bỏ việc";
      }
      TruyNa.Job j = offer(r, i);
      return j != null ? TruyNa.title(j) : "Đổi lượt";
   }

   public String note(int i) {
      TruyNa.Record r = TruyNa.record();
      x7cd p = AdminBuff.player;
      if (r == null) {
         return TruyNa.guest() ? "Máy khách LAN không nhận được việc" : "Chờ vào game";
      }
      if (r.job == null && r.offers.size() == 0) {
         return "Làm nhiệm vụ chính để mở map săn quái rồi quay lại";
      }
      if (r.job != null) {
         return i == 0 ? "Còn " + TruyNa.clock(r.job.until - System.currentTimeMillis()) + " - " + r.job.have + "/" + r.job.need
            + " - " + AutoPaint.mapName(r.job.map) : "Chuỗi thắng về 0";
      }
      TruyNa.Job j = offer(r, i);
      return j != null ? TruyNa.detail(j) + ". Thưởng " + TruyNa.payText(j, r.streak)
         : "Ba việc khác, giá " + Num.brief(TruyNa.rerollCost(p)) + " vàng";
   }

   public String side(int i) {
      TruyNa.Record r = TruyNa.record();
      if (r == null || r.job == null && r.offers.size() == 0) {
         return null;
      }
      if (r.job != null) {
         return i == 1 ? "Bỏ" : null;
      }
      return i < r.offers.size() ? "Nhận" : "Đổi";
   }

   public void press(int i, boolean side) {
      TruyNa.Record r = TruyNa.record();
      if (r == null || r.job == null && r.offers.size() == 0) {
         return;
      }
      if (r.job != null) {
         if (i == 1 && this.sure(i, "bỏ việc đang làm")) {
            this.ask(GIVE_UP, 0, null);
         }
         return;
      }
      TruyNa.Job j = offer(r, i);
      if (j == null) {
         if (this.sure(i, "đổi lượt")) {
            this.ask(REROLL, 0, null);
         }
      } else if (this.sure(i, "nhận việc này")) {
         Vector v = new Vector();
         v.addElement(j);
         this.ask(TAKE, 0, v);
      }
   }

   public void run(x7cd p, int cmd, int arg, Vector list) {
      switch (cmd) {
         case TAKE:
            TruyNa.take((TruyNa.Job)list.elementAt(0));
            BuffScr.shut();
            break;
         case GIVE_UP:
            TruyNa.giveUp();
            break;
         case REROLL:
            TruyNa.reroll(p);
            break;
         default:
            TruyNa.refill(p);
      }
   }
}
