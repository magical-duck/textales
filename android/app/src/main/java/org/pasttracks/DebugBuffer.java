package org.pasttracks;

import java.util.ArrayDeque;

/** Bounded, thread-safe diagnostic history; no marker text or coordinates. */
public final class DebugBuffer {
    private final int capacity;
    private final ArrayDeque<String> entries=new ArrayDeque<>();
    public DebugBuffer(int capacity) {
        if(capacity<1) throw new IllegalArgumentException("capacity must be positive");
        this.capacity=capacity;
    }
    public synchronized void add(String entry) {
        while(entries.size()>=capacity) entries.removeFirst();
        entries.addLast(entry);
    }
    public synchronized String snapshot() { return String.join("\n",entries); }
}
