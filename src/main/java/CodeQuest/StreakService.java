package CodeQuest;

import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.HashSet;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Daily coding streaks.
 *
 * <p>Each player has a daily target (number of coding activities per day, e.g. quiz
 * finishes, solved bugs, successful code runs). Every day that reaches the target is a
 * "completed" day. The consecutive-day streak is the run of completed days ending today
 * (or yesterday, while today is still open). A missed day breaks the run, unless the
 * player spends a streak protection token to repair that single gap.</p>
 */
@Service
public class StreakService {

    public static final int DEFAULT_TARGET = 3;
    public static final int MIN_TARGET = 1;
    public static final int MAX_TARGET = 10;
    public static final int STARTING_TOKENS = 2;
    public static final int MAX_TOKENS = 5;
    public static final int TOKEN_MILESTONE_STEP = 7;

    private static final List<RewardRule> REWARDS = List.of(
            new RewardRule(3, "Spark Starter", 20, "Three days in a row - the habit is forming."),
            new RewardRule(7, "Week Warrior", 60, "A full week of daily coding - keep the flame alive."),
            new RewardRule(14, "Fortnight Focus", 150, "Two straight weeks of practice - impressive consistency."),
            new RewardRule(30, "Month Master", 400, "Thirty consecutive days. CodeQuest legend status.")
    );

    private final Clock clock;
    private final Map<String, PlayerStreak> players = new ConcurrentHashMap<>();

    public StreakService() {
        this(Clock.systemDefaultZone());
    }

    /** Package-visible constructor so tests can control "today" with a fixed clock. */
    StreakService(Clock clock) {
        this.clock = clock;
    }

    // ---------------------------------------------------------------------
    // Public operations
    // ---------------------------------------------------------------------

    public StreakDashboard dashboard(String rawPlayer) {
        String player = playerKey(rawPlayer);
        PlayerStreak state = players.computeIfAbsent(player, key -> new PlayerStreak());
        synchronized (state) {
            return buildDashboard(player, state);
        }
    }

    public StreakDashboard setTarget(String rawPlayer, int target) {
        if (target < MIN_TARGET || target > MAX_TARGET) {
            throw new IllegalArgumentException("dailyTarget must be between " + MIN_TARGET + " and " + MAX_TARGET + ".");
        }
        String player = playerKey(rawPlayer);
        PlayerStreak state = players.computeIfAbsent(player, key -> new PlayerStreak());
        synchronized (state) {
            state.dailyTarget = target;
            return buildDashboard(player, state);
        }
    }

    /**
     * Records one coding activity for today. The score is capped at the daily target,
     * so extra activities after completing the target do not inflate the count.
     */
    public StreakActivityResult recordActivity(String rawPlayer, String kind) {
        String player = playerKey(rawPlayer);
        String activityKind = cleanKind(kind);
        PlayerStreak state = players.computeIfAbsent(player, key -> new PlayerStreak());
        synchronized (state) {
            LocalDate today = LocalDate.now(clock);
            Map<LocalDate, Integer> counts = state.activityCounts;
            int before = counts.getOrDefault(today, 0);
            int after = Math.min(state.dailyTarget, before + 1);
            counts.put(today, after);

            boolean justCompleted = before < state.dailyTarget && after >= state.dailyTarget;
            int previousLongest = longestStreak(state, today);
            if (justCompleted) {
                state.completedDays.add(today);
                int streakNow = currentStreak(state, today);
                // Every 7 completed days earns one protection token (capped at MAX_TOKENS).
                if (streakNow > 0 && streakNow % TOKEN_MILESTONE_STEP == 0) {
                    state.tokens = Math.min(MAX_TOKENS, state.tokens + 1);
                }
            }
            int newLongest = longestStreak(state, today);

            List<RewardView> newlyUnlocked = new ArrayList<>();
            for (RewardRule rule : REWARDS) {
                if (previousLongest < rule.days() && newLongest >= rule.days()) {
                    newlyUnlocked.add(new RewardView(rule.days(), rule.name(), rule.points(), rule.message(), true,
                            longestStreak(state, today)));
                }
            }

            return new StreakActivityResult(
                    player,
                    activityKind,
                    today.toString(),
                    after,
                    state.dailyTarget,
                    justCompleted,
                    currentStreak(state, today),
                    state.tokens,
                    newlyUnlocked
            );
        }
    }

