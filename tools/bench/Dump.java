// tools/bench/Dump.java (4.18.1): ASCII map of world tiles, to see where bots stand stuck ([ROAD] lines give the tile).
// Run: "$JAVA_HOME/bin/java" -cp "build/classes/java/main;build/resources/main" tools/bench/Dump.java \
//   <home>/.myapp/jeuNerveux/worlds/world x0 y0 x1 y1 [col,row=char ...]   (# solid, ~ water, . free)
import com.example.app.tile.TileRegistry; import com.example.app.world.WorldFormat; import java.nio.file.*;
// Dump <worldDir> x0 y0 x1 y1 [c,r=ch ...]: ASCII tiles, # solid, . free, marks on top
public class Dump { public static void main(String[] a) {
  Path d = Paths.get(a[0]); int x0 = Integer.parseInt(a[1]), y0 = Integer.parseInt(a[2]), x1 = Integer.parseInt(a[3]), y1 = Integer.parseInt(a[4]);
  int R = WorldFormat.REGION; java.util.Map<String, byte[][]> cache = new java.util.HashMap<>();
  for (int r = y0; r <= y1; r++) { StringBuilder sb = new StringBuilder(String.format("%4d ", r));
    for (int c = x0; c <= x1; c++) { char ch = 0;
      for (int i = 5; i < a.length; i++) { String[] q = a[i].split("[,=]"); if (Integer.parseInt(q[0]) == c && Integer.parseInt(q[1]) == r) ch = q[2].charAt(0); }
      if (ch == 0) { int rx = c / R, ry = r / R; byte[][] L = cache.computeIfAbsent(rx + "_" + ry, k -> WorldFormat.readRegion(d, rx, ry)); int li = (c % R) + (r % R) * R;
        boolean s = TileRegistry.isSolid(L[0][li] & 255) || TileRegistry.isSolid(L[1][li] & 255) || TileRegistry.isSolid(L[2][li] & 255);
        ch = s ? '#' : (L[0][li] & 255) == com.example.app.tile.Tiles.WATER ? '~' : '.'; }
      sb.append(ch); }
    System.out.println(sb); } } }
