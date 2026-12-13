import javax.swing.JPanel;
import java.awt.*;
import java.awt.geom.Path2D;
import java.util.ArrayList;
import java.util.List;

/** Small self-contained line chart (Java2D) with optional log axes, markers and legend. */
public class ChartPanel extends JPanel {

    public static final class Series {
        final String name;
        final double[] x, y;
        final Color color;
        final boolean dashed;

        public Series(String name, double[] x, double[] y, Color color, boolean dashed) {
            this.name = name; this.x = x; this.y = y; this.color = color; this.dashed = dashed;
        }
    }

    public static final Color[] PALETTE = {
            new Color(0x1f77b4), new Color(0xd62728), new Color(0x2ca02c), new Color(0xff7f0e),
            new Color(0x9467bd), new Color(0x8c564b), new Color(0xe377c2), new Color(0x17becf)
    };

    private String title = "", xLabel = "", yLabel = "";
    private boolean logX, logY;
    private List<Series> series = new ArrayList<>();

    public ChartPanel() {
        setBackground(Color.WHITE);
        setPreferredSize(new Dimension(760, 460));
    }

    public void setChart(String title, String xLabel, String yLabel,
                         boolean logX, boolean logY, List<Series> series) {
        this.title = title; this.xLabel = xLabel; this.yLabel = yLabel;
        this.logX = logX; this.logY = logY; this.series = series;
        repaint();
    }

    private boolean valid(double v, boolean log) {
        return !Double.isNaN(v) && !Double.isInfinite(v) && (!log || v > 0);
    }

    @Override
    protected void paintComponent(Graphics g0) {
        super.paintComponent(g0);
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        int w = getWidth(), h = getHeight();
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, w, h);

        g.setColor(Color.BLACK);
        g.setFont(getFont().deriveFont(Font.BOLD, 15f));
        FontMetrics fm = g.getFontMetrics();
        g.drawString(title, (w - fm.stringWidth(title)) / 2, 24);

        // ---- data bounds ----
        double xmin = Double.MAX_VALUE, xmax = -Double.MAX_VALUE;
        double ymin = Double.MAX_VALUE, ymax = -Double.MAX_VALUE;
        for (Series s : series)
            for (int i = 0; i < s.x.length; i++)
                if (valid(s.x[i], logX) && valid(s.y[i], logY)) {
                    xmin = Math.min(xmin, s.x[i]); xmax = Math.max(xmax, s.x[i]);
                    ymin = Math.min(ymin, s.y[i]); ymax = Math.max(ymax, s.y[i]);
                }
        g.setFont(getFont().deriveFont(12f));
        fm = g.getFontMetrics();
        if (xmin > xmax) {
            String msg = "Run an experiment to see the chart";
            g.setColor(Color.GRAY);
            g.drawString(msg, (w - fm.stringWidth(msg)) / 2, h / 2);
            g.dispose();
            return;
        }
        double[] xr = range(xmin, xmax, logX, false);
        double[] yr = range(ymin, ymax, logY, true);
        xmin = xr[0]; xmax = xr[1]; ymin = yr[0]; ymax = yr[1];

        int left = 80, right = w - 190, top = 40, bottom = h - 55;
        if (right <= left + 50 || bottom <= top + 50) { g.dispose(); return; }

        // ---- grid, ticks ----
        List<Double> xt = ticks(xmin, xmax, logX), yt = ticks(ymin, ymax, logY);
        for (double t : xt) {
            int px = (int) mapX(t, xmin, xmax, left, right);
            g.setColor(new Color(0xe0e0e0));
            g.drawLine(px, top, px, bottom);
            g.setColor(Color.BLACK);
            String s = fmt(t, xmin, xmax, logX, xt);
            g.drawString(s, px - fm.stringWidth(s) / 2, bottom + 18);
        }
        for (double t : yt) {
            int py = (int) mapY(t, ymin, ymax, top, bottom);
            g.setColor(new Color(0xe0e0e0));
            g.drawLine(left, py, right, py);
            g.setColor(Color.BLACK);
            String s = fmt(t, ymin, ymax, logY, yt);
            g.drawString(s, left - 8 - fm.stringWidth(s), py + 4);
        }
        g.setColor(Color.BLACK);
        g.drawRect(left, top, right - left, bottom - top);
        g.drawString(xLabel, (left + right) / 2 - fm.stringWidth(xLabel) / 2, bottom + 40);
        Graphics2D gr = (Graphics2D) g.create();
        gr.rotate(-Math.PI / 2);
        gr.drawString(yLabel, -((top + bottom) / 2 + fm.stringWidth(yLabel) / 2), 18);
        gr.dispose();

