import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.CancellationException;

public class PiGuiApp extends JFrame {

    private final JTextField sizesField = new JTextField("100000, 1000000, 10000000, 100000000", 30);
    private final JTextField threadsField = new JTextField("1, 2, 4, 8", 12);
    private final JSpinner repeatsSpinner = new JSpinner(new SpinnerNumberModel(5, 1, 50, 1));
    private final JSpinner tasksSpinner = new JSpinner(new SpinnerNumberModel(4, 1, 64, 1));
    private final JButton runButton = new JButton("Run experiments");
    private final JButton cancelButton = new JButton("Cancel");
    private final JButton clearButton = new JButton("Clear");
    private final JButton exportButton = new JButton("Export CSV...");
    private final JProgressBar progress = new JProgressBar(0, 1);
    private final JLabel status = new JLabel("Ready.");

    private final DefaultTableModel tableModel = new DefaultTableModel(
            new String[]{"N", "Mode", "Threads", "Tasks", "Time (ms)", "pi estimate", "Abs. error", "Speedup"}, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };
    private final ChartPanel convergenceChart = new ChartPanel();
    private final ChartPanel errorChart = new ChartPanel();
    private final ChartPanel speedupChart = new ChartPanel();

    private final List<PiExperimentRunner.Result> results = new ArrayList<>();
    private SwingWorker<Void, PiExperimentRunner.Result> worker;
    private int totalConfigs;

    public PiGuiApp() {
        super("Monte Carlo estimation of pi - Executors & Futures");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setLayout(new BorderLayout(6, 6));
        add(buildControls(), BorderLayout.NORTH);

        JTable table = new JTable(tableModel);
        table.setFillsViewportHeight(true);
        table.setRowHeight(22);
        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Results table", new JScrollPane(table));
        tabs.addTab("Convergence of pi", convergenceChart);
        tabs.addTab("Error vs N", errorChart);
        tabs.addTab("Speedup", speedupChart);
        add(tabs, BorderLayout.CENTER);

        JPanel south = new JPanel(new BorderLayout(8, 0));
        south.setBorder(BorderFactory.createEmptyBorder(0, 8, 8, 8));
        south.add(status, BorderLayout.WEST);
        south.add(progress, BorderLayout.CENTER);
        add(south, BorderLayout.SOUTH);

        cancelButton.setEnabled(false);
        exportButton.setEnabled(false);
        runButton.addActionListener(e -> startRun());
        cancelButton.addActionListener(e -> { if (worker != null) worker.cancel(true); });
        clearButton.addActionListener(e -> clearResults());
        exportButton.addActionListener(e -> exportCsv());
        refreshCharts();

        setSize(1000, 700);
        setLocationRelativeTo(null);
    }

    private JPanel buildControls() {
        JPanel p = new JPanel(new GridBagLayout());
        p.setBorder(BorderFactory.createTitledBorder("Experiment settings"));
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(3, 6, 3, 6);
        c.anchor = GridBagConstraints.WEST;

        c.gridy = 0; c.gridx = 0; p.add(new JLabel("N values (comma separated):"), c);
        c.gridx = 1; c.fill = GridBagConstraints.HORIZONTAL; c.weightx = 1; p.add(sizesField, c);
        c.gridx = 2; c.fill = GridBagConstraints.NONE; c.weightx = 0; p.add(new JLabel("Thread pool sizes:"), c);
        c.gridx = 3; p.add(threadsField, c);

        c.gridy = 1; c.gridx = 0; p.add(new JLabel("Repeats per configuration:"), c);
        c.gridx = 1; p.add(repeatsSpinner, c);
        c.gridx = 2; p.add(new JLabel("Tasks per thread:"), c);
        c.gridx = 3; p.add(tasksSpinner, c);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        buttons.add(runButton); buttons.add(cancelButton); buttons.add(clearButton); buttons.add(exportButton);
        buttons.add(new JLabel("   Available processors: " + Runtime.getRuntime().availableProcessors()));
        c.gridy = 2; c.gridx = 0; c.gridwidth = 4; p.add(buttons, c);
        return p;
    }

