package com.ciwen.app;

import android.graphics.Typeface;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.BackgroundColorSpan;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.text.style.StyleSpan;
import android.text.style.TypefaceSpan;
import android.text.style.UnderlineSpan;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Small Markdown renderer that also colours headings, bold text and list markers. */
public final class MarkdownRenderer {
    private static final Pattern INLINE = Pattern.compile(
            "`([^`]+)`"
                    + "|\\*\\*([^*]+)\\*\\*"
                    + "|\\[([^\\]]+)\\]\\(([^)]+)\\)"
                    + "|\\*([^*\\n]+)\\*");

    private static final Pattern HEADER = Pattern.compile("^(#{1,4})\\s+(.*)$");
    private static final Pattern BULLET = Pattern.compile("^\\s*[-*+]\\s+(.*)$");
    private static final Pattern ORDERED = Pattern.compile("^\\s*(\\d+)[.)、]\\s+(.*)$");

    private MarkdownRenderer() {
    }

    public static CharSequence render(String markdown, int codeBg, int codeFg,
                                      int linkFg, int quoteFg, int ruleFg,
                                      int headingFg, int boldFg, int bulletFg) {
        SpannableStringBuilder out = new SpannableStringBuilder();
        if (markdown == null || markdown.isEmpty()) {
            return out;
        }
        String[] lines = markdown.split("\n", -1);
        boolean inCode = false;
        for (String rawLine : lines) {
            String line = rawLine == null ? "" : rawLine;
            String trimmed = line.trim();
            if (trimmed.startsWith("```")) {
                inCode = !inCode;
                if (out.length() > 0 && out.charAt(out.length() - 1) != '\n') {
                    out.append('\n');
                }
                continue;
            }
            if (inCode) {
                int start = out.length();
                out.append(line);
                if (out.length() > start) {
                    out.setSpan(new TypefaceSpan("monospace"), start, out.length(),
                            Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    out.setSpan(new BackgroundColorSpan(codeBg), start, out.length(),
                            Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    out.setSpan(new ForegroundColorSpan(codeFg), start, out.length(),
                            Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                }
                out.append('\n');
                continue;
            }

            if (out.length() > 0 && out.charAt(out.length() - 1) != '\n') {
                out.append('\n');
            }

            if (trimmed.isEmpty()) {
                out.append('\n');
                continue;
            }
            if (trimmed.matches("^([-*_])\\1{2,}$")) {
                int start = out.length();
                out.append("────────");
                out.setSpan(new ForegroundColorSpan(ruleFg), start, out.length(),
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                out.append('\n');
                continue;
            }
            if (trimmed.startsWith("> ")) {
                int start = out.length();
                out.append("│  ");
                out.setSpan(new ForegroundColorSpan(quoteFg), start, out.length(),
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                int bodyStart = out.length();
                out.append(trimmed.substring(2).trim());
                out.setSpan(new ForegroundColorSpan(quoteFg), bodyStart, out.length(),
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                out.setSpan(new StyleSpan(Typeface.ITALIC), bodyStart, out.length(),
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                out.append('\n');
                continue;
            }

            Matcher header = HEADER.matcher(trimmed);
            if (header.matches()) {
                int level = header.group(1).length();
                int start = out.length();
                out.append(header.group(2).trim());
                out.setSpan(new StyleSpan(Typeface.BOLD), start, out.length(),
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                out.setSpan(new ForegroundColorSpan(headingFg), start, out.length(),
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                float scale = level == 1 ? 1.35f : level == 2 ? 1.22f
                        : level == 3 ? 1.12f : 1.04f;
                out.setSpan(new RelativeSizeSpan(scale), start, out.length(),
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                out.append('\n');
                continue;
            }

            Matcher bullet = BULLET.matcher(line);
            if (bullet.matches()) {
                int start = out.length();
                out.append("•  ");
                out.setSpan(new ForegroundColorSpan(bulletFg), start, out.length(),
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                out.setSpan(new StyleSpan(Typeface.BOLD), start, out.length(),
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                appendInline(out, bullet.group(1), codeBg, codeFg, linkFg, boldFg);
                out.append('\n');
                continue;
            }

            Matcher ordered = ORDERED.matcher(line);
            if (ordered.matches()) {
                int start = out.length();
                out.append(ordered.group(1)).append(".  ");
                out.setSpan(new ForegroundColorSpan(bulletFg), start, out.length(),
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                out.setSpan(new StyleSpan(Typeface.BOLD), start, out.length(),
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                appendInline(out, ordered.group(2), codeBg, codeFg, linkFg, boldFg);
                out.append('\n');
                continue;
            }

            appendInline(out, line, codeBg, codeFg, linkFg, boldFg);
            out.append('\n');
        }
        return out;
    }

    private static void appendInline(SpannableStringBuilder out, String line,
                                     int codeBg, int codeFg, int linkFg, int boldFg) {
        Matcher matcher = INLINE.matcher(line);
        int last = 0;
        while (matcher.find()) {
            if (matcher.start() > last) {
                out.append(line, last, matcher.start());
            }
            if (matcher.group(1) != null) {
                int start = out.length();
                out.append(matcher.group(1));
                out.setSpan(new TypefaceSpan("monospace"), start, out.length(),
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                out.setSpan(new BackgroundColorSpan(codeBg), start, out.length(),
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                out.setSpan(new ForegroundColorSpan(codeFg), start, out.length(),
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            } else if (matcher.group(2) != null) {
                int start = out.length();
                out.append(matcher.group(2));
                out.setSpan(new StyleSpan(Typeface.BOLD), start, out.length(),
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                out.setSpan(new ForegroundColorSpan(boldFg), start, out.length(),
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            } else if (matcher.group(3) != null) {
                int start = out.length();
                out.append(matcher.group(3));
                out.setSpan(new ForegroundColorSpan(linkFg), start, out.length(),
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                out.setSpan(new UnderlineSpan(), start, out.length(),
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            } else if (matcher.group(5) != null) {
                int start = out.length();
                out.append(matcher.group(5));
                out.setSpan(new StyleSpan(Typeface.ITALIC), start, out.length(),
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            last = matcher.end();
        }
        if (last < line.length()) {
            out.append(line, last, line.length());
        }
    }
}
