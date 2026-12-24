package com.lpfann.forsakenprison;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.io.IOException;
import java.io.ObjectOutputStream;
import java.io.Serializable;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.fail;

public class AtomicSaveFileTest {

    @Rule
    public final TemporaryFolder temporaryFolder = new TemporaryFolder();

    @Test
    public void failedReplacementLeavesPreviousSaveReadable() throws Exception {
        File save = temporaryFolder.newFile("save.ser");
        AtomicSaveFile.writeObject(save, "known-good");

        try {
            AtomicSaveFile.writeObject(save, new FailingSerializable());
            fail("Die fehlerhafte Serialisierung muss gemeldet werden");
        } catch (IOException expected) {
            assertEquals("boom", expected.getMessage());
        }

        assertEquals("known-good", AtomicSaveFile.readObject(save));
        assertFalse(new File(save.getParentFile(), "save.ser.tmp").exists());
    }

    private static final class FailingSerializable implements Serializable {
        private static final long serialVersionUID = 1L;

        private void writeObject(ObjectOutputStream out) throws IOException {
            throw new IOException("boom");
        }
    }
}
