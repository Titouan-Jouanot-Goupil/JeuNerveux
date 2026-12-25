package com.example.app.utils;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

public class FileUtils {

    /** The game's own folder in the player's: saves, keys, worlds, reports. Never JeuNerveux's (.myapp/jeuNerveux), whose saves stay as they are. */
    public static final String GAME_PATH = ".myapp/theDarkCultsHope/";

    public static Path getUserGameDir() throws IOException {
        Path dir = Paths.get(
                System.getProperty("user.home"),
                GAME_PATH
        );
        Files.createDirectories(dir);
        return dir;
    }

    public static Path getUserGameDir(String directory) throws IOException {
        Path dirPath = Paths.get(
                System.getProperty("user.home"),
                GAME_PATH + directory
        );
        Files.createDirectories(dirPath);
        return dirPath;
    }

    public static InputStream loadFile(String directory, String fileName) throws IOException {
        // 1 Try filesystem first (runtime-created files)
        // The root folder is GAME_PATH
        Path filePath = getUserGameDir(directory).resolve(fileName);
        if (Files.exists(filePath)) {
            return Files.newInputStream(filePath);
        }

        // 2 Try classpath (packaged main.java.main.resources)
        // The root folder is resources
        String path = directory + "/" + fileName;
        InputStream is = Thread.currentThread()
                .getContextClassLoader()
                .getResourceAsStream(path.startsWith("/") ? path.substring(1) : path);

        if (is != null) {
            return is;
        }

        throw new FileNotFoundException("File not found: " + path);
    }

    public static InputStream loadFile(String fileName) throws IOException {
        return loadFile("", fileName);
    }

    /**
     * The project's src/main/resources, seen from the game's folder or its parent; null outside the project. Known by its
     * creatures.csv: desktop-gdx has a src/main/resources of its own (the fonts).
     */
    public static Path projectResources() {
        for (String dir : new String[]{"src/main/resources", "../src/main/resources"}) {
            Path p = Path.of(dir);
            if (Files.isRegularFile(p.resolve("creatures.csv"))) {
                return p;
            }
        }
        return null;
    }
}
