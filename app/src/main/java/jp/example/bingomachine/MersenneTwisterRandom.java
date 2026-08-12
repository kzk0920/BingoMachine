package jp.example.bingomachine;

import java.util.Random;

/** MT19937。周期2^19937-1の32bitメルセンヌ・ツイスタ疑似乱数生成器。 */
public final class MersenneTwisterRandom extends Random {
    private static final long serialVersionUID = 1L;
    private static final int STATE_SIZE = 624;
    private static final int PERIOD = 397;
    private static final int MATRIX_A = 0x9908B0DF;
    private static final int UPPER_MASK = 0x80000000;
    private static final int LOWER_MASK = 0x7FFFFFFF;

    private final int[] state = new int[STATE_SIZE];
    private int index = STATE_SIZE;

    public MersenneTwisterRandom() {
        this(System.nanoTime() ^ System.currentTimeMillis());
    }

    public MersenneTwisterRandom(long seed) {
        // Randomの内部状態は使用しない。super呼び出し後にMTの状態を初期化する。
        super(0L);
        initialize(seed);
    }

    private void initialize(long seed) {
        // longの上位・下位双方を反映するinit_by_array方式。
        initializeState(19650218);
        int[] seedWords = {(int) seed, (int) (seed >>> 32)};
        int i = 1;
        int j = 0;
        int count = Math.max(STATE_SIZE, seedWords.length);
        for (; count > 0; count--) {
            int previous = state[i - 1];
            state[i] = (state[i]
                    ^ ((previous ^ (previous >>> 30)) * 1664525))
                    + seedWords[j] + j;
            i++;
            j++;
            if (i >= STATE_SIZE) {
                state[0] = state[STATE_SIZE - 1];
                i = 1;
            }
            if (j >= seedWords.length) j = 0;
        }
        for (count = STATE_SIZE - 1; count > 0; count--) {
            int previous = state[i - 1];
            state[i] = (state[i]
                    ^ ((previous ^ (previous >>> 30)) * 1566083941)) - i;
            i++;
            if (i >= STATE_SIZE) {
                state[0] = state[STATE_SIZE - 1];
                i = 1;
            }
        }
        state[0] = UPPER_MASK;
        index = STATE_SIZE;
    }

    /** MT19937の標準単一シード初期化。既知ベクトル検証にも使用する。 */
    static MersenneTwisterRandom fromStandardSeed(int seed) {
        MersenneTwisterRandom random = new MersenneTwisterRandom(0L);
        random.initializeState(seed);
        return random;
    }

    private void initializeState(int seed) {
        state[0] = seed;
        for (int i = 1; i < STATE_SIZE; i++) {
            int previous = state[i - 1];
            state[i] = 1812433253 * (previous ^ (previous >>> 30)) + i;
        }
        index = STATE_SIZE;
    }

    @Override
    protected synchronized int next(int bits) {
        if (index >= STATE_SIZE) twist();
        int value = state[index++];
        value ^= value >>> 11;
        value ^= (value << 7) & 0x9D2C5680;
        value ^= (value << 15) & 0xEFC60000;
        value ^= value >>> 18;
        return value >>> (32 - bits);
    }

    private void twist() {
        for (int i = 0; i < STATE_SIZE; i++) {
            int combined = (state[i] & UPPER_MASK)
                    | (state[(i + 1) % STATE_SIZE] & LOWER_MASK);
            int value = state[(i + PERIOD) % STATE_SIZE] ^ (combined >>> 1);
            if ((combined & 1) != 0) value ^= MATRIX_A;
            state[i] = value;
        }
        index = 0;
    }
}
