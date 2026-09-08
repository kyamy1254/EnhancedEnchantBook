# ==============================================================================
# EnhancedEnchantBook 全カスタムエンチャントテスト用ファンクション
# 実行方法: /function enhancedenchantbook:test_all
# ==============================================================================

tellraw @s {"text":"[EnhancedEnchantBook] 全エンチャントテストキットを付与します...","color":"aqua"}

# 1. 採掘・採取・林業・農業ツール
give @s diamond_pickaxe[enchantments={levels:{"enhancedenchantbook:wide_mining":1,"enhancedenchantbook:smelting_touch":1,"enhancedenchantbook:telepathy":1,"enhancedenchantbook:experience_boost":3}}] 1
give @s diamond_shovel[enchantments={levels:{"enhancedenchantbook:wide_mining":1,"enhancedenchantbook:smelting_touch":1,"enhancedenchantbook:telepathy":1}}] 1
give @s diamond_axe[enchantments={levels:{"enhancedenchantbook:lumberjack":1,"enhancedenchantbook:smelting_touch":1,"enhancedenchantbook:telepathy":1}}] 1
give @s diamond_hoe[enchantments={levels:{"enhancedenchantbook:wide_harvesting":1,"enhancedenchantbook:auto_plant":1,"enhancedenchantbook:wide_mowing":1,"enhancedenchantbook:wide_plowing":1}}] 1

# 2. 近接戦闘・防御装備
give @s netherite_sword[enchantments={levels:{"enhancedenchantbook:bloodsucking":3,"enhancedenchantbook:telepathy":1,"enhancedenchantbook:experience_boost":3}}] 1
give @s shield[enchantments={levels:{"enhancedenchantbook:shield_of_thorn":3}}] 1
give @s netherite_chestplate[enchantments={levels:{"enhancedenchantbook:deflection":3,"enhancedenchantbook:anti_venom":1,"enhancedenchantbook:soulbound":1}}] 1

# 3. 遠隔射撃武器 & 弾薬
give @s crossbow[enchantments={levels:{"enhancedenchantbook:auto_shot":2,"enhancedenchantbook:burst":3,"enhancedenchantbook:bomb_shot":1,"enhancedenchantbook:poison_shot":2,"enhancedenchantbook:frozen_shot":2,"enhancedenchantbook:harpoon_shot":1}}] 1
give @s bow[enchantments={levels:{"enhancedenchantbook:burst":3,"enhancedenchantbook:bomb_shot":1,"enhancedenchantbook:poison_shot":2,"enhancedenchantbook:frozen_shot":2,"enhancedenchantbook:harpoon_shot":1}}] 1
give @s arrow 64
give @s firework_rocket 64

# 4. 特殊防具セット
give @s netherite_helmet[enchantments={levels:{"enhancedenchantbook:night_vision":1}}] 1
give @s netherite_leggings[enchantments={levels:{"enhancedenchantbook:leaping":2}}] 1
give @s netherite_boots[enchantments={levels:{"enhancedenchantbook:agility":2,"enhancedenchantbook:leaping":2,"enhancedenchantbook:antigravity":1}}] 1

# 5. 全24種カスタムエンチャント本 (各最大レベル)
give @s enchanted_book[stored_enchantments={levels:{"enhancedenchantbook:wide_mining":1}}] 1
give @s enchanted_book[stored_enchantments={levels:{"enhancedenchantbook:smelting_touch":1}}] 1
give @s enchanted_book[stored_enchantments={levels:{"enhancedenchantbook:telepathy":1}}] 1
give @s enchanted_book[stored_enchantments={levels:{"enhancedenchantbook:experience_boost":3}}] 1
give @s enchanted_book[stored_enchantments={levels:{"enhancedenchantbook:lumberjack":1}}] 1
give @s enchanted_book[stored_enchantments={levels:{"enhancedenchantbook:wide_harvesting":1}}] 1
give @s enchanted_book[stored_enchantments={levels:{"enhancedenchantbook:auto_plant":1}}] 1
give @s enchanted_book[stored_enchantments={levels:{"enhancedenchantbook:wide_mowing":1}}] 1
give @s enchanted_book[stored_enchantments={levels:{"enhancedenchantbook:wide_plowing":1}}] 1
give @s enchanted_book[stored_enchantments={levels:{"enhancedenchantbook:bloodsucking":3}}] 1
give @s enchanted_book[stored_enchantments={levels:{"enhancedenchantbook:shield_of_thorn":3}}] 1
give @s enchanted_book[stored_enchantments={levels:{"enhancedenchantbook:deflection":3}}] 1
give @s enchanted_book[stored_enchantments={levels:{"enhancedenchantbook:soulbound":1}}] 1
give @s enchanted_book[stored_enchantments={levels:{"enhancedenchantbook:auto_shot":2}}] 1
give @s enchanted_book[stored_enchantments={levels:{"enhancedenchantbook:burst":3}}] 1
give @s enchanted_book[stored_enchantments={levels:{"enhancedenchantbook:bomb_shot":1}}] 1
give @s enchanted_book[stored_enchantments={levels:{"enhancedenchantbook:poison_shot":2}}] 1
give @s enchanted_book[stored_enchantments={levels:{"enhancedenchantbook:frozen_shot":2}}] 1
give @s enchanted_book[stored_enchantments={levels:{"enhancedenchantbook:harpoon_shot":1}}] 1
give @s enchanted_book[stored_enchantments={levels:{"enhancedenchantbook:agility":2}}] 1
give @s enchanted_book[stored_enchantments={levels:{"enhancedenchantbook:leaping":2}}] 1
give @s enchanted_book[stored_enchantments={levels:{"enhancedenchantbook:antigravity":1}}] 1
give @s enchanted_book[stored_enchantments={levels:{"enhancedenchantbook:anti_venom":1}}] 1
give @s enchanted_book[stored_enchantments={levels:{"enhancedenchantbook:night_vision":1}}] 1

tellraw @s {"text":"[EnhancedEnchantBook] 全24種類のテストキット付与が完了しました！","color":"green"}
