package net.akabox.enhancedenchantbook.listener;
import org.junit.jupiter.api.Test;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;
class BurstBudgetTest {
    @Test void threeMultishotLanesConsumeOnlyOnePaymentForEachAdditionalVolley() {
        var budget=new BurstBudget.Volley();var payments=new AtomicInteger();
        for(int volley=1;volley<=3;volley++) for(int lane=0;lane<3;lane++) assertTrue(budget.authorize(volley,()->{payments.incrementAndGet();return true;}));
        assertEquals(3,payments.get());
    }
    @Test void noAmmoStopsAllRemainingLanesAndVolleys() {
        var budget=new BurstBudget.Volley();var attempts=new AtomicInteger();
        assertFalse(budget.authorize(1,()->{attempts.incrementAndGet();return false;}));
        assertFalse(budget.authorize(1,()->{throw new AssertionError("duplicate debit");}));
        assertFalse(budget.authorize(2,()->{attempts.incrementAndGet();return true;}));
        assertEquals(1,attempts.get());
    }
    @Test void separateShotsCannotShareAPaidExtra() {
        var first=new BurstBudget.Volley();var next=new BurstBudget.Volley();
        assertTrue(first.authorize(1,()->true));assertFalse(next.authorize(1,()->false));
    }
}
