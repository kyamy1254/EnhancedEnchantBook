package net.akabox.enhancedenchantbook.config;

import net.akabox.enhancedenchantbook.enchantment.EnchantmentMetadata;
import org.bukkit.configuration.file.YamlConfiguration;

import java.util.*;

/**
 * 全設定ファイルの各項目に対する日英の説明文解決ユーティリティ。
 */
public final class ConfigDescriptions {

    private record LocalizedText(String ja, String en) {
        String get(String language) {
            return "ja".equalsIgnoreCase(language) ? ja : en;
        }
    }

    private static final Map<String, LocalizedText> EXACT_DESCRIPTIONS = buildExactDescriptions();

    private ConfigDescriptions() {}

    /**
     * 指定キーに対する説明文を返す。
     */
    public static String describe(String fullKey, YamlConfiguration defaults, String yamlPath, String language) {
        if (fullKey == null) {
            return "";
        }
        LocalizedText exact = EXACT_DESCRIPTIONS.get(fullKey);
        if (exact != null) {
            return exact.get(language);
        }

        LocalizedText dynamic = describePattern(fullKey, defaults, yamlPath, language);
        if (dynamic != null) {
            return dynamic.get(language);
        }

        String commentText = extractComments(defaults, yamlPath);
        if (!commentText.isEmpty()) {
            return commentText;
        }

        return "ja".equalsIgnoreCase(language)
                ? "設定項目: " + fullKey
                : "Configuration setting: " + fullKey;
    }

    private static LocalizedText describePattern(String fullKey, YamlConfiguration defaults, String yamlPath, String language) {
        if (fullKey.startsWith("config.enchanting_table.custom-tier-chance-multipliers.")) {
            String tier = fullKey.substring("config.enchanting_table.custom-tier-chance-multipliers.".length());
            return new LocalizedText(
                    "エンチャント台で " + tier + " Tierのカスタムエンチャントが出現する際の倍率（0〜1）。",
                    "Chance multiplier for " + tier + " custom enchantments on enchanting tables (0-1)."
            );
        }
        if (fullKey.startsWith("config.enchanting_table.overlevel-chance-multipliers.")) {
            String id = fullKey.substring("config.enchanting_table.overlevel-chance-multipliers.".length());
            return new LocalizedText(
                    "エンチャント台でバニラエンチャント '" + id + "' が限界突破候補に選ばれる個別倍率（0〜1）。",
                    "Overlevel appearance multiplier for vanilla '" + id + "' on enchanting tables (0-1)."
            );
        }
        if (fullKey.startsWith("vanilla_limits.limits.")) {
            String id = fullKey.substring("vanilla_limits.limits.".length());
            String comment = extractComments(defaults, yamlPath);
            String jaNote = comment.isEmpty() ? "" : " (" + comment + ")";
            String enNote = comment.isEmpty() ? "" : " (" + comment + ")";
            return new LocalizedText(
                    "バニラエンチャント '" + id + "' の金床合成による限界突破最大レベル（1〜255）。" + jaNote,
                    "Maximum overlevel cap for vanilla enchantment '" + id + "' via anvil combining (1-255)." + enNote
            );
        }
        if (fullKey.startsWith("loot.villagers.tier-base-price.")) {
            String tier = fullKey.substring("loot.villagers.tier-base-price.".length());
            return new LocalizedText(
                    "司書取引で " + tier + " Tierの本に割り当てられる基本エメラルド価格（1〜64）。",
                    "Base emerald price for " + tier + " tier villager librarian trades (1-64)."
            );
        }
        if (fullKey.startsWith("loot.villagers.tier-max-uses.")) {
            String tier = fullKey.substring("loot.villagers.tier-max-uses.".length());
            return new LocalizedText(
                    "司書取引で " + tier + " Tierの本を補充なしで取引できる最大回数（1〜64）。",
                    "Maximum trade uses before restock for " + tier + " tier villager books (1-64)."
            );
        }
        if (fullKey.startsWith("enchantments.")) {
            return describeEnchantmentSetting(fullKey, defaults, yamlPath, language);
        }
        return null;
    }

