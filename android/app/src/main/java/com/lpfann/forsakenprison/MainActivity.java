package com.lpfann.forsakenprison;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Insets;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Build;
import android.os.Bundle;
import android.view.DisplayCutout;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import android.text.TextUtils;
import android.util.DisplayMetrics;
import android.util.SparseArray;
import android.util.TypedValue;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import Spiel.model.Entities.Items.Armor.Armor;
import Spiel.model.Entities.Items.Armor.Armor.Armortype;
import Spiel.model.Entities.Items.Bogen;
import Spiel.model.Entities.Items.Item;
import Spiel.model.Entities.Items.Waffe;
import Spiel.model.Entities.Player;

/**
 * Einzige Activity: Menü, Story, Spiel, Inventar, Pause, Hilfe, Credits, Game Over.
 */
public class MainActivity extends Activity implements GameView.Listener {

    private enum Screen { MENU, STORY, GAME }

    private static final int COLOR_BG = 0xFF272727;
    private static final int COLOR_ACCENT = 0xFFB75916;
    private static final int COLOR_WHITE = 0xFFFFFFFF;
    private static final int COLOR_PANEL = 0xFF2A2A2A;
    private static final int COLOR_SECTION = 0xFFFFB067;
    private static final int COLOR_TEXT = 0xFFEEEEEE;
    private static final int COLOR_DIVIDER = 0x33FFFFFF;
    private static final int COLOR_DIVIDER_SOFT = 0x1FFFFFFF;
    private static final int COLOR_ROW_ALT = 0x12FFFFFF;

    private static final String PREFS_NAME = "forsaken_prefs";
    private static final String PREF_LIGHTING = "lighting_enabled";

    private static final String STORY_TITLE = "Forsaken Prison";
    private static final String STORY_QUOTE =
            "„Wer hinabsteigt, findet Gold. Wer zurückkehrt, erzählt von Dunkelheit.“";
    private static final String[] STORY_PARAGRAPHS = {
            "Du bist ein abgebrannter Abenteurer — pleite, ohne Ruhm und mit einer letzten Münze in der Tasche. In einer verrauchten Taverne am Fuße der Berge hörst du das Geflüster der Fuhrleute: Tief in den Klippen liege ein verfluchtes Gefängnis, erbaut von einem längst vergessenen Orden. Wer seine Kammern betritt, soll auf Gold, alte Waffen und vergessene Schätze stoßen. Doch niemand, der hinabstieg, kehrte je zurück.",
            "Du zögerst nicht lange. Du kaufst Proviant, schärfst deine Klinge und brichst noch in derselben Nacht auf.",
            "Nach Tagen des Marsches ragt ein kahler Berg vor dir auf. In einem Tal zu seinen Füßen rotten verfallene Steinbauten vor sich hin, vom Wind zerfressen. Zwischen Wurzeln und Geröll findest du schließlich eine halb verfallene Tür, die in den Fels geschlagen wurde.",
            "Du stemmst dich gegen das morsche Holz. Ein kalter Luftzug streift dein Gesicht — und aus der Dunkelheit dahinter flackert ein schwaches Licht."
    };
    private static final String STORY_CLOSING = "Willkommen in Forsaken Prison.";

    private static final String HELP_TEXT =
            "Bedienung:\n"
                    + "Steuerkreuz unten links - Bewegung\n"
                    + "Angriff - Monster angreifen (gedrückt halten = automatisch weiter angreifen)\n"
                    + "Schuss - Pfeil mit dem ausgerüsteten Bogen schießen (Bogen im Inventar ausrüsten; gedrückt halten = automatisch nachladen/schießen)\n"
                    + "Aktion - Türen/Truhen/Gegenstände benutzen\n"
                    + "Trank - Heiltrank benutzen\n"
                    + "Menü - Pausenmenü\n"
                    + "Inventar - Ausrüstung und Items verwalten\n"
                    + "Licht - Beleuchtung an/aus\n"
                    + "Tastatur: WASD/Pfeile - Bewegung, Leertaste - Angriff, B - Schuss, E - Aktion, R - Trank, I - Inventar, L - Licht\n\n"
                    + "Ziel: \n"
                    + "-Töte die Monster die sich dir in den Weg stellen und finde Schätze.\n"
                    + "-Suche den Schlüssel zur Treppe um tiefer zu kommen\n"
                    + "-Je tiefer du im Dungeon bist desto schwerer werden die Monster... aber dort gibt es auch die besten Gegenstände ;)";

    private static final String CREDITS_TEXT =
            "Footsteps from HaelDB on OGA.org\n"
                    + "http://opengameart.org/content/footsteps-leather-cloth-armor\n\n"
                    + "All other sounds created with Bfxr\n"
                    + "http://www.bfxr.net/\n\n"
                    + "Player Skin and some Enemy skins by Redshrike\n"
                    + "http://opengameart.org/content/four-characters-my-lpc-entries\n\n"
                    + "Item Icons made by Henrique Lazarini (a.k.a.: Ails)\n"
                    + "http://opengameart.org/content/420-pixel-art-icons-for-medievalfantasy-rpg\n\n"
                    + "Some other Icons by Ravenmore\n"
                    + "http://opengameart.org/content/fantasy-icon-pack-by-ravenmore\n\n"
                    + "Character Sprites by wulax\n"
                    + "http://opengameart.org/content/lpc-medieval-fantasy-character-sprites";

    private float density;

    private FrameLayout root;
    private FrameLayout gameContainer;
    private GameView gameView;
    private View menuScreen;
    private View storyScreen;
    private View pauseOverlay;
    private View gameOverOverlay;
    private View helpOverlay;
    private View creditsOverlay;
    private View inventoryOverlay;
    private LinearLayout inventoryPanel;
    private LinearLayout inventoryEquipmentContent;
    private LinearLayout inventoryItemsList;
    private View inventoryEmptyLabel;
    private ScrollView inventoryItemsScroll;
    private InventoryLayout inventoryLayout;
    private final Map<Bitmap, SparseArray<Bitmap>> scaledIconCache = new IdentityHashMap<>();
    private Bitmap[][] singleItemIcons;
    private Bitmap[][] armorIcons;
    private Bitmap backpackIcon;
    private Bitmap smallPotionIcon;
    private Bitmap mediumPotionIcon;
    private Bitmap bigPotionIcon;
    private boolean inventoryIconsLoaded = false;
    private Button menuLoadButton;
    private Button pauseLoadButton;
    private Button pauseLightButton;
    private TextView gameOverScore;
    private boolean lightingEnabled = true;

    private GameController controller;
    private SoundPlayer soundPlayer;

    private Screen screen = Screen.MENU;
    private boolean hasStartedGame = false;
    private boolean pauseOpen = false;
    private boolean inventoryOpen = false;
    private boolean gameOverVisible = false;
    private boolean pausedByLifecycle = false;

    private boolean keyUp, keyDown, keyLeft, keyRight;
    private int lastKeyDir = TouchControlsState.DIR_NONE;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        density = getResources().getDisplayMetrics().density;

        MessageLog.install(new MessageLog.LineSink() {
            @Override
            public void onLine(String line) {
                android.util.Log.i("ForsakenPrison", line);
            }
        });

        root = new FrameLayout(this);
        root.setBackgroundColor(COLOR_BG);
        applyInsetsListener();

        controller = new GameController(new File(getFilesDir(), "save.ser"));
        lightingEnabled = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
                .getBoolean(PREF_LIGHTING, true);
        gameView = new GameView(this, controller);
        gameView.setLightingEnabled(lightingEnabled);
        gameView.setListener(this);
        soundPlayer = new SoundPlayer(this);
        controller.setObserver(gameView);
        controller.addObserver(soundPlayer);

