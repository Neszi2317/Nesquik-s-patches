package local.reddit.filter;

import java.util.Arrays;
import java.util.LinkedHashSet;

public final class HiddenPostIdsTest {
    public static void main(String[] args) {
        if (!HiddenPostIds.parse("\uFEFF ABC123\r\n\nt3_AbC123\r\nT3_198w\n ").equals(
                new LinkedHashSet<>(Arrays.asList("t3_abc123", "t3_198w")))) {
            throw new AssertionError("TXT round-trip and fullname deduplication");
        }
        for (String invalid : Arrays.asList("t1_abc123", "t5_abc123", "t3_", "t3_abc 123", "t3_K", "https://redd.it/abc123")) {
            try {
                HiddenPostIds.parse("t3_valid\n" + invalid);
                throw new AssertionError("accepted " + invalid);
            } catch (IllegalArgumentException expected) {
                if (!expected.getMessage().contains("2")) throw new AssertionError("wrong invalid line", expected);
            }
        }
        System.out.println("PASS hidden post TXT input: canonical IDs, deduplication and invalid lines");
    }
}
