import java.io.IOException;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * Runs experiments for several N and thread counts, with JVM warm-up and repeated
 * measurements. Results are reported through a listener so the same runner serves
 * both the terminal (main) and the GUI (PiGuiApp).
 *
 * Usage (terminal): java PiExperimentRunner [repeats] [csvFile]
 */
public class PiExperimentRunner {

    /** Result of one configuration (averaged over the repeats). */
    public record Result(long n, String mode, int threads, int tasks,
                         double avgMs, double avgEstimate, double avgAbsError, double speedup) {}

    private final PiEstimator sequential = new SequentialPiEstimator();
    private final PiEstimator parallel = new ParallelPiEstimator();
    private final int repeats;

    public PiExperimentRunner(int repeats) { this.repeats = repeats; }

    private void warmUp() {
        SimulationConfig w = new SimulationConfig(2_000_000, 8, 2);
        for (int i = 0; i < 5; i++) {
            sequential.estimatePi(w);
            parallel.estimatePi(w);
        }
    }

    /** Returns null if cancelled. baselineMs <= 0 means "this IS the baseline" (speedup 1.0). */
    private Result measure(PiEstimator est, String mode, SimulationConfig cfg,
                           double baselineMs, BooleanSupplier cancelled) {
        double totalMs = 0, totalEst = 0, totalErr = 0;
        for (int r = 0; r < repeats; r++) {
            if (cancelled.getAsBoolean()) return null;
            long t0 = System.nanoTime();
            double pi = est.estimatePi(cfg);
            totalMs += (System.nanoTime() - t0) / 1e6;
            totalEst += pi;
            totalErr += Math.abs(pi - Math.PI);
        }
        double avgMs = totalMs / repeats;
        double speedup = baselineMs > 0 ? baselineMs / avgMs : 1.0;
        return new Result(cfg.getTotalPoints(), mode, cfg.getNumThreads(), cfg.getNumTasks(),
                avgMs, totalEst / repeats, totalErr / repeats, speedup);
    }

    /**
     * Runs all configurations. Each finished configuration is passed to the listener.
     * Stops early (returning what it has) when cancelled.getAsBoolean() becomes true.
     */
    public List<Result> run(long[] sizes, int[] threadCounts, int tasksPerThread,
                            Consumer<Result> listener, BooleanSupplier cancelled) {
        warmUp();
        List<Result> results = new ArrayList<>();
        for (long n : sizes) {
            Result seq = measure(sequential, "sequential", new SimulationConfig(n, 1, 1), 0, cancelled);
            if (seq == null) return results;
            results.add(seq);
            listener.accept(seq);
            for (int t : threadCounts) {
                Result par = measure(parallel, "parallel",
                        new SimulationConfig(n, t * tasksPerThread, t), seq.avgMs(), cancelled);
                if (par == null) return results;
                results.add(par);
                listener.accept(par);
            }
        }
        return results;
    }

    private static void print(Result r) {
        System.out.printf("%-12d %-11s %7d %6d %12.2f %12.6f %12.6f %8.2f%n",
                r.n(), r.mode(), r.threads(), r.tasks(), r.avgMs(), r.avgEstimate(), r.avgAbsError(), r.speedup());
    }

    public static void exportCsv(List<Result> results, String file) throws IOException {
        try (PrintWriter w = new PrintWriter(Files.newBufferedWriter(Paths.get(file)))) {
            w.println("N,mode,threads,tasks,avg_ms,avg_pi,avg_abs_error,speedup");
            for (Result r : results)
                w.printf(java.util.Locale.ROOT, "%d,%s,%d,%d,%.3f,%.8f,%.8f,%.3f%n",
                        r.n(), r.mode(), r.threads(), r.tasks(), r.avgMs(), r.avgEstimate(),
                        r.avgAbsError(), r.speedup());
        }
    }

    public static void main(String[] args) throws IOException {
        int repeats = args.length > 0 ? Integer.parseInt(args[0]) : 5;
        String csv = args.length > 1 ? args[1] : "results.csv";
        long[] sizes = {100_000L, 1_000_000L, 10_000_000L, 100_000_000L};
        int[] threads = {1, 2, 4, 8};
        System.out.println("Available processors: " + Runtime.getRuntime().availableProcessors()
                + ", repeats per config: " + repeats);
        System.out.printf("%-12s %-11s %7s %6s %12s %12s %12s %8s%n",
                "N", "mode", "threads", "tasks", "time(ms)", "pi_est", "abs_error", "speedup");
        List<Result> res = new PiExperimentRunner(repeats)
                .run(sizes, threads, 4, PiExperimentRunner::print, () -> false);
        exportCsv(res, csv);
        System.out.println("Results written to " + csv);
    }
}
