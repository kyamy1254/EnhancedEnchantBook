package net.akabox.enhancedenchantbook.listener;

import java.util.function.*;

/** A synchronous damage attempt cannot leave shared hurt state changed, even if cancelled. */
public final class HurtWindow {
    private HurtWindow() {}
    public static void run(IntSupplier ticks,DoubleSupplier last,IntConsumer setTicks,DoubleConsumer setLast,BooleanSupplier valid,Runnable action) {
        int previous=ticks.getAsInt();double damage=last.getAsDouble();
        try { setTicks.accept(0);setLast.accept(0);action.run(); }
        finally { if(valid.getAsBoolean()) { setTicks.accept(previous);setLast.accept(damage); } }
    }
}
