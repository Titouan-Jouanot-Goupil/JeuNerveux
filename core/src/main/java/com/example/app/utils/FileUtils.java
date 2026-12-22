package com.example.app.utils;

import com.example.app.tile.TileMap;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

public class FileUtils {

    public static String GAME_PATH = ".myapp/jeuNerveux/";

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
        // The root folder is user/.myApp/jeuNerveux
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

    public static int[] getMapDimensions(String mapName){
        // COL, ROW, LAYER
        try (InputStream is = loadFile("maps", mapName)) {
            BufferedReader br = new BufferedReader(new InputStreamReader(is));

            String line = br.readLine();
            // GET THE LINE AND FORMAT IT
            while (line.contains("  ")) {
                line = line.replace("  ", " ");
            }
            while (line.startsWith(" ")){
                line = line.substring(1);
            }
            while (line.endsWith(" ")){
                line = line.substring(0, line.length() - 1);
            }

            // GET THE STRINGS FOR EVERY TILES
            String[] colList = line.split(" ");

            // GET THE NUMBERS FOR EVERY LAYER OF A TILE
            String[] layerList = colList[0].split(":");

            // GET THE NUMBER OF LINES
            int lineCount = 1;
            while (br.readLine() != null){
                lineCount++;
            }

            return new int[]{colList.length, lineCount, layerList.length};

        }catch (IOException e){
            e.printStackTrace();
        }

        return null;
    }

    public static void loadMap(TileMap tileMap, String mapName){
        try (InputStream is = loadFile("maps", mapName)) {
            BufferedReader br = new BufferedReader(new InputStreamReader(is));

            int maxWorldCol = tileMap.getMaxCol();
            int maxWorldRow = tileMap.getMaxRow();
            int layerCount = tileMap.getLayerCount();

            int col = 0;
            int row = 0;

            while (col < maxWorldCol && row < maxWorldRow){

                // GET THE LINE AND FORMAT IT
                String line = br.readLine();
                while (line.contains("  ")) {
                    line = line.replace("  ", " ");
                }
                while (line.startsWith(" ")){
                    line = line.substring(1);
                }

                // GET THE STRINGS FOR EVERY TILES
                String[] lineLayerNumbers = line.split(" ");

                while (col < maxWorldCol){

                    // GET THE NUMBERS FOR EVERY LAYER OF A TILE
                    String[] tileLayerNumbers = lineLayerNumbers[col].split(":");
                    for (int layer = 0; layer < layerCount; layer++) {

                        // LAYER VALUE
                        int num = Integer.parseInt(tileLayerNumbers[layer]);
                        tileMap.setTileNum(num, col, row, layer);
                    }

                    col++;
                }

                if (col == maxWorldCol){
                    col = 0;
                    row++;
                }
            }

        }catch (IOException e){
            e.printStackTrace();
        }
    }
}
