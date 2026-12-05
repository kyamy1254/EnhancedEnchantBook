package net.akabox.enhancedenchantbook.listener;

import java.util.List;
import java.util.function.Predicate;

/** Continue bounded visibility checks on the next update instead of starving later candidates. */
final class TargetSearch<T> {
    private int offset;
    T next(List<T> candidates,int budget,Predicate<T> visible) {
        if(candidates.isEmpty()) { offset=0;return null; }
        int start=offset%candidates.size(),count=Math.min(Math.max(1,budget),candidates.size());
        for(int i=0;i<count;i++) {
            T candidate=candidates.get((start+i)%candidates.size());
            if(visible.test(candidate)) { offset=0;return candidate; }
        }
        offset=(start+count)%candidates.size();return null;
    }
}
