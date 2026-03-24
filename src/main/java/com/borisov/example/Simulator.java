package com.borisov.example;

import com.borisov.example.model.Memory;
import com.borisov.example.model.Page;
import com.borisov.example.model.PageAlgo;
import com.borisov.example.model.Process;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

public class Simulator {

    private final Memory memory;
    private final List<Process> processes;
    private final Random random;
    private final PageAlgo algo;

    public Simulator(int pagesAmount, List<Process> processes, PageAlgo algo, long seed) {
        this.memory = new Memory(pagesAmount);
        this.processes = processes;
        this.algo = algo;
        this.random = new Random(seed);
    }

    public Stats runFCFS(long totalOps) {
        if (processes.isEmpty()) throw new IllegalArgumentException("No processes");

        // FCFS ready queue
        Deque<Process> ready = new ArrayDeque<>(processes);

        // blocked list: процесс -> время, когда снова станет готов
        List<Process> blocked = new ArrayList<>();

        Stats stats = new Stats();

        Map<Integer, int[]> hot = buildHotPages(processes);

        // параметры "задержек"
        final int ioBlockChancePercent = 12; // шанс "уйти в I/O" после обращения
        final int ioMinDelay = 3;            // минимальная задержка (в тиках)
        final int ioMaxDelay = 12;           // максимальная задержка

        for (Process p : processes) {
            if (p.remainingOps <= 0) p.remainingOps = 200;
            p.blockedUntil = -1;
            p.firstCpuTime = -1;
            p.lastCpuTime = -1;
        }

        while (stats.memoryAccesses < totalOps && (!ready.isEmpty() || !blocked.isEmpty())) {

            unblockProcesses(blocked, ready, stats);

            if (ready.isEmpty()) {
                long next = Long.MAX_VALUE;
                for (Process blockedProcess : blocked) next = Math.min(next, blockedProcess.blockedUntil);
                if (next == Long.MAX_VALUE) break;
                stats.time = Math.max(stats.time, next);
                continue;
            }


            Process process = ready.pollFirst();

            if (process.firstCpuTime < 0) process.firstCpuTime = stats.time;
            process.lastCpuTime = stats.time;

            ensureProcessInMemory(process, stats);

            while (process.remainingOps > 0 && stats.memoryAccesses < totalOps) {
                int pageIdx = pickPageWithLocality(process, hot);
                accessPage(process, pageIdx, stats);
                process.remainingOps--;

                if (process.remainingOps > 0 && random.nextInt(100) < ioBlockChancePercent) {
                    int delay = ioMinDelay + random.nextInt(ioMaxDelay - ioMinDelay + 1);
                    process.blockedUntil = stats.time + delay;
                    blocked.add(process);
                    process = null;
                    break;
                }
            }

            if (process != null) {
                process.lastCpuTime = stats.time;
            }
        }

        return stats;
    }

    private void unblockProcesses(List<Process> blocked, Deque<Process> ready, Stats stats) {
        if (!blocked.isEmpty()) {
            for (int i = blocked.size() - 1; i >= 0; i--) {
                Process blockedProcess = blocked.get(i);
                if (blockedProcess.blockedUntil <= stats.time) {
                    blockedProcess.blockedUntil = -1;
                    blocked.remove(i);
                    ready.addLast(blockedProcess);
                }
            }
        }
    }

    private Map<Integer, int[]> buildHotPages(List<Process> processes) {
        Map<Integer, int[]> hot = new HashMap<>();
        for (Process p : processes) {
            if (p.pagesRequired == 1) {
                hot.put(p.pid, new int[]{0, 0});
            } else {
                int a = random.nextInt(p.pagesRequired);
                int b = random.nextInt(p.pagesRequired);
                hot.put(p.pid, new int[]{a, b});
            }
        }
        return hot;
    }

