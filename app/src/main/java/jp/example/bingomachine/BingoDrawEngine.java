package jp.example.bingomachine;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/** Androidに依存しない、1〜75の抽選と履歴を管理するクラス。 */
public class BingoDrawEngine {
    private static final int MIN_NUMBER = 1;
    private static final int MAX_NUMBER = 75;

    private final Random random;
    private final ArrayList<Integer> history = new ArrayList<>();

    public BingoDrawEngine() {
        this(new MersenneTwisterRandom());
    }

    BingoDrawEngine(Random random) {
        this.random = random;
    }

    public Integer drawNext() {
        List<Integer> remaining = getRemainingNumbers();
        if (remaining.isEmpty()) return null;
        int selected = remaining.get(random.nextInt(remaining.size()));
        history.add(selected);
        return selected;
    }

    public void restoreHistory(List<Integer> savedHistory) {
        if (savedHistory == null) return;
        Set<Integer> unique = new HashSet<>();
        for (int number : savedHistory) {
            if (number < MIN_NUMBER || number > MAX_NUMBER || !unique.add(number)) {
                throw new IllegalArgumentException("履歴には1〜75の重複しない数字が必要です");
            }
        }
        history.clear();
        history.addAll(savedHistory);
    }

    public List<Integer> getHistory() {
        return Collections.unmodifiableList(history);
    }

    public List<Integer> getSortedHistory() {
        List<Integer> sorted = new ArrayList<>(history);
        Collections.sort(sorted);
        return sorted;
    }

    public List<Integer> getRemainingNumbers() {
        List<Integer> remaining = new ArrayList<>();
        for (int number = MIN_NUMBER; number <= MAX_NUMBER; number++) {
            if (!history.contains(number)) remaining.add(number);
        }
        return remaining;
    }

    public List<Integer> createAnimationSequence() {
        List<Integer> sequence = new ArrayList<>();
        for (int number = MIN_NUMBER; number <= MAX_NUMBER; number++) {
            sequence.add(number);
        }
        Collections.shuffle(sequence, random);
        return sequence;
    }

    public boolean isComplete() {
        return history.size() == MAX_NUMBER;
    }

    public void reset() {
        history.clear();
    }
}
