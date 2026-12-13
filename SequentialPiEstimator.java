import java.util.concurrent.ThreadLocalRandom;


public class SequentialPiEstimator implements PiEstimator {

    @Override
    public double estimatePi(SimulationConfig config) {
        long n = config.getTotalPoints();
        long hits = countHits(n);
        return 4.0 * hits / n;           
    }


    static long countHits(long points) {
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
