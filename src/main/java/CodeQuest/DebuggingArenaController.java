package CodeQuest;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Debugging Arena: players receive buggy Java programs, pick the line that
 * must change and choose the corrected replacement line to earn points.
 *
 * All scoring happens on the server:
 *   points = basePoints - 5 * hintsUsed - 10 * (attempts - 1), never below minPoints.
 * Each challenge awards points only the first time a player solves it.
 */
@RestController
@RequestMapping("/api/debug")
public class DebuggingArenaController {

    private static final int HINT_PENALTY = 5;
    private static final int ATTEMPT_PENALTY = 10;
    private static final String DEFAULT_PLAYER = "Guest";

    private final List<DebugChallenge> challenges = new ArrayList<>();
    private final Map<String, PlayerProgress> players = new ConcurrentHashMap<>();

    public DebuggingArenaController() {
        loadChallenges();
    }

    /** Builds the challenge bank. Indexes below refer to 0-based code line numbers. */
    private void loadChallenges() {
        // Challenge 1 - Easy: classic off-by-one array loop.
        addChallenge(
                "Loop out of bounds",
                "Arrays & loops",
                "Easy",
                20,
                lines("""
                        public class Main {
                            public static void main(String[] args) {
                                int[] scores = {12, 25, 18, 30};
                                int total = 0;
                                for (int i = 0; i <= scores.length; i++) {
                                    total += scores[i];
                                }
                                System.out.println("Total: " + total);
                            }
                        }"""),
                4,
                List.of(
                        "        for (int i = 1; i <= scores.length; i++) {",
                        "        for (int i = 0; i < scores.length; i++) {",
                        "        for (int i = 0; i < scores.length - 1; i++) {",
                        "        for (int i = 0; i <= scores.length - 2; i++) {"
                ),
                1,
                "Arrays are zero-indexed: the last valid index is length - 1. Look at the loop's stop condition.",
                "With <= and scores.length (4), the last value of i is 4, which is past the last valid index 3 and throws ArrayIndexOutOfBoundsException. Using i < scores.length stops at index 3 so all four scores are added."
        );

        // Challenge 2 - Easy: comparing Strings with ==.
        addChallenge(
                "String comparison trap",
                "Strings",
                "Easy",
                20,
                lines("""
                        public class Main {
                            public static void main(String[] args) {
                                String answer = new String("yes");
                                if (answer == "yes") {
                                    System.out.println("Correct!");
                                } else {
                                    System.out.println("Try again");
                                }
                            }
                        }"""),
                3,
                List.of(
                        "        if (answer.equals(\"yes\")) {",
                        "        if (answer = \"yes\") {",
                        "        if (answer.compareTo(\"yes\") == 1) {",
                        "        if (answer.equalsIgnoreCase(\"no\")) {"
                ),
                0,
                "For objects like String, == checks whether both variables point to the same object in memory. Which method checks the characters inside?",
                "Because answer is created with new String(...), it lives at a different memory address than the literal \"yes\", so == is false. equals() compares the characters of the two Strings and returns true. Note that compareTo returns 0 when Strings are equal, not 1."
        );

        // Challenge 3 - Easy: integer division loses the decimals.
        addChallenge(
                "Integer division surprise",
                "Types & operators",
                "Easy",
                20,
                lines("""
                        public class Main {
                            public static void main(String[] args) {
                                int totalScore = 27;
                                int games = 4;
                                double average = totalScore / games;
                                System.out.println("Average: " + average);
                            }
                        }"""),
                4,
                List.of(
                        "        double average = (double) totalScore / games;",
                        "        int average = totalScore / games;",
                        "        double average = (double) (totalScore / games);",
                        "        double average = totalScore / 4;"
                ),
                0,
                "When both operands are ints, Java performs integer division before assigning to the double. Cast one operand before the division happens.",
                "totalScore / games divides two ints, so 27 / 4 becomes 6 and the fraction is lost before the result is stored in a double. Casting totalScore to double first forces floating-point division and prints 6.75. Watch out: (double) (totalScore / games) still divides as ints first!"
        );

        // Challenge 4 - Easy: a missing semicolon is a compile error.
        addChallenge(
                "The missing semicolon",
                "Syntax",
                "Easy",
                20,
                lines("""
                        public class Main {
                            public static void main(String[] args) {
                                int x = 5
                                int y = 10;
                                System.out.println(x + y);
                            }
                        }"""),
                2,
                List.of(
                        "        int x = 5;",
                        "        int x == 5;",
                        "        int x = 5,",
                        "        int x = 5 {}"
                ),
                0,
                "Compilers are strict about punctuation. Look at the end of the line that declares x.",
                "Every Java statement must end with a semicolon. Without it, the compiler keeps reading into the next line and reports \"; expected\" on line 4. Adding ';' completes the declaration, so the program prints 15."
        );

        // Challenge 5 - Medium: wrong recursion base case.
        addChallenge(
                "Factorial returns zero",
                "Recursion",
                "Medium",
                30,
                lines("""
                        public class Main {
                            static int factorial(int n) {
                                if (n == 0) {
                                    return 0;
                                }
                                return n * factorial(n - 1);
                            }

                            public static void main(String[] args) {
                                System.out.println("5! = " + factorial(5));
                            }
                        }"""),
                3,
                List.of(
                        "            return 1;",
                        "            return n;",
                        "            return 2;",
                        "            return -1;"
                ),
                0,
                "What is the multiplicative identity - the number that leaves a product unchanged? Check the base case of the recursion.",
                "factorial(0) is defined as 1, the identity for multiplication. Returning 0 makes every recursive chain multiply by 0 at the base case, so factorial(5) becomes 0 instead of 120. Returning 1 lets the multiplications build 5 * 4 * 3 * 2 * 1 * 1 = 120."
        );

        // Challenge 6 - Medium: modifying an unmodifiable List.
        addChallenge(
                "The unmodifiable list",
                "Collections",
                "Medium",
                30,
                lines("""
                        import java.util.ArrayList;
                        import java.util.List;

                        public class Main {
                            public static void main(String[] args) {
                                List<Integer> scores = List.of(10, 20, 30);
                                scores.add(40);
                                System.out.println(scores);
                            }
                        }"""),
                5,
                List.of(
                        "        List<Integer> scores = new ArrayList<>(List.of(10, 20, 30));",
                        "        List<Integer> scores = List.of(10, 20, 30, 40);",
                        "        List<Integer> scores = new ArrayList<>(10);",
                        "        List<Integer> scores = new ArrayList<>(10, 20, 30);"
                ),
                0,
                "Some factory methods return unmodifiable collections. Which kind of list can grow when you call add() and still keep its original values?",
                "List.of(...) returns an unmodifiable list, so calling add(40) throws UnsupportedOperationException. Wrapping it in new ArrayList<>(...) creates a mutable copy that keeps 10, 20, 30 and accepts 40. Note: new ArrayList<>(10) sets the initial capacity to 10 and starts empty, while new ArrayList<>(10, 20, 30) does not compile."
        );

        // Challenge 7 - Hard: a Stream can be consumed only once.
        addChallenge(
                "Stream reused twice",
                "Streams & lambdas",
                "Hard",
                40,
                lines("""
                        import java.util.List;
                        import java.util.stream.Collectors;
                        import java.util.stream.Stream;

                        public class Main {
                            public static void main(String[] args) {
                                List<Integer> prices = List.of(100, 250, 400, 50);
                                Stream<Integer> stream = prices.stream();
                                List<Integer> expensive = stream.filter(p -> p > 100).collect(Collectors.toList());
                                long count = stream.count();
                                System.out.println(expensive + " count=" + count);
                            }
                        }"""),
                10,
                List.of(
                        "        long count = prices.stream().count();",
                        "        long count = stream.collect(Collectors.counting());",
                        "        long count = stream.filter(p -> p > 0).count();",
                        "        long count = stream.mapToInt(Integer::intValue).count();"
                ),
                0,
                "A Java Stream can be consumed only once. After a terminal operation like collect() or count(), it is closed. How can you get a fresh stream?",
                "The variable stream holds one pipeline. After collect() runs the terminal operation, that stream is consumed, and calling count() on it throws IllegalStateException (\"stream has already been operated upon or closed\"). Calling prices.stream() again builds a fresh stream for counting, so the program prints [250, 400] count=4."
        );
    }

