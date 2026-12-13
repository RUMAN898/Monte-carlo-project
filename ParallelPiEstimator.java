import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadLocalRandom;



public class ParallelPiEstimator implements PiEstimator {

    @Override
    public double estimatePi(SimulationConfig config) {
        final long total = config.getTotalPoints();
        final int tasks = config.getNumTasks();

        ExecutorService pool = Executors.newFixedThreadPool(config.getNumThreads());
        try {
            List<Future<Long>> futures = new ArrayList<>(tasks);
            long base = total / tasks;
            long remainder = total % tasks;         
            for (int i = 0; i < tasks; i++) {
                long share = base + (i < remainder ? 1 : 0);
                futures.add(pool.submit(new HitCounter(share)));
            }

            long hits = 0;
            for (Future<Long> f : futures) {
                hits += f.get();                     
            }
            return 4.0 * hits / total;

        } catch (InterruptedException e) {
            pool.shutdownNow();                       
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Simulation interrupted", e);
        } catch (ExecutionException e) {
            // a task threw: the original exception is e.getCause()
            throw new IllegalStateException("A simulation task failed", e.getCause());
        } finally {
            pool.shutdown();                          
        }
    }


    private static final class HitCounter implements Callable<Long> {
        private final long points;

        HitCounter(long points) { this.points = points; }

        @Override
        public Long call() {
            ThreadLocalRandom rnd = ThreadLocalRandom.current(); 
            long hits = 0;
            for (long i = 0; i < points; i++) {
                double x = rnd.nextDouble();
                double y = rnd.nextDouble();
                if (x * x + y * y <= 1.0) hits++;
            }
            return hits;
        }
    }
}
