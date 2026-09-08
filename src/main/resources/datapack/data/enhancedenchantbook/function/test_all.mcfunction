# ==============================================================================
# EnhancedEnchantBook 全カスタムエンチャントテスト用ファンクション
# 実行方法: /function enhancedenchantbook:test_all
# ==============================================================================

tellraw @s {"text":"[EnhancedEnchantBook] 全エンチャントテストキットを付与します...","color":"aqua"}

# 1. 採掘・採取・林業・農業ツール
give @s diamond_pickaxe[enchantments={"enhancedenchantbook:wide_mining":1,"enhancedenchantbook:smelting_touch":1,"enhancedenchantbook:telepathy":1,"enhancedenchantbook:experience_boost":3}] 1
give @s diamond_shovel[enchantments={"enhancedenchantbook:wide_mining":1,"enhancedenchantbook:smelting_touch":1,"enhancedenchantbook:telepathy":1}] 1
give @s diamond_axe[enchantments={"enhancedenchantbook:lumberjack":1,"enhancedenchantbook:smelting_touch":1,"enhancedenchantbook:telepathy":1}] 1
give @s diamond_hoe[enchantments={"enhancedenchantbook:wide_harvesting":1,"enhancedenchantbook:auto_plant":1,"enhancedenchantbook:wide_mowing":1,"enhancedenchantbook:wide_plowing":1}] 1

# 2. 近接戦闘・防御装備
give @s netherite_sword[enchantments={"enhancedenchantbook:bloodsucking":3,"enhancedenchantbook:telepathy":1,"enhancedenchantbook:experience_boost":3}] 1
give @s shield[enchantments={"enhancedenchantbook:shield_of_thorn":3}] 1
give @s netherite_chestplate[enchantments={"enhancedenchantbook:deflection":3,"enhancedenchantbook:anti_venom":1,"enhancedenchantbook:soulbound":1}] 1

# 3. 遠隔射撃武器 & 弾薬
give @s crossbow[enchantments={"enhancedenchantbook:auto_shot":2,"enhancedenchantbook:burst":3,"enhancedenchantbook:bomb_shot":1,"enhancedenchantbook:poison_shot":2,"enhancedenchantbook:frozen_shot":2,"enhancedenchantbook:harpoon_shot":1}] 1
give @s bow[enchantments={"enhancedenchantbook:burst":3,"enhancedenchantbook:bomb_shot":1,"enhancedenchantbook:poison_shot":2,"enhancedenchantbook:frozen_shot":2,"enhancedenchantbook:harpoon_shot":1}] 1
give @s arrow 64
give @s firework_rocket 64

# 4. 特殊防具セット
give @s netherite_helmet[enchantments={"enhancedenchantbook:night_vision":1}] 1
give @s netherite_leggings[enchantments={"enhancedenchantbook:leaping":2}] 1
give @s netherite_boots[enchantments={"enhancedenchantbook:agility":2,"enhancedenchantbook:leaping":2,"enhancedenchantbook:antigravity":1}] 1

# 5. 全24種カスタムエンチャント本 (各最大レベル)
give @s enchanted_book[stored_enchantments={"enhancedenchantbook:wide_mining":1}] 1
give @s enchanted_book[stored_enchantments={"enhancedenchantbook:smelting_touch":1}] 1
give @s enchanted_book[stored_enchantments={"enhancedenchantbook:telepathy":1}] 1
give @s enchanted_book[stored_enchantments={"enhancedenchantbook:experience_boost":3}] 1
give @s enchanted_book[stored_enchantments={"enhancedenchantbook:lumberjack":1}] 1
give @s enchanted_book[stored_enchantments={"enhancedenchantbook:wide_harvesting":1}] 1
give @s enchanted_book[stored_enchantments={"enhancedenchantbook:auto_plant":1}] 1
give @s enchanted_book[stored_enchantments={"enhancedenchantbook:wide_mowing":1}] 1
give @s enchanted_book[stored_enchantments={"enhancedenchantbook:wide_plowing":1}] 1
give @s enchanted_book[stored_enchantments={"enhancedenchantbook:bloodsucking":3}] 1
give @s enchanted_book[stored_enchantments={"enhancedenchantbook:shield_of_thorn":3}] 1
give @s enchanted_book[stored_enchantments={"enhancedenchantbook:deflection":3}] 1
give @s enchanted_book[stored_enchantments={"enhancedenchantbook:soulbound":1}] 1
give @s enchanted_book[stored_enchantments={"enhancedenchantbook:auto_shot":2}] 1
give @s enchanted_book[stored_enchantments={"enhancedenchantbook:burst":3}] 1
give @s enchanted_book[stored_enchantments={"enhancedenchantbook:bomb_shot":1}] 1
give @s enchanted_book[stored_enchantments={"enhancedenchantbook:poison_shot":2}] 1
give @s enchanted_book[stored_enchantments={"enhancedenchantbook:frozen_shot":2}] 1
give @s enchanted_book[stored_enchantments={"enhancedenchantbook:harpoon_shot":1}] 1
give @s enchanted_book[stored_enchantments={"enhancedenchantbook:agility":2}] 1
give @s enchanted_book[stored_enchantments={"enhancedenchantbook:leaping":2}] 1
give @s enchanted_book[stored_enchantments={"enhancedenchantbook:antigravity":1}] 1
give @s enchanted_book[stored_enchantments={"enhancedenchantbook:anti_venom":1}] 1
give @s enchanted_book[stored_enchantments={"enhancedenchantbook:night_vision":1}] 1

tellraw @s {"text":"[EnhancedEnchantBook] 全24種類のテストキット付与が完了しました！","color":"green"}
