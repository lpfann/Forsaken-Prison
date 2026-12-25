package com.lpfann.forsakenprison;

import android.content.Context;
import android.content.SharedPreferences;

/** Vermächtnis in eigenen SharedPreferences; commit() überlebt ein Prozess-Ende. */
final class LegacyPrefs implements LegacyBank.Store {

    private final SharedPreferences prefs;

    LegacyPrefs(Context context) {
        prefs = context.getSharedPreferences("legacy", Context.MODE_PRIVATE);
    }

    @Override
    public String read() {
        return prefs.getString("profile", null);
    }

    @Override
    public void write(String value) {
        if (!prefs.edit().putString("profile", value).commit()) {
            android.util.Log.w("ForsakenPrison", "Vermächtnis konnte nicht gespeichert werden");
        }
    }
}
