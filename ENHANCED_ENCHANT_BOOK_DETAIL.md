# EnhancedEnchantBook 詳細仕様書 (ENHANCED_ENCHANT_BOOK_DETAIL)

本ドキュメントは、Minecraft 1.21+ / 26.1+ (Paper / Purpur) 向け強化・追加エンチャント本プラグイン `EnhancedEnchantBook` の設計、全38種類のカスタムエンチャント、バニラエンチャント限界突破システム、金床合成ルール、データパック連携および自動認識・ホットリロード機構、コマンド・GUI、テスト仕様を網羅した詳細技術仕様書です。

---

## 1. システムアーキテクチャ概要

### 1.1 背景と目的
`RAScraftPluginPack` (RPPacks) に内包されていたカスタムエンチャントおよびデータパック生成機構を抽出し、以下の強化を施した独立単体プラグインです。
1. **バニラエンチャントの限界突破 (Level-Breaking)**: 鋭さVI~X、効率強化VI~X、防護V~Xなど、バニラ上限を超える強化エンチャントの金床合成・表示・適用。
2. **新規カスタムエンチャントの拡充 (全38種)**: 自動精錬、精神感応、経験値ブースト、暗視、水面歩行、魂の誓約、グラップラー、反射、軽量盾、飛行、体力増強、鉱脈採掘、オーバーロード、アクロバットなどを追加。
3. **エンチャント抽出システム (Extractor)**: 装備からエンチャントを剥がして本に還元。
4. **GUIエンチャントカタログ**: ゲーム内で全エンチャントの説明やデモ本の取得ができる直感的なUI。
5. **最新 1.21+ / 26.1〜26.4 データパック自動出力と即時有効化**: `min_format: [101, 0]` 〜 `max_format: [129, 0]` 対応。Paper の `DatapackRegistrar` を活用した初回自動有効化機構を搭載。
6. **多層面判定による採掘範囲 (Wide Mining)**: 破壊面（上面・下面・東西面・南北面）をミリ秒単位で正確に識別し、自然な3x3採掘を実現。
7. **包括的テスト環境**: JUnit 5 によるIDE単体テストと、ゲーム内テスト用コマンド・ファンクションスクリプトの双方を配備。

### 1.2 技術スタック
- **プラットフォーム**: Paper / Purpur 26.1.2 〜 26.4（26.4.1含む） / Java 25
- **ビルドツール**: Apache Maven 3.9.9 (`pom.xml` / `mvnw.cmd`)
- **テストフレームワーク**: JUnit Jupiter 5.10.2
- **パッケージ**: `net.akabox.enhancedenchantbook`

---

## 2. 全38種 カスタムエンチャント仕様一覧

