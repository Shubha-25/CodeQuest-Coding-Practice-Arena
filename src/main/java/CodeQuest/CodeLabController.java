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
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.List;

/**
 * Code Lab - the integrated Java compiler and execution engine.
 *
 * <p>Players write real Java programs in a built-in code editor, run them with
 * custom standard input, and submit them against visible sample tests plus
 * multiple hidden test cases.</p>
 *
 * GET  /api/code/problems          -> list of practice problems (no hidden tests)
 * GET  /api/code/problems/{id}     -> one problem (no hidden tests)
 * POST /api/code/run               -> compile + run with custom input (stdout/stderr/time/memory)
 * POST /api/code/submit            -> run all sample + hidden test cases
 */
@RestController
@RequestMapping("/api/code")
public class CodeLabController {

    private final JavaExecutionService executionService;
    private final List<Problem> problems = new ArrayList<>();

    public CodeLabController(JavaExecutionService executionService) {
        this.executionService = executionService;
        loadProblems();
    }

    // ---------------------------------------------------------------------
    // Problem bank
    // ---------------------------------------------------------------------

    private void loadProblems() {
        problems.add(new Problem(
                1, "Sum of array elements", "Arrays", "Easy",
                "Read an integer n, then read n integers from standard input, and print their sum.",
                "Input: an integer n on the first line, followed by n integers.\nOutput: one integer - the sum of the n numbers.",
                """
                import java.util.Scanner;

                public class Main {
                    public static void main(String[] args) {
                        Scanner sc = new Scanner(System.in);
                        int n = sc.nextInt();
                        int[] arr = new int[n];
                        for (int i = 0; i < n; i++) {
                            arr[i] = sc.nextInt();
                        }
                        // TODO: compute and print the sum of all elements in arr
                        System.out.println(0);
                    }
                }
                """,
                "5\n1 2 3 4 5", "15",
                List.of(
                        new TestCase("5\n1 2 3 4 5", "15", false, "Sample test"),
                        new TestCase("4\n-1 0 7 2", "8", true, "Hidden test 1"),
                        new TestCase("1\n42", "42", true, "Hidden test 2"),
                        new TestCase("6\n10 20 30 40 50 60", "210", true, "Hidden test 3")
                )
        ));

        problems.add(new Problem(
                2, "Reverse a string", "Strings", "Easy",
                "Read one line of text and print it reversed.",
                "Input: a single line of text (may contain spaces).\nOutput: the same text in reverse order.",
                """
                import java.util.Scanner;

                public class Main {
                    public static void main(String[] args) {
                        Scanner sc = new Scanner(System.in);
                        String line = sc.nextLine();
                        // TODO: print line reversed (for example "Java" -> "avaJ")
                        System.out.println(line);
                    }
                }
                """,
                "CodeQuest", "tseuQedoC",
                List.of(
                        new TestCase("CodeQuest", "tseuQedoC", false, "Sample test"),
                        new TestCase("java", "avaj", true, "Hidden test 1"),
                        new TestCase("a", "a", true, "Hidden test 2"),
                        new TestCase("Hello World", "dlroW olleH", true, "Hidden test 3")
                )
        ));

        problems.add(new Problem(
                3, "Factorial with recursion", "Recursion", "Medium",
                "Read an integer n (0 <= n <= 12) and print n! (n factorial) using a recursive method.",
                "Recall: 0! = 1 and n! = n * (n - 1)!.\nInput: one integer n.\nOutput: n! as a number.",
                """
                import java.util.Scanner;

                public class Main {
                    static long factorial(int n) {
                        // TODO: base case n <= 1 -> return 1
                        // TODO: recursive step -> return n * factorial(n - 1)
                        return 0;
                    }

                    public static void main(String[] args) {
                        Scanner sc = new Scanner(System.in);
                        int n = sc.nextInt();
                        System.out.println(factorial(n));
                    }
                }
                """,
                "5", "120",
                List.of(
                        new TestCase("5", "120", false, "Sample test"),
                        new TestCase("0", "1", true, "Hidden test 1"),
                        new TestCase("1", "1", true, "Hidden test 2"),
                        new TestCase("10", "3628800", true, "Hidden test 3"),
                        new TestCase("12", "479001600", true, "Hidden test 4")
                )
        ));

        problems.add(new Problem(
                4, "Fibonacci with memoization", "Dynamic Programming", "Medium",
                "Read an integer n (0 <= n <= 50) and print the n-th Fibonacci number, where F(0) = 0, F(1) = 1 and F(n) = F(n - 1) + F(n - 2). Use memoization so large inputs stay fast.",
                "Input: one integer n.\nOutput: the n-th Fibonacci number (use long).",
                """
                import java.util.Scanner;

                public class Main {
                    static long[] memo = new long[51];

                    static long fib(int n) {
                        if (n <= 1) return n;
                        if (memo[n] != 0) return memo[n];
                        // TODO: compute fib(n - 1) + fib(n - 2), store it in memo[n] and return it
                        return 0;
                    }

                    public static void main(String[] args) {
                        Scanner sc = new Scanner(System.in);
                        int n = sc.nextInt();
                        System.out.println(fib(n));
                    }
                }
                """,
                "10", "55",
                List.of(
                        new TestCase("10", "55", false, "Sample test"),
                        new TestCase("0", "0", true, "Hidden test 1"),
                        new TestCase("1", "1", true, "Hidden test 2"),
                        new TestCase("30", "832040", true, "Hidden test 3"),
                        new TestCase("50", "12586269025", true, "Hidden test 4")
                )
        ));
    }

