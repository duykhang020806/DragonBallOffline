package mod;

import x.*;

/**
 * Hiệu ứng Tết cố định (không kiểm tra tháng):
 *  - Hoa đào hồng rơi (x4j7 type 2) + hoa mai vàng rơi (x4j7 type 7) trên các map ngoài trời.
 *  - Cây hoa mai (53) và Cây hoa đào (54) tại Làng Aru (0), Đảo Kame (5), Làng Mori (7), Làng Kakarot (14) ở layer 2.
 */
public final class SeasonalEvent {
   private static final int PETAL_PINK_ID = 2;
   private static final int PETAL_YELLOW_ID = 7;
   private static final int EFF_HOA_MAI = 53;
   private static final int EFF_HOA_DAO = 54;
   private static final long TREE_DELAY_MS = 350L;

   private static int lastMapId = -1;
   private static long mapEnterAt = 0L;
   private static boolean treesSpawned = false;

   private SeasonalEvent() {
   }

   private static boolean isIndoorMap(int mapId) {
      return mapId == 21 || mapId == 22 || mapId == 23;
   }

   private static int[] getTetTreeLayout(int mapId) {
      // {maiX, daoX, groundY}
      if (mapId == 0) {
         return new int[] { 500, 660, 432 }; // Làng Aru
      }
      if (mapId == 5) {
         return new int[] { 475, 585, 408 }; // Đảo Kame (nền cỏ xanh y = 408)
      }
      if (mapId == 7) {
         return new int[] { 520, 680, 432 }; // Làng Mori
      }
      if (mapId == 14) {
         return new int[] { 540, 720, 408 }; // Làng Kakarot
      }
      return null;
   }

   private static void ensureBgEffect(int mapId, int effId) {
      if (isIndoorMap(mapId)) {
         return;
      }
      xfi1 effs = x4j7.x3u4_xfi1;
      if (effs != null) {
         int n = effs.size();
         for (int i = 0; i < n; i++) {
            Object o = effs.elementAt(i);
            if (o instanceof x4j7 && ((x4j7) o).x3u4_I == effId) {
               return;
            }
         }
      }
      x4j7.x3u4_V(effId);
   }

   private static void spawnTetTrees(int[] layout) {
      xss0.x3u4_V(new xrzw(EFF_HOA_MAI, layout[0], layout[2], 2, -1, 1));
      xss0.x3u4_V(new xrzw(EFF_HOA_DAO, layout[1], layout[2], 2, -1, 1));
   }

   /** Chạy mỗi nhịp game trong xle6.x4qd(J)V. */
   public static void tick(int mapId, long now) {
      if (mapId != lastMapId) {
         lastMapId = mapId;
         mapEnterAt = now;
         treesSpawned = false;
      }
      ensureBgEffect(mapId, PETAL_PINK_ID);
      ensureBgEffect(mapId, PETAL_YELLOW_ID);
      if (!treesSpawned && now - mapEnterAt >= TREE_DELAY_MS) {
         int[] layout = getTetTreeLayout(mapId);
         if (layout != null) {
            spawnTetTrees(layout);
         }
         treesSpawned = true;
      }
   }
}
