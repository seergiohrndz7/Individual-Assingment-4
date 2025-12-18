package com.example.mm.hz;

/** Block operations. Blocks are row-major double[] of length b*b. */
public final class BlockMath {
    private BlockMath() {}

    public static double[] zeros(int b) {
        return new double[b * b];
    }

    /** C += A * B for bxb blocks stored row-major. */
    public static void multiplyAdd(double[] C, double[] A, double[] B, int b) {
        for (int r = 0; r < b; r++) {
            int rowOff = r * b;
            for (int k = 0; k < b; k++) {
                double a = A[rowOff + k];
                if (a != 0.0) {
                    int bkOff = k * b;
                    for (int c = 0; c < b; c++) {
                        C[rowOff + c] += a * B[bkOff + c];
                    }
                }
            }
        }
    }

    public static String key(int i, int j) {
        return i + "," + j;
    }
}
