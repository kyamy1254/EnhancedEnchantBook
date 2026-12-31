# ==============================================================================
# EnhancedEnchantBook 全エンチャントテスト用ファンクション
# 実行方法: /function enhancedenchantbook:test_all
# ==============================================================================

tellraw @s {"text":"[EnhancedEnchantBook] 全エンチャントテストキットを付与します...","color":"aqua"}

give @s diamond_pickaxe[enchantments={"enhancedenchantbook:wide_mining":1,"enhancedenchantbook:smelting_touch":1,"enhancedenchantbook:telepathy":1,"enhancedenchantbook:experience_boost":3}] 1
give @s diamond_shovel[enchantments={"enhancedenchantbook:wide_mining":1,"enhancedenchantbook:telepathy":1}] 1
give @s diamond_axe[enchantments={"enhancedenchantbook:lumberjack":1,"enhancedenchantbook:telepathy":1}] 1
give @s diamond_hoe[enchantments={"enhancedenchantbook:wide_harvesting":1,"enhancedenchantbook:auto_plant":1,"enhancedenchantbook:wide_mowing":1,"enhancedenchantbook:wide_plowing":1}] 1
give @s netherite_sword[enchantments={"enhancedenchantbook:bloodsucking":3,"enhancedenchantbook:executioner":2,"enhancedenchantbook:telepathy":1,"enhancedenchantbook:experience_boost":3}] 1
give @s shield[enchantments={"enhancedenchantbook:shield_of_thorn":3,"enhancedenchantbook:reflection":3,"enhancedenchantbook:light_shield":3}] 1
give @s netherite_chestplate[enchantments={"enhancedenchantbook:deflection":3,"enhancedenchantbook:anti_venom":1,"enhancedenchantbook:soulbound":1,"enhancedenchantbook:health_boost":5}] 1
give @s bow[custom_name={text:"[EEB検証] 比較用: 通常弓"}] 1
give @s crossbow[custom_name={text:"[EEB検証] 比較用: 通常クロスボウ"}] 1
give @s crossbow[custom_name={text:"[EEB検証] 自動装填 Lv1"},enchantments={"enhancedenchantbook:auto_shot":1}] 1
give @s crossbow[custom_name={text:"[EEB検証] 自動装填 Lv2"},enchantments={"enhancedenchantbook:auto_shot":2}] 1
give @s crossbow[custom_name={text:"[EEB検証] 自動装填 Lv3"},enchantments={"enhancedenchantbook:auto_shot":3}] 1
give @s crossbow[custom_name={text:"[EEB検証] 自動装填 + 拡散"},enchantments={"enhancedenchantbook:auto_shot":3,"minecraft:multishot":1}] 1
give @s bow[custom_name={text:"[EEB検証] バースト"},enchantments={"enhancedenchantbook:burst":3}] 1
give @s bow[custom_name={text:"[EEB検証] ボム"},enchantments={"enhancedenchantbook:bomb_shot":1}] 1
give @s bow[custom_name={text:"[EEB検証] 毒"},enchantments={"enhancedenchantbook:poison_shot":2}] 1
give @s bow[custom_name={text:"[EEB検証] 氷"},enchantments={"enhancedenchantbook:frozen_shot":2}] 1
give @s bow[custom_name={text:"[EEB検証] ハープーン"},enchantments={"enhancedenchantbook:harpoon_shot":1}] 1
give @s crossbow[custom_name={text:"[EEB検証] バースト"},enchantments={"enhancedenchantbook:auto_shot":3,"enhancedenchantbook:burst":3}] 1
give @s crossbow[custom_name={text:"[EEB検証] ボム"},enchantments={"enhancedenchantbook:auto_shot":3,"enhancedenchantbook:bomb_shot":1}] 1
give @s crossbow[custom_name={text:"[EEB検証] 毒"},enchantments={"enhancedenchantbook:auto_shot":3,"enhancedenchantbook:poison_shot":2}] 1
give @s crossbow[custom_name={text:"[EEB検証] 氷"},enchantments={"enhancedenchantbook:auto_shot":3,"enhancedenchantbook:frozen_shot":2}] 1
give @s crossbow[custom_name={text:"[EEB検証] ハープーン"},enchantments={"enhancedenchantbook:auto_shot":3,"enhancedenchantbook:harpoon_shot":1}] 1
give @s bow[custom_name={text:"[EEB検証] 弾道予測"},enchantments={"enhancedenchantbook:trajectory_view":1}] 1
give @s crossbow[custom_name={text:"[EEB検証] 弾道予測 + 自動装填"},enchantments={"enhancedenchantbook:auto_shot":3,"enhancedenchantbook:trajectory_view":1}] 1
give @s bow[custom_name={text:"[EEB検証] ホーミング弾 Lv1"},enchantments={"enhancedenchantbook:homing_shot":1}] 1
give @s bow[custom_name={text:"[EEB検証] ホーミング弾 Lv2"},enchantments={"enhancedenchantbook:homing_shot":2}] 1
give @s bow[custom_name={text:"[EEB検証] ホーミング弾 Lv3"},enchantments={"enhancedenchantbook:homing_shot":3}] 1
give @s bow[custom_name={text:"[EEB検証] ホーミング弾 + バースト"},enchantments={"enhancedenchantbook:burst":3,"enhancedenchantbook:homing_shot":3}] 1
give @s bow[custom_name={text:"[EEB検証] スーパーチャージ Lv3"},enchantments={"enhancedenchantbook:supercharge":3}] 1
give @s bow[custom_name={text:"[EEB検証] 反動 Lv3"},enchantments={"enhancedenchantbook:recoil":3}] 1
give @s crossbow[custom_name={text:"[EEB検証] 反動 + 自動装填"},enchantments={"enhancedenchantbook:auto_shot":3,"enhancedenchantbook:recoil":3}] 1
give @s bow[custom_name={text:"[EEB検証] 浮遊弾 Lv2"},enchantments={"enhancedenchantbook:levitation_arrow":2}] 1
give @s crossbow[custom_name={text:"[EEB検証] 浮遊弾 + 自動装填"},enchantments={"enhancedenchantbook:auto_shot":3,"enhancedenchantbook:levitation_arrow":2}] 1
give @s crossbow[custom_name={text:"[EEB検証] グラップラー Lv3"},enchantments={"enhancedenchantbook:grappler":3}] 1
give @s crossbow[custom_name={text:"[EEB検証] グラップラー + 自動装填"},enchantments={"enhancedenchantbook:auto_shot":3,"enhancedenchantbook:grappler":3}] 1
give @s crossbow[custom_name={text:"[EEB検証] オーバーロード"},enchantments={"enhancedenchantbook:overload":1,"minecraft:piercing":4}] 1
give @s netherite_helmet[enchantments={"enhancedenchantbook:night_vision":1}] 1
give @s netherite_leggings 1
give @s netherite_boots[enchantments={"enhancedenchantbook:agility":2,"enhancedenchantbook:leaping":2,"enhancedenchantbook:antigravity":1,"enhancedenchantbook:flight":1}] 1
give @s netherite_boots[enchantments={"enhancedenchantbook:agility":2,"enhancedenchantbook:acrobatics":3}] 1
give @s arrow 64
give @s spectral_arrow 16
give @s tipped_arrow[potion_contents={potion:"minecraft:healing"}] 16
give @s firework_rocket[fireworks={flight_duration:1,explosions:[{shape:"large_ball",colors:[I;16711680,16753920],has_trail:true}]}] 32

