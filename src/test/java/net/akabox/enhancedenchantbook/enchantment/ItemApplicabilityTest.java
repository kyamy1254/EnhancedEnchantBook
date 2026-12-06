package net.akabox.enhancedenchantbook.enchantment;

import net.akabox.enhancedenchantbook.enchantment.impl.armor.*;
import net.akabox.enhancedenchantbook.enchantment.impl.combat.*;
import net.akabox.enhancedenchantbook.enchantment.impl.farming.*;
import net.akabox.enhancedenchantbook.enchantment.impl.forestry.*;
import net.akabox.enhancedenchantbook.enchantment.impl.mining.*;
import net.akabox.enhancedenchantbook.enchantment.impl.ranged.*;
import org.bukkit.Material;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 各カスタムエンチャントの対象アイテム適合性 (canEnchantMaterial) 仕様テスト
 */
public class ItemApplicabilityTest {

    @Test
    @DisplayName("採掘範囲 (wide_mining): ツルハシ・シャベルのみ許可、その他は拒絶")
    public void testWideMiningApplicability() {
        WideMiningEnchant enchant = new WideMiningEnchant(null);
        assertTrue(enchant.canEnchantMaterial(Material.DIAMOND_PICKAXE));
        assertTrue(enchant.canEnchantMaterial(Material.NETHERITE_PICKAXE));
        assertTrue(enchant.canEnchantMaterial(Material.IRON_SHOVEL));
        assertFalse(enchant.canEnchantMaterial(Material.DIAMOND_AXE));
        assertFalse(enchant.canEnchantMaterial(Material.DIAMOND_SWORD));
        assertFalse(enchant.canEnchantMaterial(Material.DIAMOND_HOE));
        assertFalse(enchant.canEnchantMaterial(null));
    }

    @Test
    @DisplayName("一括伐採 (lumberjack): 斧のみ許可")
    public void testLumberjackApplicability() {
        LumberjackEnchant enchant = new LumberjackEnchant(null);
        assertTrue(enchant.canEnchantMaterial(Material.DIAMOND_AXE));
        assertTrue(enchant.canEnchantMaterial(Material.NETHERITE_AXE));
        assertFalse(enchant.canEnchantMaterial(Material.DIAMOND_PICKAXE));
        assertFalse(enchant.canEnchantMaterial(Material.DIAMOND_SWORD));
    }

    @Test
    @DisplayName("自動精錬 (smelting_touch): ツルハシだけを許可")
    public void testSmeltingTouchApplicability() {
        SmeltingTouchEnchant enchant = new SmeltingTouchEnchant(null);
        assertTrue(enchant.canEnchantMaterial(Material.DIAMOND_PICKAXE));
        assertFalse(enchant.canEnchantMaterial(Material.DIAMOND_SHOVEL));
        assertFalse(enchant.canEnchantMaterial(Material.DIAMOND_AXE));
        assertFalse(enchant.canEnchantMaterial(Material.DIAMOND_SWORD));
        assertFalse(enchant.canEnchantMaterial(Material.DIAMOND_HOE));
    }

    @Test
    @DisplayName("農業系 (wide_harvesting, auto_plant, wide_mowing, wide_plowing): クワを許可")
    public void testFarmingApplicability() {
        WideHarvestingEnchant harvesting = new WideHarvestingEnchant(null);
        AutoPlantEnchant autoPlant = new AutoPlantEnchant(null);
        WideMowingEnchant mowing = new WideMowingEnchant(null);
        WidePlowingEnchant plowing = new WidePlowingEnchant(null);

        Material hoe = Material.DIAMOND_HOE;
        assertTrue(harvesting.canEnchantMaterial(hoe));
        assertTrue(autoPlant.canEnchantMaterial(hoe));
        assertTrue(mowing.canEnchantMaterial(hoe));
        assertFalse(mowing.canEnchantMaterial(Material.SHEARS));
        assertFalse(mowing.canEnchantMaterial(Material.DIAMOND_SWORD));
        assertTrue(plowing.canEnchantMaterial(hoe));

        Material pickaxe = Material.DIAMOND_PICKAXE;
        assertFalse(harvesting.canEnchantMaterial(pickaxe));
        assertFalse(autoPlant.canEnchantMaterial(pickaxe));
        assertFalse(plowing.canEnchantMaterial(pickaxe));
    }

