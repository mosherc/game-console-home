package com.oso.gameconsolehome.core;

import java.util.List;
import java.util.function.BiPredicate;

/** Where a list's selection goes when the list is built again. */
public final class Selection {
    private Selection() {}

    /** Where was is in the new list, or the old index held to the list's end (0 when it's empty). */
    public static <T> int keep(List<T> now, T was, int index, BiPredicate<T, T> same) {
        if (was != null) for (int i = 0; i < now.size(); i++) if (same.test(now.get(i), was)) return i;
        return Math.max(0, Math.min(index, now.size() - 1));
    }

    /** The item at an index, or null when there isn't one. */
    public static <T> T at(List<T> list, int index) {
        return index >= 0 && index < list.size() ? list.get(index) : null;
    }
}
