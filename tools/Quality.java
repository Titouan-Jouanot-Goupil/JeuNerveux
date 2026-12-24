import com.sun.source.tree.BinaryTree;
import com.sun.source.tree.BlockTree;
import com.sun.source.tree.CaseTree;
import com.sun.source.tree.CatchTree;
import com.sun.source.tree.ClassTree;
import com.sun.source.tree.CompilationUnitTree;
import com.sun.source.tree.ConditionalExpressionTree;
import com.sun.source.tree.DoWhileLoopTree;
import com.sun.source.tree.EnhancedForLoopTree;
import com.sun.source.tree.ForLoopTree;
import com.sun.source.tree.IfTree;
import com.sun.source.tree.LineMap;
import com.sun.source.tree.MemberSelectTree;
import com.sun.source.tree.MethodTree;
import com.sun.source.tree.SwitchExpressionTree;
import com.sun.source.tree.SwitchTree;
import com.sun.source.tree.Tree;
import com.sun.source.tree.WhileLoopTree;
import com.sun.source.util.JavacTask;
import com.sun.source.util.SourcePositions;
import com.sun.source.util.TreeScanner;
import com.sun.source.util.Trees;

import javax.tools.DiagnosticCollector;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;
import java.io.IOException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Keeps the code as clean as its last audit left it: measures every Java file of the project and fails when a number is worse
 * than its limit in tools/quality-limits.properties. Part of gradlew check; alone: gradlew quality.
 * With "tighten" (gradlew tightenLimits), writes the limits the code now allows: lower ones only, never higher.
 */
public class Quality {

    private static final Path LIMITS = Path.of("tools", "quality-limits.properties");
    private static final Path MILESTONES = Path.of("MILESTONES.md");
    private static final Set<String> NOT_SOURCES = Set.of("build", "out", "bin", "debug-out", "gallery");
    private static final int MILESTONES_BETWEEN_AUDITS = 10;

    /** One number to hold, and what makes it, worst first */
    private record Measure(double value, List<String> culprits) {
    }

    /** A method, a constructor or an initialiser: its length, the paths through it, its deepest braces */
    private record Method(String where, int lines, int paths, int depth) {
    }

    public static void main(String[] args) throws IOException {
        List<Path> files = sources(Path.of(""));
        Map<String, Measure> measures = measures(files);
        String limits = Files.readString(LIMITS);
        if (args.length > 0 && args[0].equals("tighten")) {
            Files.writeString(LIMITS, tightened(limits, measures));
            return;
        }
        boolean held = report(measures, properties(limits));
        remindAudit(properties(limits));
        if (!held) System.exit(1);
    }

    private static Map<String, Measure> measures(List<Path> files) throws IOException {
        Code code = Code.read(files);
        Map<String, Measure> all = new LinkedHashMap<>();
        all.put("methods-over-100-lines", code.methods(m -> m.lines > 100, Comparator.comparing(Method::lines)));
        all.put("methods-over-200-lines", code.methods(m -> m.lines > 200, Comparator.comparing(Method::lines)));
        all.put("methods-over-30-paths", code.methods(m -> m.paths > 30, Comparator.comparing(Method::paths)));
        all.put("methods-nested-5-or-more", code.methods(m -> m.depth >= 5, Comparator.comparing(Method::depth)));
        all.put("package-pairs-both-ways", code.packagePairs());
        Copies copies = new Copies(files);
        all.put("copied-code-percent", copies.share());
        all.put("longest-copy-lines", copies.longest());
        return all;
    }

    // The limits

    /** Prints each number beside its limit, and the culprits of those over it. False when one is over. */
    private static boolean report(Map<String, Measure> measures, Properties limits) {
        boolean held = true, better = false;
        for (Map.Entry<String, Measure> e : measures.entrySet()) {
            double value = e.getValue().value, limit = limit(limits, e.getKey());
            boolean over = value > limit;
            System.out.printf("%-26s %5s  limit %s%s%n", e.getKey(), text(value), text(limit), over ? "  WORSE THAN THE LIMIT" : "");
            if (over) e.getValue().culprits.forEach(c -> System.out.println("    " + c));
            held &= !over;
            better |= value < limit;
        }
        if (!held) {
            System.out.println("The code got worse than its limits: make it simpler (AGENTS.md). Only the user may raise a limit.");
        } else if (better) {
            System.out.println("The code is better than its limits: run gradlew tightenLimits and commit the file.");
        }
        return held;
    }

