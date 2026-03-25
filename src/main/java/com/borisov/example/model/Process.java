package com.borisov.example.model;

import java.util.ArrayList;
import java.util.List;

public class Process {
    public final int pid;
    public final int pagesRequired;
    public final List<Page> pages = new ArrayList<>();

    /**
     * remainingOps - параметр, который обозначает, сколько операций осталось процессу до завершения
     */
    public int remainingOps;
    public long blockedUntil;
    public long firstCpuTime = -1;
    public long lastCpuTime = -1;

    public Process(int pid, int pagesRequired) {
        this.pid = pid;
        this.pagesRequired = pagesRequired;
        for (int i = 0; i < pagesRequired; i++) {
            pages.add(new Page(pid, i));
        }
    }
}
