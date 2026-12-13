/** Strategy interface: any way of estimating pi from a configuration. */
public interface PiEstimator {
    double estimatePi(SimulationConfig config);
}