    private static String tightened(String limits, Map<String, Measure> measures) {
        Properties now = properties(limits);
        for (Map.Entry<String, Measure> e : measures.entrySet()) {
            double value = e.getValue().value;
            if (value >= limit(now, e.getKey())) continue;
            limits = limits.replaceAll("(?m)^" + Pattern.quote(e.getKey()) + "=.*$", e.getKey() + "=" + text(value));
            System.out.println(e.getKey() + ": the limit is now " + text(value));
        }
        return limits;
    }

    private static double limit(Properties limits, String name) {
        String limit = limits.getProperty(name);
        if (limit == null) throw new IllegalStateException(LIMITS + " has no limit named " + name);
        return Double.parseDouble(limit.trim());
    }

    private static Properties properties(String text) {
        Properties read = new Properties();
        try {
            read.load(new java.io.StringReader(text));
        } catch (IOException impossible) {
            throw new IllegalStateException(impossible);
        }
        return read;
    }

    private static String text(double value) {
        return value == Math.rint(value) ? String.valueOf((long) value) : String.format(Locale.ROOT, "%.1f", value);
    }

    /** What the numbers cannot judge needs a reader: says when the last audit is ten milestones old */
    private static void remindAudit(Properties limits) throws IOException {
        if (!Files.exists(MILESTONES)) return;
        int last = 0;
        Matcher row = Pattern.compile("(?m)^\\| M(\\d+) \\|").matcher(Files.readString(MILESTONES));
        while (row.find()) last = Math.max(last, Integer.parseInt(row.group(1)));
        int audited = (int) limit(limits, "audited-milestone");
        if (last - audited >= MILESTONES_BETWEEN_AUDITS) {
            System.out.printf("AUDIT DUE: the last one was at M%d, the project is at M%d. Tell the user (README-LARGE.md, \"Quality\").%n",
                    audited, last);
        }
    }

    // The files

