package com.borisov.example.model;

import java.util.*;

public class Memory {
    private final int capacityPages;
    private final Set<Integer> loadedProcesses = new HashSet<>();

    public final Map<String, Page> loaded = new LinkedHashMap<>();

    public Memory(int capacityPages) {
        this.capacityPages = capacityPages;
    }

    public int used() {
        return loaded.size();
    }

    public int free() {
        return capacityPages - used();
    }

    public boolean isProcessLoaded(int pid) {
        return loadedProcesses.contains(pid);
    }

    public void loadProcess(Process p, long time) {
        for (Page page : p.pages) {
            page.loadTime = time;
            page.lastAccessTime = time;
            page.refCount = 0;
            loaded.put(page.id(), page);
        }
        loadedProcesses.add(p.pid);
    }

    public void unloadProcess(Process p) {
        for (Page page : p.pages) {
            loaded.remove(page.id());
        }
        loadedProcesses.remove(p.pid);
    }

    public List<Page> loadedPagesOfProcess(Process p) {
        List<Page> pages = new ArrayList<>();
        for (Page item : p.pages) {
            Page inMem = loaded.get(item.id());
            if (inMem != null) pages.add(inMem);
        }
        return pages;
    }
}
