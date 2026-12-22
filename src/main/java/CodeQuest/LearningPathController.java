package CodeQuest;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Personalized Learning Path.
 *
 * <p>The platform tracks how each player performs per Java topic (Arrays, Strings,
 * Recursion, Dynamic Programming). Every attempt updates a per-topic proficiency
 * score (an exponential moving average between 0 and 100). The weakest topics are
 * surfaced as weak areas and suitable challenges - matched to the player's current
 * proficiency level - are recommended next.</p>
 *
 * GET  /api/learning-path?player=      -> proficiency per topic, weak areas, recommendations
 * POST /api/learning-path/attempt       -> submit an answer, updates proficiency and recommendations
 */
@RestController
@RequestMapping("/api/learning-path")
public class LearningPathController {

    private static final double LEARNING_RATE = 0.35;

    private static final List<TopicInfo> TOPICS = List.of(
            new TopicInfo("Arrays", "Arrays hold a fixed number of values of the same type. Practise reading and updating elements with index loops and remember that indices start at 0."),
            new TopicInfo("Strings", "Strings are immutable text objects. Focus on the String API (length, substring, equals, concat) and the difference between == and equals()."),
            new TopicInfo("Recursion", "A recursive method calls itself with a smaller problem and needs a base case. Trace the call stack on paper before coding."),
            new TopicInfo("Dynamic Programming", "Dynamic programming stores answers to overlapping subproblems (memoization) so no subproblem is solved twice.")
    );

    private final List<Challenge> challenges = new ArrayList<>();
    private final Map<String, PlayerLearning> players = new ConcurrentHashMap<>();

    public LearningPathController() {
        loadChallenges();
    }

    private void loadChallenges() {
        add(new Challenge(1, "Arrays", "Easy", "Array indexing",
                "Given int[] a = {5, 8, 2, 9}; which expression gives the value 2?",
                List.of("a[1]", "a[2]", "a[3]", "a[0]"), 1,
                "The third element is 2, and array indices start at 0, so a[2] is correct."));
        add(new Challenge(2, "Arrays", "Medium", "Loop over an array",
                "What is printed by for (int i = 0; i < a.length; i++) sum += a[i]; when a = {1, 2, 3} and sum starts at 0?",
                List.of("3", "5", "6", "0"), 2,
                "The loop visits every element exactly once: 1 + 2 + 3 = 6."));
        add(new Challenge(3, "Arrays", "Hard", "Array references",
                "After int[] a = {1, 2}; int[] b = a; b[0] = 9; what does System.out.println(a[0]); print?",
                List.of("1", "9", "0", "2"), 1,
                "Arrays are reference types, so b and a refer to the same array and the update to b[0] changes a[0]."));

        add(new Challenge(4, "Strings", "Easy", "String length",
                "What does \"Code\".length() return?",
                List.of("5", "3", "4", "Error"), 2,
                "length() returns the number of characters, so \"Code\" has length 4."));
        add(new Challenge(5, "Strings", "Medium", "Comparing Strings",
                "Which expression compares the text of two Strings correctly?",
                List.of("a == b", "a.equals(b)", "a.compare(b)", "a.charAt(b)"), 1,
                "equals() compares the characters inside the Strings; == only compares object references."));
        add(new Challenge(6, "Strings", "Hard", "String immutability",
                "With String s = \"Hello\"; s.concat(\"!\"); System.out.println(s); what is printed?",
                List.of("Hello!", "Hello", "!", "Hello!Hello"), 1,
                "Strings are immutable: concat returns a new String that is discarded, so s is still \"Hello\"."));

        add(new Challenge(7, "Recursion", "Easy", "Base case",
                "What is the base case of a recursive factorial method?",
                List.of("return n * fact(n - 1);", "if (n <= 1) return 1;", "fact(n - 1);", "for (int i = 1; i <= n; i++)"), 1,
                "The base case stops the recursion; for factorial, fact(0) and fact(1) are both 1."));
        add(new Challenge(8, "Recursion", "Medium", "Missing base case",
                "What happens when a recursive method has no base case?",
                List.of("StackOverflowError", "It returns 0", "IndexOutOfBoundsException", "The compiler always rejects it"), 0,
                "Each call adds a stack frame until the call stack is exhausted, which throws StackOverflowError."));
        add(new Challenge(9, "Recursion", "Hard", "Trace the call stack",
                "What does f(3) return for int f(int n) { return n == 0 ? 0 : n + f(n - 1); }?",
                List.of("3", "0", "6", "StackOverflowError"), 2,
                "f(3) = 3 + f(2) = 3 + 2 + f(1) = 3 + 2 + 1 + f(0) = 6."));

        add(new Challenge(10, "Dynamic Programming", "Easy", "Why DP matters",
                "Dynamic programming mainly avoids which problem?",
                List.of("Compile errors", "Recalculating the same overlapping subproblems", "Syntax errors", "Memory allocation"), 1,
                "DP reuses stored answers so overlapping subproblems are computed only once."));
        add(new Challenge(11, "Dynamic Programming", "Medium", "Memo table",
                "In a memoized Fibonacci method, what should the memo table store?",
                List.of("The recursion depth", "The already-computed value for each n", "The call stack", "The loop index"), 1,
                "memo[n] holds fib(n) so the next request for the same n returns instantly."));
        add(new Challenge(12, "Dynamic Programming", "Hard", "Choosing DP",
                "When is memoization useful?",
                List.of("When subproblems repeat", "When there are no subproblems", "Only when there are no loops", "Only for sorting arrays"), 0,
                "Memoization pays off when the same subproblems are reached many times, like in Fibonacci."));
    }

