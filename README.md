# EnhancedEnchantBook 1.5.1

Paper / Purpur **26.1.2・26.2・26.3・26.4（26.4.1含む）**、Java **25** 向けの強化・カスタムエンチャントプラグインです。  
**全38種類のカスタムエンチャント**、バニラエンチャントの限界突破、金床合成・抽出、GUIカタログ、エンチャント台／司書取引／戦利品対応、およびゲーム内設定管理コマンドを提供します。

---

## 主な特徴

- **全38種類のカスタムエンチャント**: 採掘・農業・林業（`wide_mining`, `vein_mining`, `lumberjack` 等）、近接戦闘・防御（`bloodsucking`, `executioner`, `shield_of_thorn`, `reflection`, `light_shield`, `soulbound` 等）、遠隔射撃（`auto_shot`, `burst`, `overload`, `grappler`, `homing_shot`, `supercharge`, `trajectory_view` 等）、防具・機動力（`flight`, `health_boost`, `agility`, `leaping`, `antigravity`, `acrobatics`, `anti_venom`, `night_vision`）。
- **バニラ限界突破とエンチャント台拡張**: 本棚最大30個・必要XP最大60レベル対応、Tier・レベル・限界突破種別ごとの候補許可率制御、金床の40レベル上限緩和。
- **データパック自動出力＆bootstrap有効化**: 起動前に `plugins/EnhancedEnchantBook/datapacks/enhanced_enchantments/`（パックID: `EnhancedEnchantBook/enhanced_enchantments`）を自動生成・有効化し、38種すべてをネイティブエンチャントとして登録。
- **ゲーム内設定管理 (`/eeb admin config`)**: 4つの設定ファイル全項目の閲覧・`ConfigValidator` 検証付き編集・メモリ一時反映（`temp`）とバックアップ付きYAML保存（`save`）・既定値リセットに対応。
- **安全な設定自動移行**: バージョンアップ時は変更前バックアップを作成したうえで不足項目のみ補完し、管理者の独自値・コメントを保持。

---

## 導入と更新

1. サーバーを停止し、`plugins/` 内の旧JARを `EnhancedEnchantBook-1.5.1.jar` へ置き換えます（設定ファイルの手動削除は不要です）。
2. サーバーを通常起動します。bootstrap処理によりレジストリー構築前にデータパックが自動生成・有効化されます。
3. 起動後、`/eeb admin datapack status` および [テストキット確認手順](docs/guides/TESTKIT_GUIDE.md) で動作を確認します。

> 詳しいバージョンアップ時の注意点や設定移行仕様は [アップデート・移行ガイド](docs/guides/UPGRADE_GUIDE.md) を参照してください。  
> エンチャントの最大レベル・Tier・対応装備タグ・チャージ時間などの起動時レジストリー定義を変更した場合は、サーバーの再起動が必要です。

---

## 主なコマンド

| コマンド | 権限 | 概要 |
|---|---|---|
| `/eeb` / `/eeb help` | 利用可能な権限があること | 許可された操作のみを一覧表示 |
| `/eeb menu` | `enhancedenchantbook.gui` | エンチャントカタログGUIを開く（クリック取得は管理者権限が必要） |
| `/eeb list [category\|page]` | `enhancedenchantbook.use` | 有効なエンチャント一覧を表示 |
| `/eeb extract` | `enhancedenchantbook.extract` | メインハンド装備のエンチャントをオフハンドの本へ抽出 |
| `/eeb admin book <enchant> [level]` | `enhancedenchantbook.admin` | カスタムエンチャント本を取得 |
| `/eeb admin give <player> <enchant> [level]` | `enhancedenchantbook.admin` | 指定プレイヤーへエンチャント本を付与 |
| `/eeb admin enchant <enchant> [level]` | `enhancedenchantbook.admin` | 手持ち装備へエンチャントを直接付与 |
| `/eeb admin testkit [category]` | `enhancedenchantbook.admin` | 検証用装備・本一括付与（`all` / `mining` / `farming` / `forestry` / `combat` / `ranged` / `armor` / `books`） |
| `/eeb admin config <edit\|get\|info\|list\|reset\|diff\|save>` | `enhancedenchantbook.admin` | 設定項目の確認・一時変更・YAML保存・既定値リセット |
| `/eeb admin datapack <status\|reload>` | `enhancedenchantbook.admin` | データパック認識状態の確認と再出力 |
| `/eeb admin reload` | `enhancedenchantbook.admin` | 設定再読み込みとデータパック再出力（未保存の一時変更は破棄） |

詳細は [コマンド案内](docs/guides/COMMANDS_GUIDE.md) を参照してください。

---

## ビルドとテスト

```powershell
# ビルド・単体テスト実行・JARパッケージ生成
.\mvnw.cmd clean package

# Paper 26.1.2 / 26.2 / 26.3 / 26.4 API 互換検証
.\mvnw.cmd verify
.\mvnw.cmd "-Dpaper-api.version=26.2.build.133-stable" verify
.\mvnw.cmd "-Dpaper-api.version=26.3.build.278-stable" verify
.\mvnw.cmd "-Dpaper-api.version=26.4.1.build.94-beta" verify
```

共通JARは Paper 26.1.2 API を基準にビルドされ、26.1.2〜26.4.1 でそのまま動作します。自動統合テストハーネスの実行手順は [実サーバー統合テストガイド](integration/README.md) を参照してください。

---

## ドキュメント

全体索引は [docs/README.md](docs/README.md) にまとめています。

| カテゴリ | ドキュメント | 内容 |
|---|---|---|
| 全体仕様 | [ENHANCED_ENCHANT_BOOK_DETAIL.md](ENHANCED_ENCHANT_BOOK_DETAIL.md) | アーキテクチャ、全38種仕様、面判定アルゴリズム、データパック・テスト技術仕様 |
| リファレンス | [ENCHANTMENTS_REFERENCE.md](docs/guides/ENCHANTMENTS_REFERENCE.md) | 全38種の効果・対象アイテム・排他関係・詳細挙動 |
| コマンド | [COMMANDS_GUIDE.md](docs/guides/COMMANDS_GUIDE.md) | コマンド体系、権限、TAB補完、`/eeb admin config` 詳細 |
| 更新ガイド | [UPGRADE_GUIDE.md](docs/guides/UPGRADE_GUIDE.md) | 各バージョンからの更新・移行手順 |
| 検証手順 | [TESTKIT_GUIDE.md](docs/guides/TESTKIT_GUIDE.md) / [VERIFICATION_CHECKLIST.md](docs/guides/VERIFICATION_CHECKLIST.md) | テストキットによる実機確認手順とチェックリスト |
| 設計・調整 | [docs/design/](docs/design/) / [balance/README.md](balance/README.md) | 照準誘導、エンチャント台抽選確率、連射命中、戦闘・報酬バランス設計 |
| 更新履歴 | [RELEASE_1.5.1.md](docs/releases/RELEASE_1.5.1.md) / [releases/README.md](docs/releases/README.md) | v1.5.1 更新内容および過去リリースノート一覧 |