| ID | 名称 (和名) | 英名 | 対応アイテム | 最大Lv | Tier (レア度) | 主な効果・詳細仕様 |
| :--- | :--- | :--- | :--- | :---: | :---: | :--- |
| `wide_mining` | 採掘範囲 | Wide Mining | ツルハシ, シャベル | 1 | RARE | 採掘時に対象面の向きに応じて周囲3x3範囲を一括破壊。保護領域や指定外ブロックは自動スキップ（詳細は2.1参照）。`vein_mining` と排他。 |
| `vein_mining` | 鉱脈採掘 | Vein Mining | ツルハシ | 3 | RARE | 隣接26近傍の同種鉱石（通常＋深層岩を同一グループ扱い）を連鎖採掘（Lv1:16/Lv2:32/Lv3:64個）。`wide_mining` と排他。適正ツール判定＆低耐久安全停止。 |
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
| `deflection` | 偏向 | Deflection | チェストプレート | 3 | EPIC | 飛び道具被弾時、確率(Lv1: 10%, Lv2: 20%, Lv3: 30%)で無効化＆射手方向へ反撃。飛来した投擲物の種別を保持して反射。旧盾用偏向は「反射」へ自動移行。 |
| `reflection` | 反射 | Reflection | 盾 | 3 | EPIC | 盾で正面（半角80度以内）をガード時、飛び道具を確定100%反射（耐久1消費・反撃基礎上限 Lv1:4 / Lv2:5 / Lv3:6HP）。 |
| `light_shield` | 軽量盾 | Light Shield | 盾 | 3 | RARE | `minecraft:use_effects` データコンポーネント（構え中移動速度係数 Lv1:約0.47 / Lv2:約0.73 / Lv3:1.0）を同期し、通常歩行と同等まで減速を軽減。 |
| `soulbound` | 魂の誓約 | Soulbound | 全アイテム | 1 | LEGENDARY | プレイヤー死亡時にアイテムがドロップせず、インベントリにそのまま保持。 |
| `auto_shot` | 自動装填 | Auto Shot | クロスボウ | 3 | UNCOMMON | クロスボウ発射後、インベントリから矢や花火を自動装填(Lv1: 0.4秒, Lv2: 0.3秒, Lv3: 0.2秒)。オフハンド優先・非保持時は通常矢を最優先装填。グラップラーと併用可、バニラ「高速装填 (`quick_charge`)」とは排他。 |
| `burst` | バースト | Burst | 弓, クロスボウ | 3 | EPIC | 射撃時に連続バースト連射 (Lv1: +1発, Lv2: +2発, Lv3: +3発)。クロスボウは装填時に追加分をある分だけ端数なしで一括先払い消費（弓は従来どおり発射時消費）。 |
| `bomb_shot` | ボムショット | Bomb Shot | 弓, クロスボウ | 1 | EPIC | 着弾時に強力な爆発を引き起こす矢を射出。 |
| `poison_shot` | ポイズンショット | Poison Shot | 弓, クロスボウ | 2 | UNCOMMON | 矢に毒効果を付与 (Lv1: 毒I, Lv2: 毒II)。 |
| `frozen_shot` | フローズンショット | Frozen Shot | 弓, クロスボウ | 2 | UNCOMMON | 矢に移動速度低下および凍結エフェクトを付与。 |
| `harpoon_shot` | ハープーンショット | Harpoon Shot | 弓, クロスボウ | 1 | RARE | 重力ゼロ・超高速直進の銛矢を射出。 |
| `agility` | 俊足 | Agility | ブーツ | 2 | UNCOMMON | 移動速度を常時向上 (Lv1: +50%, Lv2: +100%)。 |
| `leaping` | 跳躍 | Leaping | レギンス, ブーツ | 2 | UNCOMMON | 跳躍力上昇 (Lv1: 跳躍I, Lv2: 跳躍II) を常時付与（暗視同等ロジック・脱衣時即時解除）。 |
| `antigravity` | 反重力 | Antigravity | ブーツ | 1 | EPIC | 重力を約1/3(0.025)に低下させ、落下ダメージを完全無効化。`acrobatics` と排他。 |
| `acrobatics` | アクロバット | Acrobatics | ブーツ | 3 | RARE | 落下高さに応じた確率で受け身を取り落下ダメージを無効化（高所ほど難化しLv1〜3で確率倍率上昇）。`antigravity` と排他。 |
| `anti_venom` | 毒耐性 | Anti Venom | チェストプレート | 1 | RARE | 毒・ウィザー持続80%短縮＆魔法ダメージ75%軽減 (回復効果10%低下の副作用あり)。 |
| `night_vision` | 暗視 | Night Vision | ヘルメット | 1 | UNCOMMON | ヘルメット装備中に常時暗視効果を付与。 |
| `trajectory_view` | 弾道予測 | Trajectory View | 弓, クロスボウ | 1 | RARE | 弓引き中・装填済みクロスボウ所持中に予測弾道をパーティクルで可視化。 |
| `homing_shot` | ホーミング弾 | Homing Shot | 弓 | 3 | EPIC | チャージ中に敵をロックオンして追尾する誘導弾。被ロックオン対象へ警告通知。 |
| `executioner` | 追い打ち | Executioner | 剣, 斧 | 2 | EPIC | 残りHPが一定以下の瀕死の敵（Lv1: 30%, Lv2: 40%以下）に追加ダメージ（+30%/+50%）。 |
| `supercharge` | スーパーチャージ | Supercharge | 弓 | 3 | EPIC | 最大チャージ限界を超えて引き続けることで初速・貫通力を大幅向上。直線レーザー軌道。フルチャージ時に「チャージ完了！」表示＋効果音（段階到達時のみ一瞬の青色パーティクル、完了継続エンドロッドは他プレイヤー向けのみ表示）。Lv3で盾ガードを一時無効化。 |
| `recoil` | 反動 | Recoil | 弓, クロスボウ | 3 | EPIC | 射撃時の反動で射手自身を発射方向と逆向きにノックバック。スニーク中は相手を吹き飛ばす。着地後初回の小ジャンプ／低空射撃（離地12t以内または地上高2.0m以内）は通常反動を許容し、それ以降の非滑空空中ではナーフ倍率(0.35)・1回制限・速度/Y上限・クールダウン15tを適用。エリトラ滑空時もクールダウン・速度上限あり。 |
| `levitation_arrow` | 浮遊弾 | Levitation Arrow | 弓, クロスボウ | 2 | EPIC | 命中した対象に浮遊（Levitation I/II）効果を付与し、空中に浮き上がらせて拘束（3秒/5秒）。貫通対応。 |
| `grappler` | グラップラー | Grappler | クロスボウ | 3 | EPIC | 装填した矢を1本消費して無重力アンカー矢を発射し、ブロック着弾で高速移動、エンティティ命中時は軽微な矢ダメージ（アイテムは非ダメージ）を与えて射手のもとへ引き寄せ（Lv1:30m/Lv2:60m/Lv3:90m）。発射時耐久4消費・着地落下1回保護・空中チェイン対応。 |
| `flight` | 飛行 | Flight | ブーツ | 1 | MYTHIC | ブーツ装備中にクリエイティブ飛行を付与（標準速度0.075）。飛行中5秒ごとに耐久1・空腹を消費し、破損直前は10秒着地保護付きで安全解除。 |
| `health_boost` | 体力増強 | Health Boost | チェストプレート | 5 | EPIC | チェストプレート装備時、最大体力を1レベルごとに2ハート分（+4HP）増加（Lv5で+10ハート / +20HP）。 |
| `overload` | オーバーロード | Overload | クロスボウ | 1 | MYTHIC | チャージ時間を+3.75秒延長（計5.0秒）し、装填時に手持ちの矢（最大64本、ある分だけ）を一括消費して超高速ガトリング連射。ロケット花火装填不可。中断時は未発射矢を返却。 |