    private void add(Challenge challenge) {
        challenges.add(challenge);
    }

    // ---------------------------------------------------------------------
    // Endpoints
    // ---------------------------------------------------------------------

    @GetMapping
    public LearningPathView getPath(@RequestParam(required = false) String player) {
        return buildPath(playerKey(player));
    }

    @PostMapping("/attempt")
    public LearningAttemptResult attempt(@RequestBody LearningAttemptRequest request) {
        if (request == null || request.challengeId() == null || request.answerIndex() == null) {
            throw badRequest("challengeId and answerIndex are required.");
        }
        Challenge challenge = findChallenge(request.challengeId());
        if (challenge == null) {
            throw notFound("Challenge " + request.challengeId() + " does not exist.");
        }
        if (request.answerIndex() < 0 || request.answerIndex() >= challenge.options().size()) {
            throw badRequest("answerIndex must be a valid option index.");
        }
        String player = playerKey(request.player());
        boolean correct = request.answerIndex() == challenge.answer();

        PlayerLearning state = players.computeIfAbsent(player, key -> new PlayerLearning());
        int newProficiency;
        synchronized (state) {
            state.record(challenge.topic(), correct, challenge.id());
            newProficiency = state.proficiency(challenge.topic());
        }

        LearningPathView updated = buildPath(player);
        return new LearningAttemptResult(
                correct,
                challenge.answer(),
                challenge.explanation(),
                challenge.topic(),
                newProficiency,
                updated
        );
    }

    // ---------------------------------------------------------------------
    // Personalization logic
    // ---------------------------------------------------------------------

    private LearningPathView buildPath(String player) {
        PlayerLearning state = players.get(player);
        List<TopicView> topicViews = new ArrayList<>();
        for (TopicInfo info : TOPICS) {
            int attempts = state == null ? 0 : state.attempts(info.name());
            int correct = state == null ? 0 : state.correct(info.name());
            int proficiency = state == null ? 0 : state.proficiency(info.name());
            String status = statusFor(proficiency, attempts);
            topicViews.add(new TopicView(
                    info.name(), proficiency, attempts, correct, status, proficiency < 50,
                    info.tip(), levelFor(proficiency)
            ));
        }

        // Weakest topics first: lowest proficiency, then fewer attempts (less evidence).
        List<TopicView> ranked = new ArrayList<>(topicViews);
        ranked.sort(Comparator.comparingInt(TopicView::proficiency)
                .thenComparingInt(TopicView::attempts)
                .thenComparingInt(view -> topicOrder(view.topic())));

        List<String> weakAreas = new ArrayList<>();
        for (TopicView view : ranked) {
            if (view.proficiency() < 50) {
                weakAreas.add(view.topic());
            }
        }

        List<Recommendation> recommendations = new ArrayList<>();
        Set<Integer> recommendedIds = new HashSet<>();
        for (TopicView view : ranked) {
            Challenge next = pickChallenge(player, view.topic(), view.proficiency(), recommendedIds);
            if (next != null) {
                recommendations.add(toRecommendation(next));
                recommendedIds.add(next.id());
            }
        }
        // If every challenge for a topic was solved, still suggest a review challenge.
        if (recommendations.size() < 4) {
            for (TopicView view : ranked) {
                if (recommendations.size() >= 4) {
                    break;
                }
                for (Challenge challenge : challenges) {
                    if (challenge.topic().equals(view.topic()) && !recommendedIds.contains(challenge.id())) {
                        recommendations.add(toRecommendation(challenge));
                        recommendedIds.add(challenge.id());
                        break;
                    }
                }
            }
        }
        if (recommendations.size() > 4) {
            recommendations = new ArrayList<>(recommendations.subList(0, 4));
        }

        TopicView weakest = ranked.get(0);
        String nextFocus = weakest.attempts() == 0
                ? "Start with " + weakest.topic() + " - you have not practised it yet."
                : "Focus next on " + weakest.topic() + " (" + weakest.proficiency() + "% proficiency).";

        List<PathStep> steps = new ArrayList<>();
        for (int i = 0; i < ranked.size(); i++) {
            TopicView view = ranked.get(i);
            Challenge rec = i < recommendations.size() ? findChallenge(recommendations.get(i).id()) : null;
            steps.add(new PathStep(
                    i + 1,
                    view.topic(),
                    view.proficiency(),
                    view.status(),
                    view.tip(),
                    rec == null ? null : rec.title(),
                    rec == null ? null : rec.id()
            ));
        }

        return new LearningPathView(player, topicViews, weakAreas, weakest.topic(), nextFocus, steps, recommendations);
    }

