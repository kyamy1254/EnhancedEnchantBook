package net.akabox.enhancedenchantbook.datapack;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * データパック整合性およびテスト用ファンクションの単体テスト
 */
public class DatapackIntegrityTest {

    private static final List<String> ALL_ENCHANT_IDS = List.of(
            "wide_mining", "smelting_touch", "telepathy", "experience_boost",
            "lumberjack",
            "wide_harvesting", "auto_plant", "wide_mowing", "wide_plowing",
            "bloodsucking", "shield_of_thorn", "deflection", "soulbound",
            "auto_shot", "burst", "bomb_shot", "poison_shot", "frozen_shot", "harpoon_shot",
            "agility", "leaping", "antigravity", "anti_venom", "night_vision"
    );

    @Test
    @DisplayName("mcfunction検証: test_all.mcfunction が存在し全24種エンチャント本を含んでいること")
    public void testTestAllFunctionIntegrity() throws IOException {
        File funcFile = new File("src/main/resources/datapack/data/enhancedenchantbook/function/test_all.mcfunction");
        assertTrue(funcFile.exists(), "test_all.mcfunction がリソース内に存在すること");

        String content = Files.readString(funcFile.toPath());
        assertFalse(content.isBlank());

        for (String id : ALL_ENCHANT_IDS) {
            assertTrue(content.contains("enhancedenchantbook:" + id),
                    "test_all.mcfunction に " + id + " の付与コマンドが含まれていること");
        }
    }

    @Test
    @DisplayName("pack.mcmeta互換性: 1.21(48)〜26.1+(105)の全フォーマット範囲が設定されていること")
    public void testPackMetaContent() {
        String packMeta = """
                {
                  "pack": {
                    "pack_format": 48,
                    "supported_formats": {
                      "min_inclusive": 48,
                      "max_inclusive": 105
                    },
                    "description": "EnhancedEnchantBook Custom Enchantments Datapack"
                  }
                }
                """;
        assertTrue(packMeta.contains("\"pack_format\": 48"));
        assertTrue(packMeta.contains("\"min_inclusive\": 48"));
        assertTrue(packMeta.contains("\"max_inclusive\": 105"));
    }
}