    /** Splits a text block into trimmed code lines, removing leading/trailing blank lines. */
    private static List<String> lines(String block) {
        String normalized = block.replace("\r\n", "\n").replace('\r', '\n');
        String[] parts = normalized.split("\n", -1);
        int start = 0;
        int end = parts.length;
        while (start < end && parts[start].isBlank()) {
            start++;
        }
        while (end > start && parts[end - 1].isBlank()) {
            end--;
        }
        List<String> result = new ArrayList<>();
        for (int i = start; i < end; i++) {
            result.add(parts[i]);
        }
        return result;
    }

    private void addChallenge(String title, String concept, String difficulty, int basePoints,
                              List<String> buggyCode, int buggyLine, List<String> fixOptions,
                              int correctFix, String hint, String explanation) {
        if (buggyLine < 0 || buggyLine >= buggyCode.size()) {
            throw new IllegalStateException("Invalid buggyLine for challenge: " + title);
        }
        if (fixOptions.size() != 4 || correctFix < 0 || correctFix >= fixOptions.size()) {
            throw new IllegalStateException("Invalid fix options for challenge: " + title);
        }
        if (fixOptions.get(correctFix).equals(buggyCode.get(buggyLine))) {
            throw new IllegalStateException("Correct fix must differ from buggy line: " + title);
        }
        if (new HashSet<>(fixOptions).size() != fixOptions.size()) {
            throw new IllegalStateException("Fix options must be distinct: " + title);
        }

        challenges.add(new DebugChallenge(
                challenges.size() + 1,
                title,
                concept,
                difficulty,
                basePoints,
                List.copyOf(buggyCode),
                buggyLine,
                List.copyOf(fixOptions),
                correctFix,
                hint,
                explanation
        ));
    }

