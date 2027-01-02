package mod;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import java.util.Vector;
import javax.microedition.lcdui.Canvas;
import javax.microedition.lcdui.Displayable;
import javax.microedition.util.ContextHolder;
import x.xab6;

/** Phần riêng của bản Android cho menu mới: gọi lại các hàm có sẵn trong AdminMenu. */
final class HostImpl extends Host implements Runnable {
    private static final String SPEED = "javax.microedition.shell.GameSpeed";
    private final Object clipLock = new Object();
    private int clipOp;
    private String clipArg;
    private String clipRes;
    private boolean clipOk;
    private boolean clipDone;

    /** Chiều cao khung: Pixel khoảng 360 điểm rồi phóng nguyên lần; HD theo màn hình, từ 720 (game mới dùng ảnh x3) tới 1080. */
    private static final int PIXEL_H = 360, HD_MIN_W = 1280, HD_MIN_H = 720, HD_MAX_H = 1080;

    /** Chưa chọn thì giữ cỡ khung trong cấu hình có sẵn của app. */
    public void screen(int mode) {
        // lúc này màn hình có thể chưa kịp xoay ngang
        int a = ContextHolder.getDisplayWidth(), b = ContextHolder.getDisplayHeight();
        int w = Math.max(a, b), h = Math.min(a, b);
        if (mode == GfxMode.PIXEL) {
            int k = Math.max(1, Math.round(h / (float) PIXEL_H));
            Displayable.setVirtualSize((w + k - 1) / k, (h + k - 1) / k);
            Canvas.setFilterBitmap(false);
        } else if (mode == GfxMode.HD) {
            double s = Math.max(Math.min(1.0, HD_MAX_H / (double) h), Math.max(HD_MIN_H / (double) h, HD_MIN_W / (double) w));
            Displayable.setVirtualSize((int) Math.ceil(w * s), (int) Math.ceil(h * s));
            Canvas.setFilterBitmap(s != 1.0);
        }
        boolean hd = Displayable.getVirtualWidth() >= HD_MIN_W && Displayable.getVirtualHeight() >= HD_MIN_H;
        System.setProperty("nro.gfx", hd ? "hd" : "pixel");
    }

    private static void fail(String what, Throwable t) {
        ModLog.logError("HostImpl." + what, t);
        xab6.x3u4("Chưa làm được: " + t.getMessage());
    }

    public Vector bosses(int group) {
        try {
            return AdminMenu.bossRows(group);
        } catch (Throwable t) {
            fail("bosses", t);
            return new Vector();
        }
    }

    public String[] petNames() {
        return AdminMenu.PET_TYPE_NAMES;
    }

    public void goBoss(int id) {
        try {
            AdminMenu.teleportToBoss(id);
        } catch (Throwable t) {
            fail("goBoss", t);
        }
    }

    public void bossPanel(int group) {
        try {
            AdminMenu.openBossListPanel(group == ALL_MINI ? "Mini Boss" : "Boss", group);
        } catch (Throwable t) {
            fail("bossPanel", t);
        }
    }

    public void givePet(int kind) {
        try {
            AdminMenu.givePetByType(kind);
        } catch (Throwable t) {
            fail("givePet", t);
        }
    }

    public void dragonBalls() {
        try {
            AdminMenu.giveDragonBalls();
        } catch (Throwable t) {
            fail("dragonBalls", t);
        }
    }

    public void osinShop() {
        try {
            AdminMenu.openOsinNativeShop();
        } catch (Throwable t) {
            fail("osinShop", t);
        }
    }

    public void lyTieuNuong() {
        try {
            AdminMenu.openLyTieuNuongMenu();
        } catch (Throwable t) {
            fail("lyTieuNuong", t);
        }
    }

    public void keoBuaBao() {
        try {
            AdminMenu.openLtnKbbBetMenu();
        } catch (Throwable t) {
            fail("keoBuaBao", t);
        }
    }

    public void conSo() {
        try {
            AdminMenu.openLtnLuckyNumForm();
        } catch (Throwable t) {
            fail("conSo", t);
        }
    }

    public void chonAi() {
        try {
            AdminMenu.openLtnChonAiDayMenu();
        } catch (Throwable t) {
            fail("chonAi", t);
        }
    }

    public int speed() {
        try {
            return ((Integer) Class.forName(SPEED).getMethod("getMultiplierQuarterUnits").invoke(null)).intValue();
        } catch (Throwable t) {
            return 4;
        }
    }

    public void setSpeed(int quarter) {
        try {
            Class.forName(SPEED).getMethod("setMultiplierQuarterUnits", int.class).invoke(null, Integer.valueOf(quarter));
        } catch (Throwable t) {
            fail("setSpeed", t);
        }
    }

    public boolean unlocked() {
        return AdminMenu.isCheatUnlocked();
    }

    public String botName(int seed) {
        return BotNameGen.getName(seed);
    }

    public void lock() {
        AdminMenu.openDisableCheatConfirm();
    }

    private static Context getAndroidContext() {
        try {
            Context ctx = ContextHolder.getActivity();
            if (ctx != null) return ctx;
        } catch (Throwable ignored) {}
        try {
            return ContextHolder.getAppContext();
        } catch (Throwable ignored) {
            return null;
        }
    }

    public boolean hasClipboard() {
        return getAndroidContext() != null;
    }

    private void runClipboardOp() {
        boolean ok = false;
        String res = null;
        try {
            Context ctx = getAndroidContext();
            if (ctx != null) {
                ClipboardManager cm = (ClipboardManager) ctx.getSystemService(Context.CLIPBOARD_SERVICE);
                if (cm != null) {
                    if (clipOp == 1) {
                        cm.setPrimaryClip(ClipData.newPlainText("NRO Save", clipArg == null ? "" : clipArg));
                        ok = true;
                    } else if (clipOp == 2) {
                        ClipData cd = cm.getPrimaryClip();
                        if (cd != null && cd.getItemCount() > 0) {
                            CharSequence cs = cd.getItemAt(0).coerceToText(ctx);
                            if (cs != null) res = cs.toString();
                        }
                        ok = true;
                    }
                }
            }
        } catch (Throwable t) {
            ModLog.logError("HostImpl.clipboard", t);
        }
        synchronized (clipLock) {
            clipOk = ok;
            clipRes = res;
            clipDone = true;
            clipLock.notifyAll();
        }
    }

    public void run() {
        runClipboardOp();
    }

    private boolean invokeClipboard(int op, String arg) {
        if (getAndroidContext() == null) return false;
        synchronized (clipLock) {
            clipOp = op;
            clipArg = arg;
            clipRes = null;
            clipOk = false;
            clipDone = false;
            Looper main = Looper.getMainLooper();
            if (main == null || Looper.myLooper() == main) {
                runClipboardOp();
                return clipOk;
            }
            new Handler(main).post(this);
            long deadline = System.currentTimeMillis() + 800L;
            while (!clipDone) {
                long left = deadline - System.currentTimeMillis();
                if (left <= 0L) break;
                try {
                    clipLock.wait(left);
                } catch (InterruptedException ignored) {
                    break;
                }
            }
            return clipOk;
        }
    }

    public boolean copyText(String s) {
        return invokeClipboard(1, s);
    }

    public String pasteText() {
        invokeClipboard(2, null);
        synchronized (clipLock) {
            return clipRes;
        }
    }
}
