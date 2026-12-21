package CodeQuest;

import java.util.List;

/**
 * Safe public view of a debugging challenge: it hides the answer indexes
 * (buggyLine and correctFix) so players cannot read the solution from the network response.
 */
public record DebugChallengeView(
        int id,
        String title,
        String concept,
        String difficulty,
        int basePoints,
        int minPoints,
        List<String> buggyCode,
        List<String> fixOptions,
        String hint,
        boolean solved
) {
}
