# EnhancedEnchantBook 1.5.0 コマンド案内

一般向けと管理者向けにコマンドを整理し、実行・ヘルプ・TAB補完へ共通の権限定義を適用しています。また、v1.5.0 より `/eeb admin config` 配下で4つのYAML設定の確認・検証付き一時変更・ファイル保存・リセットが行えます。

## 一般向け

| コマンド | 必要な権限 | 操作 |
|---|---|---|
| `/eeb` / `/eeb help` | 利用できる操作があること | 許可された操作を役割別に案内 |
| `/eeb menu` | `enhancedenchantbook.gui` | カタログ閲覧。プレイヤーのみ |
| `/eeb list [category|page]` | `enhancedenchantbook.use` | 有効なエンチャント一覧（適用対象・効果説明付き。ページ番号または `all`/`mining`/`farming`/`combat`/`ranged`/`armor` で絞り込み可能） |
| `/eeb extract` | `enhancedenchantbook.extract` | メインハンドから本へ抽出。プレイヤーのみ |

カタログは、一般参加者には閲覧専用と表示します。本をクリックして取得するには、別途管理者権限が必要です。

## 管理者向け

すべて `enhancedenchantbook.admin` が必要です。

| コマンド | 操作 |
|---|---|
| `/eeb admin` / `/eeb admin help` | 管理者向けヘルプ |
| `/eeb admin book <enchant> [level]` | 自分に本を付与。プレイヤーのみ |
| `/eeb admin give <player> <enchant> [level]` | オンラインの相手に本を付与 |
| `/eeb admin enchant <enchant> [level]` | 手持ち装備へ付与。プレイヤーのみ |
| `/eeb admin testkit [category]` | 検証用キット。プレイヤーのみ |
| `/eeb admin datapack <status|reload>` | 状態確認または再出力 |
| `/eeb admin config <edit|get|info|list|reset|diff|save>` | 設定項目の閲覧・一時変更・ファイル保存・リセット |
| `/eeb admin reload` | 設定再読込み（未保存の一時変更は破棄） |

`/eeb` と `/eeb help` は、その実行者に許可された操作を一般向け・管理者向けの別枠で案内します。コンソールには実行できる操作だけを表示します。

## `/eeb admin config` 詳細

`config.yml` / `enchantments.yml` / `vanilla_limits.yml` / `loot.yml` の全項目をゲーム内およびコンソールから確認・変更できます。項目名・値（真偽値やTier、モード名等）・反映方法はいずれも TAB 補完に対応しています。

| サブコマンド | 動作 |
|---|---|
| `/eeb admin config list [filter|page] [page]` | 設定一覧を表示。`config` / `enchantments` / `vanilla_limits` / `loot` やキーワード（例: `grappler`）で絞り込み可 |
| `/eeb admin config get <key>` / `info <key>` | 項目の現在値・既定値・保存値・型・日本語/英語説明・反映タイミング（即時 / 要再起動）を表示 |
| `/eeb admin config edit <key> <value> [temp|save]` | 設定値を検証付きで変更。第4引数省略時または `temp` はメモリ上の一時適用（再起動・`reload` で元に戻る）、`save` はバックアップを作成して該当YAMLへ保存（他の一時変更は巻き込まず指定キーのみ保存） |
| `/eeb admin config reset <key> [temp|save]` | 指定項目を既定値へ戻す（省略時は `temp`） |
| `/eeb admin config diff` | 既定値と異なる設定（`[変更]`）および未保存の一時変更（`[一時]`）を一覧表示 |
| `/eeb admin config save [all|config|enchantments|vanilla_limits|loot]` | メモリ上の一時変更を検証してファイルへ一括保存 |

### キーの指定形式とリスト編集
- `config.<path>`: `config.yml`（例: `config.anvil.max-anvil-cost`, `config.language`）
- `enchantments.<id>.<param>`: `enchantments.yml`（例: `enchantments.grappler.max-range`, `enchantments.flight.fly-speed`）
- `vanilla_limits.<path>`: `vanilla_limits.yml`（例: `vanilla_limits.limits.sharpness`）
- `loot.<path>`: `loot.yml`（例: `loot.chests.chance`, `loot.chests.tables`）
- 文字列リスト項目（`loot.chests.tables` 等）は `+要素` で追加、`-要素` で削除、`[]` で空リスト化、カンマ区切りで全体置換できます。
- 不正な型・範囲外の値・依存ルール違反（例: ホーミングの `lock-retain-cone-degrees < lock-cone-degrees`）は事前に拒否され、設定は破壊されません。

## 互換性と補完

- 従来の `/eeb menu`、`/eeb extract`、`/eeb book ...` なども同じ権限で動作します。`gui` は `menu` の別名です。
- 最初の補完では、許可された一般向けの操作と `help` を出し、管理者には `admin` も出します。一般向けの権限しかない人には、管理者用の引数候補も出しません。
- 管理者向けは有効なエンチャント、対応するレベル、オンラインの見えるプレイヤー名、キット分類、データパック操作を補完します。
- `give` の4番目の引数のレベルと、途中まで入力した数字も補完します。名前空間付きIDにも対応します。
- `enchant` の候補は、手持ちに対応し、併用できるものへ絞ります。
- 権限を外された後は、以後の実行・補完から反映されます。候補が見えた過去の状態を実行権限として扱いません。
- 管理者権限だけを明示的に与えた場合も、一般向けの `use` 権限を前提にせずルートを利用できます。一般向け権限の個別拒否は維持します。
- レベルの書式・範囲が不正なら、付与せず案内します。余分な引数も黙って無視せず、使い方を表示します。

候補の自動表示はMinecraftクライアントのコマンド候補設定にも依存します。サーバー側はPaperのコマンドAPIへ候補を返します。

## メッセージ

RPPacksの形式に合わせ、区切り線、金色の見出し、本文の字下げ、成功 `✓` / エラー `✗` / 注意 `⚠` / 情報 `ℹ` を使います。日英のメッセージ設定に共通のスタイル項目を追加しました。

既存の独自メッセージやプレフィックスは保持します。不足するスタイル・ヘルプ項目だけを、通常の設定更新と同じくバックアップ付きで追加します。

## 実環境での確認

1. 一般アカウントで `/eeb`、`/eeb help`、`/eeb menu` を試し、管理者コマンドがヘルプ・候補に出ないこと。
2. 管理者の引数を直接入力しても、一般アカウントでは実行できず、補完候補も出ないこと。
3. GUI・抽出権限を個別に許可/拒否し、実行・ヘルプ・候補が一致すること。
4. 管理者で `give` のプレイヤー名、エンチャント名、レベルまで補完できること。非表示のプレイヤーを候補に出さないこと。
5. コンソールではプレイヤー専用操作を案内せず、`give`・再読み込み・状態確認が使えること。
6. 不正なレベルや余分な引数では、アイテムや経験値が変わらないこと。
7. 日英の表示と独自プレフィックス、設定更新時のバックアップを確認すること。

実サーバー環境では上記項目をゲーム内で確認できます。単体テストと互換ビルドの手順は [README.md](../../README.md) を参照してください。
