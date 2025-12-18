package com.example.mm.hz;

import com.hazelcast.client.HazelcastClient;
import com.hazelcast.client.config.ClientConfig;
import com.hazelcast.core.HazelcastInstance;
import com.hazelcast.core.IExecutorService;
import com.hazelcast.map.IMap;

import java.io.*;
import java.util.*;
import java.util.concurrent.Future;

/**
 * Driver:
 * - connects as Hazelcast client
 * - loads A.csv and B.csv blocks into distributed IMaps
 * - submits one distributed task per output block (iBlock,jBlock)
 * - writes output blocks to C CSV.
 */
public final class DriverMain {

    private static final String MAP_A = "A_blocks";
    private static final String MAP_B = "B_blocks";
    private static final String MAP_C = "C_blocks";
    private static final String EXEC = "mm-exec";

    public static void main(String[] args) throws Exception {
        Args parsed = Args.parse(args);

        ClientConfig cc = new ClientConfig();
        cc.setClusterName("mm-cluster");
        HazelcastInstance hz = HazelcastClient.newHazelcastClient(cc);

        try {
            IMap<String, double[]> A = hz.getMap(MAP_A);
            IMap<String, double[]> B = hz.getMap(MAP_B);
            IMap<String, double[]> C = hz.getMap(MAP_C);

            A.clear(); B.clear(); C.clear();

            System.out.println("Loading blocks...");
            loadBlocks(parsed.aPath, 'A', parsed.blockSize, A);
            loadBlocks(parsed.bPath, 'B', parsed.blockSize, B);

            System.out.println("Submitting tasks...");
            IExecutorService exec = hz.getExecutorService(EXEC);
            List<Future<String>> futures = new ArrayList<>();

            for (int i = 0; i < parsed.numBlocks; i++) {
                for (int j = 0; j < parsed.numBlocks; j++) {
                    ComputeBlockTask task = new ComputeBlockTask(
                            i, j, parsed.numBlocks, parsed.blockSize, MAP_A, MAP_B, MAP_C
                    );
                    futures.add(exec.submit(task));
                }
            }

            for (Future<String> f : futures) {
                f.get();
            }

            System.out.println("Writing output...");
            writeCBlocks(parsed.outPath, parsed.blockSize, parsed.numBlocks, C);

            System.out.println("Done. Wrote: " + parsed.outPath);
        } finally {
            hz.shutdown();
        }
    }

    private static void loadBlocks(String path, char expectedTag, int blockSize, IMap<String, double[]> target) throws IOException {
        try (BufferedReader br = new BufferedReader(new FileReader(path))) {
            String line;
            while ((line = br.readLine()) != null) {
                if (line.isBlank()) continue;
                String[] parts = line.split(",");
                if (parts.length < 3) continue;
                char tag = parts[0].trim().charAt(0);
                if (tag != expectedTag) continue;

                int x = Integer.parseInt(parts[1].trim());
                int y = Integer.parseInt(parts[2].trim());

                int expected = blockSize * blockSize;
                double[] vals = new double[expected];
                for (int idx = 0; idx < expected; idx++) {
                    vals[idx] = Double.parseDouble(parts[3 + idx]);
                }

                // For A: key=(i,k); For B: key=(k,j)
                target.set(BlockMath.key(x, y), vals);
            }
        }
    }

    private static void writeCBlocks(String outPath, int blockSize, int numBlocks, IMap<String, double[]> C) throws IOException {
        try (BufferedWriter bw = new BufferedWriter(new FileWriter(outPath))) {
            for (int i = 0; i < numBlocks; i++) {
                for (int j = 0; j < numBlocks; j++) {
                    String key = BlockMath.key(i, j);
                    double[] vals = C.get(key);
                    if (vals == null) vals = BlockMath.zeros(blockSize);

                    StringBuilder sb = new StringBuilder();
                    sb.append("C").append(",").append(i).append(",").append(j);
                    for (double v : vals) {
                        sb.append(",").append(trimDouble(v));
                    }
                    bw.write(sb.toString());
                    bw.newLine();
                }
            }
        }
    }

    private static String trimDouble(double v) {
        // compact but stable
        return String.format(Locale.US, "%.10g", v);
    }

    private static final class Args {
        final String aPath;
        final String bPath;
        final String outPath;
        final int blockSize;
        final int numBlocks;

        private Args(String aPath, String bPath, String outPath, int blockSize, int numBlocks) {
            this.aPath = aPath;
            this.bPath = bPath;
            this.outPath = outPath;
            this.blockSize = blockSize;
            this.numBlocks = numBlocks;
        }

        static Args parse(String[] argv) {
            Map<String, String> m = new HashMap<>();
            for (int i = 0; i < argv.length; i++) {
                if (argv[i].startsWith("--") && i + 1 < argv.length) {
                    m.put(argv[i], argv[i + 1]);
                    i++;
                }
            }
            String a = require(m, "--a");
            String b = require(m, "--b");
            String out = require(m, "--out");
            int bs = Integer.parseInt(require(m, "--block-size"));
            int nb = Integer.parseInt(require(m, "--num-blocks"));
            return new Args(a, b, out, bs, nb);
        }

        static String require(Map<String, String> m, String k) {
            String v = m.get(k);
            if (v == null) throw new IllegalArgumentException("Missing arg: " + k);
            return v;
        }
    }
}
