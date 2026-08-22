package net.akabox.enhancedenchantbook.enchantment;

import org.bukkit.ChatColor;

/**
 * エンチャントのレア度 (Tier) 定義
 */
public enum EnchantmentTier {
    COMMON("コモン", "Common", ChatColor.WHITE, 100),
    UNCOMMON("アンコモン", "Uncommon", ChatColor.GREEN, 60),
    RARE("レア", "Rare", ChatColor.AQUA, 30),
    EPIC("エピック", "Epic", ChatColor.LIGHT_PURPLE, 15),
    LEGENDARY("レジェンダリー", "Legendary", ChatColor.GOLD, 5),
    MYTHIC("ミシック", "Mythic", ChatColor.RED, 1);

    private final String displayNameJa;
    private final String displayNameEn;
    private final ChatColor color;
    private final int defaultWeight;

    EnchantmentTier(String displayNameJa, String displayNameEn, ChatColor color, int defaultWeight) {
        this.displayNameJa = displayNameJa;
        this.displayNameEn = displayNameEn;
        this.color = color;
        this.defaultWeight = defaultWeight;
    }

    public String getDisplayName(String lang) {
        return "ja".equalsIgnoreCase(lang) ? displayNameJa : displayNameEn;
    }

    public ChatColor getColor() {
        return color;
    }

    public int getDefaultWeight() {
        return defaultWeight;
    }
}
