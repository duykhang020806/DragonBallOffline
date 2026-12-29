package mod;

import java.util.Random;
import java.util.Vector;
import x.x5j3;
import x.xav5;

public final class SmartBotAI implements x5j3 {
    private static final int STATE_IDLE = 0;
    private static final int STATE_APPROACHING = 1;
    private static final int STATE_TAUNTING = 2;
    private static final int STATE_INVITING = 3;

    private static final int CMD_ACCEPT_PK = 9101;
    private static final int CMD_NOOP = 9102;

    private static final SmartBotAI INSTANCE = new SmartBotAI();
    private static final Random RNG = new Random();

    private static final String[] TAUNT_CHATS = {
        "pk ko ku",
        "solo 1 ván ko bạn",
        "test dame tí ko",
        "làm ván giao hữu ko bro",
        "ra đây làm ván nào",
        "đứng đó làm gì, pk ko",
        "giao lưu vài chiêu ko",
        "solo nhẹ ván ko"
    };

    private static final String[] ACCEPT_REQ_CHATS = {
        "tui nè",
        "solo đi",
        "đây nè bạn",
        "làm ván luôn"
    };

    private static final String[] EXPIRE_CHATS = {
        "sợ à =))",
        "thôi để lần sau",
        "gà thế",
        "chán ghê"
    };

    private static final String[] WIN_CHATS = {
        "gà quá bro =))",
        "còn non lắm",
        "gg nhé",
        "tập thêm đi bạn"
    };

    private static final String[] LOSE_CHATS = {
        "mạnh thế",
        "cay thế",
        "ảo thật đấy",
        "chịu thua luôn"
    };

    private static int lastMapId = -1;
    private static long lastNow = 0L;
    private static long nextCheckAt = 0L;
    private static int activeBotId = -1;
    private static int state = STATE_IDLE;
    private static long stateSince = 0L;
    private static long tauntDelayMs = 2000L;
    private static boolean pendingChatTrigger = false;
    private static boolean chatTriggeredRun = false;
    private static Object lastInvitePopup = null;
    private static int idleTickCounter = 0;

    private SmartBotAI() {}

    private static String pick(String[] arr) {
        return arr[RNG.nextInt(arr.length)];
    }

    private static void chat(Object ch, String msg) {
        if (ch == null || msg == null) return;
        try {
            XAccess.callCharChat(ch, msg);
        } catch (Throwable ignored) {}
    }

    private static void resetToIdle(long now, long cooldownMin, long cooldownSpan, boolean clearPopup) {
        if (clearPopup && lastInvitePopup != null) {
            try {
                Object scr = XAccess.callGetScreen();
                if (scr != null && XAccess.getInvitePopup(scr) == lastInvitePopup) {
                    XAccess.setInvitePopup(scr, null);
                }
            } catch (Throwable ignored) {}
        }
        state = STATE_IDLE;
        activeBotId = -1;
        stateSince = 0L;
        chatTriggeredRun = false;
        lastInvitePopup = null;
        nextCheckAt = now + cooldownMin + RNG.nextInt((int) cooldownSpan + 1);
    }

    private static boolean isPlayerAlive(Object ch) {
        if (ch == null) return false;
        int st = XAccess.getCharStatus(ch);
        if (st == 5) return false;
        return XAccess.getCharHp(ch) > 0L;
    }