    private Challenge pickChallenge(String player, String topic, int proficiency, Set<Integer> alreadyRecommended) {
        PlayerLearning state = players.get(player);
        String preferred = levelFor(proficiency);
        Challenge sameDifficulty = null;
        Challenge anyUnsolved = null;
        Challenge easiestSolved = null;
        for (Challenge challenge : challenges) {
            if (!challenge.topic().equals(topic) || alreadyRecommended.contains(challenge.id())) {
                continue;
            }
            boolean solved = state != null && state.isSolved(challenge.id());
            if (solved) {
                if (easiestSolved == null) {
                    easiestSolved = challenge;
                }
                continue;
            }
            if (anyUnsolved == null) {
                anyUnsolved = challenge;
            }
            if (challenge.difficulty().equals(preferred) && sameDifficulty == null) {
                sameDifficulty = challenge;
            }
        }
        if (sameDifficulty != null) {
            return sameDifficulty;
        }
        if (anyUnsolved != null) {
            return anyUnsolved;
        }
        return easiestSolved; // review suggestion when everything in this topic is solved
    }

    private Recommendation toRecommendation(Challenge challenge) {
        return new Recommendation(
                challenge.id(),
                challenge.topic(),
                challenge.difficulty(),
                challenge.title(),
                challenge.question(),
                challenge.options()
        );
    }

    private static String levelFor(int proficiency) {
        if (proficiency < 40) {
            return "Easy";
        }
        if (proficiency < 70) {
            return "Medium";
        }
        return "Hard";
    }

    private static String statusFor(int proficiency, int attempts) {
        if (attempts == 0) {
            return "Not started";
        }
        if (proficiency < 50) {
            return "Weak area";
        }
        if (proficiency < 75) {
            return "Developing";
        }
        return "Strong";
    }

    private static int topicOrder(String topic) {
        for (int i = 0; i < TOPICS.size(); i++) {
            if (TOPICS.get(i).name().equals(topic)) {
                return i;
            }
        }
        return TOPICS.size();
    }

    private Challenge findChallenge(int id) {
        for (Challenge challenge : challenges) {
            if (challenge.id() == id) {
                return challenge;
            }
        }
        return null;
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

    // ---------------------------------------------------------------------
    // Internal model
    // ---------------------------------------------------------------------

    private record TopicInfo(String name, String tip) {
    }

    private record Challenge(
            int id,
            String topic,
            String difficulty,
            String title,
            String question,
            List<String> options,
            int answer,
            String explanation
    ) {
    }

    private static final class PlayerLearning {
        private final Map<String, int[]> stats = new LinkedHashMap<>(); // topic -> {attempts, correct, proficiency}
        private final Set<Integer> solved = new HashSet<>();

        synchronized void record(String topic, boolean correct, int challengeId) {
            int[] stat = stats.computeIfAbsent(topic, key -> new int[]{0, 0, 0});
            stat[0]++;
            if (correct) {
                stat[1]++;
                solved.add(challengeId);
            }
            int target = correct ? 100 : 0;
            int updated = (int) Math.round(stat[2] + LEARNING_RATE * (target - stat[2]));
            stat[2] = Math.max(0, Math.min(100, updated));
        }

        synchronized int attempts(String topic) {
            int[] stat = stats.get(topic);
            return stat == null ? 0 : stat[0];
        }

        synchronized int correct(String topic) {
            int[] stat = stats.get(topic);
            return stat == null ? 0 : stat[1];
        }

        synchronized int proficiency(String topic) {
            int[] stat = stats.get(topic);
            return stat == null ? 0 : stat[2];
        }

        synchronized boolean isSolved(int challengeId) {
            return solved.contains(challengeId);
        }
    }

    // ---------------------------------------------------------------------
    // Request / response records
    // ---------------------------------------------------------------------

    public record LearningAttemptRequest(String player, Integer challengeId, Integer answerIndex) {
    }

    public record TopicView(
            String topic,
            int proficiency,
            int attempts,
            int correct,
            String status,
            boolean weak,
            String tip,
            String recommendedLevel
    ) {
    }

    public record Recommendation(
            int id,
            String topic,
            String difficulty,
            String title,
            String question,
            List<String> options
    ) {
    }

    public record PathStep(
            int order,
            String topic,
            int proficiency,
            String status,
            String tip,
            String challengeTitle,
            Integer challengeId
    ) {
    }

    public record LearningPathView(
            String player,
            List<TopicView> topics,
            List<String> weakAreas,
            String weakestTopic,
            String nextFocus,
            List<PathStep> path,
            List<Recommendation> recommendations
    ) {
    }

    public record LearningAttemptResult(
            boolean correct,
            int correctIndex,
            String explanation,
            String topic,
            int topicProficiency,
            LearningPathView path
    ) {
    }
}
