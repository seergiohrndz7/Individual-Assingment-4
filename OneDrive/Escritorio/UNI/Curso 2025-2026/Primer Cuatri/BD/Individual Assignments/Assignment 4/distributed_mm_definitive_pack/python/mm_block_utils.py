from __future__ import annotations

import argparse
import math
import csv
import random
from typing import List, Dict, Tuple

def zeros(n: int) -> List[List[float]]:
    return [[0.0]*n for _ in range(n)]

def gen_random(n: int, seed: int) -> List[List[float]]:
    rnd = random.Random(seed)
    return [[rnd.random()*10.0 for _ in range(n)] for _ in range(n)]

def write_blocks(matrix: List[List[float]], tag: str, block_size: int, path: str) -> None:
    n = len(matrix)
    nb = math.ceil(n / block_size)
    with open(path, "w", newline="") as f:
        w = csv.writer(f)
        for bi in range(nb):
            for bj in range(nb):
                block: List[float] = []
                for r in range(block_size):
                    for c in range(block_size):
                        i = bi*block_size + r
                        j = bj*block_size + c
                        block.append(matrix[i][j] if i < n and j < n else 0.0)
                w.writerow([tag, bi, bj, *block])

def read_blocks(path: str, block_size: int) -> Dict[Tuple[int,int], List[float]]:
    blocks: Dict[Tuple[int,int], List[float]] = {}
    with open(path, newline="") as f:
        for row in csv.reader(f):
            if not row:
                continue
            tag = row[0].strip()
            if tag not in ("A","B","C"):
                continue
            i = int(row[1]); j = int(row[2])
            vals = [float(x) for x in row[3:]]
            if len(vals) != block_size*block_size:
                raise ValueError(f"bad block size: expected {block_size*block_size}, got {len(vals)}")
            blocks[(i,j)] = vals
    return blocks

def reconstruct(blocks: Dict[Tuple[int,int], List[float]], n: int, block_size: int) -> List[List[float]]:
    out = zeros(n)
    for (bi,bj), vals in blocks.items():
        for r in range(block_size):
            for c in range(block_size):
                i = bi*block_size + r
                j = bj*block_size + c
                if i < n and j < n:
                    out[i][j] = vals[r*block_size + c]
    return out

def main() -> None:
    ap = argparse.ArgumentParser()
    sub = ap.add_subparsers(dest="cmd", required=True)

    g = sub.add_parser("gen", help="Generate random dense matrices and write A/B block CSVs.")
    g.add_argument("--n", type=int, required=True)
    g.add_argument("--block-size", type=int, default=64)
    g.add_argument("--seed", type=int, default=1)
    g.add_argument("--out-a", default="A_blocks.csv")
    g.add_argument("--out-b", default="B_blocks.csv")

    v = sub.add_parser("verify", help="Reconstruct C from block CSV and print top-left 5x5.")
    v.add_argument("--n", type=int, required=True)
    v.add_argument("--block-size", type=int, default=64)
    v.add_argument("--c-blocks", required=True)

    args = ap.parse_args()

    if args.cmd == "gen":
        A = gen_random(args.n, args.seed)
        B = gen_random(args.n, args.seed + 1)
        write_blocks(A, "A", args.block_size, args.out_a)
        write_blocks(B, "B", args.block_size, args.out_b)
        nb = math.ceil(args.n / args.block_size)
        print(f"Wrote blocks. num_blocks={nb}")
    else:
        blocks = read_blocks(args.c_blocks, args.block_size)
        C = reconstruct(blocks, args.n, args.block_size)
        print("Reconstructed C. Top-left 5x5:")
        for i in range(min(5, args.n)):
            print(" ".join(f"{C[i][j]:.2f}" for j in range(min(5, args.n))))

if __name__ == "__main__":
    main()