---

### 2.1 採掘範囲 (Wide Mining) 面判定アルゴリズム仕様

採掘完了時（`BlockBreakEvent`）はブロックが空気化するため、単純なRayTraceでは対象面が `null` になる問題や、視線ピッチ角度による誤認が発生していました。本プラグインでは以下の **3段階多層判定機構 (3-Tier Face Resolution)** を採用しています。

```mermaid
flowchart TD
    A[ブロック破壊イベント発生] --> B{Tier 1: クリック面キャッシュ有効?}
    B -- 同一ブロック & 2秒以内 --> C[キャッシュされたBlockFaceを採用]
    B -- キャッシュなし/期限切れ --> D{Tier 2: BoundingBox RayTrace成功?}
    D -- 交差面取得成功 --> E[RayTrace交差面を採用]
    D -- 失敗 --> F[Tier 3: 相対ベクトル幾何学判定]
    F --> G[目線からブロック中心へのdx, dy, dzの最大絶対値軸から面を決定]
    C --> H[採掘範囲の算出]
    E --> H
    G --> H
    H --> I{採掘面の向き}
    I -- UP / DOWN --> J[水平3x3: X-Z平面 (dx: -1..1, dz: -1..1, dy=0)]
    I -- EAST / WEST --> K[垂直3x3: Y-Z平面 (dy: -1..1, dz: -1..1, dx=0)]
    I -- NORTH / SOUTH --> L[垂直3x3: X-Y平面 (dx: -1..1, dy: -1..1, dz=0)]
```

