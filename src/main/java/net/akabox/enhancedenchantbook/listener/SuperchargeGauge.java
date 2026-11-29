package net.akabox.enhancedenchantbook.listener;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;

/** スーパーチャージのフルチャージ完了表示用コンポーネントを生成する純粋ロジック。 */
public final class SuperchargeGauge {
    private SuperchargeGauge() {}

    /**
     * フルチャージ完了時のみ「チャージ完了！」のアクションバー用 Component を返す。
     * 未到達または無効なレベルの場合は {@code null} を返す。
     */
    public static Component completionNotice(int maxLevel, int activeLevel) {
        if (maxLevel <= 0 || activeLevel < maxLevel) return null;
        NamedTextColor color = activeLevel >= 3 ? NamedTextColor.GOLD : NamedTextColor.GREEN;
        return Component.text("チャージ完了！", color, TextDecoration.BOLD);
    }
}
