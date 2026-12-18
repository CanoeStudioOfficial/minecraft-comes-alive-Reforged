package mca.dialogue;

import java.util.LinkedList;
import java.util.List;

/**
 * 高版本对话概率分析结果，用于记录各随机项的权重来源。
 */
public class Analysis {
    private final List<Summand> summands = new LinkedList<>();

    public void add(String key, int value) {
        summands.add(new Summand(key, value));
    }

    public List<Summand> getSummands() {
        return summands;
    }

    public int getTotal() {
        int total = 0;
        for (Summand summand : summands) {
            total += summand.value;
        }
        return total;
    }

    public static class Summand {
        public final String key;
        public final int value;

        public Summand(String key, int value) {
            this.key = key;
            this.value = value;
        }
    }
}
