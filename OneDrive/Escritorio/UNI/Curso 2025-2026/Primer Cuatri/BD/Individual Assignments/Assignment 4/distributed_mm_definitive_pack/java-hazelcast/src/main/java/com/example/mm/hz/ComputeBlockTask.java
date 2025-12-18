package com.example.mm.hz;

import com.hazelcast.core.HazelcastInstance;
import com.hazelcast.core.HazelcastInstanceAware;
import com.hazelcast.map.IMap;

import java.io.Serializable;
import java.util.concurrent.Callable;

/**
 * Computes one output block C(iBlock,jBlock) = sum_k A(i,k)*B(k,j).
 * Reads A/B from IMaps and writes C to C map.
 */
public final class ComputeBlockTask implements Callable<String>, Serializable, HazelcastInstanceAware {

    private final int iBlock;
    private final int jBlock;
    private final int numBlocks;
    private final int blockSize;

    private final String mapAName;
    private final String mapBName;
    private final String mapCName;

    private transient HazelcastInstance hazelcastInstance;

    public ComputeBlockTask(int iBlock, int jBlock, int numBlocks, int blockSize,
                            String mapAName, String mapBName, String mapCName) {
        this.iBlock = iBlock;
        this.jBlock = jBlock;
        this.numBlocks = numBlocks;
        this.blockSize = blockSize;
        this.mapAName = mapAName;
        this.mapBName = mapBName;
        this.mapCName = mapCName;
    }

    @Override
    public void setHazelcastInstance(HazelcastInstance hazelcastInstance) {
        this.hazelcastInstance = hazelcastInstance;
    }

    @Override
    public String call() {
        if (hazelcastInstance == null) throw new IllegalStateException("Hazelcast instance not injected.");

        IMap<String, double[]> A = hazelcastInstance.getMap(mapAName);
        IMap<String, double[]> B = hazelcastInstance.getMap(mapBName);
        IMap<String, double[]> Cmap = hazelcastInstance.getMap(mapCName);

        double[] C = BlockMath.zeros(blockSize);

        for (int k = 0; k < numBlocks; k++) {
            double[] Ab = A.get(BlockMath.key(iBlock, k));
            double[] Bb = B.get(BlockMath.key(k, jBlock));
            if (Ab != null && Bb != null) {
                BlockMath.multiplyAdd(C, Ab, Bb, blockSize);
            }
        }

        String outKey = BlockMath.key(iBlock, jBlock);
        Cmap.set(outKey, C);
        return outKey;
    }
}
