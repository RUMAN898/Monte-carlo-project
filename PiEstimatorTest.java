/** Minimal self-checking tests (no JUnit needed): java PiEstimatorTest */
public class PiEstimatorTest {
    static int failures = 0;

    static void check(String name, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + name);
        if (!ok) failures++;
    }

    public static void main(String[] a) {
        SimulationConfig cfg = new SimulationConfig(10_000_000L, 16, 4);
        double seq = new SequentialPiEstimator().estimatePi(cfg);
        double par = new ParallelPiEstimator().estimatePi(cfg);

        check("sequential close to PI", Math.abs(seq - Math.PI) < 0.0025);
        check("parallel close to PI", Math.abs(par - Math.PI) < 0.0025);
        check("seq and parallel agree", Math.abs(seq - par) < 0.0035);

        // uneven split: N not divisible by tasks must still count exactly N points
        double odd = new ParallelPiEstimator().estimatePi(new SimulationConfig(1_000_003L, 7, 3));
        check("uneven split works", Math.abs(odd - Math.PI) < 0.02);

        // large N must not overflow (counter is long)
        double big = new ParallelPiEstimator().estimatePi(new SimulationConfig(3_000_000_000L, 8, 1));
        check("N > Integer.MAX_VALUE no overflow", Math.abs(big - Math.PI) < 0.001);

        boolean threw = false;
        try { new SimulationConfig(0, 1, 1); } catch (IllegalArgumentException e) { threw = true; }
        check("invalid config rejected", threw);

        System.exit(failures == 0 ? 0 : 1);
    }
}
