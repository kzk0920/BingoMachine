package jp.example.bingomachine;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Random;

public class BingoDrawEngineTest {
    @Test
    public void drawNext_returnsAll75NumbersWithoutDuplicates() {
        BingoDrawEngine engine = new BingoDrawEngine(new Random(1234L));

        for (int count = 1; count <= 75; count++) {
            Integer number = engine.drawNext();
            assertTrue(number >= 1 && number <= 75);
            assertEquals(count, new HashSet<>(engine.getHistory()).size());
        }

        assertTrue(engine.isComplete());
        assertNull(engine.drawNext());
    }

    @Test
    public void restoreHistory_preservesDrawOrderAndProvidesSortedOrder() {
        BingoDrawEngine engine = new BingoDrawEngine(new Random(1L));
        engine.restoreHistory(Arrays.asList(42, 3, 75, 16));

        assertEquals(Arrays.asList(42, 3, 75, 16), engine.getHistory());
        assertEquals(Arrays.asList(3, 16, 42, 75), engine.getSortedHistory());
    }

    @Test(expected = IllegalArgumentException.class)
    public void restoreHistory_rejectsDuplicateNumbers() {
        BingoDrawEngine engine = new BingoDrawEngine(new Random(1L));
        engine.restoreHistory(Arrays.asList(10, 10));
    }

    @Test(expected = IllegalArgumentException.class)
    public void restoreHistory_rejectsNumbersOutsideBingoRange() {
        BingoDrawEngine engine = new BingoDrawEngine(new Random(1L));
        engine.restoreHistory(Arrays.asList(0, 76));
    }

    @Test
    public void animationSequence_isPermutationOfOneThrough75() {
        BingoDrawEngine engine = new BingoDrawEngine(new Random(5678L));

        List<Integer> sequence = engine.createAnimationSequence();

        assertEquals(75, sequence.size());
        assertEquals(75, new HashSet<>(sequence).size());
        for (int number = 1; number <= 75; number++) {
            assertTrue(sequence.contains(number));
        }
        assertFalse(sequence.equals(engine.createAnimationSequence()));
    }

    @Test
    public void remainingNumbers_excludesRestoredAndDrawnNumbers() {
        BingoDrawEngine engine = new BingoDrawEngine(new Random(99L));
        engine.restoreHistory(Arrays.asList(1, 30, 75));
        Integer next = engine.drawNext();

        assertEquals(71, engine.getRemainingNumbers().size());
        assertFalse(engine.getRemainingNumbers().contains(1));
        assertFalse(engine.getRemainingNumbers().contains(30));
        assertFalse(engine.getRemainingNumbers().contains(75));
        assertFalse(engine.getRemainingNumbers().contains(next));
    }

    @Test
    public void reset_clearsHistoryAndMakesAllNumbersAvailableAgain() {
        BingoDrawEngine engine = new BingoDrawEngine(new Random(42L));
        engine.restoreHistory(Arrays.asList(1, 20, 35, 60, 75));

        engine.reset();

        assertTrue(engine.getHistory().isEmpty());
        assertEquals(75, engine.getRemainingNumbers().size());
        assertFalse(engine.isComplete());
    }
}
