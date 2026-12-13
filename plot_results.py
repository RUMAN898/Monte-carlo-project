"""
plot_results.py
السكربت ده بيقرا results.csv اللي طالع من الجافا، ويرسم 3 شارتات.
"""
import sys
import math
import pandas as pd
import matplotlib.pyplot as plt

# لو كتبت اسم ملف بعد اسم السكربت بياخده، غير كده results.csv
if len(sys.argv) > 1:
    csv_file = sys.argv[1]
else:
    csv_file = "results.csv"

df = pd.read_csv(csv_file)

# بنفصل السيكوينشال لوحده والباراليل لوحده
seq_df = df[df["mode"] == "sequential"]
par_df = df[df["mode"] == "parallel"]

# بخلي N هو الاندكس عشان اجيب وقت السيكوينشال بسهولة بـ loc
seq_df = seq_df.set_index("N")

# هنا بحسب الـ speedup = وقت السيكوينشال / وقت الباراليل لنفس الـ N
par_df = par_df.copy()
speedup_list = []
for i in range(len(par_df)):
    row = par_df.iloc[i]
    n = row["N"]
    time_parallel = row["avg_ms"]
    time_sequential = seq_df.loc[n, "avg_ms"]
    speedup_list.append(time_sequential / time_parallel)
par_df["speedup"] = speedup_list

# كل قيم N وكل أعداد الثريدز
Ns = sorted(seq_df.index)
threads = sorted(par_df["threads"].unique())

# ================= شارت 1: التقارب =================
# كل ما N يزيد التقدير يقرب من باي
plt.figure(figsize=(7, 4.5))

x_seq = []
y_seq = []
for n in Ns:
    x_seq.append(n)
    y_seq.append(seq_df.loc[n, "avg_pi"])
plt.semilogx(x_seq, y_seq, "o-", label="sequential")

for t in threads:
    xs = []
    ys = []
    for i in range(len(par_df)):
        row = par_df.iloc[i]
        if row["threads"] == t:
            xs.append(row["N"])
            ys.append(row["avg_pi"])
    label = "parallel, " + str(t) + " thread(s)"
    plt.semilogx(xs, ys, "s--", alpha=0.7, label=label)

# الخط الأفقي ده باي الحقيقية عشان اشوف قرّبت منها قد ايه
plt.axhline(math.pi, color="black", linestyle=":", label="Math.PI")

plt.xlabel("N (number of points)")
plt.ylabel("estimated pi")
plt.title("Convergence of the pi estimate")
plt.legend(fontsize=8)
plt.grid(alpha=0.3)
plt.tight_layout()
plt.savefig("chart_convergence.png", dpi=200)

# ================= شارت 2: الخطأ =================
# الخطأ محسوب في الجافا (abs(pi - Math.PI)) وموجود في عمود avg_abs_error
plt.figure(figsize=(7, 4.5))

x_seq = []
y_seq = []
for n in Ns:
    x_seq.append(n)
    y_seq.append(seq_df.loc[n, "avg_abs_error"])
plt.loglog(x_seq, y_seq, "o-", label="sequential")

for t in threads:
    xs = []
    ys = []
    for i in range(len(par_df)):
        row = par_df.iloc[i]
        if row["threads"] == t:
            xs.append(row["N"])
            ys.append(row["avg_abs_error"])
    label = "parallel, " + str(t) + " thread(s)"
    plt.loglog(xs, ys, "s--", alpha=0.7, label=label)

# ده منحنى النظرية: الخطأ بيقل بنسبة 1 على جذر N
y_theory = []
for n in Ns:
    y_theory.append(1.64 / math.sqrt(n))
plt.loglog(Ns, y_theory, "k:", label="theory: 1.64/sqrt(N)")

plt.xlabel("N (number of points)")
plt.ylabel("absolute error |estimate - pi|")
plt.title("Error vs N")
plt.legend(fontsize=8)
plt.grid(which="both", alpha=0.3)
plt.tight_layout()
plt.savefig("chart_error.png", dpi=200)

# ================= شارت 3: الـ speedup =================
# كل خط لواحد N، والخط المنقط هو الـ speedup المثالي
plt.figure(figsize=(7, 4.5))

for n in Ns:
    xs = []
    ys = []
    for i in range(len(par_df)):
        row = par_df.iloc[i]
        if row["N"] == n:
            xs.append(row["threads"])
            ys.append(row["speedup"])
    label = "N = " + str(n)
    plt.plot(xs, ys, "o-", label=label)

max_threads = max(threads)
plt.plot([1, max_threads], [1, max_threads], "k:", label="ideal speedup")

plt.xlabel("number of threads")
plt.ylabel("speedup (sequential time / parallel time)")
plt.title("Speedup vs threads")
plt.legend(fontsize=8)
plt.grid(alpha=0.3)
plt.tight_layout()
plt.savefig("chart_speedup.png", dpi=200)

print("Saved: chart_convergence.png, chart_error.png, chart_speedup.png")
