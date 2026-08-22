# EnhancedEnchantBook 詳細仕様書 (ENHANCED_ENCHANT_BOOK_DETAIL)

本ドキュメントは、Minecraft 1.21+ / 26.1+ (Paper / Purpur) 向け強化・追加エンチャント本プラグイン `EnhancedEnchantBook` の設計、全25種類のカスタムエンチャント、バニラエンチャント限界突破システム、金床合成ルール、データパック連携、およびコマンド・GUI仕様を網羅した詳細技術仕様書です。

---

## 1. システムアーキテクチャ概要

### 1.1 背景と目的
`RAScraftPluginPack` (RPPacks) に内包されていた19種類のカスタムエンチャントおよびデータパック生成機構を抽出し、以下の強化を施した独立単体プラグインです。
1. **バニラエンチャントの限界突破 (Level-Breaking)**: 鋭さVI~X、効率強化VI~X、防護V~Xなど、バニラ上限を超える強化エンチャントの金床合成・表示・適用。
2. **新規カスタムエンチャントの拡充 (全25種)**: 自動精錬、精神感応、経験値ブースト、暗視、水面歩行、魂の誓約を追加。
3. **エンチャント抽出システム (Extractor)**: 装備からエンチャントを剥がして本に還元。
4. **GUIエンチャントカタログ**: ゲーム内で全エンチャントの説明やデモ本の取得ができる直感的なUI。
5. **最新 1.21+ / 26.1+ データパック自動出力**: `pack_format: 101` (`[101, 1]`) 対応。

### 1.2 技術スタック
- **プラットフォーム**: Paper / Purpur 26.1.2 (Java 21 / 25)
- **ビルドツール**: Apache Maven 3.9.9 (`pom.xml` / `mvnw.cmd`)
- **パッケージ**: `net.akabox.enhancedenchantbook`

---

## 2. 全25種 カスタムエンチャント仕様一覧

| ID | 名称 (和名) | 英名 | 対応アイテム | 最大Lv | Tier (レア度) | 主な効果・詳細仕様 |
| :--- | :--- | :--- | :--- | :---: | :---: | :--- |
| `wide_mining` | 採掘範囲 | Wide Mining | ツルハシ, シャベル | 1 | RARE | 採掘時に周囲3x3範囲を一括破壊。保護領域や指定外ブロックは自動スキップ。 |
| `smelting_touch` | 自動精錬 | Smelting Touch | ツルハシ, シャベル, 斧 | 1 | UNCOMMON | 鉄・金・銅・原木・砂・粘土などを採掘時に精錬後アイテムとして即座にドロップ。 |
| `telepathy` | 精神感応 | Telepathy | 全ツール, 武器, 弓 | 1 | RARE | 破壊ブロックのドロップやモブ討伐ドロップを直接インベントリに回収。 |
| `experience_boost` | 叡智 | Experience Boost | 全ツール, 武器, 弓 | 3 | UNCOMMON | 採掘時・討伐時の獲得経験値量を増加 (Lv1: +50%, Lv2: +100%, Lv3: +150%)。 |
| `lumberjack` | 一括伐採 | Lumberjack | 斧 | 1 | RARE | 原木破壊時に木全体と葉ブロックを一括伐採。1tickあたり1msのCPUタイムバジェット分散破壊によりサーバー負荷・TPS低下を完全防止。耐久度保護機能内蔵。 |
| `wide_harvesting` | 収穫範囲 | Wide Harvesting | クワ | 1 | UNCOMMON | 成熟作物の収穫時、周囲3x3範囲の作物を一括収穫。 |
| `auto_plant` | 種蒔き効率 | Auto Plant | クワ | 1 | UNCOMMON | 成熟作物を収穫した際、自動的に種を消費して即座に再植え付け。収穫範囲併用時は3x3一括再植え付け。 |
| `wide_mowing` | 草刈特効 | Wide Mowing | クワ | 1 | COMMON | 雑草やシダを破壊した際、周囲7x7x3範囲の雑草を一括除去。 |
| `wide_plowing` | 耕起範囲 | Wide Plowing | クワ | 1 | COMMON | 地面を耕した際、周囲3x3範囲の土ブロックを一括で耕地に変換。 |
| `bloodsucking` | 吸血 | Bloodsucking | 剣, 斧 | 3 | EPIC | 敵撃破時、対象の最大HPの一定割合(Lv1: 5%, Lv2: 10%, Lv3: 15%)を回復。 |
| `shield_of_thorn` | 棘の盾 | Shield of Thorn | 盾 | 3 | RARE | 盾ガード時、正面からの近接攻撃ダメージを攻撃者に反射(Lv1: 1.0倍, Lv2: 1.5倍, Lv3: 2.0倍)。 |
| `deflection` | 偏向 | Deflection | チェストプレート | 3 | EPIC | 飛び道具被弾時、確率(Lv1: 16%, Lv2: 32%, Lv3: 50%)で無効化＆カウンタークリティカル矢を射出(矢dupe防止)。 |
| `soulbound` | 魂の誓約 | Soulbound | 全アイテム | 1 | LEGENDARY | プレイヤー死亡時にアイテムがドロップせず、インベントリにそのまま保持。 |
| `auto_shot` | 自動装填 | Auto Shot | クロスボウ | 2 | UNCOMMON | クロスボウ発射後、インベントリから矢や花火を自動装填(Lv1: 1.0秒CD, Lv2: 0.5秒CD)。 |
| `burst` | バースト | Burst | 弓, クロスボウ | 3 | EPIC | 射撃時に連続バースト連射 (Lv1: +1発, Lv2: +2発, Lv3: +3発)。 |
| `bomb_shot` | ボムショット | Bomb Shot | 弓, クロスボウ | 1 | EPIC | 着弾時に強力な爆発を引き起こす矢を射出。 |
| `poison_shot` | ポイズンショット | Poison Shot | 弓, クロスボウ | 2 | UNCOMMON | 矢に毒効果を付与 (Lv1: 毒I, Lv2: 毒II)。 |
| `frozen_shot` | フローズンショット | Frozen Shot | 弓, クロスボウ | 2 | UNCOMMON | 矢に移動速度低下および凍結エフェクトを付与。 |
| `harpoon_shot` | ハープーンショット | Harpoon Shot | 弓, クロスボウ | 1 | RARE | 重力ゼロ・超高速直進の銛矢を射出。 |
| `agility` | 俊足 | Agility | ブーツ | 2 | UNCOMMON | 移動速度を常時向上 (Lv1: +50%, Lv2: +100%)。 |
| `leaping` | 跳躍 | Leaping | レギンス, ブーツ | 2 | UNCOMMON | 跳躍力上昇 (Lv1: 跳躍I, Lv2: 跳躍II) を常時付与（暗視同等ロジック・脱衣時即時解除）。 |
| `antigravity` | 反重力 | Antigravity | ブーツ | 1 | EPIC | 重力を約1/3(0.025)に低下させ、落下ダメージを完全無効化。 |
| `anti_venom` | 毒耐性 | Anti Venom | チェストプレート | 1 | RARE | 毒・ウィザー持続80%短縮＆魔法ダメージ75%軽減 (回復効果10%低下の副作用あり)。 |
| `night_vision` | 暗視 | Night Vision | ヘルメット | 1 | UNCOMMON | ヘルメット装備中に常時暗視効果を付与。 |