    private static LocalizedText describeEnchantmentSetting(String fullKey, YamlConfiguration defaults, String yamlPath, String language) {
        String rest = fullKey.substring("enchantments.".length());
        int dot = rest.indexOf('.');
        if (dot <= 0) {
            return null;
        }
        String enchantId = rest.substring(0, dot);
        String param = rest.substring(dot + 1);
        String enchantLabel = resolveEnchantDisplay(enchantId, defaults, language);

        return switch (param) {
            case "enabled" -> new LocalizedText(
                    "[" + enchantLabel + "] エンチャントを有効にするか（要サーバー再起動）。",
                    "[" + enchantLabel + "] Whether this enchantment is enabled (restart required)."
            );
            case "name" -> new LocalizedText(
                    "[" + enchantLabel + "] 日本語表示名。",
                    "[" + enchantLabel + "] Japanese display name."
            );
            case "max-level" -> new LocalizedText(
                    "[" + enchantLabel + "] 最大レベル（1〜255、要サーバー再起動）。",
                    "[" + enchantLabel + "] Maximum enchantment level (1-255, restart required)."
            );
            case "tier" -> new LocalizedText(
                    "[" + enchantLabel + "] レアリティTier（COMMON〜MYTHIC、要サーバー再起動）。",
                    "[" + enchantLabel + "] Rarity tier (COMMON-MYTHIC, restart required)."
            );
            case "durability-cost" -> new LocalizedText(
                    "[" + enchantLabel + "] 発動1回あたりの消費耐久値。",
                    "[" + enchantLabel + "] Durability consumed per activation."
            );
            case "tool-protection" -> new LocalizedText(
                    "[" + enchantLabel + "] 残り耐久が不足している場合に破壊を防ぐ安全保護。",
                    "[" + enchantLabel + "] Prevents breaking the item when remaining durability is insufficient."
            );
            case "sound" -> new LocalizedText(
                    "[" + enchantLabel + "] 効果発動時のサウンド演出を有効にするか。",
                    "[" + enchantLabel + "] Enable sound effects on activation."
            );
            case "particle-effect" -> new LocalizedText(
                    "[" + enchantLabel + "] 効果発動時のパーティクル演出を有効にするか。",
                    "[" + enchantLabel + "] Enable particle effects on activation."
            );
            case "activation-mode" -> new LocalizedText(
                    "[" + enchantLabel + "] 発動条件（ALWAYS=常時 / SNEAK=スニーク中 / NOT_SNEAK=非スニーク時）。",
                    "[" + enchantLabel + "] Activation condition (ALWAYS / SNEAK / NOT_SNEAK)."
            );
            case "multiplier-per-level" -> new LocalizedText(
                    "[" + enchantLabel + "] 1レベルごとに加算される効果倍率。",
                    "[" + enchantLabel + "] Effect multiplier added per enchantment level."
            );
            case "cooldown-ticks" -> new LocalizedText(
                    "[" + enchantLabel + "] 再発動までのクールダウン（tick、20tick=1秒）。",
                    "[" + enchantLabel + "] Cooldown between activations in ticks (20 ticks = 1s)."
            );
            case "cooldown-ms" -> new LocalizedText(
                    "[" + enchantLabel + "] 再装填・再発動までの基準時間（ミリ秒）。",
                    "[" + enchantLabel + "] Base cooldown duration in milliseconds."
            );
            case "require-axe" -> new LocalizedText(
                    "[" + enchantLabel + "] 斧を装備しているときのみ一括伐採を発動するか。",
                    "[" + enchantLabel + "] Require holding an axe to trigger vein felling."
            );
            case "require-natural-tree" -> new LocalizedText(
                    "[" + enchantLabel + "] 自然の葉（巨大キノコは傘）が付いた木のみ対象にするか。",
                    "[" + enchantLabel + "] Only fell trees with natural leaves (or mushroom caps)."
            );
            case "max-logs" -> new LocalizedText(
                    "[" + enchantLabel + "] 1回の伐採で連鎖破壊する原木の最大数。",
                    "[" + enchantLabel + "] Maximum number of logs felled per trigger."
            );
            case "consume-durability" -> new LocalizedText(
                    "[" + enchantLabel + "] 破壊した原木数に応じて斧の耐久を消費するか。",
                    "[" + enchantLabel + "] Consume axe durability per felled log."
            );
            case "scan-tick-limit-ms" -> new LocalizedText(
                    "[" + enchantLabel + "] 1tickあたりの原木探索の最大処理時間（ms）。",
                    "[" + enchantLabel + "] Maximum time budget per tick for scanning logs (ms)."
            );
            case "destroy-tick-limit-ms" -> new LocalizedText(
                    "[" + enchantLabel + "] 1tickあたりの原木破壊の最大処理時間（ms）。",
                    "[" + enchantLabel + "] Maximum time budget per tick for breaking logs (ms)."
            );
            case "message-cooldown-ms" -> new LocalizedText(
                    "[" + enchantLabel + "] 保護警告メッセージの再表示クールダウン（ms）。",
                    "[" + enchantLabel + "] Cooldown between protection warning messages (ms)."
            );
            case "radius" -> new LocalizedText(
                    "[" + enchantLabel + "] 効果範囲の半径（ブロック単位、1なら3x3）。",
                    "[" + enchantLabel + "] Effect radius in blocks (1 = 3x3 area)."
            );
            case "radius-xz" -> new LocalizedText(
                    "[" + enchantLabel + "] 水平方向（X/Z）の効果範囲半径（ブロック単位）。",
                    "[" + enchantLabel + "] Horizontal (X/Z) effect radius in blocks."
            );
            case "radius-y" -> new LocalizedText(
                    "[" + enchantLabel + "] 垂直方向（Y）の効果範囲半径（ブロック単位）。",
                    "[" + enchantLabel + "] Vertical (Y) effect radius in blocks."
            );
            case "heal-ratio-per-level" -> new LocalizedText(
                    "[" + enchantLabel + "] 1レベルごとに与えるダメージから吸収する体力割合（0〜1）。",
                    "[" + enchantLabel + "] Life steal ratio per level based on damage dealt (0-1)."
            );
            case "guard-half-angle" -> new LocalizedText(
                    "[" + enchantLabel + "] 盾ガード判定を行う正面からの許容半角（度、1〜89）。",
                    "[" + enchantLabel + "] Forward guard half-angle in degrees (1-89)."
            );
            case "parry-window-ticks" -> new LocalizedText(
                    "[" + enchantLabel + "] 盾を構えてからパリィ（ジャストガード）判定となる猶予時間（tick）。",
                    "[" + enchantLabel + "] Parry timing window after raising shield (ticks)."
            );
            case "parry-cooldown-ticks" -> new LocalizedText(
                    "[" + enchantLabel + "] パリィ成立後のクールダウン（tick）。",
                    "[" + enchantLabel + "] Cooldown after a successful parry (ticks)."
            );
            case "pvp-reflect-cap" -> new LocalizedText(
                    "[" + enchantLabel + "] 通常ガード時の対プレイヤー反射ダメージ上限。",
                    "[" + enchantLabel + "] PvP damage cap for normal shield reflection."
            );
            case "pve-reflect-cap" -> new LocalizedText(
                    "[" + enchantLabel + "] 通常ガード時の対Mob反射ダメージ上限。",
                    "[" + enchantLabel + "] PvE damage cap for normal shield reflection."
            );
            case "damage-multiplier-per-level" -> new LocalizedText(
                    "[" + enchantLabel + "] 1レベルごとに増加する反射ダメージ倍率。",
                    "[" + enchantLabel + "] Reflected damage multiplier added per level."
            );
            case "base-damage-multiplier" -> new LocalizedText(
                    "[" + enchantLabel + "] 基本反射ダメージ倍率（Lv加算前の基礎値）。",
                    "[" + enchantLabel + "] Base reflected damage multiplier before level scaling."
            );
            case "consume-on-death" -> new LocalizedText(
                    "[" + enchantLabel + "] 死亡保護発動時にエンチャントを消費するか（falseで永続保持）。",
                    "[" + enchantLabel + "] Whether saving an item on death consumes the enchantment."
            );
            case "counter-arrow-speed" -> new LocalizedText(
                    "[" + enchantLabel + "] 偏向・反射で撃ち返す矢の飛翔速度。",
                    "[" + enchantLabel + "] Speed of countered arrows returned toward the attacker."
            );
            case "counter-arrow-lifetime-ticks" -> new LocalizedText(
                    "[" + enchantLabel + "] 反射矢が自動消滅するまでの寿命（tick）。",
                    "[" + enchantLabel + "] Lifetime of countered arrows before despawning (ticks)."
            );
            case "minimum-volley-interval-ticks" -> new LocalizedText(
                    "[" + enchantLabel + "] バースト追加連射の発動最小間隔（tick）。",
                    "[" + enchantLabel + "] Minimum interval between burst volley triggers (ticks)."
            );
            case "pve-damage-multiplier" -> new LocalizedText(
                    "[" + enchantLabel + "] 追加射撃の対Mobダメージ倍率（0〜1）。",
                    "[" + enchantLabel + "] Bonus volley PvE damage multiplier (0-1)."
            );
            case "pvp-damage-multiplier" -> new LocalizedText(
                    "[" + enchantLabel + "] 追加射撃の対プレイヤーダメージ倍率（0〜1）。",
                    "[" + enchantLabel + "] Bonus volley PvP damage multiplier (0-1)."
            );
            case "extra-ammo-per-volley" -> new LocalizedText(
                    "[" + enchantLabel + "] バースト追加射撃1セットあたりの追加消費矢数。",
                    "[" + enchantLabel + "] Extra arrows consumed per burst volley."
            );
            case "extra-durability-per-volley" -> new LocalizedText(
                    "[" + enchantLabel + "] バースト追加射撃1セットあたりの追加消費耐久値。",
                    "[" + enchantLabel + "] Extra durability consumed per burst volley."
            );
            case "spread" -> new LocalizedText(
                    "[" + enchantLabel + "] 追加射撃の拡散角度（度）。",
                    "[" + enchantLabel + "] Spread angle for bonus volley projectiles (degrees)."
            );
            case "delay-ticks" -> new LocalizedText(
                    "[" + enchantLabel + "] 連射各弾の間の遅延（tick）。",
                    "[" + enchantLabel + "] Delay between consecutive burst projectiles (ticks)."
            );
            case "power" -> new LocalizedText(
                    "[" + enchantLabel + "] 着弾時の爆発威力（TNT=4.0相当）。",
                    "[" + enchantLabel + "] Explosion power on impact (TNT = 4.0)."
            );
            case "break-blocks" -> new LocalizedText(
                    "[" + enchantLabel + "] 着弾爆発で周囲ブロックを破壊するか。",
                    "[" + enchantLabel + "] Whether the explosion breaks surrounding blocks."
            );
            case "speed" -> new LocalizedText(
                    "[" + enchantLabel + "] 発射物の初速倍率。",
                    "[" + enchantLabel + "] Projectile velocity multiplier."
            );
            case "gravity-value" -> new LocalizedText(
                    "[" + enchantLabel + "] 装備中の落下重力値（バニラ標準約0.08、小さいほど低重力）。",
                    "[" + enchantLabel + "] Effective falling gravity value (lower = floatier)."
            );
            case "debuff-reduction" -> new LocalizedText(
                    "[" + enchantLabel + "] 毒・ウィザー等のデバフ持続時間短縮率（0〜1）。",
                    "[" + enchantLabel + "] Negative potion duration reduction ratio (0-1)."
            );
            case "magic-damage-reduction" -> new LocalizedText(
                    "[" + enchantLabel + "] 毒・魔法ダメージの軽減率（0〜1）。",
                    "[" + enchantLabel + "] Magic/poison damage reduction ratio (0-1)."
            );
            case "heal-penalty" -> new LocalizedText(
                    "[" + enchantLabel + "] 即時回復ポーションの回復量減少率（0〜1）。",
                    "[" + enchantLabel + "] Instant health potion healing penalty ratio (0-1)."
            );
            case "regen-duration-penalty" -> new LocalizedText(
                    "[" + enchantLabel + "] 再生ポーション効果時間の短縮率（0〜1）。",
                    "[" + enchantLabel + "] Regeneration potion duration penalty ratio (0-1)."
            );
            case "preview-ticks" -> new LocalizedText(
                    "[" + enchantLabel + "] 弾道予測線の描画更新間隔（tick）。",
                    "[" + enchantLabel + "] Trajectory preview update interval (ticks)."
            );
            case "preview-steps" -> new LocalizedText(
                    "[" + enchantLabel + "] 弾道シミュレーションの計算ステップ数。",
                    "[" + enchantLabel + "] Number of trajectory simulation steps."
            );
            case "preview-range" -> new LocalizedText(
                    "[" + enchantLabel + "] 弾道予測を描画する最大距離（ブロック）。",
                    "[" + enchantLabel + "] Maximum distance for trajectory preview (blocks)."
            );
            case "preview-min-distance" -> new LocalizedText(
                    "[" + enchantLabel + "] 視点近傍を描画省略する最小距離（preview-range未満）。",
                    "[" + enchantLabel + "] Near-clip minimum distance for trajectory preview (< preview-range)."
            );
            case "preview-particle" -> new LocalizedText(
                    "[" + enchantLabel + "] 予測線に使用するパーティクル（HAPPY_VILLAGER / END_ROD / ELECTRIC_SPARK）。",
                    "[" + enchantLabel + "] Particle type used for trajectory lines."
            );
            case "preview-point-spacing" -> new LocalizedText(
                    "[" + enchantLabel + "] 予測線上のパーティクル間隔（ブロック、0.25〜4）。",
                    "[" + enchantLabel + "] Spacing between preview particles in blocks (0.25-4)."
            );
            case "preview-max-points" -> new LocalizedText(
                    "[" + enchantLabel + "] 1回の描画で生成する最大パーティクル点数（1〜128）。",
                    "[" + enchantLabel + "] Maximum points rendered per preview update (1-128)."
            );
            case "impact-radius" -> new LocalizedText(
                    "[" + enchantLabel + "] 着弾地点リングの表示半径（ブロック、0.05〜2）。",
                    "[" + enchantLabel + "] Radius of the impact marker ring in blocks (0.05-2)."
            );
            case "lock-range" -> new LocalizedText(
                    "[" + enchantLabel + "] ホーミング標的をロックオンできる最大距離（ブロック）。",
                    "[" + enchantLabel + "] Maximum lock-on acquisition distance in blocks."
            );
            case "lock-cone-degrees" -> new LocalizedText(
                    "[" + enchantLabel + "] 初期ロックオンを捕捉する視線からの円錐角度（度）。",
                    "[" + enchantLabel + "] Initial lock-on acquisition cone half-angle in degrees."
            );
            case "lock-retain-cone-degrees" -> new LocalizedText(
                    "[" + enchantLabel + "] ロックオンを維持できる円錐角度（lock-cone-degrees以上）。",
                    "[" + enchantLabel + "] Lock-on retention cone half-angle (>= lock-cone-degrees)."
            );
            case "lock-stage-ticks" -> new LocalizedText(
                    "[" + enchantLabel + "] ロックオン段階が進むまでの保持時間（tick）。",
                    "[" + enchantLabel + "] Ticks required per lock-on stage progression."
            );
            case "dragon-target-part" -> new LocalizedText(
                    "[" + enchantLabel + "] エンダードラゴン誘導先の部位（HEAD / BODY）。",
                    "[" + enchantLabel + "] Target hitbox part when locking onto Ender Dragon (HEAD / BODY)."
            );
            case "tracking-range" -> new LocalizedText(
                    "[" + enchantLabel + "] 飛翔中の矢から標的までの追尾探索距離（ブロック）。",
                    "[" + enchantLabel + "] Mid-flight arrow target tracking distance in blocks."
            );
            case "tracking-lifetime-ticks" -> new LocalizedText(
                    "[" + enchantLabel + "] 発射された矢が誘導を維持する最大時間（tick）。",
                    "[" + enchantLabel + "] Maximum homing guidance duration in ticks."
            );
            case "damage-multiplier" -> new LocalizedText(
                    "[" + enchantLabel + "] ホーミング命中時のダメージ倍率（0〜1）。",
                    "[" + enchantLabel + "] Homing arrow damage multiplier (0-1)."
            );
            case "charge-gauge" -> new LocalizedText(
                    "[" + enchantLabel + "] 照準ロックオンゲージ表示を有効にするか。",
                    "[" + enchantLabel + "] Enable the aiming lock-on progress gauge."
            );
            case "charge-gauge-style" -> new LocalizedText(
                    "[" + enchantLabel + "] ゲージの表示方式（SUBTITLE=三灯 / BOSS_BAR=ボスバー）。",
                    "[" + enchantLabel + "] Gauge display style (SUBTITLE / BOSS_BAR)."
            );
            case "charge-gauge-symbol" -> new LocalizedText(
                    "[" + enchantLabel + "] SUBTITLE方式で3つ並べる表示記号（1〜4文字）。",
                    "[" + enchantLabel + "] Symbol repeated 3 times in SUBTITLE gauge mode (1-4 chars)."
            );
            case "charge-gauge-inactive-color" -> new LocalizedText(
                    "[" + enchantLabel + "] 未チャージ段階のゲージ色（色名または #RRGGBB）。",
                    "[" + enchantLabel + "] Gauge color for inactive segments (color name or #RRGGBB)."
            );
            case "charge-gauge-active-color" -> new LocalizedText(
                    "[" + enchantLabel + "] チャージ中段階のゲージ色（色名または #RRGGBB）。",
                    "[" + enchantLabel + "] Gauge color for active segments (color name or #RRGGBB)."
            );
            case "charge-gauge-complete-color" -> new LocalizedText(
                    "[" + enchantLabel + "] ロックオン完了時のゲージ色（色名または #RRGGBB）。",
                    "[" + enchantLabel + "] Gauge color when fully locked on (color name or #RRGGBB)."
            );
            case "charge-gauge-display-ticks" -> new LocalizedText(
                    "[" + enchantLabel + "] SUBTITLEゲージの残存表示時間（tick、4〜100）。",
                    "[" + enchantLabel + "] Subtitle gauge display stay time in ticks (4-100)."
            );
            case "sneak-multiplier" -> new LocalizedText(
                    "[" + enchantLabel + "] 旧仕様互換用倍率（現在スニーク時は相手吹き飛ばし）。",
                    "[" + enchantLabel + "] Legacy sneak multiplier kept for compatibility."
            );
            case "target-knockback-multiplier" -> new LocalizedText(
                    "[" + enchantLabel + "] スニーク射撃時に命中相手を吹き飛ばす水平力倍率。",
                    "[" + enchantLabel + "] Horizontal knockback multiplier applied to target while sneaking."
            );
            case "target-upward-boost" -> new LocalizedText(
                    "[" + enchantLabel + "] スニーク射撃時に命中相手を浮かせる上向き速度。",
                    "[" + enchantLabel + "] Upward velocity boost applied to target while sneaking."
            );
            case "gliding-max-multiplier" -> new LocalizedText(
                    "[" + enchantLabel + "] エリトラ滑空中の自機反動倍率上限。",
                    "[" + enchantLabel + "] Maximum recoil multiplier while elytra gliding."
            );
            case "swimming-max-multiplier" -> new LocalizedText(
                    "[" + enchantLabel + "] 水中遊泳中の自機反動倍率上限。",
                    "[" + enchantLabel + "] Maximum recoil multiplier while swimming."
            );
            case "airborne-max-multiplier" -> new LocalizedText(
                    "[" + enchantLabel + "] 非滑空の空中射撃時の自機反動倍率上限。",
                    "[" + enchantLabel + "] Maximum self-recoil multiplier while airborne (not gliding)."
            );
            case "airborne-max-shots" -> new LocalizedText(
                    "[" + enchantLabel + "] 着地までに空中で反動推進を発動できる最大回数。",
                    "[" + enchantLabel + "] Maximum airborne self-recoil activations allowed before landing."
            );
            case "airborne-max-speed" -> new LocalizedText(
                    "[" + enchantLabel + "] 空中・滑空・水中での反動適用後の合成速度上限。",
                    "[" + enchantLabel + "] Maximum 3D velocity cap after airborne/gliding/swimming self-recoil."
            );
            case "airborne-max-upward-speed" -> new LocalizedText(
                    "[" + enchantLabel + "] 空中・滑空での反動適用後の上向き(Y)速度上限。",
                    "[" + enchantLabel + "] Maximum upward (Y) velocity cap after airborne/gliding self-recoil."
            );
            case "self-recoil-cooldown-ticks" -> new LocalizedText(
                    "[" + enchantLabel + "] 空中・滑空での自機反動推進の再発動クールダウン（tick）。",
                    "[" + enchantLabel + "] Cooldown ticks between airborne/gliding self-recoil triggers."
            );
            case "jump-grace-ticks" -> new LocalizedText(
                    "[" + enchantLabel + "] 離地後このtick以内の初回射撃を小ジャンプ猶予として通常反動扱いにする（0で無効）。",
                    "[" + enchantLabel + "] Ticks after leaving ground during which the first shot receives full ground recoil (0 to disable)."
            );
            case "jump-grace-max-height" -> new LocalizedText(
                    "[" + enchantLabel + "] 小ジャンプ猶予を認める地表からの最大高さ・落下距離上限（ブロック）。",
                    "[" + enchantLabel + "] Maximum height above ground and fall distance (blocks) eligible for jump-grace recoil."
            );
            case "max-range" -> new LocalizedText(
                    "[" + enchantLabel + "] Lv1基準の最大射程（ブロック）。",
                    "[" + enchantLabel + "] Base maximum grapple range at Lv1 (blocks)."
            );
            case "arrow-speed" -> "overload".equals(enchantId)
                    ? new LocalizedText(
                            "[" + enchantLabel + "] 連射される矢の初速倍率。",
                            "[" + enchantLabel + "] Initial launch speed of barrage arrows.")
                    : new LocalizedText(
                            "[" + enchantLabel + "] 発射するアンカー矢の初速倍率。",
                            "[" + enchantLabel + "] Anchor arrow launch speed multiplier.");
            case "failure-cooldown-ticks" -> new LocalizedText(
                    "[" + enchantLabel + "] 範囲外・不発時のクロスボウ再使用クールダウン（tick）。",
                    "[" + enchantLabel + "] Cooldown ticks applied when grappling fails or exceeds range."
            );
            case "fall-damage-protection-seconds" -> new LocalizedText(
                    "[" + enchantLabel + "] 牽引開始後の落下ダメージ免除最長秒数（着地時に自動解除）。",
                    "[" + enchantLabel + "] Max fall damage immunity seconds after grapple pull (cleared on landing)."
            );
            case "pull-base-speed" -> new LocalizedText(
                    "[" + enchantLabel + "] 引き寄せ時の基本移動速度。",
                    "[" + enchantLabel + "] Base pull velocity when grappling to a block."
            );
            case "pull-distance-factor" -> new LocalizedText(
                    "[" + enchantLabel + "] 着弾地点までの距離に応じて加算する速度係数。",
                    "[" + enchantLabel + "] Additional speed factor scaled by distance to anchor."
            );
            case "pull-max-distance-speed" -> new LocalizedText(
                    "[" + enchantLabel + "] 距離加算速度の上限値。",
                    "[" + enchantLabel + "] Maximum cap for the distance-scaled pull speed."
            );
            case "gliding-max-speed" -> new LocalizedText(
                    "[" + enchantLabel + "] エリトラ滑空中にグラップラー牽引する際の合成速度上限。",
                    "[" + enchantLabel + "] Maximum combined speed limit while gliding with elytra."
            );
            case "fly-speed" -> new LocalizedText(
                    "[" + enchantLabel + "] クリエイティブ飛行の移動速度（バニラ標準 0.05）。",
                    "[" + enchantLabel + "] Creative flight speed (vanilla default: 0.05)."
            );
            case "durability-interval-ticks" -> new LocalizedText(
                    "[" + enchantLabel + "] 飛行中に耐久値と満腹度を定期消費する間隔（tick）。",
                    "[" + enchantLabel + "] Interval in ticks for durability and exhaustion drain while flying."
            );
            case "exhaustion-per-interval" -> new LocalizedText(
                    "[" + enchantLabel + "] 定期消費1回あたりに加算する疲労度（空腹消耗）。",
                    "[" + enchantLabel + "] Hunger exhaustion added per durability interval while flying."
            );
            case "health-per-level" -> new LocalizedText(
                    "[" + enchantLabel + "] 1レベルごとに増加する最大HP値（2.0でハート1個分）。",
                    "[" + enchantLabel + "] Max health added per level (2.0 = 1 heart)."
            );
            case "include-ancient-debris" -> new LocalizedText(
                    "[" + enchantLabel + "] ネザーの古代の残骸も鉱脈採掘の対象に含めるか。",
                    "[" + enchantLabel + "] Whether to include Ancient Debris in vein mining."
            );
            case "extra-charge-seconds" -> new LocalizedText(
                    "[" + enchantLabel + "] クロスボウの標準装填時間（1.25秒）に加算するチャージ秒数（要再起動）。",
                    "[" + enchantLabel + "] Extra crossbow charge seconds added to 1.25s base (restart required)."
            );
            case "max-arrows" -> new LocalizedText(
                    "[" + enchantLabel + "] 1回の装填で一括装填できる最大矢本数（初弾含む）。",
                    "[" + enchantLabel + "] Maximum total arrows loaded per charge (including initial arrow)."
            );
            case "shots-per-tick" -> new LocalizedText(
                    "[" + enchantLabel + "] 連射1回（interval-ticks ごと）に同時発射する矢の本数。",
                    "[" + enchantLabel + "] Arrows fired per barrage interval tick."
            );
            case "interval-ticks" -> new LocalizedText(
                    "[" + enchantLabel + "] ガトリング連射の発射間隔（tick）。",
                    "[" + enchantLabel + "] Interval in ticks between barrage volleys."
            );
            case "durability-every-n-arrows" -> new LocalizedText(
                    "[" + enchantLabel + "] 追加連射でクロスボウ耐久を1消費する発射本数間隔。",
                    "[" + enchantLabel + "] Consume 1 durability every N fired barrage arrows."
            );
            case "arrow-lifetime-ticks" -> new LocalizedText(
                    "[" + enchantLabel + "] 発射された連射矢が自動消滅するまでの寿命（tick）。",
                    "[" + enchantLabel + "] Despawn lifetime in ticks for barrage arrows."
            );
            case "entity-damage" -> new LocalizedText(
                    "[" + enchantLabel + "] アンカー矢が生物エンティティに命中した際の軽微な矢ダメージ。",
                    "[" + enchantLabel + "] Minor arrow damage dealt when grappling a living entity."
            );
            case "entity-pull-speed" -> new LocalizedText(
                    "[" + enchantLabel + "] 命中したエンティティ・アイテムを引き寄せる基本速度。",
                    "[" + enchantLabel + "] Base pull speed when reeling in a hit entity or item."
            );
            case "item-hit-radius" -> new LocalizedText(
                    "[" + enchantLabel + "] 飛行中のアンカー矢がドロップアイテムを捕捉する半径（ブロック）。",
                    "[" + enchantLabel + "] Capture radius in blocks for dropped items along the anchor flight."
            );
            case "base-chance" -> new LocalizedText(
                    "[" + enchantLabel + "] 最低落下高度（3ブロック超）直後における基本無効化確率。",
                    "[" + enchantLabel + "] Base negate probability just above minimum fall height (3 blocks)."
            );
            case "decay-per-block" -> new LocalizedText(
                    "[" + enchantLabel + "] 落下高さ1ブロック増加ごとの基本確率減少幅。",
                    "[" + enchantLabel + "] Base probability decay per extra block of fall distance."
            );
            case "min-base-chance" -> new LocalizedText(
                    "[" + enchantLabel + "] 高所落下時でも維持される最低基本確率。",
                    "[" + enchantLabel + "] Minimum floor for the base probability on extreme falls."
            );
            case "max-chance" -> new LocalizedText(
                    "[" + enchantLabel + "] レベル倍率適用後の最大無効化確率上限。",
                    "[" + enchantLabel + "] Maximum negate probability cap after level multiplier."
            );
            default -> describeParameterizedEnchantmentSetting(enchantLabel, param, defaults, yamlPath);
        };
    }

