from __future__ import annotations

import argparse
import csv
from collections import defaultdict
from typing import Dict, Iterable, List, Tuple

def parse_record(line: str):
    parts = next(csv.reader([line]))
    tag = parts[0].strip()
    i = int(parts[1]); j = int(parts[2])
    vals = [float(x) for x in parts[3:]]
    return tag, i, j, vals

def block_multiply_add(C: List[float], A: List[float], B: List[float], b: int) -> None:
    for r in range(b):
        row_off = r * b
        for k in range(b):
            a = A[row_off + k]
            if a != 0.0:
                bk_off = k * b
                for c in range(b):
                    C[row_off + c] += a * B[bk_off + c]

def mapper(line: str, b: int, nb: int) -> Iterable[Tuple[str, Tuple[str, int, List[float]]]]:
    if not line.strip():
        return []
    tag, x, y, vals = parse_record(line)
    if len(vals) != b*b:
        raise ValueError(f"Expected {b*b} values per block, got {len(vals)}")

    out = []
    if tag == "A":
        iBlock, kBlock = x, y
        for jBlock in range(nb):
            out.append((f"{iBlock},{jBlock}", ("A", kBlock, vals)))
    elif tag == "B":
        kBlock, jBlock = x, y
        for iBlock in range(nb):
            out.append((f"{iBlock},{jBlock}", ("B", kBlock, vals)))
    return out

def reducer(key: str, values: List[Tuple[str, int, List[float]]], b: int) -> str:
    A_blocks: Dict[int, List[float]] = {}
    B_blocks: Dict[int, List[float]] = {}

    for tag, k, vals in values:
        if tag == "A":
            A_blocks[int(k)] = vals
        else:
            B_blocks[int(k)] = vals

    C = [0.0] * (b*b)
    for k in set(A_blocks.keys()).intersection(B_blocks.keys()):
        block_multiply_add(C, A_blocks[k], B_blocks[k], b)

    iBlock, jBlock = key.split(",")
    out = ["C", iBlock, jBlock] + [f"{x:.10g}" for x in C]
    return ",".join(out)

def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("--block-size", type=int, default=64)
    ap.add_argument("--num-blocks", type=int, required=True)
    ap.add_argument("--out", default="C_blocks.csv")
    ap.add_argument("inputs", nargs="+", help="A.csv B.csv (block CSVs)")
    args = ap.parse_args()

    b = args.block_size
    nb = args.num_blocks

    buckets = defaultdict(list)

    for path in args.inputs:
        with open(path, newline="") as f:
            for line in f:
                for k, v in mapper(line, b, nb):
                    buckets[k].append(v)

    with open(args.out, "w", newline="") as out_f:
        for key in sorted(buckets.keys()):
            out_f.write(reducer(key, buckets[key], b) + "\n")

    print(f"Wrote {args.out} with {len(buckets)} output blocks")

if __name__ == "__main__":
    main()
