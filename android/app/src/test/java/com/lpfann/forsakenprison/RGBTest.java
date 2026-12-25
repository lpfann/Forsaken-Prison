package com.lpfann.forsakenprison;

import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;

import Spiel.model.RGB;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

public class RGBTest {

    @Test
    public void constantsHaveAwtColorValuesAndAreDistinct() {
        assertEquals(new RGB(255, 0, 0), RGB.RED);
        assertEquals(new RGB(0, 255, 0), RGB.GREEN);
        assertEquals(new RGB(255, 255, 0), RGB.YELLOW);
        assertEquals(new RGB(0, 255, 255), RGB.CYAN);

        assertNotEquals(RGB.RED, RGB.GREEN);
        assertNotEquals(RGB.GREEN, RGB.YELLOW);
        assertNotEquals(RGB.YELLOW, RGB.CYAN);
        assertEquals(4, new java.util.HashSet<>(java.util.Arrays.asList(
                RGB.RED, RGB.GREEN, RGB.YELLOW, RGB.CYAN)).size());
    }

    @Test
    public void gettersEqualsHashCode() {
        RGB a = new RGB(12, 34, 56);
        RGB b = new RGB(12, 34, 56);
        assertEquals(a, b);
        assertEquals(a.hashCode(), b.hashCode());
        assertEquals(12, a.getR());
        assertEquals(34, a.getG());
        assertEquals(56, a.getB());
        assertEquals("RGB(12, 34, 56)", a.toString());
    }

    @Test
    public void serializationRoundTrip() throws Exception {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        try (ObjectOutputStream out = new ObjectOutputStream(bos)) {
            out.writeObject(RGB.CYAN);
        }
        RGB read;
        try (ObjectInputStream in = new ObjectInputStream(new ByteArrayInputStream(bos.toByteArray()))) {
            read = (RGB) in.readObject();
        }
        assertEquals(RGB.CYAN, read);
        assertTrue(read.getG() == 255 && read.getB() == 255);
    }
}
