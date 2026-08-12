package jp.example.bingomachine;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class MersenneTwisterRandomTest {
    @Test
    public void standardSeed_matchesOfficialMt19937Vector() {
        MersenneTwisterRandom random =
                MersenneTwisterRandom.fromStandardSeed(5489);
        long[] expected = {
                3499211612L, 581869302L, 3890346734L,
                3586334585L, 545404204L, 4161255391L,
                3922919429L, 949333985L, 2715962298L, 1323567403L
        };
        for (long value : expected) {
            assertEquals(value, Integer.toUnsignedLong(random.nextInt()));
        }
    }

    @Test
    public void sameSeed_reproducesSameSequence() {
        MersenneTwisterRandom first = new MersenneTwisterRandom(123456789L);
        MersenneTwisterRandom second = new MersenneTwisterRandom(123456789L);
        int[] firstValues = new int[100];
        int[] secondValues = new int[100];
        for (int index = 0; index < firstValues.length; index++) {
            firstValues[index] = first.nextInt();
            secondValues[index] = second.nextInt();
        }
        assertArrayEquals(firstValues, secondValues);
    }

    @Test
    public void boundedValues_stayInsideRequestedRange() {
        MersenneTwisterRandom random = new MersenneTwisterRandom(987654321L);
        for (int index = 0; index < 10_000; index++) {
            int value = random.nextInt(75);
            assertTrue(value >= 0 && value < 75);
        }
    }
}
