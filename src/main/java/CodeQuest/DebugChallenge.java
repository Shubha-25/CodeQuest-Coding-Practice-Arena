package CodeQuest;

import java.util.List;

/**
 * Internal representation of one Debugging Arena challenge.
 * This record is NEVER sent directly to the browser because it contains
 * the answer fields (buggyLine and correctFix).
 */
public record DebugChallenge(
        int id,
        String title,
        String concept,
        String difficulty,
        int basePoints,
        List<String> buggyCode,
        int buggyLine,
        List<String> fixOptions,
        int correctFix,
        String hint,
        String explanation
) {
    /** Lowest points a solved challenge can ever award, so effort always earns something. */
    public int minPoints() {
        return Math.max(5, basePoints / 4);
    }
}
