package com.lpfann.forsakenprison;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.AlertDialog;
import android.app.GameManager;
import android.app.GameState;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.ConfigurationInfo;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Insets;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.hardware.display.DisplayManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Display;
import android.view.DisplayCutout;
import android.view.RoundedCorner;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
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
import java.util.TimeZone;

import Spiel.model.MainModel;
import Spiel.model.Skill;
import Spiel.model.Entities.Items.Armor.Armor;
import Spiel.model.Entities.Items.Armor.Armor.Armortype;
import Spiel.model.Entities.Items.Bogen;
import Spiel.model.Entities.Items.Item;
import Spiel.model.Entities.Items.Waffe;
import Spiel.model.Entities.Merchant;
import Spiel.model.Entities.Player;
import Spiel.model.Entities.Items.Trank;

/**
 * Einzige Activity: Menü, Story, Spiel, Inventar, Pause, Hilfe, Credits, Game Over.
 */
public class MainActivity extends Activity implements GameView.Listener {

    private enum Screen { MENU, STORY, GAME }

    private static final int COLOR_BG = UiStyle.SCREEN_BG;
    private static final int COLOR_ACCENT = UiStyle.ACCENT;
    private static final int COLOR_WHITE = UiStyle.TEXT;
    private static final int COLOR_PANEL = UiStyle.PANEL;
    private static final int COLOR_TEXT = UiStyle.TEXT;
    private static final int COLOR_DIVIDER = 0x33FFFFFF;
    private static final int COLOR_DIVIDER_SOFT = 0x1FFFFFFF;

    private static final int COLOR_INV_GOLD = UiStyle.BORDER;
    private static final int COLOR_INV_GOLD_BRIGHT = UiStyle.GOLD;
    private static final int COLOR_INV_GOLD_DIM = UiStyle.BORDER_DIM;
    private static final int COLOR_INV_CREAM = UiStyle.TEXT;
    private static final int COLOR_INV_MUTED = UiStyle.TEXT_MUTED;
    private static final int COLOR_INV_PANEL_TOP = UiStyle.SURFACE;
    private static final int COLOR_INV_PANEL_BOTTOM = UiStyle.SCREEN_BG;
    private static final int COLOR_INV_CARD = UiStyle.SURFACE;
    private static final int COLOR_INV_CARD_ALT = 0xFF342C3A;
    private static final int COLOR_INV_CARD_EMPTY = UiStyle.SURFACE_DISABLED;
    private static final int COLOR_INV_STATS = UiStyle.SURFACE_DISABLED;
    private static final int COLOR_BETTER = 0xFF76D66F;
    private static final int COLOR_WORSE = 0xFFFF6B62;
    /** Gewöhnlich, ungewöhnlich, selten, episch. */
    private static final int[] RARITY_COLORS = {0xFFE8DFD0, 0xFF7FD67F, 0xFF6FB4FF, 0xFFD79BFF};

    private static final String PREFS_NAME = "forsaken_prefs";
    private static final String PREF_LIGHTING = "lighting_enabled";
    private static final String PREF_SHADER = "shader_enabled";
    private static final String PREF_PIXELGRID = "pixel_grid_enabled";
    private static final String PREF_RENDER_DEBUG = "render_debug_enabled";
    private static final String PREF_RESUME_ACTIVE = "resume_session_active";
    private static final String PREF_RESUME_STATE = "resume_session_state";
    private static final String STATE_RESUME_ACTIVE = "state_resume_session_active";
    private static final String STATE_RESUME_STATE = "state_resume_session_state";
    private static final String STATE_STORY_VISIBLE = "state_story_visible";
    private static final String STATE_HAS_STARTED_GAME = "state_has_started_game";

    private static final String HELP_TEXT =
            "Bedienung:\n"
                    + "Steuerkreuz unten links - Bewegung\n"
                    + "Angriff - Monster angreifen (gedrückt halten = automatisch weiter angreifen)\n"
                    + "Schuss - Pfeil mit dem ausgerüsteten Bogen schießen (Bogen im Inventar ausrüsten; gedrückt halten = automatisch nachladen/schießen)\n"
                    + "Aktion - Türen/Truhen/Gegenstände benutzen\n"
                    + "Trank - Heiltrank benutzen\n"
                    + "Ausweichrolle - schneller Sprung in Laufrichtung, kurz unverwundbar, danach Abklingzeit\n"
                    + "Fertigkeiten (Pausenmenü) - je Stufenaufstieg ein Punkt für die Zweige Kämpfer, Jäger und Überlebender; aktive Fertigkeiten kosten Mana und haben eine Abklingzeit\n"
                    + "Karte (M) - erkundete Gebiete und noch Unerkundetes\n"
                    + "Menü - Pausenmenü\n"
                    + "Inventar - Ausrüstung und Items verwalten\n"
                    + "Einstellungen (Haupt- und Pausenmenü) - Licht an/aus\n"
                    + "Einstellungen - Shader (GPU-Welt: HWUI RenderNode + GLES3 lighting/Post, API 29+) und Pixelgrid ein-/ausschalten\n"
                    + "Einstellungen - Render-Debug: Gerät, Display, Spielmodus, Renderpfad, Ziel-FPS, ADPF und Live-Timings (FPS/ms) als Overlay\n"
                    + "Spielmodus (Android 12+): Performance = Display-Maximum (bis 120 Hz), Akku = 60 Hz, Standard/Benutzerdefiniert = Display-Maximum; Game Mode, Game State und ADPF-Hinweise werden automatisch gesetzt\n"
                    + "Absturzberichte: Abstürze werden lokal gespeichert (max. 10, keine automatische Übertragung); im Hauptmenü unter „Absturzberichte“ ansehen, teilen oder kopieren. Ein neuer Bericht erscheint beim nächsten Start automatisch\n"
                    + "Feger - Fähigkeit: breiter Frontalschlag, trifft bis zu 3 Gegner vor dir\n"
                    + "Kompass: Nach kurzer Verzögerung weist ein Pfeil zur entdeckten Treppe (sobald der Schlüssel gefunden ist), nach 3 Minuten zum fehlenden Schlüssel; Schlüssel-/Treppen-Symbol oben im HUD\n"
                    + "Nebel des Krieges: Bereits gesehene Räume bleiben schwach sichtbar; aktive Objekte und Gegner bleiben verborgen, bis du sie wieder siehst\n"
                    + "Sitzung: Aktive Spiele werden nach Hintergrund oder Prozess-Ende automatisch fortgesetzt\n"
                    + "Tastatur: WASD/Pfeile - Bewegung, Leertaste - Angriff, B - Schuss, E - Aktion, R - Trank, I - Inventar, L - Licht, F - Feger, Umschalt - Ausweichrolle, K - Fertigkeiten, 1/2/3 - Wirbelschlag/Pfeilhagel/Barriere, M - Karte\n\n"
                    + "Bosse:\n"
                    + "-Auf jeder 5. Ebene wartet ein Boss (Kerkermeister, Knochenkönigin, Gefallener Wächter). Die Treppe bleibt zu, bis er besiegt ist.\n"
                    + "-Weiche seinen angekündigten Angriffen aus.\n"
                    + "-Zwischenbosse haben eine besondere Eigenschaft und lassen mehr Beute fallen.\n"
                    + "-Nach dem dritten Boss hast du gesiegt; im Endlosmodus kehren sie stärker zurück.\n\n"
                    + "Vermächtnis:\n"
                    + "-Am Ende eines Laufs (Tod oder Sieg) erhältst du einmal Seelensteine für Tiefe, Zwischenbosse, Bosse und übrige Münzen. Abgebrochene Läufe zählen nicht.\n"
                    + "-Im Hauptmenü unter „Vermächtnis“ kaufst du damit dauerhafte Verbesserungen für neue Läufe.\n\n"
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
    private ShaderRenderView shaderView;
    private HardwareWorldFrame hardwareWorldFrame;
    private View menuScreen;
    private View storyScreen;
    private View pauseOverlay;
    private View gameOverOverlay;
    private View helpOverlay;
    private View legacyOverlay;
    private View creditsOverlay;
    private View inventoryOverlay;
    private LinearLayout inventoryPanel;
    private FrameLayout inventoryEquipmentContent;
    private ScrollView inventoryEquipmentScroll;
    private LinearLayout inventoryItemsList;
    private TextView inventoryListTitle;
    private View inventoryEmptyLabel;
    private ScrollView inventoryItemsScroll;
    private InventoryLayout inventoryLayout;
    /** Im rechten Bereich gezeigter Gegenstand, sonst {@code null}. */
    private Item inventorySelected;
    private boolean inventoryStatsOpen;
    private Button inventoryStatsButton;
    private float inventoryContentWidthDp;
    private float inventoryContentHeightDp;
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
    private View settingsOverlay;
    private Button settingsLightButton;
    private Button settingsShaderButton;
    private Button settingsPixelGridButton;
    private Button settingsRenderDebugButton;
    private final Rect safeInsets = new Rect();
    private TextView gameOverScore;
    private boolean lightingEnabled = true;
    private boolean shaderEnabled = true;
    private boolean pixelGridEnabled = true;
    private boolean renderDebugEnabled = false;
    private boolean shaderSupported = false;
    private boolean shaderFailed = false;
    private String shaderFailureReason = "";

    private GameController controller;
    private int displayTargetFps = TargetFps.HZ_60;
    private int targetFps = TargetFps.HZ_60;
    private int gameMode = GameModePolicy.GAME_MODE_UNSUPPORTED;
    private Object gameManager;
    private boolean adpfEnabled;
    private SoundPlayer soundPlayer;

    private boolean resumed = false;
    private boolean gameStateLoading = false;
    private int lastReportedGameStateMode = -1;
    private boolean lastReportedGameStateLoading = false;
    private final Handler gameModeHandler = new Handler(Looper.getMainLooper());
    private final Runnable gameModePoll = new Runnable() {
        @Override
        public void run() {
            if (!resumed) {
                return;
            }
            refreshGameMode();
            gameModeHandler.postDelayed(this, 1000L);
        }
    };

    private Screen screen = Screen.MENU;
    private boolean hasStartedGame = false;
    private boolean pauseOpen = false;
    private static final String[] DEV_EXTRAS = {"dev_floor", "dev_tp", "dev_god", "dev_level",
            "dev_coins", "dev_key", "dev_fill", "dev_reveal", "dev_kill", "dev_stones"};
    /** Debug-Build; sonst ist der Entwickler-Modus unsichtbar und wirkungslos. */
    private boolean devEnabled;
    private boolean devMapTap;
    private int devFloor = 1;
    private View devOverlay;
    private boolean inventoryOpen = false;
    /** Nicht {@code null}, solange der Laden offen ist. */
    private View shopOverlay;
    /** Nicht {@code null}, solange die Karte offen ist. */
    private View mapOverlay;
    /** Der Fertigkeitsbaum belegt {@link #mapOverlay} und teilt dessen Ablauf. */
    private boolean skillTreeOpen;
    private boolean skillTreeFromPause;
    /** Im Fertigkeitsbaum ausgewählter Knoten. */
    private Skill selectedSkill;
    private boolean gameOverVisible = false;
    private AlertDialog victoryDialog;
    private boolean pausedByLifecycle = false;
    private boolean explicitExit = false;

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

        displayTargetFps = TargetFps.choose(detectMaxRefreshHz());
        gameMode = readGameMode();
        targetFps = GameModePolicy.targetFps(gameMode, displayTargetFps);
        controller = new GameController(new File(getFilesDir(), "save.ser"), targetFps, this);
        android.content.SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        lightingEnabled = prefs.getBoolean(PREF_LIGHTING, true);
        shaderEnabled = prefs.getBoolean(PREF_SHADER, true);
        pixelGridEnabled = prefs.getBoolean(PREF_PIXELGRID, true);
        renderDebugEnabled = prefs.getBoolean(PREF_RENDER_DEBUG, false);
        shaderSupported = ShaderRenderView.isSupported(this);
        if (shaderSupported) {
            hardwareWorldFrame = new HardwareWorldFrame();
        }
        gameView = new GameView(this, controller);
        gameView.setLightingEnabled(lightingEnabled);
        gameView.setPixelGridEnabled(pixelGridEnabled);
        gameView.setShaderFrameSource(hardwareWorldFrame);
        gameView.setListener(this);
        devEnabled = (getApplicationInfo().flags & ApplicationInfo.FLAG_DEBUGGABLE) != 0;
        gameView.setDevBuild(devEnabled);
        soundPlayer = new SoundPlayer(this, prefs);
        controller.setObserver(gameView);
        controller.addObserver(soundPlayer);

