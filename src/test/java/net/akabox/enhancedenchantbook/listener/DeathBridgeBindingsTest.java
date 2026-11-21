package net.akabox.enhancedenchantbook.listener;

import org.junit.jupiter.api.Test;
import io.papermc.paper.util.TransformingRandomAccessList;
import java.util.ArrayList;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class DeathBridgeBindingsTest {
    @Test void usesTheExactEventBackingListIncludingLaterReplacements() throws Exception {
        var backing=new ArrayList<>(List.of(new StringBuilder("original")));
        var view=new TransformingRandomAccessList<>(backing,StringBuilder::toString,StringBuilder::new);
        view.set(0,"edited");view.add("added");
        assertSame(backing,DeathDropCollector.nativeDrops(view));
        assertEquals(List.of("edited","added"),backing.stream().map(Object::toString).toList());
        var original=backing.getFirst();
        DeathDropCollector.nativeDrops(view);
        assertSame(original,backing.getFirst());
    }
    @Test void rejectsSyntheticEventListsInsteadOfMutatingThem() {
        var list=new ArrayList<>(List.of("unrelated"));
        assertThrows(NoSuchFieldException.class,()->DeathDropCollector.nativeDrops(list));
        assertEquals(List.of("unrelated"),list);
    }
}
