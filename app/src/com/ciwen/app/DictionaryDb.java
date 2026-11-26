package com.ciwen.app;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Read-only offline dictionary backed by app/assets/dict.db.
 *
 * words  : English headwords with Chinese senses + IPA + tags
 * forms  : inflected form -> base word
 * zh     : CC-CEDICT Chinese -> English entries
 */
public class DictionaryDb {
    private static final String ASSET = "dict.db";
    private static final String DB_NAME = "dict.db";
    private static final String ASSET_VERSION = "1";

    private static final String WORD_COLUMNS =
            "id, word, ipa, phonetic, translation, tags, exchange, freq, collins, oxford";

    private final Context context;
    private final SettingsStore settings;
    private final File dbFile;

    private SQLiteDatabase db;
    private int wordCount;
    private int zhCount;

    public DictionaryDb(Context context, SettingsStore settings) {
        this.context = context.getApplicationContext();
        this.settings = settings;
        this.dbFile = new File(this.context.getFilesDir(), DB_NAME);
    }

    /** Copies the asset database on first run (or after an asset version bump). */
    public synchronized void ensureReady() throws Exception {
        if (db != null && db.isOpen()) {
            return;
        }
        boolean copyNeeded = !dbFile.exists()
                || dbFile.length() < 1024 * 1024
                || !ASSET_VERSION.equals(settings.getDictVersion());
        if (copyNeeded) {
            File tmp = new File(context.getFilesDir(), DB_NAME + ".tmp");
            InputStream in = context.getAssets().open(ASSET);
            FileOutputStream out = new FileOutputStream(tmp);
            try {
                byte[] buffer = new byte[128 * 1024];
                int read;
                while ((read = in.read(buffer)) > 0) {
                    out.write(buffer, 0, read);
                }
                out.flush();
            } finally {
                try {
                    in.close();
                } catch (Exception ignored) {
                }
                try {
                    out.close();
                } catch (Exception ignored) {
                }
            }
            if (dbFile.exists() && !dbFile.delete()) {
                throw new Exception("无法替换旧词典文件");
            }
            if (!tmp.renameTo(dbFile)) {
                throw new Exception("无法写入词典文件");
            }
            settings.setDictVersion(ASSET_VERSION);
        }
        db = SQLiteDatabase.openDatabase(dbFile.getPath(), null, SQLiteDatabase.OPEN_READONLY);
        wordCount = queryCount("SELECT COUNT(*) FROM words");
        zhCount = queryCount("SELECT COUNT(*) FROM zh");
    }

    public synchronized boolean isReady() {
        return db != null && db.isOpen();
    }

    public int getWordCount() {
        return wordCount;
    }

    public int getZhCount() {
        return zhCount;
    }

    public synchronized void close() {
        if (db != null) {
            try {
                db.close();
            } catch (Exception ignored) {
            }
            db = null;
        }
    }

    private int queryCount(String sql) {
        Cursor c = null;
        try {
            c = db.rawQuery(sql, null);
            if (c.moveToFirst()) {
                return c.getInt(0);
            }
        } catch (Exception ignored) {
        } finally {
            if (c != null) {
                c.close();
            }
        }
        return 0;
    }

    /** Exact word, inflected form, then a few conservative stemming fallbacks. */
    public synchronized Entry lookup(String raw) {
        if (!isReady() || raw == null) {
            return null;
        }
        String query = raw.trim();
        if (query.isEmpty()) {
            return null;
        }
        String lower = query.toLowerCase(Locale.US);

        Entry entry = findWord(query, false);
        if (entry != null) {
            return entry;
        }
        entry = findWord(lower, true);
        if (entry != null) {
            return entry;
        }

        String base = findForm(lower);
        if (base != null) {
            entry = findWord(base, false);
            if (entry == null) {
                entry = findWord(base.toLowerCase(Locale.US), true);
            }
            if (entry != null) {
                entry.matchedForm = query;
                return entry;
            }
        }

        for (String candidate : stemCandidates(lower)) {
            entry = findWord(candidate, true);
            if (entry != null) {
                entry.matchedForm = query;
                return entry;
            }
        }
        return null;
    }

    private Entry findWord(String value, boolean byLower) {
        Cursor c = null;
        try {
            String sql = "SELECT " + WORD_COLUMNS + " FROM words WHERE "
                    + (byLower ? "lower" : "word") + "=? ORDER BY freq LIMIT 1";
            c = db.rawQuery(sql, new String[]{value});
            if (c.moveToFirst()) {
                return readEntry(c);
            }
        } catch (Exception ignored) {
        } finally {
            if (c != null) {
                c.close();
            }
        }
        return null;
    }