    private static LocalizedText describeParameterizedEnchantmentSetting(String enchantLabel, String param,
                                                                           YamlConfiguration defaults, String yamlPath) {
        if (param.matches(".+-lv[0-9]+")) {
            int idx = param.lastIndexOf("-lv");
            String base = param.substring(0, idx);
            String lv = param.substring(idx + 3);
            return switch (base) {
                case "max-heal" -> new LocalizedText(
                        "[" + enchantLabel + "] Lv." + lv + " のPvE1撃あたり最大回復量。",
                        "[" + enchantLabel + "] Maximum PvE heal per hit at Lv." + lv + "."
                );
                case "pvp-max-heal" -> new LocalizedText(
                        "[" + enchantLabel + "] Lv." + lv + " のPvP1撃あたり最大回復量。",
                        "[" + enchantLabel + "] Maximum PvP heal per hit at Lv." + lv + "."
                );
                case "parry-incoming-cap" -> new LocalizedText(
                        "[" + enchantLabel + "] Lv." + lv + " のパリィ成立時に受けられる最大被ダメージ上限。",
                        "[" + enchantLabel + "] Incoming damage cap during parry at Lv." + lv + "."
                );
                case "parry-reflect-ratio" -> new LocalizedText(
                        "[" + enchantLabel + "] Lv." + lv + " のパリィ成功時の反射倍率（0〜4）。",
                        "[" + enchantLabel + "] Parry damage reflection ratio at Lv." + lv + " (0-4)."
                );
                case "parry-pvp-cap" -> new LocalizedText(
                        "[" + enchantLabel + "] Lv." + lv + " のパリィ時対プレイヤー反射ダメージ上限。",
                        "[" + enchantLabel + "] Parry PvP reflected damage cap at Lv." + lv + "."
                );
                case "parry-pve-cap" -> new LocalizedText(
                        "[" + enchantLabel + "] Lv." + lv + " のパリィ時対Mob反射ダメージ上限。",
                        "[" + enchantLabel + "] Parry PvE reflected damage cap at Lv." + lv + "."
                );
                case "counter-damage-cap" -> new LocalizedText(
                        "[" + enchantLabel + "] Lv." + lv + " の反射矢の最大ダメージ上限。",
                        "[" + enchantLabel + "] Counter arrow maximum damage cap at Lv." + lv + "."
                );
                case "chance" -> new LocalizedText(
                        "[" + enchantLabel + "] Lv." + lv + " の発動確率（0〜1）。",
                        "[" + enchantLabel + "] Activation probability at Lv." + lv + " (0-1)."
                );
                case "speed-bonus" -> new LocalizedText(
                        "[" + enchantLabel + "] Lv." + lv + " の移動速度加算値。",
                        "[" + enchantLabel + "] Movement speed bonus at Lv." + lv + "."
                );
                case "height-multiplier" -> new LocalizedText(
                        "[" + enchantLabel + "] Lv." + lv + " のジャンプ高度倍率（1〜8）。",
                        "[" + enchantLabel + "] Jump height multiplier at Lv." + lv + " (1-8)."
                );
                case "turn-degrees-per-tick" -> new LocalizedText(
                        "[" + enchantLabel + "] Lv." + lv + " の1tickあたり最大旋回角度（度）。",
                        "[" + enchantLabel + "] Maximum homing turn rate per tick in degrees at Lv." + lv + "."
                );
                case "threshold" -> new LocalizedText(
                        "[" + enchantLabel + "] Lv." + lv + " の追い打ちが発動する対象残りHP割合上限（0〜1）。",
                        "[" + enchantLabel + "] Target remaining health ratio threshold at Lv." + lv + " (0-1)."
                );
                case "multiplier" -> new LocalizedText(
                        "[" + enchantLabel + "] Lv." + lv + " の発動時ダメージ倍率。",
                        "[" + enchantLabel + "] Damage multiplier when triggered at Lv." + lv + "."
                );
                case "extra-ticks" -> new LocalizedText(
                        "[" + enchantLabel + "] Lv." + lv + " の最大引き絞りまでの追加チャージ時間（tick）。",
                        "[" + enchantLabel + "] Additional draw charge time at Lv." + lv + " (ticks)."
                );
                case "velocity-multiplier" -> new LocalizedText(
                        "[" + enchantLabel + "] Lv." + lv + " の発射弾速倍率。",
                        "[" + enchantLabel + "] Projectile velocity multiplier at Lv." + lv + "."
                );
                case "gravity-reduction" -> new LocalizedText(
                        "[" + enchantLabel + "] Lv." + lv + " の重力軽減率（0〜1）。",
                        "[" + enchantLabel + "] Projectile gravity reduction ratio at Lv." + lv + " (0-1)."
                );
                case "durability-extra" -> new LocalizedText(
                        "[" + enchantLabel + "] Lv." + lv + " のフルチャージ射撃時追加耐久消費。",
                        "[" + enchantLabel + "] Extra durability cost per full-charge shot at Lv." + lv + "."
                );
                case "force-multiplier" -> new LocalizedText(
                        "[" + enchantLabel + "] Lv." + lv + " の反動推進力倍率。",
                        "[" + enchantLabel + "] Recoil impulse force multiplier at Lv." + lv + "."
                );
                case "levitation-amplifier" -> new LocalizedText(
                        "[" + enchantLabel + "] Lv." + lv + " の浮遊ポーションレベル（0=Lv1）。",
                        "[" + enchantLabel + "] Levitation effect amplifier at Lv." + lv + " (0 = Level I)."
                );
                case "levitation-duration-ticks" -> new LocalizedText(
                        "[" + enchantLabel + "] Lv." + lv + " の浮遊効果持続時間（tick）。",
                        "[" + enchantLabel + "] Levitation effect duration at Lv." + lv + " (ticks)."
                );
                case "range-multiplier" -> new LocalizedText(
                        "[" + enchantLabel + "] Lv." + lv + " の最大射程倍率。",
                        "[" + enchantLabel + "] Maximum range multiplier at Lv." + lv + "."
                );
                case "speed-multiplier" -> new LocalizedText(
                        "[" + enchantLabel + "] Lv." + lv + " の盾構え中速度ボーナス係数（use_effects係数 = 0.2 × (1 + 値)、4.0で1.0=通常歩行相当）。",
                        "[" + enchantLabel + "] Shield blocking speed bonus at Lv." + lv + " (use_effects = 0.2 * (1 + val); 4.0 = 1.0 normal speed)."
                );
                case "max-blocks" -> new LocalizedText(
                        "[" + enchantLabel + "] Lv." + lv + " の1回あたり最大連鎖採掘ブロック数。",
                        "[" + enchantLabel + "] Maximum connected ore blocks mined per activation at Lv." + lv + "."
                );
                case "level-multiplier" -> new LocalizedText(
                        "[" + enchantLabel + "] Lv." + lv + " のアクロバット受け身確率倍率。",
                        "[" + enchantLabel + "] Acrobatics fall negate chance multiplier at Lv." + lv + "."
                );
                default -> null;
            };
        }
        if ("shield-bypass-lv3".equals(param)) {
            return new LocalizedText(
                    "[" + enchantLabel + "] Lv3フルチャージ射撃で盾ガードを貫通・無効化するか。",
                    "[" + enchantLabel + "] Whether Lv3 full-charge shots disable and bypass shields."
            );
        }
        String comment = extractComments(defaults, yamlPath);
        if (!comment.isEmpty()) {
            return new LocalizedText("[" + enchantLabel + "] " + comment, "[" + enchantLabel + "] " + comment);
        }
        return null;
    }