        gameContainer = new FrameLayout(this);
        if (shaderSupported) {
            shaderView = new ShaderRenderView(this, hardwareWorldFrame);
            shaderView.setRenderDebugStats(gameView.getRenderDebugStats());
            shaderView.setTargetFrameRate(targetFps);
            shaderView.setVisibility(View.GONE);
            final ShaderRenderView frameView = shaderView;
            hardwareWorldFrame.setRequestRenderCallback(new Runnable() {
                @Override
                public void run() {
                    frameView.requestRenderFromAnyThread();
                }
            });
            hardwareWorldFrame.setFailureListener(new HardwareWorldFrame.FailureListener() {
                @Override
                public void onFailure(String reason) {
                    handleShaderFailure(reason);
                }
            });
            shaderView.setStateListener(new ShaderRenderView.StateListener() {
                @Override
                public void onShaderFailed(String reason) {
                    handleShaderFailure(reason);
                }
            });
            gameContainer.addView(shaderView, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }
        gameView.setRenderDebugEnabled(renderDebugEnabled);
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
        applyShaderMode();
        applyFrameRateRequest(targetFps);
        hideSystemUi();
        restoreInitialScreen(savedInstanceState, prefs);
        if (savedInstanceState == null) {
            handleDevIntent(getIntent());
        }
        CrashReporter.Report unseen = CrashReporter.takeUnseenReport(this);
        if (unseen != null && !isFinishing()) {
            showCrashReportDialog(unseen);
        }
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
                // Kein Root-Padding: die Welt liegt randlos unter Cutout und Leisten.
                // Nur HUD/Steuerung und die Menue-Ebenen ruecken ein.
                safeInsets.set(l, t, r, b);
                if (gameView != null) {
                    gameView.setSafeInsets(l, t, r, b);
                    applyScreenShape(insets);
                }
                for (int i = 0; i < root.getChildCount(); i++) {
                    applySafePadding(root.getChildAt(i));
                }
                DisplayMetrics dm = getResources().getDisplayMetrics();
                int cw = v.getWidth() > 0 ? v.getWidth() - l - r : dm.widthPixels - l - r;
                int ch = v.getHeight() > 0 ? v.getHeight() - t - b : dm.heightPixels - t - b;
                updateStoryScreenForContent(cw, ch);
                return insets;
            }
        });
        root.setOnHierarchyChangeListener(new ViewGroup.OnHierarchyChangeListener() {
            @Override
            public void onChildViewAdded(View parent, View child) {
                applySafePadding(child);
            }

            @Override
            public void onChildViewRemoved(View parent, View child) {
            }
        });
    }

    /** Das HUD richtet sich nach den echten Ausschnitten statt nach den Insets. */
    private void applyScreenShape(WindowInsets insets) {
        float[][] rects = new float[0][];
        if (Build.VERSION.SDK_INT >= 28 && insets.getDisplayCutout() != null) {
            List<Rect> bounds = insets.getDisplayCutout().getBoundingRects();
            rects = new float[bounds.size()][];
            for (int i = 0; i < rects.length; i++) {
                Rect c = bounds.get(i);
                rects[i] = new float[]{c.left, c.top, c.right, c.bottom};
            }
        }
        float[] corners = new float[4];
        if (Build.VERSION.SDK_INT >= 31) {
            // Reihenfolge der Positionen: oben links, oben rechts, unten rechts, unten links.
            for (int i = 0; i < 4; i++) {
                RoundedCorner corner = insets.getRoundedCorner(i);
                corners[i] = corner != null ? corner.getRadius() : 0f;
            }
        }
        gameView.setScreenShape(rects, corners);
    }

    private void applySafePadding(View child) {
        if (child != gameContainer) {
            child.setPadding(safeInsets.left, safeInsets.top, safeInsets.right,
                    safeInsets.bottom);
        }
    }

    // ------------------------------------------------------------- UI helpers

    private int dp(float value) {
        return Math.round(value * density);
    }

    private StateListDrawable makeButtonBackground() {
        GradientDrawable disabled = new GradientDrawable();
        disabled.setColor(UiStyle.SURFACE_DISABLED);
        disabled.setStroke(dp(1), UiStyle.BORDER_DIM);
        disabled.setCornerRadius(dp(UiStyle.RADIUS_DP));

        GradientDrawable pressed = new GradientDrawable();
        pressed.setColor(UiStyle.ACCENT);
        pressed.setStroke(dp(2), UiStyle.TEXT);
        pressed.setCornerRadius(dp(UiStyle.RADIUS_DP));

        GradientDrawable normal = new GradientDrawable();
        normal.setColor(UiStyle.SURFACE);
        normal.setStroke(dp(UiStyle.STROKE_DP), UiStyle.BORDER);
        normal.setCornerRadius(dp(UiStyle.RADIUS_DP));

        StateListDrawable states = new StateListDrawable();
        states.addState(new int[]{-android.R.attr.state_enabled}, disabled);
        states.addState(new int[]{android.R.attr.state_pressed}, pressed);
        states.addState(new int[]{}, normal);
        return states;
    }

    private Button createButton(String text) {
        Button b = new Button(this) {
            @Override
            public boolean performClick() {
                if (soundPlayer != null) {
                    soundPlayer.play(Sfx.TAP);
                }
                return super.performClick();
            }
        };
        b.setText(text);
        b.setAllCaps(false);
        b.setTextColor(new ColorStateList(
                new int[][]{
                        new int[]{-android.R.attr.state_enabled},
                        new int[]{}
                },
                new int[]{UiStyle.TEXT_DISABLED, UiStyle.TEXT}));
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
        String versionName = appVersionNameRaw();
        return "?".equals(versionName) ? "Version ?" : "Version " + versionName;
    }

    private String appVersionNameRaw() {
        try {
            String versionName = getPackageManager()
                    .getPackageInfo(getPackageName(), 0).versionName;
            if (versionName != null && !versionName.isEmpty()) {
                return versionName;
            }
        } catch (Exception ignored) {
            // Fall through to safe fallback.
        }
        return "?";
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

        Button newGame = addButton(col, "Neues Spiel", 280, 44, 1);
        newGame.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showStory();
            }
        });

        menuLoadButton = addButton(col, "Laden", 280, 44, 1);
        menuLoadButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                loadFromMenu();
            }
        });

        Button legacy = addButton(col, "Vermächtnis", 280, 44, 1);
        legacy.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showLegacy();
            }
        });

        Button settings = addButton(col, "Einstellungen", 280, 44, 1);
        settings.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showSettings();
            }
        });

        Button help = addButton(col, "Hilfe", 280, 44, 1);
        help.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showHelp();
            }
        });

        Button credits = addButton(col, "Credits", 280, 44, 1);
        credits.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showCredits();
            }
        });

        Button crashReports = addButton(col, "Absturzberichte", 280, 44, 1);
        crashReports.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showCrashReportsDialog();
            }
        });

        Button exit = addButton(col, "Beenden", 280, 44, 1);
        exit.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                exitApp();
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

        TextView title = createText(StoryContent.TITLE, m.titleTextSp, COLOR_ACCENT, true, true);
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

        if (m.twoColumn) {
            LinearLayout columns = new LinearLayout(this);
            columns.setOrientation(LinearLayout.HORIZONTAL);
            columns.setBaselineAligned(false);
            String[] leftParagraphs = {StoryContent.PARAGRAPHS[0]};
            String[] rightParagraphs = new String[StoryContent.PARAGRAPHS.length - 1];
            System.arraycopy(StoryContent.PARAGRAPHS, 1, rightParagraphs, 0, rightParagraphs.length);
            addStoryColumn(columns, m, leftParagraphs, 0, dp(m.columnGap));
            addStoryColumn(columns, m, rightParagraphs, dp(m.columnGap), 0);
            content.addView(columns, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        } else {
            for (int i = 0; i < StoryContent.PARAGRAPHS.length; i++) {
                TextView tv = createText(StoryContent.PARAGRAPHS[i], m.bodyTextSp, COLOR_TEXT, true, false);
                tv.setLineSpacing(0f, m.lineSpacingMultiplier);
                tv.setGravity(Gravity.START);
                LinearLayout.LayoutParams pLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                pLp.setMargins(0, 0, 0, dp(m.paragraphGap));
                content.addView(tv, pLp);
            }
        }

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
        Button settings = addGridButton(row2, "Einstellungen");
        settings.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showSettings();
            }
        });

        LinearLayout row3 = addGridRow(col);
        Button help = addGridButton(row3, "Hilfe");
        help.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showHelp();
            }
        });
        Button credits = addGridButton(row3, "Credits");
        credits.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showCredits();
            }
        });

        LinearLayout skillRow = addGridRow(col);
        Button skills = addGridButton(skillRow, "Fertigkeiten");
        skills.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                hidePauseAndResume();
                skillTreeFromPause = true;
                showSkillTree();
            }
        });

        LinearLayout row4 = addGridRow(col);
        Button mainMenu = addGridButton(row4, "Zum Hauptmenü");
        mainMenu.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                goToMainMenuFromPause();
            }
        });
        Button exit = addGridButton(row4, "Beenden");
        exit.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                exitApp();
            }
        });

        scroll.addView(col, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        overlay.addView(scroll, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        return overlay;
    }

    /** Alle UI-Einstellungen; erreichbar aus Haupt- und Pausenmenue. */
    private View buildSettingsOverlay() {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(COLOR_BG);
        scroll.setFillViewport(true);
        scroll.setClickable(true);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER);
        col.setPadding(dp(12), dp(8), dp(12), dp(8));

        TextView title = createText("Einstellungen", 24f, UiStyle.GOLD, true, true);
        title.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        titleLp.setMargins(0, 0, 0, dp(8));
        col.addView(title, titleLp);

        settingsLightButton = addButton(col, lightingLabel(), 320, 46, 3);
        settingsLightButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                toggleLighting();
            }
        });
        settingsShaderButton = addButton(col, shaderLabel(), 320, 46, 3);
        settingsShaderButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                toggleShader();
                updateSettingsLabels();
            }
        });
        settingsPixelGridButton = addButton(col, pixelGridLabel(), 320, 46, 3);
        settingsPixelGridButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                togglePixelGrid();
                updateSettingsLabels();
            }
        });
        settingsRenderDebugButton = addButton(col, renderDebugLabel(), 320, 46, 3);
        settingsRenderDebugButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                toggleRenderDebug();
            }
        });
        if (devEnabled) {
            Button dev = addButton(col, "Entwickler", 320, 46, 3);
            dev.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    showDev();
                }
            });
        }
        addSoundSettings(col);
        Button back = addButton(col, "Zurück", 320, 46, 10);
        back.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                closeSettings();
            }
        });

        scroll.addView(col, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return scroll;
    }

    private void addSoundSettings(LinearLayout col) {
        final Button mute = addButton(col, muteLabel(), 320, 46, 3);
        final TextView label = createText(volumeLabel(), 14f, UiStyle.GOLD, false, false);
        label.setGravity(Gravity.CENTER);
        col.addView(label);
        SeekBar slider = new SeekBar(this);
        slider.setMax(100);
        slider.setProgress(soundPlayer.getVolume());
        slider.setContentDescription("Effektlautstärke");
        col.addView(slider, new LinearLayout.LayoutParams(dp(320), dp(40)));
        mute.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                soundPlayer.setMuted(!soundPlayer.isMuted());
                mute.setText(muteLabel());
            }
        });
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                if (fromUser) {
                    soundPlayer.setVolume(progress);
                    label.setText(volumeLabel());
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar bar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar bar) {
                // Hörprobe in der neuen Lautstärke.
                soundPlayer.play(Sfx.COIN);
            }
        });
    }

    private String muteLabel() {
        return soundPlayer.isMuted() ? "Effekte: Aus" : "Effekte: An";
    }

    private String volumeLabel() {
        return "Effektlautstärke: " + soundPlayer.getVolume() + " %";
    }

    private void showSettings() {
        if (settingsOverlay != null) {
            return;
        }
        settingsOverlay = buildSettingsOverlay();
        updateSettingsLabels();
        root.addView(settingsOverlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private void closeSettings() {
        closeDev();
        if (settingsOverlay != null) {
            root.removeView(settingsOverlay);
            settingsOverlay = null;
            settingsLightButton = null;
            settingsShaderButton = null;
            settingsPixelGridButton = null;
            settingsRenderDebugButton = null;
        }
    }

    // ------------------------------------------------------------ developer

    /** Ein Lauf, auf den Cheats wirken können. */
    private boolean devRunLive() {
        return hasStartedGame && !controller.isGameOver();
    }

    private void showDev() {
        if (!devEnabled || devOverlay != null) {
            return;
        }
        devOverlay = buildDevOverlay();
        root.addView(devOverlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private void closeDev() {
        if (devOverlay != null) {
            root.removeView(devOverlay);
            devOverlay = null;
        }
    }

    private void refreshDev() {
        closeDev();
        showDev();
    }

    private void devButton(LinearLayout row, String text, boolean enabled,
            final Runnable action) {
        Button b = addGridButton(row, text);
        b.setEnabled(enabled);
        b.setAlpha(enabled ? 1f : 0.5f);
        b.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                action.run();
            }
        });
    }

    /** Cheat mit anschließend aktualisiertem Entwickler-Bildschirm. */
    private Runnable devStat(final GameController.ModelAction action) {
        return new Runnable() {
            @Override
            public void run() {
                controller.withModel(action);
                refreshDev();
            }
        };
    }

    private Runnable devFloorStep(final int step) {
        return new Runnable() {
            @Override
            public void run() {
                devFloor = Math.max(1, Math.min(DevTools.MAX_FLOOR, devFloor + step));
                refreshDev();
            }
        };
    }

    private View buildDevOverlay() {
        final boolean live = devRunLive();
        final boolean[] god = new boolean[1];
        final boolean[] present = new boolean[DevTools.Target.values().length];
        controller.withModel(new GameController.ModelAction() {
            @Override
            public void run(MainModel m) {
                god[0] = live && m.isGodMode();
                for (DevTools.Target t : DevTools.Target.values()) {
                    present[t.ordinal()] = live && DevTools.has(m, t);
                }
            }
        });

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(COLOR_BG);
        scroll.setFillViewport(true);
        scroll.setClickable(true);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER);
        col.setPadding(dp(12), dp(8), dp(12), dp(8));

        TextView title = createText("Entwickler", 24f, UiStyle.GOLD, true, true);
        title.setGravity(Gravity.CENTER);
        col.addView(title);
        TextView hint = createText(live ? "Cheats: Der Lauf zählt nicht für Steine und Rekorde."
                : "Kein laufendes Spiel: Ein Ebenensprung startet einen neuen Lauf.",
                12f, UiStyle.TEXT_MUTED, true, false);
        hint.setGravity(Gravity.CENTER);
        col.addView(hint);

        LinearLayout row = addGridRow(col);
        devButton(row, "-10 Ebenen", true, devFloorStep(-10));
        devButton(row, "-1 Ebene", true, devFloorStep(-1));
        devButton(row, "+1 Ebene", true, devFloorStep(1));
        devButton(row, "+10 Ebenen", true, devFloorStep(10));
        row = addGridRow(col);
        devButton(row, "Zu Ebene " + devFloor + " · "
                + Spiel.model.Biome.forFloor(devFloor).getTitle(), true, new Runnable() {
            @Override
            public void run() {
                final int floor = devFloor;
                devPlay(new GameController.ModelAction() {
                    @Override
                    public void run(MainModel m) {
                        DevTools.jumpToFloor(m, floor);
                    }
                });
            }
        });

        DevTools.Target[] targets = DevTools.Target.values();
        for (int i = 0; i < targets.length; i++) {
            if (i % 3 == 0) {
                row = addGridRow(col);
            }
            final DevTools.Target target = targets[i];
            devButton(row, "Zu: " + target.label, present[i], new Runnable() {
                @Override
                public void run() {
                    devPlay(new GameController.ModelAction() {
                        @Override
                        public void run(MainModel m) {
                            DevTools.teleportNear(m, target);
                        }
                    });
                }
            });
        }

        row = addGridRow(col);
        devButton(row, "Gottmodus: " + (god[0] ? "An" : "Aus"), live,
                devStat(new GameController.ModelAction() {
                    @Override
                    public void run(MainModel m) {
                        DevTools.setGod(m, !god[0]);
                    }
                }));
        devButton(row, "Karten-Teleport: " + (devMapTap ? "An" : "Aus"), true, new Runnable() {
            @Override
            public void run() {
                devMapTap = !devMapTap;
                refreshDev();
            }
        });
        devButton(row, "+1 Stufe", live, devStat(new GameController.ModelAction() {
            @Override
            public void run(MainModel m) {
                DevTools.levelUp(m);
            }
        }));
        row = addGridRow(col);
        devButton(row, "+100 Münzen", live, devStat(new GameController.ModelAction() {
            @Override
            public void run(MainModel m) {
                DevTools.addCoins(m, 100);
            }
        }));
        devButton(row, "+50 Seelensteine", controller.legacy() != null, new Runnable() {
            @Override
            public void run() {
                controller.legacy().addStones(50);
                Toast.makeText(MainActivity.this, "Seelensteine: "
                        + controller.legacy().profile().stones, Toast.LENGTH_SHORT).show();
            }
        });
        devButton(row, "Schlüssel geben", live, devStat(new GameController.ModelAction() {
            @Override
            public void run(MainModel m) {
                DevTools.giveKey(m);
            }
        }));
        row = addGridRow(col);
        devButton(row, "Mana/HP füllen", live, devStat(new GameController.ModelAction() {
            @Override
            public void run(MainModel m) {
                DevTools.fill(m);
            }
        }));
        devButton(row, "Karte aufdecken", live, devStat(new GameController.ModelAction() {
            @Override
            public void run(MainModel m) {
                DevTools.revealMap(m);
            }
        }));
        devButton(row, "Monster nah töten", live, devStat(new GameController.ModelAction() {
            @Override
            public void run(MainModel m) {
                DevTools.killNearby(m);
            }
        }));
        row = addGridRow(col);
        devButton(row, "Zurück", true, new Runnable() {
            @Override
            public void run() {
                closeDev();
            }
        });

        scroll.addView(col, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return scroll;
    }

    /**
     * Schließt alle Menüs, führt die Änderung im laufenden Spiel aus (sonst in
     * einem neuen) und spielt weiter.
     */
    private void devPlay(GameController.ModelAction action) {
        closeSettings();
        closeHelp();
        closeCredits();
        closeLegacy();
        removeShopOverlay();
        removeMapOverlay();
        closeInventoryIfOpen();
        removePauseOverlay();
        if (!devRunLive()) {
            hideGameOver();
            startGame();
        } else if (screen != Screen.GAME) {
            showGame();
        }
        controller.withModel(action);
        gameView.cancelTouches();
        gameView.clearAnimations();
        clearKeyboardDirection();
        gameView.setWaypointGuideVisible(true);
        pausedByLifecycle = false;
        controller.resumeGame();
        gameView.requestFocus();
        applyGameState();
        updateCrashState();
    }

    private void devTapTile(final int x, final int y) {
        final boolean[] moved = new boolean[1];
        controller.withModel(new GameController.ModelAction() {
            @Override
            public void run(MainModel m) {
                moved[0] = DevTools.teleport(m, x, y);
            }
        });
        if (moved[0]) {
            gameView.clearAnimations();
            closeMapAndResume();
        } else {
            Toast.makeText(this, "Kein freier Boden", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        handleDevIntent(intent);
    }

    /** adb-Steuerung im Debug-Build, siehe README „Entwickler-Modus“. */
    private void handleDevIntent(Intent intent) {
        if (!devEnabled || intent == null || victoryDialog != null) {
            return;
        }
        final Bundle extras = intent.getExtras();
        if (extras == null) {
            return;
        }
        int found = 0;
        for (String key : DEV_EXTRAS) {
            if (extras.containsKey(key)) {
                found++;
                // Nur einmal ausführen, auch wenn die Activity neu entsteht.
                intent.removeExtra(key);
            }
        }
        if (extras.containsKey("dev_stones") && controller.legacy() != null) {
            controller.legacy().addStones(extras.getInt("dev_stones"));
            found--;
        }
        if (found <= 0) {
            return;
        }
        devPlay(new GameController.ModelAction() {
            @Override
            public void run(MainModel m) {
                if (extras.containsKey("dev_floor")) {
                    DevTools.jumpToFloor(m, extras.getInt("dev_floor"));
                }
                if (extras.containsKey("dev_god")) {
                    DevTools.setGod(m, extras.getBoolean("dev_god"));
                }
                for (int i = 0; i < Math.min(50, extras.getInt("dev_level")); i++) {
                    DevTools.levelUp(m);
                }
                if (extras.containsKey("dev_coins")) {
                    DevTools.addCoins(m, extras.getInt("dev_coins"));
                }
                if (extras.getBoolean("dev_key")) {
                    DevTools.giveKey(m);
                }
                if (extras.getBoolean("dev_fill")) {
                    DevTools.fill(m);
                }
                if (extras.getBoolean("dev_reveal")) {
                    DevTools.revealMap(m);
                }
                DevTools.Target target = DevTools.Target.parse(extras.getString("dev_tp"));
                if (target != null) {
                    DevTools.teleportNear(m, target);
                }
                if (extras.getBoolean("dev_kill")) {
                    DevTools.killNearby(m);
                }
            }
        });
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
                clearResumableSession();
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
                exitApp();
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

    private void showLegacy() {
        if (legacyOverlay != null || controller.legacy() == null) {
            return;
        }
        View v = buildTextOverlay("", COLOR_BG, 15);
        findCloseButton(v).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                closeLegacy();
            }
        });
        ScrollView scroll = (ScrollView) ((ViewGroup) v).getChildAt(0);
        scroll.removeAllViews();
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(list, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        fillLegacy(list);
        legacyOverlay = v;
        root.addView(legacyOverlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        applyGameState();
        updateCrashState();
    }

    private void fillLegacy(final LinearLayout list) {
        list.removeAllViews();
        final LegacyBank bank = controller.legacy();
        LegacyBank.Profile profile = bank.profile();
        list.addView(createText("Vermächtnis  ·  Seelensteine: " + profile.stones,
                22f, COLOR_WHITE, true, true));
        list.addView(createText(recordText(profile)
                + "\nVerbesserungen gelten ab dem nächsten neuen Lauf.",
                14f, COLOR_WHITE, true, false));
        for (final LegacyBank.Upgrade u : LegacyBank.Upgrade.values()) {
            int owned = profile.level(u);
            boolean full = owned >= u.maxLevel();
            Button buy = createButton(u.title + " " + owned + "/" + u.maxLevel()
                    + "  ·  " + u.description + "  ·  "
                    + (full ? "Voll ausgebaut" : u.price(owned) + " Steine"));
            buy.setEnabled(!full && profile.stones >= u.price(owned));
            buy.setAlpha(buy.isEnabled() ? 1f : 0.5f);
            buy.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (bank.buy(u)) {
                        fillLegacy(list);
                    }
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(48));
            lp.setMargins(0, dp(6), 0, 0);
            list.addView(buy, lp);
        }
    }

    private static String recordText(LegacyBank.Profile p) {
        return "Rekorde: tiefste Ebene " + p.bestDepth + "  ·  Bosse besiegt " + p.bestBosses
                + "  ·  Stufe " + p.bestLevel;
    }

    /** Gutschrift und Rekorde des beendeten Laufs, sonst leer. */
    private String legacySummary() {
        LegacyBank.Award award = controller.settleRun();
        if (award == null) {
            return "";
        }
        LegacyBank.Profile p = controller.legacy().profile();
        if (award.cheated) {
            return "\n\nEntwickler-Lauf: keine Seelensteine und Rekorde.";
        }
        return "\n\nSeelensteine für diesen Lauf: " + award.stones
                + " (Vorrat: " + p.stones + ")\n" + recordText(p);
    }

    private void closeLegacy() {
        if (legacyOverlay != null) {
            root.removeView(legacyOverlay);
            legacyOverlay = null;
            applyGameState();
            updateCrashState();
        }
    }

    private void showHelp() {
        if (helpOverlay != null) {
            return;
        }
        View v = buildTextOverlay(HELP_TEXT, COLOR_BG, 15);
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
        applyGameState();
        updateCrashState();
    }

    private void closeHelp() {
        if (helpOverlay != null) {
            root.removeView(helpOverlay);
            helpOverlay = null;
            applyGameState();
            updateCrashState();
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
        applyGameState();
        updateCrashState();
    }

    private void closeCredits() {
        if (creditsOverlay != null) {
            root.removeView(creditsOverlay);
            creditsOverlay = null;
            applyGameState();
            updateCrashState();
        }
    }

    private Button findCloseButton(View overlay) {
        LinearLayout col = (LinearLayout) overlay;
        View last = col.getChildAt(col.getChildCount() - 1);
        return (Button) last;
    }

    // -------------------------------------------------------- crash reports

    private void showCrashReportsDialog() {
        final List<CrashReporter.Report> reports = CrashReporter.listReports(this);
        if (reports.isEmpty()) {
            new AlertDialog.Builder(this)
                    .setTitle("Absturzberichte")
                    .setMessage("Keine Absturzberichte vorhanden.")
                    .setPositiveButton("Schließen", null)
                    .show();
            return;
        }
        TimeZone tz = TimeZone.getDefault();
        String[] labels = new String[reports.size()];
        for (int i = 0; i < reports.size(); i++) {
            CrashReporter.Report r = reports.get(i);
            labels[i] = CrashReportText.listLabel(r.timestampMillis, r.typeLabel, tz);
        }
        new AlertDialog.Builder(this)
                .setTitle("Absturzberichte")
                .setItems(labels, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        if (which >= 0 && which < reports.size()) {
                            showCrashReportDialog(reports.get(which));
                        }
                    }
                })
                .setNegativeButton("Schließen", null)
                .show();
    }

    private void showCrashReportDialog(final CrashReporter.Report report) {
        if (report == null || isFinishing()) {
            return;
        }
        String preview = CrashReportText.preview(report.content, CrashReportText.PREVIEW_CHARS);
        new AlertDialog.Builder(this)
                .setTitle("Absturzbericht")
                .setMessage(preview)
                .setPositiveButton("Teilen", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        shareCrashReport(report.content);
                    }
                })
                .setNeutralButton("Kopieren", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        copyCrashReport(report.content);
                    }
                })
                .setNegativeButton("Schließen", null)
                .show();
    }

    private void shareCrashReport(String content) {
        try {
            Intent send = new Intent(Intent.ACTION_SEND);
            send.setType("text/plain");
            send.putExtra(Intent.EXTRA_SUBJECT,
                    CrashReportText.shareSubject(appVersionNameRaw()));
            send.putExtra(Intent.EXTRA_TEXT, content);
            startActivity(Intent.createChooser(send, "Absturzbericht teilen"));
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, "Keine App zum Teilen gefunden", Toast.LENGTH_LONG).show();
        } catch (Throwable t) {
            Toast.makeText(this, "Teilen fehlgeschlagen", Toast.LENGTH_LONG).show();
        }
    }

    private void copyCrashReport(String content) {
        try {
            ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            if (cm == null) {
                Toast.makeText(this, "Kopieren fehlgeschlagen", Toast.LENGTH_LONG).show();
                return;
            }
            cm.setPrimaryClip(ClipData.newPlainText("Forsaken Prison Absturzbericht", content));
            Toast.makeText(this, "Absturzbericht kopiert", Toast.LENGTH_SHORT).show();
        } catch (Throwable t) {
            Toast.makeText(this, "Kopieren fehlgeschlagen", Toast.LENGTH_LONG).show();
        }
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

    /** Held von vorn samt angelegter Ebenen, auf den sichtbaren Inhalt zugeschnitten. */
    private Bitmap composeDollSprite(ArmorVisual.Style style) {
        Bitmap sheet = loadAssetBitmap("resources/new-player.png");
        if (sheet == null || sheet.getWidth() < 64 || sheet.getHeight() < 192) {
            return null;
        }
        Bitmap frame = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(frame);
        int dir = LightMaskKey.dirIndex(MainModel.Richtung.DOWN);
        Rect from = new Rect(0, dir * 64, 64, dir * 64 + 64);
        Rect to = new Rect(0, 0, 64, 64);
        for (HeroLayers.Layer layer : HeroLayers.drawOrder(dir)) {
            if (layer == HeroLayers.Layer.BASE) {
                canvas.drawBitmap(sheet, from, to, null);
            } else if (style.visible() && HeroLayers.visible(layer, style.hasHelmet,
                    style.hasBody, style.hasGloves, style.hasShield, style.hasShoes)) {
                Bitmap part = loadAssetBitmap(HeroArt.asset(layer, false));
                if (part != null) {
                    canvas.drawBitmap(part, from, to, HeroArt.tintPaint(style.tier));
                }
            }
        }
        // Fester Ausschnitt, damit die Figur beim Umziehen nicht springt.
        return Bitmap.createBitmap(frame, 10, 14, 44, 50);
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

    private ScrollView createInventoryScroll() {
        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(true);
        scroll.setScrollbarFadingEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        return scroll;
    }

    private void enableAutoSize(TextView tv, float minSp, float maxSp) {
        int min = Math.max(1, Math.round(minSp));
        int max = Math.max(min, Math.round(maxSp));
        if (Build.VERSION.SDK_INT >= 26) {
            tv.setAutoSizeTextTypeUniformWithConfiguration(
                    min, max, 1, TypedValue.COMPLEX_UNIT_SP);
        } else {
            tv.setTextSize(max);
        }
    }

    private Button createInventoryButton(String text) {
        Button b = createButton(text);
        b.setPadding(dp(4), 0, dp(4), 0);
        b.setGravity(Gravity.CENTER);
        return b;
    }

    private GradientDrawable makeItemRowBackground(int index) {
        InventoryLayout m = inventoryLayout;
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(index % 2 == 1 ? COLOR_INV_CARD_ALT : COLOR_INV_CARD);
        bg.setCornerRadius(dp(m.itemCornerDp));
        bg.setStroke(dp(1), index % 2 == 1 ? 0x66B78A4A : 0x33B78A4A);
        return bg;
    }

    private View buildInventoryOverlay() {
        ensureInventoryIcons();
        final InventoryLayout m = inventoryLayout;

        FrameLayout overlay = new FrameLayout(this);
        overlay.setBackgroundColor(0xCC0A0705);
        overlay.setClickable(true);
        overlay.setFocusable(true);
        overlay.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
            }
        });

        inventoryPanel = new LinearLayout(this);
        inventoryPanel.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable panelBg = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{COLOR_INV_PANEL_TOP, COLOR_INV_PANEL_BOTTOM});
        panelBg.setCornerRadius(dp(m.panelCornerDp));
        panelBg.setStroke(dp(m.panelStrokeDp), COLOR_INV_GOLD);
        inventoryPanel.setBackground(panelBg);
        inventoryPanel.setPadding(dp(m.panelPaddingH), dp(m.panelPaddingV),
                dp(m.panelPaddingH), dp(m.panelPaddingV));
        inventoryPanel.setClickable(true);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.addView(iconView(backpackIcon, m.headerIconDp));
        TextView title = createText("Ausrüstung", m.headerTitleSp,
                COLOR_INV_GOLD_BRIGHT, true, true);
        title.setIncludeFontPadding(false);
        title.setGravity(Gravity.CENTER_VERTICAL);
        title.setSingleLine(true);
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
        titleLp.leftMargin = dp(m.headerTitleMarginLeft);
        header.addView(title, titleLp);
        inventoryStatsButton = createInventoryButton("Werte");
        inventoryStatsButton.setTextSize(m.closeTextSp);
        inventoryStatsButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (inventorySelected != null || inventoryStatsOpen) {
                    showBackpack();
                } else {
                    inventoryStatsOpen = true;
                    refreshInventory();
                }
            }
        });
        LinearLayout.LayoutParams statsLp = new LinearLayout.LayoutParams(
                dp(m.closeWidth), dp(m.closeHeight));
        statsLp.rightMargin = dp(8);
        header.addView(inventoryStatsButton, statsLp);
        Button close = createInventoryButton("Schließen");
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
        headerDivider.setBackgroundColor(0x88B78A4A);
        LinearLayout.LayoutParams hdlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(1));
        hdlp.topMargin = dp(m.headerDividerMargin);
        hdlp.bottomMargin = dp(m.headerDividerMargin);
        inventoryPanel.addView(headerDivider, hdlp);

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.HORIZONTAL);

        inventoryEquipmentScroll = createInventoryScroll();
        inventoryEquipmentContent = new FrameLayout(this);
        inventoryEquipmentScroll.addView(inventoryEquipmentContent,
                new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT));
        body.addView(inventoryEquipmentScroll, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, m.leftWeight));

        View verticalDivider = new View(this);
        verticalDivider.setBackgroundColor(0x55B78A4A);
        LinearLayout.LayoutParams vdlp = new LinearLayout.LayoutParams(
                dp(m.dividerWidth), ViewGroup.LayoutParams.MATCH_PARENT);
        vdlp.leftMargin = dp(m.dividerMargin);
        vdlp.rightMargin = dp(m.dividerMargin);
        body.addView(verticalDivider, vdlp);

        LinearLayout rightPane = new LinearLayout(this);
        rightPane.setOrientation(LinearLayout.VERTICAL);
        LinearLayout listHeader = new LinearLayout(this);
        listHeader.setOrientation(LinearLayout.HORIZONTAL);
        listHeader.setGravity(Gravity.CENTER_VERTICAL);
        listHeader.setPadding(dp(4), 0, dp(4), 0);
        listHeader.addView(iconView(backpackIcon, m.listHeaderIconDp));
        inventoryListTitle = createText("Rucksack (0)", m.listTitleSp,
                COLOR_INV_GOLD_BRIGHT, true, true);
        inventoryListTitle.setIncludeFontPadding(false);
        inventoryListTitle.setGravity(Gravity.CENTER_VERTICAL);
        inventoryListTitle.setSingleLine(true);
        LinearLayout.LayoutParams listTitleLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
        listTitleLp.leftMargin = dp(6);
        listHeader.addView(inventoryListTitle, listTitleLp);
        rightPane.addView(listHeader, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(m.listHeaderHeight)));

        View listDivider = new View(this);
        listDivider.setBackgroundColor(0x66B78A4A);
        LinearLayout.LayoutParams ldlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(m.listHeaderDividerHeight));
        ldlp.leftMargin = dp(2);
        ldlp.rightMargin = dp(2);
        rightPane.addView(listDivider, ldlp);

        FrameLayout listArea = new FrameLayout(this);
        inventoryItemsScroll = createInventoryScroll();
        inventoryItemsList = new LinearLayout(this);
        inventoryItemsList.setOrientation(LinearLayout.VERTICAL);
        inventoryItemsList.setPadding(0, dp(4), 0, dp(m.itemListBottomPadding));
        inventoryItemsScroll.addView(inventoryItemsList, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        listArea.addView(inventoryItemsScroll, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        TextView empty = createText("Inventar ist leer", m.emptyTextSp,
                COLOR_INV_MUTED, true, true);
        empty.setGravity(Gravity.CENTER);
        empty.setPadding(dp(12), dp(12), dp(12), dp(12));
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
        int contentW = root.getWidth() - safeInsets.left - safeInsets.right;
        int contentH = root.getHeight() - safeInsets.top - safeInsets.bottom;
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
        int contentW = root.getWidth() - safeInsets.left - safeInsets.right;
        int contentH = root.getHeight() - safeInsets.top - safeInsets.bottom;
        if (contentW <= 0 || contentH <= 0) {
            DisplayMetrics dm = getResources().getDisplayMetrics();
            contentW = dm.widthPixels;
            contentH = dm.heightPixels;
        }
        inventoryContentWidthDp = contentW / density;
        inventoryContentHeightDp = contentH / density;
        return InventoryLayout.forContent(inventoryContentWidthDp, inventoryContentHeightDp);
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
        Armor helmet = p.getArmor(Armortype.Helmet);
        Armor bodyArmor = p.getArmor(Armortype.BodyArmor);
        Armor gloves = p.getArmor(Armortype.Gloves);
        Armor shield = p.getArmor(Armortype.Shield);
        Armor shoes = p.getArmor(Armortype.Shoes);

        float contentWidthDp = inventoryContentWidthDp > 0f ? inventoryContentWidthDp : 914f;
        int panelWidthDp = Math.round(contentWidthDp * InventoryLayout.PANEL_SIZE_FRACTION);
        int leftPaneWidthDp = m.leftPaneWidthDp(panelWidthDp);
        int leftContentWidthDp = Math.max(0, leftPaneWidthDp - m.scrollbarInsetDp);
        InventoryDollLayout geo = InventoryDollLayout.compute(m, leftContentWidthDp);
        inventoryEquipmentContent.setLayoutParams(new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(geo.contentHeightDp)));

        ArmorVisual.Style armorStyle = ArmorVisual.classify(
                defenceOf(bodyArmor), defenceOf(helmet), defenceOf(shield),
                defenceOf(gloves), defenceOf(shoes));
        InventoryDollView dollView = new InventoryDollView(this);
        dollView.setSprite(composeDollSprite(armorStyle));
        dollView.setDollTier(armorStyle.tier);
        dollView.setContentDescription(InventoryText.equipmentSummary(
                weapon, bow, bodyArmor, helmet, gloves, shield, shoes));
        placeDollView(inventoryEquipmentContent, dollView, geo.doll);

        addSocket(inventoryEquipmentContent, geo.helm, helmet, "HELM",
                InventoryText.armorName(helmet, "Kein Helm"),
                InventoryText.armorStat(helmet), armorIcon(helmet), helmet == null);
        addSocket(inventoryEquipmentContent, geo.weapon, weapon, "WAFFE",
                InventoryText.weaponName(weapon),
                InventoryText.weaponStat(weapon),
                weapon == null ? null : itemIcon(weapon), weapon == null);
        addSocket(inventoryEquipmentContent, geo.bow, bow, "BOGEN",
                InventoryText.bowName(bow, "Kein Bogen"),
                InventoryText.bowStat(bow),
                bow == null ? null : itemIcon(bow), bow == null);
        addSocket(inventoryEquipmentContent, geo.armor, bodyArmor, "RÜSTUNG",
                InventoryText.armorName(bodyArmor, "Keine Rüstung"),
                InventoryText.armorStat(bodyArmor), armorIcon(bodyArmor), bodyArmor == null);
        addSocket(inventoryEquipmentContent, geo.gloves, gloves, "HANDSCHUHE",
                InventoryText.armorName(gloves, "Keine Handschuhe"),
                InventoryText.armorStat(gloves), armorIcon(gloves), gloves == null);
        addSocket(inventoryEquipmentContent, geo.shield, shield, "SCHILD",
                InventoryText.armorName(shield, "Kein Schild"),
                InventoryText.armorStat(shield), armorIcon(shield), shield == null);
        addSocket(inventoryEquipmentContent, geo.boots, shoes, "STIEFEL",
                InventoryText.armorName(shoes, "Keine Schuhe"),
                InventoryText.armorStat(shoes), armorIcon(shoes), shoes == null);

        LinearLayout statsStrip = buildStatsStrip(p, weapon, m);
        placeDollView(inventoryEquipmentContent, statsStrip, geo.stats);

        List<Item> items = new ArrayList<>(p.getInventar());
        if (inventorySelected != null && !items.contains(inventorySelected)
                && HeroStats.equippedCounterpart(p, inventorySelected) != inventorySelected) {
            inventorySelected = null;
        }
        inventoryStatsButton.setText(inventoryStatsOpen || inventorySelected != null
                ? "Rucksack" : "Werte");
        boolean empty = inventorySelected == null && !inventoryStatsOpen && items.isEmpty();
        inventoryEmptyLabel.setVisibility(empty ? View.VISIBLE : View.GONE);
        inventoryItemsScroll.setVisibility(empty ? View.GONE : View.VISIBLE);
        if (inventorySelected != null) {
            inventoryListTitle.setText("Gegenstand");
            addItemDetail(p, inventorySelected);
        } else if (inventoryStatsOpen) {
            inventoryListTitle.setText("Heldenwerte");
            addStatsList(p);
        } else {
            inventoryListTitle.setText("Rucksack (" + items.size() + ")");
            for (int i = 0; i < items.size(); i++) {
                addInventoryItemRow(items.get(i), i);
            }
        }
        inventoryItemsScroll.scrollTo(0, 0);
        inventoryEquipmentScroll.scrollTo(0, 0);
    }

    private void selectInventoryItem(Item item) {
        inventorySelected = item;
        inventoryStatsOpen = false;
        refreshInventory();
    }

    private void showBackpack() {
        inventorySelected = null;
        inventoryStatsOpen = false;
        refreshInventory();
    }

    private TextView detailText(String text, float sp, int color, boolean bold) {
        TextView view = createText(text, sp, color, false, bold);
        view.setPadding(dp(6), dp(2), dp(6), dp(2));
        inventoryItemsList.addView(view, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return view;
    }

    /** Alle Werte mit je einer Zeile Erklärung. */
    private void addStatsList(Player p) {
        final InventoryLayout m = inventoryLayout;
        HeroStats stats = HeroStats.of(p, controller.getDungeonLevel());
        for (HeroStats.Stat stat : HeroStats.Stat.values()) {
            boolean noBow = p.getBogen() == null
                    && (stat == HeroStats.Stat.BOW || stat == HeroStats.Stat.RANGE);
            detailText(stat.label + ": " + (noBow ? "kein Bogen" : stat.format(stats.get(stat))),
                    m.itemTextSp, COLOR_INV_CREAM, true);
            detailText(stat.explanation, m.itemDetailTextSp, COLOR_INV_MUTED, false);
        }
    }

    /** Vergleichszeilen mit grünen Verbesserungen und roten Verschlechterungen. */
    private static CharSequence comparisonText(List<HeroStats.Change> changes, String separator) {
        SpannableStringBuilder text = new SpannableStringBuilder();
        for (HeroStats.Change change : changes) {
            if (text.length() > 0) {
                text.append(separator);
            }
            int start = text.length();
            text.append(change.text());
            int color = change.sign() > 0 ? COLOR_BETTER
                    : change.sign() < 0 ? COLOR_WORSE : COLOR_INV_MUTED;
            text.setSpan(new ForegroundColorSpan(color), start, text.length(),
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        return text;
    }

    private void addItemDetail(final Player p, final Item item) {
        final InventoryLayout m = inventoryLayout;
        final boolean equipped = HeroStats.equippedCounterpart(p, item) == item;
        final boolean gear = item instanceof Waffe || item instanceof Bogen
                || item instanceof Armor;

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(iconView(item instanceof Armor ? armorIcon((Armor) item) : itemIcon(item),
                m.itemIconDp));
        TextView name = createText(item.getName() + "\n" + InventoryText.quality(item),
                m.itemTextSp, RARITY_COLORS[InventoryText.rarity(item)], true, true);
        name.setPadding(dp(8), 0, 0, 0);
        head.addView(name, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        inventoryItemsList.addView(head);

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        Button main = createInventoryButton(equipped ? "Ablegen" : gear ? "Ausrüsten" : "Benutzen");
        styleInventoryRowButton(main);
        main.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (equipped) {
                    unequipInventoryItem(item);
                } else {
                    useInventoryItem(item);
                }
            }
        });
        actions.addView(main, new LinearLayout.LayoutParams(0, dp(m.itemButtonHeight), 1f));
        if (!equipped) {
            Button sell = createInventoryButton("Verkaufen");
            styleInventoryRowButton(sell);
            sell.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    sellInventoryItem(item);
                }
            });
            LinearLayout.LayoutParams sellLp = new LinearLayout.LayoutParams(
                    0, dp(m.itemButtonHeight), 1f);
            sellLp.leftMargin = dp(8);
            actions.addView(sell, sellLp);
        }
        LinearLayout.LayoutParams actionsLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        actionsLp.topMargin = dp(6);
        actionsLp.bottomMargin = dp(6);
        inventoryItemsList.addView(actions, actionsLp);

        detailText("Wirkung", m.itemTextSp, COLOR_INV_GOLD_BRIGHT, true);
        detailText(InventoryText.effects(item), m.itemDetailTextSp, COLOR_INV_CREAM, false);
        if (equipped) {
            detailText("Ist angelegt.", m.itemDetailTextSp, COLOR_INV_MUTED, false);
        } else if (gear) {
            Item old = HeroStats.equippedCounterpart(p, item);
            detailText(old == null ? "Vergleich: hier ist nichts angelegt"
                    : "Vergleich mit " + old.getName() + " (" + InventoryText.quality(old) + ")",
                    m.itemTextSp, COLOR_INV_GOLD_BRIGHT, true);
            detailText("", m.itemDetailTextSp, COLOR_INV_CREAM, true).setText(comparisonText(
                    HeroStats.compare(p, item, controller.getDungeonLevel()), "\n"));
        }
    }

    private void useInventoryItem(Item item) {
        Player current = controller.getPlayer();
        if (current == null) {
            return;
        }
        boolean gear = item instanceof Waffe || item instanceof Bogen || item instanceof Armor;
        item.setPlayer(current);
        current.useItem(item);
        Toast.makeText(this, (gear ? "Ausgerüstet: " : "Benutzt: ") + item.getName(),
                Toast.LENGTH_SHORT).show();
        showBackpack();
    }

    private void unequipInventoryItem(Item item) {
        Player current = controller.getPlayer();
        if (current == null) {
            return;
        }
        if (item instanceof Waffe) {
            current.unequipWeapon();
        } else if (item instanceof Bogen) {
            current.unequipBow();
        } else if (item instanceof Armor) {
            current.unequipArmor(((Armor) item).getType());
        }
        Toast.makeText(this, "Abgelegt: " + item.getName(), Toast.LENGTH_SHORT).show();
        showBackpack();
    }

    private void sellInventoryItem(Item item) {
        Player current = controller.getPlayer();
        if (current == null) {
            return;
        }
        int before = current.getCoins();
        current.sellItem(item);
        Toast.makeText(this, "Verkauft: " + item.getName() + " (+"
                + (current.getCoins() - before) + " Münzen)", Toast.LENGTH_SHORT).show();
        showBackpack();
    }

    private static int defenceOf(Armor armor) {
        return armor == null ? 0 : armor.getDefence();
    }

    private void placeDollView(FrameLayout parent, View child, InventoryDollLayout.Rect rect) {
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                dp(rect.width()), dp(rect.height()));
        lp.leftMargin = dp(rect.left);
        lp.topMargin = dp(rect.top);
        parent.addView(child, lp);
    }

    private void addSocket(FrameLayout parent, InventoryDollLayout.Rect rect,
                           final Item item, String slotLabel, String name, String stat,
                           Bitmap icon, boolean empty) {
        final InventoryLayout m = inventoryLayout;
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(m.socketPaddingH), dp(m.socketPaddingV),
                dp(m.socketPaddingH), dp(m.socketPaddingV));
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(m.socketCornerDp));
        bg.setColor(empty ? COLOR_INV_CARD_EMPTY : COLOR_INV_CARD);
        bg.setStroke(dp(empty ? 1 : 2), item == null ? 0x907A5A33
                : RARITY_COLORS[InventoryText.rarity(item)]);
        card.setBackground(bg);
        String description = slotLabel + ": " + name
                + (stat == null || stat.isEmpty() ? "" : ", " + stat);
        card.setContentDescription(item == null ? description
                : description + ", " + InventoryText.quality(item) + ", angelegt");
        if (item != null) {
            card.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    selectInventoryItem(item);
                }
            });
        }

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        if (icon != null) {
            top.addView(iconView(icon, m.dollIconDp));
        } else {
            View placeholder = new View(this);
            GradientDrawable pbg = new GradientDrawable();
            pbg.setShape(GradientDrawable.OVAL);
            pbg.setColor(UiStyle.SURFACE_DISABLED);
            pbg.setStroke(dp(1), 0x887A5A33);
            placeholder.setBackground(pbg);
            top.addView(placeholder, new LinearLayout.LayoutParams(
                    dp(m.dollIconDp), dp(m.dollIconDp)));
        }
        TextView slot = createText(item == null ? slotLabel
                        : slotLabel + " · St. " + item.getItemlvl(), m.dollSlotLabelSp,
                empty ? COLOR_INV_GOLD_DIM : COLOR_INV_GOLD_BRIGHT, true, true);
        slot.setIncludeFontPadding(false);
        slot.setSingleLine(true);
        slot.setEllipsize(null);
        slot.setGravity(Gravity.CENTER_VERTICAL);
        enableAutoSize(slot, m.dollMinTextSp, m.dollSlotLabelSp);
        LinearLayout.LayoutParams slotLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        slotLp.leftMargin = dp(3);
        top.addView(slot, slotLp);
        card.addView(top, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView nameView = createText(name, m.dollNameSp,
                empty ? COLOR_INV_MUTED : COLOR_INV_CREAM, true, !empty);
        nameView.setIncludeFontPadding(false);
        nameView.setSingleLine(false);
        nameView.setMaxLines(2);
        nameView.setEllipsize(null);
        nameView.setGravity(Gravity.CENTER_VERTICAL);
        enableAutoSize(nameView, m.dollMinTextSp, m.dollNameSp);
        card.addView(nameView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(m.dollNameHeight)));

        if (stat != null && !stat.isEmpty()) {
            TextView statView = createText(stat, m.dollStatSp,
                    COLOR_INV_GOLD_BRIGHT, true, true);
            statView.setIncludeFontPadding(false);
            statView.setSingleLine(true);
            statView.setEllipsize(null);
            statView.setGravity(Gravity.CENTER_VERTICAL);
            enableAutoSize(statView, m.dollMinTextSp, m.dollStatSp);
            card.addView(statView, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        placeDollView(parent, card, rect);
    }

    private LinearLayout buildStatsStrip(Player p, Waffe weapon, InventoryLayout m) {
        LinearLayout strip = new LinearLayout(this);
        strip.setOrientation(LinearLayout.VERTICAL);
        strip.setPadding(dp(m.statsStripPaddingH), dp(m.statsStripPaddingV),
                dp(m.statsStripPaddingH), dp(m.statsStripPaddingV));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(COLOR_INV_STATS);
        bg.setCornerRadius(dp(8));
        bg.setStroke(dp(1), 0x99B78A4A);
        strip.setBackground(bg);
        strip.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                inventorySelected = null;
                inventoryStatsOpen = true;
                refreshInventory();
            }
        });

        LinearLayout statsRow = new LinearLayout(this);
        statsRow.setOrientation(LinearLayout.HORIZONTAL);
        statsRow.setGravity(Gravity.CENTER_VERTICAL);
        HeroStats stats = HeroStats.of(p, controller.getDungeonLevel());
        addStatCell(statsRow, "Schaden: "
                + HeroStats.Stat.MELEE.format(stats.get(HeroStats.Stat.MELEE)), m);
        addStatCell(statsRow, "Verteidigung: " + p.getDefence(), m);
        addStatCell(statsRow, "Münzen: " + p.getCoins(), m);
        strip.addView(statsRow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(m.statsRowHeight)));

        View gap = new View(this);
        strip.addView(gap, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(m.statsRowGap)));

        LinearLayout potionsRow = new LinearLayout(this);
        potionsRow.setOrientation(LinearLayout.HORIZONTAL);
        potionsRow.setGravity(Gravity.CENTER_VERTICAL);
        addPotionCell(potionsRow, smallPotionIcon, "Klein: " + p.getSmallpotions(), m);
        addPotionCell(potionsRow, mediumPotionIcon, "Mittel: " + p.getMediumpotions(), m);
        addPotionCell(potionsRow, bigPotionIcon, "Groß: " + p.getBigpotions(), m);
        strip.addView(potionsRow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(m.potionRowHeight)));
        return strip;
    }

    private void addStatCell(LinearLayout row, String text, InventoryLayout m) {
        TextView tv = createText(text, m.statsTextSp, COLOR_INV_CREAM, true, true);
        tv.setIncludeFontPadding(false);
        tv.setGravity(Gravity.CENTER);
        tv.setSingleLine(true);
        tv.setEllipsize(null);
        enableAutoSize(tv, Math.max(9f, m.statsTextSp - 4.5f), m.statsTextSp);
        row.addView(tv, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
    }

    private void addPotionCell(LinearLayout row, Bitmap icon, String label, InventoryLayout m) {
        LinearLayout cell = new LinearLayout(this);
        cell.setOrientation(LinearLayout.HORIZONTAL);
        cell.setGravity(Gravity.CENTER);
        ImageView iv = new ImageView(this);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        Bitmap scaled = scaledIcon(icon, m.potionIconDp);
        if (scaled != null) {
            iv.setImageBitmap(scaled);
        }
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(
                dp(m.potionIconDp), dp(m.potionIconDp));
        ilp.rightMargin = dp(2);
        cell.addView(iv, ilp);
        TextView tv = createText(label, m.potionTextSp, COLOR_INV_CREAM, true, false);
        tv.setIncludeFontPadding(false);
        tv.setSingleLine(true);
        tv.setEllipsize(null);
        tv.setGravity(Gravity.CENTER_VERTICAL);
        cell.addView(tv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        row.addView(cell, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
    }

    private void styleInventoryRowButton(Button b) {
        final InventoryLayout m = inventoryLayout;
        b.setTextSize(m.itemButtonTextSp);
        b.setSingleLine(true);
        b.setEllipsize(null);
        b.setIncludeFontPadding(false);
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(m.itemButtonPadH), 0, dp(m.itemButtonPadH), 0);
        enableAutoSize(b, Math.max(11f, m.itemButtonTextSp - 3f), m.itemButtonTextSp);
    }

    private void addRowLine(LinearLayout column, CharSequence text, float sp, int color,
                            boolean bold) {
        TextView line = createText("", sp, color, false, bold);
        line.setText(text);
        line.setIncludeFontPadding(false);
        line.setSingleLine(true);
        line.setEllipsize(TextUtils.TruncateAt.END);
        column.addView(line, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private void addInventoryItemRow(final Item item, int index) {
        final InventoryLayout m = inventoryLayout;
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(m.itemRowPadH), dp(2), dp(m.itemRowPadH), dp(2));
        row.setBackground(makeItemRowBackground(index));

        row.addView(iconView(item instanceof Armor ? armorIcon((Armor) item) : itemIcon(item),
                m.itemIconDp));

        LinearLayout labelColumn = new LinearLayout(this);
        labelColumn.setOrientation(LinearLayout.VERTICAL);
        labelColumn.setGravity(Gravity.CENTER_VERTICAL);
        final boolean gear = item instanceof Waffe || item instanceof Bogen
                || item instanceof Armor;
        Player p = controller.getPlayer();

        addRowLine(labelColumn, item.getName(), m.itemTextSp,
                RARITY_COLORS[InventoryText.rarity(item)], true);
        addRowLine(labelColumn, gear ? InventoryText.quality(item) : InventoryText.rowDetail(item),
                m.itemDetailTextSp - 1.5f, COLOR_INV_MUTED, false);
        if (gear) {
            addRowLine(labelColumn, comparisonText(
                    HeroStats.compare(p, item, controller.getDungeonLevel()).subList(0, 1), ""),
                    m.itemDetailTextSp - 1f, COLOR_INV_CREAM, true);
        }

        LinearLayout.LayoutParams labelLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
        labelLp.leftMargin = dp(m.itemLabelGapLeft);
        labelLp.rightMargin = dp(m.itemLabelGapRight);
        row.addView(labelColumn, labelLp);
        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                selectInventoryItem(item);
            }
        });

        Button use = createInventoryButton(gear ? "Ansehen" : "Benutzen");
        styleInventoryRowButton(use);
        LinearLayout.LayoutParams useLp = new LinearLayout.LayoutParams(
                dp(m.itemButtonWidth), dp(m.itemButtonHeight));
        useLp.rightMargin = dp(m.itemButtonGap);
        use.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (gear) {
                    selectInventoryItem(item);
                } else {
                    useInventoryItem(item);
                }
            }
        });
        row.addView(use, useLp);

        Button sell = createInventoryButton("Verkaufen");
        styleInventoryRowButton(sell);
        LinearLayout.LayoutParams sellLp = new LinearLayout.LayoutParams(
                dp(m.itemButtonWidth), dp(m.itemButtonHeight));
        sell.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                sellInventoryItem(item);
            }
        });
        row.addView(sell, sellLp);

        row.setMinimumHeight(dp(m.itemRowHeight));
        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(m.itemRowHeight));
        if (index > 0) {
            rowLp.topMargin = dp(m.itemRowGap);
        }
        inventoryItemsList.addView(row, rowLp);
    }

    private void showInventory() {
        if (inventoryOpen || shopOverlay != null || mapOverlay != null || screen != Screen.GAME
                || pauseOpen || gameOverVisible) {
            return;
        }
        inventoryOpen = true;
        inventorySelected = null;
        inventoryStatsOpen = false;
        controller.pauseGame();
        gameView.cancelTouches();
        gameView.setWaypointGuideVisible(false);
        clearKeyboardDirection();
        InventoryLayout layout = computeInventoryLayout();
        if (inventoryOverlay == null || inventoryLayout == null
                || !inventoryLayout.sameMetrics(layout)) {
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
        applyGameState();
        updateCrashState();
    }

    private void removeInventoryOverlay() {
        if (inventoryOverlay != null && inventoryOverlay.getParent() != null) {
            root.removeView(inventoryOverlay);
        }
        inventoryOpen = false;
        applyGameState();
        if (screen == Screen.GAME) {
            updateCrashState();
        }
    }

    private void closeInventoryAndResume() {
        if (!inventoryOpen) {
            return;
        }
        removeInventoryOverlay();
        gameView.setWaypointGuideVisible(true);
        controller.resumeGame();
        gameView.requestFocus();
    }

    /** Schließt Inventar und Laden, ohne das Spiel fortzusetzen. */
    private void closeInventoryIfOpen() {
        if (inventoryOpen) {
            removeInventoryOverlay();
        }
        removeShopOverlay();
        removeMapOverlay();
    }

    // ------------------------------------------------------------------- map

    private void showMap() {
        if (mapOverlay != null || shopOverlay != null || inventoryOpen || pauseOpen
                || gameOverVisible || screen != Screen.GAME) {
            return;
        }
        controller.pauseGame();
        gameView.cancelTouches();
        gameView.setWaypointGuideVisible(false);
        clearKeyboardDirection();
        mapOverlay = buildMapOverlay(controller.mapSnapshot());
        root.addView(mapOverlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        applyGameState();
        updateCrashState();
    }

    private void removeMapOverlay() {
        if (mapOverlay == null) {
            return;
        }
        root.removeView(mapOverlay);
        mapOverlay = null;
        skillTreeOpen = false;
        applyGameState();
        if (screen == Screen.GAME) {
            updateCrashState();
        }
    }

    private void closeMapAndResume() {
        boolean backToPause = skillTreeOpen && skillTreeFromPause;
        skillTreeFromPause = false;
        removeMapOverlay();
        gameView.setWaypointGuideVisible(true);
        controller.resumeGame();
        gameView.requestFocus();
        if (backToPause) {
            showPause();
        }
    }

    // ------------------------------------------------------------ skill tree

    private void showSkillTree() {
        if (mapOverlay != null || shopOverlay != null || inventoryOpen || pauseOpen
                || gameOverVisible || screen != Screen.GAME) {
            return;
        }
        controller.pauseGame();
        gameView.cancelTouches();
        gameView.setWaypointGuideVisible(false);
        clearKeyboardDirection();
        skillTreeOpen = true;
        selectedSkill = null;
        mapOverlay = buildSkillTree();
        root.addView(mapOverlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        applyGameState();
        updateCrashState();
    }

    private View buildSkillTree() {
        final Player player = controller.getPlayer();
        if (selectedSkill == null) {
            selectedSkill = SkillTreeText.initialSelection(player);
        }
        int widthPx = root.getWidth() - safeInsets.left - safeInsets.right;
        int heightPx = root.getHeight() - safeInsets.top - safeInsets.bottom;
        SkillTreeLayout layout = SkillTreeLayout.forContent(
                Math.round(widthPx / density), Math.round(heightPx / density));

        FrameLayout overlay = new FrameLayout(this);
        overlay.setBackgroundColor(COLOR_BG);
        overlay.setClickable(true);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(SkillTreeLayout.PADDING), dp(SkillTreeLayout.PADDING),
                dp(SkillTreeLayout.PADDING), dp(SkillTreeLayout.PADDING));

        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.addView(createText("Fertigkeiten", 22f, UiStyle.GOLD, true, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        int points = player.getSkillPoints();
        TextView badge = createText(SkillTreeText.points(points), 18f,
                points > 0 ? UiStyle.SCREEN_BG : UiStyle.TEXT_MUTED, true, true);
        GradientDrawable pill = new GradientDrawable();
        pill.setColor(points > 0 ? UiStyle.GOLD : UiStyle.SURFACE_DISABLED);
        pill.setCornerRadius(dp(20));
        badge.setBackground(pill);
        badge.setPadding(dp(16), dp(6), dp(16), dp(6));
        header.addView(badge);
        header.addView(new View(this), new LinearLayout.LayoutParams(dp(12), 1));
        Button close = addButton(header, "Schließen", 130, 48, 0);
        close.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                closeMapAndResume();
            }
        });
        col.addView(header, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(SkillTreeLayout.HEADER_HEIGHT)));

        LinearLayout body = new LinearLayout(this);
        final SkillTreeView tree = new SkillTreeView(this, layout, player);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(tree, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(layout.treeHeight)));
        body.addView(scroll, new LinearLayout.LayoutParams(
                dp(layout.treeWidth), ViewGroup.LayoutParams.MATCH_PARENT));
        final LinearLayout detail = new LinearLayout(this);
        detail.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable panel = new GradientDrawable();
        panel.setColor(UiStyle.PANEL);
        panel.setStroke(dp(UiStyle.STROKE_DP), UiStyle.BORDER);
        panel.setCornerRadius(dp(UiStyle.RADIUS_DP));
        detail.setBackground(panel);
        detail.setPadding(dp(12), dp(10), dp(12), dp(10));
        LinearLayout.LayoutParams detailParams = new LinearLayout.LayoutParams(
                dp(layout.detailWidth), ViewGroup.LayoutParams.MATCH_PARENT);
        detailParams.leftMargin = dp(SkillTreeLayout.GAP);
        body.addView(detail, detailParams);
        col.addView(body, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        overlay.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Antippen wählt nur aus; gelernt wird ausschließlich in der Detailtafel.
        for (final Skill skill : Skill.values()) {
            tree.node(skill).setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (soundPlayer != null) {
                        soundPlayer.play(Sfx.TAP);
                    }
                    tree.node(selectedSkill).setSelected(false);
                    selectedSkill = skill;
                    v.setSelected(true);
                    fillSkillDetail(detail, skill);
                }
            });
        }
        tree.node(selectedSkill).setSelected(true);
        fillSkillDetail(detail, selectedSkill);
        tree.node(selectedSkill).post(new Runnable() {
            @Override
            public void run() {
                tree.node(selectedSkill).requestFocus();
            }
        });
        return overlay;
    }

    private void fillSkillDetail(LinearLayout detail, final Skill skill) {
        Player player = controller.getPlayer();
        detail.removeAllViews();
        LinearLayout text = new LinearLayout(this);
        text.setOrientation(LinearLayout.VERTICAL);
        text.addView(createText(skill.title, 18f, UiStyle.GOLD, true, true));
        text.addView(createText(SkillTreeText.kind(skill), 12f,
                SkillTreeView.ACCENTS[skill.branch.ordinal()], true, true));
        TextView effect = createText(skill.description, 14f, UiStyle.TEXT, false, false);
        effect.setPadding(0, dp(8), 0, dp(8));
        text.addView(effect);
        if (skill.isActive()) {
            text.addView(createText(SkillTreeText.cost(player, skill), 13f, UiStyle.XP_FILL,
                    false, false));
        }
        TextView needs = createText(SkillTreeText.requirements(player, skill), 13f,
                UiStyle.TEXT_MUTED, false, false);
        needs.setPadding(0, dp(8), 0, 0);
        text.addView(needs);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(text);
        detail.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        SkillTreeText.State state = SkillTreeText.state(player, skill);
        Button learn = createButton(state == SkillTreeText.State.LEARNED ? "✓ Gelernt"
                : state == SkillTreeText.State.NO_POINT ? "Kein Punkt frei" : "Lernen");
        learn.setEnabled(state == SkillTreeText.State.LEARNABLE);
        learn.setContentDescription(learn.getText() + ": " + skill.title);
        learn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (controller.learn(skill)) {
                    removeMapOverlay();
                    skillTreeOpen = true;
                    mapOverlay = buildSkillTree();
                    root.addView(mapOverlay, new FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT));
                    applyGameState();
                    updateCrashState();
                }
            }
        });
        detail.addView(learn, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(48)));
    }

    @Override
    public void onSkillsRequested() {
        skillTreeFromPause = false;
        showSkillTree();
    }

    private View buildMapOverlay(MapSnapshot snapshot) {
        // Die Safe-Insets ersetzen das Padding der Wurzel, daher der innere Container.
        FrameLayout overlay = new FrameLayout(this);
        overlay.setBackgroundColor(COLOR_BG);
        overlay.setClickable(true);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(12), dp(8), dp(12), dp(8));

        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.addView(createText("Karte", 22f, UiStyle.GOLD, true, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        Button close = addButton(header, "Schließen", 130, 44, 0);
        close.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                closeMapAndResume();
            }
        });
        col.addView(header);

        DungeonMapView mapView = new DungeonMapView(this, snapshot);
        if (devEnabled && devMapTap) {
            mapView.setTileListener(new DungeonMapView.TileListener() {
                @Override
                public void onTile(int x, int y) {
                    devTapTile(x, y);
                }
            });
        }
        col.addView(mapView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout legend = null;
        DungeonMapView.Legend[] entries = DungeonMapView.Legend.values();
        for (int i = 0; i < entries.length; i++) {
            if (i % 4 == 0) {
                legend = new LinearLayout(this);
                legend.setGravity(Gravity.CENTER_VERTICAL);
                col.addView(legend);
            }
            LinearLayout item = new LinearLayout(this);
            item.setGravity(Gravity.CENTER_VERTICAL);
            item.addView(new DungeonMapView.Swatch(this, entries[i]),
                    new LinearLayout.LayoutParams(dp(16), dp(16)));
            TextView label = createText(entries[i].label(snapshot.keyFound), 12f, UiStyle.TEXT_MUTED,
                    false, false);
            label.setPadding(dp(5), dp(1), 0, dp(1));
            item.addView(label);
            legend.addView(item, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        overlay.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        return overlay;
    }

    // ------------------------------------------------------------------ shop

    @Override
    public void onShopRequested(Merchant merchant) {
        if (shopOverlay != null || mapOverlay != null || inventoryOpen || pauseOpen || gameOverVisible
                || screen != Screen.GAME) {
            return;
        }
        controller.pauseGame();
        gameView.cancelTouches();
        gameView.setWaypointGuideVisible(false);
        clearKeyboardDirection();
        ensureInventoryIcons();
        shopOverlay = buildShopOverlay(merchant);
        root.addView(shopOverlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        applyGameState();
        updateCrashState();
    }

    private void removeShopOverlay() {
        if (shopOverlay == null) {
            return;
        }
        root.removeView(shopOverlay);
        shopOverlay = null;
        applyGameState();
        if (screen == Screen.GAME) {
            updateCrashState();
        }
    }

    private void closeShopAndResume() {
        removeShopOverlay();
        gameView.setWaypointGuideVisible(true);
        controller.resumeGame();
        gameView.requestFocus();
    }

    private View buildShopOverlay(final Merchant merchant) {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(COLOR_BG);
        scroll.setFillViewport(true);
        scroll.setClickable(true);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER);
        col.setPadding(dp(12), dp(8), dp(12), dp(8));
        fillShop(col, merchant);
        scroll.addView(col, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return scroll;
    }

    private void fillShop(final LinearLayout col, final Merchant merchant) {
        col.removeAllViews();
        Player p = controller.getPlayer();
        int coins = p != null ? p.getCoins() : 0;
        TextView title = createText("Händler", 24f, UiStyle.GOLD, true, true);
        title.setGravity(Gravity.CENTER);
        col.addView(title);
        TextView purse = createText("Münzen: " + coins, 16f, UiStyle.TEXT, true, false);
        purse.setGravity(Gravity.CENTER);
        col.addView(purse);

        List<Merchant.Offer> offers = merchant.getOffers();
        for (int i = 0; i < offers.size(); i++) {
            final int index = i;
            Merchant.Offer offer = offers.get(i);
            Item item = offer.getItem();
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(8), dp(6), dp(8), dp(6));
            GradientDrawable card = new GradientDrawable();
            card.setColor(offer.isSold() ? UiStyle.SURFACE_DISABLED : UiStyle.SURFACE);
            card.setStroke(dp(1), offer.isSold() ? UiStyle.BORDER_DIM : UiStyle.BORDER);
            card.setCornerRadius(dp(UiStyle.RADIUS_DP));
            row.setBackground(card);

            ImageView icon = new ImageView(this);
            Bitmap bitmap = shopIcon(item);
            if (bitmap != null) {
                BitmapDrawable drawable = new BitmapDrawable(getResources(), bitmap);
                drawable.setFilterBitmap(false);
                icon.setImageDrawable(drawable);
            }
            icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
            row.addView(icon, new LinearLayout.LayoutParams(dp(40), dp(40)));

            LinearLayout text = new LinearLayout(this);
            text.setOrientation(LinearLayout.VERTICAL);
            text.setPadding(dp(10), 0, dp(8), 0);
            text.addView(createText(item.getName(), 15f, UiStyle.TEXT, true, true));
            if (p != null && (item instanceof Waffe || item instanceof Bogen
                    || item instanceof Armor)) {
                text.addView(createText(InventoryText.quality(item), 13f,
                        RARITY_COLORS[InventoryText.rarity(item)], false, false));
                Item old = HeroStats.equippedCounterpart(p, item);
                text.addView(createText(old == null ? "Nichts angelegt"
                        : "Angelegt: " + old.getName(), 13f, UiStyle.TEXT_MUTED, false, false));
                TextView compare = createText("", 14f, UiStyle.TEXT, false, true);
                compare.setText(comparisonText(
                        HeroStats.compare(p, item, controller.getDungeonLevel()), "\n"));
                text.addView(compare);
            } else {
                text.addView(createText(InventoryText.rowDetail(item), 13f,
                        UiStyle.TEXT_MUTED, false, false));
            }
            text.addView(createText(offer.getPrice() + " Münzen", 13f, UiStyle.GOLD,
                    false, false));
            row.addView(text, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            Button buy = createButton(offer.isSold() ? "Verkauft" : "Kaufen");
            buy.setTextSize(15f);
            buy.setEnabled(!offer.isSold() && coins >= offer.getPrice());
            buy.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (controller.buy(merchant, index)) {
                        fillShop(col, merchant);
                    }
                }
            });
            row.addView(buy, new LinearLayout.LayoutParams(dp(100), dp(48)));

            LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                    Math.min(dp(560), getResources().getDisplayMetrics().widthPixels - dp(24)),
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            rowLp.setMargins(0, dp(4), 0, 0);
            col.addView(row, rowLp);
        }

        Button back = addButton(col, "Zurück", 320, 48, 8);
        back.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                closeShopAndResume();
            }
        });
    }

    private Bitmap shopIcon(Item item) {
        if (item instanceof Trank) {
            Trank.Size size = ((Trank) item).getSize();
            return size == Trank.Size.KLEIN ? smallPotionIcon
                    : size == Trank.Size.MITTEL ? mediumPotionIcon : bigPotionIcon;
        }
        return itemIcon(item);
    }

    // ------------------------------------------------------------ screen flow

    private void restoreInitialScreen(Bundle savedInstanceState, SharedPreferences prefs) {
        boolean preferenceMarker = prefs.getBoolean(PREF_RESUME_ACTIVE, false);
        boolean instanceMarker = savedInstanceState != null
                && savedInstanceState.getBoolean(STATE_RESUME_ACTIVE, false);
        boolean activeMarker = preferenceMarker || instanceMarker;
        int savedState;
        if (instanceMarker) {
            savedState = savedInstanceState.getInt(
                    STATE_RESUME_STATE, SessionResumePolicy.PLAYING);
        } else {
            savedState = prefs.getInt(PREF_RESUME_STATE, SessionResumePolicy.PLAYING);
        }
        if (savedInstanceState != null) {
            hasStartedGame = savedInstanceState.getBoolean(STATE_HAS_STARTED_GAME, false);
        }

        boolean hasSave = controller.hasSave();
        int resumeState = SessionResumePolicy.resumeState(activeMarker, hasSave, savedState);
        if (resumeState != SessionResumePolicy.NONE) {
            String error = controller.loadForResume();
            if (error == null) {
                hasStartedGame = true;
                showGame();
                if (controller.isGameOver()) {
                    Player player = controller.getPlayer();
                    showGameOver(player != null ? player.getLvl() : 1,
                            player != null ? player.getCoins() : 0);
                } else if (resumeState == SessionResumePolicy.PAUSE) {
                    showPause();
                } else if (resumeState == SessionResumePolicy.INVENTORY) {
                    showInventory();
                } else if (resumeState == SessionResumePolicy.MAP) {
                    showMap();
                } else {
                    pausedByLifecycle = false;
                    controller.resumeGame();
                }
                CrashReporter.breadcrumb("Hintergrund-Sitzung wiederhergestellt");
                return;
            }
            // Ein defekter Spielstand wird niemals durch das neue Default-Modell ersetzt.
            clearResumableSession();
            showMenu();
            Toast.makeText(this, "Sitzung konnte nicht wiederhergestellt werden: " + error,
                    Toast.LENGTH_LONG).show();
            return;
        }

        if (activeMarker) {
            clearResumableSession();
            showMenu();
            Toast.makeText(this, "Die letzte Sitzung konnte nicht wiederhergestellt werden.",
                    Toast.LENGTH_LONG).show();
            return;
        }
        if (savedInstanceState != null
                && savedInstanceState.getBoolean(STATE_STORY_VISIBLE, false)) {
            showStory();
        } else {
            showMenu();
        }
    }

    private void updateCrashState() {
        String state;
        if (helpOverlay != null) {
            state = "Hilfe";
        } else if (creditsOverlay != null) {
            state = "Credits";
        } else if (legacyOverlay != null) {
            state = "Vermächtnis";
        } else if (screen == Screen.MENU) {
            state = "Hauptmenü";
        } else if (screen == Screen.STORY) {
            state = "Story";
        } else if (gameOverVisible) {
            state = "Spiel (Game Over)";
        } else if (skillTreeOpen) {
            state = "Spiel (Fertigkeiten)";
        } else if (mapOverlay != null) {
            state = "Spiel (Karte)";
        } else if (inventoryOpen) {
            state = "Spiel (Inventar)";
        } else if (pauseOpen) {
            state = "Spiel (Pause)";
        } else {
            state = "Spiel";
        }
        CrashReporter.setState(state);
    }

    private void showMenu() {
        screen = Screen.MENU;
        if (gameView != null) {
            gameView.clearAnimations();
            gameView.setWaypointGuideVisible(false);
        }
        closeInventoryIfOpen();
        removePauseOverlay();
        hideGameOver();
        closeHelp();
        closeCredits();
        closeLegacy();
        menuScreen.setVisibility(View.VISIBLE);
        storyScreen.setVisibility(View.GONE);
        gameContainer.setVisibility(View.GONE);
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        refreshLoadButtons();
        applyGameState();
        updateCrashState();
    }

    private void showStory() {
        screen = Screen.STORY;
        if (gameView != null) {
            gameView.setWaypointGuideVisible(false);
        }
        menuScreen.setVisibility(View.GONE);
        storyScreen.setVisibility(View.VISIBLE);
        gameContainer.setVisibility(View.GONE);
        applyGameState();
        updateCrashState();
    }

    private void startGame() {
        // Ab jetzt zählt nur noch der neue Lauf als automatisch fortsetzbar.
        clearResumableSession();
        if (gameView != null) {
            gameView.clearAnimations();
        }
        CrashReporter.breadcrumb(hasStartedGame ? "Spiel neu gestartet" : "Spiel gestartet");
        hasStartedGame = true;
        controller.restartGame();
        showGame();
    }

    private void showGame() {
        screen = Screen.GAME;
        if (gameView != null) {
            gameView.clearAnimations();
        }
        closeInventoryIfOpen();
        menuScreen.setVisibility(View.GONE);
        storyScreen.setVisibility(View.GONE);
        gameContainer.setVisibility(View.VISIBLE);
        gameView.setWaypointGuideVisible(true);
        applyLightingPreference();
        applyShaderMode();
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        gameView.requestFocus();
        applyGameState();
        updateCrashState();
    }

    private String lightingLabel() {
        return lightingEnabled ? "Licht: An" : "Licht: Aus";
    }

    private void applyLightingPreference() {
        if (gameView != null) {
            gameView.setLightingEnabled(lightingEnabled);
        }
        if (settingsLightButton != null) {
            settingsLightButton.setText(lightingLabel());
        }
    }

    private void toggleLighting() {
        lightingEnabled = !lightingEnabled;
        getSharedPreferences(PREFS_NAME, MODE_PRIVATE).edit()
                .putBoolean(PREF_LIGHTING, lightingEnabled).apply();
        CrashReporter.breadcrumb("Licht: " + (lightingEnabled ? "An" : "Aus"));
        applyLightingPreference();
    }

    private void handleShaderFailure(String reason) {
        shaderFailed = true;
        shaderFailureReason = reason == null ? "" : reason;
        CrashReporter.breadcrumb("GL-Fehler: " + shaderFailureReason);
        applyShaderMode();
        updateSettingsLabels();
        if (gameView != null) {
            gameView.invalidate();
        }
    }

    private boolean isShaderActive() {
        return shaderEnabled && shaderSupported && !shaderFailed && shaderView != null;
    }

    private String shaderLabel() {
        if (!shaderSupported) {
            return "Shader: Nicht unterstützt";
        }
        if (shaderFailed) {
            return shaderEnabled ? "Shader: Aus (Fallback)" : "Shader: Aus";
        }
        return shaderEnabled ? "Shader: An" : "Shader: Aus";
    }

    private String pixelGridLabel() {
        return pixelGridEnabled ? "Pixelgrid: An" : "Pixelgrid: Aus";
    }

    private void updateSettingsLabels() {
        if (settingsLightButton != null) {
            settingsLightButton.setText(lightingLabel());
        }
        if (settingsShaderButton != null) {
            settingsShaderButton.setText(shaderLabel());
            settingsShaderButton.setEnabled(shaderSupported);
        }
        if (settingsPixelGridButton != null) {
            settingsPixelGridButton.setText(pixelGridLabel());
        }
        if (settingsRenderDebugButton != null) {
            settingsRenderDebugButton.setText(renderDebugLabel());
        }
    }

    private String renderDebugLabel() {
        return renderDebugEnabled ? "Render-Debug: An" : "Render-Debug: Aus";
    }

    private void toggleRenderDebug() {
        renderDebugEnabled = !renderDebugEnabled;
        getSharedPreferences(PREFS_NAME, MODE_PRIVATE).edit()
                .putBoolean(PREF_RENDER_DEBUG, renderDebugEnabled).apply();
        CrashReporter.breadcrumb("Render-Debug: " + (renderDebugEnabled ? "An" : "Aus"));
        if (gameView != null) {
            gameView.setRenderDebugEnabled(renderDebugEnabled);
            gameView.invalidate();
        }
        if (settingsRenderDebugButton != null) {
            settingsRenderDebugButton.setText(renderDebugLabel());
        }
    }

    private String shaderStatusLabel() {
        if (!shaderSupported) {
            return "Nicht unterstützt";
        }
        if (shaderFailed && shaderEnabled) {
            return "Fehlgeschlagen";
        }
        return shaderEnabled ? "An" : "Aus";
    }

    private String requestedGlesVersionLabel() {
        try {
            ActivityManager am = (ActivityManager) getSystemService(ACTIVITY_SERVICE);
            if (am == null) {
                return "?";
            }
            ConfigurationInfo info = am.getDeviceConfigurationInfo();
            if (info == null) {
                return "?";
            }
            int v = info.reqGlEsVersion;
            return (v >> 16) + "." + (v & 0xffff);
        } catch (Throwable t) {
            return "?";
        }
    }

    private float detectMaxRefreshHz() {
        float current = 60f;
        try {
            DisplayManager dm = (DisplayManager) getSystemService(DISPLAY_SERVICE);
            Display display = dm != null ? dm.getDisplay(Display.DEFAULT_DISPLAY) : null;
            if (display == null) {
                return current;
            }
            float rate = display.getRefreshRate();
            if (Float.isFinite(rate) && rate > 0f) {
                current = rate;
            }
            if (Build.VERSION.SDK_INT >= 23) {
                Display.Mode[] modes = display.getSupportedModes();
                if (modes != null) {
                    float max = 0f;
                    for (Display.Mode mode : modes) {
                        if (mode == null) {
                            continue;
                        }
                        float modeRate = mode.getRefreshRate();
                        if (Float.isFinite(modeRate) && modeRate > max) {
                            max = modeRate;
                        }
                    }
                    if (max > 0f) {
                        return max;
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return current;
    }

    /**
     * Fordert beim Fenster die Ziel-Bildrate an (API 23+): setzt
     * preferredRefreshRate und – falls ein Modus mit aktueller/maximaler
     * Auflösung innerhalb 1 Hz existiert – dessen preferredDisplayModeId.
     */
    private void applyFrameRateRequest(int fps) {
        try {
            WindowManager.LayoutParams lp = getWindow().getAttributes();
            lp.preferredRefreshRate = fps;
            lp.preferredDisplayModeId = findModeIdForRefresh(fps);
            getWindow().setAttributes(lp);
        } catch (Throwable ignored) {
        }
    }

    private int findModeIdForRefresh(int fps) {
        try {
            if (Build.VERSION.SDK_INT < 23) {
                return 0;
            }
            DisplayManager dm = (DisplayManager) getSystemService(DISPLAY_SERVICE);
            Display display = dm != null ? dm.getDisplay(Display.DEFAULT_DISPLAY) : null;
            if (display == null) {
                return 0;
            }
            Display.Mode[] modes = display.getSupportedModes();
            if (modes == null || modes.length == 0) {
                return 0;
            }
            Display.Mode current = display.getMode();
            int targetW = current != null ? current.getPhysicalWidth() : 0;
            int targetH = current != null ? current.getPhysicalHeight() : 0;
            if (targetW <= 0 || targetH <= 0) {
                long maxArea = -1L;
                for (Display.Mode mode : modes) {
                    if (mode == null) {
                        continue;
                    }
                    long area = (long) mode.getPhysicalWidth() * mode.getPhysicalHeight();
                    if (area > maxArea) {
                        maxArea = area;
                        targetW = mode.getPhysicalWidth();
                        targetH = mode.getPhysicalHeight();
                    }
                }
            }
            int bestId = 0;
            float bestDiff = 1.0001f;
            for (Display.Mode mode : modes) {
                if (mode == null) {
                    continue;
                }
                if (targetW > 0 && targetH > 0
                        && (mode.getPhysicalWidth() != targetW
                        || mode.getPhysicalHeight() != targetH)) {
                    continue;
                }
                float rate = mode.getRefreshRate();
                if (!Float.isFinite(rate) || rate <= 0f) {
                    continue;
                }
                float diff = Math.abs(rate - fps);
                if (diff <= 1.0f && diff < bestDiff) {
                    bestDiff = diff;
                    bestId = mode.getModeId();
                }
            }
            return bestId;
        } catch (Throwable ignored) {
            return 0;
        }
    }

    private void ensureGameManager() {
        if (gameManager != null || Build.VERSION.SDK_INT < 31) {
            return;
        }
        try {
            gameManager = getSystemService(GameManager.class);
        } catch (Throwable t) {
            gameManager = null;
        }
    }

    private int readGameMode() {
        if (Build.VERSION.SDK_INT < 31) {
            return GameModePolicy.GAME_MODE_UNSUPPORTED;
        }
        try {
            ensureGameManager();
            if (gameManager != null) {
                return ((GameManager) gameManager).getGameMode();
            }
        } catch (Throwable ignored) {
        }
        return GameModePolicy.GAME_MODE_UNSUPPORTED;
    }

    /** Liest Game Mode + Display-Ziel neu und übernimmt Änderungen live. */
    private void refreshGameMode() {
        int newDisplayTarget = TargetFps.choose(detectMaxRefreshHz());
        int newMode = readGameMode();
        int newTarget = GameModePolicy.targetFps(newMode, newDisplayTarget);
        boolean changed = newDisplayTarget != displayTargetFps
                || newMode != gameMode
                || newTarget != targetFps;
        displayTargetFps = newDisplayTarget;
        gameMode = newMode;
        if (changed) {
            targetFps = newTarget;
            if (controller != null) {
                controller.setTargetFps(targetFps);
            }
            applyFrameRateRequest(targetFps);
            if (shaderView != null) {
                shaderView.setTargetFrameRate(targetFps);
            }
            CrashReporter.breadcrumb("Game Mode: " + GameModePolicy.label(gameMode)
                    + ", Ziel " + targetFps + " Hz");
        }
        applyRenderDebugInfo();
    }

    private int currentGameStateMode() {
        if (helpOverlay != null || creditsOverlay != null || legacyOverlay != null) {
            return GameState.MODE_CONTENT;
        }
        if (screen != Screen.GAME) {
            return GameState.MODE_CONTENT;
        }
        if (pauseOpen || inventoryOpen || shopOverlay != null || mapOverlay != null
                || gameOverVisible || pausedByLifecycle) {
            return GameState.MODE_GAMEPLAY_INTERRUPTIBLE;
        }
        return GameState.MODE_GAMEPLAY_UNINTERRUPTIBLE;
    }

    /** Meldet den aktuellen Game State an GameManager (API 31+, nie werfend). */
    private void applyGameState() {
        if (Build.VERSION.SDK_INT < 31) {
            return;
        }
        try {
            ensureGameManager();
            if (gameManager == null) {
                return;
            }
            int mode = currentGameStateMode();
            boolean loading = gameStateLoading;
            if (mode == lastReportedGameStateMode
                    && loading == lastReportedGameStateLoading) {
                return;
            }
            ((GameManager) gameManager).setGameState(new GameState(loading, mode));
            lastReportedGameStateMode = mode;
            lastReportedGameStateLoading = loading;
        } catch (Throwable ignored) {
        }
    }

    private void setGameStateLoading(boolean loading) {
        if (gameStateLoading == loading) {
            return;
        }
        gameStateLoading = loading;
        applyGameState();
    }

    private boolean computeAdpfActive() {
        if (controller == null || !controller.isAdpfActive()) {
            return false;
        }
        if (isShaderActive()) {
            return shaderView != null && shaderView.isAdpfActive();
        }
        return true;
    }

    private void applyRenderDebugInfo() {
        if (gameView == null) {
            return;
        }
        RenderDebugStats stats = gameView.getRenderDebugStats();
        if (stats == null) {
            return;
        }
        boolean active = isShaderActive();
        String failReason = shaderFailed && shaderEnabled ? shaderFailureReason : "";
        stats.setTargetFps(controller != null ? controller.getTargetFps() : targetFps);
        stats.setGameMode(GameModePolicy.label(gameMode));
        adpfEnabled = computeAdpfActive();
        stats.setAdpfActive(adpfEnabled);
        stats.setShaderInfo(shaderStatusLabel(), failReason,
                requestedGlesVersionLabel());
        stats.setGlActive(active);
        if (renderDebugEnabled && !stats.hasGpuInfo()) {
            GpuInfoProbe.probeAsync(stats);
        }
    }

    private void applyShaderMode() {
        boolean active = isShaderActive();
        if (gameView != null) {
            gameView.setPixelGridEnabled(pixelGridEnabled);
            gameView.setShaderOverlayEnabled(active);
        }
        if (shaderView != null) {
            shaderView.setRenderRequestsAllowed(active);
            if (active) {
                shaderView.setVisibility(View.VISIBLE);
                shaderView.requestRender();
            } else {
                shaderView.setVisibility(View.GONE);
                if (hardwareWorldFrame != null) {
                    hardwareWorldFrame.onHidden();
                }
            }
        }
        applyRenderDebugInfo();
        updateSettingsLabels();
    }

    private void toggleShader() {
        if (!shaderSupported) {
            return;
        }
        shaderEnabled = !shaderEnabled;
        if (shaderEnabled) {
            if (shaderFailed) {
                if (hardwareWorldFrame != null) {
                    hardwareWorldFrame.retry();
                }
                if (shaderView != null) {
                    shaderView.retry();
                }
            }
            shaderFailed = false;
            shaderFailureReason = "";
        }
        getSharedPreferences(PREFS_NAME, MODE_PRIVATE).edit()
                .putBoolean(PREF_SHADER, shaderEnabled).apply();
        CrashReporter.breadcrumb("Shader: " + (shaderEnabled ? "An" : "Aus"));
        applyShaderMode();
        if (gameView != null) {
            gameView.invalidate();
        }
    }

    private void togglePixelGrid() {
        pixelGridEnabled = !pixelGridEnabled;
        getSharedPreferences(PREFS_NAME, MODE_PRIVATE).edit()
                .putBoolean(PREF_PIXELGRID, pixelGridEnabled).apply();
        CrashReporter.breadcrumb("Pixelgrid: " + (pixelGridEnabled ? "An" : "Aus"));
        applyShaderMode();
        if (gameView != null) {
            gameView.invalidate();
        }
    }

    private void showPause() {
        if (pauseOpen || inventoryOpen || shopOverlay != null || mapOverlay != null
                || screen != Screen.GAME || gameOverVisible) {
            return;
        }
        pauseOpen = true;
        controller.pauseGame();
        gameView.cancelTouches();
        gameView.setWaypointGuideVisible(false);
        clearKeyboardDirection();
        if (pauseOverlay == null) {
            pauseOverlay = buildPauseOverlay();
        }
        refreshLoadButtons();
        root.addView(pauseOverlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        applyGameState();
        updateCrashState();
    }

    private void removePauseOverlay() {
        closeSettings();
        if (pauseOverlay != null && pauseOverlay.getParent() != null) {
            root.removeView(pauseOverlay);
        }
        pauseOpen = false;
        applyGameState();
        if (screen == Screen.GAME) {
            updateCrashState();
        }
    }

    private void hidePauseAndResume() {
        removePauseOverlay();
        gameView.setWaypointGuideVisible(true);
        controller.resumeGame();
        gameView.requestFocus();
    }

    private void goToMainMenuFromPause() {
        clearResumableSession();
        removePauseOverlay();
        controller.pauseGame();
        clearKeyboardDirection();
        showMenu();
    }

    @Override
    public void onVictory() {
        if (screen != Screen.GAME || gameOverVisible || victoryDialog != null) {
            return;
        }
        controller.pauseGame();
        gameView.cancelTouches();
        clearKeyboardDirection();
        victoryDialog = new AlertDialog.Builder(this)
                .setTitle("Sieg!")
                .setMessage("Der Gefallene Wächter ist besiegt. Das Gefängnis liegt hinter dir.\n\n"
                        + "Im Endlosmodus geht es tiefer hinab, und die Bosse kehren stärker zurück."
                        + legacySummary())
                .setCancelable(false)
                .setPositiveButton("Weiterspielen", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        acknowledgeVictory();
                        controller.resumeGame();
                    }
                })
                .setNegativeButton("Hauptmenü", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        acknowledgeVictory();
                        showMenu();
                    }
                })
                .show();
    }

    private void acknowledgeVictory() {
        victoryDialog = null;
        controller.acknowledgeVictory();
    }

    private void showGameOver(int lvl, int coins) {
        // Ein beendeter Lauf darf keinen älteren lebendigen Hintergrundstand wiederbeleben.
        clearResumableSession();
        controller.pauseGame();
        gameView.cancelTouches();
        gameView.clearAnimations();
        gameView.setWaypointGuideVisible(false);
        clearKeyboardDirection();
        closeInventoryIfOpen();
        removePauseOverlay();
        if (gameOverOverlay == null) {
            gameOverOverlay = buildGameOverOverlay();
        }
        gameOverScore.setText("Du hast es bis in das " + lvl
                + ". Dungeonlevel geschafft und dabei " + coins + " Münzen gesammelt!"
                + legacySummary());
        gameOverVisible = true;
        root.addView(gameOverOverlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        applyGameState();
        updateCrashState();
    }

    private void hideGameOver() {
        if (gameOverOverlay != null && gameOverOverlay.getParent() != null) {
            root.removeView(gameOverOverlay);
        }
        gameOverVisible = false;
        applyGameState();
        if (screen == Screen.GAME) {
            updateCrashState();
        }
    }

    private void markResumableSession(int state) {
        boolean committed = getSharedPreferences(PREFS_NAME, MODE_PRIVATE).edit()
                .putBoolean(PREF_RESUME_ACTIVE, true)
                .putInt(PREF_RESUME_STATE, state)
                .commit();
        if (!committed) {
            android.util.Log.w("ForsakenPrison", "Sitzungsmarker konnte nicht gespeichert werden");
        }
    }

    private void clearResumableSession() {
        boolean committed = getSharedPreferences(PREFS_NAME, MODE_PRIVATE).edit()
                .remove(PREF_RESUME_ACTIVE)
                .remove(PREF_RESUME_STATE)
                .commit();
        if (!committed) {
            android.util.Log.w("ForsakenPrison", "Sitzungsmarker konnte nicht gelöscht werden");
        }
    }

    private void exitApp() {
        explicitExit = true;
        clearKeyboardDirection();
        controller.pauseGame();
        clearResumableSession();
        finish();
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
        setGameStateLoading(true);
        CrashReporter.breadcrumb("Speichern (Pause)");
        controller.saveAsync(new GameController.IoCallback() {
            @Override
            public void onSuccess() {
                setGameStateLoading(false);
                Toast.makeText(MainActivity.this, "Spiel gespeichert", Toast.LENGTH_SHORT).show();
                refreshLoadButtons();
            }

            @Override
            public void onError(String message) {
                setGameStateLoading(false);
                Toast.makeText(MainActivity.this, "Speichern fehlgeschlagen: " + message,
                        Toast.LENGTH_LONG).show();
            }
        });
    }

    private void loadFromPause() {
        setGameStateLoading(true);
        CrashReporter.breadcrumb("Laden (Pause)");
        controller.loadAsync(new GameController.IoCallback() {
            @Override
            public void onSuccess() {
                setGameStateLoading(false);
                closeInventoryIfOpen();
                removePauseOverlay();
                gameView.clearAnimations();
                gameView.setWaypointGuideVisible(true);
                applyLightingPreference();
                controller.resumeGame();
                gameView.requestFocus();
            }

            @Override
            public void onError(String message) {
                setGameStateLoading(false);
                Toast.makeText(MainActivity.this, "Laden fehlgeschlagen: " + message,
                        Toast.LENGTH_LONG).show();
            }
        });
    }

    private void loadFromMenu() {
        setGameStateLoading(true);
        CrashReporter.breadcrumb("Laden (Menü)");
        controller.loadAsync(new GameController.IoCallback() {
            @Override
            public void onSuccess() {
                setGameStateLoading(false);
                hasStartedGame = true;
                closeInventoryIfOpen();
                showGame();
                controller.resumeGame();
            }

            @Override
            public void onError(String message) {
                setGameStateLoading(false);
                Toast.makeText(MainActivity.this, "Laden fehlgeschlagen: " + message,
                        Toast.LENGTH_LONG).show();
                refreshLoadButtons();
            }
        });
    }

    private void quickSave() {
        setGameStateLoading(true);
        CrashReporter.breadcrumb("Speichern (Schnell)");
        controller.saveAsync(new GameController.IoCallback() {
            @Override
            public void onSuccess() {
                setGameStateLoading(false);
                Toast.makeText(MainActivity.this, "Spiel gespeichert", Toast.LENGTH_SHORT).show();
                refreshLoadButtons();
            }

            @Override
            public void onError(String message) {
                setGameStateLoading(false);
                Toast.makeText(MainActivity.this, "Speichern fehlgeschlagen: " + message,
                        Toast.LENGTH_LONG).show();
            }
        });
    }

    private void quickLoad() {
        setGameStateLoading(true);
        CrashReporter.breadcrumb("Laden (Schnell)");
        controller.loadAsync(new GameController.IoCallback() {
            @Override
            public void onSuccess() {
                setGameStateLoading(false);
                closeInventoryIfOpen();
                gameView.clearAnimations();
                gameView.setWaypointGuideVisible(true);
                applyLightingPreference();
                controller.resumeGame();
                Toast.makeText(MainActivity.this, "Spielstand geladen", Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onError(String message) {
                setGameStateLoading(false);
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
        if (screen == Screen.GAME && !pauseOpen && !inventoryOpen && shopOverlay == null
                && mapOverlay == null && !gameOverVisible) {
            showPause();
        }
    }

    @Override
    public void onMapRequested() {
        showMap();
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
            if (settingsOverlay != null) {
                if (keyCode == KeyEvent.KEYCODE_ESCAPE) {
                    if (action == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
                        closeSettings();
                    }
                    return true;
                }
                return super.dispatchKeyEvent(event);
            }
            if (shopOverlay != null) {
                if (action == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0
                        && (keyCode == KeyEvent.KEYCODE_E || keyCode == KeyEvent.KEYCODE_ESCAPE
                        || keyCode == KeyEvent.KEYCODE_BACK)) {
                    closeShopAndResume();
                }
                return true;
            }
            if (mapOverlay != null) {
                if (action == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0
                        && (keyCode == (skillTreeOpen ? KeyEvent.KEYCODE_K : KeyEvent.KEYCODE_M)
                        || keyCode == KeyEvent.KEYCODE_ESCAPE
                        || keyCode == KeyEvent.KEYCODE_BACK)) {
                    closeMapAndResume();
                }
                return true;
            }
            if (keyCode == KeyEvent.KEYCODE_M) {
                if (action == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
                    showMap();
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
                    case KeyEvent.KEYCODE_F:
                        controller.slash();
                        return true;
                    case KeyEvent.KEYCODE_E:
                        Merchant merchant = controller.action();
                        if (merchant != null) {
                            onShopRequested(merchant);
                        }
                        return true;
                    case KeyEvent.KEYCODE_R:
                        controller.usePotion();
                        return true;
                    case KeyEvent.KEYCODE_SHIFT_LEFT:
                    case KeyEvent.KEYCODE_SHIFT_RIGHT:
                        controller.dodge();
                        return true;
                    case KeyEvent.KEYCODE_1:
                        controller.useSkill(Skill.WIRBELSCHLAG);
                        return true;
                    case KeyEvent.KEYCODE_2:
                        controller.useSkill(Skill.PFEILHAGEL);
                        return true;
                    case KeyEvent.KEYCODE_3:
                        controller.useSkill(Skill.BARRIERE);
                        return true;
                    case KeyEvent.KEYCODE_4:
                        controller.useSkill(Skill.FAECHERSCHUSS);
                        return true;
                    case KeyEvent.KEYCODE_K:
                        onSkillsRequested();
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
    protected void onSaveInstanceState(Bundle outState) {
        boolean resumableGame = screen == Screen.GAME && !gameOverVisible && !explicitExit;
        outState.putBoolean(STATE_RESUME_ACTIVE, resumableGame);
        // Ein offener Laden kehrt als Pause zurück.
        outState.putInt(STATE_RESUME_STATE, SessionResumePolicy.backgroundState(
                pauseOpen || shopOverlay != null || skillTreeOpen, inventoryOpen,
                    mapOverlay != null && !skillTreeOpen));
        outState.putBoolean(STATE_STORY_VISIBLE, screen == Screen.STORY);
        outState.putBoolean(STATE_HAS_STARTED_GAME, hasStartedGame);
        super.onSaveInstanceState(outState);
    }

    @Override
    protected void onPause() {
        resumed = false;
        gameModeHandler.removeCallbacks(gameModePoll);
        if (shaderView != null) {
            shaderView.onPause();
        }
        if (soundPlayer != null) {
            soundPlayer.pause();
        }
        if (screen == Screen.GAME && !pauseOpen && !inventoryOpen && shopOverlay == null
                && mapOverlay == null && !gameOverVisible) {
            controller.pauseGame();
            pausedByLifecycle = true;
            gameView.cancelTouches();
            gameView.clearAnimations();
            clearKeyboardDirection();
        }
        applyGameState();
        if (!explicitExit && controller != null && BackgroundSavePolicy.shouldSaveOnPause(
                screen == Screen.GAME, gameOverVisible, controller.isGameOver())) {
            int resumeState = SessionResumePolicy.backgroundState(
                    pauseOpen || shopOverlay != null || skillTreeOpen, inventoryOpen,
                    mapOverlay != null && !skillTreeOpen);
            if (controller.saveForBackground()) {
                // commit(), nicht apply(): Marker und Spielstand liegen vor super.onPause fest.
                markResumableSession(resumeState);
            }
        }
        super.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        resumed = true;
        if (shaderView != null) {
            shaderView.onResume();
        }
        if (soundPlayer != null) {
            soundPlayer.resume();
        }
        lastReportedGameStateMode = -1;
        refreshGameMode();
        applyFrameRateRequest(targetFps);
        if (shaderView != null) {
            shaderView.setTargetFrameRate(targetFps);
        }
        applyLightingPreference();
        applyShaderMode();
        applyGameState();
        hideSystemUi();
        gameModeHandler.removeCallbacks(gameModePoll);
        gameModeHandler.postDelayed(gameModePoll, 1000L);
        if (pausedByLifecycle && screen == Screen.GAME && !pauseOpen && !inventoryOpen
                && shopOverlay == null && mapOverlay == null && !gameOverVisible
                && victoryDialog == null) {
            controller.resumeGame();
            pausedByLifecycle = false;
            applyGameState();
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
        resumed = false;
        gameModeHandler.removeCallbacks(gameModePoll);
        if (gameView != null) {
            gameView.setShaderFrameSource(null);
        }
        if (hardwareWorldFrame != null) {
            hardwareWorldFrame.setFailureListener(null);
            hardwareWorldFrame.setRequestRenderCallback(null);
            hardwareWorldFrame.release();
            hardwareWorldFrame = null;
        }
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
        if (devOverlay != null) {
            closeDev();
            return;
        }
        if (settingsOverlay != null) {
            closeSettings();
            return;
        }
        if (shopOverlay != null) {
            closeShopAndResume();
            return;
        }
        if (mapOverlay != null) {
            closeMapAndResume();
            return;
        }
        if (inventoryOpen) {
            if (inventorySelected != null || inventoryStatsOpen) {
                showBackpack();
            } else {
                closeInventoryAndResume();
            }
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
        if (legacyOverlay != null) {
            closeLegacy();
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
        exitApp();
    }

    /** Randlos auch unter dem Kamera-Cutout; Systemleisten ausgeblendet. */
    @SuppressWarnings("deprecation")
    private void hideSystemUi() {
        Window window = getWindow();
        if (Build.VERSION.SDK_INT >= 28) {
            WindowManager.LayoutParams lp = window.getAttributes();
            int mode = Build.VERSION.SDK_INT >= 30
                    ? WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                    : WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            if (lp.layoutInDisplayCutoutMode != mode) {
                lp.layoutInDisplayCutoutMode = mode;
                window.setAttributes(lp);
            }
        }
        View decor = window.getDecorView();
        if (Build.VERSION.SDK_INT >= 30) {
            window.setDecorFitsSystemWindows(false);
            WindowInsetsController insetsController = decor.getWindowInsetsController();
            if (insetsController != null) {
                insetsController.setSystemBarsBehavior(
                        WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                insetsController.hide(WindowInsets.Type.systemBars());
            }
        }
        decor.setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                        | View.SYSTEM_UI_FLAG_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);
    }
}
