package com.ciwen.app;

import android.graphics.Typeface;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.text.style.StyleSpan;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Colourises the plain-text dictionary format requested by wordDetailPrompt:
 * headword / IPA / forms, part-of-speech groups, examples, translations,
 * collocations and the 易错点 list.
 */
public final class DictionaryDetailRenderer {
    private static final Pattern POS = Pattern.compile("^([A-Za-z]{1,8}\\.)\\s+(.*)$");
    private static final Pattern NUMBERED = Pattern.compile("^(\\d+)[.、]\\s*(.*)$");
    private static final Pattern BULLET = Pattern.compile("^[•\\-*]\\s+(.*)$");
    private static final String[] SECTION_KEYS = {
            "固定搭配", "易错点", "近义词", "反义词", "同义词", "例句", "语法",
            "词性", "释义", "搭配", "用法", "注意", "辨析", "扩展"
    };

    private DictionaryDetailRenderer() {
    }

    public static CharSequence render(String text, int textFg, int mutedFg,
                                      int accentFg, int accentDarkFg, int dangerFg) {
        SpannableStringBuilder out = new SpannableStringBuilder();
        if (text == null || text.isEmpty()) {
            return out;
        }
        String[] lines = text.split("\n", -1);
        boolean headwordDone = false;
        boolean dangerSection = false;
        for (String rawLine : lines) {
            String line = rawLine == null ? "" : rawLine;
            String trimmed = line.trim();
            if (trimmed.isEmpty()) {
                out.append('\n');
                continue;
            }
            if (!headwordDone) {
                appendHeadword(out, line, accentFg, mutedFg);
                headwordDone = true;
                out.append('\n');
                continue;
            }
            if (isSection(trimmed)) {
                int start = out.length();
                out.append(trimmed);
                out.setSpan(new ForegroundColorSpan(accentFg), start, out.length(),
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                out.setSpan(new StyleSpan(Typeface.BOLD), start, out.length(),
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                out.setSpan(new RelativeSizeSpan(1.08f), start, out.length(),
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                dangerSection = trimmed.contains("易错");
                out.append('\n');
                continue;
            }

            Matcher pos = POS.matcher(trimmed);
            if (pos.matches()) {
                int start = out.length();
                out.append(pos.group(1));
                out.setSpan(new ForegroundColorSpan(accentDarkFg), start, out.length(),
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                out.setSpan(new StyleSpan(Typeface.BOLD), start, out.length(),
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                out.append(' ');
                appendPlain(out, pos.group(2), textFg);
                out.append('\n');
                continue;
            }

            Matcher numbered = NUMBERED.matcher(trimmed);
            if (numbered.matches()) {
                int numberColor = dangerSection ? dangerFg : accentFg;
                int start = out.length();
                out.append(numbered.group(1)).append(". ");
                out.setSpan(new ForegroundColorSpan(numberColor), start, out.length(),
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                out.setSpan(new StyleSpan(Typeface.BOLD), start, out.length(),
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                appendMixed(out, numbered.group(2), textFg, mutedFg);
                out.append('\n');
                continue;
            }

            Matcher bullet = BULLET.matcher(trimmed);
            if (bullet.matches()) {
                int start = out.length();
                out.append("•  ");
                out.setSpan(new ForegroundColorSpan(accentFg), start, out.length(),
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                out.setSpan(new StyleSpan(Typeface.BOLD), start, out.length(),
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                appendMixed(out, bullet.group(1), textFg, mutedFg);
                out.append('\n');
                continue;
            }

            appendMixed(out, trimmed, textFg, mutedFg);
            out.append('\n');
        }
        return out;
    }

    private static void appendHeadword(SpannableStringBuilder out, String line,
                                       int accentFg, int mutedFg) {
        String[] parts = line.split("\\t", -1);
        if (parts.length >= 2) {
            int start = out.length();
            out.append(parts[0].trim());
            out.setSpan(new ForegroundColorSpan(accentFg), start, out.length(),
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            out.setSpan(new StyleSpan(Typeface.BOLD), start, out.length(),
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            out.setSpan(new RelativeSizeSpan(1.35f), start, out.length(),
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            out.append("  ");
            if (!parts[1].trim().isEmpty()) {
                int ipaStart = out.length();
                out.append(parts[1].trim());
                out.setSpan(new ForegroundColorSpan(mutedFg), ipaStart, out.length(),
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                out.setSpan(new RelativeSizeSpan(0.95f), ipaStart, out.length(),
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                out.append("  ");
            }
            if (parts.length >= 3 && !parts[2].trim().isEmpty()) {
                int formStart = out.length();
                out.append(parts[2].trim());
                out.setSpan(new ForegroundColorSpan(mutedFg), formStart, out.length(),
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                out.setSpan(new RelativeSizeSpan(0.85f), formStart, out.length(),
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
        } else {
            int start = out.length();
            out.append(line.trim());
            out.setSpan(new ForegroundColorSpan(accentFg), start, out.length(),
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            out.setSpan(new StyleSpan(Typeface.BOLD), start, out.length(),
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            out.setSpan(new RelativeSizeSpan(1.2f), start, out.length(),
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
    }

    private static void appendPlain(SpannableStringBuilder out, String text, int color) {
        int start = out.length();
        out.append(text);
        out.setSpan(new ForegroundColorSpan(color), start, out.length(),
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    }

    /** English gloss stays primary; a Chinese translation is muted. */
    private static void appendMixed(SpannableStringBuilder out, String line,
                                    int textFg, int mutedFg) {
        int firstChinese = -1;
        for (int i = 0; i < line.length(); ) {
            int codePoint = line.codePointAt(i);
            if (Character.UnicodeScript.of(codePoint) == Character.UnicodeScript.HAN) {
                firstChinese = i;
                break;
            }
            i += Character.charCount(codePoint);
        }
        if (firstChinese < 0) {
            appendPlain(out, line, textFg);
        } else {
            if (firstChinese > 0) {
                appendPlain(out, line.substring(0, firstChinese), textFg);
            }
            appendPlain(out, line.substring(firstChinese), mutedFg);
        }
    }

    private static boolean isSection(String line) {
        if (line.length() > 20) {
            return false;
        }
        for (String key : SECTION_KEYS) {
            if (line.startsWith(key)) {
                return true;
            }
        }
        return (line.endsWith("：") || line.endsWith(":")) && line.length() <= 12;
    }
}
