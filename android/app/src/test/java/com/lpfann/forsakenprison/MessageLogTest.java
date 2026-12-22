package com.lpfann.forsakenprison;

import org.junit.Test;

import java.io.PrintStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class MessageLogTest {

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
}
