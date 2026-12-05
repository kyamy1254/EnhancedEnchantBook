package net.akabox.enhancedenchantbook.listener;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import java.util.Locale;

/** Shared by configuration validation and the private three-light subtitle. */
public final class AimingGauge {
    private AimingGauge() {}
    public static TextColor color(String value) {
        if(value==null) return null;
        return value.startsWith("#") ? value.matches("#[0-9a-fA-F]{6}") ? TextColor.fromHexString(value):null
                : NamedTextColor.NAMES.value(value.toLowerCase(Locale.ROOT));
    }
    public static Component lights(int stage,String symbol,TextColor inactive,TextColor active,TextColor complete) {
        Component result=Component.empty();
        for(int i=0;i<3;i++) {
            if(i>0) result=result.append(Component.text(" "));
            result=result.append(Component.text(symbol,stage>=3 ? complete:i<stage ? active:inactive));
        }
        return result;
    }
}