    /**
     * Spends one protection token to repair the most recent missed day right before
     * today. This only makes sense while today is not yet completed and the streak is
     * still alive from yesterday, or when there is exactly one gap to repair.
     */
    public StreakDashboard useProtection(String rawPlayer) {
        String player = playerKey(rawPlayer);
        PlayerStreak state = players.computeIfAbsent(player, key -> new PlayerStreak());
        synchronized (state) {
            LocalDate today = LocalDate.now(clock);
            if (state.tokens <= 0) {
                throw new IllegalStateException("No streak protection tokens left.");
            }
            LocalDate candidate = findRepairableGap(state, today);
            if (candidate == null) {
                throw new IllegalStateException("There is no missed day to protect right now.");
            }
            state.tokens -= 1;
            state.protectedDays.add(candidate);
            return buildDashboard(player, state);
        }
    }

    // ---------------------------------------------------------------------
    // Dashboard assembly
    // ---------------------------------------------------------------------

    private StreakDashboard buildDashboard(String player, PlayerStreak state) {
        LocalDate today = LocalDate.now(clock);
        int current = currentStreak(state, today);
        int longest = longestStreak(state, today);

        // Weekly calendar: Monday .. Sunday of the current week.
        LocalDate monday = today.with(DayOfWeek.MONDAY);
        List<CalendarDay> calendar = new ArrayList<>();
        for (int i = 0; i < 7; i++) {
            LocalDate day = monday.plusDays(i);
            boolean completed = state.completedDays.contains(day);
            boolean protectedDay = state.protectedDays.contains(day);
            int count = state.activityCounts.getOrDefault(day, 0);
            String status;
            if (completed) {
                status = "completed";
            } else if (protectedDay) {
                status = "protected";
            } else if (day.isAfter(today)) {
                status = "upcoming";
            } else if (day.equals(today)) {
                status = "today";
            } else {
                status = "missed";
            }
            calendar.add(new CalendarDay(
                    day.toString(),
                    day.getDayOfWeek().getDisplayName(TextStyle.SHORT, Locale.ENGLISH),
                    day.getDayOfWeek().name(),
                    day.equals(today),
                    count,
                    state.dailyTarget,
                    completed,
                    protectedDay,
                    status
            ));
        }

        List<RewardView> rewards = new ArrayList<>();
        RewardRule next = null;
        for (RewardRule rule : REWARDS) {
            boolean unlocked = longest >= rule.days();
            rewards.add(new RewardView(rule.days(), rule.name(), rule.points(), rule.message(), unlocked, longest));
            if (!unlocked && next == null) {
                next = rule;
            }
        }

        int totalRewardPoints = rewards.stream().filter(RewardView::unlocked).mapToInt(RewardView::points).sum();

        return new StreakDashboard(
                player,
                today.toString(),
                state.dailyTarget,
                state.activityCounts.getOrDefault(today, 0),
                state.completedDays.contains(today),
                current,
                longest,
                state.tokens,
                totalRewardPoints,
                calendar,
                rewards,
                next == null ? null : new NextRewardView(next.days(), next.name(), next.points(), next.days() - longest)
        );
    }

    // ---------------------------------------------------------------------
    // Streak math
    // ---------------------------------------------------------------------

    private boolean isKept(PlayerStreak state, LocalDate day) {
        return state.completedDays.contains(day) || state.protectedDays.contains(day);
    }

    /**
     * Current streak: consecutive "kept" days counting back from today (or from
     * yesterday when today is not completed yet). Protected days count as kept.
     */
    int currentStreak(PlayerStreak state, LocalDate today) {
        LocalDate cursor;
        if (isKept(state, today)) {
            cursor = today;
        } else if (isKept(state, today.minusDays(1))) {
            cursor = today.minusDays(1);
        } else {
            return 0;
        }
        int streak = 0;
        while (isKept(state, cursor)) {
            streak++;
            cursor = cursor.minusDays(1);
        }
        return streak;
    }