    @Test
    @DisplayName("吸血 (bloodsucking): 剣・斧を許可")
    public void testBloodsuckingApplicability() {
        BloodsuckingEnchant enchant = new BloodsuckingEnchant(null);
        assertTrue(enchant.canEnchantMaterial(Material.DIAMOND_SWORD));
        assertTrue(enchant.canEnchantMaterial(Material.NETHERITE_AXE));
        assertFalse(enchant.canEnchantMaterial(Material.BOW));
        assertFalse(enchant.canEnchantMaterial(Material.DIAMOND_PICKAXE));
    }

    @Test
    @DisplayName("棘の盾 (shield_of_thorn): 盾のみ許可")
    public void testShieldOfThornApplicability() {
        ShieldOfThornEnchant enchant = new ShieldOfThornEnchant(null);
        assertTrue(enchant.canEnchantMaterial(Material.SHIELD));
        assertFalse(enchant.canEnchantMaterial(Material.DIAMOND_SWORD));
        assertFalse(enchant.canEnchantMaterial(Material.NETHERITE_CHESTPLATE));
    }

    @Test
    @DisplayName("偏向 (deflection)・毒耐性 (anti_venom)・体力増強 (health_boost) & 盾専用 (reflection, light_shield): 適合性検証")
    public void testChestplateEnchantsApplicability() {
        DeflectionEnchant deflection = new DeflectionEnchant(null);
        AntiVenomEnchant antiVenom = new AntiVenomEnchant(null);
        HealthBoostEnchant healthBoost = new HealthBoostEnchant(null);
        ReflectionEnchant reflection = new ReflectionEnchant(null);
        LightShieldEnchant lightShield = new LightShieldEnchant(null);

        Material chest = Material.DIAMOND_CHESTPLATE;
        assertTrue(deflection.canEnchantMaterial(chest));
        assertTrue(antiVenom.canEnchantMaterial(chest));
        assertTrue(healthBoost.canEnchantMaterial(chest));

        // 偏向はチェストプレート専用に分離され盾不可、反射・軽量盾は盾専用
        assertFalse(deflection.canEnchantMaterial(Material.SHIELD));
        assertFalse(antiVenom.canEnchantMaterial(Material.SHIELD));
        assertFalse(healthBoost.canEnchantMaterial(Material.SHIELD));

        assertTrue(reflection.canEnchantMaterial(Material.SHIELD));
        assertFalse(reflection.canEnchantMaterial(chest));
        assertTrue(lightShield.canEnchantMaterial(Material.SHIELD));
        assertFalse(lightShield.canEnchantMaterial(chest));

        Material boots = Material.DIAMOND_BOOTS;
        assertFalse(deflection.canEnchantMaterial(boots));
        assertFalse(antiVenom.canEnchantMaterial(boots));
        assertFalse(healthBoost.canEnchantMaterial(boots));
    }

    @Test
    @DisplayName("自動装填 (auto_shot): クロスボウのみ許可")
    public void testAutoShotApplicability() {
        AutoShotEnchant enchant = new AutoShotEnchant(null);
        assertTrue(enchant.canEnchantMaterial(Material.CROSSBOW));
        assertFalse(enchant.canEnchantMaterial(Material.BOW));
    }

    @Test
    @DisplayName("グラップラー (grappler): クロスボウのみ許可")
    public void testGrapplerApplicability() {
        GrapplerEnchant enchant = new GrapplerEnchant(null);
        assertTrue(enchant.canEnchantMaterial(Material.CROSSBOW));
        assertFalse(enchant.canEnchantMaterial(Material.BOW));
        assertFalse(enchant.canEnchantMaterial(Material.DIAMOND_SWORD));
        assertFalse(enchant.canEnchantMaterial(null));
    }

    @Test
    @DisplayName("射撃系 (burst, bomb_shot, poison_shot, frozen_shot, harpoon_shot): 弓・クロスボウを許可")
    public void testRangedApplicability() {
        BurstEnchant burst = new BurstEnchant(null);
        BombShotEnchant bomb = new BombShotEnchant(null);
        PoisonShotEnchant poison = new PoisonShotEnchant(null);
        FrozenShotEnchant frozen = new FrozenShotEnchant(null);
        HarpoonShotEnchant harpoon = new HarpoonShotEnchant(null);

        Material bow = Material.BOW;
        Material crossbow = Material.CROSSBOW;

        for (CustomEnchant e : java.util.List.of(burst, bomb, poison, frozen, harpoon)) {
            assertTrue(e.canEnchantMaterial(bow), e.getId() + " は弓を許可すること");
            assertTrue(e.canEnchantMaterial(crossbow), e.getId() + " はクロスボウを許可すること");
            assertFalse(e.canEnchantMaterial(Material.DIAMOND_SWORD), e.getId() + " は剣を拒絶すること");
        }
    }

