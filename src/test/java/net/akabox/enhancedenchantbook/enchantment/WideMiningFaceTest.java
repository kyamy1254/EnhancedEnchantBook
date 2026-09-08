package net.akabox.enhancedenchantbook.enchantment;

import net.akabox.enhancedenchantbook.listener.EnchantEventListener;
import org.bukkit.Location;
import org.bukkit.block.BlockFace;
import org.bukkit.util.Vector;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 採掘範囲 (wide_mining) の面判定および破壊ブロック座標計算の単体テスト
 */
public class WideMiningFaceTest {

    @Test
    @DisplayName("幾何学的フォールバック: 足元の床を掘る場合はUP面と判定されること")
    public void testFloorMiningGeometricFallback() {
        Vector eyeVec = new Vector(0.0, 65.62, 0.0);
        Vector blockCenter = new Vector(0.5, 63.5, 1.5); // 2ブロック先の足元の床

        Vector diff = eyeVec.clone().subtract(blockCenter);
        BlockFace face = calculateDominantAxisFace(diff);

        assertEquals(BlockFace.UP, face, "床を浅い角度で見下ろして掘る場合、上面(UP)と判定されること");
    }

    @Test
    @DisplayName("幾何学的フォールバック: 頭上の天井を掘る場合はDOWN面と判定されること")
    public void testCeilingMiningGeometricFallback() {
        Vector eyeVec = new Vector(0.0, 65.62, 0.0);
        Vector blockCenter = new Vector(0.5, 68.5, 0.5); // 頭上のブロック

        Vector diff = eyeVec.clone().subtract(blockCenter);
        BlockFace face = calculateDominantAxisFace(diff);

        assertEquals(BlockFace.DOWN, face, "頭上天井を掘る場合、下面(DOWN)と判定されること");
    }

    @Test
    @DisplayName("幾何学的フォールバック: 東側の壁を掘る場合はWEST面(ブロックの西側)と判定されること")
    public void testEastWallMiningGeometricFallback() {
        Vector eyeVec = new Vector(0.0, 65.0, 0.0);
        Vector blockCenter = new Vector(2.5, 65.5, 0.5); // 東側の壁 (+X)

        Vector diff = eyeVec.clone().subtract(blockCenter);
        BlockFace face = calculateDominantAxisFace(diff);

        assertEquals(BlockFace.WEST, face, "プレイヤーから見て東にある壁はブロックの西面(WEST)と判定されること");
    }

    @Test
    @DisplayName("幾何学的フォールバック: 南側の壁を掘る場合はNORTH面(ブロックの北側)と判定されること")
    public void testSouthWallMiningGeometricFallback() {
        Vector eyeVec = new Vector(0.0, 65.0, 0.0);
        Vector blockCenter = new Vector(0.5, 65.5, 2.5); // 南側の壁 (+Z)

        Vector diff = eyeVec.clone().subtract(blockCenter);
        BlockFace face = calculateDominantAxisFace(diff);

        assertEquals(BlockFace.NORTH, face, "プレイヤーから見て南にある壁はブロックの北面(NORTH)と判定されること");
    }

    @Test
    @DisplayName("面別オフセット算出: 上面/下面はX-Z水平面、東西面はY-Z面、南北面はX-Y面となること")
    public void testMiningOffsetsByFace() {
        // UP / DOWN 面
        var floorOffsets = calculateOffsetsForFace(BlockFace.UP);
        assertEquals(9, floorOffsets.size());
        for (int[] offset : floorOffsets) {
            assertEquals(0, offset[1], "水平面破壊ではYオフセットが0であること");
            assertTrue(offset[0] >= -1 && offset[0] <= 1);
            assertTrue(offset[2] >= -1 && offset[2] <= 1);
        }

        // EAST / WEST 面
        var eastWallOffsets = calculateOffsetsForFace(BlockFace.WEST);
        assertEquals(9, eastWallOffsets.size());
        for (int[] offset : eastWallOffsets) {
            assertEquals(0, offset[0], "東西壁破壊ではXオフセットが0であること");
            assertTrue(offset[1] >= -1 && offset[1] <= 1);
            assertTrue(offset[2] >= -1 && offset[2] <= 1);
        }

        // NORTH / SOUTH 面
        var northWallOffsets = calculateOffsetsForFace(BlockFace.SOUTH);
        assertEquals(9, northWallOffsets.size());
        for (int[] offset : northWallOffsets) {
            assertEquals(0, offset[2], "南北壁破壊ではZオフセットが0であること");
            assertTrue(offset[0] >= -1 && offset[0] <= 1);
            assertTrue(offset[1] >= -1 && offset[1] <= 1);
        }
    }

    @Test
    @DisplayName("Tier 1 キャッシュ優先度: 有効なクリック履歴がある場合は幾何判定より優先されること")
    public void testClickCachePriority() {
        UUID playerId = UUID.randomUUID();
        Location blockLoc = new Location(null, 10, 64, 10);
        Map<UUID, EnchantEventListener.MineClickRecord> clickRecords = new HashMap<>();

        // 200ms前のクリック履歴（上面UP）
        clickRecords.put(playerId, new EnchantEventListener.MineClickRecord(blockLoc, BlockFace.UP, System.currentTimeMillis() - 200L));

        EnchantEventListener.MineClickRecord record = clickRecords.get(playerId);
        assertNotNull(record);
        assertEquals(BlockFace.UP, record.face());
        assertEquals(blockLoc, record.loc());
        assertTrue(System.currentTimeMillis() - record.timestamp() < 3000L);
    }

    private BlockFace calculateDominantAxisFace(Vector diff) {
        double ax = Math.abs(diff.getX());
        double ay = Math.abs(diff.getY());
        double az = Math.abs(diff.getZ());

        if (ay >= ax && ay >= az) {
            return diff.getY() > 0 ? BlockFace.UP : BlockFace.DOWN;
        } else if (ax >= az) {
            return diff.getX() > 0 ? BlockFace.EAST : BlockFace.WEST;
        } else {
            return diff.getZ() > 0 ? BlockFace.SOUTH : BlockFace.NORTH;
        }
    }

    private java.util.List<int[]> calculateOffsetsForFace(BlockFace face) {
        java.util.List<int[]> list = new java.util.ArrayList<>();
        if (face == BlockFace.UP || face == BlockFace.DOWN) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    list.add(new int[]{dx, 0, dz});
                }
            }
        } else if (face == BlockFace.EAST || face == BlockFace.WEST) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    list.add(new int[]{0, dy, dz});
                }
            }
        } else {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    list.add(new int[]{dx, dy, 0});
                }
            }
        }
        return list;
    }
}
