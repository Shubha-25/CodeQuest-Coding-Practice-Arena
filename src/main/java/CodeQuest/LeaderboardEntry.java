package CodeQuest;

/** One row of the Debugging Arena leaderboard. */
public record LeaderboardEntry(
        String player,
        int points,
        int solved
) {
}
