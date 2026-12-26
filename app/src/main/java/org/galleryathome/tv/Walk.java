package org.galleryathome.tv;

import java.util.*;

/** Each walk owns its order. Peeking ahead never moves the current painting. */
final class Walk {
    private final List<String> base;
    private final Random rng;
    private List<String> now;
    private final Deque<List<String>> earlier = new ArrayDeque<>(), later = new ArrayDeque<>();
    int mode, index;
    Walk(List<String> ids, int order, String start) { this(ids, order, start, new Random()); }
    Walk(List<String> ids, int order, String start, Random r) {
        if (ids.isEmpty()) throw new IllegalArgumentException("Empty walk");
        base = new ArrayList<>(ids);
        rng = r;
        arrange(order, start);
    }
    String id() { return now.get(index); }
    int size() { return now.size(); }
    void arrange(int order, String keep) {
        earlier.clear();
        later.clear();
        mode = order;
        now = new ArrayList<>(base);
        if (mode == 1) Collections.reverse(now);
        if (mode == 2) Collections.shuffle(now, rng);
        index = Math.max(0, now.indexOf(keep));
        if (mode == 2) {
            Collections.swap(now, 0, index);
            index = 0;
        }
    }
    private List<String> adjacent(boolean forward) {
        if (mode != 2 || size() == 1) return now;
        Deque<List<String>> store = forward ? later : earlier;
        if (store.isEmpty()) {
            List<String> roll = new ArrayList<>(base);
            Collections.shuffle(roll, rng);
            int edge = forward ? 0 : size() - 1;
            if (roll.get(edge).equals(now.get(size() - 1 - edge))) {
                Collections.swap(roll, edge, (edge + 1 + rng.nextInt(size() - 1)) % size());
            }
            store.push(roll);
        }
        return store.peek();
    }
    void move(int by) {
        int n = index + by;
        if (n >= size() || n < 0) {
            boolean next = n >= size();
            if (mode == 2 && size() > 1) {
                List<String> other = adjacent(next);
                Deque<List<String>> from = next ? later : earlier, to = next ? earlier : later;
                from.pop();
                to.push(now);
                if (to.size() > 4) to.removeLast();
                now = other;
            }
            n = next ? 0 : size() - 1;
        }
        index = n;
    }
    List<String> upcoming() {
        List<String> a = new ArrayList<>();
        for (int i = 1; i <= 2 && i < size(); i++) {
            int pos = index + i;
            String val = pos < size() ? now.get(pos) : adjacent(true).get(pos - size());
            if (!id().equals(val) && !a.contains(val)) a.add(val);
        }
        return a;
    }
    void removeCurrent() {
        String id = id();
        base.remove(id);
        now.remove(index);
        if (index >= now.size()) index = 0;
        earlier.clear();
        later.clear();
    }
}