    // ---------------------------------------------------------------------
    // Endpoints
    // ---------------------------------------------------------------------

    @GetMapping("/problems")
    public List<ProblemView> listProblems() {
        return problems.stream().map(Problem::toView).toList();
    }

    @GetMapping("/problems/{id}")
    public ProblemView getProblem(@PathVariable int id) {
        return findProblem(id).toView();
    }

    @PostMapping("/run")
    public JavaExecutionService.ExecutionResult run(@RequestBody CodeRunRequest request) {
        if (request == null || request.code() == null || request.code().isBlank()) {
            throw badRequest("code is required.");
        }
        return executionService.execute(request.code(), request.stdin() == null ? "" : request.stdin(),
                JavaExecutionService.DEFAULT_TIMEOUT_MS);
    }

    @PostMapping("/submit")
    public SubmitResult submit(@RequestBody CodeSubmitRequest request) {
        if (request == null || request.problemId() == null) {
            throw badRequest("problemId is required.");
        }
        if (request.code() == null || request.code().isBlank()) {
            throw badRequest("code is required.");
        }
        Problem problem = findProblem(request.problemId());

        JavaExecutionService.Compilation compilation = executionService.compile(request.code());
        if (!compilation.ok()) {
            return new SubmitResult(false, compilation.blocked(), compilation.errors(),
                    false, 0, problem.tests().size(), List.of(), 0, 0,
                    "Fix the compilation errors, then submit again.");
        }

        List<TestCaseResult> results = new ArrayList<>();
        int passed = 0;
        long totalTime = 0;
        long peakMemory = 0;
        long overallStart = System.currentTimeMillis();
        boolean budgetExceeded = false;

        try {
            for (TestCase test : problem.tests()) {
                if (System.currentTimeMillis() - overallStart > 20_000) {
                    budgetExceeded = true;
                    results.add(new TestCaseResult(
                            test.name(), test.hidden(), false, "Not run (time limit exceeded)",
                            test.hidden() ? null : test.input(),
                            test.hidden() ? null : test.expected(),
                            null, 0, 0));
                    continue;
                }
                JavaExecutionService.ExecutionResult run = executionService.execute(
                        request.code(), test.input(), 4_000);
                long timeMs = run.timeMs();
                long memoryKb = run.memoryKb();
                totalTime += timeMs;
                peakMemory = Math.max(peakMemory, memoryKb);

                boolean crashed = !run.compiled() || run.timedOut()
                        || (run.exitCode() != null && run.exitCode() != 0);
                boolean passedTest = !crashed && normalize(run.stdout()).equals(normalize(test.expected()));
                if (passedTest) {
                    passed++;
                }
                String status;
                if (passedTest) {
                    status = "Passed";
                } else if (!run.compiled()) {
                    status = "Compilation error";
                } else if (run.timedOut()) {
                    status = "Time limit exceeded";
                } else if (run.exitCode() != null && run.exitCode() != 0) {
                    status = "Runtime error";
                } else {
                    status = "Wrong answer";
                }

                results.add(new TestCaseResult(
                        test.name(), test.hidden(), passedTest, status,
                        test.hidden() ? null : test.input(),
                        test.hidden() ? null : test.expected(),
                        test.hidden() ? null : limit(run.stdout()),
                        test.hidden() ? null : limit(run.stderr()),
                        timeMs,
                        memoryKb,
                        test.hidden() ? null : run.stderr().isBlank() ? null : limit(run.stderr())
                ));
            }
        } finally {
            if (compilation.directory() != null) {
                // ExecutionResult.execute() cleans up per test run; compilation dir itself was
                // created only for class detection. Remove any leftover directory.
                deleteDirectoryQuietly(compilation.directory());
            }
        }

        long elapsed = System.currentTimeMillis() - overallStart;
        boolean allPassed = passed == problem.tests().size();
        String feedback = allPassed
                ? "All " + problem.tests().size() + " tests passed in " + elapsed + " ms."
                : passed + " of " + problem.tests().size() + " tests passed"
                + (budgetExceeded ? " (stopped early: overall time budget exceeded)" : "") + ".";

        return new SubmitResult(true, false, List.of(), allPassed, passed, problem.tests().size(),
                results, elapsed, peakMemory, feedback);
    }