    private static String resolveEnchantDisplay(String enchantId, YamlConfiguration defaults, String language) {
        if ("ja".equalsIgnoreCase(language) && defaults != null) {
            String jaName = defaults.getString("enchantments." + enchantId + ".name");
            if (jaName != null && !jaName.isBlank()) {
                return jaName + " (" + enchantId + ")";
            }
        }
        EnchantmentMetadata.Entry meta = EnchantmentMetadata.get(enchantId);
        if (meta != null) {
            return enchantId;
        }
        return enchantId;
    }

    private static String extractComments(YamlConfiguration defaults, String yamlPath) {
        if (defaults == null || yamlPath == null) {
            return "";
        }
        List<String> combined = new ArrayList<>();
        addCleanedComments(defaults.getComments(yamlPath), combined);
        addCleanedComments(defaults.getInlineComments(yamlPath), combined);
        return String.join(" / ", combined);
    }

    private static void addCleanedComments(List<String> lines, List<String> dest) {
        if (lines == null) {
            return;
        }
        for (String line : lines) {
            if (line == null) {
                continue;
            }
            String trimmed = line.trim();
            if (trimmed.isEmpty() || trimmed.matches("[=\\-\\s]+")) {
                continue;
            }
            dest.add(trimmed);
        }
    }

    private static Map<String, LocalizedText> buildExactDescriptions() {
        Map<String, LocalizedText> map = new LinkedHashMap<>();

        // config.yml
        put(map, "config.language",
                "プラグインのメッセージ・表示言語（ja=日本語 / en=英語）。",
                "Plugin language for messages and tooltips (ja / en).");
        put(map, "config.debug",
                "詳細なデバッグログをサーバーコンソールへ出力するか。",
                "Whether to print verbose debug logs to the server console.");
        put(map, "config.datapack.auto-export",
                "起動時および /eeb admin reload 時にエンチャント定義データパックを自動生成するか（要再起動）。",
                "Auto-export the enchantment definition datapack on startup/reload (restart required).");
        put(map, "config.datapack.folder-name",
                "出力するデータパックフォルダ名（小文字英数字・_・-、要再起動）。",
                "Output datapack folder name (lowercase alphanumeric, _, -; restart required).");
        put(map, "config.effects.particles",
                "カスタムエンチャント全体のパーティクル演出を有効にするか。",
                "Global toggle for custom enchantment particle effects.");
        put(map, "config.effects.sounds",
                "カスタムエンチャント全体の効果音演出を有効にするか。",
                "Global toggle for custom enchantment sound effects.");
        put(map, "config.anvil.enabled",
                "拡張金床システム（カスタム合成・限界突破合成）を有効にするか。",
                "Enable enhanced anvil combining for custom and overlevel enchantments.");
        put(map, "config.anvil.bypass-too-expensive",
                "金床の '高すぎます! (Too Expensive)' 制限（Lv40以上）を解除するか。",
                "Bypass vanilla's 'Too Expensive!' level 40 anvil limit.");
        put(map, "config.anvil.max-anvil-cost",
                "bypass-too-expensive 有効時の金床最大必要レベル上限。",
                "Maximum anvil XP level cap when bypass-too-expensive is enabled.");
        put(map, "config.anvil.cost-multiplier",
                "限界突破レベル加算分の追加金床コスト倍率。",
                "Additional anvil cost multiplier for overlevel enchantment upgrades.");
        put(map, "config.extractor.enabled",
                "エンチャント抽出機能（/eeb extract 等）を有効にするか。",
                "Enable enchantment extraction into books (/eeb extract).");
        put(map, "config.extractor.cost-per-enchant-level",
                "抽出するエンチャントの合計レベル1あたりに必要な経験値レベル。",
                "XP levels consumed per extracted enchantment level.");
        put(map, "config.extractor.preserve-item",
                "エンチャント抽出後に元アイテムを残すか（false で消滅）。",
                "Preserve the source item after extraction (false destroys the item).");
        put(map, "config.enchanting_table.enabled",
                "エンチャント台の拡張機能（本棚拡張・カスタム出現・限界突破）を有効にするか。",
                "Enable enhanced enchanting table features (bookshelves, custom & overlevel enchants).");
        put(map, "config.enchanting_table.custom-chance",
                "エンチャント台候補抽選後のカスタムエンチャント許可確率（0〜1）。",
                "Approval probability for custom enchantments on enchanting tables (0-1).");
        put(map, "config.enchanting_table.level-chance-multiplier",
                "高レベル（特に限界突破）ごとに許可確率へ掛ける減衰倍率（0〜1）。",
                "Multiplier applied per enchantment level on enchanting tables (0-1).");
        put(map, "config.enchanting_table.overlevel-chance",
                "バニラエンチャントが通常上限を超えて出現する基礎確率（0〜1）。",
                "Base chance for vanilla enchantments to roll above normal max level (0-1).");
        put(map, "config.enchanting_table.max-extra-levels",
                "エンチャント台でバニラ通常上限に追加され得る最大段階数（0〜16）。",
                "Maximum extra levels above vanilla cap available at enchanting tables (0-16).");
        put(map, "config.enchanting_table.max-bookshelves",
                "エンチャント台が認識する最大本棚数（バニラ標準15、上限128）。",
                "Maximum bookshelves recognized by enchanting tables (vanilla 15, max 128).");
        put(map, "config.enchanting_table.max-level-cost",
                "エンチャント台で提示される最大必要経験値レベル（3〜255）。",
                "Maximum XP level cost offered on enchanting tables (3-255).");
        put(map, "config.enchanting_table.allow-overlevel",
                "エンチャント台での限界突破・カスタムエンチャント出現を許可するか。",
                "Allow custom and overlevel enchantments on enchanting tables.");
        put(map, "config.protection.check-block-break",
                "採掘範囲・一括伐採等でワールド保護プラグインの破壊権限を確認するか。",
                "Verify block-break permissions with world protection plugins for area skills.");

        // vanilla_limits.yml
        put(map, "vanilla_limits.enabled",
                "バニラエンチャントの金床による限界突破合成全体を有効にするか。",
                "Enable anvil overlevel combining for vanilla enchantments.");

        // loot.yml
        put(map, "loot.chests.enabled",
                "ダンジョンや構造物の報酬チェストへのエンチャント本混入を有効にするか。",
                "Enable custom/overlevel book injection into structure loot chests.");
        put(map, "loot.chests.chance",
                "対象チェスト生成1回あたりのエンチャント本追加抽選確率（0〜1）。",
                "Chance to inject an enchanted book into a matching loot chest (0-1).");
        put(map, "loot.chests.max-books-per-chest",
                "1つのチェストに追加し得るエンチャント本の最大数（0〜27）。",
                "Maximum number of injected books per loot chest (0-27).");
        put(map, "loot.chests.tables",
                "戦利品本を混入するルートテーブルのキー一覧（例: minecraft:chests/simple_dungeon）。",
                "Loot table keys eligible for book injection (e.g., minecraft:chests/simple_dungeon).");
        put(map, "loot.fishing.enabled",
                "釣りの宝枠からカスタム・限界突破本が釣れるようにするか。",
                "Enable fishing treasure rewards to include custom/overlevel books.");
        put(map, "loot.fishing.treasure-chance",
                "釣り宝入手時にEEBエンチャント本へ置き換わる確率（0〜1）。",
                "Chance to replace a fishing treasure catch with an EEB book (0-1).");
        put(map, "loot.villagers.enabled",
                "司書村人の取引にカスタムエンチャント本を混ぜるか。",
                "Enable custom enchanted books in villager librarian trades.");
        put(map, "loot.villagers.ignore-discounts",
                "司書取引のカスタム本価格に村の英雄等の値引きを適用しないか。",
                "Ignore villager trade discounts on custom enchanted book offers.");
        put(map, "loot.villagers.price-per-level",
                "司書取引の本価格にレベルごとへ加算するエメラルド数。",
                "Additional emerald price per enchantment level in villager trades.");
        put(map, "loot.villagers.librarian-master-chance",
                "司書の達人レベル取引枠がカスタムエンチャント本になる確率（0〜1）。",
                "Chance for master-tier librarian trades to offer a custom enchanted book (0-1).");
        put(map, "loot.mob-drops.enabled",
                "モブ討伐時にカスタムエンチャント本がドロップするか。",
                "Enable custom enchanted book drops from defeated mobs.");
        put(map, "loot.mob-drops.boss-drop-chance",
                "ボスモブ討伐時のカスタム本ドロップ確率（0〜1）。",
                "Drop chance from boss mobs (0-1).");
        put(map, "loot.mob-drops.monster-drop-chance",
                "通常モンスター討伐時のカスタム本ドロップ確率（0〜1）。",
                "Drop chance from regular monsters (0-1).");
        put(map, "loot.books.overlevel-chance",
                "チェスト/釣り報酬本生成時にバニラ限界突破本が選ばれる確率（0〜1）。",
                "Chance for a loot reward book to roll an overlevel vanilla enchant (0-1).");
        put(map, "loot.books.max-extra-levels",
                "報酬本でバニラ通常上限を超え得る最大段階数（0〜16）。",
                "Maximum extra levels above vanilla cap on generated loot books (0-16).");
        put(map, "loot.books.level-up-chance",
                "生成本で次のレベルへ繰り上がる段階的抽選確率（0〜1）。",
                "Geometric step-up probability for higher levels on loot books (0-1).");

        return Collections.unmodifiableMap(map);
    }

    private static void put(Map<String, LocalizedText> map, String key, String ja, String en) {
        map.put(key, new LocalizedText(ja, en));
    }
}