    /** Longest streak ever achieved over completed/protected days up to today. */
    int longestStreak(PlayerStreak state, LocalDate today) {
        Set<LocalDate> days = new TreeSet<>();
        for (LocalDate day : state.completedDays) {
            if (!day.isAfter(today)) {
                days.add(day);
            }
        }
        for (LocalDate day : state.protectedDays) {
            if (!day.isAfter(today)) {
                days.add(day);
            }
        }
        int best = 0;
        int run = 0;
        LocalDate previous = null;
        for (LocalDate day : days) {
            if (previous != null && day.equals(previous.plusDays(1))) {
                run++;
            } else {
                run = 1;
            }
            best = Math.max(best, run);
            previous = day;
        }
        return best;
    }

    /**
     * Finds a missed day that can be patched with a token so the streak reconnects:
     * only days after the most recent kept day and before today, when the run would
     * otherwise be broken by exactly one gap.
     */
    private LocalDate findRepairableGap(PlayerStreak state, LocalDate today) {
        if (state.completedDays.contains(today)) {
            return null;
        }
        LocalDate mostRecentKept = null;
        Set<LocalDate> kept = new HashSet<>(state.completedDays);
        kept.addAll(state.protectedDays);
        for (LocalDate day : kept) {
            if (day.isBefore(today) && (mostRecentKept == null || day.isAfter(mostRecentKept))) {
                mostRecentKept = day;
            }
        }
        if (mostRecentKept == null) {
            return null;
        }
        LocalDate cursor = mostRecentKept.plusDays(1);
        LocalDate gap = null;
        while (cursor.isBefore(today)) {
            if (!kept.contains(cursor)) {
                if (gap != null) {
                    return null; // more than one missed day - a single token cannot repair it
                }
                gap = cursor;
            }
            cursor = cursor.plusDays(1);
        }
        return gap;
    }

    private static String playerKey(String raw) {
        if (raw == null) {
            return "Guest";
        }
        StringBuilder clean = new StringBuilder();
        for (char c : raw.trim().toCharArray()) {
            if (!Character.isISOControl(c)) {
                clean.append(c);
            }
        }
        String name = clean.toString().trim();
        if (name.isEmpty()) {
            return "Guest";
        }
        return name.length() > 24 ? name.substring(0, 24) : name;
    }

    private static String cleanKind(String kind) {
        if (kind == null || kind.isBlank()) {
            return "coding";
        }
        String cleaned = kind.trim().toLowerCase(Locale.ENGLISH).replaceAll("[^a-z0-9 -]", "");
        if (cleaned.isBlank()) {
            return "coding";
        }
        return cleaned.length() > 24 ? cleaned.substring(0, 24) : cleaned;
    }

    // ---------------------------------------------------------------------
    // Model types
    // ---------------------------------------------------------------------

    private record RewardRule(int days, String name, int points, String message) {
    }

    /** In-memory state for one player; callers synchronize on the instance. */
    private static final class PlayerStreak {
        int dailyTarget = DEFAULT_TARGET;
        int tokens = STARTING_TOKENS;
        final Map<LocalDate, Integer> activityCounts = new ConcurrentHashMap<>();
        final Set<LocalDate> completedDays = new HashSet<>();
        final Set<LocalDate> protectedDays = new HashSet<>();
    }

    // Request / response records used by the controller -------------------

    public record StreakTargetRequest(String player, Integer dailyTarget) {
    }

    public record StreakActivityRequest(String player, String kind) {
    }

    public record StreakProtectRequest(String player) {
    }

    public record CalendarDay(
            String date,
            String dayLabel,
            String dayName,
            boolean today,
            int activityCount,
            int dailyTarget,
            boolean completed,
            boolean protectedDay,
            String status
    ) {
    }

    public record RewardView(
            int days,
            String name,
            int points,
            String message,
            boolean unlocked,
            int bestStreak
    ) {
    }

    public record NextRewardView(int days, String name, int points, int daysRemaining) {
    }

    public record StreakDashboard(
            String player,
            String today,
            int dailyTarget,
            int todayActivities,
            boolean todayCompleted,
            int currentStreak,
            int longestStreak,
            int protectionTokens,
            int totalRewardPoints,
            List<CalendarDay> calendar,
            List<RewardView> rewards,
            NextRewardView nextReward
    ) {
    }

    public record StreakActivityResult(
            String player,
            String kind,
            String date,
            int todayActivities,
            int dailyTarget,
            boolean todayCompleted,
            int currentStreak,
            int protectionTokens,
            List<RewardView> newlyUnlocked
    ) {
    }
}
