package com.lpfann.forsakenprison;

import org.junit.Test;

import java.io.PrintStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class MessageLogTest {

    private static final class FakeClock implements MessageLog.Clock {
        long now;

        FakeClock(long start) {
            this.now = start;
        }

        @Override
        public long currentTimeMillis() {
            return now;
        }
    }

    @Test
    public void ringBufferKeepsOnlyRecentLinesInOrder() {
        MessageLog log = new MessageLog(3);
        log.addLine("eins");
        log.addLine("zwei");
        log.addLine("drei");
        log.addLine("vier");
        assertEquals(3, log.size());
        assertEquals(Arrays.asList("zwei", "drei", "vier"), log.getRecent(10));
        assertEquals(Arrays.asList("drei", "vier"), log.getRecent(2));
        assertEquals(Arrays.asList("vier"), log.getRecent(1));
        assertTrue(log.getRecent(0).isEmpty());
    }

    @Test
    public void printStreamSplitsLinesAndForwardsToSink() {
        final MessageLog log = new MessageLog(10);
        final List<String> sinked = new ArrayList<>();
        PrintStream ps = log.createPrintStream(new MessageLog.LineSink() {
            @Override
            public void onLine(String line) {
                sinked.add(line);
            }
        });
        ps.println("Hallo Welt");
        ps.print("Teil");
        ps.println(" zwei");
        ps.flush();
        assertEquals(Arrays.asList("Hallo Welt", "Teil zwei"), log.getRecent(10));
        assertEquals(Arrays.asList("Hallo Welt", "Teil zwei"), sinked);
    }

    @Test
    public void visibleLinesExpireAfterTtl() {
        FakeClock clock = new FakeClock(1000);
        MessageLog log = new MessageLog(10, clock);
        log.addLine("alt");
        clock.now = 2000;
        log.addLine("neu");

        assertEquals(Arrays.asList("alt", "neu"), log.getRecentVisible(3, 6500, 6000));
        assertEquals(Arrays.asList("alt", "neu"), log.getRecentVisible(3, 6999, 6000));
        // "alt" ist exakt 6000 ms alt und damit abgelaufen.
        assertEquals(Arrays.asList("neu"), log.getRecentVisible(3, 7000, 6000));
        assertEquals(Arrays.asList("neu"), log.getRecentVisible(3, 7999, 6000));
        assertTrue(log.getRecentVisible(3, 8000, 6000).isEmpty());
    }

    @Test
    public void visibleLinesExposeAgeForFadeBoundary() {
        FakeClock clock = new FakeClock(10000);
        MessageLog log = new MessageLog(10, clock);
        log.addLine("a");
        clock.now = 10500;
        log.addLine("b");

        List<MessageLog.VisibleLine> lines = log.getRecentVisibleLines(3, 15500, 6000);
        assertEquals(2, lines.size());
        assertEquals("a", lines.get(0).getText());
        assertEquals(5500, lines.get(0).getAgeMillis()); // 500 ms Rest => Fade
        assertEquals("b", lines.get(1).getText());
        assertEquals(5000, lines.get(1).getAgeMillis()); // 1000 ms Rest => voll sichtbar

        // Kurz vor der TTL-Grenze sind beide noch sichtbar; genau an der
        // Grenze verschwindet "a", ab 16500 auch "b".
        List<MessageLog.VisibleLine> beforeBoundary = log.getRecentVisibleLines(3, 15999, 6000);
        assertEquals(2, beforeBoundary.size());
        assertEquals("a", beforeBoundary.get(0).getText());
        assertEquals(5999, beforeBoundary.get(0).getAgeMillis());
        List<MessageLog.VisibleLine> atBoundary = log.getRecentVisibleLines(3, 16000, 6000);
        assertEquals(1, atBoundary.size());
        assertEquals("b", atBoundary.get(0).getText());
        assertEquals(5500, atBoundary.get(0).getAgeMillis());
        assertTrue(log.getRecentVisibleLines(3, 16500, 6000).isEmpty());
    }

    @Test
    public void visibleLinesAreNewestLastAndRespectMax() {
        FakeClock clock = new FakeClock(0);
        MessageLog log = new MessageLog(10, clock);
        log.addLine("eins");
        clock.now = 1000;
        log.addLine("zwei");
        clock.now = 2000;
        log.addLine("drei");
        assertEquals(Arrays.asList("zwei", "drei"), log.getRecentVisible(2, 2500, 6000));
        assertEquals(Arrays.asList("drei"), log.getRecentVisible(1, 2500, 6000));
        assertTrue(log.getRecentVisible(0, 2500, 6000).isEmpty());
        assertTrue(log.getRecentVisible(3, 2500, 0).isEmpty());
        assertTrue(log.getRecentVisibleLines(3, 2500, 6000).size() == 3);
    }

    @Test
    public void ringCapacityAppliesToVisibleLinesAndLegacyMethodIgnoresAge() {
        FakeClock clock = new FakeClock(0);
        MessageLog log = new MessageLog(3, clock);
        for (int i = 0; i < 5; i++) {
            clock.now = i * 1000L;
            log.addLine("zeile" + i);
        }
        assertEquals(3, log.size());
        assertEquals(Arrays.asList("zeile2", "zeile3", "zeile4"), log.getRecent(10));
        clock.now = 100000;
        // Alte Legacy-Methode liefert weiterhin alle Pufferzeilen ohne TTL.
        assertEquals(Arrays.asList("zeile2", "zeile3", "zeile4"), log.getRecent(10));
        assertTrue(log.getRecentVisible(3, 100000, 6000).isEmpty());
        log.clear();
        assertEquals(0, log.size());
        assertTrue(log.getRecent(3).isEmpty());
    }
}