        // ---- series ----
        Shape oldClip = g.getClip();
        g.setClip(left, top, right - left + 1, bottom - top + 1);
        for (Series s : series) {
            g.setColor(s.color);
            g.setStroke(s.dashed
                    ? new BasicStroke(1.6f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND, 10f, new float[]{6f, 5f}, 0f)
                    : new BasicStroke(2f));
            Path2D path = new Path2D.Double();
            boolean started = false;
            for (int i = 0; i < s.x.length; i++) {
                if (!valid(s.x[i], logX) || !valid(s.y[i], logY)) continue;
                double px = mapX(s.x[i], xmin, xmax, left, right);
                double py = mapY(s.y[i], ymin, ymax, top, bottom);
                if (!started) { path.moveTo(px, py); started = true; } else path.lineTo(px, py);
            }
            g.draw(path);
            if (!s.dashed) {
                g.setStroke(new BasicStroke(1f));
                for (int i = 0; i < s.x.length; i++) {
                    if (!valid(s.x[i], logX) || !valid(s.y[i], logY)) continue;
                    int px = (int) mapX(s.x[i], xmin, xmax, left, right);
                    int py = (int) mapY(s.y[i], ymin, ymax, top, bottom);
                    g.fillOval(px - 4, py - 4, 8, 8);
                }
            }
        }
        g.setClip(oldClip);

        // ---- legend ----
        int ly = top + 8, lx = right + 14;
        for (Series s : series) {
            g.setColor(s.color);
            g.setStroke(s.dashed
                    ? new BasicStroke(1.6f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND, 10f, new float[]{5f, 4f}, 0f)
                    : new BasicStroke(2f));
            g.drawLine(lx, ly + 6, lx + 24, ly + 6);
            g.setColor(Color.BLACK);
            g.drawString(s.name, lx + 30, ly + 10);
            ly += 20;
        }
        g.dispose();
    }

    // ---------- helpers ----------

    private double mapX(double v, double min, double max, int l, int r) {
        return l + frac(v, min, max, logX) * (r - l);
    }

    private double mapY(double v, double min, double max, int t, int b) {
        return b - frac(v, min, max, logY) * (b - t);
    }

    private static double frac(double v, double min, double max, boolean log) {
        return log ? (Math.log10(v) - Math.log10(min)) / (Math.log10(max) - Math.log10(min))
                   : (v - min) / (max - min);
    }

    private static double[] range(double min, double max, boolean log, boolean padMore) {
        if (log) {
            double lo = Math.pow(10, Math.floor(Math.log10(min)));
            double hi = Math.pow(10, Math.ceil(Math.log10(max)));
            if (lo == hi) hi *= 10;
            return new double[]{lo, hi};
        }
        if (min == max) { min -= 1; max += 1; }
        double pad = (max - min) * (padMore ? 0.08 : 0.05);
        return new double[]{min - pad, max + pad};
    }

    private static List<Double> ticks(double min, double max, boolean log) {
        List<Double> t = new ArrayList<>();
        if (log) {
            int e0 = (int) Math.round(Math.log10(min)), e1 = (int) Math.round(Math.log10(max));
            int step = Math.max(1, (e1 - e0) / 8);
            for (int e = e0; e <= e1; e += step) t.add(Math.pow(10, e));
        } else {
            double step = niceStep((max - min) / 5.0);
            for (double v = Math.ceil(min / step) * step; v <= max + step * 1e-9; v += step) t.add(v);
        }
        return t;
    }

    private static double niceStep(double raw) {
        double exp = Math.floor(Math.log10(raw));
        double f = raw / Math.pow(10, exp);
        double nf = f < 1.5 ? 1 : f < 3 ? 2 : f < 7 ? 5 : 10;
        return nf * Math.pow(10, exp);
    }

    private static String fmt(double v, double min, double max, boolean log, List<Double> ticks) {
        if (log) {
            int e = (int) Math.round(Math.log10(v));
            return (e >= 0 && e <= 3) ? String.valueOf((long) Math.round(v)) : "1e" + e;
        }
        if (Math.abs(v) < 1e-12) v = 0;               // avoid printing "-0"
        double step = ticks.size() > 1 ? ticks.get(1) - ticks.get(0) : 1;
        int d = Math.max(0, Math.min(8, (int) Math.ceil(-Math.log10(step) - 1e-9)));
        return String.format(java.util.Locale.ROOT, "%." + d + "f", v);
    }
}
