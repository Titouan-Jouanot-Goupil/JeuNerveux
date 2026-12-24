package com.example.app;

import com.example.app.Checks.Check;
import com.example.app.utils.SafeFile;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.file.Files;
import java.nio.file.Path;

import static com.example.app.Checks.isTrue;
import static com.example.app.Checks.same;

final class SafeFileTest {

    private final Path dir = Files.createTempDirectory(Path.of(System.getProperty("jn.saves")), "safefile");
    private final Path file = dir.resolve("a.properties");

    SafeFileTest() throws IOException {
    }

    private void write(String text) throws IOException {
        SafeFile.write(file, true, out -> out.write(text.getBytes()));
    }

    @Check("the file before stays as a backup")
    void backup() throws IOException {
        write("k=1\n");
        write("k=2\n");
        same("file", "k=2\n", Files.readString(file));
        same("backup", "k=1\n", Files.readString(SafeFile.beside(file, SafeFile.BACKUP)));
    }

    @Check("a write that fails leaves the old file")
    void failedWrite() throws IOException {
        write("k=1\n");
        try {
            SafeFile.write(file, true, out -> {
                out.write("half".getBytes());
                throw new IOException("disk full");
            });
            throw new AssertionError("the error must reach the caller");
        } catch (IOException expected) {
            same("file", "k=1\n", Files.readString(file));
        }
    }

    @Check("the file is never missing, even while another program holds the new one")
    void held() throws Exception {
        write("k=1\n");
        Path next = SafeFile.beside(file, SafeFile.NEW);
        Files.writeString(next, "");
        try (RandomAccessFile other = new RandomAccessFile(next.toFile(), "r")) {
            write("k=2\n");
        } catch (IOException refused) {
            // Windows refuses to rename a file that is open; other systems allow it
        }
        String now = Files.readString(file);
        isTrue("the old save or the new one, whole", now.equals("k=1\n") || now.equals("k=2\n"));
        write("k=3\n");
        same("once let go", "k=3\n", Files.readString(file));
    }

    @Check("a file held for a moment by another program is waited for, not taken for a damaged one")
    void waited() throws Exception {
        write("k=1\n");
        write("k=2\n");
        try (RandomAccessFile other = new RandomAccessFile(file.toFile(), "rw")) {
            var lock = other.getChannel().lock();
            Thread letGo = new Thread(() -> {
                try {
                    Thread.sleep(50);
                    lock.release();
                } catch (IOException | InterruptedException e) {
                    throw new IllegalStateException(e);
                }
            });
            letGo.start();
            same("the file, not its backup", "2", SafeFile.properties(file).getProperty("k"));
            letGo.join();
        }
    }

    @Check("a file edited by hand without its last line's end is read, unless there is a backup")
    void byHand() throws IOException {
        Files.writeString(file, "k=1\nl=2");
        same("read", "2", SafeFile.properties(file).getProperty("l"));
    }

    @Check("a damaged file is replaced by its backup")
    void damaged() throws IOException {
        write("k=1\n");
        write("k=2\n");
        for (String bad : new String[]{"", "\0\0\0\0", "k=2\nother=cu"}) {
            Files.writeString(file, bad);
            same("read from the backup", "1", SafeFile.properties(file).getProperty("k"));
        }
    }
}
