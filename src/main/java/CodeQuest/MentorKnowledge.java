package CodeQuest;

import java.util.List;

/**
 * The AI Coding Mentor's built-in Java knowledge base:
 *  - topics: explanations, examples, tips and hint templates for Java concepts
 *  - errorRules: explanations for common compiler errors and runtime exceptions
 *
 * All content is written by hand for teaching and lives on the server,
 * so the mentor works offline without any external AI service or API key.
 */
public final class MentorKnowledge {

    private MentorKnowledge() {
    }

    public static List<MentorTopic> topics() {
        return List.of(
                new MentorTopic(
                        "Variables & data types",
                        List.of("variable", "data type", "datatype", "int", "double", "boolean", "char",
                                "long", "float", "primitive", "declare", "declaration", "types of data"),
                        "A variable is a named box in memory that stores one value. In Java every variable has a fixed data type, so the compiler knows what it can hold. The 8 primitive types are byte, short, int, long, float, double, boolean and char. String is a class used for text, and var lets the compiler infer the type from the initial value.",
                        """
                        int age = 20;            // whole number
                        double price = 19.99;    // decimal number
                        boolean passed = true;   // true or false
                        char grade = 'A';        // single character in single quotes
                        String name = "Sara";    // text in double quotes""",
                        "int is for whole numbers and double is for decimals; assigning a double to an int needs an explicit cast because decimals would be lost.",
                        "Look at the type each variable is declared with and ask: what kind of value (whole number, decimal, true/false, text) is actually stored here?",
                        List.of("What is the difference between int and double?", "What does String mean?")),

                new MentorTopic(
                        "Operators & expressions",
                        List.of("operator", "arithmetic", "precedence", "modulus", "modulo", "++", "--",
                                "increment", "decrement", "comparison", "logical", "&&", "||", "ternary",
                                "expression", "plus", "minus", "multiply", "divide"),
                        "Operators combine values into expressions. Arithmetic operators are + - * / % (remainder). Comparison operators (==, !=, <, >, <=, >=) produce a boolean, and logical operators (&&, ||, !) combine booleans. Java follows normal precedence (* / % before + -), and integer division truncates: 7 / 2 is 3, while 7 / 2.0 is 3.5.",
                        """
                        int total = 7 / 2;          // 3 - both sides are ints
                        double half = 7 / 2.0;      // 3.5 - one side is a double
                        int rest = 10 % 3;          // 1 - remainder after division
                        boolean ok = total > 2 && rest == 1; // true""",
                        "If both sides of / are integers, the result is an integer. Add .0 or a cast to get decimals.",
                        "Check what type each operand has and whether the operator is doing integer or decimal arithmetic.",
                        List.of("What does the modulus operator do?", "Why does integer division lose decimals?")),

                new MentorTopic(
                        "Type casting & conversions",
                        List.of("cast", "casting", "conversion", "convert", "typecast", "(int)", "(double)",
                                "implicit", "explicit", "narrowing", "widening", "parseint", "parse"),
                        "Casting converts a value from one type to another. Widening (int to double) happens automatically. Narrowing (double to int) must be explicit and truncates the decimals: (int) 3.9 gives 3. To convert text to a number use Integer.parseInt(text) or Double.parseDouble(text). To turn a number into text use String.valueOf(n) or \"\" + n.",
                        """
                        double d = 3.9;
                        int n = (int) d;                 // 3 - decimals are cut off
                        double widened = n;              // automatic widening
                        int parsed = Integer.parseInt("42");
                        String text = String.valueOf(parsed);""",
                        "An explicit cast (int) does not round - it cuts off the decimals. Use Math.round() when you want rounding.",
                        "Ask which value changes type in this line and whether information (like decimals) can be lost by the conversion.",
                        List.of("How do I convert a String to an int?", "What does (int) do to a double?")),

                new MentorTopic(
                        "Strings & equals",
                        List.of("string", "equals", "text", "substring", "length", "charat", "concat",
                                "split", "trim", "uppercase", "lowercase", "immutable", "compare text"),
                        "String holds text and is immutable: methods like toUpperCase() return a new String instead of changing the old one. Never compare text with == (that compares object references); always use .equals() or .equalsIgnoreCase(). Useful methods: length(), charAt(i), substring(a, b), contains(s), indexOf(s), trim(), split(regex), toUpperCase().",
                        """
                        String a = "java";
                        String b = "java";
                        boolean sameText = a.equals(b);      // true - compares characters
                        boolean wrong = (a == b);            // reference comparison - avoid
                        boolean ignoreCase = a.equalsIgnoreCase("JAVA"); // true
                        int len = a.length();                // 4
                        char first = a.charAt(0);            // 'j'""",
                        "Always use .equals() for text comparisons; indexOf() returns -1 when the text is not found, and length is a method (length()) on Strings but a field (length) on arrays.",
                        "Is this line comparing text content or object references? Which String method matches the goal?",
                        List.of("Why does == not compare Strings correctly?", "What is String immutability?")),

                new MentorTopic(
                        "Arrays",
                        List.of("array", "arrays", "length", "index", "out of bounds", "arrayindexoutofbounds",
                                "zero indexed", "new int", "elements"),
                        "An array stores a fixed number of values of the same type. Indices start at 0, so the last valid index is length - 1 and the loop condition must be i < arr.length (never <=). Arrays are declared with a type plus [] and created with new or a literal. A simple for loop is the standard way to walk through all elements.",
                        """
                        int[] numbers = new int[3];           // three slots, filled with 0
                        int[] scores = {10, 20, 30};          // literal with values
                        for (int i = 0; i < scores.length; i++) {
                            System.out.println(scores[i]);    // uses index i
                        }
                        scores[1] = 25;                       // change one element""",
                        "Off-by-one mistakes are the most common array bug: valid indices are 0 to length - 1, so use < in the condition, not <=.",
                        "Check the range of the loop variable against the array's length: is every index guaranteed to be between 0 and length - 1?",
                        List.of("Why does an index start at 0?", "What causes ArrayIndexOutOfBoundsException?")),

                new MentorTopic(
                        "Conditionals (if / switch)",
                        List.of("if", "else", "condition", "switch", "case", "ternary", "branch", "decision",
                                "conditionals", "is true", "comparison"),
                        "An if statement runs a block only when its condition is true; else handles the other case. Conditions must be boolean expressions built with comparisons and && / || / !. Write == for comparison and = only for assignment. A switch compares one value against several case labels and needs break (or arrow syntax) to stop fall-through.",
                        """
                        if (score >= 50) {
                            System.out.println("Pass");
                        } else {
                            System.out.println("Fail");
                        }

                        switch (day) {
                            case 1:
                                System.out.println("Monday");
                                break;
                            default:
                                System.out.println("Other day");
                        }""",
                        "Use .equals() instead of == when the condition compares Strings, and use else-if for mutually exclusive cases.",
                        "Which branch runs for a given value, and does the condition test the value with the right comparison operator?",
                        List.of("What is the difference between == and equals?", "How does switch fall-through work?")),

                new MentorTopic(
                        "Loops",
                        List.of("loop", "for", "while", "do-while", "do while", "iteration", "iterate",
                                "infinite loop", "repeat", "enhanced for", "for-each", "break", "continue"),
                        "Loops repeat a block. A for loop has setup, condition and update in one line and is best when the number of repetitions is known. An enhanced for loop (for (int x : list)) visits every element of an array or collection. A while loop checks its condition before each pass, and a do-while loop always runs at least once. Make sure the condition eventually becomes false to avoid an infinite loop.",
                        """
                        for (int i = 1; i <= 5; i++) {       // runs 5 times
                            System.out.println(i);
                        }

                        int[] nums = {2, 4, 6};
                        for (int n : nums) {                  // visits each element
                            System.out.println(n);
                        }

                        int countdown = 3;
                        while (countdown > 0) {               // checks before the block
                            countdown--;
                        }""",
                        "Check three things in a loop: where the counter starts, the condition (< or <=), and whether the counter actually changes each pass.",
                        "Trace the loop variable: what value does it have on the first pass, and does the update move it toward making the condition false?",
                        List.of("When should I use for instead of while?", "What causes an infinite loop?")),

                new MentorTopic(
                        "Methods & parameters",
                        List.of("method", "function", "parameter", "argument", "return", "void", "call",
                                "overload", "overloading", "static", "pass by value", "signature"),
                        "A method is a reusable named block of code. Its signature gives the name, parameter types and return type; void means it returns nothing. Parameters are the inputs declared by the method, and arguments are the values passed at the call site. Java passes arguments by value: the method receives copies of primitives (and copies of references for objects), so reassigning a parameter inside a method does not change the caller's variable.",
                        """
                        public static int add(int a, int b) {   // two parameters, returns int
                            return a + b;
                        }

                        public static void greet(String name) { // void - returns nothing
                            System.out.println("Hello " + name);
                        }

                        int sum = add(3, 4);                    // call with arguments
                        greet("Maya");""",
                        "The return type and the value in the return statement must match; every non-void method needs a return on every possible path.",
                        "Look at the method's return type and what it returns: do they agree, and is the result of the calculation actually returned?",
                        List.of("What is the difference between a parameter and an argument?", "Why does changing a parameter not change the caller's variable?")),

                new MentorTopic(
                        "Classes, objects & constructors",
                        List.of("class", "object", "constructor", "new", "instance", "field", "attribute",
                                "this", "getter", "setter", "oop", "encapsulation", "inheritance", "extends",
                                "polymorphism", "abstract", "interface"),
                        "A class is a blueprint that groups fields (data) and methods (behavior). An object is one instance of a class created with new. A constructor has the same name as the class and no return type; it initializes the fields. this refers to the current object. Inheritance (extends) lets a subclass reuse a superclass, and overriding lets it provide its own version of a method, which enables polymorphism.",
                        """
                        public class Student {
                            private String name;
                            private int grade;

                            public Student(String name, int grade) { // constructor
                                this.name = name;
                                this.grade = grade;
                            }

                            public String getName() {
                                return name;
                            }
                        }

                        Student s = new Student("Ali", 90); // creates an object""",
                        "Keep fields private and expose behavior through methods; a constructor must set every field the object needs.",
                        "Identify the class and the object: which constructor runs, and which fields does it initialize?",
                        List.of("What is the difference between a class and an object?", "What does this mean in Java?")),

                new MentorTopic(
                        "Collections (List, Set, Map, Queue)",
                        List.of("collection", "collections", "list", "set", "map", "queue", "arraylist",
                                "hashmap", "hashset", "linkedlist", "treemap", "add", "put", "list.of",
                                "unmodifiable", "null key"),
                        "The Collections Framework stores groups of objects. List keeps order and allows duplicates (ArrayList), Set keeps unique elements (HashSet, TreeSet sorted), Map stores key to value pairs (HashMap, TreeMap sorted by key), and Queue / Deque handle first-in-first-out or both-ends work. List.of(...), Set.of(...) and Map.of(...) create unmodifiable collections, so wrap them in new ArrayList<>(...) before adding or removing. HashMap allows one null key but does not keep insertion order; TreeMap and TreeSet reject null keys.",
                        """
                        List<String> names = new ArrayList<>();
                        names.add("Ali");           // ArrayList is modifiable
                        names.add("Sara");

                        Set<Integer> ids = new HashSet<>();   // no duplicates
                        ids.add(1);

                        Map<String, Integer> ages = new HashMap<>();
                        ages.put("Ali", 20);        // key to value
                        int aliAge = ages.get("Ali");

                        List<Integer> fixed = List.of(1, 2, 3); // unmodifiable!
                        List<Integer> editable = new ArrayList<>(fixed); // fix
                        editable.add(4);""",
                        "Pick the collection by what it must guarantee: order and duplicates (List), uniqueness (Set), key lookup (Map), or waiting line (Queue).",
                        "Does the collection type being used support the operation being called on it, and what does that collection guarantee about order and duplicates?",
                        List.of("What is the difference between a List and a Set?", "Why does List.of throw an error when I call add?")),

                new MentorTopic(
                        "Streams, lambdas & functional interfaces",
                        List.of("stream", "lambda", "functional interface", "filter", "map", "collect",
                                "predicate", "consumed", "stream api", "foreach", "reduce", "count"),
                        "The Stream API processes collections with a pipeline: a source (.stream()), zero or more intermediate operations (filter, map, sorted) and one terminal operation (collect, count, reduce, forEach). Intermediate operations are lazy. Lambdas (n -> n > 10) implement functional interfaces like Predicate, Function and Consumer. A Stream can be consumed only once - a second terminal operation throws IllegalStateException, so store the result or start a new stream from the collection.",
                        """
                        List<Integer> prices = List.of(40, 120, 70, 200);

                        List<Integer> expensive = prices.stream()
                                .filter(p -> p > 100)      // keeps 120 and 200
                                .collect(Collectors.toList());

                        long count = prices.stream().count(); // one terminal operation""",
                        "A stream pipeline needs exactly one terminal operation; calling two (like filter then count twice on the same stream) fails.",
                        "Is this same stream value reused after a terminal operation? Where should a fresh .stream() call go?",
                        List.of("What is a lambda expression?", "Why can a Stream only be used once?")),

                new MentorTopic(
                        "Exceptions",
                        List.of("exception", "try", "catch", "finally", "throw", "throws", "checked",
                                "unchecked", "nullpointer", "numberformat", "arithmeticexception", "error handling"),
                        "An exception is an object that signals something went wrong. Checked exceptions (IOException, SQLException) must be caught or declared with throws; unchecked exceptions (NullPointerException, ArithmeticException, ArrayIndexOutOfBoundsException, NumberFormatException) happen at runtime. Wrap risky code in try and handle failures in catch; finally always runs. throw raises an exception yourself.",
                        """
                        try {
                            int result = 10 / divisor;
                            System.out.println(result);
                        } catch (ArithmeticException e) {
                            System.out.println("Cannot divide by zero: " + e.getMessage());
                        }

                        try {
                            int n = Integer.parseInt(text);
                        } catch (NumberFormatException e) {
                            System.out.println("Not a number");
                        }""",
                        "Prevent exceptions where you can (check the divisor, check for null) and use catch to handle the cases you cannot prevent.",
                        "What condition makes this line throw an exception, and which check (null, zero, bounds, number format) would prevent it?",
                        List.of("What is the difference between checked and unchecked exceptions?", "How do try and catch work?")),

                new MentorTopic(
                        "Concurrency & threads",
                        List.of("thread", "concurrency", "concurrent", "synchronized", "synchronization",
                                "race condition", "deadlock", "executor", "parallel", "atomic", "shared data",
                                "volatile"),
                        "A thread is an independent path of execution. When several threads read and change shared variables, the result can be a race condition because steps interleave. synchronized makes a block or method run for only one thread at a time by locking an object; the modern API is java.util.concurrent (ExecutorService, AtomicInteger, ConcurrentHashMap, Locks) instead of raw Thread classes. Deadlock happens when two threads each hold a lock the other one waits for.",
                        """
                        private int count = 0;

                        public synchronized void increment() { // one thread at a time
                            count++;
                        }

                        // Modern approach
                        AtomicInteger safe = new AtomicInteger(0);
                        safe.incrementAndGet();""",
                        "If two threads update the same counter, protect every access with the same lock or use an atomic/concurrent class.",
                        "Which variable is shared between threads, and are all reads and writes to it protected by the same lock?",
                        List.of("What does synchronized do?", "What is a race condition?")),

                new MentorTopic(
                        "Recursion",
                        List.of("recursion", "recursive", "base case", "stack overflow", "factorial",
                                "calls itself", "stackoverflowerror"),
                        "A recursive method solves a problem by calling itself on a smaller version of the problem. Every recursive method needs a base case that stops the calls, and each recursive call must move closer to that base case. Each call uses a stack frame, so too many calls or a missing base case causes StackOverflowError. Recursion suits problems with a natural tree or nested structure, like factorial or directories.",
                        """
                        public static int factorial(int n) {
                            if (n <= 1) {        // base case - stops recursion
                                return 1;
                            }
                            return n * factorial(n - 1); // smaller problem
                        }""",
                        "Always write the base case first, then check that the recursive call changes the argument toward it.",
                        "What is the base case, and does each recursive call get closer to it?",
                        List.of("What is a base case in recursion?", "Why do I get a StackOverflowError?")),

                new MentorTopic(
                        "JVM, compilation & Java basics",
                        List.of("jvm", "jre", "jdk", "compiler", "compile", "bytecode", "main", "java basics",
                                "what is java", "program runs", "entry point", "class file"),
                        "Java source (.java) is compiled by javac into bytecode (.class), which runs on the Java Virtual Machine (JVM) on any platform. A program starts at public static void main(String[] args) inside a class. The JDK includes the compiler and tools; the JRE only runs programs. Because Java is strongly typed, most mistakes are caught at compile time before any code runs.",
                        """
                        public class Hello {
                            public static void main(String[] args) {
                                System.out.println("Hello, world!");
                            }
                        }""",
                        "Java is compile once, run anywhere: javac turns source into bytecode and java runs it on the JVM.",
                        "Which part of a Java program runs first, and what jobs does the JVM do?",
                        List.of("What is the difference between JDK, JRE and JVM?", "What does public static void main mean?")),

                new MentorTopic(
                        "Console output & input",
                        List.of("system.out.println", "println", "print", "printf", "scanner", "console",
                                "output", "input", "keyboard"),
                        "System.out.println(...) prints a value followed by a new line, System.out.print(...) prints without a new line, and System.out.printf(...) prints with a format such as %.2f for two decimals. java.util.Scanner reads typed input from the keyboard: nextInt(), nextDouble(), nextLine(), and remember to close it when done.",
                        """
                        System.out.println("Result: " + 42);
                        System.out.printf("Average: %.2f%n", 8.5);

                        Scanner in = new Scanner(System.in);
                        int n = in.nextInt();
                        String line = in.nextLine();""",
                        "Use println for lines of text, printf for formatted numbers, and remember args joined with + must also be Strings.",
                        "What value ends up on the console from this line, and is println, print or printf the right tool here?",
                        List.of("How do I read input from the keyboard?", "What is the difference between print and println?")),

                new MentorTopic(
                        "Method overloading & overriding",
                        List.of("overload", "overriding", "different parameters", "same name", "override",
                                "super", "@override", "polymorphism"),
                        "Overloading means several methods share a name but have different parameter lists; the compiler chooses based on the arguments. Overriding means a subclass replaces a superclass method with the same signature to give its own behavior (use @Override). Overriding is resolved at runtime by the actual object type (polymorphism); overloading is resolved at compile time by the argument types.",
                        """
                        int add(int a, int b) { return a + b; }                 // overload 1
                        double add(double a, double b, double c) { return a + b + c; } // overload 2

                        class Animal {
                            public String sound() { return "..."; }
                        }
                        class Dog extends Animal {
                            @Override
                            public String sound() { return "Woof"; }         // override
                        }""",
                        "Changing only the return type never creates a valid overload; the parameter list must differ.",
                        "Do these methods differ in their parameter lists (overload) or does a subclass redefine the same signature (override)?",
                        List.of("What is the difference between overloading and overriding?", "What does @Override do?")),

                new MentorTopic(
                        "Static members & scope",
                        List.of("static", "scope", "local variable", "global", "class variable", "instance variable",
                                "shadowing", "counter"),
                        "A static field or method belongs to the class itself, not to each object, so there is one shared copy (useful for counters and utility methods). Without static, a field is per object. A local variable declared inside a method only exists in that block and hides (shadows) a field with the same name; use this.field to reach the field.",
                        """
                        public static int created = 0;   // shared by all objects

                        public Student(String name) {
                            this.name = name;
                            created++;               // same counter for every object
                        }

                        // from outside:
                        System.out.println(Student.created);
                        Student.created = 0;         // reset the class-level field""",
                        "A static field is shared between all instances, so changing it inside a method changes it for every object of the class.",
                        "Is this field shared by the whole class (static) or stored separately in each object?",
                        List.of("What does the static keyword mean?", "What is a static counter field?")),

                new MentorTopic(
                        "HashMap & hashing",
                        List.of("hashmap", "hash", "hashing", "map", "key", "value", "equals and hashcode",
                                "null key", "treemap", "entry"),
                        "HashMap stores key to value pairs and finds values fast using hashing. A key must be unique; put with an existing key replaces its value. HashMap allows null keys (TreeMap and TreeSet do not), does not promise order, and needs the key class to implement equals and hashCode consistently. TreeMap keeps keys sorted instead.",
                        """
                        Map<String, Integer> scores = new HashMap<>();
                        scores.put("Ali", 90);          // insert key to value
                        scores.put("Sara", 85);
                        scores.put("Ali", 95);          // replaces the old value
                        int ali = scores.getOrDefault("Ali", 0);""",
                        "HashMap allows one null key, TreeMap does not; use TreeMap when the keys must stay sorted.",
                        "What type does this map allow for keys and values, and does the operation support sorting or null keys?",
                        List.of("What is the difference between HashMap and TreeMap?", "How do keys work in a HashMap?")),

                new MentorTopic(
                        "Lambda & functional interfaces",
                        List.of("lambda", "functional interface", "anonymous", "arrow", "predicate", "consumer",
                                "supplier", "comparator", "->"),
                        "A lambda expression is a short block of code passed as a value, written like (a, b) -> a + b. It implements a functional interface - an interface with exactly one abstract method - such as Runnable, Comparator, Predicate (test, returns boolean), Function (apply) or Consumer (accept, returns void). Lambdas let you pass behavior into methods like sort, filter and forEach.",
                        """
                        List<String> names = new ArrayList<>(List.of("Sara", "Ali", "Maya"));
                        names.sort((a, b) -> a.compareTo(b));           // Comparator lambda

                        names.forEach(name -> System.out.println(name)); // Consumer

                        Predicate<Integer> isEven = n -> n % 2 == 0;
                        boolean even = isEven.test(4);""",
                        "A lambda needs a target type that is a functional interface; Comparator and the Stream/Predicate interfaces are the usual ones.",
                        "What single abstract method does this lambda implement, and what are its parameters and return value?",
                        List.of("What is a functional interface?", "How does a lambda work with sort?")),

                new MentorTopic(
                        "Garbage collection & memory",
                        List.of("garbage", "gc", "memory", "heap", "reference", "unreferenced", "leak",
                                "outofmemory"),
                        "New objects are allocated on the heap and the garbage collector automatically frees objects that are no longer referenced. Java has no manual delete; instead references keep objects alive, so long-lived collections that keep growing look like a leak. OutOfMemoryError means the heap ran out (often because too much data was kept in memory at once).",
                        """
                        StringBuilder sb = new StringBuilder();
                        for (int i = 0; i < 1000; i++) {
                            sb.append(i);      // reuses one object instead of creating 1000 Strings
                        }
                        String result = sb.toString();""",
                        "Reuse objects (like StringBuilder in loops) and let references go out of scope; the GC handles the rest.",
                        "Which object is still referenced here, and is something keeping data in memory longer than needed?",
                        List.of("How does garbage collection work?", "What causes OutOfMemoryError?")),

                new MentorTopic(
                        "Date & time API",
                        List.of("date", "time", "localdate", "localdatetime", "instant", "datetime",
                                "duration", "period", "format"),
                        "Use java.time classes (LocalDate, LocalTime, LocalDateTime, Instant, Duration, Period) instead of the old Date and Calendar. They are immutable, so methods like plusDays return a new value; assign the result. DateTimeFormatter formats and parses dates, with immutable and thread-safe behavior.",
                        """
                        LocalDate today = LocalDate.now();
                        LocalDate nextWeek = today.plusDays(7);   // returns a NEW date
                        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("dd/MM/yyyy");
                        String text = today.format(fmt);""",
                        "java.time objects are immutable: forgetting to assign the returned value is a common bug.",
                        "Does this code store the new date/time value returned by the method, and is the right java.time type used?",
                        List.of("What is LocalDate?", "How do I format a date in Java?"))
        );
    }