    private int pickPageWithLocality(Process p, Map<Integer, int[]> hot) {
        if (p.pagesRequired == 1) return 0;

        var rnd = ThreadLocalRandom.current();

        int roll = rnd.nextInt(100);
        if (roll < 80) {
            int[] hp = hot.get(p.pid);
            return (rnd.nextBoolean() ? hp[0] : hp[1]);
        }
        return rnd.nextInt(p.pagesRequired);
    }

    private void ensureProcessInMemory(Process p, Stats st) {
        if (memory.isProcessLoaded(p.pid)) return;

        st.processFaults++;

        while (memory.free() < p.pagesRequired) {
            Process victim = pickVictimProcess(p);
            if (victim == null) {
                throw new RuntimeException("No victim found but memory still insufficient");
            }
            memory.unloadProcess(victim);
            st.evictions++;
        }

        memory.loadProcess(p, st.time);
        st.loads++;
    }

    private Process pickVictimProcess(Process current) {
        List<Process> loadedProcs = new ArrayList<>();
        for (Process p : processes) {
            if (p.pid != current.pid && memory.isProcessLoaded(p.pid)) loadedProcs.add(p);
        }
        if (loadedProcs.isEmpty()) return null;

        return switch (algo) {
            case RANDOM -> loadedProcs.get(random.nextInt(loadedProcs.size()));
            case FIFO -> pickFIFO(loadedProcs);
            case LRU -> pickLRU(loadedProcs);
            case LFU -> pickLFU(loadedProcs);
        };
    }

    private Process pickFIFO(List<Process> loadedProcs) {
        Process best = null;
        long bestKey = Long.MAX_VALUE;

        for (Process p : loadedProcs) {
            long key = minLoadTime(p);
            if (key < bestKey) {
                bestKey = key;
                best = p;
            }
        }
        return best;
    }

    private Process pickLRU(List<Process> loadedProcs) {
        Process best = null;
        long bestKey = Long.MAX_VALUE;

        for (Process p : loadedProcs) {
            long key = maxLastAccessTime(p);
            if (key < bestKey) {
                bestKey = key;
                best = p;
            }
        }
        return best;
    }

    private Process pickLFU(List<Process> loadedProcs) {
        Process best = null;
        long bestKey = Long.MAX_VALUE;

        for (Process p : loadedProcs) {
            long key = sumRefCount(p);
            if (key < bestKey) {
                bestKey = key;
                best = p;
            }
        }
        return best;
    }

    private long minLoadTime(Process p) {
        List<Page> pages = memory.loadedPagesOfProcess(p);
        long min = Long.MAX_VALUE;
        for (Page page : pages) min = Math.min(min, page.loadTime);
        return min;
    }

    private long maxLastAccessTime(Process p) {
        List<Page> pages = memory.loadedPagesOfProcess(p);
        long max = Long.MIN_VALUE;
        for (Page page : pages) max = Math.max(max, page.lastAccessTime);
        return max;
    }

    private long sumRefCount(Process p) {
        List<Page> pages = memory.loadedPagesOfProcess(p);
        long sum = 0;
        for (Page page : pages) sum += page.refCount;
        return sum;
    }

    private void accessPage(Process p, int pageIdx, Stats stats) {
        String id = "P" + p.pid + ":" + pageIdx;
        Page page = memory.loaded.get(id);
        if (page == null) {
            throw new RuntimeException("Access to not-loaded page: " + id);
        }

        page.refCount++;
        page.lastAccessTime = stats.time;

        stats.memoryAccesses++;
        stats.time++;
    }

    public static class Stats {
        public long time = 0;

        /**
         * сколько раз процесс пришлось загружать (т.е. его не было в памяти при запуске кванта)
         */
        public long processFaults = 0;

        /**
         * сколько загрузок процессов произведено
         */
        public long loads = 0;

        /**
         * сколько выгрузок процессов произведено
         */
        public long evictions = 0;

        /**
         * сколько обращений к страницам сделано всего
         */
        public long memoryAccesses = 0;
    }
}
