package uk.co.getkord;

import java.util.Locale;
import java.util.UUID;

/** Export synthetic duels through the production detector. No player information is used. */
public final class GenerateReplay {
    public static void main(String[] args) {
        Locale.setDefault(Locale.ROOT);
        System.out.print("{");
        for (String sample : new String[]{"duel", "tracking", "bot"}) {
            if (!sample.equals("duel")) System.out.print(",");
            System.out.printf("%n  \"%s\":{", sample);
            for (boolean bedrock : new boolean[]{false, true}) {
                if (bedrock) System.out.print(",");
                System.out.printf("\"%s\":[", bedrock ? "bedrock" : "java");
                emit(sample, bedrock);
                System.out.print("]");
            }
            System.out.print("}");
        }
        System.out.println("\n}");
    }

    private static void emit(String sample, boolean bedrock) {
        var detector = new PvpDetector();
        var target = new UUID(0, 1);
        int tick = 0;
        int[] turns = {0, 6, 13, 18, 14, 6, 1, -5, -11, -6, 3, 10};
        int[] errors = {4, -3, 2, 0, 6, 4, -3, 0, 5, -2, -6, 1};
        for (int pass = 0; pass < (bedrock ? 3 : 2); pass++) {
            if (pass > 0) System.out.print(",");
            System.out.print("{\"hits\":[");
            PvpDetector.Verdict verdict = PvpDetector.Verdict.NONE;
            for (int i = 0; i < turns.length; i++) {
                if (i > 0) System.out.print(",");
                tick += sample.equals("bot") ? 3 : 2 + (i + pass) % 4;
                double bearing = turns[i] * (pass % 2 == 0 ? 1 : -1);
                double error = sample.equals("duel") ? errors[(i + pass) % 12] : .1;
                verdict = detector.strike(new PvpDetector.Strike(tick, tick * 50L, target, bearing,
                        Math.abs(error), .5, 2.4, 40), bedrock, 30);
                System.out.printf("[%d,%.1f,%.1f]", tick, bearing, bearing + error);
            }
            var e = detector.evidence();
            System.out.printf("],\"verdict\":\"%s\",\"aligned\":%d,\"moving\":%d,\"regular\":%d,\"pause\":%d}",
                    verdict, e.aligned(), e.moving(), e.regular(), detector.remaining(tick));
        }
    }
}