    private String findForm(String form) {
        Cursor c = null;
        try {
            c = db.rawQuery("SELECT base FROM forms WHERE form=?", new String[]{form});
            if (c.moveToFirst()) {
                return c.getString(0);
            }
        } catch (Exception ignored) {
        } finally {
            if (c != null) {
                c.close();
            }
        }
        return null;
    }

    private Entry readEntry(Cursor c) {
        Entry entry = new Entry();
        entry.id = c.getInt(0);
        entry.word = c.getString(1);
        entry.ipa = c.getString(2);
        entry.phonetic = c.getString(3);
        entry.translation = c.getString(4);
        entry.tags = c.getString(5);
        entry.exchange = c.getString(6);
        entry.freq = c.getInt(7);
        entry.collins = c.getInt(8);
        entry.oxford = c.getInt(9);
        return entry;
    }

    /** Conservative base-form guesses, used only when the forms table misses. */
    private List<String> stemCandidates(String word) {
        List<String> out = new ArrayList<>();
        if (word.length() < 3) {
            return out;
        }
        if (word.endsWith("'s")) {
            out.add(word.substring(0, word.length() - 2));
        }
        if (word.endsWith("ies") && word.length() > 4) {
            out.add(word.substring(0, word.length() - 3) + "y");
        }
        if (word.endsWith("ves") && word.length() > 4) {
            String stem = word.substring(0, word.length() - 3);
            out.add(stem + "f");
            out.add(stem + "fe");
        }
        if (word.endsWith("es") && word.length() > 4) {
            out.add(word.substring(0, word.length() - 2));
        }
        if (word.endsWith("s") && !word.endsWith("ss") && word.length() > 3) {
            out.add(word.substring(0, word.length() - 1));
        }
        if (word.endsWith("ied") && word.length() > 4) {
            out.add(word.substring(0, word.length() - 3) + "y");
        }
        if (word.endsWith("ed") && word.length() > 4) {
            String stem = word.substring(0, word.length() - 2);
            out.add(stem);
            out.add(word.substring(0, word.length() - 1));
            if (stem.length() > 2 && stem.charAt(stem.length() - 1) == stem.charAt(stem.length() - 2)) {
                out.add(stem.substring(0, stem.length() - 1));
            }
        }
        if (word.endsWith("ing") && word.length() > 5) {
            String stem = word.substring(0, word.length() - 3);
            out.add(stem);
            out.add(stem + "e");
            if (stem.length() > 2 && stem.charAt(stem.length() - 1) == stem.charAt(stem.length() - 2)) {
                out.add(stem.substring(0, stem.length() - 1));
            }
        }
        if (word.endsWith("est") && word.length() > 5) {
            out.add(word.substring(0, word.length() - 3));
            out.add(word.substring(0, word.length() - 2));
        }
        if (word.endsWith("er") && word.length() > 4) {
            out.add(word.substring(0, word.length() - 2));
            out.add(word.substring(0, word.length() - 1));
        }
        return out;
    }

    public synchronized List<Entry> suggest(String raw, int limit) {
        List<Entry> out = new ArrayList<>();
        if (!isReady() || raw == null) {
            return out;
        }
        String prefix = raw.trim().toLowerCase(Locale.US);
        if (prefix.isEmpty()) {
            return out;
        }
        Cursor c = null;
        try {
            c = db.rawQuery(
                    "SELECT " + WORD_COLUMNS + " FROM words WHERE lower LIKE ? ORDER BY freq LIMIT ?",
                    new String[]{prefix + "%", String.valueOf(limit)});
            while (c.moveToNext()) {
                out.add(readEntry(c));
            }
        } catch (Exception ignored) {
        } finally {
            if (c != null) {
                c.close();
            }
        }
        return out;
    }

    public synchronized List<ZhEntry> lookupZh(String raw, int limit) {
        List<ZhEntry> out = new ArrayList<>();
        if (!isReady() || raw == null) {
            return out;
        }
        String term = raw.trim();
        if (term.isEmpty()) {
            return out;
        }
        Cursor c = null;
        try {
            c = db.rawQuery(
                    "SELECT id, term, traditional, pinyin, definition FROM zh "
                            + "WHERE term=? OR traditional=? ORDER BY LENGTH(definition), id LIMIT ?",
                    new String[]{term, term, String.valueOf(limit)});
            while (c.moveToNext()) {
                out.add(readZh(c));
            }
        } catch (Exception ignored) {
        } finally {
            if (c != null) {
                c.close();
            }
        }
        return out;
    }

