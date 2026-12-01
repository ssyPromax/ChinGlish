package com.ciwen.app;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

/** Small local store: API key, model, lookup history, vocabulary notebook. */
public class SettingsStore {
    private static final String PREF = "ciwen_prefs";
    private static final String K_API_KEY = "api_key";
    private static final String K_MODEL = "model";
    private static final String K_HISTORY = "history";
    private static final String K_VOCAB = "vocab";
    private static final String K_DICT_VERSION = "dict_version";
    private static final String K_DARK_MODE = "dark_mode";
    private static final String K_LAST_UPDATE_CHECK = "last_update_check";
    private static final String K_LAST_NOTIFIED_UPDATE = "last_notified_update";
    private static final String K_PERMISSION_GUIDE_SHOWN = "permission_guide_shown";

    private final SharedPreferences prefs;

    public SettingsStore(Context context) {
        prefs = context.getApplicationContext().getSharedPreferences(PREF, Context.MODE_PRIVATE);
    }

    public static boolean isDarkMode(Context context) {
        return context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
                .getBoolean(K_DARK_MODE, true);
    }

    public boolean isDarkMode() {
        return prefs.getBoolean(K_DARK_MODE, true);
    }

    public void setDarkMode(boolean dark) {
        prefs.edit().putBoolean(K_DARK_MODE, dark).apply();
    }

    public long getLastUpdateCheck() {
        return prefs.getLong(K_LAST_UPDATE_CHECK, 0L);
    }

    public void setLastUpdateCheck(long millis) {
        prefs.edit().putLong(K_LAST_UPDATE_CHECK, millis).apply();
    }

    public boolean isPermissionGuideShown() {
        return prefs.getBoolean(K_PERMISSION_GUIDE_SHOWN, false);
    }

    public void setPermissionGuideShown(boolean shown) {
        prefs.edit().putBoolean(K_PERMISSION_GUIDE_SHOWN, shown).apply();
    }

    public String getLastNotifiedUpdate() {
        return prefs.getString(K_LAST_NOTIFIED_UPDATE, "");
    }

    public void setLastNotifiedUpdate(String version) {
        prefs.edit().putString(K_LAST_NOTIFIED_UPDATE, version == null ? "" : version).apply();
    }

    public String getApiKey() {
        return prefs.getString(K_API_KEY, "").trim();
    }

    public void setApiKey(String value) {
        prefs.edit().putString(K_API_KEY, value == null ? "" : value.trim()).apply();
    }

    public String getModel() {
        String model = prefs.getString(K_MODEL, "").trim();
        return model.isEmpty() ? "deepseek-chat" : model;
    }

    public void setModel(String value) {
        prefs.edit().putString(K_MODEL, value == null ? "" : value.trim()).apply();
    }

    public String getDictVersion() {
        return prefs.getString(K_DICT_VERSION, "");
    }

    public void setDictVersion(String version) {
        prefs.edit().putString(K_DICT_VERSION, version).apply();
    }

    public List<String> getHistory() {
        return readArray(K_HISTORY);
    }

    public void addHistory(String word) {
        if (word == null) {
            return;
        }
        String clean = word.trim();
        if (clean.isEmpty()) {
            return;
        }
        List<String> history = getHistory();
        history.remove(clean);
        history.add(0, clean);
        while (history.size() > 100) {
            history.remove(history.size() - 1);
        }
        writeArray(K_HISTORY, history);
    }

    public void clearHistory() {
        prefs.edit().remove(K_HISTORY).apply();
    }

    public LinkedHashSet<String> getVocab() {
        return new LinkedHashSet<>(readArray(K_VOCAB));
    }

    public boolean isVocab(String word) {
        return word != null && getVocab().contains(word.trim());
    }

    /** Returns true when the word was added, false when it was removed. */
    public boolean toggleVocab(String word) {
        if (word == null) {
            return false;
        }
        String clean = word.trim();
        if (clean.isEmpty()) {
            return false;
        }
        LinkedHashSet<String> words = getVocab();
        boolean added;
        if (words.contains(clean)) {
            words.remove(clean);
            added = false;
        } else {
            words.add(clean);
            added = true;
        }
        writeArray(K_VOCAB, new ArrayList<>(words));
        return added;
    }

    public void removeVocab(String word) {
        if (word == null) {
            return;
        }
        LinkedHashSet<String> words = getVocab();
        if (words.remove(word.trim())) {
            writeArray(K_VOCAB, new ArrayList<>(words));
        }
    }

    public void clearVocab() {
        prefs.edit().remove(K_VOCAB).apply();
    }

    private List<String> readArray(String key) {
        ArrayList<String> out = new ArrayList<>();
        String raw = prefs.getString(key, "");
        if (raw.isEmpty()) {
            return out;
        }
        try {
            JSONArray array = new JSONArray(raw);
            for (int i = 0; i < array.length(); i++) {
                String item = array.optString(i, "");
                if (!item.isEmpty()) {
                    out.add(item);
                }
            }
        } catch (JSONException ignored) {
            // Corrupt value: treat as empty.
        }
        return out;
    }

    private void writeArray(String key, List<String> items) {
        JSONArray array = new JSONArray();
        for (String item : items) {
            array.put(item);
        }
        prefs.edit().putString(key, array.toString()).apply();
    }
}