    // ---------------------------------------------------------------------
    // Endpoints
    // ---------------------------------------------------------------------

    /** Returns every challenge without its answers; marks which ones this player already solved. */
    @GetMapping("/challenges")
    public List<DebugChallengeView> getChallenges(
            @RequestParam(required = false) String player) {
        String key = playerKey(player);
        PlayerProgress progress = players.get(key);
        List<DebugChallengeView> views = new ArrayList<>();
        for (DebugChallenge challenge : challenges) {
            boolean solved = progress != null && progress.isSolved(challenge.id());
            views.add(toView(challenge, solved));
        }
        return views;
    }

    /** Returns a single challenge (still without its answers). */
    @GetMapping("/challenges/{id}")
    public DebugChallengeView getChallenge(
            @PathVariable int id,
            @RequestParam(required = false) String player) {
        DebugChallenge challenge = findChallenge(id);
        if (challenge == null) {
            throw notFound("Challenge " + id + " does not exist.");
        }
        String key = playerKey(player);
        PlayerProgress progress = players.get(key);
        return toView(challenge, progress != null && progress.isSolved(challenge.id()));
    }

    /** Validates an attempt and awards points if line and fix are both correct. */
    @PostMapping("/attempt")
    public DebugAttemptResult attempt(@RequestBody DebugAttemptRequest request) {
        if (request == null || request.challengeId() == null
                || request.buggyLine() == null || request.fixId() == null) {
            throw badRequest("challengeId, buggyLine and fixId are required.");
        }

        DebugChallenge challenge = findChallenge(request.challengeId());
        if (challenge == null) {
            throw notFound("Challenge " + request.challengeId() + " does not exist.");
        }
        if (request.buggyLine() < 0 || request.buggyLine() >= challenge.buggyCode().size()) {
            throw badRequest("buggyLine must be a valid line index of the challenge.");
        }
        if (request.fixId() < 0 || request.fixId() >= challenge.fixOptions().size()) {
            throw badRequest("fixId must be a valid fix option index.");
        }

        int hintsUsed = request.hintsUsed() == null ? 0 : request.hintsUsed();
        int attempts = request.attempts() == null ? 1 : request.attempts();
        String player = playerKey(request.player());
        PlayerProgress progress = players.computeIfAbsent(player, key -> new PlayerProgress());

        boolean lineCorrect = request.buggyLine() == challenge.buggyLine();
        boolean fixCorrect = request.fixId() == challenge.correctFix();

        if (!lineCorrect || !fixCorrect) {
            String message;
            if (!lineCorrect) {
                message = "Line " + (request.buggyLine() + 1)
                        + " is not the line that needs to change. Read the code again - check loop bounds, types and method calls.";
            } else {
                message = "Good eye - line " + (challenge.buggyLine() + 1)
                        + " is the line that needs to change. That replacement still has a flaw, so try a different fix.";
            }
            return new DebugAttemptResult(
                    false, lineCorrect, fixCorrect, 0, false,
                    progress.getPoints(), message, null, null
            );
        }

        int earned = calculatePoints(challenge, hintsUsed, attempts);
        SolveOutcome outcome = progress.recordSolve(challenge.id(), earned);

        String message = outcome.firstSolve()
                ? "Correct! You earned " + outcome.awarded() + " points."
                : "Correct! You already solved this challenge, so no extra points this time.";

        return new DebugAttemptResult(
                true, true, true,
                outcome.awarded(),
                outcome.firstSolve(),
                outcome.totalPoints(),
                message,
                challenge.explanation(),
                challenge.fixOptions().get(challenge.correctFix())
        );
    }

