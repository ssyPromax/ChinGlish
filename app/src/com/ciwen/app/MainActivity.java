package com.ciwen.app;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.speech.tts.TextToSpeech;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class MainActivity extends Activity {
    private static final int MAX_CONTEXT_MESSAGES = 16;
    private static final String GITHUB_REPO_URL = "https://github.com/ssyPromax/ChinGlish";
    private static final String GITHUB_RELEASES_API =
            "https://api.github.com/repos/ssyPromax/ChinGlish/releases/latest";
    private static final String UPDATE_CHANNEL_ID = "app_updates";
    private static final int UPDATE_NOTIFICATION_ID = 1400;
    private static final int REQUEST_POST_NOTIFICATIONS = 1001;
    private static final long UPDATE_CHECK_INTERVAL_MS = 12L * 60L * 60L * 1000L;
    private static final Pattern ENGLISH_WORD =
            Pattern.compile("[A-Za-z][A-Za-z'’\\-]{1,}");
    private static final String[] ENGLISH_STOP_WORDS = {
            "a", "an", "the", "to", "of", "in", "on", "at", "for", "from", "by", "with",
            "and", "or", "but", "is", "are", "was", "were", "be", "been", "being",
            "this", "that", "these", "those", "it", "its", "as", "if", "then", "than",
            "so", "such", "one", "two", "three", "four", "five", "used", "use", "also",
            "see", "variant", "old", "surname", "cl", "classifier", "lit", "fig", "etc",
            "sb", "sth", "same", "kind", "part", "make", "made", "into", "about", "over",
            "under", "up", "down", "out", "off", "not", "no", "yes", "can", "may", "will",
            "would", "should", "could", "have", "has", "had", "do", "does", "did"
    };

    private static final String SYSTEM_PROMPT =
            "你是「ChinGlish」App 里的中英双语词典与语言学习助手。用户先用完全离线的本地词典查词，"
                    + "需要更深入的解释时才向你提问。\n"
                    + "请遵守：\n"
                    + "1. 默认用简体中文回答；用户明确要求英文时用英文。\n"
                    + "2. 直接给结果，不寒暄、不复述问题；释义、翻译、语法、造句都要准确、地道、简洁。\n"
                    + "3. 当用户直接查询英文单词/短语，或要求词条详解时，严格按下面的纯文本结构输出：\n"
                    + "   第一行：单词<Tab>音标<Tab>词形变化（如过去式/过去分词/现在分词、复数、比较级/最高级；没有则留空）；\n"
                    + "   然后按词性分组：每个词性先写“词性. 中文释义”，下一行英文例句，再下一行中文翻译；"
                    + "每个词性至少一个例句，义项差别明显时可多给一个；\n"
                    + "   接着逐行列出固定搭配“搭配 中文释义”，每个搭配下面各给英文例句和中文翻译；\n"
                    + "   最后写“易错点”编号列表；如果有近义词/反义词，另起一节编号列出。\n"
                    + "   词条格式要求纯文本，不要使用 Markdown 列表符号，不要输出“//”注释，不要解释格式本身。\n"
                    + "4. 其他问题可以使用少量 Markdown（粗体、列表、代码），不要堆砌标题。\n"
                    + "5. 不确定的信息要明确说明，不要编造。\n"
                    + "6. 当用户直接发来一个完整句子或段落（不是问题、指令或单词）时，"
                    + "把它当作待翻译/语法分析的语言材料：先翻译，再分析语法结构和重点词汇，"
                    + "不要当作普通聊天，也不要反问。";

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final List<ChatMessage> conversation = new ArrayList<>();
    private ExecutorService worker;

    private SettingsStore settings;
    private DictionaryDb dict;
    private DeepSeekClient deepSeek;
    private TextToSpeech tts;
    private boolean ttsReady;

    private EditText input;
    private ImageView sendButton;
    private TextView emptyHint;
    private TextView setupBanner;
    private ImageView btnMore;
    private ImageView btnTheme;
    private View btnNewChat;
    private View btnVocab;
    private View btnHistory;
    private View sectionHeader;
    private ScrollView mainScroll;
    private LinearLayout lookupPanel;
    private LinearLayout chatContainer;
    private LinearLayout chipRow;
    private HorizontalScrollView chipScroll;

    private String currentQuery = "";
    private boolean dictReady;
    private boolean dictionaryFailed;
    private int lookupSeq;
    private Runnable pendingLookup;
    private boolean firstIntentHandled;

    private DictionaryDb.Entry currentEntry;
    private String chipContext;
    private String chipKind;

    private boolean streaming;
    private boolean receivedContent;
    private boolean wordDetailReply;
    private TextView streamingBubble;
    private StringBuilder streamingText;
    private long lastScrollAt;
    private boolean pendingAutoKeyboard;
    private Runnable pendingHistory;
    private UpdateInfo pendingNotificationUpdate;
    private UpdateInfo pendingInAppUpdate;
    private AlertDialog permissionGuideDialog;
    private TextView permissionGuideStatus;

    @Override
    protected void attachBaseContext(Context newBase) {
        boolean dark = SettingsStore.isDarkMode(newBase);
        Configuration config = new Configuration(newBase.getResources().getConfiguration());
        config.uiMode = (config.uiMode & ~Configuration.UI_MODE_NIGHT_MASK)
                | (dark ? Configuration.UI_MODE_NIGHT_YES : Configuration.UI_MODE_NIGHT_NO);
        super.attachBaseContext(newBase.createConfigurationContext(config));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        settings = new SettingsStore(this);
        deepSeek = new DeepSeekClient();
        dict = new DictionaryDb(this, settings);
        worker = Executors.newSingleThreadExecutor();

        bindViews();
        setupListeners();
        updateThemeButton();
        initTts();
        loadDictionary();

        boolean shared = handleIntent(getIntent());
        updateSetupBanner();
        refreshEmptyHint();
        updateSendButton();

        if (!shared) {
            pendingAutoKeyboard = true;
            input.requestFocus();
        }

        handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (!isFinishing() && settings != null && !settings.isPermissionGuideShown()) {
                    settings.setPermissionGuideShown(true);
                    showPermissionGuide();
                }
            }
        }, 700);
    }

    @Override
    protected void onResume() {
        super.onResume();
        maybeCheckForUpdates();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus && pendingAutoKeyboard) {
            pendingAutoKeyboard = false;
            input.requestFocus();
            handler.postDelayed(new Runnable() {
                @Override
                public void run() {
                    if (!isFinishing()) {
                        showKeyboard();
                    }
                }
            }, 150);
        }
    }

    private void bindViews() {
        input = findViewById(R.id.inputSearch);
        sendButton = findViewById(R.id.btnSend);
        emptyHint = findViewById(R.id.emptyHint);
        setupBanner = findViewById(R.id.setupBanner);
        btnMore = findViewById(R.id.btnMore);
        btnTheme = findViewById(R.id.btnTheme);
        btnNewChat = findViewById(R.id.btnNewChat);
        btnVocab = findViewById(R.id.btnVocab);
        btnHistory = findViewById(R.id.btnHistory);
        sectionHeader = findViewById(R.id.sectionHeader);
        mainScroll = findViewById(R.id.mainScroll);
        lookupPanel = findViewById(R.id.lookupPanel);
        chatContainer = findViewById(R.id.chatContainer);
        chipRow = findViewById(R.id.chipRow);
        chipScroll = findViewById(R.id.chipScroll);
    }

    private void setupListeners() {
        input.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                cancelPendingHistory();
                currentQuery = s == null ? "" : s.toString().trim();
                sectionHeader.setVisibility(currentQuery.isEmpty() ? View.VISIBLE : View.GONE);
                if (currentQuery.isEmpty()) {
                    lookupSeq++;
                    clearLookup();
                    refreshEmptyHint();
                } else {
                    scheduleLookup();
                }
            }
        });

        input.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override
            public boolean onEditorAction(TextView v, int actionId, android.view.KeyEvent event) {
                if (actionId == EditorInfo.IME_ACTION_SEND || actionId == EditorInfo.IME_ACTION_DONE) {
                    if (!streaming) {
                        sendCurrentInput();
                    }
                    return true;
                }
                return false;
            }
        });

        sendButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (streaming) {
                    stopStreaming();
                } else {
                    sendCurrentInput();
                }
            }
        });

        setupBanner.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showSettingsDialog();
            }
        });

        btnMore.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showOverflowMenu();
            }
        });

        btnTheme.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                settings.setDarkMode(!settings.isDarkMode());
                recreate();
            }
        });

        btnNewChat.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                newChat();
            }
        });

        btnVocab.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showVocabDialog();
            }
        });

        btnHistory.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showHistoryDialog();
            }
        });
    }

    private void updateThemeButton() {
        boolean dark = settings.isDarkMode();
        btnTheme.setImageResource(dark ? R.drawable.ic_sun : R.drawable.ic_moon);
        btnTheme.setContentDescription(getString(
                dark ? R.string.switch_to_light : R.string.switch_to_dark));
    }

    private void loadDictionary() {
        emptyHint.setText(R.string.dict_loading);
        worker.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    dict.ensureReady();
                    handler.post(new Runnable() {
                        @Override
                        public void run() {
                            dictReady = true;
                            dictionaryFailed = false;
                            refreshEmptyHint();
                            if (!currentQuery.isEmpty()) {
                                scheduleLookup();
                            }
                        }
                    });
                } catch (final Exception e) {
                    handler.post(new Runnable() {
                        @Override
                        public void run() {
                            dictReady = false;
                            dictionaryFailed = true;
                            emptyHint.setText(getString(R.string.dict_error)
                                    + (e.getMessage() == null ? "" : e.getMessage()));
                            emptyHint.setVisibility(View.VISIBLE);
                        }
                    });
                }
            }
        });
    }

    private void updateSetupBanner() {
        setupBanner.setVisibility(settings.getApiKey().isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void refreshEmptyHint() {
        boolean hasLookup = lookupPanel.getVisibility() == View.VISIBLE
                && lookupPanel.getChildCount() > 0;
        boolean hasChat = chatContainer.getChildCount() > 0;
        if (dictReady || hasLookup || hasChat) {
            emptyHint.setVisibility(View.GONE);
            return;
        }
        if (dictionaryFailed) {
            emptyHint.setVisibility(View.VISIBLE);
            return;
        }
        emptyHint.setText(R.string.dict_loading);
        emptyHint.setVisibility(View.VISIBLE);
    }

    /** Returns true when launched with selected/shared text. */
    private boolean handleIntent(Intent intent) {
        if (intent == null) {
            return false;
        }
        String shared = null;
        String action = intent.getAction();
        if (Intent.ACTION_SEND.equals(action)) {
            shared = intent.getStringExtra(Intent.EXTRA_TEXT);
        } else if (Intent.ACTION_PROCESS_TEXT.equals(action)) {
            CharSequence text = intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT);
            if (text != null) {
                shared = text.toString();
            }
        }
        if (shared != null && !shared.trim().isEmpty()) {
            input.setText(shared.trim());
            input.setSelection(input.getText().length());
            handler.post(new Runnable() {
                @Override
                public void run() {
                    hideKeyboard();
                }
            });
            return true;
        }
        return false;
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        boolean shared = handleIntent(intent);
        if (!shared) {
            input.requestFocus();
            showKeyboard();
        }
    }

    // ---------------------------------------------------------------------
    // Local dictionary lookup
    // ---------------------------------------------------------------------

    private void scheduleLookup() {
        if (pendingLookup != null) {
            handler.removeCallbacks(pendingLookup);
        }
        pendingLookup = new Runnable() {
            @Override
            public void run() {
                performLookup(currentQuery);
            }
        };
        handler.postDelayed(pendingLookup, 120);
    }

    /** History is written only after the query has been stable for a while. */
    private void scheduleHistoryRecord(final String query) {
        cancelPendingHistory();
        if (query == null || query.isEmpty()) {
            return;
        }
        if (!containsChinese(query) && query.length() == 1) {
            return; // avoid one-letter prefixes such as "a"
        }
        pendingHistory = new Runnable() {
            @Override
            public void run() {
                pendingHistory = null;
                if (query.equals(currentQuery)) {
                    settings.addHistory(query);
                }
            }
        };
        handler.postDelayed(pendingHistory, 1200);
    }

    private void cancelPendingHistory() {
        if (pendingHistory != null) {
            handler.removeCallbacks(pendingHistory);
            pendingHistory = null;
        }
    }

    private void recordHistoryNow(String query) {
        cancelPendingHistory();
        if (query != null && !query.trim().isEmpty()) {
            settings.addHistory(query.trim());
        }
    }

    private void performLookup(final String raw) {
        final String query = raw == null ? "" : raw.trim();
        if (query.isEmpty()) {
            return;
        }
        final int seq = ++lookupSeq;
        worker.execute(new Runnable() {
            @Override
            public void run() {
                final LookupResult result = computeResult(query);
                handler.post(new Runnable() {
                    @Override
                    public void run() {
                        if (seq == lookupSeq && query.equals(currentQuery)) {
                            renderResult(query, result);
                        }
                    }
                });
            }
        });
    }

    private LookupResult computeResult(String query) {
        LookupResult result = new LookupResult();
        result.query = query;
        if (!dictReady) {
            result.type = LookupResult.LOADING;
            return result;
        }
        if (containsChinese(query)) {
            if (looksLikeChineseSentence(query)) {
                result.type = LookupResult.SENTENCE;
                return result;
            }
            List<DictionaryDb.ZhEntry> exact = dict.lookupZh(query, 10);
            if (!exact.isEmpty()) {
                result.type = LookupResult.ZH;
                result.zhList = exact;
                return result;
            }
            List<DictionaryDb.ZhEntry> suggestions = dict.suggestZh(query, 10);
            if (!suggestions.isEmpty()) {
                result.type = LookupResult.ZH_SUGGEST;
                result.zhList = suggestions;
                return result;
            }
            result.type = LookupResult.NONE;
            return result;
        }

        if (looksLikeEnglishSentence(query)) {
            result.type = LookupResult.SENTENCE;
            return result;
        }
        DictionaryDb.Entry entry = dict.lookup(query);
        if (entry != null) {
            result.type = LookupResult.WORD;
            result.word = entry;
            return result;
        }
        List<DictionaryDb.Entry> suggestions = dict.suggest(query, 10);
        if (!suggestions.isEmpty()) {
            result.type = LookupResult.EN_SUGGEST;
            result.wordList = suggestions;
            return result;
        }
        result.type = LookupResult.NONE;
        return result;
    }

    private void renderResult(String query, LookupResult result) {
        cancelPendingHistory();
        lookupPanel.removeAllViews();
        lookupPanel.setVisibility(View.GONE);
        currentEntry = null;

        switch (result.type) {
            case LookupResult.WORD:
                showWordCard(result.word);
                setChips("word", result.word.word);
                scheduleHistoryRecord(result.word.word);
                break;
            case LookupResult.ZH:
                showZhEntries(result.zhList);
                setChips("zh", query);
                scheduleHistoryRecord(query);
                break;
            case LookupResult.ZH_SUGGEST:
                showZhSuggestions(result.zhList);
                clearChips();
                break;
            case LookupResult.EN_SUGGEST:
                showWordSuggestions(result.wordList);
                clearChips();
                break;
            case LookupResult.SENTENCE:
                showSentenceCard(query);
                setChips("sentence", query);
                break;
            case LookupResult.LOADING:
                showLoadingCard();
                clearChips();
                break;
            default:
                showNoResultCard(query);
                setChips("unknown", query);
                break;
        }
        refreshEmptyHint();
        if (!streaming) {
            handler.post(new Runnable() {
                @Override
                public void run() {
                    mainScroll.smoothScrollTo(0, 0);
                }
            });
        }
    }

    private void addSectionLabel(String text) {
        TextView label = new TextView(this);
        label.setText(text);
        label.setTextColor(getColor(R.color.accent));
        label.setTextSize(12);
        label.setTypeface(Typeface.DEFAULT_BOLD);
        label.setPadding(dp(2), dp(8), dp(2), dp(4));
        lookupPanel.addView(label);
    }

    private LinearLayout newCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundResource(R.drawable.bg_card);
        card.setPadding(dp(16), dp(14), dp(16), dp(14));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.topMargin = dp(8);
        card.setLayoutParams(params);
        return card;
    }

    private void showLoadingCard() {
        LinearLayout card = newCard();
        TextView text = new TextView(this);
        text.setText(R.string.lookup_not_ready);
        text.setTextColor(getColor(R.color.muted));
        text.setTextSize(14);
        card.addView(text);
        lookupPanel.addView(card);
        lookupPanel.setVisibility(View.VISIBLE);
    }

    private void showWordCard(final DictionaryDb.Entry entry) {
        currentEntry = entry;
        View card = LayoutInflater.from(this).inflate(R.layout.view_word_card, lookupPanel, false);

        TextView word = card.findViewById(R.id.cardWord);
        TextView ipa = card.findViewById(R.id.cardIpa);
        TextView tags = card.findViewById(R.id.cardTags);
        TextView note = card.findViewById(R.id.cardNote);
        TextView translation = card.findViewById(R.id.cardTranslation);
        TextView forms = card.findViewById(R.id.cardForms);
        TextView btnSpeak = card.findViewById(R.id.btnSpeak);
        TextView btnFav = card.findViewById(R.id.btnFav);
        TextView btnCopy = card.findViewById(R.id.btnCopy);

        word.setText(entry.word);
        String ipaText = entry.displayIpa();
        ipa.setText(ipaText);
        ipa.setVisibility(ipaText.isEmpty() ? View.GONE : View.VISIBLE);

        String tagText = entry.tagsDisplay();
        tags.setText(tagText);
        tags.setVisibility(tagText.isEmpty() ? View.GONE : View.VISIBLE);

        if (entry.matchedForm != null && !entry.matchedForm.isEmpty()) {
            note.setText("已按 “" + entry.matchedForm + "” 还原为原形");
            note.setVisibility(View.VISIBLE);
        } else {
            note.setVisibility(View.GONE);
        }

        translation.setText(entry.translation == null ? "" : entry.translation);

        String formsText = entry.formsDisplay();
        forms.setText(formsText);
        forms.setVisibility(formsText.isEmpty() ? View.GONE : View.VISIBLE);

        updateFavLabel(btnFav, entry.word);

        btnSpeak.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                speak(entry.word);
            }
        });

        btnFav.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                boolean added = settings.toggleVocab(entry.word);
                updateFavLabel((TextView) v, entry.word);
                toast(added ? "已加入生词本" : "已从生词本移除");
            }
        });

        btnCopy.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                copyToClipboard(entry.word + "\n" + (entry.translation == null ? "" : entry.translation));
            }
        });

        lookupPanel.addView(card);
        lookupPanel.setVisibility(View.VISIBLE);
    }

    private void updateFavLabel(TextView button, String word) {
        boolean saved = settings.isVocab(word);
        button.setText(saved ? R.string.favorited : R.string.favorite);
        button.setTextColor(getColor(saved ? R.color.accent_dark : R.color.accent));
    }

    private void showZhEntries(final List<DictionaryDb.ZhEntry> entries) {
        addSectionLabel(getString(R.string.chinese_dictionary) + " · 离线");
        LinearLayout card = newCard();
        int count = Math.min(entries.size(), 8);
        for (int i = 0; i < count; i++) {
            DictionaryDb.ZhEntry entry = entries.get(i);
            if (i > 0) {
                card.addView(divider());
            }
            TextView term = new TextView(this);
            term.setText(entry.term);
            term.setTextColor(getColor(R.color.text));
            term.setTextSize(18);
            term.setTypeface(Typeface.DEFAULT_BOLD);
            card.addView(term);

            if (entry.pinyin != null && !entry.pinyin.isEmpty()) {
                TextView pinyin = new TextView(this);
                pinyin.setText(entry.pinyin);
                pinyin.setTextColor(getColor(R.color.muted));
                pinyin.setTextSize(12);
                pinyin.setPadding(0, dp(1), 0, dp(3));
                card.addView(pinyin);
            }

            TextView def = new TextView(this);
            def.setText(entry.definition);
            def.setTextColor(getColor(R.color.text));
            def.setTextSize(13);
            def.setLineSpacing(dp(2), 1f);
            card.addView(def);

            List<String> englishWords = clickableEnglishWords(entry.definition);
            if (!englishWords.isEmpty()) {
                LinearLayout englishRow = new LinearLayout(this);
                englishRow.setOrientation(LinearLayout.HORIZONTAL);
                englishRow.setGravity(Gravity.CENTER_VERTICAL);
                englishRow.setPadding(0, dp(8), 0, 0);

                TextView englishLabel = new TextView(this);
                englishLabel.setText(R.string.english_words);
                englishLabel.setTextColor(getColor(R.color.muted));
                englishLabel.setTextSize(11);
                LinearLayout.LayoutParams labelParams = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT);
                labelParams.setMarginEnd(dp(6));
                englishRow.addView(englishLabel, labelParams);

                HorizontalScrollView englishScroll = new HorizontalScrollView(this);
                englishScroll.setHorizontalScrollBarEnabled(false);
                englishScroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
                LinearLayout englishChips = new LinearLayout(this);
                englishChips.setOrientation(LinearLayout.HORIZONTAL);
                for (final String word : englishWords) {
                    TextView chip = new TextView(this);
                    chip.setText(word);
                    chip.setTextColor(getColor(R.color.accent));
                    chip.setTextSize(12);
                    chip.setBackgroundResource(R.drawable.bg_chip);
                    chip.setPadding(dp(10), dp(5), dp(10), dp(5));
                    chip.setClickable(true);
                    chip.setFocusable(true);
                    LinearLayout.LayoutParams chipParams = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT);
                    chipParams.setMarginEnd(dp(6));
                    chip.setLayoutParams(chipParams);
                    chip.setOnClickListener(new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            recordHistoryNow(word);
                            input.setText(word);
                            input.setSelection(input.getText().length());
                            input.requestFocus();
                        }
                    });
                    englishChips.addView(chip);
                }
                englishScroll.addView(englishChips);
                englishRow.addView(englishScroll, new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                card.addView(englishRow);
            }
        }
        lookupPanel.addView(card);
        lookupPanel.setVisibility(View.VISIBLE);
    }

    /** Extracts a few English gloss words from a CC-CEDICT definition. */
    private static List<String> clickableEnglishWords(String definition) {
        List<String> result = new ArrayList<>();
        if (definition == null || definition.isEmpty()) {
            return result;
        }
        String clean = definition.replaceAll("\\[[^\\]]*\\]", " ");
        Matcher matcher = ENGLISH_WORD.matcher(clean);
        while (matcher.find() && result.size() < 6) {
            String word = matcher.group();
            if (word.length() < 2) {
                continue;
            }
            String lower = word.toLowerCase(Locale.ROOT);
            boolean stop = false;
            for (String stopWord : ENGLISH_STOP_WORDS) {
                if (stopWord.equals(lower)) {
                    stop = true;
                    break;
                }
            }
            if (!stop && !result.contains(word)) {
                result.add(word);
            }
        }
        return result;
    }

    private void showZhSuggestions(final List<DictionaryDb.ZhEntry> entries) {
        addSectionLabel(getString(R.string.chinese_dictionary) + " · " + getString(R.string.suggestions));
        LinearLayout card = newCard();
        int count = Math.min(entries.size(), 8);
        for (int i = 0; i < count; i++) {
            final DictionaryDb.ZhEntry entry = entries.get(i);
            if (i > 0) {
                card.addView(divider());
            }
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setPadding(dp(2), dp(8), dp(2), dp(8));
            row.setBackgroundResource(android.R.drawable.list_selector_background);
            row.setClickable(true);

            TextView term = new TextView(this);
            term.setText(entry.term + (entry.pinyin == null || entry.pinyin.isEmpty()
                    ? "" : "  " + entry.pinyin));
            term.setTextColor(getColor(R.color.text));
            term.setTextSize(15);
            term.setTypeface(Typeface.DEFAULT_BOLD);
            row.addView(term);

            TextView def = new TextView(this);
            def.setText(entry.shortDefinition());
            def.setTextColor(getColor(R.color.muted));
            def.setTextSize(12);
            def.setMaxLines(1);
            def.setEllipsize(TextUtils.TruncateAt.END);
            row.addView(def);

            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    recordHistoryNow(entry.term);
                    input.setText(entry.term);
                    input.setSelection(input.getText().length());
                    input.requestFocus();
                }
            });
            card.addView(row);
        }
        lookupPanel.addView(card);
        lookupPanel.setVisibility(View.VISIBLE);
    }

    private void showWordSuggestions(final List<DictionaryDb.Entry> entries) {
        addSectionLabel(getString(R.string.suggestions));
        LinearLayout card = newCard();
        int count = Math.min(entries.size(), 10);
        for (int i = 0; i < count; i++) {
            final DictionaryDb.Entry entry = entries.get(i);
            if (i > 0) {
                card.addView(divider());
            }
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setPadding(dp(2), dp(8), dp(2), dp(8));
            row.setBackgroundResource(android.R.drawable.list_selector_background);
            row.setClickable(true);

            TextView word = new TextView(this);
            word.setText(entry.word);
            word.setTextColor(getColor(R.color.text));
            word.setTextSize(16);
            word.setTypeface(Typeface.DEFAULT_BOLD);
            row.addView(word);

            TextView def = new TextView(this);
            def.setText(firstLine(entry.translation));
            def.setTextColor(getColor(R.color.muted));
            def.setTextSize(12);
            def.setMaxLines(1);
            def.setEllipsize(TextUtils.TruncateAt.END);
            row.addView(def);

            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    recordHistoryNow(entry.word);
                    input.setText(entry.word);
                    input.setSelection(input.getText().length());
                    input.requestFocus();
                }
            });
            card.addView(row);
        }
        lookupPanel.addView(card);
        lookupPanel.setVisibility(View.VISIBLE);
    }

    private void showSentenceCard(final String text) {
        addSectionLabel("整句 / 长文本");
        LinearLayout card = newCard();

        TextView body = new TextView(this);
        body.setText(text.length() > 600 ? text.substring(0, 600) + "…" : text);
        body.setTextColor(getColor(R.color.text));
        body.setTextSize(15);
        body.setLineSpacing(dp(3), 1f);
        card.addView(body);

        TextView hint = new TextView(this);
        String hintText = getString(R.string.sentence_hint);
        if (settings.getApiKey().isEmpty()) {
            hintText += "\n先填写 DeepSeek API Key 才能使用。";
        }
        hint.setText(hintText);
        hint.setTextColor(getColor(R.color.muted));
        hint.setTextSize(12);
        hint.setPadding(0, dp(10), 0, 0);
        card.addView(hint);

        lookupPanel.addView(card);
        lookupPanel.setVisibility(View.VISIBLE);
    }

    private void showNoResultCard(final String query) {
        addSectionLabel(getString(R.string.no_result));
        LinearLayout card = newCard();

        TextView body = new TextView(this);
        body.setText("“" + query + "” 不在本地词典里。");
        body.setTextColor(getColor(R.color.text));
        body.setTextSize(15);
        card.addView(body);

        TextView hint = new TextView(this);
        hint.setText("可以让 DeepSeek 解释这个词，或直接翻译整句。");
        hint.setTextColor(getColor(R.color.muted));
        hint.setTextSize(12);
        hint.setPadding(0, dp(8), 0, 0);
        card.addView(hint);

        lookupPanel.addView(card);
        lookupPanel.setVisibility(View.VISIBLE);
    }

    private View divider() {
        View view = new View(this);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(1));
        params.topMargin = dp(8);
        params.bottomMargin = dp(4);
        view.setLayoutParams(params);
        view.setBackgroundColor(getColor(R.color.divider));
        return view;
    }

    private void clearLookup() {
        lookupPanel.removeAllViews();
        lookupPanel.setVisibility(View.GONE);
        currentEntry = null;
        clearChips();
    }

    // ---------------------------------------------------------------------
    // Quick action chips
    // ---------------------------------------------------------------------

    private void setChips(String kind, String context) {
        chipKind = kind;
        chipContext = context;
        rebuildChips();
    }

    private void clearChips() {
        chipKind = null;
        chipContext = null;
        chipRow.removeAllViews();
        chipScroll.setVisibility(View.GONE);
    }

    private void rebuildChips() {
        chipRow.removeAllViews();
        if (chipContext == null || chipContext.trim().isEmpty()) {
            chipScroll.setVisibility(View.GONE);
            return;
        }
        List<String> labels = new ArrayList<>();
        List<String> prompts = new ArrayList<>();
        String ctx = chipContext;
        if ("word".equals(chipKind)) {
            labels.add("造句");
            prompts.add("用单词 \"" + ctx + "\" 造 3 个英文例句（由易到难），每句附中文翻译和一句话说明。");
            labels.add("例句");
            prompts.add("给出 \"" + ctx + "\" 的 3 个地道英文例句（附中文翻译），并列出 2~3 个常见搭配。");
            labels.add("同反义");
            prompts.add("列出 \"" + ctx + "\" 的常见同义词和反义词（标注语体或场合差异），并各造一个例句。");
            labels.add("搭配");
            prompts.add("总结 \"" + ctx + "\" 的常见固定搭配和短语，配中文解释和一句例句。");
            labels.add("语法");
            prompts.add("讲解 \"" + ctx + "\" 的词性、常见句型和易错点，用中文简洁说明。");
        } else if ("zh".equals(chipKind)) {
            labels.add("英文说法");
            prompts.add("把中文词 \"" + ctx + "\" 翻译成英文，列出 2~3 个不同语境下的说法，并各给一个例句。");
            labels.add("造句");
            prompts.add("用中文词 \"" + ctx + "\" 对应的英文表达造 3 个英文例句，附中文翻译。");
            labels.add("辨析");
            prompts.add("讲解中文词 \"" + ctx + "\" 在不同场景下的英文表达区别（正式/口语/书面），配例句。");
        } else if ("sentence".equals(chipKind)) {
            boolean chinese = containsChinese(ctx);
            labels.add("翻译");
            if (chinese) {
                prompts.add("把下面的内容翻译成自然英文，然后简要说明 1~2 个关键词汇：\n" + ctx);
            } else {
                prompts.add("把下面的内容翻译成简体中文，然后简要说明 1~2 个难点：\n" + ctx);
            }
            labels.add("语法");
            prompts.add("用中文拆解下面句子的语法结构、时态和重点词组，并给一个仿写例句：\n" + ctx);
            labels.add("地道表达");
            prompts.add("把下面的内容改得更地道自然（中文就改写成英文，英文就给两个更地道的英文版本），并说明差异：\n" + ctx);
            labels.add("讲解");
            prompts.add("用中文解释下面内容的意思、语气和隐含信息：\n" + ctx);
        } else {
            labels.add("解释");
            prompts.add("用中文解释下面内容，并给出一个例句：\n" + ctx);
            labels.add("翻译");
            prompts.add(containsChinese(ctx)
                    ? "把下面的内容翻译成自然英文：\n" + ctx
                    : "把下面的内容翻译成简体中文：\n" + ctx);
        }

        for (int i = 0; i < labels.size(); i++) {
            final String label = labels.get(i);
            final String prompt = prompts.get(i);
            TextView chip = new TextView(this);
            chip.setText(label);
            chip.setTextColor(getColor(R.color.accent));
            chip.setTextSize(13);
            chip.setBackgroundResource(R.drawable.bg_chip);
            chip.setPadding(dp(13), dp(7), dp(13), dp(7));
            chip.setClickable(true);
            chip.setFocusable(true);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            params.setMarginEnd(dp(8));
            chip.setLayoutParams(params);
            chip.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    sendPrompt(label + " · " + shorten(chipContext, 18), prompt);
                }
            });
            chipRow.addView(chip);
        }
        chipScroll.setVisibility(View.VISIBLE);
    }

    // ---------------------------------------------------------------------
    // DeepSeek conversation
    // ---------------------------------------------------------------------

    private void sendCurrentInput() {
        if (streaming) {
            return;
        }
        String raw = input.getText() == null ? "" : input.getText().toString().trim();
        if (raw.isEmpty()) {
            toast("先输入要查的词或问题");
            return;
        }
        if (isPlainWord(raw)) {
            recordHistoryNow(raw);
            sendPrompt(shorten(raw, 32), wordDetailPrompt(raw), true);
        } else if (shouldAnalyzeSentence(raw)) {
            recordHistoryNow(raw);
            sendPrompt("整句 · " + shorten(raw, 26), sentenceAnalysisPrompt(raw));
        } else {
            sendPrompt(shorten(raw, 32), raw);
        }
    }

    private static boolean isPlainWord(String text) {
        String value = text == null ? "" : text.trim();
        if (value.isEmpty() || containsChinese(value)) {
            return false;
        }
        if (value.matches(".*[.!?。！？；;:].*")) {
            return false;
        }
        if (!value.matches("[A-Za-z][A-Za-z'’\\- ]*")) {
            return false;
        }
        return value.split("\\s+").length <= 3;
    }

    /**
     * A declarative sentence / paragraph should be translated and parsed,
     * not passed through as a chat message. Obvious questions and commands
     * stay in normal conversation mode.
     */
    private static boolean shouldAnalyzeSentence(String text) {
        String value = text == null ? "" : text.trim();
        if (value.isEmpty() || looksLikeQuestionOrCommand(value)) {
            return false;
        }
        if (containsChinese(value)) {
            return true;
        }
        return looksLikeEnglishSentence(value) || value.split("\\s+").length >= 4;
    }

    private static boolean looksLikeQuestionOrCommand(String text) {
        String value = text.trim();
        if (value.endsWith("?") || value.endsWith("？")) {
            return true;
        }
        String lower = value.toLowerCase(Locale.ROOT);
        if (lower.matches("^(what|why|how|when|where|who|whom|whose|which|is|are|am|was|were|"
                + "do|does|did|can|could|would|should|will|shall|may|might|have|has|had|"
                + "please|translate|explain|tell|give|write|make|help)\\b.*")) {
            return true;
        }
        return value.matches("^(怎么|如何|为什么|为啥|什么|哪|谁|是否|能不能|可不可以|可以|"
                + "请问|帮我|请|翻译|解释|告诉我|说说|写|给).*");
    }

    private static String sentenceAnalysisPrompt(String text) {
        boolean chinese = containsChinese(text);
        return "请把下面的内容当作一段需要翻译和语法分析的语言材料，而不是用户对你说的话。\n"
                + "请用简体中文回答，严格按以下结构输出：\n"
                + "1. 翻译：" + (chinese ? "先给自然的英文翻译" : "先给自然的中文翻译") + "\n"
                + "2. 语法结构：逐句分析句子成分、时态/语态、从句和特殊结构\n"
                + "3. 重点词汇：列出 2~5 个关键词或短语及含义\n"
                + "4. 语气/易错点：如果有就简要说明\n"
                + "不要寒暄、不要反问，不要把它当作普通聊天。\n\n"
                + "材料：\n" + text;
    }

    private static String wordDetailPrompt(String word) {
        return "请把 \"" + word + "\" 当作词典词条详解。严格按下面的纯文本格式输出，"
                + "不要使用 Markdown 列表符号，不要输出“//”注释，不要解释格式本身，不要开场白：\n"
                + "第一行：单词 + Tab + 音标 + Tab + 词形变化（如过去式/过去分词/现在分词、复数、比较级/最高级；没有则留空）\n"
                + "空行\n"
                + "按词性分组，每个词性依次写：\n"
                + "词性. 中文释义\n"
                + "一句英文例句\n"
                + "对应中文翻译\n"
                + "（每个词性至少给一个例句；如果该词性有多个差别明显的义项，可以多给一个）\n"
                + "空行\n"
                + "固定搭配：每个搭配一行，格式为“搭配 中文释义”；下一行英文例句，再下一行中文翻译。每个搭配都必须有例句。\n"
                + "空行\n"
                + "易错点\n"
                + "1. ...\n\n"
                + "近义词/反义词（如果有才写）\n"
                + "1. ...";
    }

    private void sendPrompt(String display, String prompt) {
        sendPrompt(display, prompt, false);
    }

    private void sendPrompt(String display, String prompt, boolean wordDetail) {
        if (streaming) {
            toast("正在回答，先点停止或等它说完");
            return;
        }
        if (prompt == null || prompt.trim().isEmpty()) {
            return;
        }
        if (settings.getApiKey().isEmpty()) {
            toast(R.string.need_key);
            showSettingsDialog();
            return;
        }
        wordDetailReply = wordDetail;
        addChatBubble(display == null || display.isEmpty() ? "…" : display, true);

        conversation.add(new ChatMessage(ChatMessage.ROLE_USER, prompt));
        while (conversation.size() > MAX_CONTEXT_MESSAGES) {
            conversation.remove(0);
        }

        input.setText("");
        hideKeyboard();
        startRequest();
    }

    private void startRequest() {
        if (conversation.isEmpty()) {
            return;
        }
        streaming = true;
        receivedContent = false;
        streamingText = new StringBuilder();
        streamingBubble = addChatBubble(getString(R.string.generating), false);
        streamingBubble.setTextColor(getColor(R.color.muted));
        updateSendButton();
        scrollToBottom(true);

        deepSeek.send(settings.getApiKey(), settings.getModel(), SYSTEM_PROMPT,
                new ArrayList<>(conversation), new DeepSeekClient.Listener() {
                    @Override
                    public void onChunk(String content, String reasoning) {
                        if (!streaming || streamingBubble == null) {
                            return;
                        }
                        if (content != null && !content.isEmpty()) {
                            receivedContent = true;
                            streamingText.append(content);
                        }
                        // Deliberately do not update the bubble while streaming:
                        // the complete answer is rendered once in onDone().
                    }

                    @Override
                    public void onDone(String fullContent) {
                        if (!streaming || streamingBubble == null) {
                            return;
                        }
                        streaming = false;
                        String text = fullContent == null ? "" : fullContent;
                        if (text.trim().isEmpty() && streamingText != null) {
                            text = streamingText.toString();
                        }
                        if (text.trim().isEmpty()) {
                            text = getString(R.string.answer_empty);
                        }
                        conversation.add(new ChatMessage(ChatMessage.ROLE_ASSISTANT, text));
                        streamingBubble.setTextColor(getColor(R.color.text));
                        streamingBubble.setText(formatReply(text));
                        streamingBubble = null;
                        updateSendButton();
                        scrollToBottom(true);
                    }

                    @Override
                    public void onError(String message) {
                        if (!streaming) {
                            return;
                        }
                        streaming = false;
                        if (!conversation.isEmpty()
                                && ChatMessage.ROLE_USER.equals(
                                conversation.get(conversation.size() - 1).role)) {
                            conversation.remove(conversation.size() - 1);
                        }
                        if (streamingBubble != null) {
                            streamingBubble.setTextColor(getColor(R.color.danger));
                            streamingBubble.setText("⚠ " + message);
                        }
                        streamingBubble = null;
                        updateSendButton();
                        scrollToBottom(true);
                    }

                    @Override
                    public void onCancelled() {
                        if (!streaming) {
                            return;
                        }
                        streaming = false;
                        String partial = streamingText == null ? "" : streamingText.toString();
                        if (!partial.trim().isEmpty()) {
                            conversation.add(new ChatMessage(ChatMessage.ROLE_ASSISTANT, partial));
                            if (streamingBubble != null) {
                                streamingBubble.setTextColor(getColor(R.color.text));
                                streamingBubble.setText(formatReply(
                                        partial + "\n\n" + getString(R.string.stopped)));
                            }
                        } else if (streamingBubble != null) {
                            streamingBubble.setTextColor(getColor(R.color.muted));
                            streamingBubble.setText(R.string.stopped);
                        }
                        streamingBubble = null;
                        updateSendButton();
                        scrollToBottom(true);
                    }
                });
    }

    private void stopStreaming() {
        deepSeek.cancel();
        sendButton.setEnabled(false);
        sendButton.setAlpha(0.5f);
        sendButton.setImageResource(R.drawable.ic_stop);
        sendButton.setContentDescription("停止中…");
    }

    private void updateSendButton() {
        sendButton.setEnabled(true);
        sendButton.setAlpha(1f);
        sendButton.setImageResource(streaming ? R.drawable.ic_stop : R.drawable.ic_send);
        sendButton.setColorFilter(getColor(R.color.accent_on));
        sendButton.setContentDescription(getString(
                streaming ? R.string.btn_stop : R.string.btn_send));
    }

    private TextView addChatBubble(String text, boolean user) {
        TextView bubble = new TextView(this);
        bubble.setText(text);
        bubble.setTextSize(15);
        bubble.setLineSpacing(dp(3), 1f);
        bubble.setPadding(dp(15), dp(12), dp(15), dp(12));
        if (user) {
            bubble.setTextColor(getColor(R.color.on_selected));
            bubble.setBackgroundResource(R.drawable.bg_bubble_user);
            bubble.setMaxWidth((int) (getResources().getDisplayMetrics().widthPixels * 0.82f));
        } else {
            bubble.setTextColor(getColor(R.color.text));
            bubble.setBackgroundResource(R.drawable.bg_bubble_ai);
            bubble.setTextIsSelectable(true);
        }

        LinearLayout wrapper = new LinearLayout(this);
        wrapper.setOrientation(LinearLayout.VERTICAL);
        wrapper.setGravity(user ? Gravity.END : Gravity.START);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.topMargin = dp(10);
        wrapper.addView(bubble, new LinearLayout.LayoutParams(
                user ? ViewGroup.LayoutParams.WRAP_CONTENT : ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        chatContainer.addView(wrapper, params);
        return bubble;
    }

    private void newChat() {
        if (streaming) {
            deepSeek.cancel();
            streaming = false;
            streamingBubble = null;
            streamingText = null;
        }
        conversation.clear();
        chatContainer.removeAllViews();
        input.setText("");
        clearLookup();
        updateSendButton();
        refreshEmptyHint();
        scrollToBottom(true);
        hideKeyboard();
    }

    private void scrollToBottom(boolean force) {
        long now = SystemClock.uptimeMillis();
        if (!force && now - lastScrollAt < 220) {
            return;
        }
        lastScrollAt = now;
        mainScroll.post(new Runnable() {
            @Override
            public void run() {
                mainScroll.fullScroll(View.FOCUS_DOWN);
            }
        });
    }

    // ---------------------------------------------------------------------
    // Dialogs and menus
    // ---------------------------------------------------------------------

    /** Applies the List-style rounded dialog and sentence-case text buttons. */
    private AlertDialog showStyledDialog(AlertDialog.Builder builder) {
        final AlertDialog dialog = builder.create();
        dialog.setOnShowListener(new DialogInterface.OnShowListener() {
            @Override
            public void onShow(DialogInterface ignored) {
                styleDialogButton(dialog, AlertDialog.BUTTON_POSITIVE);
                styleDialogButton(dialog, AlertDialog.BUTTON_NEGATIVE);
                styleDialogButton(dialog, AlertDialog.BUTTON_NEUTRAL);
            }
        });
        dialog.show();
        return dialog;
    }

    private void styleDialogButton(AlertDialog dialog, int which) {
        Button button = dialog.getButton(which);
        if (button == null) {
            return;
        }
        button.setAllCaps(false);
        button.setTypeface(Typeface.DEFAULT_BOLD);
        button.setTextColor(getColor(which == AlertDialog.BUTTON_NEGATIVE
                ? R.color.muted : R.color.accent));
    }

    private void showOverflowMenu() {
        PopupMenu popup = new PopupMenu(this, btnMore);
        popup.getMenu().add(0, 4, 1, getString(R.string.settings));
        popup.getMenu().add(0, 5, 2, getString(R.string.about));
        popup.getMenu().add(0, 6, 3, getString(R.string.permission_menu));
        popup.setOnMenuItemClickListener(new PopupMenu.OnMenuItemClickListener() {
            @Override
            public boolean onMenuItemClick(MenuItem item) {
                switch (item.getItemId()) {
                    case 4:
                        showSettingsDialog();
                        return true;
                    case 5:
                        showAboutDialog();
                        return true;
                    case 6:
                        showPermissionGuide();
                        return true;
                    default:
                        return false;
                }
            }
        });
        popup.show();
    }

    private void showSettingsDialog() {
        View view = LayoutInflater.from(this).inflate(R.layout.dialog_settings, null);
        final EditText keyInput = view.findViewById(R.id.setKey);
        final EditText modelInput = view.findViewById(R.id.setModel);
        keyInput.setText(settings.getApiKey());
        modelInput.setText(settings.getModel());

        AlertDialog.Builder builder = new AlertDialog.Builder(this)
                .setTitle(R.string.settings_title)
                .setView(view)
                .setPositiveButton(R.string.save, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        settings.setApiKey(keyInput.getText().toString());
                        settings.setModel(modelInput.getText().toString());
                        updateSetupBanner();
                        refreshEmptyHint();
                        toast(R.string.saved);
                    }
                })
                .setNegativeButton(R.string.cancel, null);
        showStyledDialog(builder);
    }

    private void showHistoryDialog() {
        final List<String> history = settings.getHistory();
        if (history.isEmpty()) {
            toast(R.string.empty_history);
            return;
        }
        String[] items = history.toArray(new String[0]);
        AlertDialog.Builder builder = new AlertDialog.Builder(this)
                .setTitle(R.string.history)
                .setItems(items, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        String word = history.get(which);
                        input.setText(word);
                        input.setSelection(input.getText().length());
                        input.requestFocus();
                    }
                })
                .setNegativeButton(R.string.cancel, null)
                .setNeutralButton(R.string.clear, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        settings.clearHistory();
                        toast("历史已清空");
                    }
                });
        showStyledDialog(builder);
    }

    private void showVocabDialog() {
        LinkedHashSet<String> saved = settings.getVocab();
        if (saved.isEmpty()) {
            toast(R.string.empty_vocab);
            return;
        }
        final List<String> words = new ArrayList<>(saved);
        java.util.Collections.reverse(words);
        String[] items = words.toArray(new String[0]);
        AlertDialog.Builder builder = new AlertDialog.Builder(this)
                .setTitle(R.string.vocab)
                .setItems(items, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        String word = words.get(which);
                        input.setText(word);
                        input.setSelection(input.getText().length());
                        input.requestFocus();
                    }
                })
                .setNegativeButton(R.string.cancel, null)
                .setNeutralButton(R.string.clear, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        settings.clearVocab();
                        toast("生词本已清空");
                    }
                });
        showStyledDialog(builder);
    }

    private void showAboutDialog() {
        View content = LayoutInflater.from(this).inflate(R.layout.dialog_about, null);
        final AlertDialog dialog = new AlertDialog.Builder(this).setView(content).create();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(R.drawable.bg_dialog);
        }

        TextView versionView = content.findViewById(R.id.about_version);
        versionView.setText(getString(R.string.about_version_fmt, getVersionName()));

        StringBuilder message = new StringBuilder(getString(R.string.about_text));
        if (dictReady) {
            message.append("\n\n本地词条：").append(dict.getWordCount())
                    .append("（英汉） / ").append(dict.getZhCount()).append("（汉英）");
        }
        TextView body = content.findViewById(R.id.about_body);
        body.setText(message.toString());

        TextView link = content.findViewById(R.id.about_link);
        link.setText(GITHUB_REPO_URL);
        link.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openUrl(GITHUB_REPO_URL);
            }
        });
        content.findViewById(R.id.about_close).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });

        final TextView status = content.findViewById(R.id.about_status);
        final Button check = content.findViewById(R.id.about_check);
        final Button update = content.findViewById(R.id.about_update);
        final View updateActions = content.findViewById(R.id.about_update_actions);
        final TextView release = content.findViewById(R.id.about_release);

        if (!BuildFlags.SELF_UPDATE) {
            check.setVisibility(View.GONE);
            status.setVisibility(View.GONE);
        }

        check.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                check.setEnabled(false);
                status.setVisibility(View.VISIBLE);
                status.setTextColor(getColor(R.color.muted));
                status.setText(R.string.about_checking);
                worker.execute(new Runnable() {
                    @Override
                    public void run() {
                        final UpdateInfo info = fetchLatestRelease();
                        handler.post(new Runnable() {
                            @Override
                            public void run() {
                                onAboutCheckResult(dialog, info, status, check, updateActions);
                            }
                        });
                    }
                });
            }
        });

        update.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startInAppUpdate(status, update);
            }
        });
        release.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openUrl(GITHUB_REPO_URL + "/releases/latest");
            }
        });

        dialog.show();
        if (dialog.getWindow() != null) {
            int width = (int) (getResources().getDisplayMetrics().widthPixels * 0.88f);
            dialog.getWindow().setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT);
        }
    }

    private void onAboutCheckResult(AlertDialog dialog, UpdateInfo info, TextView status,
                                    Button check, View updateActions) {
        if (dialog == null || !dialog.isShowing()) {
            return;
        }
        check.setEnabled(true);
        status.setVisibility(View.VISIBLE);
        if (info == null || info.error != null) {
            pendingInAppUpdate = null;
            status.setTextColor(getColor(R.color.danger));
            status.setText(getString(R.string.about_check_failed,
                    info == null ? "未知错误" : info.error));
            updateActions.setVisibility(View.GONE);
            return;
        }
        String latest = info.version.replaceFirst("^[vV]", "");
        String current = getVersionName();
        if (compareVersions(latest, current) > 0) {
            pendingInAppUpdate = info;
            status.setTextColor(getColor(R.color.accent));
            status.setText(getString(R.string.about_new_version, latest));
            updateActions.setVisibility(View.VISIBLE);
        } else {
            pendingInAppUpdate = null;
            status.setTextColor(getColor(R.color.muted));
            status.setText(R.string.about_latest);
            updateActions.setVisibility(View.GONE);
        }
    }

    /** 应用内更新：下载到缓存 → 校验包名/版本/签名 → 调系统安装器。 */
    private void startInAppUpdate(final TextView status, final Button updateButton) {
        final UpdateInfo info = pendingInAppUpdate;
        if (info == null) {
            return;
        }
        status.setVisibility(View.VISIBLE);
        status.setTextColor(getColor(R.color.muted));
        status.setText(R.string.about_downloading);
        updateButton.setEnabled(false);
        worker.execute(new Runnable() {
            @Override
            public void run() {
                File apkDir = new File(getCacheDir(), UpdateFileProvider.UPDATE_DIR);
                final File apk = new File(apkDir, "update.apk");
                String error = null;
                try {
                    // 已经下载并校验过（例如刚从「安装未知应用」设置返回）就不再重复下载
                    if (apk.exists() && verifyUpdateApk(apk) == null) {
                        handler.post(new Runnable() {
                            @Override
                            public void run() {
                                status.setTextColor(getColor(R.color.muted));
                                status.setText(R.string.about_download_done);
                                updateButton.setEnabled(true);
                                launchInstaller(apk, status, updateButton);
                            }
                        });
                        return;
                    }
                    apk.delete();
                    downloadApk(info.downloadUrl, apk, status);
                    error = verifyUpdateApk(apk);
                } catch (Exception e) {
                    error = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
                }
                final String finalError = error;
                handler.post(new Runnable() {
                    @Override
                    public void run() {
                        if (finalError != null) {
                            status.setTextColor(getColor(R.color.danger));
                            status.setText(getString(R.string.about_install_failed, finalError));
                            updateButton.setEnabled(true);
                            return;
                        }
                        status.setTextColor(getColor(R.color.muted));
                        status.setText(R.string.about_download_done);
                        launchInstaller(apk, status, updateButton);
                    }
                });
            }
        });
    }

    private void downloadApk(String url, File target, final TextView status) throws IOException {
        File parent = target.getParentFile();
        if (parent != null && !parent.exists()) {
            parent.mkdirs();
        }
        if (target.exists()) {
            target.delete();
        }
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(url).openConnection();
            connection.setConnectTimeout(15000);
            connection.setReadTimeout(30000);
            connection.setInstanceFollowRedirects(true);
            connection.setRequestProperty("User-Agent", "ChinGlish");
            int code = connection.getResponseCode();
            if (code != HttpURLConnection.HTTP_OK) {
                throw new IOException("HTTP " + code);
            }
            InputStream in = connection.getInputStream();
            FileOutputStream out = new FileOutputStream(target);
            long total = connection.getContentLength();
            long done = 0;
            int lastPercent = -5;
            byte[] buffer = new byte[8192];
            int read;
            while ((read = in.read(buffer)) > 0) {
                out.write(buffer, 0, read);
                done += read;
                if (total > 0) {
                    final int percent = (int) (done * 100 / total);
                    if (percent >= lastPercent + 5 || percent == 100) {
                        lastPercent = percent;
                        handler.post(new Runnable() {
                            @Override
                            public void run() {
                                status.setText(getString(R.string.about_download_progress, percent));
                            }
                        });
                    }
                }
            }
            out.close();
            in.close();
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    private String verifyUpdateApk(File apk) {
        try {
            PackageManager pm = getPackageManager();
            PackageInfo current = pm.getPackageInfo(getPackageName(), PackageManager.GET_SIGNATURES);
            PackageInfo archive = pm.getPackageArchiveInfo(apk.getAbsolutePath(),
                    PackageManager.GET_ACTIVITIES | PackageManager.GET_SIGNATURES);
            if (archive == null) {
                return "无法解析安装包";
            }
            if (!getPackageName().equals(archive.packageName)) {
                return "包名不一致";
            }
            if (archive.versionCode <= current.versionCode) {
                return "版本号没有提升";
            }
            if (!sameSignatures(current, archive)) {
                return "签名不一致";
            }
            return null;
        } catch (Exception e) {
            return e.getClass().getSimpleName();
        }
    }

    private static boolean sameSignatures(PackageInfo a, PackageInfo b) {
        try {
            if (a.signatures == null || b.signatures == null
                    || a.signatures.length == 0 || b.signatures.length == 0) {
                return false;
            }
            List<String> left = signatureHashes(a.signatures);
            List<String> right = signatureHashes(b.signatures);
            return left.size() == right.size() && left.containsAll(right);
        } catch (Exception e) {
            return false;
        }
    }

    private static List<String> signatureHashes(Signature[] signatures) throws Exception {
        List<String> hashes = new ArrayList<>();
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        for (Signature signature : signatures) {
            byte[] hash = digest.digest(signature.toByteArray());
            StringBuilder builder = new StringBuilder();
            for (byte item : hash) {
                builder.append(String.format(Locale.US, "%02x", item));
            }
            hashes.add(builder.toString());
        }
        return hashes;
    }

    private void launchInstaller(File apk, TextView status, Button updateButton) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                && !getPackageManager().canRequestPackageInstalls()) {
            status.setTextColor(getColor(R.color.danger));
            status.setText(R.string.about_install_permission);
            updateButton.setEnabled(true);
            try {
                startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:" + getPackageName())));
            } catch (Exception ignored) {
            }
            return;
        }
        Uri uri = UpdateFileProvider.uriFor(apk.getName());
        Intent intent = new Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            grantUriPermission("com.android.packageinstaller", uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION);
            grantUriPermission("com.google.android.packageinstaller", uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } catch (Exception ignored) {
        }
        try {
            startActivity(intent);
        } catch (Exception e) {
            status.setTextColor(getColor(R.color.danger));
            status.setText(R.string.about_no_installer);
            updateButton.setEnabled(true);
        }
    }

    /** 首次启动询问通知权限与自启动；菜单里也能随时打开。 */
    private void showPermissionGuide() {
        View content = LayoutInflater.from(this).inflate(R.layout.dialog_permissions, null);
        final AlertDialog dialog = new AlertDialog.Builder(this).setView(content).create();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(R.drawable.bg_dialog);
        }
        final TextView status = content.findViewById(R.id.permission_status);
        permissionGuideDialog = dialog;
        permissionGuideStatus = status;
        refreshPermissionGuideStatus();
        content.findViewById(R.id.permission_notification).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                        && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                        != PackageManager.PERMISSION_GRANTED) {
                    requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},
                            REQUEST_POST_NOTIFICATIONS);
                } else {
                    RomSettings.openNotificationSettings(MainActivity.this);
                }
            }
        });
        content.findViewById(R.id.permission_autostart).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                RomSettings.openAutoStart(MainActivity.this);
            }
        });
        content.findViewById(R.id.permission_dont_show).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                settings.setPermissionGuideShown(true);
                dialog.dismiss();
            }
        });
        content.findViewById(R.id.permission_ok).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });
        dialog.show();
        if (dialog.getWindow() != null) {
            int width = (int) (getResources().getDisplayMetrics().widthPixels * 0.88f);
            dialog.getWindow().setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT);
        }
    }

    private void refreshPermissionGuideStatus() {
        if (permissionGuideStatus == null) {
            return;
        }
        boolean granted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU
                || checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                == PackageManager.PERMISSION_GRANTED;
        permissionGuideStatus.setText(granted
                ? R.string.permission_status_on
                : R.string.permission_status_off);
        permissionGuideStatus.setTextColor(getColor(granted ? R.color.accent : R.color.danger));
    }

    private String getVersionName() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception ignored) {
            return "1.4.9";
        }
    }

    private void checkForUpdates() {
        if (!BuildFlags.SELF_UPDATE) {
            return;
        }
        toast(R.string.checking_update);
        final String current = getVersionName();
        worker.execute(new Runnable() {
            @Override
            public void run() {
                final UpdateInfo info = fetchLatestRelease();
                handler.post(new Runnable() {
                    @Override
                    public void run() {
                        handleUpdateResult(current, info);
                    }
                });
            }
        });
    }

    /** Silent, throttled update check that may post a system notification. */
    private void maybeCheckForUpdates() {
        if (!BuildFlags.SELF_UPDATE) {
            return;
        }
        if (settings == null || worker == null) {
            return;
        }
        long now = System.currentTimeMillis();
        if (now - settings.getLastUpdateCheck() < UPDATE_CHECK_INTERVAL_MS) {
            return;
        }
        settings.setLastUpdateCheck(now);
        worker.execute(new Runnable() {
            @Override
            public void run() {
                final UpdateInfo info = fetchLatestRelease();
                handler.post(new Runnable() {
                    @Override
                    public void run() {
                        onSilentUpdateResult(info);
                    }
                });
            }
        });
    }

    private void onSilentUpdateResult(UpdateInfo info) {
        if (isFinishing() || info == null || info.error != null) {
            return;
        }
        String latest = info.version.replaceFirst("^[vV]", "");
        String current = getVersionName();
        if (compareVersions(latest, current) <= 0) {
            return;
        }
        if (latest.equals(settings.getLastNotifiedUpdate())) {
            return;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            pendingNotificationUpdate = info;
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},
                    REQUEST_POST_NOTIFICATIONS);
            return;
        }
        postUpdateNotification(info);
    }

    private void postUpdateNotification(UpdateInfo info) {
        String latest = info.version.replaceFirst("^[vV]", "");
        String current = getVersionName();
        NotificationManager manager =
                (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null) {
            return;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    UPDATE_CHANNEL_ID,
                    getString(R.string.update_channel_name),
                    NotificationManager.IMPORTANCE_DEFAULT);
            channel.setDescription(getString(R.string.update_channel_description));
            manager.createNotificationChannel(channel);
        }
        Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(info.downloadUrl));
        PendingIntent pendingIntent = PendingIntent.getActivity(
                this, UPDATE_NOTIFICATION_ID, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        String text = getString(R.string.update_notification_text, latest, current);
        Notification notification = new Notification.Builder(this, UPDATE_CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_update)
                .setContentTitle(getString(R.string.update_notification_title))
                .setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(text))
                .setContentIntent(pendingIntent)
                .setAutoCancel(true)
                .setPriority(Notification.PRIORITY_DEFAULT)
                .build();
        manager.notify(UPDATE_NOTIFICATION_ID, notification);
        settings.setLastNotifiedUpdate(latest);
        pendingNotificationUpdate = null;
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions,
                                           int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode != REQUEST_POST_NOTIFICATIONS) {
            return;
        }
        refreshPermissionGuideStatus();
        if (grantResults.length > 0
                && grantResults[0] == PackageManager.PERMISSION_GRANTED
                && pendingNotificationUpdate != null) {
            postUpdateNotification(pendingNotificationUpdate);
        } else {
            pendingNotificationUpdate = null;
        }
    }

    private UpdateInfo fetchLatestRelease() {
        HttpURLConnection connection = null;
        try {
            URL url = new URL(GITHUB_RELEASES_API);
            connection = (HttpURLConnection) url.openConnection();
            connection.setConnectTimeout(15000);
            connection.setReadTimeout(20000);
            connection.setRequestProperty("Accept", "application/vnd.github+json");
            connection.setRequestProperty("User-Agent", "ChinGlish");
            int code = connection.getResponseCode();
            if (code != HttpURLConnection.HTTP_OK) {
                // 匿名 API 被限流（403）时改走 releases/latest 的 302，避免误报更新失败
                UpdateInfo fallback = fetchLatestReleaseViaRedirect();
                if (fallback != null) {
                    return fallback;
                }
                return UpdateInfo.error("GitHub 返回 HTTP " + code);
            }
            StringBuilder raw = new StringBuilder();
            BufferedReader reader = new BufferedReader(
                    new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8));
            String line;
            while ((line = reader.readLine()) != null) {
                raw.append(line);
            }
            JSONObject release = new JSONObject(raw.toString());
            String tag = release.optString("tag_name", "");
            if (tag.isEmpty()) {
                return UpdateInfo.error("没有找到发布版本");
            }
            String releaseUrl = release.optString("html_url", GITHUB_REPO_URL + "/releases");
            String downloadUrl = releaseUrl;
            JSONArray assets = release.optJSONArray("assets");
            if (assets != null) {
                for (int i = 0; i < assets.length(); i++) {
                    JSONObject asset = assets.optJSONObject(i);
                    if (asset == null) {
                        continue;
                    }
                    String name = asset.optString("name", "");
                    if (name.endsWith(".apk")) {
                        downloadUrl = asset.optString("browser_download_url", releaseUrl);
                        break;
                    }
                }
            }
            return UpdateInfo.ok(tag, downloadUrl);
        } catch (Exception e) {
            String message = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
            return UpdateInfo.error(message);
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    /** 兜底：读取 releases/latest 的 302 Location 拿 tag，再拼出 APK 地址（不消耗 API 配额）。 */
    private UpdateInfo fetchLatestReleaseViaRedirect() {
        HttpURLConnection connection = null;
        try {
            URL url = new URL(GITHUB_REPO_URL + "/releases/latest");
            connection = (HttpURLConnection) url.openConnection();
            connection.setInstanceFollowRedirects(false);
            connection.setConnectTimeout(15000);
            connection.setReadTimeout(20000);
            connection.setRequestProperty("User-Agent", "ChinGlish");
            int code = connection.getResponseCode();
            if (code < 300 || code >= 400) {
                return null;
            }
            String location = connection.getHeaderField("Location");
            if (location == null || location.isEmpty()) {
                return null;
            }
            int tagIndex = location.lastIndexOf("/tag/");
            if (tagIndex < 0) {
                return null;
            }
            String tag = location.substring(tagIndex + "/tag/".length()).trim();
            if (tag.isEmpty()) {
                return null;
            }
            String version = tag.startsWith("v") || tag.startsWith("V") ? tag.substring(1) : tag;
            String apkUrl = GITHUB_REPO_URL + "/releases/download/" + tag + "/chinglish-" + version + ".apk";
            return UpdateInfo.ok(tag, apkUrl);
        } catch (Exception e) {
            return null;
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    private void handleUpdateResult(String current, UpdateInfo info) {
        if (isFinishing()) {
            return;
        }
        if (info.error != null) {
            AlertDialog.Builder error = new AlertDialog.Builder(this)
                    .setTitle(R.string.check_update_failed)
                    .setMessage(info.error + "\n\n" + GITHUB_REPO_URL)
                    .setPositiveButton(R.string.open_github, new DialogInterface.OnClickListener() {
                        @Override
                        public void onClick(DialogInterface dialog, int which) {
                            openUrl(GITHUB_REPO_URL);
                        }
                    })
                    .setNegativeButton(R.string.close, null);
            showStyledDialog(error);
            return;
        }
        String latest = info.version.replaceFirst("^[vV]", "");
        if (compareVersions(latest, current) > 0) {
            AlertDialog.Builder update = new AlertDialog.Builder(this)
                    .setTitle(getString(R.string.new_version_found) + " " + latest)
                    .setMessage(getString(R.string.current_version) + " " + current
                            + "\n\n" + info.downloadUrl)
                    .setPositiveButton(R.string.open_download, new DialogInterface.OnClickListener() {
                        @Override
                        public void onClick(DialogInterface dialog, int which) {
                            openUrl(info.downloadUrl);
                        }
                    })
                    .setNegativeButton(R.string.close, null);
            showStyledDialog(update);
        } else {
            AlertDialog.Builder latestDialog = new AlertDialog.Builder(this)
                    .setTitle(R.string.already_latest)
                    .setMessage(getString(R.string.current_version) + " " + current)
                    .setPositiveButton(R.string.close, null);
            showStyledDialog(latestDialog);
        }
    }

    private static int compareVersions(String left, String right) {
        String[] a = left.replaceAll("[^0-9.]", "").split("\\.");
        String[] b = right.replaceAll("[^0-9.]", "").split("\\.");
        int count = Math.max(a.length, b.length);
        for (int i = 0; i < count; i++) {
            int x = 0;
            int y = 0;
            try {
                x = i < a.length ? Integer.parseInt(a[i]) : 0;
            } catch (Exception ignored) {
            }
            try {
                y = i < b.length ? Integer.parseInt(b[i]) : 0;
            } catch (Exception ignored) {
            }
            if (x != y) {
                return x > y ? 1 : -1;
            }
        }
        return 0;
    }

    private void openUrl(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Exception e) {
            toast("没有可用的浏览器");
        }
    }

    // ---------------------------------------------------------------------
    // Speech, TTS, clipboard
    // ---------------------------------------------------------------------

    private void initTts() {
        tts = new TextToSpeech(this, new TextToSpeech.OnInitListener() {
            @Override
            public void onInit(int status) {
                if (status != TextToSpeech.SUCCESS || tts == null) {
                    ttsReady = false;
                    return;
                }
                int result = tts.setLanguage(Locale.US);
                ttsReady = result != TextToSpeech.LANG_MISSING_DATA
                        && result != TextToSpeech.LANG_NOT_SUPPORTED;
                if (!ttsReady) {
                    toast(R.string.tts_lang_missing);
                }
            }
        });
    }

    private void speak(String text) {
        if (text == null || text.isEmpty()) {
            return;
        }
        if (!ttsReady || tts == null) {
            toast(R.string.tts_missing);
            return;
        }
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "ciwen-" + System.currentTimeMillis());
    }

    private void copyToClipboard(String text) {
        ClipboardManager manager = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (manager != null) {
            manager.setPrimaryClip(ClipData.newPlainText("ChinGlish", text));
            toast(R.string.copied);
        }
    }

    // ---------------------------------------------------------------------
    // Small helpers
    // ---------------------------------------------------------------------

    private CharSequence renderMarkdown(String text) {
        return MarkdownRenderer.render(text,
                getColor(R.color.md_code_bg),
                getColor(R.color.md_code_fg),
                getColor(R.color.md_link),
                getColor(R.color.md_quote),
                getColor(R.color.md_rule),
                getColor(R.color.accent),
                getColor(R.color.accent_dark),
                getColor(R.color.accent));
    }

    private CharSequence formatReply(String text) {
        if (wordDetailReply) {
            return DictionaryDetailRenderer.render(text,
                    getColor(R.color.text),
                    getColor(R.color.muted),
                    getColor(R.color.accent),
                    getColor(R.color.accent_dark),
                    getColor(R.color.danger));
        }
        return renderMarkdown(text);
    }

    private void showKeyboard() {
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null && input != null) {
            imm.showSoftInput(input, InputMethodManager.SHOW_IMPLICIT);
        }
    }

    private void hideKeyboard() {
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null && input != null) {
            imm.hideSoftInputFromWindow(input.getWindowToken(), 0);
        }
    }

    private static boolean containsChinese(String text) {
        if (text == null) {
            return false;
        }
        for (int i = 0; i < text.length(); ) {
            int codePoint = text.codePointAt(i);
            if (Character.UnicodeScript.of(codePoint) == Character.UnicodeScript.HAN) {
                return true;
            }
            i += Character.charCount(codePoint);
        }
        return false;
    }

    private static boolean looksLikeChineseSentence(String text) {
        String trimmed = text.trim();
        if (trimmed.length() > 14) {
            return true;
        }
        return trimmed.matches(".*[。！？!?；;…].*") || trimmed.contains("\n");
    }

    private static boolean looksLikeEnglishSentence(String text) {
        String trimmed = text.trim();
        if (trimmed.length() > 90) {
            return true;
        }
        int words = trimmed.isEmpty() ? 0 : trimmed.split("\\s+").length;
        if (words >= 6) {
            return true;
        }
        return words >= 3 && trimmed.matches(".*[.!?。！？].*");
    }

    private static String firstLine(String text) {
        if (text == null) {
            return "";
        }
        int newline = text.indexOf('\n');
        String line = newline >= 0 ? text.substring(0, newline) : text;
        line = line.trim();
        if (line.length() > 80) {
            line = line.substring(0, 80) + "…";
        }
        return line;
    }

    private static String shorten(String text, int max) {
        if (text == null) {
            return "";
        }
        String oneLine = text.replace('\n', ' ').trim();
        if (oneLine.length() <= max) {
            return oneLine;
        }
        return oneLine.substring(0, max) + "…";
    }

    private int dp(int value) {
        return Math.round(getResources().getDisplayMetrics().density * value);
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    private void toast(int resId) {
        Toast.makeText(this, resId, Toast.LENGTH_SHORT).show();
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        if (deepSeek != null) {
            deepSeek.close();
        }
        if (worker != null) {
            worker.shutdownNow();
        }
        if (dict != null) {
            dict.close();
        }
        if (tts != null) {
            try {
                tts.stop();
                tts.shutdown();
            } catch (Exception ignored) {
            }
        }
        super.onDestroy();
    }

    private static class UpdateInfo {
        String version;
        String downloadUrl;
        String error;

        static UpdateInfo ok(String version, String downloadUrl) {
            UpdateInfo info = new UpdateInfo();
            info.version = version;
            info.downloadUrl = downloadUrl;
            return info;
        }

        static UpdateInfo error(String error) {
            UpdateInfo info = new UpdateInfo();
            info.error = error;
            return info;
        }
    }

    private static class LookupResult {
        static final int LOADING = 0;
        static final int WORD = 1;
        static final int ZH = 2;
        static final int ZH_SUGGEST = 3;
        static final int EN_SUGGEST = 4;
        static final int SENTENCE = 5;
        static final int NONE = 6;

        int type;
        String query;
        DictionaryDb.Entry word;
        List<DictionaryDb.Entry> wordList;
        List<DictionaryDb.ZhEntry> zhList;
    }
}