    // ---------- running ----------

    private void startRun() {
        final long[] sizes;
        final int[] threads;
        try {
            sizes = parseLongs(sizesField.getText());
            threads = parseInts(threadsField.getText());
        } catch (IllegalArgumentException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Invalid input", JOptionPane.ERROR_MESSAGE);
            return;
        }
        final int repeats = (Integer) repeatsSpinner.getValue();
        final int tasksPerThread = (Integer) tasksSpinner.getValue();

        clearResults();
        totalConfigs = sizes.length * (1 + threads.length);
        progress.setMaximum(totalConfigs);
        progress.setValue(0);
        setRunning(true);
        status.setText("Warming up the JVM...");

        worker = new SwingWorker<>() {
            @Override protected Void doInBackground() {
                new PiExperimentRunner(repeats).run(sizes, threads, tasksPerThread,
                        this::publish, this::isCancelled);
                return null;
            }

            @Override protected void process(List<PiExperimentRunner.Result> chunk) {
                for (PiExperimentRunner.Result r : chunk) addResult(r);
                refreshCharts();
                status.setText("Finished " + results.size() + " / " + totalConfigs + " configurations");
                progress.setValue(results.size());
            }

            @Override protected void done() {
                try {
                    get();
                    status.setText("Done. " + results.size() + " configurations measured.");
                } catch (CancellationException ex) {
                    status.setText("Cancelled. " + results.size() + " configurations kept.");
                } catch (Exception ex) {
                    status.setText("Error: " + ex.getMessage());
                    JOptionPane.showMessageDialog(PiGuiApp.this, String.valueOf(ex.getCause()),
                            "Experiment failed", JOptionPane.ERROR_MESSAGE);
                }
                setRunning(false);
            }
        };
        worker.execute();
    }

    private void setRunning(boolean running) {
        runButton.setEnabled(!running);
        cancelButton.setEnabled(running);
        clearButton.setEnabled(!running);
        exportButton.setEnabled(!running && !results.isEmpty());
    }

    private void addResult(PiExperimentRunner.Result r) {
        results.add(r);
        tableModel.addRow(new Object[]{
                String.format("%,d", r.n()), r.mode(), r.threads(), r.tasks(),
                String.format("%.2f", r.avgMs()), String.format("%.6f", r.avgEstimate()),
                String.format("%.6f", r.avgAbsError()), String.format("%.2f", r.speedup())});
    }

    private void clearResults() {
        results.clear();
        tableModel.setRowCount(0);
        progress.setValue(0);
        exportButton.setEnabled(false);
        refreshCharts();
    }

