Requires Java 17+ (JDK).

Compile everything:   javac *.java

GUI version (recommended):
    java PiGuiApp
  - Enter N values, thread pool sizes, repeats, tasks per thread, then press "Run experiments".
  - Tabs: results table, convergence of pi, error vs N, speedup.
  - "Export CSV..." saves results.csv (also usable by plot_results.py).

Terminal version (still works):
    java PiExperimentRunner 5 results.csv

Tests:
    java PiEstimatorTest

Charts from a CSV with Python (optional):
    python plot_results.py results.csv