        gameContainer = new FrameLayout(this);
        gameContainer.addView(gameView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        gameContainer.setVisibility(View.GONE);

        menuScreen = buildMenuScreen();
        storyScreen = buildStoryScreen();
        storyScreen.setVisibility(View.GONE);

        root.addView(gameContainer, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        root.addView(menuScreen, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        root.addView(storyScreen, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        setContentView(root);
        hideSystemUi();
        showMenu();
    }

    private void applyInsetsListener() {
        root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override
            public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
                int l = 0, t = 0, r = 0, b = 0;
                if (Build.VERSION.SDK_INT >= 30) {
                    // Systemleisten sind im immersiven Modus ausgeblendet; nur
                    // Display-Cutout und Pflicht-Gestenbereiche einschränken.
                    Insets i = insets.getInsets(
                            WindowInsets.Type.displayCutout()
                                    | WindowInsets.Type.mandatorySystemGestures());
                    l = i.left;
                    t = i.top;
                    r = i.right;
                    b = i.bottom;
                } else {
                    if (Build.VERSION.SDK_INT >= 28) {
                        DisplayCutout dc = insets.getDisplayCutout();
                        if (dc != null) {
                            l = dc.getSafeInsetLeft();
                            t = dc.getSafeInsetTop();
                            r = dc.getSafeInsetRight();
                            b = dc.getSafeInsetBottom();
                        }
                    }
                    if (Build.VERSION.SDK_INT >= 29) {
                        Insets m = insets.getMandatorySystemGestureInsets();
                        l = Math.max(l, m.left);
                        t = Math.max(t, m.top);
                        r = Math.max(r, m.right);
                        b = Math.max(b, m.bottom);
                    }
                }
                v.setPadding(l, t, r, b);
                DisplayMetrics dm = getResources().getDisplayMetrics();
                int cw = v.getWidth() > 0 ? v.getWidth() - l - r : dm.widthPixels - l - r;
                int ch = v.getHeight() > 0 ? v.getHeight() - t - b : dm.heightPixels - t - b;
                updateStoryScreenForContent(cw, ch);
                return insets;
            }
        });
    }

    // ------------------------------------------------------------- UI helpers

    private int dp(float value) {
        return Math.round(value * density);
    }

    private StateListDrawable makeButtonBackground() {
        GradientDrawable disabled = new GradientDrawable();
        disabled.setColor(0xFF333333);
        disabled.setStroke(dp(1), 0xFF666666);
        disabled.setCornerRadius(dp(6));

        GradientDrawable pressed = new GradientDrawable();
        pressed.setColor(COLOR_ACCENT);
        pressed.setStroke(dp(2), COLOR_WHITE);
        pressed.setCornerRadius(dp(6));

        GradientDrawable normal = new GradientDrawable();
        normal.setColor(0xFF2F2F2F);
        normal.setStroke(dp(1), COLOR_WHITE);
        normal.setCornerRadius(dp(6));

        StateListDrawable states = new StateListDrawable();
        states.addState(new int[]{-android.R.attr.state_enabled}, disabled);
        states.addState(new int[]{android.R.attr.state_pressed}, pressed);
        states.addState(new int[]{}, normal);
        return states;
    }