# 全38種カスタムエンチャント本
give @s enchanted_book[stored_enchantments={"enhancedenchantbook:wide_mining":1}] 1
give @s enchanted_book[stored_enchantments={"enhancedenchantbook:vein_mining":3}] 1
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
give @s enchanted_book[stored_enchantments={"enhancedenchantbook:reflection":3}] 1
give @s enchanted_book[stored_enchantments={"enhancedenchantbook:light_shield":3}] 1
give @s enchanted_book[stored_enchantments={"enhancedenchantbook:soulbound":1}] 1
give @s enchanted_book[stored_enchantments={"enhancedenchantbook:executioner":2}] 1
give @s enchanted_book[stored_enchantments={"enhancedenchantbook:auto_shot":3}] 1
give @s enchanted_book[stored_enchantments={"enhancedenchantbook:burst":3}] 1
give @s enchanted_book[stored_enchantments={"enhancedenchantbook:bomb_shot":1}] 1
give @s enchanted_book[stored_enchantments={"enhancedenchantbook:poison_shot":2}] 1
give @s enchanted_book[stored_enchantments={"enhancedenchantbook:frozen_shot":2}] 1
give @s enchanted_book[stored_enchantments={"enhancedenchantbook:harpoon_shot":1}] 1
give @s enchanted_book[stored_enchantments={"enhancedenchantbook:trajectory_view":1}] 1
give @s enchanted_book[stored_enchantments={"enhancedenchantbook:homing_shot":3}] 1
give @s enchanted_book[stored_enchantments={"enhancedenchantbook:supercharge":3}] 1
give @s enchanted_book[stored_enchantments={"enhancedenchantbook:recoil":3}] 1
give @s enchanted_book[stored_enchantments={"enhancedenchantbook:levitation_arrow":2}] 1
give @s enchanted_book[stored_enchantments={"enhancedenchantbook:grappler":3}] 1
give @s enchanted_book[stored_enchantments={"enhancedenchantbook:overload":1}] 1
give @s enchanted_book[stored_enchantments={"enhancedenchantbook:agility":2}] 1
give @s enchanted_book[stored_enchantments={"enhancedenchantbook:leaping":2}] 1
give @s enchanted_book[stored_enchantments={"enhancedenchantbook:antigravity":1}] 1
give @s enchanted_book[stored_enchantments={"enhancedenchantbook:anti_venom":1}] 1
give @s enchanted_book[stored_enchantments={"enhancedenchantbook:night_vision":1}] 1
give @s enchanted_book[stored_enchantments={"enhancedenchantbook:flight":1}] 1
give @s enchanted_book[stored_enchantments={"enhancedenchantbook:health_boost":5}] 1
give @s enchanted_book[stored_enchantments={"enhancedenchantbook:acrobatics":3}] 1

tellraw @s {"text":"[EnhancedEnchantBook] テストキットの付与が完了しました！","color":"green"}