    public static List<MentorErrorRule> errorRules() {
        return List.of(
                new MentorErrorRule(
                        "NullPointerException",
                        List.of("nullpointerexception"),
                        "The code used a reference that points to null - calling a method, reading a field or indexing a null object/array. Instance fields and elements of object arrays start as null, so forgetting to initialize them causes this exception.",
                        "Find the variable named in the exception (the exception usually names the line or the field). Make sure it is initialized before use, check if (value == null) before calling methods, and use Objects.requireNonNull or the safe default pattern. For String.equals, write \"text\".equals(variable) so the constant side is never null.",
                        """
                        String name = null;
                        // BAD:  System.out.println(name.length());

                        if (name != null) {
                            System.out.println(name.length());   // safe
                        }
                        String safe = (name == null) ? "unknown" : name;""",
                        List.of("NullPointerException", "object initialization")),

                new MentorErrorRule(
                        "ArrayIndexOutOfBoundsException",
                        List.of("arrayindexoutofboundsexception", "index 5 out of bounds", "out of bounds for length"),
                        "The index used to access an array (or list) is outside its valid range. For an array of length n the valid indices are 0 to n - 1. A loop condition like i <= arr.length visits index n, which does not exist - this is the classic off-by-one bug.",
                        "Change the loop condition from <= to < on arr.length, check that any computed index is between 0 and length - math.max(0, 1), and make sure the index is an int within range. For lists, size() is the length and valid indices are 0 to size() - 1.",
                        """
                        int[] scores = {10, 20, 30};
                        for (int i = 0; i < scores.length; i++) {
                            System.out.println(scores[i]);   // last i is 2
                        }""",
                        List.of("Arrays", "Loops")),

                new MentorErrorRule(
                        "ArithmeticException: division by zero",
                        List.of("arithmeticexception", "divide by zero", "division by zero", "non-terminating decimal expansion"),
                        "Java throws ArithmeticException for integer division by zero (10 / 0) because there is no whole-number result. For decimal doubles the result would be Infinity, not an exception. Note the message is also produced when dividing by a variable that is currently 0.",
                        "Check the divisor before dividing (if (divisor != 0)), make the average divide by the actual count instead of a hard-coded number, or use a double divisor to avoid integer division issues. For BigDecimal divisions pass a scale and RoundingMode.",
                        """
                        int total = 60;
                        int count = 4;                          // or compute the real count
                        if (count > 0) {
                            double average = (double) total / count;
                        }""",
                        List.of("Operators & expressions", "Exceptions")),

                new MentorErrorRule(
                        "NumberFormatException",
                        List.of("numberformatexception"),
                        "A method that converts text to a number (Integer.parseInt, Double.parseDouble, Integer.valueOf) received text that is not a valid number - for example empty text, spaces, letters, or a decimal string where an integer is expected.",
                        "Trim the input first, validate it (for ints use a loop checking Character.isDigit or a try/catch), and catch NumberFormatException to show a friendly message. Use Double.parseDouble for decimals instead of Integer.parseInt.",
                        """
                        String text = "42";
                        try {
                            int n = Integer.parseInt(text.trim());
                            System.out.println(n + 1);
                        } catch (NumberFormatException e) {
                            System.out.println("Please enter a whole number");
                        }""",
                        List.of("Type casting & conversions", "Exceptions")),

                new MentorErrorRule(
                        "UnsupportedOperationException",
                        List.of("unsupportedoperationexception"),
                        "The method called is not supported by this collection implementation. The usual cause in student code is modifying a collection created with List.of(...), Set.of(...) or Arrays.asList(...) - these are fixed-size or unmodifiable, so add(), remove(), set() and clear() throw this exception.",
                        "Copy the immutable collection into a mutable one first: new ArrayList<>(List.of(...)) for lists, new HashSet<>(Set.of(...)) for sets. Put a fixed-size array into an ArrayList and add/remove to change the length.",
                        """
                        List<Integer> fixed = List.of(10, 20, 30);          // unmodifiable
                        List<Integer> editable = new ArrayList<>(fixed);    // mutable copy
                        editable.add(40);                                   // works""",
                        List.of("Collections (List, Set, Map, Queue)", "Exceptions")),

                new MentorErrorRule(
                        "ConcurrentModificationException",
                        List.of("concurrentmodificationexception"),
                        "A collection was structurally changed (add/remove) while it was being iterated - a for-each loop over a list that calls list.remove inside throws this exception.",
                        "Remove through the iterator: Iterator<T> it = list.iterator(); while (it.hasNext()) { if (bad(it.next())) it.remove(); } or use a stream pipeline, or removeIf(...). Never call list.remove inside an enhanced for over the same list.",
                        """
                        Iterator<Integer> it = scores.iterator();
                        while (it.hasNext()) {
                            if (it.next() < 50) {
                                it.remove();      // safe removal during iteration
                            }
                        }""",
                        List.of("Collections (List, Set, Map, Queue)", "Limitations in loops")),

                new MentorErrorRule(
                        "Cannot find symbol",
                        List.of("cannot find symbol"),
                        "The compiler cannot resolve an identifier - usually a misspelled variable/method name, a method called on the wrong object, a missing import, or a variable used outside its scope or before it is declared.",
                        "Read the symbol name in the error message and compare the spelling in the declaration with the spelling at the use site. Check the scope: a local variable only exists inside its method/block. Check imports for classes like ArrayList, Scanner, List. Call methods on the correct object (the name before the dot).",
                        """
                        int count = 5;
                        System.out.println(count);    // same spelling and in scope
                        // System.out.println(counts); // wrong name -> cannot find symbol""",
                        List.of("Variables & data types", "Methods & parameters")),

                new MentorErrorRule(
                        "Incompatible types (possible lossy conversion)",
                        List.of("incompatible types", "lossy conversion"),
                        "A value of one type is assigned where another type is required, for example assigning a double to an int without a cast. The compiler refuses because decimals would be cut off.",
                        "Use a matching type on the declaration (double for decimal results), or add an explicit cast when losing decimals is intended: int whole = (int) value; Use Integer.parseInt(text) to turn text into an int.",
                        """
                        double price = 9.99;
                        int rounded = (int) Math.round(price); // intentional narrowing
                        double total = price * 2;              // stay in double""",
                        List.of("Type casting & conversions", "Variables & data types")),

                new MentorErrorRule(
                        "Missing semicolon",
                        List.of("';' expected", "';'"),
                        "Every Java statement (declaration, assignment, method call, return) must end with a semicolon. This error points at the line where the compiler found an unexpected token, which is often where the semicolon is missing - or the line before it.",
                        "Add a semicolon at the end of the flagged statement. Check the previous line as well: a missing semicolon there is reported on the next line. Do not put a semicolon after a block brace of if/for/while/class.",
                        """
                        int a = 10;
                        int b = 20;
                        System.out.println(a + b);
                        int sum = a + b;""",
                        List.of("Variables & data types", "JVM, compilation & Java basics")),

                new MentorErrorRule(
                        "'}' expected",
                        List.of("'}' expected", "'{' expected", "reached end of file while parsing", "class, interface, enum, or record expected"),
                        "The braces { } are not balanced. An opening brace of a class, method, if, loop or switch has no matching closing brace, so the compiler reaches the end of the file while still inside a block. A missing brace often shifts the pairing of every following brace.",
                        "Count braces on each block: every { needs a }. Use auto-indentation - the closing brace should line up under the opening statement. Check the end of the file for the missing } of the last method or class.",
                        """
                        public static void main(String[] args) {
                            if (true) {
                                System.out.println("inside");
                            }   // closes if
                        }       // closes main""",
                        List.of("JVM, compilation & Java basics")),

                new MentorErrorRule(
                        "Illegal start of expression",
                        List.of("illegal start of expression", "not a statement"),
                        "The compiler found code where it expected a statement or expression start, but the syntax is wrong - commonly an extra token, a stray quote/parenthesis, an assignment used as a condition (if (x = 5) on ints), or a chained call not followed by a call/semicolon.",
                        "Look at the flagged line and the line before it. In a condition use ==, not =; make sure a method call ends with (); balance quotes and parentheses; remove stray text such as an unclosed comment or a misplaced keyword.",
                        """
                        int x = 5;
                        int y = 3;
                        if (x == y) {              // == for comparison
                            System.out.println("equal");
                        }""",
                        List.of("Operators & expressions", "Conditionals (if / switch)")),

                new MentorErrorRule(
                        "Reached end of file while parsing",
                        List.of("reached end of file while parsing"),
                        "The last class in the file is still open when the file ends - a closing brace } is missing somewhere.",
                        "Add the missing closing brace and check the indentation of every method and class. Formatting the code (Shift+Alt+F in most editors) makes the missing brace easy to see.",
                        """
                        public class Demo {
                            public static void main(String[] args) {
                                System.out.println("ok");
                            }
                        }""",
                        List.of("JVM, compilation & Java basics")),

                new MentorErrorRule(
                        "Class is public, should be declared in a file named ...",
                        List.of("should be declared in a file named", "class is public"),
                        "A public class must be saved in a .java file whose name matches the class name exactly (case-sensitive).",
                        "Either rename the file to match the public class, or rename the class to match the file. In an online editor/IDE create a new .java file named after the class.",
                        """
                        // File: Student.java
                        public class Student {
                            // ... class body ...
                        }""",
                        List.of("JVM, compilation & Java basics", "Classes, objects & constructors")),

                new MentorErrorRule(
                        "Missing return statement",
                        List.of("missing return statement"),
                        "A method declared to return a value (for example int) can finish without executing a return on some path - often because a return sits inside an if and there is no return after it.",
                        "Return on every path: add a return at the end of the method (a sensible default like 0 or null is fine when that case cannot happen), make the branches cover all cases with if/else, or use the computed result directly. Void methods must not return a value.",
                        """
                        public static int findMax(int a, int b) {
                            if (a > b) {
                                return a;
                            }
                            return b;      // covers the other path
                        }""",
                        List.of("Methods & parameters", "Conditionals (if / switch)")),

                new MentorErrorRule(
                        "Unreachable statement",
                        List.of("unreachable statement"),
                        "The compiler found code that can never run - usually a statement placed after return, break, continue or throw in the same block, or an else after a condition that is always true.",
                        "Remove the unreachable code, or move any last-resort return inside an else path. Check that you are not writing code after an unconditional return.",
                        """
                        public static int sign(int n) {
                            if (n > 0) {
                                return 1;
                            }
                            if (n < 0) {
                                return -1;
                            }
                            return 0;     // reachable - no earlier unconditional return
                        }""",
                        List.of("Methods & parameters")),

                new MentorErrorRule(
                        "Variable might not have been initialized",
                        List.of("might not have been initialized", "might not be initialized"),
                        "A local variable is read before every path definitely assigns it - for example declared with int total; and only assigned inside an if branch.",
                        "Give the variable an initial value at declaration (int total = 0;) or make sure every branch assigns it before the first use. Fields get default values automatically, local variables do not.",
                        """
                        int total = 0;                 // initialized up front
                        if (count > 0) {
                            total = count * 2;
                        }
                        System.out.println(total);""",
                        List.of("Variables & data types", "Conditionals (if / switch)")),

                new MentorErrorRule(
                        "Duplicate local variable / variable already defined",
                        List.of("duplicate local variable", "variable is already defined", "variable already defined"),
                        "A variable with the same name is declared twice in the same scope, for example two int count declarations in the same method or redeclaring a loop variable in a block that is still in scope.",
                        "Rename one of the variables or reuse the existing one. Remember a variable declared inside a { } block is only visible inside that block; the for loop counter i is already declared if declared in the loop header.",
                        """
                        int count = 1;
                        // int count = 2;          // duplicate!
                        int total = count + 1;     // different name instead""",
                        List.of("Variables & data types", "Static members & scope")),

                new MentorErrorRule(
                        "Type mismatch in functional interface (lambdas)",
                        List.of("incompatible functional interface", "not a functional interface"),
                        "A lambda expression is being assigned to a type that is not a functional interface (it has zero or more than one abstract method), or its parameter/return shape does not match the interface's single abstract method.",
                        "Use a functional interface such as Runnable, Comparator, Predicate<T>, Function<T,R> or Consumer<T>, and make sure the lambda's parameters and return value match that interface's abstract method.",
                        """
                        Predicate<String> isEmpty = s -> s.isEmpty(); // returns boolean
                        Comparator<Integer> bySize = (a, b) -> Integer.compare(a, b);

                        boolean result = isEmpty.test("");""",
                        List.of("Lambda & functional interfaces", "Streams, lambdas & functional interfaces")),

                new MentorErrorRule(
                        "StackOverflowError",
                        List.of("stackoverflowerror"),
                        "The call stack ran out of space - almost always because a recursive method has no reachable base case, or a base case that is never hit, so it keeps calling itself.",
                        "Add or fix the base case so the method returns without recursing, and make sure each recursive call moves the argument toward it (for example n - 1, not n). If the data really is huge, rewrite it as a loop.",
                        """
                        public static int factorial(int n) {
                            if (n <= 1) {               // base case
                                return 1;
                            }
                            return n * factorial(n - 1); // smaller argument each time
                        }""",
                        List.of("Recursion", "Exceptions")),

                new MentorErrorRule(
                        "IllegalStateException: stream has already been operated upon or closed",
                        List.of("stream has already been operated upon or closed", "stream has already been operated"),
                        "The same Stream variable was used by a terminal operation (count, collect, forEach) or intermediate operation pipeline twice. A stream can be consumed only once.",
                        "Run one pipeline per stream and store its result in a variable, or call collection.stream() again to create a fresh stream for the next operation.",
                        """
                        Stream<Integer> stream = prices.stream();
                        long big = stream.filter(p -> p > 100).count();

                        // NEW stream for a second operation
                        long all = prices.stream().count();""",
                        List.of("Streams, lambdas & functional interfaces", "Exceptions")),

                new MentorErrorRule(
                        "NoSuchElementException (Scanner)",
                        List.of("nosuchelementexception", "no line found"),
                        "Scanner tried to read input but no more input was available - nextInt()/nextLine() was called after the input ended, or the input was not provided.",
                        "Check scanner.hasNextInt()/hasNextLine() before reading, and provide the expected input. Remember that entering a number then a word needs nextLine() to consume the leftover newline.",
                        """
                        Scanner in = new Scanner(System.in);
                        if (in.hasNextInt()) {
                            int n = in.nextInt();
                            System.out.println(n);
                        }
                        in.close();""",
                        List.of("Console output & input", "Exceptions")),

                new MentorErrorRule(
                        "OutOfMemoryError",
                        List.of("outofmemoryerror", "java heap space"),
                        "The JVM heap ran out of memory while allocating objects - often an array or collection that grows without limit, or keeping large data in memory.",
                        "Check array/collection allocations in loops (lengths should depend on real data), release references you no longer need, and use streams or StringBuilder instead of building huge intermediate structures.",
                        """
                        int n = 1000;
                        int[] arr = new int[n];   // reasonable, sized by data
                        for (int i = 0; i < arr.length; i++) {
                            arr[i] = i;
                        }""",
                        List.of("Garbage collection & memory", "Arrays")),

                new MentorErrorRule(
                        "Unclosed string literal / unclosed character literal",
                        List.of("unclosed string literal", "unclosed character literal"),
                        "A String or char literal is missing its closing quote - usually a missing double quote at the end of the line, or a single quote where double quotes are required around text.",
                        "Close every text literal with a matching double quote \"...\" and use single quotes only for a single char 'A'. Do not split a String across lines unless you close and join it with +.",
                        """
                        String name = "Sara";
                        char grade = 'A';
                        System.out.println("Hello " + name);""",
                        List.of("Strings & equals", "Variables & data types"))
        );
    }
}