#### 判定ステップ
1. **Tier 1 (クリック面キャッシュ)**:
   - `PlayerInteractEvent (LEFT_CLICK_BLOCK)` および `BlockDamageEvent` 発生時に、プレイヤーが叩いた正確なブロック座標と `BlockFace` を `MineClickRecord` としてキャッシュ（TTL: 2,000ms）。
   - 同一ブロックの破壊時であれば、プレイヤーが採掘完了直前に視線を逸らした場合でも100%正確に叩いた面を採用。
2. **Tier 2 (BoundingBox RayTrace)**:
   - 即時破壊（クリエイティブモードや高効率ツールでの瞬時破壊）などでキャッシュが存在しない場合、プレイヤーの現在目線位置と視線ベクトル（6.0ブロック）を用いて対象ブロックのバウンディングボックスとの精密交点から衝突面を取得。
3. **Tier 3 (相対幾何ベクトル判定)**:
   - ブロック中心座標に対するプレイヤー目線位置の相対ベクトル $(dx = P_x - B_x, dy = P_y - B_y, dz = P_z - B_z)$ を計算。
   - 各軸の絶対値のうち最大となる成分を採用：
     - $|dy| \ge |dx|$ かつ $|dy| \ge |dz|$: $dy > 0$ なら `UP`（床）、$dy < 0$ なら `DOWN`（天井）
     - $|dx| \ge |dz|$: $dx > 0$ なら `EAST`（西向きに掘っている）、$dx < 0$ なら `WEST`
     - それ以外: $dz > 0$ なら `SOUTH`、$dz < 0$ なら `NORTH`
   - この幾何学的フォールバックにより、視線角度によらず常に最も自然な破壊面が選択されます。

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
- `/eeb testkit [category]`: テスト用フル装備・ツール・エンチャント本を一括付与 (管理者用)
  - 引数: `all`, `mining`, `farming`, `forestry`, `combat`, `ranged`, `armor`, `books`
- `/eeb datapack [status|reload]`: データパックの認識・有効化状態の確認と即時同期 (管理者用)
- `/eeb admin config <edit|get|info|list|reset|diff|save>`: 4つのYAML設定（`config` / `enchantments` / `vanilla_limits` / `loot`）の一覧・詳細（現在値/既定値/説明）・一時編集 (`temp`)・ファイル保存 (`save`)・既定値リセット・差分確認 (管理者用・TAB補完対応)
- `/eeb reload`: 全設定ファイルとデータパックを再読み込み (管理者用)

### 権限 (Permissions)
- `enhancedenchantbook.use`: 基本利用権限 (デフォルト: true)
- `enhancedenchantbook.gui`: カタログGUI利用権限 (デフォルト: true)
- `enhancedenchantbook.extract`: エンチャント抽出機能利用権限 (デフォルト: true)
- `enhancedenchantbook.admin`: 管理者コマンド利用権限 (デフォルト: op)

---

## 5. データパック自動出力と即時有効化機構 (Datapack Manager)

### 5.1 データパック初回認識・自動有効化フロー
Minecraft 1.21+ / 26.1+ では、サーバー起動時のデータパックスキャン完了後に通常のプラグイン有効化が走るため、`onEnable()` から生成しても初回起動時にデータパックのエンチャント登録が間に合いません。

本プラグインでは Paper Bootstrap（`EnhancedEnchantBootstrap`）と `DatapackRegistrar` を活用し、サーバーのレジストリー構築前にデータパック生成・認識・自動有効化（`autoEnableOnServerStart(true)`）を完了させています。

```mermaid
sequenceDiagram
    autonumber
    participant Server as Minecraft Server (Paper Bootstrap)
    participant Boot as EnhancedEnchantBootstrap
    participant DP as DatapackExporter
    participant Reg as DatapackRegistrar

    Server->>Boot: bootstrap(BootstrapContext)
    Boot->>DP: exportDatapack() (設定読込・JSON生成)
    Boot->>Reg: discoverPack(..., autoEnableOnServerStart=true)
    Server-->>Server: 組み込み/カスタムエンチャントをレジストリーへ統合登録
```

