package net.akabox.enhancedenchantbook.listener;

import org.junit.jupiter.api.Test;
import java.util.*;
import java.util.stream.IntStream;
import static org.junit.jupiter.api.Assertions.*;

class TargetSearchTest {
    @Test void thirtyTwoOccludedTargetsCannotStarveTheThirtyThirdVisibleTarget() {
        var search=new TargetSearch<Integer>();var list=IntStream.rangeClosed(1,33).boxed().toList();int[] checks={0};
        assertNull(search.next(list,32,n->{checks[0]++;return n==33;}));assertEquals(32,checks[0]);
        assertEquals(33,search.next(list,32,n->n==33));
        assertEquals(1,search.next(list,32,n->true));
    }
    @Test void emptyAndChangingCandidateListsKeepChecksBoundedAndSafe() {
        var search=new TargetSearch<Integer>();int[] checks={0};
        assertNull(search.next(IntStream.range(0,100).boxed().toList(),32,n->{checks[0]++;return false;}));
        assertEquals(32,checks[0]);assertEquals(7,search.next(List.of(7),32,n->true));
        assertNull(search.next(List.of(),32,n->true));assertEquals(2,search.next(List.of(1,2),32,n->n==2));
    }
}
