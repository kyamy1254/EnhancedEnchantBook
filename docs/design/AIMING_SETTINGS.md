# 弾道予測・ホーミングの設定（1.3.4）

`plugins/EnhancedEnchantBook/enchantments.yml` の `enchantments.trajectory_view` と `enchantments.homing_shot` を編集し、`/eeb admin reload` で反映します。名前・最大レベルなど登録内容の変更はサーバー再起動が必要です。設定ファイルを削除する必要はありません。

## 弾道予測：trajectory_view

| キー | 標準 | 許容範囲・意味 |
|---|---|---|
| preview-particle | HAPPY_VILLAGER | 骨粉成長の緑の星。END_ROD / ELECTRIC_SPARK も選択可能。追加データが必要な粒子は拒否 |
| preview-ticks | 5 | 更新間隔、2〜100tick |
| preview-steps | 24 | 予測する物理ステップ、1〜64 |
| preview-range | 32 | 予測距離、1〜128ブロック |
| preview-min-distance | 4.0 | 手前の線を隠す距離、0〜16。preview-range未満 |
| preview-point-spacing | 0.75 | 線のサンプル間隔の目安、0.25〜4ブロック |
| preview-max-points | 64 | 1回の線の最大点数、1〜128 |
| impact-radius | 0.28 | 着弾の輪の半径、0.05〜2ブロック。輪12点＋中心1点は線の上限と別枠 |

表示は射手だけです。速度・散らばり0で配置しますが、粒子固有の寿命・アニメーションはクライアントに依存します。中央の矢とブロック衝突の予測で、動く敵・散らばり・拡散の左右の矢は予測しません。粒子全体の有効/無効は `config.yml` の `effects.particles` です。

## ホーミング弾：homing_shot

| キー | 標準 | 許容範囲・意味 |
|---|---|---|
| lock-range | 64 | プレイヤーから捕捉点までの距離。捕捉中と完了後の保持に共通、1〜128ブロック |
| lock-cone-degrees | 12 | 捕捉中に必要な照準の半角、1〜60度 |
| lock-retain-cone-degrees | 27 | 完了後の保持の半角、1〜60度、捕捉角以上 |
| lock-stage-ticks | 10 | 3段階の間隔、1〜100tick。最初の音から2区間で完了 |
| dragon-target-part | HEAD | HEAD＝頭、BODY＝胴体。毎回その部位の現在の当たり判定中心を狙う |
| tracking-range | 64 | 矢から追尾点までの距離、1〜128ブロック。総飛距離ではない |
| tracking-lifetime-ticks | 100 | 発射後の追尾期限、1〜12000tick。20tickは通常1秒 |
| turn-degrees-per-tick-lv1 | 3.0 | Lv1の1tickあたりの最大旋回、0.1〜30度 |
| turn-degrees-per-tick-lv2 | 6.0 | Lv2の最大旋回、0.1〜30度 |
| turn-degrees-per-tick-lv3 | 9.0 | Lv3の最大旋回、0.1〜30度 |
| damage-multiplier | 0.75 | 基礎ダメージ倍率、0〜1。未捕捉でも適用 |
| sound | true | 経験値音の3段階チャージ音。effects.soundsもtrueが必要 |
| charge-gauge | true | 捕捉表示の有効/無効 |
| charge-gauge-style | SUBTITLE | SUBTITLE＝三灯式サブタイトル、BOSS_BAR＝従来の進捗バー |
| charge-gauge-symbol | _ | 3つ並べる記号、1〜4文字。空白のみ・制御文字は不可 |
| charge-gauge-inactive-color | DARK_GRAY | 未点灯色 |
| charge-gauge-active-color | RED | 捕捉中に左から点灯する色 |
| charge-gauge-complete-color | GREEN | 捕捉完了時の3つ全部の色 |
| charge-gauge-display-ticks | 6 | サブタイトルの残存時間、4〜100tick。捕捉中は2tickごとに更新 |

対象の部位が読み取れない環境では、エンドラの最大の実部位を代用します。本体の目へ戻して空間を狙い続ける動作を避けます。頭を狙う場合は頭へ照準を向けて捕捉してください。対象の同一性は親のエンドラで保持し、部位が動くたびに別の敵へ捕捉し直しません。通常の敵は従来どおり目を狙います。

壁、未読込チャンク、対象/射手の死亡・退出・別ワールドなどで誘導は終了します。追尾期限終了後も矢自体は通常どおり残ります。バニラの重力・速度低下・エンドラの矢に対する防御は維持し、強制命中や直接ダメージは行いません。

## 更新時の扱い

`settings-version: 4` へ更新し、従来の標準値 `lock-range: 32` だけを一度64へ変更します。独自の距離や他の設定は保持し、新しい項目を追加します。変更前の設定は `config-backups` に保存します。更新後に32へ戻すこともできます。

発射済みの矢の旋回量と期限は発射時に固定します。距離や対象部位は現在の設定を参照するため、飛行中に変更せず、捕捉を解除して再度撃って比較してください。不正な値は保存・反映前に拒否します。


## 三灯式の表示

標準では「_ _ _」が1つ赤→2つ赤→3つ全部緑と変化し、経験値音の3段階と同期します。色は `RED` などのMinecraft色名、または `"#RRGGBB"` で指定できます。例えば `charge-gauge-symbol: "●"` で丸いライトにできます。

サブタイトルはバニラのタイトルと共有の表示枠です。同じ枠を使う他プラグインと同時表示したい場合は `BOSS_BAR` を選んでください。解除時にタイトル全消去は送らず、最後の表示は設定した残存時間で自然に消えます。バー表示では自分のバーだけを閉じます。

1.3.4では自動装填の旧上限1・2も一度だけ3へ更新します。標準はLv I・II・IIIです。更新前の設定はバックアップし、設定更新版4以降に管理者が意図して1・2へ制限した値は保持します。