    private void exportCsv() {
        JFileChooser fc = new JFileChooser();
        fc.setSelectedFile(new File("results.csv"));
        if (fc.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        try {
            PiExperimentRunner.exportCsv(results, fc.getSelectedFile().getPath());
            status.setText("Saved " + fc.getSelectedFile().getName());
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Could not save", JOptionPane.ERROR_MESSAGE);
        }
    }

    // ---------- charts ----------

    private void refreshCharts() {
        convergenceChart.setChart("Convergence of the pi estimate", "N (number of points)",
                "estimated pi", true, false, buildSeries(Kind.PI));
        errorChart.setChart("Absolute error vs N", "N (number of points)",
                "|estimate - pi|", true, true, buildSeries(Kind.ERROR));
        speedupChart.setChart("Speedup vs number of threads", "threads",
                "speedup (sequential / parallel time)", false, false, buildSeries(Kind.SPEEDUP));
    }

    private enum Kind { PI, ERROR, SPEEDUP }

    private List<ChartPanel.Series> buildSeries(Kind kind) {
        List<ChartPanel.Series> out = new ArrayList<>();
        if (results.isEmpty()) return out;
        Color[] pal = ChartPanel.PALETTE;
        int ci = 0;

        if (kind == Kind.SPEEDUP) {
            // one line per N: x = threads, y = speedup
            Map<Long, List<PiExperimentRunner.Result>> byN = new TreeMap<>();
            int tmax = 1;
            for (PiExperimentRunner.Result r : results)
                if (r.mode().equals("parallel")) {
                    byN.computeIfAbsent(r.n(), k -> new ArrayList<>()).add(r);
                    tmax = Math.max(tmax, r.threads());
                }
            for (Map.Entry<Long, List<PiExperimentRunner.Result>> e : byN.entrySet()) {
                List<PiExperimentRunner.Result> l = e.getValue();
                l.sort((a, b) -> Integer.compare(a.threads(), b.threads()));
                double[] x = new double[l.size()], y = new double[l.size()];
                for (int i = 0; i < l.size(); i++) { x[i] = l.get(i).threads(); y[i] = l.get(i).speedup(); }
                out.add(new ChartPanel.Series(String.format("N = %,d", e.getKey()), x, y, pal[ci++ % pal.length], false));
            }
            out.add(new ChartPanel.Series("ideal", new double[]{1, Math.max(tmax, 2)},
                    new double[]{1, Math.max(tmax, 2)}, Color.BLACK, true));
            return out;
        }

        // x = N: one line for sequential and one per thread count
        TreeMap<String, List<PiExperimentRunner.Result>> groups = new TreeMap<>();
        for (PiExperimentRunner.Result r : results) {
            String key = r.mode().equals("sequential") ? "0 sequential" : String.format("1 parallel, %02d thread(s)", r.threads());
            groups.computeIfAbsent(key, k -> new ArrayList<>()).add(r);
        }
        double nmin = Double.MAX_VALUE, nmax = 0;
        for (Map.Entry<String, List<PiExperimentRunner.Result>> e : groups.entrySet()) {
            List<PiExperimentRunner.Result> l = e.getValue();
            l.sort((a, b) -> Long.compare(a.n(), b.n()));
            double[] x = new double[l.size()], y = new double[l.size()];
            for (int i = 0; i < l.size(); i++) {
                x[i] = l.get(i).n();
                y[i] = kind == Kind.PI ? l.get(i).avgEstimate() : l.get(i).avgAbsError();
                nmin = Math.min(nmin, x[i]); nmax = Math.max(nmax, x[i]);
            }
            String label = e.getKey().substring(2).replaceAll("0(\\d) thread", "$1 thread");
            out.add(new ChartPanel.Series(label, x, y, pal[ci++ % pal.length], false));
        }
        if (kind == Kind.PI) {
            out.add(new ChartPanel.Series("Math.PI", new double[]{nmin, nmax},
                    new double[]{Math.PI, Math.PI}, Color.BLACK, true));
        } else {
            out.add(new ChartPanel.Series("theory 1.64/sqrt(N)", new double[]{nmin, nmax},
                    new double[]{1.64 / Math.sqrt(nmin), 1.64 / Math.sqrt(nmax)}, Color.BLACK, true));
        }
        return out;
    }

    // ---------- input parsing ----------

    private static long[] parseLongs(String text) {
        String[] parts = text.split("[,;\\s]+");
        List<Long> out = new ArrayList<>();
        for (String p : parts) {
            if (p.isBlank()) continue;
            try {
                long v = Long.parseLong(p.replace("_", ""));
                if (v <= 0) throw new NumberFormatException();
                out.add(v);
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("N values must be positive whole numbers. Bad value: " + p);
            }
        }
        if (out.isEmpty()) throw new IllegalArgumentException("Enter at least one N value.");
        return out.stream().mapToLong(Long::longValue).toArray();
    }

    private static int[] parseInts(String text) {
        long[] v = parseLongs(text);
        int[] out = new int[v.length];
        for (int i = 0; i < v.length; i++) {
            if (v[i] > 256) throw new IllegalArgumentException("Thread pool size too large: " + v[i]);
            out[i] = (int) v[i];
        }
        return out;
    }

    public static void main(String[] args) {
        try { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()); } catch (Exception ignored) { }
        SwingUtilities.invokeLater(() -> new PiGuiApp().setVisible(true));
    }
}
