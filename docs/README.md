# EnhancedEnchantBook ドキュメント一覧

本ディレクトリには、[EnhancedEnchantBook](../README.md)（v1.5.0 / Paper・Purpur 26.1.2・26.2 / Java 25）の運用ガイド、設計資料、リリースノート、監査記録を格納しています。

## ルートドキュメント

| ドキュメント | 内容 |
|---|---|
| [README.md](../README.md) | プラグイン概要、導入手順、主なコマンド、ビルド方法 |
| [ENHANCED_ENCHANT_BOOK_DETAIL.md](../ENHANCED_ENCHANT_BOOK_DETAIL.md) | システム全体の詳細技術仕様書（アーキテクチャ、全37種一覧、面判定アルゴリズム、限界突破、データパック自動有効化、テスト仕様） |

## 運用・リファレンス（[guides/](guides/)）

| ドキュメント | 内容 |
|---|---|
| [ENCHANTMENTS_REFERENCE.md](guides/ENCHANTMENTS_REFERENCE.md) | 全37種カスタムエンチャントの効果・対応装備・排他関係・詳細仕様リファレンス |
| [COMMANDS_GUIDE.md](guides/COMMANDS_GUIDE.md) | 一般・管理者コマンド、権限、TAB補完、`/eeb admin config` 設定管理ガイド |
| [UPGRADE_GUIDE.md](guides/UPGRADE_GUIDE.md) | バージョン更新時の設定自動移行・バックアップ・再起動仕様ガイド |
| [TESTKIT_GUIDE.md](guides/TESTKIT_GUIDE.md) | `/eeb admin testkit` を使った実サーバー動作確認手順とテスト項目 |
| [VERIFICATION_CHECKLIST.md](guides/VERIFICATION_CHECKLIST.md) | サーバー導入後の回帰確認チェックリスト |

## 設計・バランス資料（[design/](design/)・[balance/](../balance/)）

| ドキュメント | 内容 |
|---|---|
| [AIMING_DESIGN.md](design/AIMING_DESIGN.md) | 弾道予測・ホーミング弾の捕捉／追尾／クライアント表示設計 |
| [AIMING_SETTINGS.md](design/AIMING_SETTINGS.md) | 弾道予測・ホーミング弾の設定項目一覧と互換ルール |
| [ENCHANTING_TABLE_BALANCE.md](design/ENCHANTING_TABLE_BALANCE.md) | エンチャント台の候補許可率（Tier別・レベル別・限界突破別）仕様と設定例 |
| [RAPID_HITS_DESIGN.md](design/RAPID_HITS_DESIGN.md) | バースト・自動装填の連続命中（無敵時間制御）設計仕様 |
| [balance/README.md](../balance/README.md) | 戦闘ダメージ倍率・棘の盾タイミング防御・司書価格・入手確率のバランス設計 |
| [balance/RESEARCH_1.3.5.md](../balance/RESEARCH_1.3.5.md) | 1.4.0バランス調整前の調査メモ・比較計算根拠 |

## 統合テスト（[integration/](../integration/)）

| ドキュメント | 内容 |
|---|---|
| [integration/README.md](../integration/README.md) | Paper / Purpur 実サーバー自動統合テストハーネス実行手順とシナリオ一覧 |

## リリースノート・過去の監査記録

| ドキュメント | 内容 |
|---|---|
| [releases/README.md](releases/README.md) | 1.2.2 〜 1.5.0 のリリースノート索引 |
| [releases/RELEASE_1.5.0.md](releases/RELEASE_1.5.0.md) | 最新版 v1.5.0 の新エンチャント7種・仕様変更・`/eeb admin config` 等 |
| [audits/BUG_AUDIT_2026-10-18.md](audits/BUG_AUDIT_2026-10-18.md) | v1.3.2〜1.3.4 監査記録と修正方針 |
| [audits/REVIEW_FIXES_1.2.1.md](audits/REVIEW_FIXES_1.2.1.md) | v1.2.1 レビュー指摘事項と修正記録 |
| [audits/AUDIT_REPORT.md](audits/AUDIT_REPORT.md) | 初期リファクタリング・品質監査レポート |
