package com.borisov.example;

import com.borisov.example.model.PageAlgo;
import com.borisov.example.model.Process;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static com.borisov.example.validation.ProcessValidator.validateNumberOfProcesses;

public class Main {

    public static void main(String[] args) {
        int mPages = 8;            // m=8
        int kProcs = 8;            // k=8
        long totalOps = 1_000_000; // всего обращений к памяти
        long seed = 42;            // seed для воспроизводимости

        validateNumberOfProcesses(kProcs);
        List<Process> base = generateProcesses(kProcs, seed);

        System.out.println("m=" + mPages + " pages, k=" + kProcs + " processes");
        System.out.println("totalOps=" + totalOps + ", seed=" + seed);
        System.out.println("Generated processes (pid: pages):");
        for (Process p : base) {
            System.out.println("  pid=" + p.pid + " pages=" + p.pagesRequired);
        }
        System.out.println();
        System.out.printf("%-8s %12s %10s %12s %12s%n",
                "Algo", "Faults", "Loads", "Evictions", "MemAccess");

        for (PageAlgo algo : PageAlgo.values()) {
            List<Process> runProcs = cloneProcesses(base);

            Simulator sim = new Simulator(mPages, runProcs, algo, seed);
            Simulator.Stats st = sim.runFCFS(totalOps);

            System.out.printf("%-8s %12d %10d %12d %12d%n",
                    algo.name(),
                    st.processFaults,
                    st.loads,
                    st.evictions,
                    st.memoryAccesses);
        }
    }

    private static List<Process> generateProcesses(int k, long seed) {
        Random random = new Random(seed * 1009 + 7);
        List<Process> ps = new ArrayList<>();
        for (int i = 1; i <= k; i++) {
            int pages = 1 + random.nextInt(4);
            ps.add(new Process(i, pages));
        }
        return ps;
    }

    private static List<Process> cloneProcesses(List<Process> base) {
        List<Process> copy = new ArrayList<>(base.size());
        for (Process p : base) {
            copy.add(new Process(p.pid, p.pagesRequired));
        }
        return copy;
    }
}