package editors.common;

import java.io.File;
import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A project's description of what an editor edits: a {@code.properties} file (UTF-8). Paths in it are relative to the folder
 * the file is in, so a project keeps its configs next to its own files and any project can have its own.
 * <p>
 * Values may hold placeholders, expanded by {@link #expand}: {@code {java}} (the Java running the editor), {@code {config}}
 * (the config's folder), {@code {newest:glob}} (the newest file matching a glob, relative to the config's folder, for example
 * {@code {newest:../JeuNerveux-*.jar}}), {@code {script:path}} (a script relative to the config's folder, with the platform's
 * own extension when there is one: {@code {script:../../gradlew}} is gradlew.bat on Windows), {@code {cp:a|b}} (files or
 * folders as a Java class path) and any name given by the editor.
 */
public final class EditorConfig {

    private final Properties props = new Properties();
    private final Path file;
    private final Path dir;

    private EditorConfig(Path file) {
        this.file = file.toAbsolutePath().normalize();
        this.dir = this.file.getParent();
    }

    public static EditorConfig load(Path file) throws IOException {
        EditorConfig c = new EditorConfig(file);
        try (Reader r = Files.newBufferedReader(c.file, StandardCharsets.UTF_8)) {
            c.props.load(r);
        }
        return c;
    }

    public Path file() {
        return file;
    }

    public Path dir() {
        return dir;
    }

    public boolean has(String key) {
        return props.containsKey(key);
    }

    public String get(String key, String def) {
        String v = props.getProperty(key);
        return v == null ? def : v.trim();
    }

    public String require(String key) {
        String v = props.getProperty(key);
        if (v == null || v.isBlank()) {
            throw new IllegalArgumentException(file.getFileName() + ": missing " + key);
        }
        return v.trim();
    }

    public int getInt(String key, int def) {
        String v = get(key, null);
        return v == null ? def : Integer.parseInt(v);
    }

    /** A path value, relative to the config's folder. */
    public Path path(String key) {
        return resolve(require(key));
    }

    public Path resolve(String path) {
        return dir.resolve(path).normalize();
    }

    /** Values of key.1, key.2,... in order, up to the first missing number. */
    public List<String> list(String key) {
        List<String> out = new ArrayList<>();
        for (int i = 1; ; i++) {
            String v = get(key + "." + i, null);
            if (v == null) {
                return out;
            }
            out.add(v);
        }
    }

    private static final Pattern PLACEHOLDER = Pattern.compile("\\{([a-zA-Z]+)(?::([^}]*))?}");

    /** The value with its placeholders replaced; names unknown to both the editor and this class are left as they are. */
    public String expand(String value, Map<String, String> names) throws IOException {
        Matcher m = PLACEHOLDER.matcher(value);
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            String name = m.group(1), arg = m.group(2), rep;
            if (arg != null && name.equals("newest")) {
                rep = newest(arg).toString();
            } else if (arg != null && name.equals("script")) {
                rep = script(arg).toString();
            } else if (arg != null && name.equals("cp")) {
                rep = classPath(arg);
            } else if (arg == null && name.equals("java")) {
                rep = java();
            } else if (arg == null && name.equals("config")) {
                rep = dir.toString();
            } else if (arg == null && names.containsKey(name)) {
                rep = names.get(name);
            } else {
                rep = m.group();
            }
            m.appendReplacement(sb, Matcher.quoteReplacement(rep));
        }
        m.appendTail(sb);
        return sb.toString();
    }

    /** Files or folders between bars, relative to the config, joined as this system wants a class path. */
    private String classPath(String paths) {
        List<String> out = new ArrayList<>();
        for (String p : paths.split("\\|")) {
            out.add(resolve(p.trim()).toString());
        }
        return String.join(File.pathSeparator, out);
    }

    /** A script relative to the config's folder: on Windows its.bat or.cmd when there is one, else the path itself. */
    public Path script(String path) {
        Path p = resolve(path).toAbsolutePath();
        if (System.getProperty("os.name", "").startsWith("Windows")) {
            for (String ext : new String[]{".bat", ".cmd"}) {
                Path w = p.resolveSibling(p.getFileName() + ext);
                if (Files.isRegularFile(w)) {
                    return w;
                }
            }
        }
        return p;
    }

    /** The newest file matching a glob such as../JeuNerveux-*.jar (the folder part has no wildcard). */
    public Path newest(String glob) throws IOException {
        String g = glob.replace('\\', '/');
        int cut = g.lastIndexOf('/');
        Path folder = cut < 0 ? dir : resolve(g.substring(0, cut));
        String name = g.substring(cut + 1);
        Path best = null;
        long bestTime = Long.MIN_VALUE;
        try (DirectoryStream<Path> ds = Files.newDirectoryStream(folder, name)) {
            for (Path p : ds) {
                long t = Files.getLastModifiedTime(p).toMillis();
                if (Files.isRegularFile(p) && t > bestTime) {
                    best = p;
                    bestTime = t;
                }
            }
        }
        if (best == null) {
            throw new IOException("No file matches " + name + " in " + folder);
        }
        return best;
    }

    /** The Java that runs this editor (so a check runs on the same Java). */
    public static String java() {
        return ProcessHandle.current().info().command().orElse("java");
    }
}