    /** Every Java file of the project, wherever a new module puts it; built files and hidden folders left out */
    private static List<Path> sources(Path root) throws IOException {
        List<Path> files = new ArrayList<>();
        Files.walkFileTree(root, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attributes) {
                String name = dir.getFileName().toString();
                return name.startsWith(".") || NOT_SOURCES.contains(name) ? FileVisitResult.SKIP_SUBTREE : FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attributes) {
                if (file.toString().endsWith(".java")) files.add(file);
                return FileVisitResult.CONTINUE;
            }
        });
        files.sort(Comparator.comparing(Path::toString));
        return files;
    }

    /** The parsed files: their methods, and the packages each package names (the tests left out: they may name everything) */
    private static final class Code {
        private final List<Method> methods = new ArrayList<>();
        private final Map<String, Set<String>> links = new TreeMap<>();

        static Code read(List<Path> files) throws IOException {
            JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
            if (compiler == null) throw new IllegalStateException("This Java has no compiler: use a JDK 21 or newer");
            Code code = new Code();
            try (StandardJavaFileManager manager = compiler.getStandardFileManager(null, null, null)) {
                DiagnosticCollector<JavaFileObject> errors = new DiagnosticCollector<>();
                JavacTask task = (JavacTask) compiler.getTask(null, manager, errors, List.of("-proc:none"), null,
                        manager.getJavaFileObjectsFromPaths(files));
                SourcePositions positions = Trees.instance(task).getSourcePositions();
                List<CompilationUnitTree> units = new ArrayList<>();
                task.parse().forEach(units::add);
                if (!errors.getDiagnostics().isEmpty()) throw new IllegalStateException("Cannot be read: " + errors.getDiagnostics());
                for (CompilationUnitTree unit : units) code.links.put(unit.getPackageName() + "", new TreeSet<>());
                for (CompilationUnitTree unit : units) new Reader(code, unit, positions).scan(unit, null);
            }
            return code;
        }

        Measure methods(Predicate<Method> bad, Comparator<Method> by) {
            List<String> found = methods.stream().filter(bad).sorted(by.reversed())
                    .map(m -> "%s: %d lines, %d paths, %d levels".formatted(m.where, m.lines, m.paths, m.depth)).toList();
            return new Measure(found.size(), found);
        }

        Measure packagePairs() {
            List<String> pairs = new ArrayList<>();
            links.forEach((from, named) -> named.stream()
                    .filter(to -> from.compareTo(to) < 0 && links.get(to).contains(from))
                    .forEach(to -> pairs.add(from + " and " + to + " name each other")));
            return new Measure(pairs.size(), pairs);
        }
    }

    /** Reads one file. What a method holds (lambdas, anonymous classes) counts as its own code. */
    private static final class Reader extends TreeScanner<Void, Void> {
        private final Code code;
        private final CompilationUnitTree unit;
        private final SourcePositions positions;
        private final String file, home;
        private String owner;
        private final boolean test;
        private boolean inMethod;
        private int paths, depth, deepest;

        Reader(Code code, CompilationUnitTree unit, SourcePositions positions) {
            this.code = code;
            this.unit = unit;
            this.positions = positions;
            Path path = Path.of(unit.getSourceFile().getName());
            this.file = path.getFileName().toString();
            this.test = path.toString().replace('\\', '/').contains("src/test/");
            this.home = unit.getPackageName() + "";
        }

        @Override
        public Void visitClass(ClassTree type, Void none) {
            if (inMethod) return inBraces(() -> super.visitClass(type, none));
            String outside = owner;
            owner = type.getSimpleName().toString();
            super.visitClass(type, none);
            owner = outside;
            return null;
        }

        @Override
        public Void visitMethod(MethodTree method, Void none) {
            if (inMethod || method.getBody() == null) return super.visitMethod(method, none);
            boolean constructor = method.getReturnType() == null;
            measure(constructor ? owner : method.getName().toString(), constructor ? method : method.getReturnType(), method,
                    () -> super.visitMethod(method, none));
            return null;
        }

        @Override
        public Void visitBlock(BlockTree block, Void none) {
            if (inMethod) return inBraces(() -> super.visitBlock(block, none));
            measure("initialiser", block, block, () -> inBraces(() -> super.visitBlock(block, none)));
            return null;
        }

        private void measure(String name, Tree first, Tree whole, Runnable inside) {
            inMethod = true;
            paths = 1;
            depth = deepest = 0;
            inside.run();
            inMethod = false;
            LineMap lines = unit.getLineMap();
            long from = lines.getLineNumber(positions.getStartPosition(unit, first));
            long to = lines.getLineNumber(positions.getEndPosition(unit, whole) - 1);
            // The method's own braces are not a level
            code.methods.add(new Method(file + ":" + from + " " + owner + "." + name, (int) (to - from + 1), paths, deepest - 1));
        }

        private Void inBraces(Runnable inside) {
            deepest = Math.max(deepest, ++depth);
            inside.run();
            depth--;
            return null;
        }

        // What opens a path

        @Override
        public Void visitIf(IfTree tree, Void none) {
            paths++;
            return super.visitIf(tree, none);
        }

        @Override
        public Void visitForLoop(ForLoopTree tree, Void none) {
            paths++;
            return super.visitForLoop(tree, none);
        }

        @Override
        public Void visitEnhancedForLoop(EnhancedForLoopTree tree, Void none) {
            paths++;
            return super.visitEnhancedForLoop(tree, none);
        }

        @Override
        public Void visitWhileLoop(WhileLoopTree tree, Void none) {
            paths++;
            return super.visitWhileLoop(tree, none);
        }

        @Override
        public Void visitDoWhileLoop(DoWhileLoopTree tree, Void none) {
            paths++;
            return super.visitDoWhileLoop(tree, none);
        }

        @Override
        public Void visitCatch(CatchTree tree, Void none) {
            paths++;
            return super.visitCatch(tree, none);
        }

        @Override
        public Void visitConditionalExpression(ConditionalExpressionTree tree, Void none) {
            paths++;
            return super.visitConditionalExpression(tree, none);
        }

        @Override
        public Void visitBinary(BinaryTree tree, Void none) {
            if (tree.getKind() == Tree.Kind.CONDITIONAL_AND || tree.getKind() == Tree.Kind.CONDITIONAL_OR) paths++;
            return super.visitBinary(tree, none);
        }

        @Override
        public Void visitCase(CaseTree tree, Void none) {
            boolean isDefault = tree.getLabels().stream().allMatch(l -> l.getKind() == Tree.Kind.DEFAULT_CASE_LABEL);
            if (!isDefault) paths++;
            return super.visitCase(tree, none);
        }

        @Override
        public Void visitSwitch(SwitchTree tree, Void none) {
            return inBraces(() -> super.visitSwitch(tree, none));
        }

        @Override
        public Void visitSwitchExpression(SwitchExpressionTree tree, Void none) {
            return inBraces(() -> super.visitSwitchExpression(tree, none));
        }

        /** An import or a full name (com.example.app.game.World): the package it names, if it is one of the project's */
        @Override
        public Void visitMemberSelect(MemberSelectTree tree, Void none) {
            String named = tree.getExpression().toString();
            if (!test && !named.equals(home) && code.links.containsKey(named)) code.links.get(home).add(named);
            return super.visitMemberSelect(tree, none);
        }
    }

    /** Copied code: runs of seven lines or more found a second time, imports, comments, blanks and lone braces left out */
    private static final class Copies {
        private static final int RUN = 7;
        private static final int SHORTEST_LINE = 6;
        /** Strings and characters (kept), then the two kinds of comments */
        private static final Pattern COMMENTS = Pattern.compile("(\"(?:\\\\.|[^\"\\\\\n])*\"|'(?:\\\\.|[^'\\\\\n])*')|/\\*.*?\\*/|//[^\n]*",
                Pattern.DOTALL);

        private record Line(Path file, int number, String text) {
        }

        /** Lines found again, and how many in a row */
        private record Copy(Line from, Line original, int lines) {
            @Override
            public String toString() {
                return name(from) + " repeats " + name(original) + " (" + lines + " lines)";
            }
        }

        private final List<Copy> copies = new ArrayList<>();
        private final Set<Line> copied = new HashSet<>();
        private int total;

        Copies(List<Path> files) throws IOException {
            List<List<Line>> all = new ArrayList<>();
            for (Path file : files) all.add(lines(file));
            Map<String, int[]> firstSeen = new HashMap<>();         // a run -> its file and place
            for (int f = 0; f < all.size(); f++) {
                List<Line> lines = all.get(f);
                total += lines.size();
                int start = 0;
                int[] before = null;         // where the run one line up was first seen, when it was copied
                for (int i = 0; i + RUN <= lines.size(); i++) {
                    List<Line> run = lines.subList(i, i + RUN);
                    int[] first = firstSeen.putIfAbsent(String.join("\n", run.stream().map(Line::text).toList()), new int[]{f, i});
                    if (first == null || first[0] == f && first[1] + RUN > i) {
                        before = null;
                        continue;
                    }
                    copied.addAll(run);
                    if (before != null && before[0] == first[0] && before[1] + 1 == first[1]) {
                        copies.removeLast();         // the same copy, a line longer
                    } else {
                        start = i;
                    }
                    before = first;
                    copies.add(new Copy(lines.get(start), all.get(first[0]).get(first[1] - (i - start)), i - start + RUN));
                }
            }
            copies.sort(Comparator.comparing(Copy::lines).reversed());
        }

        /** A small copy hides in the share of a big project; a long one does not in {@link #longest}. */
        Measure share() {
            return new Measure(Math.round(1000.0 * copied.size() / total) / 10.0, copies.stream().map(Copy::toString).toList());
        }

        Measure longest() {
            int most = copies.isEmpty() ? 0 : copies.getFirst().lines;
            return new Measure(most, copies.stream().filter(c -> c.lines == most).map(Copy::toString).toList());
        }

        private static List<Line> lines(Path file) throws IOException {
            String code = COMMENTS.matcher(Files.readString(file)).replaceAll(m -> m.group(1) != null
                    ? Matcher.quoteReplacement(m.group(1)) : "\n".repeat((int) m.group().chars().filter(c -> c == '\n').count()));
            List<Line> kept = new ArrayList<>();
            String[] all = code.split("\n");
            for (int i = 0; i < all.length; i++) {
                String text = all[i].replaceAll("\\s+", "");
                if (text.length() < SHORTEST_LINE || text.matches("(import|package|@Override).*")) continue;
                kept.add(new Line(file, i + 1, text));
            }
            return kept;
        }

        private static String name(Line line) {
            return line.file.getFileName() + ":" + line.number;
        }
    }
}