### 5.2 自動エクスポートされるアセット
`plugins/EnhancedEnchantBook/datapacks/enhanced_enchantments/`（パックID: `EnhancedEnchantBook/enhanced_enchantments`）に以下が自動出力されます：
- `pack.mcmeta`: `pack_format: 101` (`min_format: [101, 0]`, `max_format: [129, 0]` — MC 26.1.2 / 26.2 / 26.3 / 26.4・26.4.1 互換)
- `data/enhancedenchantbook/enchantment/*.json`: 全38種類のカスタムエンチャント定義
- `data/minecraft/tags/enchantment/in_enchanting_table.json`: エンチャント台出現タグ
- `data/minecraft/tags/enchantment/on_traded_equipment.json`: 村人取引タグ
- `data/minecraft/tags/enchantment/on_random_loot.json`: 構造物チェストタグ
- `data/enhancedenchantbook/function/test_all.mcfunction`: ゲーム内一括テストファンクション

---

## 6. テスト・検証仕様

### 6.1 IDE / 自動テスト (JUnit 5)
IDE環境およびCI/CDでの高速・安定したテスト実行を保証するため、Paper のネイティブアイテム初期化に依存しない設計を採用しています。
- **`canEnchantMaterial(Material)` の導入**:
  - 全ての `CustomEnchant` 実装において、`ItemStack` を介さず `Material` 単体で適用可否を判定可能。
- **テストスイート (`src/test/java`)**:
  - `CustomEnchantRegistryTest` / `RegistryNamespaceTest`: 全38種類のカスタムエンチャント登録、ID一意性、`EnchantmentMetadata` との網羅一致、名前空間検証。
  - `GrapplerPhysicsTest` / `RangedConflictsTest` / `DeflectionShieldTest` / `PrepaidAmmoAndOverloadTest`: グラップラーの引き寄せ物理・インジケーター色・低耐久保護、カスタム⇔バニラ排他、スーパーチャージ盾無効化時の矢消滅、クロスボウバースト・オーバーロード先払い消費と返却、軽量盾 (`LightShieldController`)・飛行 (`FlightController`)・`CrossbowPrepaidController` の挙動検証。
  - `ConfigEditorTest` / `ConfigValidationTest`: `/eeb admin config` 設定編集・補完・永続化・`ConfigValidator` の検証。
  - `ItemApplicabilityTest` / `EnchantListFormatTest` / `EnchantExtractorTest`: アイテム適合性、`/eeb list`・`/eeb admin enchant` 競合チェック、エンチャント抽出ロジックの検証。
  - `DatapackIntegrityTest` / `DatapackDiscoveryTest`: `pack.mcmeta`、全38種JSON定義、`exclusive_set`、および `test_all.mcfunction` の生成・整合性検証。
  - `WideMiningFaceTest` / `RomanNumeralsTest`: 採掘面判定、3x3ブロック座標生成、ローマ数字変換ロジックの検証。
- **実行コマンド**（全テスト PASS / JARパッケージ生成）:
  ```powershell
  .\mvnw.cmd clean package
  ```

### 6.2 ゲーム内テスト環境
1. **テストキットコマンド**:
   - `/eeb admin testkit all`: 全カスタムエンチャントが付与されたダイヤツール・防具・弓・クロスボウおよび全エンチャント本を一括入手。
   - `/eeb admin testkit mining`: 採掘範囲・鉱脈採掘・自動精錬・自動回収・叡智が付与された検証用ツールを入手。
2. **バッチテストファンクション**:
   ```mcfunction
   /function enhancedenchantbook:test_all
   ```
   実行することで、プレイヤーのインベントリに全カテゴリのテスト用アイテムが即座にセットアップされます。

---

## 7. 関連ドキュメント

- [ドキュメント総目次](docs/README.md)
- [全38種カスタムエンチャントリファレンス](docs/guides/ENCHANTMENTS_REFERENCE.md)
- [コマンド案内（`/eeb admin config` 含む）](docs/guides/COMMANDS_GUIDE.md)
- [アップデート・移行ガイド](docs/guides/UPGRADE_GUIDE.md)
- [テストキット確認手順](docs/guides/TESTKIT_GUIDE.md)
- [v1.5.1 リリースノート](docs/releases/RELEASE_1.5.1.md) / [v1.5.0 リリースノート](docs/releases/RELEASE_1.5.0.md)
