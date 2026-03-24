package com.borisov.example.model;

public class Page {
    public final int pid;
    public final int index;

    public int refCount = 0;
    public long loadTime = -1;
    public long lastAccessTime = -1;

    public Page(int pid, int index) {
        this.pid = pid;
        this.index = index;
    }

    public String id() {
        return "P" + pid + ":" + index;
    }

    @Override
    public String toString() {
        return id() + "(ref=" + refCount + ",load=" + loadTime + ",last=" + lastAccessTime + ")";
    }
}
