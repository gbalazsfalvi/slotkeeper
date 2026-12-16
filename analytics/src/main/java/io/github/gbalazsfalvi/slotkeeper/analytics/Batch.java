package io.github.gbalazsfalvi.slotkeeper.analytics;

import java.io.*;
import java.lang.management.ManagementFactory;
import java.util.*;

/** Offline bridge using the exact same Java implementation as the product. */
public final class Batch {
  private Batch() {}

  /**
   * Evaluate six causal snapshots of each episode.
   *
   * @param args optional final flag for a single end-of-hour snapshot
   * @throws IOException on an interrupted measurement
   */
  public static void main(String[] args) throws IOException {
    var input = new BufferedReader(new InputStreamReader(System.in));
    var out = new BufferedWriter(new OutputStreamWriter(System.out));
    var bean = ManagementFactory.getThreadMXBean();
    String line;
    while ((line = input.readLine()) != null) {
      var stream = new ArrayList<Event>();
      for (String token : line.split(" ")) {
        String[] p = token.split(",");
        stream.add(new Event(Long.parseLong(p[0]), p[1], p[2], p[3], p[4], Integer.parseInt(p[5])));
      }
      for (int end = args.length == 1 && args[0].equals("final") ? 3600 : 600;
          end <= 3600;
          end += 600) {
        var features = Behaviour.window(stream, end, 3600);
        long c = bean.getCurrentThreadCpuTime(), start = System.nanoTime();
        int rule = Behaviour.rules(features);
        long mid = System.nanoTime();
        double fuzzy = Behaviour.fuzzy(features).score();
        long finish = System.nanoTime(), cpu = bean.getCurrentThreadCpuTime() - c;
        for (double value : features.vector()) out.write(value + ",");
        out.write(
            rule + "," + fuzzy + "," + (mid - start) + "," + (finish - mid) + "," + cpu + "\n");
      }
    }
    out.flush();
  }
}
