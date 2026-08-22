# EnhancedEnchantBook

Minecraft 1.21+ / 26.1+ (Paper / Purpur) 向け 強化・追加エンチャント本プラグイン

---

## 主な機能

1. **バニラエンチャント限界突破 (Level-Breaking)**
   - 金床で最大レベル同士（鋭さV＋鋭さV＝鋭さVI等）を合成し、バニラ上限を超えた強化が可能。
   - 美しい専用カラー付きLore（例: `鋭さ VI`, `効率強化 VII`）を自動描画。
2. **全25種類の強力なカスタムエンチャント**
   - 採掘・採取（採掘範囲、自動精錬、精神感応、叡智）
   - 林業（一括伐採）
   - 農業（収穫範囲、種蒔き効率、草刈特効、耕起範囲）
   - 近接戦闘・防御（吸血、棘の盾、偏向、魂の誓約）
   - 遠隔射撃（自動装填、バースト、ボムショット、ポイズンショット、フローズンショット、ハープーンショット）
   - 防具・機動力（俊足、跳躍、反重力、毒耐性、暗視、水面歩行）
3. **エンチャント抽出システム (Extractor)**
   - `/eeb extract` で不要になった装備からエンチャントを本に還元。
4. **GUIエンチャントカタログ**
   - `/eeb menu` でゲーム内から全エンチャントの説明や本を確認・入手。
5. **ワールド自然統合**
   - ダンジョンチェスト、釣り、村人取引、モブ討伐ドロップへの出現設定。
6. **1.21+ / 26.1+ データパック自動出力**
   - `pack_format: 101` に対応し、サーバー起動時に自動配置。

---

## コマンド & 権限

- `/eeb menu` (`enhancedenchantbook.gui`): カタログGUIを開く
- `/eeb extract` (`enhancedenchantbook.extract`): メインハンド装備から本へ抽出
- `/eeb list` (`enhancedenchantbook.use`): エンチャント一覧表示
- `/eeb book <enchant> [level]` (`enhancedenchantbook.admin`): エンチャント本を取得
- `/eeb give <player> <enchant> [level]` (`enhancedenchantbook.admin`): プレイヤーに本を付与
- `/eeb enchant <enchant> [level]` (`enhancedenchantbook.admin`): 装備に直接付与
- `/eeb reload` (`enhancedenchantbook.admin`): 設定再読み込み

---

## ビルド方法

```powershell
.\mvnw.cmd clean package
```

生成物は `target/EnhancedEnchantBook-1.0.0.jar` に出力されます。