    /** Player totals shown in the sidebar. */
    @GetMapping("/profile")
    public Map<String, Object> getProfile(
            @RequestParam(required = false) String player) {
        String key = playerKey(player);
        PlayerProgress progress = players.get(key);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("player", key);
        body.put("points", progress == null ? 0 : progress.getPoints());
        body.put("solvedCount", progress == null ? 0 : progress.solvedCount());
        body.put("solvedIds", progress == null ? List.of() : progress.solvedIds());
        return body;
    }

    /** Top ten players ordered by points, then name. */
    @GetMapping("/leaderboard")
    public List<LeaderboardEntry> getLeaderboard() {
        List<LeaderboardEntry> entries = new ArrayList<>();
        for (Map.Entry<String, PlayerProgress> entry : players.entrySet()) {
            entries.add(entry.getValue().toEntry(entry.getKey()));
        }
        entries.sort((a, b) -> {
            int byPoints = Integer.compare(b.points(), a.points());
            return byPoints != 0 ? byPoints : a.player().compareToIgnoreCase(b.player());
        });
        if (entries.size() > 10) {
            return new ArrayList<>(entries.subList(0, 10));
        }
        return entries;
    }

    // ---------------------------------------------------------------------
    // Helpers
    // ---------------------------------------------------------------------

    /**
     * Points shrink with every hint and wrong attempt but never go below minPoints:
     * base - 5*hints - 10*(attempts - 1).
     */
    private int calculatePoints(DebugChallenge challenge, int hintsUsed, int attempts) {
        int hints = Math.max(0, Math.min(10, hintsUsed));
        int tries = Math.max(1, Math.min(100, attempts));
        int raw = challenge.basePoints() - hints * HINT_PENALTY - (tries - 1) * ATTEMPT_PENALTY;
        return Math.max(challenge.minPoints(), raw);
    }

    private DebugChallengeView toView(DebugChallenge challenge, boolean solved) {
        return new DebugChallengeView(
                challenge.id(),
                challenge.title(),
                challenge.concept(),
                challenge.difficulty(),
                challenge.basePoints(),
                challenge.minPoints(),
                challenge.buggyCode(),
                challenge.fixOptions(),
                challenge.hint(),
                solved
        );
    }

    private DebugChallenge findChallenge(int id) {
        for (DebugChallenge challenge : challenges) {
            if (challenge.id() == id) {
                return challenge;
            }
        }
        return null;
    }

    /** Trims the name, removes control characters, caps it at 24 characters and falls back to Guest. */
    private String playerKey(String raw) {
        if (raw == null) {
            return DEFAULT_PLAYER;
        }
        StringBuilder clean = new StringBuilder();
        for (char c : raw.trim().toCharArray()) {
            if (!Character.isISOControl(c)) {
                clean.append(c);
            }
        }
        String name = clean.toString().trim();
        if (name.isEmpty()) {
            return DEFAULT_PLAYER;
        }
        return name.length() > 24 ? name.substring(0, 24) : name;
    }

    private ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }

    private ResponseStatusException notFound(String message) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, message);
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ApiError> handleStatusException(ResponseStatusException exception) {
        return ResponseEntity.status(exception.getStatusCode())
                .body(new ApiError(exception.getReason()));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiError> handleMalformedRequest() {
        return ResponseEntity.badRequest()
                .body(new ApiError("Request body is missing or invalid."));
    }

    /** Result of atomically awarding (or not) points for a solved challenge. */
    private record SolveOutcome(boolean firstSolve, int awarded, int totalPoints) {
    }

    /**
     * In-memory progress for one player. Methods are synchronized because
     * several browser requests could arrive at the same time.
     */
    private static final class PlayerProgress {

        private int points;
        private final Set<Integer> solved = new HashSet<>();

        synchronized int getPoints() {
            return points;
        }

        synchronized boolean isSolved(int challengeId) {
            return solved.contains(challengeId);
        }

        synchronized int solvedCount() {
            return solved.size();
        }

        synchronized List<Integer> solvedIds() {
            return new ArrayList<>(solved);
        }

        synchronized SolveOutcome recordSolve(int challengeId, int earnedPoints) {
            if (solved.contains(challengeId)) {
                return new SolveOutcome(false, 0, points);
            }
            solved.add(challengeId);
            points += earnedPoints;
            return new SolveOutcome(true, earnedPoints, points);
        }

        synchronized LeaderboardEntry toEntry(String player) {
            return new LeaderboardEntry(player, points, solved.size());
        }
    }
}