---

## 3. エンチャント台拡張＆バニラ限界突破システム

### 3.1 エンチャント台拡張 (Enchanting Table Enhancement)
- **本棚認識上限の拡張**:
  - バニラ最大 15 個から **最大 30 個** に拡張。
  - 周囲2ブロック以内、高さ4層（-1〜2）に配置された本棚（`BOOKSHELF` / `CHISELED_BOOKSHELF`）を最大30個まで認識。
- **必要XPレベル上限の拡張**:
  - バニラ最大 30 レベルから **最大 60 レベル** に拡張（第3スロットで最大60XPレベル要求）。
- **限界突破レベル (最大 Lv 10 / X) およびカスタムエンチャントの出現**:
  - コスト 30〜60 の高レベルエンチャント時に、バニラ上限を超えた **レベル VI〜X (10)**（鋭さVI〜X、効率強化VI〜X、ダメージ軽減VI〜X、耐久力IV〜X等）が直接出現・付与。
  - 高レベルエンチャント時にカスタムエンチャント（`enhancedenchantbook:*`）も確率で抽選付与。

### 3.2 金床合成 (Anvil Combine)
- **限界突破合成**:
  - レベル N ＋ レベル N ＝ レベル N+1 (設定された上限まで、例: 鋭さ V ＋ 鋭さ V ＝ **鋭さ VI**)
- **コスト上限緩和 (Bypass Too Expensive)**:
  - バニラ金床の40レベル制限を突破し、高レベル合成も確実に完遂可能。
- **表示仕様**:
  - Minecraft 1.21 ネイティブのコンポーネント表示に完全委託（独自Loreや不要な行の重複を完全排除）。

---

## 4. コマンド・権限一覧

### コマンド (`/eeb`, `/enhancedenchantbook`)
- `/eeb menu` (または `/eeb gui`): エンチャントカタログGUIを開く
- `/eeb extract`: メインハンドの装備からオフハンドの空白本へエンチャントを抽出
- `/eeb list`: 登録済みカスタムエンチャント一覧とTierを表示
- `/eeb book <enchant> [level]`: 指定レベルのカスタムエンチャント本を取得 (管理者用)
- `/eeb give <player> <enchant> [level]`: プレイヤーに本を付与 (管理者用)
- `/eeb enchant <enchant> [level]`: メインハンド装備に直接付与 (管理者用)
- `/eeb reload`: 全設定ファイルとデータパックを再読み込み (管理者用)

### 権限 (Permissions)
- `enhancedenchantbook.use`: 基本利用権限 (デフォルト: true)
- `enhancedenchantbook.gui`: カタログGUI利用権限 (デフォルト: true)
- `enhancedenchantbook.extract`: エンチャント抽出機能利用権限 (デフォルト: true)
- `enhancedenchantbook.admin`: 管理者コマンド利用権限 (デフォルト: op)