    private static boolean isBotEligible(int botId) {
        if (botId <= 0) return false;
        try {
            Object bot = XAccess.callGetBotChar(botId);
            if (bot == null) return false;
            if (!isPlayerAlive(bot)) return false;
            if (XAccess.getCharFlagVkd(bot)) return false;
            Object stObj = XAccess.callGetBotState(botId, false);
            if (stObj == null) return false;
            byte active = XAccess.getBotActive(stObj);
            byte role = XAccess.getBotRole(stObj);
            byte st = XAccess.getBotState(stObj);
            if (active != 1) return false;
            if (role != 1 && role != 2) return false;
            if (st == 3) return false;
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static int findCandidateBot(Object player, boolean nearestOnly) {
        try {
            Object listObj = XAccess.getMapChars();
            if (!(listObj instanceof Vector)) return -1;
            Vector chars = (Vector) listObj;
            int px = XAccess.getCharX(player);
            int n = chars.size();
            int bestId = -1;
            int bestDist = Integer.MAX_VALUE;
            int[] pool = nearestOnly ? null : new int[Math.min(n, 32)];
            int poolCount = 0;

            for (int i = 0; i < n; i++) {
                Object ch = chars.elementAt(i);
                if (ch == null || ch == player) continue;
                int id = XAccess.getCharId(ch);
                if (!isBotEligible(id)) continue;
                int dx = Math.abs(px - XAccess.getCharX(ch));
                if (nearestOnly) {
                    if (dx < bestDist) {
                        bestDist = dx;
                        bestId = id;
                    }
                } else {
                    if (dx <= 500 && poolCount < pool.length) {
                        pool[poolCount++] = id;
                    }
                }
            }
            if (nearestOnly) return bestId;
            if (poolCount <= 0) return -1;
            return pool[RNG.nextInt(poolCount)];
        } catch (Throwable ignored) {
            return -1;
        }
    }

    private static boolean isBusyForInvite() {
        try {
            if (XAccess.getActiveDuel() != null) return true;
            if (XAccess.getSpecialEvent() != null) return true;
            if (XAccess.callIsLanBusy()) return true;
            if (XAccess.callIsEventBusy()) return true;
            return false;
        } catch (Throwable ignored) {
            return true;
        }
    }

    private static String getBotName(int botId, Object botChar) {
        try {
            Object prof = XAccess.callGetBotProfile(botId);
            if (prof != null) {
                String n = XAccess.getBotName(prof);
                if (n != null && n.length() > 0) return n;
            }
            if (botChar != null) {
                String n = XAccess.getCharName(botChar);
                if (n != null && n.length() > 0) return n;
            }
        } catch (Throwable ignored) {}
        return "bot";
    }

    public static void tick(int currentMapId, long now) {
        try {
            lastNow = now;

            if (currentMapId != lastMapId) {
                lastMapId = currentMapId;
                pendingChatTrigger = false;
                resetToIdle(now, 60000L, 60000L, false);
                return;
            }

            Object player = XAccess.callGetMyChar();
            boolean blocked = isBusyForInvite() || !isPlayerAlive(player);
            if (blocked) {
                if (state != STATE_IDLE) {
                    resetToIdle(now, 60000L, 60000L, true);
                }
                return;
            }

            if (state == STATE_IDLE) {
                if (pendingChatTrigger) {
                    pendingChatTrigger = false;
                    int botId = findCandidateBot(player, true);
                    if (botId > 0) {
                        Object bot = XAccess.callGetBotChar(botId);
                        if (bot != null) {
                            activeBotId = botId;
                            state = STATE_APPROACHING;
                            stateSince = now;
                            chatTriggeredRun = true;
                            chat(bot, pick(ACCEPT_REQ_CHATS));
                        }
                    }
                    return;
                }
                idleTickCounter++;
                if (idleTickCounter % 10 != 0) return;
                if (now < nextCheckAt) return;
                if (RNG.nextInt(100) >= 30) {
                    nextCheckAt = now + 60000L + RNG.nextInt(60001);
                    return;
                }
                int botId = findCandidateBot(player, false);
                if (botId <= 0) {
                    nextCheckAt = now + 60000L + RNG.nextInt(60001);
                    return;
                }
                activeBotId = botId;
                state = STATE_APPROACHING;
                stateSince = now;
                chatTriggeredRun = false;
                return;
            }

            if (state == STATE_APPROACHING) {
                if (now - stateSince > 8000L || !isBotEligible(activeBotId)) {
                    resetToIdle(now, 60000L, 60000L, false);
                    return;
                }
                Object bot = XAccess.callGetBotChar(activeBotId);
                if (bot == null) {
                    resetToIdle(now, 60000L, 60000L, false);
                    return;
                }
                int px = XAccess.getCharX(player);
                int py = XAccess.getCharY(player);
                int bx = XAccess.getCharX(bot);
                int by = XAccess.getCharY(bot);
                int dx = px - bx;
                int absDx = Math.abs(dx);
                XAccess.setCharDir(bot, dx >= 0 ? 1 : -1);
                if (absDx > 50) {
                    int step = Math.min(12, absDx - 45);
                    int nx = bx + (dx > 0 ? step : -step);
                    nx = XAccess.callClampX(nx);
                    int ny = by;
                    int g = XAccess.callSnapGround(bot, nx, py);
                    if (g >= 0) ny = g;
                    XAccess.setCharX(bot, nx);
                    XAccess.setCharY(bot, ny);
                    XAccess.setCharCxSend(bot, nx);
                    XAccess.setCharCySend(bot, ny);
                    XAccess.setCharStatus(bot, 2);
                    return;
                }
                XAccess.setCharStatus(bot, 1);
                if (!chatTriggeredRun) {
                    chat(bot, pick(TAUNT_CHATS));
                }
                state = STATE_TAUNTING;
                stateSince = now;
                tauntDelayMs = 1500L + RNG.nextInt(1001);
                return;
            }

            if (state == STATE_TAUNTING) {
                if (!isBotEligible(activeBotId)) {
                    resetToIdle(now, 60000L, 60000L, false);
                    return;
                }
                Object bot = XAccess.callGetBotChar(activeBotId);
                if (bot == null) {
                    resetToIdle(now, 60000L, 60000L, false);
                    return;
                }
                int dx = XAccess.getCharX(player) - XAccess.getCharX(bot);
                XAccess.setCharDir(bot, dx >= 0 ? 1 : -1);
                XAccess.setCharStatus(bot, 1);

                long elapsed = now - stateSince;
                if (elapsed < tauntDelayMs) return;

                Object scr = XAccess.callGetScreen();
                if (scr == null) {
                    resetToIdle(now, 60000L, 60000L, false);
                    return;
                }
                if (XAccess.getInvitePopup(scr) != null) {
                    if (elapsed > tauntDelayMs + 4000L) {
                        resetToIdle(now, 60000L, 60000L, false);
                    }
                    return;
                }

                String botName = getBotName(activeBotId, bot);
                String msg = botName + " muốn thách đấu với bạn.";
                xav5 yesCmd = new xav5("Đồng ý", INSTANCE, CMD_ACCEPT_PK, new Integer(activeBotId));
                xav5 dummyCmd = new xav5("", INSTANCE, CMD_NOOP, null);
                Object popup = XAccess.newX1uf();
                XAccess.callPopupShow(popup, msg, yesCmd, dummyCmd);
                XAccess.setPopupTimer(popup, 20);
                XAccess.setInvitePopup(scr, popup);
                lastInvitePopup = popup;
                state = STATE_INVITING;
                stateSince = now;
                return;
            }

            if (state == STATE_INVITING) {
                Object scr = XAccess.callGetScreen();
                if (scr == null || XAccess.getInvitePopup(scr) != lastInvitePopup) {
                    Object bot = XAccess.callGetBotChar(activeBotId);
                    if (bot != null && isPlayerAlive(bot)) {
                        chat(bot, pick(EXPIRE_CHATS));
                    }
                    resetToIdle(now, 180000L, 180000L, false);
                }
            }
        } catch (Throwable ignored) {}
    }

    public static void onPlayerChat(String text) {
        if (text == null) return;
        String s = text.trim().toLowerCase();
        if (s.length() == 0 || s.length() > 40) return;
        boolean matched = s.equals("pk")
                || s.equals("solo")
                || s.equals("ai pk")
                || s.equals("pk ko")
                || s.equals("solo ko")
                || s.equals("thách đấu")
                || s.equals("thach dau")
                || s.equals("giao hữu")
                || s.equals("giao huu")
                || s.startsWith("pk ")
                || s.endsWith(" pk")
                || s.indexOf(" pk ") >= 0
                || s.startsWith("solo ")
                || s.endsWith(" solo")
                || s.indexOf(" solo ") >= 0
                || s.indexOf("thách đấu") >= 0
                || s.indexOf("giao hữu") >= 0;
        if (matched && state == STATE_IDLE) {
            pendingChatTrigger = true;
        }
    }

    public static void onDuelEnded(int botId, boolean playerWon, int mapId, long now) {
        if (botId <= 0) return;
        try {
            if (mapId != lastMapId) return;
            Object bot = XAccess.callGetBotChar(botId);
            if (bot == null) return;
            if (playerWon) {
                chat(bot, pick(LOSE_CHATS));
                AdminMenu.queueBotCapsuleLeave(botId, mapId, now);
            } else {
                chat(bot, pick(WIN_CHATS));
            }
        } catch (Throwable ignored) {}
    }

    public void x3u4(int idAction, Object p) {
        try {
            if (idAction != CMD_ACCEPT_PK) return;
            if (!(p instanceof Integer)) return;
            int botId = ((Integer) p).intValue();
            long now = lastNow;
            resetToIdle(now, 180000L, 180000L, true);
            AdminMenu.acceptBotChallengeNow(botId, lastMapId, 0L);
        } catch (Throwable ignored) {}
    }
}
