package net.akabox.enhancedenchantbook.listener;

import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AimingGaugeTest {
    @Test void firstTwoStagesLightUpFromLeftInRedAndCompletionTurnsAllGreen() {
        for(int stage=0;stage<=3;stage++) {
            var parts=AimingGauge.lights(stage,"_",NamedTextColor.DARK_GRAY,NamedTextColor.RED,NamedTextColor.GREEN).children();
            assertEquals(5,parts.size());
            for(int i=0;i<3;i++) {
                assertEquals("_",((TextComponent)parts.get(i*2)).content());
                assertEquals(stage==3 ? NamedTextColor.GREEN:i<stage ? NamedTextColor.RED:NamedTextColor.DARK_GRAY,parts.get(i*2).color());
            }
            assertEquals(" ",((TextComponent)parts.get(1)).content());
        }
    }
    @Test void customSymbolsRemainLiteralAndCustomColorsAreUsed() {
        var parts=AimingGauge.lights(2,"◆",AimingGauge.color("#123456"),AimingGauge.color("GOLD"),AimingGauge.color("aqua")).children();
        assertEquals("◆",((TextComponent)parts.getFirst()).content());
        assertEquals(NamedTextColor.GOLD,parts.getFirst().color());
        assertEquals(0x123456,parts.getLast().color().value());
    }
    @Test void invalidColorsDoNotSilentlyFallBackToWhite() {
        for(String text:new String[]{"bad","#fff","#1234567","#zzzzzz","<red>"}) assertNull(AimingGauge.color(text));
        assertEquals(NamedTextColor.RED,AimingGauge.color("RED"));
        assertEquals(0xff0000,AimingGauge.color("#ff0000").value());
    }
}
