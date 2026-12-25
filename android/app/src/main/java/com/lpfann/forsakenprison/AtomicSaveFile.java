package com.lpfann.forsakenprison;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;

/**
 * Prozessintern serialisierter, atomarer Dateizugriff für Spielstände.
 * Alle Controller (auch während einer Activity-Neuerzeugung) teilen diese Sperre.
 */
final class AtomicSaveFile {

    private AtomicSaveFile() {
    }

    static synchronized void writeObject(File saveFile, Object value) throws IOException {
        File dir = saveFile.getParentFile();
        if (dir != null && !dir.exists() && !dir.mkdirs() && !dir.isDirectory()) {
            throw new IOException("Speicherverzeichnis konnte nicht erstellt werden");
        }
        File tmp = dir == null
                ? new File(saveFile.getName() + ".tmp")
                : new File(dir, saveFile.getName() + ".tmp");
        boolean renamed = false;
        try {
            if (tmp.exists() && !tmp.delete()) {
                throw new IOException("Temporären Spielstand konnte nicht ersetzt werden");
            }
            try (FileOutputStream fileOut = new FileOutputStream(tmp);
                 ObjectOutputStream out = new ObjectOutputStream(
                         new BufferedOutputStream(fileOut))) {
                out.writeObject(value);
                out.flush();
                // onPause muss die Daten vor einem möglichen Process Kill auf Platte haben.
                fileOut.getFD().sync();
            }
            // Android/Linux ersetzt renameTo atomar; das alte File wird nicht vorher gelöscht.
            if (!tmp.renameTo(saveFile)) {
                throw new IOException("Umbenennen der Speicherdatei fehlgeschlagen");
            }
            renamed = true;
        } finally {
            if (!renamed && tmp.exists()) {
                tmp.delete();
            }
        }
    }

    static synchronized Object readObject(File saveFile)
            throws IOException, ClassNotFoundException {
        try (ObjectInputStream in = new ObjectInputStream(
                new BufferedInputStream(new FileInputStream(saveFile)))) {
            return in.readObject();
        }
    }
}