    /** Normalises output: trims each line's trailing spaces and overall blank edges. */
    static String normalize(String output) {
        if (output == null) {
            return "";
        }
        String unified = output.replace("\r\n", "\n").replace('\r', '\n');
        StringBuilder builder = new StringBuilder();
        for (String line : unified.split("\n", -1)) {
            builder.append(line.replaceAll("[ \\t]+$", "")).append('\n');
        }
        return builder.toString().strip();
    }

    private static String limit(String value) {
        if (value == null) {
            return null;
        }
        return value.length() > 2_000 ? value.substring(0, 2_000) + "\n...[truncated]" : value;
    }

    private Problem findProblem(int id) {
        for (Problem problem : problems) {
            if (problem.id() == id) {
                return problem;
            }
        }
        throw notFound("Problem " + id + " does not exist.");
    }

    private static void deleteDirectoryQuietly(java.nio.file.Path directory) {
        try (var walk = java.nio.file.Files.walk(directory)) {
            walk.sorted(java.util.Comparator.reverseOrder()).forEach(path -> {
                try {
                    java.nio.file.Files.deleteIfExists(path);
                } catch (java.io.IOException ignored) {
                    // best effort
                }
            });
        } catch (java.io.IOException ignored) {
            // best effort
        }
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
    // Internal model and API records
    // ---------------------------------------------------------------------

    private record Problem(
            int id, String title, String topic, String difficulty,
            String description, String inputFormat, String starterCode,
            String sampleInput, String sampleOutput, List<TestCase> tests
    ) {
        ProblemView toView() {
            int hidden = (int) tests.stream().filter(TestCase::hidden).count();
            return new ProblemView(id, title, topic, difficulty, description, inputFormat,
                    starterCode, sampleInput, sampleOutput, tests.size(), hidden);
        }
    }

    private record TestCase(String input, String expected, boolean hidden, String name) {
    }

    public record ProblemView(
            int id, String title, String topic, String difficulty,
            String description, String inputFormat, String starterCode,
            String sampleInput, String sampleOutput, int testCount, int hiddenTestCount
    ) {
    }

    public record CodeRunRequest(String code, String stdin) {
    }

    public record CodeSubmitRequest(Integer problemId, String code) {
    }

    public record TestCaseResult(
            String name, boolean hidden, boolean passed, String status,
            String input, String expected, String actual, String runtimeError,
            long timeMs, long memoryKb
    ) {
        // Convenience constructor used for "not run" entries.
        TestCaseResult(String name, boolean hidden, boolean passed, String status,
                       String input, String expected, String actual, long timeMs, long memoryKb) {
            this(name, hidden, passed, status, input, expected, actual, null, timeMs, memoryKb);
        }
    }

    public record SubmitResult(
            boolean compiled, boolean blocked, List<String> compileErrors,
            boolean allPassed, int passed, int total, List<TestCaseResult> cases,
            long totalTimeMs, long peakMemoryKb, String feedback
    ) {
    }
}
