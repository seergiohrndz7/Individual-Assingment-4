import pandas as pd

INPUT = "results_hazelcast_512.csv"
OUTPUT = "results_hazelcast_512_summary.csv"

# Leer sin confiar en los nombres
df = pd.read_csv(INPUT, header=0)

# FORZAR esquema correcto por posición
# Esperamos:
# 0=lang, 1=engine, 2=N, 3=blockSize, 4=members, 5=run, 6=seconds
df = df.iloc[:, :7]
df.columns = ["lang", "engine", "N", "blockSize", "members", "run", "seconds"]

# Convertir tipos
df["N"] = df["N"].astype(int)
df["blockSize"] = df["blockSize"].astype(int)
df["members"] = df["members"].astype(int)
df["run"] = df["run"].astype(int)
df["seconds"] = df["seconds"].astype(float)

# Media por configuración
mean_df = (
    df.groupby(["N", "blockSize", "members"], as_index=False)
      .agg(mean_time_s=("seconds", "mean"))
)

rows = []

for (N, b), g in mean_df.groupby(["N", "blockSize"]):
    T1 = g[g["members"] == 1]["mean_time_s"].values[0]

    for _, r in g.iterrows():
        k = r["members"]
        Tk = r["mean_time_s"]
        speedup = T1 / Tk
        efficiency = speedup / k

        rows.append({
            "N": N,
            "blockSize": b,
            "members": k,
            "mean_time_s": round(Tk, 4),
            "speedup": round(speedup, 3),
            "efficiency": round(efficiency, 3),
        })

summary = pd.DataFrame(rows).sort_values(["blockSize", "members"])
summary.to_csv(OUTPUT, index=False)

print("\n=== Hazelcast FINAL summary (robust) ===")
print(summary.to_string(index=False))
print(f"\nSaved to {OUTPUT}")
