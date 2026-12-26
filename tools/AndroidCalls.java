import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Which Java calls of the game's app does an older Android lack? Its compiler does not say, and the game would stop there on such a phone:
 *   java tools/AndroidCalls.java C:/Users/me/Android/Sdk TheDarkCultsHope-6.6.1.apk [26]
 * The app's calls (apkanalyzer) against Android's own list of what each version learnt (api-versions.xml). 26 is Android 8.
 */
public final class AndroidCalls {

    /** Never reached on an old phone: Kotlin and AndroidX look at the version first, the debug mode's tools need a computer. */
    private static final Pattern LEFT = Pattern.compile("java\\.(lang\\.(ClassValue|ProcessHandle|instrument|Object\\[]).*|util\\.concurrent\\.Flow.*"
            // in every version, but the list only knows the parent it hides
            + "|lang\\.String(Builder|Buffer)\\.(getChars|setCharAt|setLength|trimToSize)\\(.*)");
    private static final Map<String, String> KINDS = Map.of("int", "I", "long", "J", "double", "D", "float", "F", "boolean", "Z", "byte", "B",
            "short", "S", "char", "C");

    /** By class: since which version it is there, its parents, and since when each of its methods and fields. */
    private final Map<String, Double> classes = new HashMap<>();
    private final Map<String, List<String>> parents = new HashMap<>();
    private final Map<String, Double> members = new HashMap<>();

    public static void main(String[] args) throws IOException, InterruptedException {
        Path sdk = Path.of(args[0]), bin = sdk.resolve("cmdline-tools/latest/bin");
        int version = args.length > 2 ? Integer.parseInt(args[2]) : 26;
        AndroidCalls known = new AndroidCalls();
        try (var platforms = Files.list(sdk.resolve("platforms"))) {
            known.read(platforms.sorted().reduce((a, b) -> b).orElseThrow().resolve("data/api-versions.xml"));
        }
        boolean windows = System.getProperty("os.name").startsWith("Windows");
        Process list = new ProcessBuilder(bin.resolve(windows ? "apkanalyzer.bat" : "apkanalyzer").toString(), "dex", "packages", args[1])
                .redirectError(ProcessBuilder.Redirect.INHERIT).start();
        TreeSet<String> missing = new TreeSet<>();
        int[] seen = new int[1];
        list.inputReader().lines().forEach(l -> {
            String[] f = l.split("\t");
            if (f.length > 3 && f[0].startsWith("M r") && f[3].startsWith("java.")) {
                seen[0]++;
                known.check(f[3].strip(), version, missing);
            }
        });
        if (list.waitFor() != 0 || seen[0] == 0) {
            throw new IOException("apkanalyzer could not read the app");
        }
        System.out.println(seen[0] + " Java calls, " + missing.size() + " unknown to Android " + version + (missing.isEmpty() ? "" : ":"));
        missing.forEach(m -> System.out.println("  " + m));
        System.exit(missing.isEmpty() ? 0 : 1);
    }

    private void read(Path versions) throws IOException {
        Pattern line = Pattern.compile("<(class|extends|implements|method|field) name=\"([^\"]+)\"(?:[^>]*? since=\"([\\d.]+)\")?");
        String in = null;
        for (String l : Files.readAllLines(versions)) {
            Matcher m = line.matcher(l);
            if (!m.find()) {
                continue;
            }
            String name = m.group(2).replace("&lt;", "<").replace("&gt;", ">");
            Double since = m.group(3) == null ? null : Double.valueOf(m.group(3));
            switch (m.group(1)) {
                case "class" -> {
                    in = name;
                    classes.put(in, since == null ? 1.0 : since);
                }
                case "extends", "implements" -> parents.computeIfAbsent(in, k -> new ArrayList<>()).add(name);
                default -> members.put(in + "." + name.replaceAll("\\).*", ")"), since == null ? classes.get(in) : since);
            }
        }
    }

    /** A call as apkanalyzer writes it: "java.util.List java.lang.Object get(int)", or "java.util.ArrayList <init>(int)". */
    private void check(String call, int version, TreeSet<String> missing) {
        Matcher m = Pattern.compile("(\\S+) (?:.* )?(\\S+)\\((.*)\\)").matcher(call);
        if (!m.matches()) {
            return;
        }
        StringBuilder takes = new StringBuilder();
        for (String t : m.group(3).isEmpty() ? new String[0] : m.group(3).split(",")) {
            String plain = t.replace("[]", "");
            takes.append("[".repeat((t.length() - plain.length()) / 2)).append(KINDS.getOrDefault(plain, "L" + plain.replace('.', '/') + ";"));
        }
        Double since = since(m.group(1).replace('.', '/'), m.group(2) + "(" + takes + ")");
        String name = m.group(1) + "." + m.group(2) + "(" + m.group(3) + ")";
        if ((since == null || since > version) && !LEFT.matcher(name).matches()) {
            missing.add(name + (since == null ? ", in no Android" : ", since " + since.intValue()));
        }
    }

    private Double since(String type, String member) {
        Double best = members.get(type + "." + member);
        for (String p : best != null ? List.<String>of() : parents.getOrDefault(type, List.of())) {
            Double up = since(p, member);
            best = up != null && (best == null || up < best) ? up : best;
        }
        return best;
    }
}