    private Button createButton(String text) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextColor(new ColorStateList(
                new int[][]{
                        new int[]{-android.R.attr.state_enabled},
                        new int[]{}
                },
                new int[]{0xFF777777, COLOR_WHITE}));
        b.setTextSize(18f);
        b.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD));
        b.setBackground(makeButtonBackground());
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setPadding(dp(12), 0, dp(12), 0);
        b.setStateListAnimator(null);
        return b;
    }

    private Button addButton(LinearLayout parent, String text, int widthDp, int heightDp, int marginDp) {
        Button b = createButton(text);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(widthDp), dp(heightDp));
        lp.setMargins(0, dp(marginDp), 0, dp(marginDp));
        parent.addView(b, lp);
        return b;
    }

    private String appVersionLabel() {
        try {
            String versionName = getPackageManager()
                    .getPackageInfo(getPackageName(), 0).versionName;
            if (versionName != null && !versionName.isEmpty()) {
                return "Version " + versionName;
            }
        } catch (Exception ignored) {
            // Fall through to safe fallback.
        }
        return "Version ?";
    }

    private TextView createText(String text, float sizeSp, int color, boolean serif, boolean bold) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(sizeSp);
        tv.setTextColor(color);
        if (serif) {
            tv.setTypeface(Typeface.create(Typeface.SERIF, bold ? Typeface.BOLD : Typeface.NORMAL));
        }
        return tv;
    }

    private Bitmap loadAssetBitmap(String path) {
        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inScaled = false;
        opts.inPreferredConfig = Bitmap.Config.ARGB_8888;
        try (InputStream in = getAssets().open(path)) {
            return BitmapFactory.decodeStream(in, null, opts);
        } catch (IOException e) {
            return null;
        }
    }

    // ----------------------------------------------------------------- screens

    private View buildMenuScreen() {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(COLOR_BG);
        scroll.setFillViewport(true);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL | Gravity.CENTER_VERTICAL);
        col.setPadding(dp(12), dp(4), dp(12), dp(4));

        Bitmap logo = loadAssetBitmap("resources/logo.png");
        if (logo != null) {
            ImageView iv = new ImageView(this);
            iv.setImageBitmap(logo);
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            iv.setAdjustViewBounds(true);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(260), dp(46));
            lp.setMargins(0, 0, 0, dp(4));
            col.addView(iv, lp);
        }

        Button newGame = addButton(col, "Neues Spiel", 280, 44, 2);
        newGame.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showStory();
            }
        });

        menuLoadButton = addButton(col, "Laden", 280, 44, 2);
        menuLoadButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                loadFromMenu();
            }
        });

        Button help = addButton(col, "Hilfe", 280, 44, 2);
        help.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showHelp();
            }
        });

        Button credits = addButton(col, "Credits", 280, 44, 2);
        credits.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showCredits();
            }
        });

        Button exit = addButton(col, "Beenden", 280, 44, 2);
        exit.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });

        TextView version = createText(appVersionLabel(), 11f, 0xFF888888, true, false);
        version.setGravity(Gravity.CENTER_HORIZONTAL);
        LinearLayout.LayoutParams versionLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        versionLp.setMargins(0, dp(8), 0, 0);
        col.addView(version, versionLp);

        scroll.addView(col, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return scroll;
    }

    private int prevStoryContentW = -1;
    private int prevStoryContentH = -1;

    private View buildStoryScreen() {
        DisplayMetrics dm = getResources().getDisplayMetrics();
        float widthDp = dm.widthPixels / density;
        float heightDp = dm.heightPixels / density;
        prevStoryContentW = dm.widthPixels;
        prevStoryContentH = dm.heightPixels;
        return buildStoryScreen(StoryLayout.forContent(widthDp, heightDp), widthDp);
    }

    /**
     * Baut den Story-Bildschirm für die tatsächlich verfügbare Inhaltsgröße neu
     * (nach Anwenden der Window-Insets), damit das Panel nicht breiter als sein
     * Elternbereich wird und die Zweispalten-Umschaltung zur realen Fläche passt.
     */
    private void updateStoryScreenForContent(int contentW, int contentH) {
        if (contentW <= 0 || contentH <= 0 || density <= 0f) {
            return;
        }
        if (Math.abs(contentW - prevStoryContentW) < 2
                && Math.abs(contentH - prevStoryContentH) < 2) {
            return;
        }
        prevStoryContentW = contentW;
        prevStoryContentH = contentH;
        float widthDp = contentW / density;
        float heightDp = contentH / density;
        StoryLayout m = StoryLayout.forContent(widthDp, heightDp);
        View fresh = buildStoryScreen(m, widthDp);
        View old = storyScreen;
        if (old != null && old.getParent() == root) {
            int index = root.indexOfChild(old);
            boolean visible = old.getVisibility() == View.VISIBLE;
            root.removeView(old);
            fresh.setVisibility(visible ? View.VISIBLE : View.GONE);
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
            if (index >= 0) {
                root.addView(fresh, index, lp);
            } else {
                root.addView(fresh, lp);
            }
        }
        storyScreen = fresh;
    }

    private View buildStoryScreen(StoryLayout m, float contentWidthDp) {
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(COLOR_BG);

        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable panelBg = new GradientDrawable();
        panelBg.setColor(COLOR_PANEL);
        panelBg.setCornerRadius(dp(16));
        panelBg.setStroke(dp(2), COLOR_ACCENT);
        panel.setBackground(panelBg);
        panel.setPadding(dp(m.panelPaddingH), dp(m.panelPaddingV),
                dp(m.panelPaddingH), dp(m.panelPaddingV));

        TextView title = createText(STORY_TITLE, m.titleTextSp, COLOR_ACCENT, true, true);
        title.setGravity(Gravity.CENTER);
        title.setIncludeFontPadding(false);
        if (Build.VERSION.SDK_INT >= 21) {
            title.setLetterSpacing(0.04f);
        }
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        titleLp.setMargins(0, 0, 0, dp(4));
        panel.addView(title, titleLp);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(true);
        scroll.setScrollbarFadingEnabled(false);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(2), 0, dp(2), 0);

        TextView quote = createText(STORY_QUOTE, m.quoteTextSp, 0xFFFFD9A8, true, false);
        quote.setTypeface(Typeface.create(Typeface.SERIF, Typeface.ITALIC));
        quote.setGravity(Gravity.CENTER);
        quote.setLineSpacing(0f, 1.05f);
        LinearLayout.LayoutParams quoteLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        quoteLp.setMargins(0, 0, 0, dp(m.quoteBottomMargin));
        content.addView(quote, quoteLp);

        if (m.twoColumn) {
            LinearLayout columns = new LinearLayout(this);
            columns.setOrientation(LinearLayout.HORIZONTAL);
            columns.setBaselineAligned(false);
            String[] leftParagraphs = {STORY_PARAGRAPHS[0]};
            String[] rightParagraphs = new String[STORY_PARAGRAPHS.length - 1];
            System.arraycopy(STORY_PARAGRAPHS, 1, rightParagraphs, 0, rightParagraphs.length);
            addStoryColumn(columns, m, leftParagraphs, 0, dp(m.columnGap));
            addStoryColumn(columns, m, rightParagraphs, dp(m.columnGap), 0);
            content.addView(columns, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        } else {
            for (int i = 0; i < STORY_PARAGRAPHS.length; i++) {
                TextView tv = createText(STORY_PARAGRAPHS[i], m.bodyTextSp, COLOR_TEXT, true, false);
                tv.setLineSpacing(0f, m.lineSpacingMultiplier);
                tv.setGravity(Gravity.START);
                LinearLayout.LayoutParams pLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                pLp.setMargins(0, 0, 0, dp(m.paragraphGap));
                content.addView(tv, pLp);
            }
        }

        TextView closing = createText(STORY_CLOSING, m.closingTextSp, COLOR_WHITE, true, true);
        closing.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams closingLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        closingLp.setMargins(0, dp(m.closingTopMargin), 0, dp(m.closingBottomMargin));
        content.addView(closing, closingLp);

        scroll.addView(content, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        panel.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        if (!m.twoColumn) {
            // Klarer Scroll-Hinweis auf schmalen Viewports (z. B. 640x360dp).
            TextView hint = createText("weiterlesen …", 11f, 0xFFB8B8B8, true, false);
            hint.setGravity(Gravity.CENTER);
            hint.setIncludeFontPadding(false);
            panel.addView(hint, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(m.hintHeight)));
        }

        Button start = createButton("Start");
        start.setTextSize(18f);
        start.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startGame();
            }
        });
        LinearLayout.LayoutParams startLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(m.startButtonHeight));
        startLp.setMargins(0, dp(m.startButtonTopMargin), 0, 0);
        panel.addView(start, startLp);

        int panelW = dp(m.panelWidthDp(contentWidthDp));
        FrameLayout.LayoutParams panelLp = new FrameLayout.LayoutParams(
                panelW, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.CENTER);
        panelLp.setMargins(0, dp(m.panelMarginV), 0, dp(m.panelMarginV));
        root.addView(panel, panelLp);
        return root;
    }

    private void addStoryColumn(LinearLayout columns, StoryLayout m, String[] paragraphs,
                                int leftMargin, int rightMargin) {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        for (int i = 0; i < paragraphs.length; i++) {
            TextView tv = createText(paragraphs[i], m.bodyTextSp, COLOR_TEXT, true, false);
            tv.setLineSpacing(0f, m.lineSpacingMultiplier);
            tv.setGravity(Gravity.START);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, 0, 0, i < paragraphs.length - 1 ? dp(m.paragraphGap) : 0);
            col.addView(tv, lp);
        }
        LinearLayout.LayoutParams colLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        colLp.leftMargin = leftMargin;
        colLp.rightMargin = rightMargin;
        columns.addView(col, colLp);
    }

    private View buildPauseOverlay() {
        FrameLayout overlay = new FrameLayout(this);
        overlay.setBackgroundColor(0xB3000000);
        overlay.setClickable(true);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER);
        col.setPadding(dp(12), dp(6), dp(12), dp(6));

        LinearLayout row1 = addGridRow(col);
        Button resume = addGridButton(row1, "Weiterspielen");
        resume.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                hidePauseAndResume();
            }
        });
        Button save = addGridButton(row1, "Speichern");
        save.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                saveFromPause();
            }
        });

        LinearLayout row2 = addGridRow(col);
        pauseLoadButton = addGridButton(row2, "Laden");
        pauseLoadButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                loadFromPause();
            }
        });
        Button help = addGridButton(row2, "Hilfe");
        help.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showHelp();
            }
        });

        LinearLayout row3 = addGridRow(col);
        Button credits = addGridButton(row3, "Credits");
        credits.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showCredits();
            }
        });
        Button mainMenu = addGridButton(row3, "Zum Hauptmenü");
        mainMenu.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                goToMainMenuFromPause();
            }
        });

        LinearLayout row4 = addGridRow(col);
        pauseLightButton = addGridButton(row4, lightingLabel());
        pauseLightButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                toggleLighting();
            }
        });
        Button exit = addGridButton(row4, "Beenden");
        exit.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });

        scroll.addView(col, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        overlay.addView(scroll, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        return overlay;
    }

    private LinearLayout addGridRow(LinearLayout parent) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER);
        parent.addView(row, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return row;
    }

    private Button addGridButton(LinearLayout row, String text) {
        Button b = createButton(text);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(200), dp(44));
        lp.setMargins(dp(3), dp(2), dp(3), dp(2));
        row.addView(b, lp);
        return b;
    }

    private View buildGameOverOverlay() {
        FrameLayout overlay = new FrameLayout(this);
        overlay.setBackgroundColor(0xFF000000);
        overlay.setClickable(true);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER);
        col.setPadding(dp(20), dp(12), dp(20), dp(12));

        TextView title = createText("GAME OVER", 44f, 0xFFFF3333, true, true);
        title.setGravity(Gravity.CENTER);
        col.addView(title, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        gameOverScore = createText("", 18f, COLOR_WHITE, true, false);
        gameOverScore.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams scoreLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        scoreLp.setMargins(0, dp(12), 0, dp(20));
        col.addView(gameOverScore, scoreLp);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER);

        Button restart = createButton("Neustarten");
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(dp(180), dp(52));
        rlp.setMargins(dp(8), 0, dp(8), 0);
        restart.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                hideGameOver();
                hasStartedGame = true;
                controller.restartGame();
                showGame();
            }
        });
        row.addView(restart, rlp);

        Button exit = createButton("Beenden");
        LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(dp(180), dp(52));
        elp.setMargins(dp(8), 0, dp(8), 0);
        exit.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
        row.addView(exit, elp);

        col.addView(row, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.gravity = Gravity.CENTER;
        overlay.addView(col, clp);
        return overlay;
    }

    private View buildTextOverlay(String text, int backgroundColor, int textSizeSp) {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setBackgroundColor(backgroundColor);
        col.setPadding(dp(14), dp(10), dp(14), dp(10));
        // Overlay-Root verschluckt alle Taps (kein Durchfallen auf darunterliegende Buttons).
        col.setClickable(true);
        col.setFocusable(true);
        col.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
            }
        });

        ScrollView scroll = new ScrollView(this);
        TextView tv = createText(text, textSizeSp, COLOR_WHITE, true, false);
        tv.setLineSpacing(dp(3), 1f);
        tv.setPadding(dp(10), dp(8), dp(10), dp(8));
        scroll.addView(tv, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        col.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        Button close = createButton("Schließen");
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(48));
        lp.setMargins(0, dp(8), 0, 0);
        col.addView(close, lp);
        return col;
    }

    private void showHelp() {
        if (helpOverlay != null) {
            return;
        }
        View v = buildTextOverlay(HELP_TEXT, COLOR_ACCENT, 15);
        Button close = findCloseButton(v);
        close.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                closeHelp();
            }
        });
        helpOverlay = v;
        root.addView(helpOverlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private void closeHelp() {
        if (helpOverlay != null) {
            root.removeView(helpOverlay);
            helpOverlay = null;
        }
    }

    private void showCredits() {
        if (creditsOverlay != null) {
            return;
        }
        View v = buildTextOverlay(CREDITS_TEXT, COLOR_BG, 14);
        Button close = findCloseButton(v);
        close.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                closeCredits();
            }
        });
        creditsOverlay = v;
        root.addView(creditsOverlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private void closeCredits() {
        if (creditsOverlay != null) {
            root.removeView(creditsOverlay);
            creditsOverlay = null;
        }
    }

    private Button findCloseButton(View overlay) {
        LinearLayout col = (LinearLayout) overlay;
        View last = col.getChildAt(col.getChildCount() - 1);
        return (Button) last;
    }

    // ------------------------------------------------------------- inventory

    private void ensureInventoryIcons() {
        if (inventoryIconsLoaded) {
            return;
        }
        inventoryIconsLoaded = true;

        singleItemIcons = new Bitmap[8][8];
        Bitmap allItems = loadAssetBitmap("resources/items1.png");
        if (allItems != null) {
            int cell = 32;
            for (int x = 0; x < 8; x++) {
                for (int y = 0; y < 8; y++) {
                    int px = x * cell;
                    int py = y * cell;
                    if (px + cell <= allItems.getWidth() && py + cell <= allItems.getHeight()) {
                        singleItemIcons[x][y] = Bitmap.createBitmap(allItems, px, py, cell, cell);
                    }
                }
            }
        }

        armorIcons = new Bitmap[5][20];
        for (Armortype ar : Armortype.values()) {
            for (int i = 1; i < 20; i++) {
                Bitmap icon = loadAssetBitmap("resources/items/" + ar.name() + " (" + i + ").png");
                if (icon == null) {
                    break;
                }
                armorIcons[ar.getValue()][i] = icon;
            }
        }

        backpackIcon = loadAssetBitmap("resources/backpack.png");
        smallPotionIcon = loadAssetBitmap("resources/small-potion.png");
        mediumPotionIcon = loadAssetBitmap("resources/medium-potion.png");
        bigPotionIcon = loadAssetBitmap("resources/big-potion.png");
    }

    private Bitmap singleItemIcon(int x, int y) {
        if (singleItemIcons == null || x < 0 || x >= singleItemIcons.length
                || y < 0 || y >= singleItemIcons[0].length) {
            return null;
        }
        return singleItemIcons[x][y];
    }

    private Bitmap armorIcon(Armor armor) {
        if (armor == null || armorIcons == null || armor.getType() == null) {
            return null;
        }
        int type = armor.getType().getValue();
        if (type < 0 || type >= armorIcons.length) {
            return null;
        }
        int lvl = armor.getItemlvl();
        if (lvl >= 0 && lvl < armorIcons[type].length && armorIcons[type][lvl] != null) {
            return armorIcons[type][lvl];
        }
        int sx = armor.getSubimagex();
        int sy = armor.getSubimagey();
        if (sx >= 0 && sx < armorIcons.length && sy >= 0 && sy < armorIcons[sx].length) {
            return armorIcons[sx][sy];
        }
        return null;
    }

    private Bitmap itemIcon(Item item) {
        if (item instanceof Armor) {
            return armorIcon((Armor) item);
        }
        if (item instanceof Waffe || item instanceof Bogen) {
            return singleItemIcon(item.getSubimagex(), item.getSubimagey());
        }
        return null;
    }

    private Bitmap scaledIcon(Bitmap src, int sizeDp) {
        if (src == null) {
            return null;
        }
        int target = dp(sizeDp);
        SparseArray<Bitmap> bySize = scaledIconCache.get(src);
        if (bySize == null) {
            bySize = new SparseArray<>();
            scaledIconCache.put(src, bySize);
        }
        Bitmap scaled = bySize.get(target);
        if (scaled == null) {
            scaled = Bitmap.createScaledBitmap(src, target, target, false);
            bySize.put(target, scaled);
        }
        return scaled;
    }

    private ImageView iconView(Bitmap bmp, int sizeDp) {
        ImageView iv = new ImageView(this);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        Bitmap scaled = scaledIcon(bmp, sizeDp);
        if (scaled != null) {
            iv.setImageBitmap(scaled);
        }
        iv.setLayoutParams(new LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp)));
        return iv;
    }

    private TextView sectionHeader(String text) {
        InventoryLayout m = inventoryLayout;
        TextView tv = createText(text, m.sectionTextSp, COLOR_SECTION, true, true);
        tv.setIncludeFontPadding(false);
        tv.setGravity(Gravity.CENTER_VERTICAL);
        tv.setSingleLine(true);
        return tv;
    }

    /**
     * Kompakte Ausrüstungswerte bleiben einzeilig, damit die linke Spalte
     * ihr Höhenbudget einhält; lange Namen werden statt umzubrechen verkleinert.
     */
    private void fitCompactSingleLine(TextView tv, float minSp) {
        tv.setSingleLine(true);
        tv.setEllipsize(null);
        if (Build.VERSION.SDK_INT >= 26) {
            tv.setAutoSizeTextTypeUniformWithConfiguration(
                    Math.round(minSp), Math.round(inventoryLayout.bodyTextSp),
                    1, TypedValue.COMPLEX_UNIT_SP);
        } else if (tv.getText().length() > 22) {
            float scaled = inventoryLayout.bodyTextSp * 22f / tv.getText().length();
            tv.setTextSize(Math.max(minSp, scaled));
        }
    }

    private View buildInventoryOverlay() {
        ensureInventoryIcons();
        final InventoryLayout m = inventoryLayout;

        FrameLayout overlay = new FrameLayout(this);
        overlay.setBackgroundColor(0xB3000000);
        overlay.setClickable(true);
        overlay.setFocusable(true);
        overlay.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
            }
        });

        inventoryPanel = new LinearLayout(this);
        inventoryPanel.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable panelBg = new GradientDrawable();
        panelBg.setColor(COLOR_PANEL);
        panelBg.setCornerRadius(dp(16));
        panelBg.setStroke(dp(2), COLOR_ACCENT);
        inventoryPanel.setBackground(panelBg);
        inventoryPanel.setPadding(dp(m.panelPaddingH), dp(m.panelPaddingV),
                dp(m.panelPaddingH), dp(m.panelPaddingV));
        inventoryPanel.setClickable(true);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.addView(iconView(backpackIcon, m.headerIconDp));
        TextView title = createText("Ausrüstung", m.headerTitleSp, COLOR_WHITE, true, true);
        title.setIncludeFontPadding(false);
        title.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
        titleLp.leftMargin = dp(m.headerTitleMarginLeft);
        header.addView(title, titleLp);
        Button close = createButton("Schließen");
        close.setTextSize(m.closeTextSp);
        close.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                closeInventoryAndResume();
            }
        });
        header.addView(close, new LinearLayout.LayoutParams(
                dp(m.closeWidth), dp(m.closeHeight)));
        inventoryPanel.addView(header, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(m.headerHeight)));

        View headerDivider = new View(this);
        headerDivider.setBackgroundColor(COLOR_DIVIDER);
        LinearLayout.LayoutParams hdlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(1));
        hdlp.topMargin = dp(m.headerDividerMargin);
        hdlp.bottomMargin = dp(m.headerDividerMargin);
        inventoryPanel.addView(headerDivider, hdlp);

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.HORIZONTAL);

        ScrollView leftScroll = new ScrollView(this);
        leftScroll.setVerticalScrollBarEnabled(m.compact);
        leftScroll.setScrollbarFadingEnabled(!m.compact);
        leftScroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        inventoryEquipmentContent = new LinearLayout(this);
        inventoryEquipmentContent.setOrientation(LinearLayout.VERTICAL);
        leftScroll.addView(inventoryEquipmentContent, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        body.addView(leftScroll, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, m.leftWeight));

        View verticalDivider = new View(this);
        verticalDivider.setBackgroundColor(m.compact ? COLOR_DIVIDER_SOFT : COLOR_DIVIDER);
        LinearLayout.LayoutParams vdlp = new LinearLayout.LayoutParams(
                dp(m.dividerWidth), ViewGroup.LayoutParams.MATCH_PARENT);
        vdlp.leftMargin = dp(m.dividerMargin);
        vdlp.rightMargin = dp(m.dividerMargin);
        body.addView(verticalDivider, vdlp);

        LinearLayout rightPane = new LinearLayout(this);
        rightPane.setOrientation(LinearLayout.VERTICAL);
        TextView listTitle = sectionHeader("Inventar");
        rightPane.addView(listTitle, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(m.sectionHeight)));

        FrameLayout listArea = new FrameLayout(this);
        inventoryItemsScroll = new ScrollView(this);
        inventoryItemsScroll.setVerticalScrollBarEnabled(true);
        inventoryItemsScroll.setScrollbarFadingEnabled(!m.compact);
        inventoryItemsScroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        inventoryItemsList = new LinearLayout(this);
        inventoryItemsList.setOrientation(LinearLayout.VERTICAL);
        inventoryItemsScroll.addView(inventoryItemsList, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        listArea.addView(inventoryItemsScroll, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        TextView empty = createText("Inventar ist leer", m.emptyTextSp, COLOR_TEXT, true, true);
        empty.setGravity(Gravity.CENTER);
        listArea.addView(empty, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        inventoryEmptyLabel = empty;

        rightPane.addView(listArea, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        body.addView(rightPane, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, m.rightWeight));
        inventoryPanel.addView(body, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        FrameLayout.LayoutParams panelLp = new FrameLayout.LayoutParams(
                0, 0, Gravity.CENTER);
        overlay.addView(inventoryPanel, panelLp);
        updateInventoryPanelSize();
        return overlay;
    }

    private void updateInventoryPanelSize() {
        if (inventoryPanel == null) {
            return;
        }
        int contentW = root.getWidth() - root.getPaddingLeft() - root.getPaddingRight();
        int contentH = root.getHeight() - root.getPaddingTop() - root.getPaddingBottom();
        if (contentW <= 0 || contentH <= 0) {
            DisplayMetrics dm = getResources().getDisplayMetrics();
            contentW = dm.widthPixels;
            contentH = dm.heightPixels;
        }
        int width = Math.round(contentW * InventoryLayout.PANEL_SIZE_FRACTION);
        int height = Math.round(contentH * InventoryLayout.PANEL_SIZE_FRACTION);
        ViewGroup.LayoutParams existing = inventoryPanel.getLayoutParams();
        if (existing instanceof FrameLayout.LayoutParams
                && existing.width == width && existing.height == height) {
            return;
        }
        inventoryPanel.setLayoutParams(new FrameLayout.LayoutParams(width, height, Gravity.CENTER));
    }

    private InventoryLayout computeInventoryLayout() {
        int contentW = root.getWidth() - root.getPaddingLeft() - root.getPaddingRight();
        int contentH = root.getHeight() - root.getPaddingTop() - root.getPaddingBottom();
        if (contentW <= 0 || contentH <= 0) {
            DisplayMetrics dm = getResources().getDisplayMetrics();
            contentW = dm.widthPixels;
            contentH = dm.heightPixels;
        }
        return InventoryLayout.forContent(contentW / density, contentH / density);
    }

    private void refreshInventory() {
        if (inventoryEquipmentContent == null || inventoryItemsList == null) {
            return;
        }
        final InventoryLayout m = inventoryLayout;
        ensureInventoryIcons();
        inventoryEquipmentContent.removeAllViews();
        inventoryItemsList.removeAllViews();
        Player p = controller != null ? controller.getPlayer() : null;
        if (p == null) {
            return;
        }

        Waffe weapon = p.getWeapon();
        Bogen bow = p.getBogen();

        addSection("Waffen");
        addWeaponRow(weapon);
        addBowRow(bow);

        addSection("Rüstung");
        addArmorSlot(0, "Körperrüstung", p.getArmor(Armortype.BodyArmor), "Keine Rüstung");
        addArmorSlot(1, "Helm", p.getArmor(Armortype.Helmet), "Kein Helm");
        addArmorSlot(2, "Schuhe", p.getArmor(Armortype.Shoes), "Keine Schuhe");
        addArmorSlot(3, "Handschuhe", p.getArmor(Armortype.Gloves), "Keine Handschuhe");
        addArmorSlot(4, "Schild", p.getArmor(Armortype.Shield), "Kein Schild");

        addSection("Werte");
        TextView stats = createText(
                InventoryText.statsSummary(p.getDefence(), weapon, p.getCoins()),
                m.statsTextSp, COLOR_TEXT, true, true);
        stats.setIncludeFontPadding(false);
        stats.setGravity(Gravity.CENTER_VERTICAL);
        if (m.statsSingleLine) {
            stats.setSingleLine(true);
            stats.setEllipsize(TextUtils.TruncateAt.END);
            inventoryEquipmentContent.addView(stats, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(m.statsRowMinHeight)));
        } else {
            stats.setSingleLine(false);
            stats.setEllipsize(null);
            stats.setMinHeight(dp(m.statsRowMinHeight));
            inventoryEquipmentContent.addView(stats, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }

        addSection("Tränke");
        LinearLayout potionsRow = new LinearLayout(this);
        potionsRow.setOrientation(LinearLayout.HORIZONTAL);
        potionsRow.setGravity(Gravity.CENTER_VERTICAL);
        addPotionCount(potionsRow, smallPotionIcon, "Klein: ", p.getSmallpotions());
        addPotionCount(potionsRow, mediumPotionIcon, "Mittel: ", p.getMediumpotions());
        addPotionCount(potionsRow, bigPotionIcon, "Groß: ", p.getBigpotions());
        inventoryEquipmentContent.addView(potionsRow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(m.potionRowHeight)));

        List<Item> items = new ArrayList<>(p.getInventar());
        boolean empty = items.isEmpty();
        inventoryEmptyLabel.setVisibility(empty ? View.VISIBLE : View.GONE);
        inventoryItemsScroll.setVisibility(empty ? View.GONE : View.VISIBLE);
        for (int i = 0; i < items.size(); i++) {
            addInventoryItemRow(items.get(i), i);
        }
        inventoryItemsScroll.scrollTo(0, 0);
    }

    private void addSection(String text) {
        inventoryEquipmentContent.addView(sectionHeader(text),
                new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                        dp(inventoryLayout.sectionHeight)));
    }

    private void addWeaponRow(Waffe weapon) {
        addWeaponSlotRow(weapon, InventoryText.weaponName(weapon)
                + "  Schaden: " + InventoryText.weaponDamage(weapon));
    }

    private void addBowRow(Bogen bow) {
        addWeaponSlotRow(bow, InventoryText.bowLabel(bow, "Kein Bogen"));
    }

    private void addWeaponSlotRow(Item equipped, String label) {
        final InventoryLayout m = inventoryLayout;
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(iconView(equipped == null ? null : itemIcon(equipped), m.weaponIconDp));
        TextView text = createText(label, m.bodyTextSp, COLOR_TEXT, true, true);
        text.setIncludeFontPadding(false);
        text.setGravity(Gravity.CENTER_VERTICAL);
        if (m.compact) {
            fitCompactSingleLine(text, 8f);
        } else {
            text.setSingleLine(true);
            text.setEllipsize(TextUtils.TruncateAt.END);
        }
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                0, m.compact ? ViewGroup.LayoutParams.WRAP_CONTENT
                        : ViewGroup.LayoutParams.MATCH_PARENT, 1f);
        lp.leftMargin = dp(m.weaponTextGap);
        row.addView(text, lp);
        row.setMinimumHeight(dp(m.weaponRowMinHeight));
        inventoryEquipmentContent.addView(row, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                m.compact ? ViewGroup.LayoutParams.WRAP_CONTENT : dp(m.weaponRowMinHeight)));
    }

    private void addArmorSlot(int index, String slotName, Armor armor, String emptyText) {
        final InventoryLayout m = inventoryLayout;
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        if (index % 2 == 1) {
            row.setBackgroundColor(COLOR_ROW_ALT);
        }

        TextView slot = createText(slotName + ":", m.bodyTextSp, COLOR_TEXT, true, true);
        slot.setIncludeFontPadding(false);
        slot.setSingleLine(true);
        slot.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(slot, new LinearLayout.LayoutParams(
                dp(m.armorLabelWidth), m.compact ? ViewGroup.LayoutParams.WRAP_CONTENT
                        : ViewGroup.LayoutParams.MATCH_PARENT));
        row.addView(iconView(armor == null ? null : armorIcon(armor), m.armorIconDp));

        TextView value = createText(InventoryText.armorLabel(armor, emptyText),
                m.bodyTextSp, COLOR_TEXT, true, true);
        value.setIncludeFontPadding(false);
        value.setGravity(Gravity.CENTER_VERTICAL);
        if (m.compact) {
            fitCompactSingleLine(value, 7f);
        } else {
            value.setSingleLine(true);
            value.setEllipsize(TextUtils.TruncateAt.END);
        }
        LinearLayout.LayoutParams valueLp = new LinearLayout.LayoutParams(
                0, m.compact ? ViewGroup.LayoutParams.WRAP_CONTENT
                        : ViewGroup.LayoutParams.MATCH_PARENT, 1f);
        valueLp.leftMargin = dp(m.armorGap);
        row.addView(value, valueLp);

        row.setMinimumHeight(dp(m.armorRowMinHeight));
        inventoryEquipmentContent.addView(row, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                m.compact ? ViewGroup.LayoutParams.WRAP_CONTENT : dp(m.armorRowMinHeight)));
    }

    private void addPotionCount(LinearLayout row, Bitmap icon, String label, int count) {
        final InventoryLayout m = inventoryLayout;
        row.addView(iconView(icon, m.potionIconDp));
        TextView tv = createText(label + count, m.bodyTextSp, COLOR_TEXT, true, true);
        tv.setIncludeFontPadding(false);
        tv.setSingleLine(true);
        tv.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT);
        lp.leftMargin = dp(m.potionTextLeftMargin);
        lp.rightMargin = dp(m.potionTextRightMargin);
        row.addView(tv, lp);
    }

    private void styleInventoryRowButton(Button b) {
        final InventoryLayout m = inventoryLayout;
        b.setTextSize(m.itemButtonTextSp);
        b.setSingleLine(true);
        b.setPadding(dp(m.itemButtonPadH), 0, dp(m.itemButtonPadH), 0);
    }

    private void addInventoryItemRow(final Item item, int index) {
        final InventoryLayout m = inventoryLayout;
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(m.itemRowPadH), 0, dp(m.itemRowPadH), 0);
        if (index % 2 == 1) {
            row.setBackgroundColor(COLOR_ROW_ALT);
        }

        row.addView(iconView(itemIcon(item), m.itemIconDp));
        TextView label = createText(InventoryText.rowLabel(item),
                m.itemTextSp, COLOR_TEXT, true, true);
        label.setIncludeFontPadding(false);
        label.setGravity(Gravity.CENTER_VERTICAL);
        if (m.compact) {
            label.setSingleLine(false);
            label.setEllipsize(null);
        } else {
            label.setSingleLine(true);
            label.setEllipsize(TextUtils.TruncateAt.END);
        }
        LinearLayout.LayoutParams labelLp = new LinearLayout.LayoutParams(
                0, m.compact ? ViewGroup.LayoutParams.WRAP_CONTENT
                        : ViewGroup.LayoutParams.MATCH_PARENT, 1f);
        labelLp.leftMargin = dp(m.itemLabelGapLeft);
        labelLp.rightMargin = dp(m.itemLabelGapRight);
        row.addView(label, labelLp);

        Button use = createButton("Benutzen");
        styleInventoryRowButton(use);
        LinearLayout.LayoutParams useLp = new LinearLayout.LayoutParams(
                dp(m.itemButtonWidth), dp(m.itemButtonHeight));
        useLp.rightMargin = dp(m.itemButtonGap);
        use.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Player current = controller.getPlayer();
                if (current == null) {
                    return;
                }
                String name = item.getName();
                try {
                    current.useItem(item);
                    Toast.makeText(MainActivity.this, "Benutzt: " + name,
                            Toast.LENGTH_SHORT).show();
                } catch (Throwable t) {
                    Toast.makeText(MainActivity.this, "Benutzen fehlgeschlagen: " + t.getMessage(),
                            Toast.LENGTH_SHORT).show();
                } finally {
                    refreshInventory();
                }
            }
        });
        row.addView(use, useLp);

        Button sell = createButton("Verkaufen");
        styleInventoryRowButton(sell);
        LinearLayout.LayoutParams sellLp = new LinearLayout.LayoutParams(
                dp(m.itemButtonWidth), dp(m.itemButtonHeight));
        sell.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Player current = controller.getPlayer();
                if (current == null) {
                    return;
                }
                String name = item.getName();
                int before = current.getCoins();
                try {
                    current.sellItem(item);
                    int gained = current.getCoins() - before;
                    Toast.makeText(MainActivity.this,
                            "Verkauft: " + name + " (+" + gained + " Münzen)",
                            Toast.LENGTH_SHORT).show();
                } catch (Throwable t) {
                    Toast.makeText(MainActivity.this, "Verkaufen fehlgeschlagen: " + t.getMessage(),
                            Toast.LENGTH_SHORT).show();
                } finally {
                    refreshInventory();
                }
            }
        });
        row.addView(sell, sellLp);

        row.setMinimumHeight(dp(m.itemRowHeight));
        inventoryItemsList.addView(row, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                m.compact ? ViewGroup.LayoutParams.WRAP_CONTENT : dp(m.itemRowHeight)));
    }

    private void showInventory() {
        if (inventoryOpen || screen != Screen.GAME || pauseOpen || gameOverVisible) {
            return;
        }
        inventoryOpen = true;
        controller.pauseGame();
        gameView.cancelTouches();
        gameView.clearArrow();
        clearKeyboardDirection();
        InventoryLayout layout = computeInventoryLayout();
        if (inventoryOverlay == null || inventoryLayout == null
                || inventoryLayout.compact != layout.compact) {
            if (inventoryOverlay != null && inventoryOverlay.getParent() != null) {
                root.removeView(inventoryOverlay);
            }
            inventoryOverlay = null;
            inventoryLayout = layout;
            inventoryOverlay = buildInventoryOverlay();
        }
        updateInventoryPanelSize();
        refreshInventory();
        root.addView(inventoryOverlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private void removeInventoryOverlay() {
        if (inventoryOverlay != null && inventoryOverlay.getParent() != null) {
            root.removeView(inventoryOverlay);
        }
        inventoryOpen = false;
    }

    private void closeInventoryAndResume() {
        if (!inventoryOpen) {
            return;
        }
        removeInventoryOverlay();
        controller.resumeGame();
        gameView.requestFocus();
    }

    private void closeInventoryIfOpen() {
        if (inventoryOpen) {
            removeInventoryOverlay();
        }
    }

    // ------------------------------------------------------------ screen flow

    private void showMenu() {
        screen = Screen.MENU;
        if (gameView != null) {
            gameView.clearArrow();
            gameView.clearAnimations();
        }
        closeInventoryIfOpen();
        removePauseOverlay();
        hideGameOver();
        closeHelp();
        closeCredits();
        menuScreen.setVisibility(View.VISIBLE);
        storyScreen.setVisibility(View.GONE);
        gameContainer.setVisibility(View.GONE);
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        refreshLoadButtons();
    }

    private void showStory() {
        screen = Screen.STORY;
        menuScreen.setVisibility(View.GONE);
        storyScreen.setVisibility(View.VISIBLE);
        gameContainer.setVisibility(View.GONE);
    }

    private void startGame() {
        if (gameView != null) {
            gameView.clearAnimations();
        }
        if (!hasStartedGame) {
            hasStartedGame = true;
            controller.resumeGame();
        } else {
            controller.restartGame();
        }
        showGame();
    }

    private void showGame() {
        screen = Screen.GAME;
        if (gameView != null) {
            gameView.clearArrow();
            gameView.clearAnimations();
        }
        closeInventoryIfOpen();
        menuScreen.setVisibility(View.GONE);
        storyScreen.setVisibility(View.GONE);
        gameContainer.setVisibility(View.VISIBLE);
        applyLightingPreference();
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        gameView.requestFocus();
    }

    private String lightingLabel() {
        return lightingEnabled ? "Licht: An" : "Licht: Aus";
    }

    private void applyLightingPreference() {
        if (gameView != null) {
            gameView.setLightingEnabled(lightingEnabled);
        }
        if (pauseLightButton != null) {
            pauseLightButton.setText(lightingLabel());
        }
    }

    private void toggleLighting() {
        lightingEnabled = !lightingEnabled;
        getSharedPreferences(PREFS_NAME, MODE_PRIVATE).edit()
                .putBoolean(PREF_LIGHTING, lightingEnabled).apply();
        applyLightingPreference();
    }

    private void showPause() {
        if (pauseOpen || inventoryOpen || screen != Screen.GAME || gameOverVisible) {
            return;
        }
        pauseOpen = true;
        controller.pauseGame();
        gameView.cancelTouches();
        gameView.clearArrow();
        clearKeyboardDirection();
        if (pauseOverlay == null) {
            pauseOverlay = buildPauseOverlay();
        }
        refreshLoadButtons();
        root.addView(pauseOverlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private void removePauseOverlay() {
        if (pauseOverlay != null && pauseOverlay.getParent() != null) {
            root.removeView(pauseOverlay);
        }
        pauseOpen = false;
    }

    private void hidePauseAndResume() {
        removePauseOverlay();
        controller.resumeGame();
        gameView.requestFocus();
    }

    private void goToMainMenuFromPause() {
        removePauseOverlay();
        controller.pauseGame();
        clearKeyboardDirection();
        showMenu();
    }

    private void showGameOver(int lvl, int coins) {
        controller.pauseGame();
        gameView.cancelTouches();
        gameView.clearArrow();
        gameView.clearAnimations();
        clearKeyboardDirection();
        closeInventoryIfOpen();
        removePauseOverlay();
        if (gameOverOverlay == null) {
            gameOverOverlay = buildGameOverOverlay();
        }
        gameOverScore.setText("Du hast es bis in das " + lvl
                + ". Dungeonlevel geschafft und dabei " + coins + " Münzen gesammelt!");
        gameOverVisible = true;
        root.addView(gameOverOverlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private void hideGameOver() {
        if (gameOverOverlay != null && gameOverOverlay.getParent() != null) {
            root.removeView(gameOverOverlay);
        }
        gameOverVisible = false;
    }

    private void refreshLoadButtons() {
        boolean has = controller != null && controller.hasSave();
        if (menuLoadButton != null) {
            menuLoadButton.setEnabled(has);
        }
        if (pauseLoadButton != null) {
            pauseLoadButton.setEnabled(has);
        }
    }

    // ----------------------------------------------------------- save / load

    private void saveFromPause() {
        controller.saveAsync(new GameController.IoCallback() {
            @Override
            public void onSuccess() {
                Toast.makeText(MainActivity.this, "Spiel gespeichert", Toast.LENGTH_SHORT).show();
                refreshLoadButtons();
            }

            @Override
            public void onError(String message) {
                Toast.makeText(MainActivity.this, "Speichern fehlgeschlagen: " + message,
                        Toast.LENGTH_LONG).show();
            }
        });
    }

    private void loadFromPause() {
        controller.loadAsync(new GameController.IoCallback() {
            @Override
            public void onSuccess() {
                closeInventoryIfOpen();
                removePauseOverlay();
                gameView.clearArrow();
                gameView.clearAnimations();
                applyLightingPreference();
                controller.resumeGame();
                gameView.requestFocus();
            }

            @Override
            public void onError(String message) {
                Toast.makeText(MainActivity.this, "Laden fehlgeschlagen: " + message,
                        Toast.LENGTH_LONG).show();
            }
        });
    }

    private void loadFromMenu() {
        controller.loadAsync(new GameController.IoCallback() {
            @Override
            public void onSuccess() {
                hasStartedGame = true;
                closeInventoryIfOpen();
                gameView.clearArrow();
                showGame();
                controller.resumeGame();
            }

            @Override
            public void onError(String message) {
                Toast.makeText(MainActivity.this, "Laden fehlgeschlagen: " + message,
                        Toast.LENGTH_LONG).show();
                refreshLoadButtons();
            }
        });
    }

    private void quickSave() {
        controller.saveAsync(new GameController.IoCallback() {
            @Override
            public void onSuccess() {
                Toast.makeText(MainActivity.this, "Spiel gespeichert", Toast.LENGTH_SHORT).show();
                refreshLoadButtons();
            }

            @Override
            public void onError(String message) {
                Toast.makeText(MainActivity.this, "Speichern fehlgeschlagen: " + message,
                        Toast.LENGTH_LONG).show();
            }
        });
    }

    private void quickLoad() {
        controller.loadAsync(new GameController.IoCallback() {
            @Override
            public void onSuccess() {
                closeInventoryIfOpen();
                gameView.clearArrow();
                gameView.clearAnimations();
                applyLightingPreference();
                controller.resumeGame();
                Toast.makeText(MainActivity.this, "Spielstand geladen", Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onError(String message) {
                Toast.makeText(MainActivity.this, "Laden fehlgeschlagen: " + message,
                        Toast.LENGTH_LONG).show();
            }
        });
    }

    // ------------------------------------------------------------- listener

    @Override
    public void onGameOver(int lvl, int coins) {
        if (screen == Screen.GAME && !gameOverVisible) {
            showGameOver(lvl, coins);
        }
    }

    @Override
    public void onMenuRequested() {
        if (screen == Screen.GAME && !pauseOpen && !inventoryOpen && !gameOverVisible) {
            showPause();
        }
    }

    @Override
    public void onInventoryRequested() {
        if (screen != Screen.GAME || gameOverVisible) {
            return;
        }
        if (inventoryOpen) {
            closeInventoryAndResume();
        } else if (!pauseOpen) {
            showInventory();
        }
    }

    @Override
    public void onLightingToggleRequested() {
        toggleLighting();
    }

    // ---------------------------------------------------------------- input

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (screen == Screen.GAME && !gameOverVisible) {
            int keyCode = event.getKeyCode();
            int action = event.getAction();
            if (keyCode == KeyEvent.KEYCODE_L) {
                if (action == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
                    toggleLighting();
                }
                return true;
            }
            if (inventoryOpen) {
                if (action == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0
                        && (keyCode == KeyEvent.KEYCODE_I || keyCode == KeyEvent.KEYCODE_ESCAPE
                        || keyCode == KeyEvent.KEYCODE_BACK)) {
                    closeInventoryAndResume();
                }
                return true;
            }
            if (keyCode == KeyEvent.KEYCODE_I) {
                if (action == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0 && !pauseOpen) {
                    showInventory();
                }
                return true;
            }
            if (keyCode == KeyEvent.KEYCODE_ESCAPE) {
                if (action == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
                    if (helpOverlay != null) {
                        closeHelp();
                    } else if (creditsOverlay != null) {
                        closeCredits();
                    } else if (pauseOpen) {
                        hidePauseAndResume();
                    } else {
                        showPause();
                    }
                }
                return true;
            }
            if (pauseOpen) {
                return super.dispatchKeyEvent(event);
            }
            int dir = directionForKey(keyCode);
            if (dir != TouchControlsState.DIR_NONE) {
                if (action == KeyEvent.ACTION_DOWN) {
                    setKeyDirection(dir, true);
                } else if (action == KeyEvent.ACTION_UP) {
                    setKeyDirection(dir, false);
                }
                return true;
            }
            if (action == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
                switch (keyCode) {
                    case KeyEvent.KEYCODE_SPACE:
                        controller.attack();
                        return true;
                    case KeyEvent.KEYCODE_B:
                        controller.shootBow();
                        return true;
                    case KeyEvent.KEYCODE_E:
                        controller.action();
                        return true;
                    case KeyEvent.KEYCODE_R:
                        controller.usePotion();
                        return true;
                    case KeyEvent.KEYCODE_F5:
                        quickSave();
                        return true;
                    case KeyEvent.KEYCODE_F9:
                        quickLoad();
                        return true;
                    default:
                        break;
                }
            }
        }
        return super.dispatchKeyEvent(event);
    }

    private static int directionForKey(int keyCode) {
        switch (keyCode) {
            case KeyEvent.KEYCODE_DPAD_UP:
            case KeyEvent.KEYCODE_W:
                return TouchControlsState.DIR_UP;
            case KeyEvent.KEYCODE_DPAD_DOWN:
            case KeyEvent.KEYCODE_S:
                return TouchControlsState.DIR_DOWN;
            case KeyEvent.KEYCODE_DPAD_LEFT:
            case KeyEvent.KEYCODE_A:
                return TouchControlsState.DIR_LEFT;
            case KeyEvent.KEYCODE_DPAD_RIGHT:
            case KeyEvent.KEYCODE_D:
                return TouchControlsState.DIR_RIGHT;
            default:
                return TouchControlsState.DIR_NONE;
        }
    }

    private void setKeyDirection(int dir, boolean pressed) {
        switch (dir) {
            case TouchControlsState.DIR_UP:
                keyUp = pressed;
                break;
            case TouchControlsState.DIR_DOWN:
                keyDown = pressed;
                break;
            case TouchControlsState.DIR_LEFT:
                keyLeft = pressed;
                break;
            case TouchControlsState.DIR_RIGHT:
                keyRight = pressed;
                break;
            default:
                break;
        }
        if (pressed) {
            lastKeyDir = dir;
        } else if (lastKeyDir == dir) {
            if (keyUp) {
                lastKeyDir = TouchControlsState.DIR_UP;
            } else if (keyDown) {
                lastKeyDir = TouchControlsState.DIR_DOWN;
            } else if (keyLeft) {
                lastKeyDir = TouchControlsState.DIR_LEFT;
            } else if (keyRight) {
                lastKeyDir = TouchControlsState.DIR_RIGHT;
            } else {
                lastKeyDir = TouchControlsState.DIR_NONE;
            }
        }
        applyKeyDirection();
    }

    private void applyKeyDirection() {
        boolean up = lastKeyDir == TouchControlsState.DIR_UP && keyUp;
        boolean down = lastKeyDir == TouchControlsState.DIR_DOWN && keyDown;
        boolean left = lastKeyDir == TouchControlsState.DIR_LEFT && keyLeft;
        boolean right = lastKeyDir == TouchControlsState.DIR_RIGHT && keyRight;
        controller.setPlayerDirection(up, down, left, right);
    }

    private void clearKeyboardDirection() {
        keyUp = false;
        keyDown = false;
        keyLeft = false;
        keyRight = false;
        lastKeyDir = TouchControlsState.DIR_NONE;
        if (controller != null) {
            controller.setPlayerDirection(false, false, false, false);
        }
    }

    // ------------------------------------------------------------ lifecycle

    @Override
    protected void onPause() {
        super.onPause();
        if (soundPlayer != null) {
            soundPlayer.autoPause();
        }
        if (screen == Screen.GAME && !pauseOpen && !inventoryOpen && !gameOverVisible) {
            controller.pauseGame();
            pausedByLifecycle = true;
            gameView.cancelTouches();
            gameView.clearArrow();
            gameView.clearAnimations();
            clearKeyboardDirection();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (soundPlayer != null) {
            soundPlayer.autoResume();
        }
        applyLightingPreference();
        hideSystemUi();
        if (pausedByLifecycle && screen == Screen.GAME && !pauseOpen && !inventoryOpen
                && !gameOverVisible) {
            controller.resumeGame();
            pausedByLifecycle = false;
        }
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) {
            hideSystemUi();
        }
    }

    @Override
    protected void onDestroy() {
        if (soundPlayer != null) {
            soundPlayer.release();
        }
        if (controller != null) {
            controller.shutdown();
        }
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        if (inventoryOpen) {
            closeInventoryAndResume();
            return;
        }
        if (helpOverlay != null) {
            closeHelp();
            return;
        }
        if (creditsOverlay != null) {
            closeCredits();
            return;
        }
        if (pauseOpen) {
            hidePauseAndResume();
            return;
        }
        if (gameOverVisible) {
            hideGameOver();
            controller.pauseGame();
            showMenu();
            return;
        }
        if (screen == Screen.STORY) {
            showMenu();
            return;
        }
        if (screen == Screen.GAME) {
            showPause();
            return;
        }
        finish();
    }

    private void hideSystemUi() {
        View decor = getWindow().getDecorView();
        decor.setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                        | View.SYSTEM_UI_FLAG_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);
    }
}