    public synchronized List<ZhEntry> suggestZh(String raw, int limit) {
        List<ZhEntry> out = new ArrayList<>();
        if (!isReady() || raw == null) {
            return out;
        }
        String prefix = raw.trim();
        if (prefix.isEmpty()) {
            return out;
        }
        Cursor c = null;
        try {
            c = db.rawQuery(
                    "SELECT id, term, traditional, pinyin, definition FROM zh "
                            + "WHERE term LIKE ? ORDER BY length(term), id LIMIT ?",
                    new String[]{prefix + "%", String.valueOf(limit)});
            while (c.moveToNext()) {
                out.add(readZh(c));
            }
        } catch (Exception ignored) {
        } finally {
            if (c != null) {
                c.close();
            }
        }
        return out;
    }

    public synchronized ZhEntry byId(int id) {
        if (!isReady()) {
            return null;
        }
        Cursor c = null;
        try {
            c = db.rawQuery(
                    "SELECT id, term, traditional, pinyin, definition FROM zh WHERE id=?",
                    new String[]{String.valueOf(id)});
            if (c.moveToFirst()) {
                return readZh(c);
            }
        } catch (Exception ignored) {
        } finally {
            if (c != null) {
                c.close();
            }
        }
        return null;
    }

    private ZhEntry readZh(Cursor c) {
        ZhEntry entry = new ZhEntry();
        entry.id = c.getInt(0);
        entry.term = c.getString(1);
        entry.traditional = c.getString(2);
        entry.pinyin = c.getString(3);
        entry.definition = c.getString(4);
        return entry;
    }

    public static class Entry {
        public int id;
        public String word;
        public String ipa;
        public String phonetic;
        public String translation;
        public String tags;
        public String exchange;
        public int freq;
        public int collins;
        public int oxford;
        /** Filled when the query was an inflected form (e.g. ran -> run). */
        public String matchedForm;

        public String displayIpa() {
            if (ipa != null && !ipa.isEmpty()) {
                return ipa;
            }
            if (phonetic != null && !phonetic.isEmpty()) {
                return "/" + phonetic + "/";
            }
            return "";
        }

        public String tagsDisplay() {
            StringBuilder sb = new StringBuilder();
            if (tags != null) {
                String[] parts = tags.split(" ");
                for (String part : parts) {
                    String label = tagLabel(part);
                    if (label != null) {
                        if (sb.length() > 0) {
                            sb.append(" · ");
                        }
                        sb.append(label);
                    }
                }
            }
            if (collins > 0) {
                if (sb.length() > 0) {
                    sb.append(" · ");
                }
                sb.append("柯林斯").append(collins).append("星");
            }
            if (oxford > 0) {
                if (sb.length() > 0) {
                    sb.append(" · ");
                }
                sb.append("牛津3000");
            }
            return sb.toString();
        }

        private static String tagLabel(String code) {
            if (code == null) {
                return null;
            }
            switch (code) {
                case "zk":
                    return "中考";
                case "gk":
                    return "高考";
                case "cet4":
                    return "四级";
                case "cet6":
                    return "六级";
                case "ky":
                    return "考研";
                case "toefl":
                    return "托福";
                case "ielts":
                    return "雅思";
                case "gre":
                    return "GRE";
                default:
                    return null;
            }
        }

        public String formsDisplay() {
            if (exchange == null || exchange.isEmpty()) {
                return "";
            }
            StringBuilder sb = new StringBuilder();
            for (String item : exchange.split("/")) {
                int split = item.indexOf(':');
                if (split <= 0) {
                    continue;
                }
                String code = item.substring(0, split);
                String value = item.substring(split + 1).trim();
                if (value.isEmpty()) {
                    continue;
                }
                String label = formLabel(code);
                if (label == null) {
                    continue;
                }
                if (sb.length() > 0) {
                    sb.append(" · ");
                }
                sb.append(label).append(' ').append(value);
                if (sb.length() > 120) {
                    break;
                }
            }
            return sb.toString();
        }

        private static String formLabel(String code) {
            switch (code) {
                case "p":
                    return "过去式";
                case "d":
                    return "过去分词";
                case "i":
                    return "现在分词";
                case "3":
                    return "第三人称";
                case "s":
                    return "复数";
                case "r":
                    return "比较级";
                case "t":
                    return "最高级";
                default:
                    return null;
            }
        }
    }

    public static class ZhEntry {
        public int id;
        public String term;
        public String traditional;
        public String pinyin;
        public String definition;

        /** Short one-line gloss for suggestion rows. */
        public String shortDefinition() {
            if (definition == null) {
                return "";
            }
            String text = definition.replace('\n', ' ').trim();
            if (text.length() > 60) {
                text = text.substring(0, 60) + "…";
            }
            return text;
        }
    }
}