    @Test
    @DisplayName("暗視 (night_vision): ヘルメットのみ許可")
    public void testNightVisionApplicability() {
        NightVisionEnchant enchant = new NightVisionEnchant(null);
        assertTrue(enchant.canEnchantMaterial(Material.DIAMOND_HELMET));
        assertFalse(enchant.canEnchantMaterial(Material.DIAMOND_BOOTS));
    }

    @Test
    @DisplayName("俊足 (agility) & 反重力 (antigravity) & 飛行 (flight): ブーツのみ許可")
    public void testBootsEnchantsApplicability() {
        AgilityEnchant agility = new AgilityEnchant(null);
        AntigravityEnchant antigravity = new AntigravityEnchant(null);
        FlightEnchant flight = new FlightEnchant(null);
        AcrobaticsEnchant acrobatics = new AcrobaticsEnchant(null);

        Material boots = Material.NETHERITE_BOOTS;
        assertTrue(agility.canEnchantMaterial(boots));
        assertTrue(antigravity.canEnchantMaterial(boots));
        assertTrue(flight.canEnchantMaterial(boots));
        assertTrue(acrobatics.canEnchantMaterial(boots));

        Material leggings = Material.NETHERITE_LEGGINGS;
        assertFalse(agility.canEnchantMaterial(leggings));
        assertFalse(antigravity.canEnchantMaterial(leggings));
        assertFalse(flight.canEnchantMaterial(leggings));
        assertFalse(acrobatics.canEnchantMaterial(leggings));
        assertFalse(flight.canEnchantMaterial(Material.DIAMOND_CHESTPLATE));
        assertFalse(acrobatics.canEnchantMaterial(null));
    }

    @Test
    @DisplayName("跳躍 (leaping): 全素材のブーツのみ許可")
    public void testLeapingApplicability() {
        LeapingEnchant enchant = new LeapingEnchant(null);
        assertFalse(enchant.canEnchantMaterial(Material.DIAMOND_LEGGINGS));
        assertFalse(enchant.canEnchantMaterial(Material.NETHERITE_LEGGINGS));
        assertFalse(enchant.canEnchantMaterial(Material.DIAMOND_HELMET));
        assertFalse(enchant.canEnchantMaterial(null));
        for (Material material : Material.values()) {
            assertEquals(material.name().endsWith("_BOOTS"), enchant.canEnchantMaterial(material), material.name());
        }
        assertTrue(enchant.canEnchantMaterial(Material.DIAMOND_BOOTS));
        assertFalse(enchant.canEnchantMaterial(Material.DIAMOND_CHESTPLATE));
    }
    @Test
    @DisplayName("魂の誓約: 道具・武器・防具だけを許可し、食料・弾薬・本・ブロックを拒絶")
    void soulboundEquipmentOnly() {
        var enchant = new SoulboundEnchant(null);
        for (Material material : new Material[]{Material.DIAMOND_PICKAXE, Material.IRON_SHOVEL,
                Material.NETHERITE_AXE, Material.GOLDEN_HOE, Material.SHEARS, Material.BRUSH,
                Material.FLINT_AND_STEEL, Material.FISHING_ROD, Material.CARROT_ON_A_STICK,
                Material.WARPED_FUNGUS_ON_A_STICK, Material.DIAMOND_SWORD, Material.BOW,
                Material.CROSSBOW, Material.TRIDENT, Material.MACE, Material.TURTLE_HELMET,
                Material.IRON_CHESTPLATE, Material.LEATHER_LEGGINGS, Material.NETHERITE_BOOTS,
                Material.SHIELD, Material.ELYTRA, Material.WOLF_ARMOR, Material.DIAMOND_HORSE_ARMOR, Material.IRON_NAUTILUS_ARMOR}) {
            assertTrue(enchant.canEnchantMaterial(material), material.name());
        }
        for (Material material : new Material[]{Material.AIR, Material.CAVE_AIR, Material.VOID_AIR,
                Material.STONE, Material.APPLE, Material.ARROW, Material.TIPPED_ARROW,
                Material.SPECTRAL_ARROW, Material.FIREWORK_ROCKET, Material.BOOK,
                Material.ENCHANTED_BOOK, Material.DIAMOND, Material.SADDLE}) {
            assertFalse(enchant.canEnchantMaterial(material), material.name());
        }
        assertFalse(enchant.canEnchantMaterial(null));
        for (Material material : Material.values()) {
            if (material.name().startsWith("LEGACY_")) assertFalse(enchant.canEnchantMaterial(material));
            else if (material.name().endsWith("_SPEAR") || material.name().endsWith("_ARMOR")) assertTrue(enchant.canEnchantMaterial(material));
        }
    }
}
