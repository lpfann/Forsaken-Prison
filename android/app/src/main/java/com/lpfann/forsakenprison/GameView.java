package com.lpfann.forsakenprison;

import android.content.Context;
import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.PorterDuffXfermode;
import android.graphics.Region;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.hardware.display.DisplayManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.TextPaint;
import android.text.TextUtils;
import android.util.DisplayMetrics;
import android.view.Display;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.accessibility.AccessibilityNodeProvider;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import Spiel.model.Biome;
import Spiel.model.Terrain;
import Spiel.View.Observer;
import Spiel.model.MainModel;
import Spiel.model.RGB;
import Spiel.model.Vision;
import Spiel.model.Entities.Monster;
import Spiel.model.Entities.Arrow;
import Spiel.model.Entities.PlayerArrow;
import Spiel.model.Entities.Boss;
import Spiel.model.Entities.Chest;
import Spiel.model.Entities.Explosion;
import Spiel.model.Entities.Corpse;
import Spiel.model.Entities.Door;
import Spiel.model.Entities.Effect;
import Spiel.model.Skill;
import Spiel.model.Entities.Merchant;
import Spiel.model.Room;
import Spiel.model.Entities.NPC;
import Spiel.model.Entities.Player;
import Spiel.model.Entities.Items.Armor.Armor;
import Spiel.model.Entities.Items.Armor.Armor.Armortype;

/**
 * Native Android-Renderer (Port von Fieldpainter + Statspanel) samt
 * Touch-Steuerung und HUD.
 */
public final class GameView extends View implements Observer {

    public interface Listener {
        void onGameOver(int lvl, int coins);

        /** Der Boss der 15. Ebene ist gefallen. */
        void onVictory();

        void onMenuRequested();

        void onInventoryRequested();

        void onMapRequested();

        void onSkillsRequested();

        void onShopRequested(Merchant merchant);
    }

    private static final int FIELDSIZE = ViewportMath.FIELDSIZE;
    private static final long MESSAGE_TTL_MS = 6000L;
    private static final long MESSAGE_FADE_MS = 1000L;
    private static final long HOLD_REPEAT_INTERVAL_MS = 80L;
    private static final int LIGHTMAP_H = ViewportMath.LIGHTMAP_HEIGHT;
    // Dunkler Dungeon-Void statt UI-Grau an Kartenrändern.
    private static final int VOID_COLOR = 0xFF06080E;
    private static final int LIGHT_MASK_SIZE = 192;
    private static final int MAX_TORCH_MASKS = 32;
    private static final int MAX_PLAYER_MASKS = 64;
    private static final int MAX_PENDING_TORCH_MASKS = 12;
    private static final int MAX_PENDING_PLAYER_MASKS = 1;
    private static final float PLAYER_LIGHT_RADIUS_TILES = 5.0f;
    private static final float PLAYER_CONE_RADIUS_TILES = HeroLightCone.DEFAULT_RADIUS_TILES;
    private static final float PLAYER_CONE_HALF_ANGLE_DEG = HeroLightCone.DEFAULT_HALF_ANGLE_DEG;
    private static final float PLAYER_CONE_STRENGTH = HeroLightCone.DEFAULT_STRENGTH;
    private static final float TORCH_LIGHT_RADIUS_TILES = 4.2f;
    // Gerichtete Fallback-Masken decken wie die gecachte Spielermaske den
    // vollen Lichtradius (7 Tiles) ab, nicht nur das 5,0-Tile-Basislicht.
    private static final float PLAYER_FALLBACK_RADIUS_TILES = PLAYER_CONE_RADIUS_TILES;
    private static final int PLAYER_LIGHT_COLOR = 0xFFE4EAFF;
    private static final int TORCH_LIGHT_COLOR = 0xFFFFC07A;
    // Feste Schatten: fast volle Blockade, Penumbra-Blur hält die Kante weich.
    private static final double PLAYER_OCCLUSION_STRENGTH = 0.91;
    private static final double TORCH_OCCLUSION_STRENGTH = 0.95;
    // Ruhige Lichtausgabe: keine Flacker-/Pulsmodulation der Masken.
    private static final float TORCH_OVERLAY_INTENSITY = 1f;
    // Additive Lichtschicht (Skalierung der Maskenfarbe pro Draw).
    private static final float TORCH_ADD_ALPHA = 60f;
    private static final float PLAYER_ADD_ALPHA = 44f;
    // Haengengebliebene Masken-Anfragen (verlorenes Worker-Ergebnis) werden
    // nach diesem Timeout verworfen und beim naechsten Draw neu gestellt.
    private static final long MASK_PENDING_TIMEOUT_MS = 2000L;
    // Additiver Kern-Glow direkt an der Flamme.
    private static final float TORCH_CORE_GLOW_RADIUS_TILES = 1.1f;
    private static final float TORCH_CORE_GLOW_ALPHA = 68f;
    // Asset-Kontrast/Sättigung (einmalig als ColorMatrix auf Basiskacheln/Sprites).
    private static final float ASSET_CONTRAST = 1.14f;
    private static final float ASSET_SATURATION = 1.08f;
    private static final float ASSET_BRIGHTNESS = 4f;
    // Dungeon-Props werden gedimmt, entsättigt und halbtransparent in den
    // Hintergrund-Cache gemalt (wie feste Deko, nicht wie aufhebbare Items).
    private static final float PROP_SATURATION = 0.50f;
    private static final float PROP_BRIGHTNESS = 0.70f;
    private static final float PROP_RED_TINT = 0.96f;
    private static final float PROP_GREEN_TINT = 0.99f;
    private static final float PROP_BLUE_TINT = 1.04f;
    private static final int FLOOR_PROP_ALPHA = 150;
    private static final int WALL_PROP_ALPHA = 134;
    // UNSEEN bleibt deckend schwarz; die 1-Pixel-Maske wird weich skaliert.
    private static final int FOG_COLOR = FogRenderPolicy.UNSEEN_COLOR;
    // Weiche Sichtkante: Streifen (Weltpixel) nur auf der sichtbaren Seite der
    // Schattenkanten, übereinander gelegt ergibt das einen Verlauf.
    private static final float[] SOFT_EDGE_WIDTHS = {6f, 3.5f, 1.5f};
    private static final int SOFT_EDGE_COLOR = 0x3206080E;
    private static final int MAX_SOFT_EDGES = 512;
    // Post-FX (nur bei aktiver Beleuchtung).
    private static final int VIGNETTE_CENTER_COLOR = 0x00000000;
    private static final int VIGNETTE_EDGE_COLOR = 0x50000008;
    private static final float VIGNETTE_INNER_STOP = 0.55f;
    private static final int LOW_HP_EDGE_COLOR = 0xFFFF2018;
    private static final float LOW_HP_THRESHOLD = 0.35f;
    private static final int LOW_HP_ALPHA_MIN = 28;
    private static final int LOW_HP_ALPHA_MAX = 104;
    private static final int GRAIN_SIZE = 96;
    private static final int GRAIN_ALPHA = 8;
    private static final long GRAIN_SHIFT_MS = 90L;
    private static final long GRAIN_SEED = 0x5EED1234L;

    private static final int ANIM_CHEST_OPEN = 0;
    private static final int ANIM_DOOR_OPEN = 1;
    private static final int ANIM_HEAL = 2;
    private static final int ANIM_DEATH_PUFF = 3;
    private static final int ANIM_LEVEL_UP = 4;
    private static final int ANIM_SLASH = 5;
    private static final int MAX_ANIM_EVENTS = 48;

    private static final Skill[] ACTIVE_SKILLS = {
            Skill.WIRBELSCHLAG, Skill.PFEILHAGEL, Skill.BARRIERE, Skill.FAECHERSCHUSS};

    private final GameController controller;
    private final AssetManager assets;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private Listener listener;
    private volatile boolean holdRepeatScheduled = false;
    private final Runnable holdRepeat = new Runnable() {
        @Override
        public void run() {
            holdRepeatScheduled = false;
            boolean attack = touch.isButtonPressed(TouchControlsState.Action.ATTACK);
            boolean shoot = touch.isButtonPressed(TouchControlsState.Action.SHOOT);
            if (!attack && !shoot) {
                return;
            }
            if (attack) {
                controller.attack();
            }
            if (shoot) {
                controller.shootBow();
            }
            scheduleHoldRepeat();
        }
    };

    // Sprites
    private Bitmap[][] playerimage;
    private Bitmap[][] playerattackingimage;
    private Bitmap[][] skelettimage;
    private Bitmap[][] skelettattackingimage;
    private Bitmap[][] monkimage;
    private Bitmap[][] monkattackingimage;
    private Bitmap[] orkimage;
    private Bitmap[] trollimage;
    private Bitmap[] chestimage;
    private Bitmap[] doorimage;
    private Bitmap[] bloodimage;
    private Bitmap groundimage;
    private Bitmap wallimage;
    private Bitmap keyimage;
    private Bitmap heartimage;
    private Bitmap coinimage;
    private Bitmap[] knightimage;
    private Bitmap[] stairsimage;
    private Bitmap[] torchimage;
    private Bitmap[][] propsimage;

    private Bitmap contactShadowBitmap;
    private Bitmap[] corpseBitmaps;
    private final Paint shadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);

    // Dynamische Beleuchtung
    private boolean lightingEnabled = true;
    private List<int[]> torchTiles = Collections.emptyList();
    private Bitmap lightBitmap;
    private Canvas lightCanvas;
    private final WorldLightingState.Buffer lightingBuffer = new WorldLightingState.Buffer();
    private Bitmap torchGlowBitmap;
    private Bitmap goldGlowBitmap;
    private Bitmap heartGlowBitmap;
    private Bitmap smokeBitmap;
    private Bitmap mistBitmap;
    private Bitmap dustPuffBitmap;
    private final Paint lightPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint maskPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint addPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint addFxPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint softPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint fogPaint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Paint haloPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint haloRingPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final android.util.SparseArray<RadialGradient> haloShaders =
            new android.util.SparseArray<>();
    private final Paint keyHudPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    /** Erkundungsgedächtnis des aktuellen Frames (nur Render-Thread). */
    private boolean[][] frameUnseen;
    private final Paint rememberedPaint = new Paint();
    private final PorterDuffXfermode dstOut = new PorterDuffXfermode(PorterDuff.Mode.DST_OUT);
    private final PorterDuffXfermode addMode = new PorterDuffXfermode(PorterDuff.Mode.ADD);
    private final RectF lightDstRect = new RectF();
    private final RectF fogDstRect = new RectF();

    // Laufstaub (Ringpuffer, feste Größe, keine Allokation pro Frame).
    private final float[] footstepDustX = new float[Atmosphere.MAX_FOOTSTEP_PUFFS];
    private final float[] footstepDustY = new float[Atmosphere.MAX_FOOTSTEP_PUFFS];
    private final long[] footstepDustStart = new long[Atmosphere.MAX_FOOTSTEP_PUFFS];
    private int footstepDustHead = 0;
    private int footstepDustCount = 0;
    private float lastFootX = -1f;
    private float lastFootY = -1f;

    // Gecachte schattenwerfende Lichtmasken (nur UI-Thread).
    private final LinkedHashMap<Long, Bitmap> torchMaskCache =
            new LinkedHashMap<>(MAX_TORCH_MASKS, 0.75f, true);
    private final LinkedHashMap<Long, PlayerMask> playerMaskCache =
            new LinkedHashMap<>(MAX_PLAYER_MASKS, 0.75f, true);
    private final LightMaskPending torchMaskPending =
            new LightMaskPending(MAX_PENDING_TORCH_MASKS);
    private final LightMaskPending playerMaskPending =
            new LightMaskPending(MAX_PENDING_PLAYER_MASKS);
    /** Spielermaske samt quantisiertem Ursprung, für den sie berechnet wurde. */
    private static final class PlayerMask {
        final Bitmap bitmap;
        final int subX;
        final int subY;

        PlayerMask(Bitmap bitmap, int subX, int subY) {
            this.bitmap = bitmap;
            this.subX = subX;
            this.subY = subY;
        }
    }

    // Letzte echte Maske je Blickrichtung (Ersatz bei Cache-Miss).
    private final PlayerMask[] lastPlayerMasks = new PlayerMask[4];
    // Weltposition der zuletzt von getPlayerMask gelieferten Maske.
    private float playerMaskWorldX;
    private float playerMaskWorldY;
    private Bitmap torchFallbackMask;
    // Vier sofort verfuegbare gerichtete Fallback-Masken (Index via
    // LightMaskKey.dirIndex: UP, LEFT, DOWN, RIGHT).
    private final Bitmap[] playerFallbackMasks = new Bitmap[4];
    private ExecutorService maskExecutor;
    private boolean maskDetached = false;
    private int maskEpoch = 0;
    private char[][] maskMapSnapshot;
    private long occluderSignature = Long.MIN_VALUE;

    // Screen-Post-FX (nur UI-Thread).
    private Paint vignettePaint;
    private Paint lowHpPaint;
    private final Paint grainPaint = new Paint();
    private BitmapShader grainShader;
    private final Matrix grainMatrix = new Matrix();
    private long lastGrainBucket = Long.MIN_VALUE;
    private int postFxW = -1;
    private int postFxH = -1;

    // Visuelle Animationen (rein aus Snapshots abgeleitet)
    private final Object animLock = new Object();
    private final List<AnimEvent> animEvents = new ArrayList<>();
    private final List<AnimEvent> frameAnims = new ArrayList<>();
    private Map<NPC, Boolean> prevFlags = new IdentityHashMap<>();
    private Map<NPC, int[]> prevMonsters = new IdentityHashMap<>();
    private Map<Effect, int[]> prevLevelUpEffects = new IdentityHashMap<>();
    private int prevPlayerHp = -1;
    private final Paint fxPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private Bitmap heartIcon;
    private Bitmap daggerIcon;
    private Bitmap shieldIcon;

    // Caches
    private Bitmap dungeonBitmap;
    private Bitmap rememberedDungeonBitmap;
    private Bitmap fogBitmap;
    // Pixelgenaue Sicht (nur UI-Thread). Neu berechnet, wenn sich Heldenpixel,
    // Verdecker oder Nebel ändern; alle Puffer werden wiederverwendet.
    private final VisibilityPolygon viewPolygon = new VisibilityPolygon();
    /** viewPolygon, solange gültig, sonst {@code null}. */
    private VisibilityPolygon view;
    /** Sichtbare Wand-/Türzellen ({@code y * Breite + x}). */
    private boolean[] litWalls = new boolean[0];
    private int litWallsWidth;
    /** Voll sichtbare Rechtecke: Wände/Türen und die Heldenbox. */
    private final Path solidPath = new Path();
    /** solidPath vereinigt mit dem Polygon; invers gefüllt = verdeckter Bereich. */
    private final Path hiddenPath = new Path();
    private final float[][] softEdges = new float[SOFT_EDGE_WIDTHS.length][4 * MAX_SOFT_EDGES];
    private int softEdgeValues;
    private final Paint softEdgePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int viewHeroX;
    private int viewHeroY;
    private long viewSignature;
    private int viewFogGeneration;
    private int viewDungeonGeneration;
    private int cachedMapW = -1;
    private int cachedMapH = -1;

    // Snapshots vom Game-Loop-Thread
    private final Object snapshotLock = new Object();
    private char[][] map;
    private boolean[][] fogofwar;
    private boolean[][] unseenFogofwar;
    private int dungeonGeneration = 0;
    private int fogGeneration = 0;
    /** Raumthemen des aktuellen Levels; wird nur beim Levelwechsel ersetzt. */
    private volatile RoomThemes.Theme[][] roomThemes;
    private volatile int themeLevel = 1;
    private volatile Biome biome = Biome.KERKER;
    /** Gefahren der Ebene (Kopie) und Stachelplätze als {x, y}. */
    private volatile char[][] terrainSnap = new char[0][];
    private volatile List<int[]> spikeTiles = Collections.emptyList();
    private volatile double hazardClock;
    private volatile long bannerStart = -1;
    private volatile String bannerTitle = "";
    private volatile String bannerHint = "";
    private static final long BANNER_MS = 3200L;
    private Bitmap spikeWarnTile;
    private Bitmap spikeUpTile;
    private final Paint bannerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private Object themeToken;
    private int cachedDungeonGeneration = -1;
    private int cachedFogGeneration = -1;
    private volatile List<EntitySnap> entitySnaps = Collections.emptyList();
    private volatile List<EffectSnap> effectSnaps = Collections.emptyList();
    private volatile PlayerSnap playerSnap;
    /** Debug-Build: DEV-Marke für Entwickler-Läufe. */
    private volatile boolean devBuild;

    void setDevBuild(boolean devBuild) {
        this.devBuild = devBuild;
    }
    private volatile int animCounter = 0;
    private volatile boolean gameoverNotified = false;
    private volatile boolean victoryNotified = false;
    private Bitmap[] bossChestImage;
    private Bitmap[][] bossImages;
    private final Paint[] elitePaints = new Paint[Monster.Trait.values().length];
    private double animationDelay = 0;

    // Viewport (dynamisch, randlos; pro View-Größe gecacht)
    private int viewportx;
    private int viewporty;
    private int viewportContentW = -1;
    private int viewportContentH = -1;
    private float viewportScale = 1f;
    private float worldW = 640f;
    private float worldH = ViewportMath.WORLD_HEIGHT;

    // Optionale GPU-Pixel-Pipeline: HWUI-RenderNode-Welt + transparentes HUD.
    private HardwareWorldFrame shaderFrame;
    private boolean shaderOverlayEnabled = false;
    private boolean pixelGridEnabled = true;

    // Paint & Layout
    private final Paint spritePaint = new Paint();
    private final Paint armorFillPaint = new Paint();
    private final Paint armorOutlinePaint = new Paint();
    private Paint armorShieldShadowPaint;
    private Paint[] armorShieldPaints;
    private final Paint tileContrastPaint = new Paint();
    private final Paint spriteContrastPaint = new Paint();
    private final Paint propsPaint = new Paint();
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint hudTextPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint logTextPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final Paint controlFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint controlStrokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint arrowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint hudBgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint hudBorderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint hudIconPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint hudBarTrackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint hudBarFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint hudBarHighlightPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint logBgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF spriteDst = new RectF();
    private final Rect tileDst = new Rect();
    private final RectF tempRect = new RectF();
    private final Path arrowPath = new Path();
    private final StringBuilder hudSb = new StringBuilder(40);
    private float density = 2f;
    private int safeLeft = 0, safeRight = 0, safeTop = 0, safeBottom = 0;

    private float[][] cutoutRects = new float[0][];
    private float[] cornerRadii = new float[4];
    private float[][] hudLayoutCutouts;
    private float[] hudLayoutCorners;
    // Gecachtes HUD-Layout (nur neu berechnet bei Größe/Inset-Änderung).
    private HudLayout hudLayout;
    private int hudLayoutW = -1;
    private int hudLayoutH = -1;
    private float hudLayoutDensity = -1f;
    private float hudLayoutTopRightLeft = -1f;

    private final TouchControlsState touch = new TouchControlsState();
    private final ButtonIcons buttonIcons = new ButtonIcons();
    private final ButtonAccessibility accessibility = new ButtonAccessibility(this, touch);
    private final XpBarAnimator xpAnimator = new XpBarAnimator();
    private final Paint xpPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    // Kompass-Wegweiser: gehört dem Controller, der seine Zeit mit speichert.
    private final WaypointGuide waypointGuide;
    private final WaypointGuide.RenderState waypointRenderState = new WaypointGuide.RenderState();
    private final Paint waypointIconPaint = new Paint();
    private boolean waypointGuideVisible = true;

    // Render-Debug-Overlay (nur aktiv, wenn im Pausenmenü eingeschaltet).
    private static final long DEBUG_REFRESH_MS = 250L;
    private static final long DEBUG_LOG_INTERVAL_MS = 4000L;
    private final RenderDebugStats debugStats = new RenderDebugStats();
    private boolean renderDebugEnabled = false;
    private long lastDebugRefreshMs = -1L;
    private long lastDebugLogMs = -1L;
    private List<String> debugLines = Collections.emptyList();
    private final Paint debugPanelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint debugBorderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint debugTextPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);

    public GameView(Context context, GameController controller) {
        super(context);
        this.controller = controller;
        this.waypointGuide = controller.getWaypointGuide();
        this.assets = context.getAssets();
        this.density = context.getResources().getDisplayMetrics().density;
        captureDeviceInfo(context);
        debugStats.setTargetFps(controller != null ? controller.getTargetFps() : TargetFps.HZ_60);
        debugPanelPaint.setColor(0xCC0A0C14);
        debugPanelPaint.setStyle(Paint.Style.FILL);
        debugBorderPaint.setColor(0x55FFFFFF);
        debugBorderPaint.setStyle(Paint.Style.STROKE);
        debugTextPaint.setColor(0xFFE6EEF5);
        debugTextPaint.setTypeface(Typeface.MONOSPACE);
        debugTextPaint.setTextSize(10f * density);
        setFocusable(true);
        setFocusableInTouchMode(true);
        setBackgroundColor(VOID_COLOR);

        spritePaint.setFilterBitmap(false);
        spritePaint.setAntiAlias(false);
        spritePaint.setDither(false);
        armorFillPaint.setStyle(Paint.Style.FILL);
        armorFillPaint.setAntiAlias(false);
        armorFillPaint.setDither(false);
        armorOutlinePaint.setStyle(Paint.Style.FILL);
        armorOutlinePaint.setAntiAlias(false);
        armorOutlinePaint.setDither(false);
        armorOutlinePaint.setColor(0xCC140F0B);
        armorShieldShadowPaint = new Paint();
        armorShieldShadowPaint.setFilterBitmap(false);
        armorShieldShadowPaint.setAntiAlias(false);
        armorShieldShadowPaint.setColorFilter(new PorterDuffColorFilter(
                0xCC140F0B, PorterDuff.Mode.SRC_IN));
        armorShieldPaints = new Paint[ArmorVisual.MAX_TIER + 1];
        for (int tier = 1; tier <= ArmorVisual.MAX_TIER; tier++) {
            Paint p = new Paint();
            p.setFilterBitmap(false);
            p.setAntiAlias(false);
            p.setDither(false);
            p.setColorFilter(new PorterDuffColorFilter(
                    ArmorVisual.shieldTint(tier), PorterDuff.Mode.MULTIPLY));
            armorShieldPaints[tier] = p;
        }
        ColorMatrixColorFilter contrastFilter = new ColorMatrixColorFilter(buildContrastMatrix());
        tileContrastPaint.setFilterBitmap(false);
        tileContrastPaint.setAntiAlias(false);
        tileContrastPaint.setDither(false);
        tileContrastPaint.setColorFilter(contrastFilter);
        spriteContrastPaint.setFilterBitmap(false);
        spriteContrastPaint.setAntiAlias(false);
        spriteContrastPaint.setDither(false);
        spriteContrastPaint.setColorFilter(contrastFilter);
        propsPaint.setFilterBitmap(false);
        propsPaint.setAntiAlias(false);
        propsPaint.setDither(false);
        propsPaint.setColorFilter(new ColorMatrixColorFilter(buildPropsMatrix()));
        ColorMatrix rememberedMatrix = new ColorMatrix();
        softEdgePaint.setStyle(Paint.Style.STROKE);
        softEdgePaint.setColor(SOFT_EDGE_COLOR);
        rememberedMatrix.setScale(FogRenderPolicy.REMEMBERED_RED_SCALE,
                FogRenderPolicy.REMEMBERED_GREEN_SCALE,
                FogRenderPolicy.REMEMBERED_BLUE_SCALE, 1f);
        rememberedPaint.setColorFilter(new ColorMatrixColorFilter(rememberedMatrix));
        rememberedPaint.setFilterBitmap(false);
        rememberedPaint.setAntiAlias(false);
        rememberedPaint.setDither(false);
        textPaint.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        textPaint.setColor(Color.WHITE);
        hudTextPaint.setColor(Color.WHITE);
        hudTextPaint.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD));
        logTextPaint.setColor(Color.WHITE);
        logTextPaint.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD));
        hudBgPaint.setColor(UiStyle.PANEL_HUD);
        hudBorderPaint.setStyle(Paint.Style.STROKE);
        hudBorderPaint.setColor(UiStyle.BORDER);
        hudBarTrackPaint.setStyle(Paint.Style.FILL);
        hudBarTrackPaint.setColor(0xFF260E12);
        hudBarFillPaint.setStyle(Paint.Style.FILL);
        hudBarFillPaint.setColor(0xFFD93434);
        hudBarHighlightPaint.setStyle(Paint.Style.FILL);
        hudBarHighlightPaint.setColor(0x33FFFFFF);
        logBgPaint.setColor(UiStyle.PANEL);
        controlStrokePaint.setStyle(Paint.Style.STROKE);
        addPaint.setXfermode(addMode);
        addFxPaint.setXfermode(addMode);
        waypointIconPaint.setFilterBitmap(false);
        waypointIconPaint.setAntiAlias(false);
        waypointIconPaint.setDither(false);

        loadAssets();
        initGrain();
        touch.setListener(new TouchControlsState.Listener() {
            @Override
            public void onDirectionChanged(boolean up, boolean down, boolean left, boolean right) {
                GameView.this.controller.setPlayerDirection(up, down, left, right);
            }

            @Override
            public void onButtonDown(TouchControlsState.Action action) {
                handleActionButton(action);
            }

            @Override
            public void onButtonUp(TouchControlsState.Action action) {
                if (action == TouchControlsState.Action.ATTACK
                        || action == TouchControlsState.Action.SHOOT) {
                    if (!touch.isButtonPressed(TouchControlsState.Action.ATTACK)
                            && !touch.isButtonPressed(TouchControlsState.Action.SHOOT)) {
                        stopHoldRepeat();
                    }
                }
            }
        });
    }

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    @Override
    protected void onDetachedFromWindow() {
        stopHoldRepeat();
        detachMaskWorker();
        if (shaderFrame != null) {
            shaderFrame.onHidden();
        }
        super.onDetachedFromWindow();
    }

    @Override
    public AccessibilityNodeProvider getAccessibilityNodeProvider() {
        return accessibility;
    }

    @Override
    public boolean onHoverEvent(MotionEvent event) {
        return accessibility.onHover(event) || super.onHoverEvent(event);
    }

    /** Ausloesung ueber Bedienungshilfen: einmal druecken, ohne Halte-Wiederholung. */
    void performButtonClick(TouchControlsState.Action action) {
        handleActionButton(action);
        stopHoldRepeat();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        maskDetached = false;
    }

    /** Kameraausschnitte und Eckradien für HUD und Steuerung. */
    void setScreenShape(float[][] cutouts, float[] corners) {
        cutoutRects = cutouts;
        cornerRadii = corners;
        configureTouch(getWidth(), getHeight());
        invalidate();
    }

    public void setSafeInsets(int left, int top, int right, int bottom) {
        safeLeft = left;
        safeTop = top;
        safeRight = right;
        safeBottom = bottom;
        configureTouch(getWidth(), getHeight());
        invalidate();
    }

    private void handleActionButton(TouchControlsState.Action action) {
        switch (action) {
            case ATTACK:
                performHaptic();
                controller.attack();
                scheduleHoldRepeat();
                break;
            case ACTION:
                performHaptic();
                Merchant merchant = controller.action();
                if (merchant != null && listener != null) {
                    listener.onShopRequested(merchant);
                }
                break;
            case POTION:
                performHaptic();
                controller.usePotion();
                break;
            case SHOOT:
                performHaptic();
                controller.shootBow();
                scheduleHoldRepeat();
                break;
            case SLASH:
                performHaptic();
                controller.slash();
                break;
            case MENU:
                if (listener != null) {
                    listener.onMenuRequested();
                }
                break;
            case INVENTORY:
                if (listener != null) {
                    listener.onInventoryRequested();
                }
                break;
            case DODGE:
                performHaptic();
                controller.dodge();
                break;
            case SKILL1:
            case SKILL2:
            case SKILL3:
            case SKILL4:
                performHaptic();
                controller.useSkill(ACTIVE_SKILLS[action.ordinal()
                        - TouchControlsState.Action.SKILL1.ordinal()]);
                break;
            case SKILLS:
                if (listener != null) {
                    listener.onSkillsRequested();
                }
                break;
            case MAP:
                if (listener != null) {
                    listener.onMapRequested();
                }
                break;
        }
        invalidate();
    }

    public void setLightingEnabled(boolean enabled) {
        if (lightingEnabled == enabled) {
            return;
        }
        lightingEnabled = enabled;
        lastFootX = -1f;
        lastFootY = -1f;
        footstepDustHead = 0;
        footstepDustCount = 0;
        invalidate();
    }

    public boolean isLightingEnabled() {
        return lightingEnabled;
    }

    /** Verbirgt den Kompass unter Pause/Inventar/Game-Over und ausserhalb des Spiels. */
    public void setWaypointGuideVisible(boolean visible) {
        if (waypointGuideVisible == visible) {
            return;
        }
        waypointGuideVisible = visible;
        invalidate();
    }

    /** Teilt GameView die GPU-Welt-Bridge mit dem GL-Renderer. */
    public void setShaderFrameSource(HardwareWorldFrame frame) {
        shaderFrame = frame;
        invalidate();
    }

    /**
     * Schaltet den transparenten Overlay-Modus: wahr = Welt wird in den
     * Low-Res-Puffer gerendert und von GL präsentiert, GameView zeichnet nur
     * HUD/Log/Steuerung; falsch = klassischer opaker Canvas-Pfad.
     */
    public void setShaderOverlayEnabled(boolean enabled) {
        if (shaderOverlayEnabled == enabled) {
            return;
        }
        shaderOverlayEnabled = enabled;
        setBackgroundColor(enabled ? Color.TRANSPARENT : VOID_COLOR);
        invalidate();
    }

    public boolean isShaderOverlayEnabled() {
        return shaderOverlayEnabled;
    }

    public void setPixelGridEnabled(boolean enabled) {
        if (pixelGridEnabled == enabled) {
            return;
        }
        pixelGridEnabled = enabled;
        invalidate();
    }

    public boolean isPixelGridEnabled() {
        return pixelGridEnabled;
    }

    /** Gemeinsamer Debug-Zustand für Overlay, GPU-Infos und GL-Timings. */
    public RenderDebugStats getRenderDebugStats() {
        return debugStats;
    }

    public void setRenderDebugEnabled(boolean enabled) {
        if (renderDebugEnabled == enabled) {
            return;
        }
        renderDebugEnabled = enabled;
        debugStats.setEnabled(enabled);
        debugStats.resetTimings();
        lastDebugRefreshMs = -1L;
        lastDebugLogMs = -1L;
        if (enabled) {
            debugLines = Collections.emptyList();
            CrashReporter.setRenderSummary("");
            if (!debugStats.hasGpuInfo()) {
                GpuInfoProbe.probeAsync(debugStats);
            }
            invalidate();
        } else {
            debugLines = Collections.emptyList();
            CrashReporter.setRenderSummary("");
        }
    }

    public boolean isRenderDebugEnabled() {
        return renderDebugEnabled;
    }

    private void captureDeviceInfo(Context context) {
        try {
            String manufacturer = Build.MANUFACTURER == null ? "?" : Build.MANUFACTURER;
            String model = Build.MODEL == null ? "?" : Build.MODEL;
            String abis = Build.SUPPORTED_ABIS == null
                    ? "?"
                    : TextUtils.join(",", Build.SUPPORTED_ABIS);
            String hardware = (Build.HARDWARE == null ? "?" : Build.HARDWARE)
                    + "/" + (Build.BOARD == null ? "?" : Build.BOARD);
            debugStats.setDeviceInfo(manufacturer + " " + model,
                    Build.VERSION.RELEASE == null ? "?" : Build.VERSION.RELEASE,
                    Build.VERSION.SDK_INT, abis, hardware);

            DisplayMetrics metrics = context.getResources().getDisplayMetrics();
            int w = metrics.widthPixels;
            int h = metrics.heightPixels;
            int dpi = metrics.densityDpi;
            float hz = 0f;
            try {
                DisplayManager dm = (DisplayManager) context.getSystemService(
                        Context.DISPLAY_SERVICE);
                Display display = dm != null ? dm.getDisplay(Display.DEFAULT_DISPLAY) : null;
                if (display != null) {
                    DisplayMetrics real = new DisplayMetrics();
                    display.getRealMetrics(real);
                    if (real.widthPixels > 0 && real.heightPixels > 0) {
                        w = real.widthPixels;
                        h = real.heightPixels;
                        if (real.densityDpi > 0) {
                            dpi = real.densityDpi;
                        }
                    }
                    hz = display.getRefreshRate();
                }
            } catch (Throwable ignored) {
            }
            debugStats.setDisplayInfo(w, h, hz, dpi);
        } catch (Throwable ignored) {
        }
    }

    private void drawRenderDebug(Canvas canvas, int w, int h, long nowMillis) {
        if (!renderDebugEnabled) {
            return;
        }
        int sceneW = ShaderPipelineMath.frameWidth(worldW);
        int sceneH = ShaderPipelineMath.frameHeight(worldH);
        debugStats.setRuntimeInfo(sceneW, sceneH, w, h, pixelGridEnabled, lightingEnabled);

        boolean refresh = lastDebugRefreshMs < 0L
                || nowMillis - lastDebugRefreshMs >= DEBUG_REFRESH_MS
                || nowMillis < lastDebugRefreshMs;
        if (!refresh && !debugLines.isEmpty()) {
            drawDebugPanel(canvas, w, h);
            return;
        }
        lastDebugRefreshMs = nowMillis;

        float dp = density > 0f ? density : 1f;
        float margin = 8f * dp;
        float availW = Math.max(80f, w - safeLeft - safeRight - margin * 2f);
        float availH = Math.max(80f, h - safeTop - safeBottom - margin * 2f);
        float maxPanelW = Math.min(availW, Math.min(420f * dp, w * 0.62f));
        float pad = 6f * dp;
        float textSize = 10f * dp;

        List<String> lines = Collections.emptyList();
        float charW = 1f;
        for (int attempt = 0; attempt < 4; attempt++) {
            debugTextPaint.setTextSize(textSize);
            charW = Math.max(1f, debugTextPaint.measureText("M"));
            int maxChars = Math.max(8, (int) Math.floor((maxPanelW - pad * 2f) / charW));
            RenderDebugData data = debugStats.snapshot();
            lines = RenderDebugFormatter.format(data, maxChars);
            float lineH = textSize * 1.2f;
            float panelH = lines.size() * lineH + pad * 2f;
            if (panelH <= availH || textSize <= 7f * dp) {
                break;
            }
            textSize = Math.max(7f * dp, textSize * 0.9f);
        }
        debugLines = lines;
        CrashReporter.setRenderSummary(joinDebugLines(lines));
        debugTextPaint.setTextSize(textSize);

        if (nowMillis - lastDebugLogMs >= DEBUG_LOG_INTERVAL_MS
                || lastDebugLogMs < 0L || nowMillis < lastDebugLogMs) {
            lastDebugLogMs = nowMillis;
            StringBuilder sb = new StringBuilder("RenderDebug:");
            for (int i = 0; i < lines.size(); i++) {
                sb.append(i == 0 ? " " : " | ").append(lines.get(i));
            }
            android.util.Log.i("ForsakenPrison", sb.toString());
        }
        drawDebugPanel(canvas, w, h);
    }

    private static String joinDebugLines(List<String> lines) {
        if (lines == null || lines.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < lines.size(); i++) {
            if (i > 0) {
                sb.append(" | ");
            }
            sb.append(lines.get(i));
        }
        return sb.toString();
    }

    private void drawDebugPanel(Canvas canvas, int w, int h) {
        List<String> lines = debugLines;
        if (lines.isEmpty()) {
            return;
        }
        float dp = density > 0f ? density : 1f;
        float margin = 8f * dp;
        float pad = 6f * dp;
        float availW = Math.max(80f, w - safeLeft - safeRight - margin * 2f);
        float availH = Math.max(80f, h - safeTop - safeBottom - margin * 2f);
        float maxPanelW = Math.min(availW, Math.min(420f * dp, w * 0.62f));
        float lineH = debugTextPaint.getTextSize() * 1.2f;
        Paint.FontMetrics fm = debugTextPaint.getFontMetrics();
        float maxTextW = 0f;
        for (int i = 0; i < lines.size(); i++) {
            maxTextW = Math.max(maxTextW, debugTextPaint.measureText(lines.get(i)));
        }
        float panelW = Math.min(maxPanelW, Math.max(maxTextW + pad * 2f, 120f * dp));
        float panelH = Math.min(availH, lines.size() * lineH + pad * 2f);
        float left = safeLeft + Math.max(margin, (w - safeLeft - safeRight - panelW) / 2f);
        float top = safeTop + Math.max(margin, (h - safeTop - safeBottom - panelH) / 2f);
        if (left < safeLeft) {
            left = safeLeft;
        }
        if (top < safeTop) {
            top = safeTop;
        }
        tempRect.set(left, top, left + panelW, top + panelH);
        float radius = 5f * dp;
        canvas.drawRoundRect(tempRect, radius, radius, debugPanelPaint);
        debugBorderPaint.setStrokeWidth(1f * dp);
        canvas.drawRoundRect(tempRect, radius, radius, debugBorderPaint);
        canvas.save();
        canvas.clipRect(tempRect);
        float baseline = top + pad - fm.ascent;
        int maxLines = Math.max(0, (int) Math.floor((panelH - pad * 2f) / lineH));
        int count = Math.min(lines.size(), maxLines);
        for (int i = 0; i < count; i++) {
            canvas.drawText(lines.get(i), left + pad, baseline, debugTextPaint);
            baseline += lineH;
        }
        canvas.restore();
    }

    private void performHaptic() {
        try {
            performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
        } catch (Exception ignored) {
        }
    }

    private void scheduleHoldRepeat() {
        if (holdRepeatScheduled) {
            return;
        }
        holdRepeatScheduled = true;
        mainHandler.postDelayed(holdRepeat, HOLD_REPEAT_INTERVAL_MS);
    }

    private void stopHoldRepeat() {
        mainHandler.removeCallbacks(holdRepeat);
        holdRepeatScheduled = false;
    }

    public void cancelTouches() {
        stopHoldRepeat();
        if (touch.onPointerCancel()) {
            invalidate();
        }
        controller.setPlayerDirection(false, false, false, false);
    }

    // ---------------------------------------------------------------- assets

    private void loadAssets() {
        contactShadowBitmap = createContactShadowBitmap();
        corpseBitmaps = createCorpseBitmaps();
        try {
            groundimage = decode("resources/groundDun.png");
            wallimage = decode("resources/HBlockDun.png");
            keyimage = decode("resources/key.png");
            heartimage = decode("resources/heart.png");
            coinimage = decode("resources/coin.png");
            heartIcon = decode("resources/heart.png");
            daggerIcon = decode("resources/dagger.png");
            shieldIcon = decode("resources/shield.png");

            playerimage = enlargePic(loadPic2D("resources/new-player.png", 64, 64), 10, 15);
            playerattackingimage = enlargePic(loadPic2D("resources/new-player-attack.png", 64, 64), 10, 15);
            skelettimage = enlargePic(loadPic2D("resources/skeleton-walking.png", 64, 64), 10, 15);
            skelettattackingimage = enlargePic(loadPic2D("resources/skeleton-attacking.png", 64, 64), 10, 15);
            monkimage = enlargePic(loadPic2D("resources/evil-monk-walking.png", 64, 64), 10, 15);
            monkattackingimage = enlargePic(loadPic2D("resources/evil-monk-attacking.png", 64, 64), 10, 15);
            orkimage = loadPic1D("resources/ork.png", 38);
            trollimage = loadPic1D("resources/troll.png", 20);
            doorimage = loadPic1D("resources/new-door.png", 24);
            chestimage = loadPic1D("resources/chest.png", 32);
            bossChestImage = loadPic1D("resources/boss-chest.png", 32);
            bossImages = new Bitmap[][]{
                    loadPic1D("resources/boss-jailer.png", 64),
                    loadPic1D("resources/boss-queen.png", 64),
                    loadPic1D("resources/boss-guardian.png", 64)};
            bloodimage = loadPic1D("resources/bloodsplatter.png", 20);
            knightimage = loadPic1D("resources/knight.png", 40);
            stairsimage = loadPic1D("resources/stairs.png", 40);
            torchimage = loadPic1D("resources/torch.png", 16);
            propsimage = loadPic2D("resources/props.png", 32, 32);
        } catch (IOException e) {
            android.util.Log.e("ForsakenPrison", "Asset loading failed", e);
        }
        ensureFallbackMasks();
    }

    /**
     * Einmalig vorberechnete, unoccludierte Masken als sofortiger Ersatz,
     * solange die Hintergrund-Berechnung einer echten Schattenmaske läuft
     * (gleiche Größe/Format wie die gecachten Masken). Fackeln nutzen eine
     * radiale Maske, der Spieler vier gerichtete Basis+Kegel-Masken passend
     * zur Blickrichtung, damit der Kegel schon vor dem ersten Worker-Ergebnis
     * (z. B. direkt nach dem Laden) sichtbar ist.
     */
    private void ensureFallbackMasks() {
        if (torchFallbackMask == null || torchFallbackMask.isRecycled()) {
            torchFallbackMask = createFallbackMaskBitmap(TORCH_LIGHT_RADIUS_TILES, TORCH_LIGHT_COLOR);
        }
        for (MainModel.Richtung dir : MainModel.Richtung.values()) {
            int idx = LightMaskKey.dirIndex(dir);
            if (playerFallbackMasks[idx] == null || playerFallbackMasks[idx].isRecycled()) {
                byte[] mask = HeroLightCone.unoccludedMask(LIGHT_MASK_SIZE, dir,
                        PLAYER_LIGHT_RADIUS_TILES, PLAYER_CONE_RADIUS_TILES,
                        PLAYER_CONE_HALF_ANGLE_DEG, PLAYER_CONE_STRENGTH);
                playerFallbackMasks[idx] = createMaskBitmap(mask, PLAYER_LIGHT_COLOR);
            }
        }
    }

    /** Identitaetspruefung: gehoert die Bitmap zu den vorberechneten Fallbacks? */
    private boolean isPlayerFallbackMask(Bitmap b) {
        if (b == null) {
            return false;
        }
        for (int i = 0; i < playerFallbackMasks.length; i++) {
            if (b == playerFallbackMasks[i]) {
                return true;
            }
        }
        return false;
    }

    /** Unoccludierte Radialmaske für den sofortigen Fallback (ohne Worker). */
    private static Bitmap createFallbackMaskBitmap(float radiusTiles, int color) {
        int size = LIGHT_MASK_SIZE;
        byte[] mask = new byte[size * size];
        double half = size / 2.0;
        for (int y = 0; y < size; y++) {
            double dy = ((y + 0.5) - half) / half * radiusTiles;
            int row = y * size;
            for (int x = 0; x < size; x++) {
                double dx = ((x + 0.5) - half) / half * radiusTiles;
                double falloff = LightOcclusion.radialFalloff(
                        Math.sqrt(dx * dx + dy * dy), radiusTiles);
                int alpha = (int) Math.round(255.0 * falloff);
                if (alpha > 255) {
                    alpha = 255;
                }
                if (alpha > 0) {
                    mask[row + x] = (byte) alpha;
                }
            }
        }
        return createMaskBitmap(mask, color);
    }

    /**
     * Weicher Kontaktschatten (64x32 ARGB): dunkle Mitte (Alpha ~158) fällt
     * radial auf 0 ab, plus enger dunklerer Kern direkt unter den Füßen;
     * wird unter Einheiten auf den Boden skaliert.
     */
    private static Bitmap createContactShadowBitmap() {
        int w = 64;
        int h = 32;
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new RadialGradient(w / 2f, w / 2f, w / 2f,
                new int[]{0x9E000000, 0x64000000, 0x00000000},
                new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
        Paint core = new Paint(Paint.ANTI_ALIAS_FLAG);
        core.setShader(new RadialGradient(w / 2f, w / 2f, w / 4f,
                new int[]{0x3A000000, 0x00000000}, new float[]{0f, 1f},
                Shader.TileMode.CLAMP));
        c.save();
        c.scale(1f, h / (float) w);
        c.drawCircle(w / 2f, w / 2f, w / 2f, p);
        c.drawCircle(w / 2f, w / 2f, w / 4f, core);
        c.restore();
        return bmp;
    }

    /**
     * Zwei deterministische, prozedurale Leichen-Sprites (Blutlache, Knochen,
     * Rüstungsreste), die beim Laden einmalig erzeugt und gecacht werden.
     */
    private static Bitmap[] createCorpseBitmaps() {
        Bitmap[] out = new Bitmap[2];
        for (int variant = 0; variant < 2; variant++) {
            Bitmap bmp = Bitmap.createBitmap(FIELDSIZE, FIELDSIZE, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(bmp);
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setStyle(Paint.Style.FILL);
            p.setColor(0x9E3A0B0B);
            if (variant == 0) {
                c.drawOval(5f, 21f, 36f, 37f, p);
            } else {
                c.drawOval(4f, 19f, 33f, 35f, p);
            }
            p.setColor(0x66200606);
            if (variant == 0) {
                c.drawOval(11f, 25f, 30f, 35f, p);
            } else {
                c.drawOval(9f, 23f, 27f, 33f, p);
            }
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeWidth(2.4f);
            p.setColor(0xFFD8D2C0);
            if (variant == 0) {
                c.drawLine(13f, 16f, 27f, 25f, p);
                c.drawLine(17f, 26f, 25f, 13f, p);
                p.setStyle(Paint.Style.FILL);
                p.setColor(0xFFE6E0CE);
                c.drawCircle(11f, 15f, 3.4f, p);
                c.drawCircle(20f, 20f, 2.2f, p);
                p.setColor(0xFF1A1410);
                c.drawCircle(11.8f, 14.6f, 1.1f, p);
                c.drawCircle(19.2f, 19.6f, 0.8f, p);
            } else {
                p.setStyle(Paint.Style.FILL);
                p.setColor(0xFF5E6470);
                c.drawRoundRect(new RectF(10f, 17f, 29f, 29f), 3f, 3f, p);
                p.setColor(0xFF3E434C);
                c.drawRect(13f, 20f, 26f, 22f, p);
                p.setColor(0xFFD8D2C0);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(2.2f);
                c.drawLine(9f, 13f, 18f, 20f, p);
                c.drawLine(27f, 12f, 23f, 21f, p);
                p.setStyle(Paint.Style.FILL);
                c.drawCircle(31f, 15f, 2.2f, p);
            }
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xAA15100C);
            c.drawCircle(30f, 30f, 1.1f, p);
            c.drawCircle(9f, 29f, 0.9f, p);
            out[variant] = bmp;
        }
        return out;
    }

    private Bitmap decode(String path) throws IOException {
        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inScaled = false;
        opts.inPreferredConfig = Bitmap.Config.ARGB_8888;
        try (InputStream in = assets.open(path)) {
            Bitmap bmp = BitmapFactory.decodeStream(in, null, opts);
            if (bmp == null) {
                throw new IOException("Bild konnte nicht gelesen werden: " + path);
            }
            return bmp;
        }
    }

    private Bitmap[] loadPic1D(String path, int width) throws IOException {
        Bitmap pic = decode(path);
        int anzahl = pic.getWidth() / width;
        Bitmap[] pics = new Bitmap[anzahl];
        int sliceW = pic.getWidth() / anzahl;
        for (int i = 0; i < anzahl; i++) {
            pics[i] = Bitmap.createBitmap(pic, i * sliceW, 0, sliceW, pic.getHeight());
        }
        return pics;
    }

    private Bitmap[][] loadPic2D(String path, int width, int height) throws IOException {
        Bitmap pic = decode(path);
        int anzahlx = pic.getWidth() / width;
        int anzahly = pic.getHeight() / height;
        Bitmap[][] pics = new Bitmap[anzahlx][anzahly];
        for (int i = 0; i < anzahlx; i++) {
            for (int j = 0; j < anzahly; j++) {
                pics[i][j] = Bitmap.createBitmap(pic, i * width, j * height, width, height);
            }
        }
        return pics;
    }

    private Bitmap[][] enlargePic(Bitmap[][] img, int cropx, int cropy) {
        Bitmap[][] bigger = new Bitmap[img.length][img[0].length];
        for (int i = 0; i < img.length; i++) {
            for (int j = 0; j < img[0].length; j++) {
                try {
                    Bitmap src = img[i][j];
                    bigger[i][j] = Bitmap.createBitmap(src, cropx, cropy,
                            src.getWidth() - 2 * cropx, src.getHeight() - cropy);
                } catch (Exception e) {
                    bigger[i][j] = img[i][j];
                }
            }
        }
        return bigger;
    }

    // -------------------------------------------------------------- observer

    @Override
    public void update(transEnum enu, MainModel mm) {
        if (enu == transEnum.entities || enu == transEnum.fps) {
            updateWaypointGuide(mm, enu == transEnum.fps);
        }
        if (enu == transEnum.entities) {
            snapshotEntities(mm);
        } else if (enu == transEnum.fps) {
            animationDelay += mm.getDelta() / 1e6;
            if (animationDelay > 100) {
                animationDelay = 0;
                animCounter = (animCounter + 1) % 1000;
            }
            postInvalidate();
            return;
        } else if (enu == transEnum.playerstats) {
            snapshotPlayer(mm);
            notifyVictoryOnce(mm);
            if (mm.isGameover()) {
                notifyGameOverOnce(mm);
            } else {
                gameoverNotified = false;
            }
        } else if (enu == transEnum.fogofwar) {
            snapshotFog(mm);
        } else if (enu == transEnum.gameover) {
            notifyGameOverOnce(mm);
        }
        postInvalidate();
    }

    @Override
    public void update(char[][] map) {
        synchronized (snapshotLock) {
            this.map = map;
            if (MainModel.dungeonrepaint) {
                MainModel.dungeonrepaint = false;
                dungeonGeneration++;
                clearAnimations();
            }
        }
        postInvalidate();
    }

    /** Setzt laufende Animationen und Übergangszustände zurück (Neustart/Laden/Ebene/Pause). */
    public void clearAnimations() {
        stopHoldRepeat();
        synchronized (animLock) {
            animEvents.clear();
            prevFlags = new IdentityHashMap<>();
            prevMonsters = new IdentityHashMap<>();
            prevLevelUpEffects = new IdentityHashMap<>();
            prevPlayerHp = -1;
        }
        footstepDustHead = 0;
        footstepDustCount = 0;
        lastFootX = -1f;
        lastFootY = -1f;
    }

    @Override
    public void update(sounds s, long delta) {
        if (s == sounds.slash) {
            triggerSlash();
        }
    }

    private void triggerSlash() {
        PlayerSnap ps = playerSnap;
        if (ps == null) {
            return;
        }
        synchronized (animLock) {
            AnimEvent event = addAnimEventLocked(ANIM_SLASH, ps.x, ps.y,
                    SystemClock.uptimeMillis());
            event.orient = ps.orient != null ? ps.orient : MainModel.Richtung.DOWN;
        }
        postInvalidate();
    }

    /** Liest Ziele und Erkundung im Loop-Thread; Zeit zählt nur in aktiven Ticks. */
    private void updateWaypointGuide(MainModel mm, boolean advanceActiveTime) {
        if (mm != null) {
            WaypointTracker.update(waypointGuide, mm, advanceActiveTime ? mm.getDelta() : 0L);
        }
    }

    private void snapshotThemes(MainModel mm) {
        if (mm.getDungeon() == null || mm.getDungeon() == themeToken || mm.map == null) {
            return;
        }
        themeToken = mm.getDungeon();
        List<int[]> rects = new ArrayList<>();
        for (Room r : mm.getDungeon().getTree()) {
            rects.add(new int[]{r.getX1(), r.getY1(), r.getBreite(), r.getHoehe()});
        }
        synchronized (snapshotLock) {
            themeLevel = mm.getCurrentDungeonLevel();
            roomThemes = RoomThemes.assign(rects, themeLevel, mm.map[0].length, mm.map.length);
            biome = mm.getBiome();
            char[][] terrain = new char[mm.map.length][mm.map[0].length];
            List<int[]> spikes = new ArrayList<>();
            for (int y = 0; y < terrain.length; y++) {
                for (int x = 0; x < terrain[y].length; x++) {
                    terrain[y][x] = mm.terrainAt(x, y);
                    if (terrain[y][x] == Terrain.SPIKE) {
                        spikes.add(new int[]{x, y});
                    }
                }
            }
            terrainSnap = terrain;
            spikeTiles = spikes;
            bannerTitle = biome.getTitle();
            bannerHint = "Ebene " + themeLevel
                    + (themeLevel > 1 ? "  ·  " + biome.getHint() : "");
            bannerStart = SystemClock.uptimeMillis();
            dungeonGeneration++;
        }
    }

    private void snapshotEntities(MainModel mm) {
        snapshotThemes(mm);
        if (mm.getDungeon() != null) {
            hazardClock = mm.getDungeon().getHazardClock();
        }
        List<NPC> entities = mm.getEntities();
        Merchant tradeable = mm.getPlayer() != null ? mm.getPlayer().merchantToTrade() : null;
        List<EntitySnap> snaps = new ArrayList<>(entities.size());
        long now = SystemClock.uptimeMillis();
        Map<NPC, Boolean> newFlags = new IdentityHashMap<>();
        Map<NPC, int[]> newMonsters = new IdentityHashMap<>();
        synchronized (animLock) {
            for (NPC e : entities) {
                EntitySnap s = new EntitySnap();
                s.type = e.getClass().getSimpleName();
                s.x = e.getX();
                s.y = e.getY();
                s.orient = e.getOrientierung();
                s.walking = e.isWalking();
                s.attacking = e.isAttacking();
                s.hit = e.isHit();
                s.counter = e.getCounter();
                if (e instanceof Spiel.model.Entities.Monster) {
                    Spiel.model.Entities.Monster m = (Spiel.model.Entities.Monster) e;
                    s.windup = m.getWindupProgress();
                    s.tiles = m.getTelegraphTiles();
                    s.staggered = m.isStaggered();
                    if (m instanceof Boss) {
                        s.variant = ((Boss) m).getKind().ordinal();
                        s.awake = ((Boss) m).isAwake();
                        s.enraged = ((Boss) m).isEnraged();
                    } else if (m.isElite()) {
                        s.elite = m.getTrait().ordinal();
                    }
                    if (m instanceof Boss || m.isElite()) {
                        s.name = m.getName();
                        s.hpFraction = Math.max(0f, m.getHp() / (float) m.getMaxHp());
                    }
                } else if (e instanceof Explosion) {
                    s.windup = ((Explosion) e).getProgress();
                    s.tiles = ((Explosion) e).getTelegraphTiles();
                }
                boolean hasFlag = false;
                if (e instanceof Merchant) {
                    s.flag = e == tradeable;
                } else if (e instanceof Spiel.model.Entities.Stairs) {
                    s.flag = ((Spiel.model.Entities.Stairs) e).isLocked();
                } else if (e instanceof Door) {
                    s.flag = ((Door) e).getOpen();
                    hasFlag = true;
                } else if (e instanceof Chest) {
                    s.flag = ((Chest) e).isOpened();
                    hasFlag = true;
                } else if (e instanceof Arrow) {
                    Arrow arrowEntity = (Arrow) e;
                    s.dirX = (float) arrowEntity.getDirX();
                    s.dirY = (float) arrowEntity.getDirY();
                    if (!(e instanceof PlayerArrow)) {
                        // Feindpfeile führen ihre Position als Kachelmitte.
                        s.x -= FIELDSIZE / 2;
                        s.y -= FIELDSIZE / 2;
                    }
                    s.type = "Arrow";
                } else if (e instanceof Corpse) {
                    s.variant = ((Corpse) e).getVariant();
                }
                snaps.add(s);

                if (hasFlag) {
                    Boolean prev = prevFlags.get(e);
                    newFlags.put(e, s.flag);
                    if (prev != null && AnimationMath.flagTurnedTrue(prev, s.flag)) {
                        addAnimEventLocked(e instanceof Chest ? ANIM_CHEST_OPEN : ANIM_DOOR_OPEN,
                                s.x, s.y, now);
                    }
                }
                if (isMonsterType(s.type)) {
                    newMonsters.put(e, new int[]{s.x, s.y});
                }
            }
            // Verschwundene Monster (Tod, stabile Objekt-Identität): kurzer Puff am letzten Tile.
            List<int[]> vanished = AnimationMath.vanishedPositions(prevMonsters, newMonsters);
            for (int i = 0; i < vanished.size(); i++) {
                int[] pos = vanished.get(i);
                addAnimEventLocked(ANIM_DEATH_PUFF, pos[0], pos[1], now);
            }
            prevFlags = newFlags;
            prevMonsters = newMonsters;
        }
        entitySnaps = snaps;

        List<Effect> effects = mm.getEffects();
        List<EffectSnap> esnaps = new ArrayList<>(effects.size());
        Map<Effect, int[]> newLevelUps = new IdentityHashMap<>();
        for (Effect e : effects) {
            EffectSnap es = new EffectSnap();
            es.x = e.getX();
            es.y = e.getY();
            es.content = e.getContent();
            RGB c = e.getColor();
            if (c != null) {
                es.r = c.getR();
                es.g = c.getG();
                es.b = c.getB();
            }
            esnaps.add(es);
            if ("LEVEL UP!".equals(e.getContent())) {
                newLevelUps.put(e, new int[]{e.getX(), e.getY()});
            }
        }
        synchronized (animLock) {
            for (Map.Entry<Effect, int[]> entry : newLevelUps.entrySet()) {
                if (!prevLevelUpEffects.containsKey(entry.getKey())) {
                    int[] pos = entry.getValue();
                    addAnimEventLocked(ANIM_LEVEL_UP, pos[0], pos[1], now);
                }
            }
            prevLevelUpEffects = newLevelUps;
        }
        effectSnaps = esnaps;
    }

    private void snapshotPlayer(MainModel mm) {
        Player p = mm.getPlayer();
        if (p == null) {
            return;
        }
        PlayerSnap ps = new PlayerSnap();
        ps.x = p.getX();
        ps.y = p.getY();
        ps.hp = p.getHp();
        ps.maxHp = p.getMaxhp() > 0 ? p.getMaxhp() : 100;
        ps.xp = p.getXp();
        ps.lvl = p.getLvl();
        ps.xpPrevious = Math.max(0, p.getLevelThreshold(ps.lvl - 1));
        ps.xpNext = p.getLevelThreshold(ps.lvl);
        ps.dmg = p.getDmg();
        ps.defence = p.getDefence();
        ps.coins = p.getCoins();
        ps.dev = devBuild && mm.isCheated();
        ps.mana = p.getMana();
        ps.maxMana = p.getMaxMana();
        ps.manaPotions = p.getManapotions();
        ps.skillPoints = p.getSkillPoints();
        ps.barrier = p.isBarrierActive();
        ps.dodgeSeconds = (float) p.getDodgeCooldownLeft() / 1000f;
        ps.dodgeCooldown = ps.dodgeSeconds * 1000f / p.getDodgeCooldown();
        for (int i = 0; i < ACTIVE_SKILLS.length; i++) {
            Skill skill = ACTIVE_SKILLS[i];
            ps.skillLearned[i] = p.hasSkill(skill);
            ps.skillAffordable[i] = p.getMana() >= p.getManaCost(skill);
            ps.skillSeconds[i] = (float) p.getCooldownLeft(skill) / 1000f;
            ps.skillCooldown[i] = ps.skillSeconds[i] * 1000f / skill.cooldownMs;
        }
        ps.keyFound = mm.getDungeon().getStairs() != null
                && !mm.getDungeon().getStairs().isLocked();
        ps.orient = p.getOrientierung();
        Armor body = p.getArmor(Armortype.BodyArmor);
        Armor helmet = p.getArmor(Armortype.Helmet);
        Armor shield = p.getArmor(Armortype.Shield);
        Armor gloves = p.getArmor(Armortype.Gloves);
        Armor shoes = p.getArmor(Armortype.Shoes);
        ArmorVisual.Style armorStyle = ArmorVisual.classify(
                armorDefence(body), armorDefence(helmet), armorDefence(shield),
                armorDefence(gloves), armorDefence(shoes));
        ps.armorTier = armorStyle.tier;
        ps.armorBody = armorStyle.hasBody;
        ps.armorHelmet = armorStyle.hasHelmet;
        ps.armorShield = armorStyle.hasShield;
        ps.armorGloves = armorStyle.hasGloves;
        ps.armorShoes = armorStyle.hasShoes;
        ps.armorHighlight = armorStyle.highlightColor;
        ps.armorMid = armorStyle.midColor;
        ps.armorDark = armorStyle.darkColor;
        synchronized (animLock) {
            if (AnimationMath.hpIncreased(prevPlayerHp, ps.hp)) {
                addAnimEventLocked(ANIM_HEAL, ps.x, ps.y, SystemClock.uptimeMillis());
            }
            prevPlayerHp = ps.hp;
        }
        playerSnap = ps;
    }

    private static int armorDefence(Armor a) {
        if (a == null) {
            return 0;
        }
        return a.getDefence() > 0 ? a.getDefence() : 0;
    }

    private AnimEvent addAnimEventLocked(int type, int x, int y, long start) {
        if (animEvents.size() >= MAX_ANIM_EVENTS) {
            animEvents.remove(0);
        }
        AnimEvent ev = new AnimEvent();
        ev.type = type;
        ev.x = x;
        ev.y = y;
        ev.start = start;
        animEvents.add(ev);
        return ev;
    }

    private static boolean isMonsterType(String type) {
        return "EvilMonk".equals(type) || "Skelett".equals(type) || "Ork".equals(type)
                || "Knight".equals(type) || "Troll".equals(type) || "Boss".equals(type);
    }

    private static long animDuration(int type) {
        switch (type) {
            case ANIM_CHEST_OPEN:
                return AnimationMath.CHEST_OPEN_MS;
            case ANIM_DOOR_OPEN:
                return AnimationMath.DOOR_OPEN_MS;
            case ANIM_HEAL:
                return AnimationMath.HEAL_MS;
            case ANIM_DEATH_PUFF:
                return AnimationMath.DEATH_PUFF_MS;
            case ANIM_LEVEL_UP:
                return AnimationMath.LEVEL_UP_MS;
            case ANIM_SLASH:
                return AnimationMath.SLASH_MS;
            default:
                return 0L;
        }
    }

    private void snapshotFog(MainModel mm) {
        boolean[][] f = mm.getFogofwar();
        if (f == null) {
            return;
        }
        boolean[][] copy = new boolean[f.length][];
        for (int i = 0; i < f.length; i++) {
            copy[i] = f[i].clone();
        }
        boolean[][] unseen = mm.getUnseenFogofwar();
        boolean[][] unseenCopy = null;
        if (unseen != null) {
            unseenCopy = new boolean[unseen.length][];
            for (int i = 0; i < unseen.length; i++) {
                unseenCopy[i] = unseen[i].clone();
            }
        }
        synchronized (snapshotLock) {
            fogofwar = copy;
            unseenFogofwar = unseenCopy;
            if (MainModel.fogofwarrepaint) {
                MainModel.fogofwarrepaint = false;
                fogGeneration++;
            }
        }
    }

    private void notifyVictoryOnce(MainModel mm) {
        if (!mm.isVictoryPending()) {
            victoryNotified = false;
            return;
        }
        if (victoryNotified) {
            return;
        }
        victoryNotified = true;
        mainHandler.post(new Runnable() {
            @Override
            public void run() {
                if (listener != null) {
                    listener.onVictory();
                }
            }
        });
    }

    private void notifyGameOverOnce(MainModel mm) {
        if (gameoverNotified) {
            return;
        }
        gameoverNotified = true;
        final int lvl = mm.getCurrentDungeonLevel();
        final int coins = mm.getPlayer() != null ? mm.getPlayer().getCoins() : 0;
        mainHandler.post(new Runnable() {
            @Override
            public void run() {
                if (listener != null) {
                    listener.onGameOver(lvl, coins);
                }
            }
        });
    }

    // ---------------------------------------------------------------- layout

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        configureTouch(w, h);
        buildPostFx(w, h);
    }

    private void configureTouch(int w, int h) {
        if (w <= 0 || h <= 0) {
            return;
        }
        touch.configure(screenShape(w, h), density);
    }

    // ---------------------------------------------------------------- touch

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        int action = event.getActionMasked();
        boolean changed = false;
        switch (action) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_POINTER_DOWN: {
                int idx = event.getActionIndex();
                changed = touch.onPointerDown(event.getPointerId(idx), event.getX(idx), event.getY(idx));
                break;
            }
            case MotionEvent.ACTION_MOVE: {
                int count = event.getPointerCount();
                for (int i = 0; i < count; i++) {
                    if (touch.onPointerMove(event.getPointerId(i), event.getX(i), event.getY(i))) {
                        changed = true;
                    }
                }
                break;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_POINTER_UP: {
                int idx = event.getActionIndex();
                changed = touch.onPointerUp(event.getPointerId(idx), event.getX(idx), event.getY(idx));
                break;
            }
            case MotionEvent.ACTION_CANCEL: {
                changed = touch.onPointerCancel();
                break;
            }
            default:
                break;
        }
        if (changed) {
            invalidate();
        }
        return true;
    }

    // ---------------------------------------------------------------- drawing

    @Override
    protected void onDraw(Canvas canvas) {
        boolean debug = renderDebugEnabled;
        long debugStartNs = debug ? System.nanoTime() : 0L;
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w == 0 || h == 0) {
            return;
        }
        boolean shaderMode = shaderOverlayEnabled && shaderFrame != null;
        if (!shaderMode) {
            canvas.drawColor(VOID_COLOR);
        }
        ensureViewportMetrics(w, h);
        long nowMillis = SystemClock.uptimeMillis();

        char[][] mapRef;
        boolean[][] fogRef;
        boolean[][] unseenRef;
        int dGen;
        int fGen;
        PlayerSnap ps;
        List<EntitySnap> snapsRef;
        synchronized (snapshotLock) {
            mapRef = map;
            fogRef = fogofwar;
            unseenRef = unseenFogofwar;
            frameUnseen = unseenRef;
            dGen = dungeonGeneration;
            fGen = fogGeneration;
            ps = playerSnap;
            snapsRef = entitySnaps;
        }
        float guidePlayerX = ps != null ? ps.x + FIELDSIZE / 2f : 0f;
        float guidePlayerY = ps != null ? ps.y + FIELDSIZE / 2f : 0f;
        long worldStartNs = debug ? System.nanoTime() : 0L;
        if (mapRef != null && ps != null) {
            // Kamera/Licht kommen aus demselben Entity-Snapshot wie die Sprites,
            // damit kein Frame ein neues Monster/Player-Tile mit alter Kamera paart.
            EntitySnap playerEntity = null;
            for (int i = 0; i < snapsRef.size(); i++) {
                EntitySnap e = snapsRef.get(i);
                if ("Player".equals(e.type)) {
                    playerEntity = e;
                    break;
                }
            }
            int playerX = playerEntity != null ? playerEntity.x : ps.x;
            int playerY = playerEntity != null ? playerEntity.y : ps.y;
            guidePlayerX = playerX + FIELDSIZE / 2f;
            guidePlayerY = playerY + FIELDSIZE / 2f;
            MainModel.Richtung playerOrient = playerEntity != null && playerEntity.orient != null
                    ? playerEntity.orient : ps.orient;
            updateViewport(playerX, playerY);
            updateCaches(mapRef, fogRef, unseenRef, dGen, fGen);
            updateView(mapRef, fogRef, playerX, playerY, dGen);
            if (shaderMode) {
                renderLowResWorld(mapRef, fogRef, playerX, playerY, playerOrient, ps, nowMillis);
            } else {
                canvas.save();
                // Randlos: die Welt füllt den kompletten GameView (keine Letterbox).
                canvas.clipRect(0f, 0f, w, h);
                canvas.scale(viewportScale, viewportScale);
                drawWorldLayers(canvas, mapRef, fogRef, playerX, playerY, playerOrient, nowMillis);
                canvas.restore();
                if (lightingEnabled) {
                    drawPostFx(canvas, w, h, ps, nowMillis);
                }
            }
        }
        float worldMs = debug ? (System.nanoTime() - worldStartNs) / 1_000_000f : -1f;

        long hudStartNs = debug ? System.nanoTime() : 0L;
        if (mapRef != null && ps != null) {
            // UI-Ebene: ueber Licht, Sichtkegel, Fog und Post-FX beider Renderpfade.
            drawFloatingTexts(canvas, w, h, fogRef);
        }
        drawHud(canvas, w, h, ps, nowMillis);
        drawBossBar(canvas, w, h);
        drawMessageLog(canvas, w, h);
        drawBiomeBanner(canvas, w, h, nowMillis);
        drawControls(canvas, ps);
        // Ueber HUD und Steuerung; das optionale Debug-Panel bleibt darueber lesbar.
        drawWaypointGuide(canvas, w, h, guidePlayerX, guidePlayerY, nowMillis);
        if (debug) {
            long nowNs = System.nanoTime();
            float hudMs = (nowNs - hudStartNs) / 1_000_000f;
            debugStats.recordUiFrame(nowNs, (nowNs - debugStartNs) / 1_000_000f,
                    worldMs, hudMs);
            drawRenderDebug(canvas, w, h, nowMillis);
        }
    }

    /**
     * Zeichnet alle Welt-Layer (ohne HUD/Steuerung/Post-FX) im aktuellen
     * Kamera-Viewport. Der Aufrufer setzt Clip und Skalierung: klassisch
     * {@code viewportScale}, im Shader-Pfad 1:1 in den Low-Res-Puffer.
     */
    private void drawWorldLayers(Canvas canvas, char[][] mapRef, boolean[][] fogRef,
                                 int playerX, int playerY, MainModel.Richtung playerOrient,
                                 long nowMillis) {
        drawWorldBase(canvas, mapRef, fogRef, playerX, playerY, nowMillis, false);
        if (lightingEnabled) {
            drawLighting(canvas, mapRef, fogRef, playerX, playerY, playerOrient);
        }
        drawWorldOverlay(canvas, mapRef, fogRef, nowMillis);
    }

    /**
     * Opake Weltschicht: Dungeon, Fackeln (sofern Beleuchtung aktiv) und
     * Entities. {@code gpuLighting=true} bereitet nur die GPU-Masken vor,
     * erzeugt aber kein Software-{@code lightBitmap} und ruft nicht
     * {@link #drawLighting} auf.
     */
    private void drawWorldBase(Canvas canvas, char[][] mapRef, boolean[][] fogRef,
                               int playerX, int playerY, long nowMillis,
                               boolean gpuLighting) {
        List<AnimEvent> anims = collectActiveAnimations(nowMillis);
        if (dungeonBitmap != null) {
            canvas.drawBitmap(dungeonBitmap, -viewportx, -viewporty, spritePaint);
        }
        drawSpikes(canvas, fogRef);
        if (lightingEnabled) {
            if (gpuLighting) {
                ensureGlowBitmaps();
            } else {
                ensureLightBitmaps();
            }
            updateFootstepDust(playerX, playerY, nowMillis);
            drawTorches(canvas, mapRef, fogRef, nowMillis);
        }
        drawEntities(canvas, anims, nowMillis, fogRef);
    }

    /**
     * Transparente Overlayschicht: Atmosphäre (nur bei aktiver Beleuchtung),
     * Fog-of-War, Animationen und Projektil. Im GPU-Pfad wird sie
     * nach der GL-Beleuchtung premultipliziert über die Szene geblendet.
     */
    private void drawWorldOverlay(Canvas canvas, char[][] mapRef, boolean[][] fogRef,
                                  long nowMillis) {
        if (lightingEnabled) {
            drawAtmosphere(canvas, mapRef, fogRef, nowMillis);
        }
        // Lichthöfe liegen unter der Sichtmaske und verraten so nichts.
        drawTileGlows(canvas, fogRef, nowMillis, TileGlow.Mode.PULSE);
        drawAnimations(canvas, collectActiveAnimations(nowMillis), nowMillis, fogRef);
        drawHiddenWorld(canvas);
        drawTileGlows(canvas, fogRef, nowMillis, TileGlow.Mode.STATIC);
    }

    /** Lichthof um Schlüssel und Treppe bzw. stille Markierung erkundeter Treppen. */
    private void drawTileGlows(Canvas canvas, boolean[][] fogRef, long now,
                               TileGlow.Mode pass) {
        List<EntitySnap> snaps = entitySnaps;
        for (int i = 0; i < snaps.size(); i++) {
            EntitySnap e = snaps.get(i);
            boolean visible = isEntityShown(fogRef, e);
            boolean explored = MapSnapshot.explored(frameUnseen,
                    e.x / FIELDSIZE, e.y / FIELDSIZE);
            if (TileGlow.mode(e.type, visible, explored) != pass) {
                continue;
            }
            int color = TileGlow.color(e.type, e.flag);
            float cx = e.x - viewportx + FIELDSIZE / 2f;
            float cy = e.y - viewporty + FIELDSIZE / 2f;
            haloRingPaint.setStyle(Paint.Style.STROKE);
            if (pass == TileGlow.Mode.STATIC) {
                haloRingPaint.setStrokeWidth(2f);
                haloRingPaint.setColor(color);
                haloRingPaint.setAlpha(110);
                canvas.drawCircle(cx, cy, FIELDSIZE * 0.46f, haloRingPaint);
                continue;
            }
            float strength = TileGlow.strength(now);
            float radius = FIELDSIZE * 0.95f;
            RadialGradient shader = haloShaders.get(color);
            if (shader == null) {
                int clear = color & 0x00FFFFFF;
                shader = new RadialGradient(0f, 0f, radius,
                        new int[]{clear, clear, color & 0xC0FFFFFF, clear},
                        new float[]{0f, 0.3f, 0.6f, 1f}, Shader.TileMode.CLAMP);
                haloShaders.put(color, shader);
            }
            haloPaint.setShader(shader);
            haloPaint.setAlpha(Math.round(255f * strength));
            canvas.save();
            canvas.translate(cx, cy);
            canvas.drawCircle(0f, 0f, radius, haloPaint);
            canvas.restore();
            // Dunkler Saum plus heller Ring: lesbar auf hellen wie dunklen Böden.
            haloRingPaint.setStrokeWidth(4.5f);
            haloRingPaint.setColor(0xFF000000);
            haloRingPaint.setAlpha(Math.round(130f * strength));
            canvas.drawCircle(cx, cy, FIELDSIZE * 0.56f, haloRingPaint);
            haloRingPaint.setStrokeWidth(2.2f);
            haloRingPaint.setColor(color);
            haloRingPaint.setAlpha(Math.round(255f * strength));
            canvas.drawCircle(cx, cy, FIELDSIZE * 0.56f, haloRingPaint);
        }
    }

    /**
     * Übermalt alles außerhalb der Sicht (Polygon plus sichtbare Wände) mit
     * der statischen, dunklen Dungeonkopie und deckt nie Erkundetes schwarz
     * ab. Dadurch scheinen weder Entities/Effekte noch Licht durch die
     * Erinnerungsschicht. Letzte Schicht in beiden Renderpfaden.
     */
    private void drawHiddenWorld(Canvas canvas) {
        if (view == null || fogBitmap == null || rememberedDungeonBitmap == null) {
            return;
        }
        canvas.save();
        canvas.translate(-viewportx, -viewporty);

        canvas.save();
        canvas.clipPath(hiddenPath);
        canvas.drawBitmap(rememberedDungeonBitmap, 0f, 0f, spritePaint);
        fogDstRect.set(0f, 0f, fogBitmap.getWidth() * FIELDSIZE,
                fogBitmap.getHeight() * FIELDSIZE);
        canvas.drawBitmap(fogBitmap, null, fogDstRect, fogPaint);
        canvas.restore();

        // Weiche Schattenkante; Wände und Held bleiben unberührt. Kein saveLayer.
        if (softEdgeValues > 0) {
            clipOut(canvas, solidPath);
            for (int i = 0; i < SOFT_EDGE_WIDTHS.length; i++) {
                softEdgePaint.setStrokeWidth(SOFT_EDGE_WIDTHS[i]);
                canvas.drawLines(softEdges[i], 0, softEdgeValues, softEdgePaint);
            }
        }
        canvas.restore();
    }

    @SuppressWarnings("deprecation")
    private static void clipOut(Canvas canvas, Path path) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            canvas.clipOutPath(path);
        } else {
            canvas.clipPath(path, Region.Op.DIFFERENCE);
        }
    }

    /**
     * Berechnet Sichtpolygon und Masken aus der Spritemitte des Helden. Reine
     * Darstellung: die Kachel-Fog-Arrays des Modells bleiben maßgeblich für
     * die Spiellogik und für blockierende Kacheln.
     */
    private void updateView(char[][] mapRef, boolean[][] fog, int playerX, int playerY,
                            int dGen) {
        if (fog == null) {
            view = null;
            return;
        }
        if (view != null && viewHeroX == playerX && viewHeroY == playerY
                && viewSignature == occluderSignature
                && viewFogGeneration == cachedFogGeneration
                && viewDungeonGeneration == dGen) {
            return;
        }
        viewHeroX = playerX;
        viewHeroY = playerY;
        viewSignature = occluderSignature;
        viewFogGeneration = cachedFogGeneration;
        viewDungeonGeneration = dGen;
        view = viewPolygon;
        viewPolygon.compute(mapRef, (playerX + FIELDSIZE / 2f) / FIELDSIZE,
                (playerY + FIELDSIZE / 2f) / FIELDSIZE, Vision.RADIUS);

        int mw = mapRef[0].length;
        int mh = mapRef.length;
        if (litWalls.length != mw * mh) {
            litWalls = new boolean[mw * mh];
        } else {
            Arrays.fill(litWalls, false);
        }
        litWallsWidth = mw;
        viewPolygon.markBoundingWalls(mapRef, litWalls);

        solidPath.rewind();
        for (int y = 0; y < mh; y++) {
            int runStart = -1;
            for (int x = 0; x <= mw; x++) {
                boolean lit = false;
                if (x < mw && Vision.blocksSight(mapRef[y][x])) {
                    lit = litWalls[y * mw + x]
                            || FogRenderPolicy.shouldDrawEffect(fog, x, y);
                    litWalls[y * mw + x] = lit;
                }
                if (lit && runStart < 0) {
                    runStart = x;
                } else if (!lit && runStart >= 0) {
                    solidPath.addRect(runStart * FIELDSIZE, y * FIELDSIZE,
                            x * FIELDSIZE, (y + 1) * FIELDSIZE, Path.Direction.CW);
                    runStart = -1;
                }
            }
        }
        // Der Held wird nie von der Maske angeschnitten.
        solidPath.addRect(playerX, playerY, playerX + FIELDSIZE, playerY + FIELDSIZE,
                Path.Direction.CW);

        // Gleiche Umlaufrichtung wie die Rechtecke: WINDING vereinigt ohne Löcher.
        hiddenPath.rewind();
        hiddenPath.addPath(solidPath);
        softEdgeValues = 0;
        int n = viewPolygon.size();
        for (int i = 0; i < n; i++) {
            float ax = viewPolygon.x(i) * FIELDSIZE;
            float ay = viewPolygon.y(i) * FIELDSIZE;
            if (i == 0) {
                hiddenPath.moveTo(ax, ay);
            } else {
                hiddenPath.lineTo(ax, ay);
            }
            if (!viewPolygon.isWallEdge(i)) {
                addSoftEdge(ax, ay, viewPolygon.x((i + 1) % n) * FIELDSIZE,
                        viewPolygon.y((i + 1) % n) * FIELDSIZE);
            }
        }
        hiddenPath.close();
        hiddenPath.setFillType(Path.FillType.INVERSE_WINDING);
    }

    /** Streifen je Breite, um die halbe Breite nach innen (rechts der Laufrichtung). */
    private void addSoftEdge(float ax, float ay, float bx, float by) {
        float dx = bx - ax;
        float dy = by - ay;
        float length = (float) Math.sqrt(dx * dx + dy * dy);
        if (length < 1f || softEdgeValues + 4 > 4 * MAX_SOFT_EDGES) {
            return;
        }
        for (int i = 0; i < SOFT_EDGE_WIDTHS.length; i++) {
            float ox = -dy / length * SOFT_EDGE_WIDTHS[i] / 2f;
            float oy = dx / length * SOFT_EDGE_WIDTHS[i] / 2f;
            float[] line = softEdges[i];
            line[softEdgeValues] = ax + ox;
            line[softEdgeValues + 1] = ay + oy;
            line[softEdgeValues + 2] = bx + ox;
            line[softEdgeValues + 3] = by + oy;
        }
        softEdgeValues += 4;
    }

    private boolean isLitWall(int x, int y) {
        return view != null && x >= 0 && y >= 0 && x < litWallsWidth
                && y * litWallsWidth + x < litWalls.length && litWalls[y * litWallsWidth + x];
    }

    private boolean isEntityShown(boolean[][] fogRef, EntitySnap e) {
        return FogRenderPolicy.shouldDrawEntity(fogRef, view, e.type, e.x, e.y, FIELDSIZE)
                || isLitWall(e.x / FIELDSIZE, e.y / FIELDSIZE);
    }

    /**
     * Zeichnet die Welt direkt in die beiden HWUI-RenderNodes (1 Texel = 1
     * Weltpixel): Basis opak in den Base-Kanal, Overlay transparent in den
     * Overlay-Kanal. HWUI rastersiert beide DisplayLists auf der GPU in
     * external-OES-SurfaceTextures; der GL-Renderer blendet die Basis in die
     * Szene, führt die GPU-Beleuchtung aus, komponiert das Overlay darüber
     * und übernimmt Vignette/Korn/Niedrig-HP. Kein Software-Bitmap.
     */
    private void renderLowResWorld(char[][] mapRef, boolean[][] fogRef,
                                   int playerX, int playerY,
                                   MainModel.Richtung playerOrient,
                                   PlayerSnap ps, long nowMillis) {
        if (shaderFrame.hasUnconsumedFrame()) {
            return;
        }
        int lowW = ShaderPipelineMath.frameWidth(worldW);
        int lowH = ShaderPipelineMath.frameHeight(worldH);
        float lowHp = ps != null
                ? ShaderPipelineMath.lowHpAmount(ps.hp, ps.maxHp, nowMillis)
                : 0f;
        lightingBuffer.clear();
        if (lightingEnabled) {
            ensureGlowBitmaps();
            buildLightingBuffer(mapRef, fogRef, playerX, playerY, playerOrient);
        }
        int lmW = ViewportMath.lightmapWidth(worldW, worldH, LIGHTMAP_H);
        Canvas frameCanvas = shaderFrame.beginFrame(lowW, lowH, lowHp,
                lightingEnabled, pixelGridEnabled, nowMillis);
        if (frameCanvas == null) {
            return;
        }
        if (!shaderFrame.getLightingState().publish(lightingEnabled,
                BiomeArt.ambient(biome), lmW, LIGHTMAP_H, lowW, lowH, lightingBuffer)) {
            shaderFrame.cancelFrame();
            return;
        }
        try {
            frameCanvas.drawColor(VOID_COLOR);
            frameCanvas.save();
            frameCanvas.clipRect(0f, 0f, worldW, worldH);
            drawWorldBase(frameCanvas, mapRef, fogRef, playerX, playerY,
                    nowMillis, true);
            frameCanvas.restore();
        } catch (RuntimeException e) {
            shaderFrame.cancelFrame();
            throw e;
        }
        shaderFrame.endFrame();

        Canvas overlayCanvas = shaderFrame.beginOverlayFrame(lowW, lowH);
        if (overlayCanvas == null) {
            return;
        }
        try {
            overlayCanvas.drawColor(0, PorterDuff.Mode.CLEAR);
            overlayCanvas.save();
            overlayCanvas.clipRect(0f, 0f, worldW, worldH);
            drawWorldOverlay(overlayCanvas, mapRef, fogRef, nowMillis);
            overlayCanvas.restore();
        } catch (RuntimeException e) {
            shaderFrame.cancelFrame();
            throw e;
        }
        shaderFrame.endOverlayFrame();
    }

    /**
     * Cache für die dynamische Weltsicht: Höhe zeigt 10 Tiles, Breite folgt
     * dem tatsächlichen View-Seitenverhältnis (volle Fläche, randlos).
     */
    private void ensureViewportMetrics(int w, int h) {
        if (w == viewportContentW && h == viewportContentH) {
            return;
        }
        viewportContentW = w;
        viewportContentH = h;
        viewportScale = ViewportMath.scale(w, h);
        worldW = ViewportMath.worldWidth(w, h);
        worldH = ViewportMath.worldHeight(w, h);
    }

    private void updateViewport(int px, int py) {
        float centerX = px + FIELDSIZE / 2f;
        float centerY = py + FIELDSIZE / 2f;
        viewportx = Math.round(ViewportMath.viewportX(centerX, worldW));
        viewporty = Math.round(ViewportMath.viewportY(centerY, worldH));
    }

    private void updateCaches(char[][] mapRef, boolean[][] fog, boolean[][] unseen,
                              int dGen, int fGen) {
        int mw = mapRef[0].length;
        int mh = mapRef.length;
        boolean lightContextChanged = false;
        boolean dungeonChanged = false;
        if (dungeonBitmap == null || cachedMapW != mw || cachedMapH != mh
                || cachedDungeonGeneration != dGen) {
            if (dungeonBitmap != null && (cachedMapW != mw || cachedMapH != mh)) {
                dungeonBitmap.recycle();
                dungeonBitmap = null;
            }
            if (dungeonBitmap == null) {
                dungeonBitmap = Bitmap.createBitmap(mw * FIELDSIZE, mh * FIELDSIZE, Bitmap.Config.ARGB_8888);
            } else {
                dungeonBitmap.eraseColor(Color.TRANSPARENT);
            }
            Canvas c = new Canvas(dungeonBitmap);
            torchTiles = LightingLayout.torchTiles(mapRef);
            if (biome == Biome.HOEHLEN) {
                // Finsternis: nur jede dritte Fackel brennt.
                List<int[]> sparse = new ArrayList<>();
                for (int i = 0; i < torchTiles.size(); i += 3) {
                    sparse.add(torchTiles.get(i));
                }
                torchTiles = sparse;
            }
            paintDungeon(c, mapRef, mw, mh);
            cachedMapW = mw;
            cachedMapH = mh;
            cachedDungeonGeneration = dGen;
            lightContextChanged = true;
            dungeonChanged = true;
        }
        long signature = LightOcclusion.occluderSignature(mapRef);
        if (signature != occluderSignature) {
            occluderSignature = signature;
            lightContextChanged = true;
        }
        if (lightContextChanged) {
            clearLightMaskCaches();
        }

        boolean rememberedDimsChanged = rememberedDungeonBitmap != null
                && (rememberedDungeonBitmap.getWidth() != mw * FIELDSIZE
                || rememberedDungeonBitmap.getHeight() != mh * FIELDSIZE);
        if (rememberedDimsChanged) {
            rememberedDungeonBitmap.recycle();
            rememberedDungeonBitmap = null;
        }
        if (dungeonBitmap != null && (dungeonChanged || rememberedDungeonBitmap == null)) {
            if (rememberedDungeonBitmap == null) {
                rememberedDungeonBitmap = Bitmap.createBitmap(mw * FIELDSIZE,
                        mh * FIELDSIZE, Bitmap.Config.ARGB_8888);
            } else {
                rememberedDungeonBitmap.eraseColor(Color.TRANSPARENT);
            }
            // Statische, abgedunkelte Architektur: keine Entities, Flammen,
            // Atmosphaere oder dynamischen Lichtquellen aus dem Live-Frame.
            Canvas rememberedCanvas = new Canvas(rememberedDungeonBitmap);
            rememberedCanvas.drawBitmap(dungeonBitmap, 0f, 0f, rememberedPaint);
        }

        boolean fogDimsChanged = fogBitmap != null
                && (fogBitmap.getWidth() != mw || fogBitmap.getHeight() != mh);
        if (fog != null && (dungeonChanged || fogBitmap == null || fogDimsChanged
                || cachedFogGeneration != fGen)) {
            if (fogBitmap != null && fogDimsChanged) {
                fogBitmap.recycle();
                fogBitmap = null;
            }
            if (fogBitmap == null) {
                // 1 Pixel pro Tile: bilineares Hochskalieren auf Map-Größe
                // erzeugt weiche, gefeatherte Nebelkanten.
                fogBitmap = Bitmap.createBitmap(mw, mh, Bitmap.Config.ARGB_8888);
            }
            int[] pixels = new int[mw * mh];
            for (int y = 0; y < mh; y++) {
                int rowOff = y * mw;
                for (int x = 0; x < mw; x++) {
                    int state = FogRenderPolicy.stateAt(fog, unseen, x, y);
                    if (state == FogRenderPolicy.UNSEEN) {
                        pixels[rowOff + x] = FOG_COLOR;
                    }
                }
            }
            fogBitmap.setPixels(pixels, 0, mw, 0, 0, mw, mh);
            cachedFogGeneration = fGen;
        }
    }

    /**
     * Zeichnet den kompletten Dungeon einmalig in den Cache: Basiskacheln,
     * Bodendeko (Tönung, Risse, Pfützen, Moos, Geröll), 2.5D-Wandschattierung
     * und Kontakt-AO bzw. Wurfschatten an Wandkanten. Läuft nur beim
     * Cache-Aufbau, nicht pro Frame.
     */
    private void paintDungeon(Canvas c, char[][] mapRef, int mw, int mh) {
        final Biome area = biome;
        final boolean dungeonLook = area == Biome.KERKER;
        Bitmap[] floors = new Bitmap[BiomeArt.FLOOR_VARIANTS];
        Bitmap[] walls = new Bitmap[BiomeArt.WALL_VARIANTS];
        for (int i = 0; !dungeonLook && i < floors.length; i++) {
            floors[i] = artBitmap(BiomeArt.floor(area, i));
        }
        for (int i = 0; !dungeonLook && i < walls.length; i++) {
            walls[i] = artBitmap(BiomeArt.wall(area, i));
        }
        // 1) Basiskacheln
        for (int y = 0; y < mh; y++) {
            for (int x = 0; x < mw; x++) {
                // Saeulen stehen auf Boden und werden spaeter als Figur gemalt.
                Bitmap tile = mapRef[y][x] == '*' && !DungeonDecor.isPillar(mapRef, x, y)
                        ? wallimage : groundimage;
                if (!dungeonLook) {
                    int h = DungeonDecor.hash(x, y, 800) >>> 1;
                    tile = mapRef[y][x] == '*' && !DungeonDecor.isPillar(mapRef, x, y)
                            ? walls[h % walls.length] : floors[h % floors.length];
                }
                if (tile == null) {
                    continue;
                }
                tileDst.set(x * FIELDSIZE, y * FIELDSIZE, (x + 1) * FIELDSIZE, (y + 1) * FIELDSIZE);
                c.drawBitmap(tile, null, tileDst, tileContrastPaint);
            }
        }

        Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        fill.setStyle(Paint.Style.FILL);
        Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(1f);
        RectF oval = new RectF();

        RoomPainter rooms = new RoomPainter(c, FIELDSIZE);
        RoomThemes.Theme[][] themes = roomThemes;
        if (dungeonLook) {
            rooms.tint(mapRef, themes, themeLevel);
        }

        // 2) Bodendeko
        for (int y = 0; y < mh; y++) {
            for (int x = 0; x < mw; x++) {
                if (mapRef[y][x] != ' ' || !dungeonLook) {
                    continue;
                }
                int px = x * FIELDSIZE;
                int py = y * FIELDSIZE;

                int tint = DungeonDecor.floorTint(x, y);
                if (tint != 0) {
                    fill.setColor(tint > 0 ? Color.WHITE : Color.BLACK);
                    fill.setAlpha(Math.abs(tint));
                    c.drawRect(px, py, px + FIELDSIZE, py + FIELDSIZE, fill);
                }

                if (DungeonDecor.hasCrack(x, y)) {
                    float h1 = DungeonDecor.hash01(x, y, 101);
                    float h2 = DungeonDecor.hash01(x, y, 102);
                    int sx = px + 6 + Math.round(h1 * 24f);
                    int sy = py + 6 + Math.round(h2 * 24f);
                    int ex = sx + (h1 < 0.5f ? 10 : -10);
                    int ey = sy + (h2 < 0.5f ? 9 : -9);
                    int mx = (sx + ex) / 2 + Math.round((h1 - 0.5f) * 4f);
                    int my = (sy + ey) / 2 + Math.round((h2 - 0.5f) * 4f);
                    line.setColor(0x66000000);
                    c.drawLine(sx, sy, mx, my, line);
                    c.drawLine(mx, my, ex, ey, line);
                }

                if (DungeonDecor.hasPuddle(x, y, mapRef)) {
                    float hx = DungeonDecor.hash01(x, y, 301);
                    float hy = DungeonDecor.hash01(x, y, 302);
                    float pcx = px + 20f + (hx - 0.5f) * 6f;
                    float pcy = py + 20f + (hy - 0.5f) * 6f;
                    float pw = 20f + DungeonDecor.hash01(x, y, 303) * 8f;
                    float ph = 10f + DungeonDecor.hash01(x, y, 304) * 4f;
                    oval.set(pcx - pw / 2f, pcy - ph / 2f, pcx + pw / 2f, pcy + ph / 2f);
                    fill.setColor(0xFF1E2B36);
                    fill.setAlpha(100);
                    c.drawOval(oval, fill);
                    oval.inset(1.5f, 1.2f);
                    fill.setColor(0xFF3A5262);
                    fill.setAlpha(118);
                    c.drawOval(oval, fill);
                    oval.set(oval.left + 2f, oval.top + 1f, oval.left + 6f, oval.top + 2.5f);
                    fill.setColor(0xFFA8BECB);
                    fill.setAlpha(104);
                    c.drawOval(oval, fill);
                }

                if (DungeonDecor.hasMoss(x, y, mapRef)) {
                    for (int k = 0; k < 3; k++) {
                        float hx = DungeonDecor.hash01(x, y, 200 + k);
                        float hy = DungeonDecor.hash01(x, y, 210 + k);
                        int bx = px + 4 + (int) (hx * 26f);
                        int by = py + 4 + (int) (hy * 26f);
                        int bw = 5 + k * 2;
                        fill.setColor(k == 0 ? 0xFF46543A : 0xFF3A4733);
                        fill.setAlpha(64);
                        c.drawRect(bx, by, bx + bw, by + 3, fill);
                    }
                }

                if (DungeonDecor.hasDebris(x, y, mapRef)) {
                    int pebbles = 2 + (int) (DungeonDecor.hash01(x, y, 400) * 3f);
                    for (int k = 0; k < pebbles; k++) {
                        float hx = DungeonDecor.hash01(x, y, 401 + k);
                        float hy = DungeonDecor.hash01(x, y, 411 + k);
                        int bx = px + 4 + (int) (hx * 30f);
                        int by = py + 4 + (int) (hy * 30f);
                        int s = 1 + (k & 1);
                        fill.setColor(k == 0 ? 0xFF5E5E58 : 0xFF383834);
                        fill.setAlpha(142);
                        c.drawRect(bx, by, bx + s, by + s, fill);
                    }
                }
            }
        }

        // 3) 2.5D-Wandschattierung
        Paint wallFace = new Paint(Paint.ANTI_ALIAS_FLAG);
        wallFace.setShader(new LinearGradient(0f, 0f, 0f, 12f,
                new int[]{0x00000000, 0x26000000, 0x8C000000},
                new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
        for (int y = 0; y < mh; y++) {
            for (int x = 0; x < mw; x++) {
                if (mapRef[y][x] != '*' || DungeonDecor.isPillar(mapRef, x, y)) {
                    continue;
                }
                int px = x * FIELDSIZE;
                int py = y * FIELDSIZE;

                int tint = DungeonDecor.wallTint(x, y);
                if (tint != 0) {
                    fill.setColor(tint > 0 ? Color.WHITE : Color.BLACK);
                    fill.setAlpha(Math.abs(tint));
                    c.drawRect(px, py, px + FIELDSIZE, py + FIELDSIZE, fill);
                }

                // Leichte helle Oberkante (1–2 px)
                fill.setColor(Color.WHITE);
                fill.setAlpha(26);
                c.drawRect(px, py, px + FIELDSIZE, py + 1, fill);
                fill.setAlpha(12);
                c.drawRect(px, py + 1, px + FIELDSIZE, py + 2, fill);

                // Dezente Varianten (Mauerfuge/Blockkante)
                int variant = DungeonDecor.wallVariantCode(x, y);
                if (variant == 1) {
                    fill.setColor(Color.BLACK);
                    fill.setAlpha(28);
                    c.drawRect(px, py + 14, px + FIELDSIZE, py + 15, fill);
                } else if (variant == 2) {
                    fill.setColor(Color.BLACK);
                    fill.setAlpha(24);
                    c.drawRect(px + 18, py + 2, px + 19, py + FIELDSIZE - 1, fill);
                } else if (variant == 3) {
                    fill.setColor(Color.WHITE);
                    fill.setAlpha(14);
                    c.drawRect(px + 4, py + 18, px + FIELDSIZE - 4, py + 20, fill);
                }

                // Untere ~12 px dunkler (2.5D-Wandfront)
                c.save();
                c.translate(px, py + FIELDSIZE - 12);
                c.drawRect(0, 0, FIELDSIZE, 12, wallFace);
                c.restore();

                if (DungeonDecor.hasWallCrack(x, y)) {
                    float h1 = DungeonDecor.hash01(x, y, 501);
                    float h2 = DungeonDecor.hash01(x, y, 502);
                    int sx = px + 8 + Math.round(h1 * 24f);
                    int ex = sx + (h1 < 0.5f ? 7 : -7);
                    int ey = py + 14 + Math.round(h2 * 16f);
                    int mx = (sx + ex) / 2 + 3;
                    int my = (py + 2 + ey) / 2;
                    line.setColor(0x77000000);
                    c.drawLine(sx, py + 2, mx, my, line);
                    c.drawLine(mx, my, ex, ey, line);
                }

                if (DungeonDecor.hasWallMoss(x, y)) {
                    for (int k = 0; k < 3; k++) {
                        float hx = DungeonDecor.hash01(x, y, 600 + k);
                        float hy = DungeonDecor.hash01(x, y, 610 + k);
                        int bx = px + 3 + (int) (hx * 28f);
                        int by = py + 18 + (int) (hy * 17f);
                        int bw = 5 + k * 2;
                        fill.setColor(k == 0 ? 0xFF3E4A34 : 0xFF323C2C);
                        fill.setAlpha(64);
                        c.drawRect(bx, by, bx + bw, by + 4, fill);
                    }
                }
            }
        }

        // 4) Wurfschatten (Wand oben) + Kontakt-AO an Wandkanten auf Boden
        Paint topShadow = new Paint(Paint.ANTI_ALIAS_FLAG);
        topShadow.setShader(new LinearGradient(0f, 0f, 0f, 14f,
                0x68000000, 0x00000000, Shader.TileMode.CLAMP));
        Paint leftAo = new Paint(Paint.ANTI_ALIAS_FLAG);
        leftAo.setShader(new LinearGradient(0f, 0f, 4.5f, 0f,
                0x33000000, 0x00000000, Shader.TileMode.CLAMP));
        Paint rightAo = new Paint(Paint.ANTI_ALIAS_FLAG);
        rightAo.setShader(new LinearGradient(0f, 0f, 4.5f, 0f,
                0x00000000, 0x33000000, Shader.TileMode.CLAMP));
        Paint bottomAo = new Paint(Paint.ANTI_ALIAS_FLAG);
        bottomAo.setShader(new LinearGradient(0f, 0f, 0f, 3.5f,
                0x00000000, 0x29000000, Shader.TileMode.CLAMP));
        for (int y = 0; y < mh; y++) {
            for (int x = 0; x < mw; x++) {
                if (mapRef[y][x] == '*') {
                    continue;
                }
                int px = x * FIELDSIZE;
                int py = y * FIELDSIZE;
                if (DungeonDecor.isWall(mapRef, x, y - 1)) {
                    c.save();
                    c.translate(px, py);
                    c.drawRect(0, 0, FIELDSIZE, 14, topShadow);
                    c.restore();
                }
                if (DungeonDecor.isWall(mapRef, x, y + 1)) {
                    c.save();
                    c.translate(px, py + FIELDSIZE - 3.5f);
                    c.drawRect(0, 0, FIELDSIZE, 3.5f, bottomAo);
                    c.restore();
                }
                if (DungeonDecor.isWall(mapRef, x - 1, y)) {
                    c.save();
                    c.translate(px, py);
                    c.drawRect(0, 0, 4.5f, FIELDSIZE, leftAo);
                    c.restore();
                }
                if (DungeonDecor.isWall(mapRef, x + 1, y)) {
                    c.save();
                    c.translate(px + FIELDSIZE - 4.5f, py);
                    c.drawRect(0, 0, 4.5f, FIELDSIZE, rightAo);
                    c.restore();
                }
            }
        }

        paintArchitecture(c, mapRef, mw, mh);
        paintTerrain(c, mapRef, area);

        Set<Integer> takenWalls = new HashSet<>();
        if (torchTiles != null) {
            for (int[] t : torchTiles) {
                takenWalls.add(t[1] * mw + t[0]);
            }
        }
        for (DungeonProps.Prop p : DungeonProps.wallProps(mapRef, torchTiles)) {
            takenWalls.add(p.y * mw + p.x);
        }
        if (!dungeonLook) {
            return;
        }
        rooms.decorate(mapRef, themes, takenWalls);

        // 5) Dungeon-/Gefängnis-Props (über Dekor/AO, unter Entities/Beleuchtung)
        paintProps(c, mapRef);
    }

    private static Bitmap artBitmap(int[] pixels) {
        return Bitmap.createBitmap(pixels, BiomeArt.SIZE, BiomeArt.SIZE, Bitmap.Config.ARGB_8888);
    }

    /** Gefahren und Gebiets-Deko, statisch ins Cache-Bitmap gebacken. */
    private void paintTerrain(Canvas c, char[][] mapRef, Biome area) {
        char[][] terrain = terrainSnap;
        Paint nearest = new Paint();
        Bitmap[] hazard = new Bitmap[2];
        if (area.getHazard() != Terrain.NONE) {
            hazard[0] = artBitmap(BiomeArt.hazard(area.getHazard(), 0));
            hazard[1] = artBitmap(BiomeArt.hazard(area.getHazard(), 1));
        }
        Bitmap[] decor = {artBitmap(BiomeArt.decor(area, 0)), artBitmap(BiomeArt.decor(area, 1))};
        for (int y = 0; y < mapRef.length; y++) {
            for (int x = 0; x < mapRef[y].length; x++) {
                if (mapRef[y][x] == '*' || mapRef[y][x] == 'D') {
                    continue;
                }
                tileDst.set(x * FIELDSIZE, y * FIELDSIZE, (x + 1) * FIELDSIZE, (y + 1) * FIELDSIZE);
                int h = DungeonDecor.hash(x, y, 810) >>> 1;
                if (y < terrain.length && x < terrain[y].length && terrain[y][x] != Terrain.NONE
                        && hazard[0] != null) {
                    c.drawBitmap(hazard[h % 2], null, tileDst, nearest);
                } else if (area != Biome.KERKER && h % 11 == 0) {
                    c.drawBitmap(decor[(h / 11) % 2], null, tileDst, nearest);
                }
            }
        }
    }

    /** Einziger bewegter Teil der Gefahren: Vorwarnung und ausgefahrene Stacheln. */
    private void drawSpikes(Canvas canvas, boolean[][] fogRef) {
        List<int[]> tiles = spikeTiles;
        Terrain.Spikes state = Terrain.spikes(hazardClock);
        if (tiles.isEmpty() || state == Terrain.Spikes.IDLE) {
            return;
        }
        if (spikeWarnTile == null) {
            spikeWarnTile = artBitmap(BiomeArt.spikes(false));
            spikeUpTile = artBitmap(BiomeArt.spikes(true));
        }
        Bitmap tile = state == Terrain.Spikes.UP ? spikeUpTile : spikeWarnTile;
        for (int i = 0; i < tiles.size(); i++) {
            int x = tiles.get(i)[0];
            int y = tiles.get(i)[1];
            float left = x * FIELDSIZE - viewportx;
            float top = y * FIELDSIZE - viewporty;
            if (fogRef != null && y < fogRef.length && x < fogRef[y].length && fogRef[y][x]) {
                continue;
            }
            tempRect.set(left, top, left + FIELDSIZE, top + FIELDSIZE);
            canvas.drawBitmap(tile, null, tempRect, spritePaint);
        }
    }

    /** Name des Gebiets beim Betreten der Ebene. */
    private void drawBiomeBanner(Canvas canvas, int w, int h, long now) {
        long age = now - bannerStart;
        if (bannerStart < 0 || age < 0 || age > BANNER_MS) {
            return;
        }
        float fade = Math.min(1f, Math.min(age / 300f, (BANNER_MS - age) / 600f));
        float density = getResources().getDisplayMetrics().density;
        float y = h * 0.28f;
        bannerPaint.setColor(Color.BLACK);
        bannerPaint.setAlpha((int) (150 * fade));
        canvas.drawRect(0, y - 34 * density, w, y + 26 * density, bannerPaint);
        bannerPaint.setTextAlign(Paint.Align.CENTER);
        bannerPaint.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        bannerPaint.setColor(UiStyle.GOLD);
        bannerPaint.setAlpha((int) (255 * fade));
        bannerPaint.setTextSize(28 * density);
        canvas.drawText(bannerTitle, w / 2f, y, bannerPaint);
        bannerPaint.setColor(UiStyle.TEXT);
        bannerPaint.setAlpha((int) (255 * fade));
        bannerPaint.setTextSize(13 * density);
        canvas.drawText(bannerHint, w / 2f, y + 19 * density, bannerPaint);
    }

    /**
     * Saeulen und Torboegen, allein aus der Kartenform abgeleitet. Gemalt als
     * grobe Pixelbloecke (Raster 16x16 je Kachel), ohne Kantenglaettung.
     */
    private void paintArchitecture(Canvas c, char[][] mapRef, int mw, int mh) {
        Paint block = new Paint();
        for (int y = 0; y < mh; y++) {
            for (int x = 0; x < mw; x++) {
                if (DungeonDecor.isPillar(mapRef, x, y)) {
                    // Schatten, Sockel, Schaft mit Licht von links, Kapitell
                    pixels(c, block, x, y, 3, 12, 12, 4, 0x70000000);
                    pixels(c, block, x, y, 2, 11, 12, 4, 0xFF34322F);
                    pixels(c, block, x, y, 3, 11, 10, 1, 0xFF77736A);
                    pixels(c, block, x, y, 4, 4, 8, 8, 0xFF55524C);
                    pixels(c, block, x, y, 5, 4, 2, 8, 0xFF8A867B);
                    pixels(c, block, x, y, 10, 4, 2, 8, 0xFF38362F);
                    pixels(c, block, x, y, 4, 8, 8, 1, 0xFF2A2926);
                    pixels(c, block, x, y, 2, 1, 12, 4, 0xFF46433E);
                    pixels(c, block, x, y, 3, 1, 10, 2, 0xFF97928A);
                    pixels(c, block, x, y, 2, 4, 12, 1, 0xFF1F1E1C);
                    continue;
                }
                int axis = DungeonDecor.archway(mapRef, x, y);
                if (axis == 1) {
                    // Durchgang waagrecht: Pfosten oben/unten, Schwelle senkrecht
                    pixels(c, block, x, y, 6, 3, 4, 10, 0xFF5B574E);
                    pixels(c, block, x, y, 6, 7, 4, 1, 0xFF34322F);
                    for (int side = 0; side < 2; side++) {
                        int v = side == 0 ? 0 : 12;
                        pixels(c, block, x, y, 3, v, 10, 4, 0xFF8A867B);
                        pixels(c, block, x, y, 3, side == 0 ? 3 : 12, 10, 1, 0xFF1F1E1C);
                        pixels(c, block, x, y, 7, v, 1, 4, 0xFF45423C);
                    }
                } else if (axis == 2) {
                    pixels(c, block, x, y, 3, 6, 10, 4, 0xFF5B574E);
                    pixels(c, block, x, y, 7, 6, 1, 4, 0xFF34322F);
                    for (int side = 0; side < 2; side++) {
                        int u = side == 0 ? 0 : 12;
                        pixels(c, block, x, y, u, 3, 4, 10, 0xFF8A867B);
                        pixels(c, block, x, y, side == 0 ? 3 : 12, 3, 1, 10, 0xFF1F1E1C);
                        pixels(c, block, x, y, u, 7, 4, 1, 0xFF45423C);
                    }
                }
            }
        }
    }

    private void pixels(Canvas c, Paint paint, int tileX, int tileY,
                        int u, int v, int w, int h, int color) {
        paint.setColor(color);
        int left = tileX * FIELDSIZE;
        int top = tileY * FIELDSIZE;
        c.drawRect(left + u * FIELDSIZE / 16, top + v * FIELDSIZE / 16,
                left + (u + w) * FIELDSIZE / 16, top + (v + h) * FIELDSIZE / 16, paint);
    }

    private void paintProps(Canvas c, char[][] mapRef) {
        if (propsimage == null || mapRef == null) {
            return;
        }
        List<DungeonProps.Prop> floorProps = DungeonProps.floorProps(mapRef);
        for (int i = 0; i < floorProps.size(); i++) {
            drawProp(c, floorProps.get(i));
        }
        List<DungeonProps.Prop> wallProps = DungeonProps.wallProps(mapRef, torchTiles);
        for (int i = 0; i < wallProps.size(); i++) {
            drawProp(c, wallProps.get(i));
        }
    }

    private void drawProp(Canvas c, DungeonProps.Prop p) {
        int col = p.frame % DungeonProps.SHEET_COLS;
        int row = p.frame / DungeonProps.SHEET_COLS;
        if (col < 0 || col >= propsimage.length || row < 0
                || propsimage[col] == null || row >= propsimage[col].length) {
            return;
        }
        Bitmap bmp = propsimage[col][row];
        if (bmp == null) {
            return;
        }
        spriteDst.set(p.x * FIELDSIZE, p.y * FIELDSIZE,
                (p.x + 1) * FIELDSIZE, (p.y + 1) * FIELDSIZE);
        propsPaint.setAlpha(p.isWallProp() ? WALL_PROP_ALPHA : FLOOR_PROP_ALPHA);
        c.drawBitmap(bmp, null, spriteDst, propsPaint);
    }

    private void drawTorches(Canvas canvas, char[][] mapRef, boolean[][] fogRef, long now) {
        if (torchimage == null || torchTiles.isEmpty() || fogRef == null) {
            return;
        }
        Bitmap flame = frame1D(torchimage, LightingLayout.flameFrame(now, LightingLayout.FLAME_FPS));
        if (flame == null) {
            return;
        }
        for (int i = 0; i < torchTiles.size(); i++) {
            int[] t = torchTiles.get(i);
            float wx = t[0] * FIELDSIZE - viewportx;
            float wy = t[1] * FIELDSIZE - viewporty;
            if (wx < -FIELDSIZE || wx > worldW + FIELDSIZE
                    || wy < -FIELDSIZE || wy > worldH + FIELDSIZE) {
                continue;
            }
            if (!LightingLayout.isTorchLit(t[0], t[1], mapRef, fogRef)) {
                continue;
            }
            spriteDst.set(wx + 10f, wy, wx + 30f, wy + FIELDSIZE);
            canvas.drawBitmap(flame, null, spriteDst, spritePaint);
        }
    }

    private void ensureLightBitmaps() {
        ensureGlowBitmaps();
        int lmW = ViewportMath.lightmapWidth(worldW, worldH, LIGHTMAP_H);
        if (lightBitmap == null || lightBitmap.getWidth() != lmW
                || lightBitmap.getHeight() != LIGHTMAP_H) {
            if (lightBitmap != null) {
                lightBitmap.recycle();
                lightBitmap = null;
                lightCanvas = null;
                // Seitenverhältnis geändert: laufende Masken-Epochen verwerfen.
                clearLightMaskCaches();
            }
            lightBitmap = Bitmap.createBitmap(lmW, LIGHTMAP_H, Bitmap.Config.ARGB_8888);
            lightCanvas = new Canvas(lightBitmap);
        }
    }

    private void ensureGlowBitmaps() {
        if (torchGlowBitmap != null) {
            return;
        }
        torchGlowBitmap = createRadialBitmap(96,
                new int[]{0xCCFFB347, 0x55FF8A1E, 0x00FF8A1E},
                new float[]{0f, 0.45f, 1f});
        goldGlowBitmap = createRadialBitmap(64,
                new int[]{0xCCFFD24A, 0x44FFB030, 0x00FFB030},
                new float[]{0f, 0.45f, 1f});
        heartGlowBitmap = createRadialBitmap(64,
                new int[]{0xCCFF6E7E, 0x44FF3A50, 0x00FF3A50},
                new float[]{0f, 0.45f, 1f});
        smokeBitmap = createRadialBitmap(48,
                new int[]{0xCCB8C6D8, 0x55A0B0C8, 0x00A0B0C8},
                new float[]{0f, 0.45f, 1f});
        dustPuffBitmap = createRadialBitmap(32,
                new int[]{0xCCB8AC98, 0x44B0A490, 0x00B0A490},
                new float[]{0f, 0.5f, 1f});
        mistBitmap = createMistBitmap();
        maskPaint.setXfermode(dstOut);
    }

    /** Breite, sehr weiche Nebelschliere (128x64, radial + vertikal gestaucht). */
    private static Bitmap createMistBitmap() {
        int w = 128;
        int h = 64;
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new RadialGradient(w / 2f, w / 2f, w / 2f,
                new int[]{0xCC9FB4CC, 0x559FB4CC, 0x009FB4CC},
                new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
        c.save();
        c.scale(1f, h / (float) w);
        c.drawCircle(w / 2f, w / 2f, w / 2f, p);
        c.restore();
        return bmp;
    }

    private static Bitmap createRadialBitmap(int size, int[] colors, float[] stops) {
        Bitmap bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        float r = size / 2f;
        p.setShader(new RadialGradient(r, r, r, colors, stops, Shader.TileMode.CLAMP));
        c.drawCircle(r, r, r, p);
        return bmp;
    }

    private static Bitmap createMaskBitmap(byte[] mask, int color) {
        int size = LIGHT_MASK_SIZE;
        int[] pixels = new int[mask.length];
        int r = Color.red(color);
        int g = Color.green(color);
        int b = Color.blue(color);
        for (int i = 0; i < mask.length; i++) {
            int a = mask[i] & 0xFF;
            if (a != 0) {
                pixels[i] = Color.argb(a, r, g, b);
            }
        }
        Bitmap bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        bmp.setPixels(pixels, 0, size, 0, 0, size, size);
        return bmp;
    }

    private static long torchMaskKey(int tileX, int tileY) {
        return LightMaskKey.torchKey(tileX, tileY);
    }

    private Bitmap getTorchMask(char[][] mapRef, int tileX, int tileY) {
        long key = torchMaskKey(tileX, tileY);
        Bitmap cached = torchMaskCache.get(key);
        if (cached != null && !cached.isRecycled()) {
            return cached;
        }
        torchMaskPending.pruneExpired(SystemClock.uptimeMillis(), MASK_PENDING_TIMEOUT_MS);
        requestTorchMask(mapRef, tileX, tileY);
        ensureFallbackMasks();
        return torchFallbackMask;
    }

    /**
     * Liefert die Spielermaske und setzt {@link #playerMaskWorldX}/{@code Y}
     * auf die Weltposition, für die sie berechnet wurde: Schatten bleiben so
     * an der Welt verankert. Bei einem Cache-Miss dient die letzte echte Maske
     * derselben Richtung in höchstens einem Tile Abstand; nur ohne sie folgt
     * der unoccludierte Fallback an der aktuellen Heldenposition.
     */
    private Bitmap getPlayerMask(char[][] mapRef, int playerX, int playerY,
                                 MainModel.Richtung orient) {
        int subX = LightMaskKey.subStep(playerX, FIELDSIZE);
        int subY = LightMaskKey.subStep(playerY, FIELDSIZE);
        int idx = LightMaskKey.dirIndex(orient);
        PlayerMask mask = playerMaskCache.get(LightMaskKey.playerKey(subX, subY, orient));
        if (mask != null) {
            lastPlayerMasks[idx] = mask;
        } else {
            playerMaskPending.pruneExpired(SystemClock.uptimeMillis(), MASK_PENDING_TIMEOUT_MS);
            requestPlayerMask(mapRef, subX, subY, orient);
            PlayerMask last = lastPlayerMasks[idx];
            if (last != null && LightMaskKey.isReusable(last.subX, last.subY, subX, subY)) {
                mask = last;
            }
        }
        if (mask != null) {
            playerMaskWorldX = LightMaskKey.subOrigin(mask.subX) * FIELDSIZE;
            playerMaskWorldY = LightMaskKey.subOrigin(mask.subY) * FIELDSIZE;
            return mask.bitmap;
        }
        ensureFallbackMasks();
        playerMaskWorldX = playerX + FIELDSIZE / 2f;
        playerMaskWorldY = playerY + FIELDSIZE / 2f;
        return playerFallbackMasks[idx];
    }

    private void requestTorchMask(char[][] mapRef, final int tileX, final int tileY) {
        if (maskDetached) {
            return;
        }
        final char[][] snapshot = snapshotMapForWorker(mapRef);
        if (snapshot == null) {
            return;
        }
        final long key = torchMaskKey(tileX, tileY);
        final long requestId = torchMaskPending.begin(key, SystemClock.uptimeMillis());
        if (requestId == 0L) {
            return;
        }
        final int epoch = maskEpoch;
        // Fackel sitzt auf dem Wand-Tile; Flammenursprung leicht unter Tile-Mitte.
        final float ox = tileX + 0.5f;
        final float oy = tileY + 0.3f;
        boolean submitted = submitMaskTask(new Runnable() {
            @Override
            public void run() {
                final byte[] mask;
                try {
                    mask = LightOcclusion.computeMask(snapshot, ox, oy,
                            TORCH_LIGHT_RADIUS_TILES, LIGHT_MASK_SIZE, TORCH_OCCLUSION_STRENGTH);
                } catch (Throwable t) {
                    mainHandler.post(new Runnable() {
                        @Override
                        public void run() {
                            torchMaskPending.complete(key, requestId);
                            postInvalidate();
                        }
                    });
                    return;
                }
                mainHandler.post(new Runnable() {
                    @Override
                    public void run() {
                        // Abschluss immer verbuchen (auch bei alter Epoche),
                        // damit kein Key dauerhaft in pending haengen bleibt;
                        // die Request-ID schuetzt neuere Anfragen desselben Keys.
                        torchMaskPending.complete(key, requestId);
                        if (epoch != maskEpoch || maskDetached) {
                            return;
                        }
                        putTorchMask(key, createMaskBitmap(mask, TORCH_LIGHT_COLOR));
                        postInvalidate();
                    }
                });
            }
        });
        if (!submitted) {
            torchMaskPending.complete(key, requestId);
        }
    }

    /**
     * Höchstens eine Spieleranfrage ist unterwegs: Solange sie läuft, wird
     * nichts eingereiht; der nächste Draw danach fragt die dann aktuelle
     * Position an (latest wins).
     */
    private void requestPlayerMask(char[][] mapRef, final int subX, final int subY,
                                   MainModel.Richtung orient) {
        if (maskDetached) {
            return;
        }
        final char[][] snapshot = snapshotMapForWorker(mapRef);
        if (snapshot == null) {
            return;
        }
        final long key = LightMaskKey.playerKey(subX, subY, orient);
        final long requestId = playerMaskPending.begin(key, SystemClock.uptimeMillis());
        if (requestId == 0L) {
            return;
        }
        final int epoch = maskEpoch;
        final int dirIdx = LightMaskKey.dirIndex(orient);
        final float ox = LightMaskKey.subOrigin(subX);
        final float oy = LightMaskKey.subOrigin(subY);
        final float dirX = HeroLightCone.dirX(orient);
        final float dirY = HeroLightCone.dirY(orient);
        boolean submitted = submitMaskTask(new Runnable() {
            @Override
            public void run() {
                final byte[] mask;
                try {
                    mask = LightOcclusion.computeHeroMask(snapshot, ox, oy,
                            PLAYER_LIGHT_RADIUS_TILES, PLAYER_CONE_RADIUS_TILES,
                            PLAYER_CONE_HALF_ANGLE_DEG, dirX, dirY,
                            PLAYER_CONE_STRENGTH, LIGHT_MASK_SIZE,
                            PLAYER_OCCLUSION_STRENGTH);
                } catch (Throwable t) {
                    mainHandler.post(new Runnable() {
                        @Override
                        public void run() {
                            playerMaskPending.complete(key, requestId);
                            postInvalidate();
                        }
                    });
                    return;
                }
                mainHandler.post(new Runnable() {
                    @Override
                    public void run() {
                        // Abschluss immer verbuchen (auch bei alter Epoche),
                        // damit kein Key dauerhaft in pending haengen bleibt;
                        // die Request-ID schuetzt neuere Anfragen desselben Keys.
                        playerMaskPending.complete(key, requestId);
                        if (epoch != maskEpoch || maskDetached) {
                            return;
                        }
                        PlayerMask result = new PlayerMask(
                                createMaskBitmap(mask, PLAYER_LIGHT_COLOR), subX, subY);
                        lastPlayerMasks[dirIdx] = result;
                        putPlayerMask(key, result);
                        postInvalidate();
                    }
                });
            }
        });
        if (!submitted) {
            playerMaskPending.complete(key, requestId);
        }
    }

    private char[][] snapshotMapForWorker(char[][] mapRef) {
        if (maskMapSnapshot == null) {
            if (mapRef == null) {
                return null;
            }
            char[][] copy = new char[mapRef.length][];
            for (int y = 0; y < mapRef.length; y++) {
                char[] row = mapRef[y];
                copy[y] = row == null ? null : row.clone();
            }
            maskMapSnapshot = copy;
        }
        return maskMapSnapshot;
    }

    private boolean submitMaskTask(Runnable task) {
        if (maskDetached) {
            return false;
        }
        if (maskExecutor == null) {
            maskExecutor = Executors.newSingleThreadExecutor(runnable -> {
                Thread t = new Thread(runnable, "ForsakenLightMask");
                t.setDaemon(true);
                return t;
            });
        }
        try {
            maskExecutor.execute(task);
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }

    private void putTorchMask(long key, Bitmap bmp) {
        if (bmp == null) {
            return;
        }
        torchMaskCache.put(key, bmp);
        // Alte Masken nicht recyclen: der GL-Thread kann noch einen
        // veröffentlichten Snapshot mit dieser Bitmap hochladen; GC sammelt
        // sie ein, sobald weder Cache noch Snapshot sie referenzieren.
        while (torchMaskCache.size() > MAX_TORCH_MASKS) {
            Iterator<Map.Entry<Long, Bitmap>> it = torchMaskCache.entrySet().iterator();
            it.next();
            it.remove();
        }
    }

    private void putPlayerMask(long key, PlayerMask mask) {
        playerMaskCache.put(key, mask);
        while (playerMaskCache.size() > MAX_PLAYER_MASKS) {
            Iterator<Map.Entry<Long, PlayerMask>> it = playerMaskCache.entrySet().iterator();
            it.next();
            it.remove();
        }
    }

    private void clearLightMaskCaches() {
        maskEpoch++;
        torchMaskPending.clear();
        playerMaskPending.clear();
        maskMapSnapshot = null;
        // Masken nicht recyclen (GL-Snapshot/Texture-Upload kann noch
        // referenzieren); GC uebernimmt. Fallback-Masken bleiben erhalten.
        torchMaskCache.clear();
        playerMaskCache.clear();
        Arrays.fill(lastPlayerMasks, null);
    }

    private void detachMaskWorker() {
        maskDetached = true;
        clearLightMaskCaches();
        occluderSignature = Long.MIN_VALUE;
        ExecutorService ex = maskExecutor;
        maskExecutor = null;
        if (ex != null) {
            ex.shutdownNow();
        }
    }

    private static int clampAlpha(float v) {
        return Math.max(0, Math.min(255, Math.round(v)));
    }

    private void cutMaskLight(Bitmap mask, float cx, float cy, float radius, float intensity,
                              float lx, float ly) {
        float rx = cx * lx;
        float ry = cy * ly;
        float rrX = radius * lx;
        float rrY = radius * ly;
        lightDstRect.set(rx - rrX, ry - rrY, rx + rrX, ry + rrY);
        maskPaint.setAlpha(clampAlpha(255f * intensity));
        lightCanvas.drawBitmap(mask, null, lightDstRect, maskPaint);
    }

    /**
     * Baut die GPU-Beleuchtungsquellen für den aktuellen Frame in den
     * wiederverwendeten {@link #lightingBuffer}: Cutouts (Spielermaske +
     * sichtbare, beleuchtete Fackeln) in Lightmap-Koordinaten sowie additive
     * Quellen (Fackelmasken, Kern-Glows, Spielermaske) in Welt-Low-Res-
     * Koordinaten. Spiegelt die Reihenfolge/Culling-Regeln von
     * {@link #drawLighting}, ohne ein Software-{@code lightBitmap} anzulegen.
     */
    private void buildLightingBuffer(char[][] mapRef, boolean[][] fogRef,
                                     int playerX, int playerY,
                                     MainModel.Richtung playerOrient) {
        float lightScale = WorldLightingState.lightmapScale(LIGHTMAP_H, worldH);
        if (!(lightScale > 0f)) {
            return;
        }
        Bitmap pMask = getPlayerMask(mapRef, playerX, playerY, playerOrient);
        float pcx = playerMaskWorldX - viewportx;
        float pcy = playerMaskWorldY - viewporty;
        boolean fallbackMask = isPlayerFallbackMask(pMask);
        float playerR = (fallbackMask ? PLAYER_FALLBACK_RADIUS_TILES
                : PLAYER_CONE_RADIUS_TILES) * FIELDSIZE;
        boolean playerUsable = pMask != null && !pMask.isRecycled();
        if (playerUsable) {
            lightingBuffer.addScaledCutout(pMask, pcx, pcy, playerR,
                    255f, lightScale);
        }

        boolean torchesVisible = fogRef != null && !torchTiles.isEmpty();
        float maxTorchR = TORCH_LIGHT_RADIUS_TILES * FIELDSIZE;
        if (torchesVisible) {
            for (int i = 0; i < torchTiles.size(); i++) {
                int[] t = torchTiles.get(i);
                float tcx = t[0] * FIELDSIZE - viewportx + FIELDSIZE / 2f;
                float tcy = t[1] * FIELDSIZE - viewporty + 12f;
                if (tcx < -maxTorchR || tcx > worldW + maxTorchR
                        || tcy < -maxTorchR || tcy > worldH + maxTorchR) {
                    continue;
                }
                if (!LightingLayout.isTorchLit(t[0], t[1], mapRef, fogRef)) {
                    continue;
                }
                Bitmap tm = getTorchMask(mapRef, t[0], t[1]);
                if (tm != null && !tm.isRecycled()) {
                    lightingBuffer.addScaledCutout(tm, tcx, tcy, maxTorchR,
                            TORCH_OVERLAY_INTENSITY * 255f, lightScale);
                }
            }

            for (int i = 0; i < torchTiles.size(); i++) {
                int[] t = torchTiles.get(i);
                float tcx = t[0] * FIELDSIZE - viewportx + FIELDSIZE / 2f;
                float tcy = t[1] * FIELDSIZE - viewporty + 12f;
                if (tcx < -maxTorchR || tcx > worldW + maxTorchR
                        || tcy < -maxTorchR || tcy > worldH + maxTorchR) {
                    continue;
                }
                if (!LightingLayout.isTorchLit(t[0], t[1], mapRef, fogRef)) {
                    continue;
                }
                Bitmap tm = getTorchMask(mapRef, t[0], t[1]);
                if (tm != null && !tm.isRecycled()) {
                    lightingBuffer.addAdditive(tm, tcx, tcy, maxTorchR,
                            TORCH_ADD_ALPHA);
                }
                if (torchGlowBitmap != null && !torchGlowBitmap.isRecycled()) {
                    float coreR = TORCH_CORE_GLOW_RADIUS_TILES * FIELDSIZE;
                    lightingBuffer.addAdditive(torchGlowBitmap, tcx, tcy, coreR,
                            TORCH_CORE_GLOW_ALPHA);
                }
            }
        }
        if (playerUsable) {
            lightingBuffer.addAdditive(pMask, pcx, pcy, playerR, PLAYER_ADD_ALPHA);
        }
    }

    private void drawLighting(Canvas canvas, char[][] mapRef, boolean[][] fogRef,
                              int playerX, int playerY, MainModel.Richtung playerOrient) {
        ensureLightBitmaps();
        // Einheitlicher Pixelmaßstab in X und Y (quadratische Masken, kein Stretch).
        float lightScale = lightBitmap.getHeight() / worldH;
        float lx = lightScale;
        float ly = lightScale;
        lightBitmap.eraseColor(BiomeArt.ambient(biome));

        Bitmap pMask = getPlayerMask(mapRef, playerX, playerY, playerOrient);
        float pcx = playerMaskWorldX - viewportx;
        float pcy = playerMaskWorldY - viewporty;
        // Fallback-Masken sind gerichtet und decken denselben Kegelradius ab
        // wie die gecachte Maske; Erkennung per Identitaet statt ueber den
        // (kleineren) Basisradius.
        boolean fallbackMask = isPlayerFallbackMask(pMask);
        float playerR = (fallbackMask ? PLAYER_FALLBACK_RADIUS_TILES
                : PLAYER_CONE_RADIUS_TILES) * FIELDSIZE;
        cutMaskLight(pMask, pcx, pcy, playerR, 1f, lx, ly);

        boolean torchesVisible = fogRef != null && !torchTiles.isEmpty();
        float maxTorchR = TORCH_LIGHT_RADIUS_TILES * FIELDSIZE;
        if (torchesVisible) {
            for (int i = 0; i < torchTiles.size(); i++) {
                int[] t = torchTiles.get(i);
                float tcx = t[0] * FIELDSIZE - viewportx + FIELDSIZE / 2f;
                float tcy = t[1] * FIELDSIZE - viewporty + 12f;
                if (tcx < -maxTorchR || tcx > worldW + maxTorchR
                        || tcy < -maxTorchR || tcy > worldH + maxTorchR) {
                    continue;
                }
                if (!LightingLayout.isTorchLit(t[0], t[1], mapRef, fogRef)) {
                    continue;
                }
                Bitmap tm = getTorchMask(mapRef, t[0], t[1]);
                cutMaskLight(tm, tcx, tcy, maxTorchR, TORCH_OVERLAY_INTENSITY, lx, ly);
            }
        }

        lightDstRect.set(0f, 0f, worldW, worldH);
        canvas.drawBitmap(lightBitmap, null, lightDstRect, lightPaint);

        // Additive farbige Lichtschicht (warm/kühl) + weicher Kern-Glow.
        if (torchesVisible) {
            for (int i = 0; i < torchTiles.size(); i++) {
                int[] t = torchTiles.get(i);
                float tcx = t[0] * FIELDSIZE - viewportx + FIELDSIZE / 2f;
                float tcy = t[1] * FIELDSIZE - viewporty + 12f;
                if (tcx < -maxTorchR || tcx > worldW + maxTorchR
                        || tcy < -maxTorchR || tcy > worldH + maxTorchR) {
                    continue;
                }
                if (!LightingLayout.isTorchLit(t[0], t[1], mapRef, fogRef)) {
                    continue;
                }
                Bitmap tm = getTorchMask(mapRef, t[0], t[1]);
                addPaint.setAlpha(clampAlpha(TORCH_ADD_ALPHA));
                lightDstRect.set(tcx - maxTorchR, tcy - maxTorchR,
                        tcx + maxTorchR, tcy + maxTorchR);
                canvas.drawBitmap(tm, null, lightDstRect, addPaint);

                float coreR = TORCH_CORE_GLOW_RADIUS_TILES * FIELDSIZE;
                addPaint.setAlpha(clampAlpha(TORCH_CORE_GLOW_ALPHA));
                lightDstRect.set(tcx - coreR, tcy - coreR, tcx + coreR, tcy + coreR);
                canvas.drawBitmap(torchGlowBitmap, null, lightDstRect, addPaint);
            }
        }
        addPaint.setAlpha(clampAlpha(PLAYER_ADD_ALPHA));
        lightDstRect.set(pcx - playerR, pcy - playerR, pcx + playerR, pcy + playerR);
        canvas.drawBitmap(pMask, null, lightDstRect, addPaint);
        addPaint.setAlpha(255);
    }

    // ------------------------------------------------------------ atmosphere

    /** Spawnt bei Tile-Wechsel des Spielers (nicht beim ersten Snapshot) Laufstaub. */
    private void updateFootstepDust(int playerX, int playerY, long now) {
        float px = playerX;
        float py = playerY;
        if (Atmosphere.footstepDue(lastFootX, lastFootY, px, py)) {
            int slot;
            if (footstepDustCount < Atmosphere.MAX_FOOTSTEP_PUFFS) {
                slot = (footstepDustHead + footstepDustCount) % Atmosphere.MAX_FOOTSTEP_PUFFS;
                footstepDustCount++;
            } else {
                slot = footstepDustHead;
                footstepDustHead = (footstepDustHead + 1) % Atmosphere.MAX_FOOTSTEP_PUFFS;
            }
            footstepDustX[slot] = px + FIELDSIZE / 2f;
            footstepDustY[slot] = py + 34f;
            footstepDustStart[slot] = now;
        }
        lastFootX = px;
        lastFootY = py;
    }

    /**
     * Atmosphäre nach Lichtschicht und additivem Licht, vor dem Fog:
     * Bodennebel, Laufstaub, Fackel-Rauch/Glut und Staubmotten im Viewport.
     * Rein deterministisch, feste Anzahlen, keine Allokationen pro Frame.
     */
    private void drawAtmosphere(Canvas canvas, char[][] mapRef, boolean[][] fogRef, long now) {

        // 1) Bodennebel (sehr weiche, langsam driftende Schleier, SRC_OVER)
        if (mistBitmap != null) {
            for (int i = 0; i < Atmosphere.MIST_COUNT; i++) {
                float mx = Atmosphere.mistX(i, now, worldW);
                float my = Atmosphere.mistY(i, worldH);
                float mw = Atmosphere.mistWidth(i);
                float mh = Atmosphere.mistHeight(i);
                softPaint.setAlpha(Atmosphere.mistAlpha(i, now));
                drawMistBlob(canvas, mx, my, mw, mh);
                if (mx < mw / 2f) {
                    drawMistBlob(canvas, mx + worldW, my, mw, mh);
                } else if (mx > worldW - mw / 2f) {
                    drawMistBlob(canvas, mx - worldW, my, mw, mh);
                }
            }
            softPaint.setAlpha(255);
        }

        // 2) Laufstaub (warm-graue, ausblendende Wolken an den Füßen)
        if (dustPuffBitmap != null) {
            for (int k = 0; k < footstepDustCount; k++) {
                int slot = (footstepDustHead + k) % Atmosphere.MAX_FOOTSTEP_PUFFS;
                long elapsed = now - footstepDustStart[slot];
                if (elapsed < 0L || elapsed >= Atmosphere.FOOTSTEP_LIFETIME_MS) {
                    continue;
                }
                float p = elapsed / (float) Atmosphere.FOOTSTEP_LIFETIME_MS;
                int alpha = Atmosphere.footstepAlphaInt(p, 64);
                if (alpha <= 0) {
                    continue;
                }
                float r = Atmosphere.footstepRadius(p);
                float fx = footstepDustX[slot] - viewportx;
                float fy = footstepDustY[slot] - viewporty;
                softPaint.setAlpha(alpha);
                lightDstRect.set(fx - r, fy - r * 0.55f, fx + r, fy + r * 0.55f);
                canvas.drawBitmap(dustPuffBitmap, null, lightDstRect, softPaint);
            }
            softPaint.setAlpha(255);
        }

        // 3) Rauchfahne + Glutfunken pro sichtbarer, beleuchteter Fackel
        if (fogRef != null && !torchTiles.isEmpty()) {
            float maxMargin = TORCH_LIGHT_RADIUS_TILES * FIELDSIZE * 1.15f;
            for (int i = 0; i < torchTiles.size(); i++) {
                int[] t = torchTiles.get(i);
                float tcx = t[0] * FIELDSIZE - viewportx + FIELDSIZE / 2f;
                float tcy = t[1] * FIELDSIZE - viewporty + 12f;
                if (tcx < -maxMargin || tcx > worldW + maxMargin
                        || tcy < -maxMargin || tcy > worldH + maxMargin) {
                    continue;
                }
                if (!LightingLayout.isTorchLit(t[0], t[1], mapRef, fogRef)) {
                    continue;
                }
                int smokeAlpha = Atmosphere.smokeAlpha(t[0], t[1], now);
                if (smokeAlpha > 0 && smokeBitmap != null) {
                    float sp = Atmosphere.smokePhase(t[0], t[1], now);
                    float sr = 12f + 10f * sp;
                    float sx = tcx + Atmosphere.smokeDrift(t[0], t[1], now);
                    float sy = tcy - 6f - Atmosphere.smokeRise(t[0], t[1], now);
                    softPaint.setAlpha(smokeAlpha);
                    lightDstRect.set(sx - sr, sy - sr, sx + sr, sy + sr);
                    canvas.drawBitmap(smokeBitmap, null, lightDstRect, softPaint);
                }
                for (int slot = 0; slot < Atmosphere.EMBERS_PER_TORCH; slot++) {
                    float ea = Atmosphere.emberAlpha(t[0], t[1], slot, now);
                    if (ea <= 0f) {
                        continue;
                    }
                    float ex = tcx + Atmosphere.emberDrift(t[0], t[1], slot, now);
                    float ey = tcy - 4f - Atmosphere.emberRise(t[0], t[1], slot, now);
                    float er = Atmosphere.emberRadius(t[0], t[1], slot);
                    addFxPaint.setStyle(Paint.Style.FILL);
                    addFxPaint.setColor((slot & 1) == 0 ? 0xFFFFD27A : 0xFFFF9A3C);
                    addFxPaint.setAlpha(clampAlpha(280f * ea));
                    canvas.drawCircle(ex, ey, er, addFxPaint);
                }
            }
            softPaint.setAlpha(255);
        }

        // 4) Staubmotten (additiv, warm-neutral; schimmern im Licht)
        addFxPaint.setStyle(Paint.Style.FILL);
        for (int i = 0; i < Atmosphere.DUST_COUNT; i++) {
            float dx = Atmosphere.dustX(i, now, worldW);
            float dy = Atmosphere.dustY(i, now, worldH);
            float dr = Atmosphere.dustRadius(i);
            addFxPaint.setColor(0xFFFFE6C4);
            addFxPaint.setAlpha(Atmosphere.dustAlpha(i, now));
            canvas.drawCircle(dx, dy, dr, addFxPaint);
        }
        addFxPaint.setAlpha(255);
    }

    private void drawMistBlob(Canvas canvas, float cx, float cy, float w, float h) {
        lightDstRect.set(cx - w / 2f, cy - h / 2f, cx + w / 2f, cy + h / 2f);
        canvas.drawBitmap(mistBitmap, null, lightDstRect, softPaint);
    }

    // ------------------------------------------------------------- post-FX

    /**
     * Sättigung + Kontrast (Pivot 127.5) + minimale Aufhellung als 4x5-Matrix.
     * Wird einmalig auf Basiskacheln und Entity-Sprites angewendet; Overlays
     * (AO, Kontaktschatten, Effekte, HUD) bleiben unberührt.
     */
    private static float[] buildContrastMatrix() {
        float c = ASSET_CONTRAST;
        float s = ASSET_SATURATION;
        float inv = 1f - s;
        float lr = 0.213f;
        float lg = 0.715f;
        float lb = 0.072f;
        float offset = 127.5f * (1f - c) + ASSET_BRIGHTNESS;
        return new float[]{
                (lr * inv + s) * c, lg * inv * c, lb * inv * c, 0f, offset,
                lr * inv * c, (lg * inv + s) * c, lb * inv * c, 0f, offset,
                lr * inv * c, lg * inv * c, (lb * inv + s) * c, 0f, offset,
                0f, 0f, 0f, 1f, 0f
        };
    }

    /**
     * ColorMatrix fuer Dungeon-Props: Entsaettigung, Abdunklung und leichte
     * Kuehltoenung, damit Props in den Hintergrund zuruecktreten. Alpha kadert
     * {@code propsPaint} separat pro Draw (Boden/Wand).
     */
    private static float[] buildPropsMatrix() {
        float s = PROP_SATURATION;
        float inv = 1f - s;
        float lr = 0.213f;
        float lg = 0.715f;
        float lb = 0.072f;
        float b = PROP_BRIGHTNESS;
        float r = b * PROP_RED_TINT;
        float g = b * PROP_GREEN_TINT;
        float bl = b * PROP_BLUE_TINT;
        return new float[]{
                r * (lr * inv + s), r * lg * inv, r * lb * inv, 0f, 0f,
                g * lr * inv, g * (lg * inv + s), g * lb * inv, 0f, 0f,
                bl * lr * inv, bl * lg * inv, bl * (lb * inv + s), 0f, 0f,
                0f, 0f, 0f, 1f, 0f
        };
    }

    private void initGrain() {
        Bitmap noise = Bitmap.createBitmap(GRAIN_SIZE, GRAIN_SIZE, Bitmap.Config.ARGB_8888);
        int[] pixels = new int[GRAIN_SIZE * GRAIN_SIZE];
        Random rng = new Random(GRAIN_SEED);
        for (int i = 0; i < pixels.length; i++) {
            int v = rng.nextInt(256);
            pixels[i] = 0xFF000000 | (v << 16) | (v << 8) | v;
        }
        noise.setPixels(pixels, 0, GRAIN_SIZE, 0, 0, GRAIN_SIZE, GRAIN_SIZE);
        grainShader = new BitmapShader(noise, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT);
        grainPaint.setShader(grainShader);
        grainPaint.setAlpha(GRAIN_ALPHA);
        grainPaint.setFilterBitmap(false);
        grainPaint.setAntiAlias(false);
    }

    private void buildPostFx(int w, int h) {
        if (w <= 0 || h <= 0) {
            return;
        }
        if (postFxW == w && postFxH == h && vignettePaint != null && lowHpPaint != null) {
            return;
        }
        postFxW = w;
        postFxH = h;
        float cx = w / 2f;
        float cy = h / 2f;
        float radius = (float) Math.hypot(cx, cy);
        if (radius < 1f) {
            radius = 1f;
        }
        RadialGradient vignette = new RadialGradient(cx, cy, radius,
                new int[]{VIGNETTE_CENTER_COLOR, VIGNETTE_CENTER_COLOR, VIGNETTE_EDGE_COLOR},
                new float[]{0f, VIGNETTE_INNER_STOP, 1f}, Shader.TileMode.CLAMP);
        if (vignettePaint == null) {
            vignettePaint = new Paint();
        }
        vignettePaint.setShader(vignette);
        vignettePaint.setDither(true);

        RadialGradient lowHp = new RadialGradient(cx, cy, radius,
                new int[]{0x00000000, 0x00FF2018, LOW_HP_EDGE_COLOR},
                new float[]{0f, 0.62f, 1f}, Shader.TileMode.CLAMP);
        if (lowHpPaint == null) {
            lowHpPaint = new Paint();
        }
        lowHpPaint.setShader(lowHp);
        lowHpPaint.setDither(true);
        lowHpPaint.setAlpha(0);
    }

    private void drawPostFx(Canvas canvas, int w, int h, PlayerSnap ps, long now) {
        if (postFxW != w || postFxH != h || vignettePaint == null) {
            buildPostFx(w, h);
        }
        if (vignettePaint == null || w <= 0 || h <= 0) {
            return;
        }
        canvas.drawRect(0f, 0f, w, h, vignettePaint);

        if (ps != null && ps.maxHp > 0 && ps.hp > 0) {
            float frac = ps.hp / (float) ps.maxHp;
            if (frac <= LOW_HP_THRESHOLD) {
                float pulse = LightingLayout.lowHpPulse(now);
                lowHpPaint.setAlpha(Math.round(LOW_HP_ALPHA_MIN
                        + (LOW_HP_ALPHA_MAX - LOW_HP_ALPHA_MIN) * pulse));
                canvas.drawRect(0f, 0f, w, h, lowHpPaint);
            }
        }

        if (grainShader != null) {
            long bucket = now / GRAIN_SHIFT_MS;
            if (bucket != lastGrainBucket) {
                lastGrainBucket = bucket;
                int offsetX = (int) ((bucket * 37L) % GRAIN_SIZE);
                int offsetY = (int) ((bucket * 53L + (bucket / 7L) * 11L) % GRAIN_SIZE);
                grainMatrix.setTranslate(offsetX, offsetY);
                grainShader.setLocalMatrix(grainMatrix);
            }
            canvas.drawRect(0f, 0f, w, h, grainPaint);
        }
    }

    private List<AnimEvent> collectActiveAnimations(long now) {
        synchronized (animLock) {
            for (int i = animEvents.size() - 1; i >= 0; i--) {
                AnimEvent ev = animEvents.get(i);
                if (now - ev.start > animDuration(ev.type)) {
                    animEvents.remove(i);
                }
            }
            frameAnims.clear();
            frameAnims.addAll(animEvents);
            return frameAnims;
        }
    }

    private static int hashSeed(int x, int y) {
        int h = x * 73856093 ^ y * 19349663;
        h ^= (h >>> 16);
        return h;
    }

    private static boolean castsContactShadow(String type) {
        return "Player".equals(type) || isMonsterType(type) || "Chest".equals(type)
                || "Key".equals(type) || "Heart".equals(type) || "Coin".equals(type)
                || "Merchant".equals(type) || "BossChest".equals(type);
    }

    private void drawEntityShadow(Canvas canvas, EntitySnap e) {
        if (contactShadowBitmap == null) {
            return;
        }
        float cx = e.x - viewportx + FIELDSIZE / 2f;
        float cy = e.y - viewporty + 33f;
        float w = 32f;
        float h = 11f;
        if (isMonsterType(e.type)) {
            if ("Troll".equals(e.type)) {
                w = 36f;
                h = 12.5f;
                cy += 1f;
            } else if ("Ork".equals(e.type) || "Knight".equals(e.type)) {
                w = 34f;
                h = 11.5f;
            }
        } else if ("Chest".equals(e.type)) {
            w = 30f;
            h = 10f;
        } else if ("Key".equals(e.type) || "Heart".equals(e.type) || "Coin".equals(e.type)) {
            w = 16f;
            h = 5.2f;
            cy = e.y - viewporty + 32f;
        }
        spriteDst.set(cx - w / 2f, cy - h / 2f, cx + w / 2f, cy + h / 2f);
        canvas.drawBitmap(contactShadowBitmap, null, spriteDst, shadowPaint);
    }

    /** Händler mit Hut und Kiepe, darüber eine schwebende Münze als Marker. */
    private void drawMerchant(Canvas canvas, float x, float y, boolean tradeable, long now) {
        fxPaint.setStyle(Paint.Style.FILL);
        pixel(canvas, x, y, 3, 8, 3, 6, 0xFF6A4420);   // Kiepe
        pixel(canvas, x, y, 5, 7, 7, 8, 0xFF2F7A58);   // Mantel
        pixel(canvas, x, y, 8, 8, 1, 7, 0xFFE7C27A);
        pixel(canvas, x, y, 6, 4, 5, 3, 0xFFE8B890);   // Gesicht
        pixel(canvas, x, y, 7, 5, 1, 1, 0xFF201810);
        pixel(canvas, x, y, 9, 5, 1, 1, 0xFF201810);
        pixel(canvas, x, y, 6, 7, 5, 2, 0xFFD8D0C0);   // Bart
        pixel(canvas, x, y, 4, 3, 9, 1, 0xFF7A2848);   // Hut
        pixel(canvas, x, y, 6, 1, 5, 2, 0xFF7A2848);
        pixel(canvas, x, y, 6, 15, 2, 1, 0xFF3A2414);
        pixel(canvas, x, y, 9, 15, 2, 1, 0xFF3A2414);

        float cx = x + FIELDSIZE / 2f;
        float cy = y - FIELDSIZE * 0.28f + 2.5f * (float) Math.sin(now / 260.0);
        float r = FIELDSIZE * (tradeable ? 0.27f : 0.19f);
        fxPaint.setColor(tradeable ? 0xFFFFF3C0 : 0xFF6A4A10);
        canvas.drawCircle(cx, cy, r + 2f, fxPaint);
        fxPaint.setColor(0xFFF2BC30);
        canvas.drawCircle(cx, cy, r, fxPaint);
        fxPaint.setColor(0xFF4A3008);
        fxPaint.setTextAlign(Paint.Align.CENTER);
        fxPaint.setTextSize(r * 1.6f);
        fxPaint.setFakeBoldText(true);
        canvas.drawText(tradeable ? "!" : "$", cx, cy + r * 0.56f, fxPaint);
        fxPaint.setFakeBoldText(false);
        fxPaint.setTextAlign(Paint.Align.LEFT);
    }

    /** Ein Block im 16er-Raster der Kachel. */
    private void pixel(Canvas canvas, float x, float y, int u, int v, int w, int h, int color) {
        fxPaint.setColor(color);
        float s = FIELDSIZE / 16f;
        canvas.drawRect(x + u * s, y + v * s, x + (u + w) * s, y + (v + h) * s, fxPaint);
    }

    private void drawEntities(Canvas canvas, List<AnimEvent> anims, long now,
                              boolean[][] fogRef) {
        List<EntitySnap> snaps = entitySnaps;
        PlayerSnap armorSnap = playerSnap;
        // Leichen liegen auf dem Boden unter Schatten und lebenden Sprites.
        for (EntitySnap e : snaps) {
            if (!isEntityShown(fogRef, e)) {
                continue;
            }
            if (!"Corpse".equals(e.type)) {
                continue;
            }
            if (e.x < viewportx - FIELDSIZE || e.x > viewportx + FIELDSIZE + worldW
                    || e.y < viewporty - FIELDSIZE || e.y > viewporty + FIELDSIZE + worldH) {
                continue;
            }
            Bitmap bmp = corpseBitmaps != null ? frame1D(corpseBitmaps, e.variant) : null;
            drawFrame(canvas, bmp, e.x - viewportx, e.y - viewporty);
        }
        // Angekündigte Angriffsflächen liegen auf dem Boden.
        for (EntitySnap e : snaps) {
            if (e.tiles == null || e.tiles.isEmpty() || !isEntityShown(fogRef, e)) {
                continue;
            }
            for (int[] tile : e.tiles) {
                float tx = tile[0] * FIELDSIZE - viewportx;
                float ty = tile[1] * FIELDSIZE - viewporty;
                fxPaint.setStyle(Paint.Style.FILL);
                fxPaint.setColor(Color.argb(40 + Math.round(90 * e.windup), 255, 48, 32));
                canvas.drawRect(tx + 1, ty + 1, tx + FIELDSIZE - 1, ty + FIELDSIZE - 1, fxPaint);
                fxPaint.setStyle(Paint.Style.STROKE);
                fxPaint.setStrokeWidth(1.5f);
                fxPaint.setColor(0xCCFF5040);
                canvas.drawRect(tx + 2, ty + 2, tx + FIELDSIZE - 2, ty + FIELDSIZE - 2, fxPaint);
                fxPaint.setStyle(Paint.Style.FILL);
            }
        }
        // Erster Durchgang: alle Kontaktschatten liegen unter allen Sprites.
        for (EntitySnap e : snaps) {
            if (!isEntityShown(fogRef, e)) {
                continue;
            }
            if (!castsContactShadow(e.type)) {
                continue;
            }
            if (e.x < viewportx - FIELDSIZE || e.x > viewportx + FIELDSIZE + worldW
                    || e.y < viewporty - FIELDSIZE || e.y > viewporty + FIELDSIZE + worldH) {
                continue;
            }
            drawEntityShadow(canvas, e);
        }
        for (EntitySnap e : snaps) {
            if (!isEntityShown(fogRef, e)) {
                continue;
            }
            if ("Corpse".equals(e.type)) {
                continue;
            }
            float reach = "Boss".equals(e.type) || e.elite >= 0 ? FIELDSIZE * 2f : FIELDSIZE;
            if (e.x < viewportx - reach || e.x > viewportx + reach + worldW
                    || e.y < viewporty - reach || e.y > viewporty + reach + worldH) {
                continue;
            }
            float x1 = e.x - viewportx;
            float y1 = e.y - viewporty;
            boolean monster = isMonsterType(e.type);
            float ox = 0f;
            float oy = 0f;
            if (monster && e.hit) {
                int seed = hashSeed(e.x, e.y);
                int step = (int) ((now / 45L) & 0xFFL);
                ox = (AnimationMath.hash01(seed, step) - 0.5f) * 4.5f;
                oy = (AnimationMath.hash01(seed, step + 131) - 0.5f) * 4.5f;
            }
            float dx = x1 + ox;
            float dy = y1 + oy;
            if (lightingEnabled && ("Key".equals(e.type) || "Heart".equals(e.type)
                    || "Coin".equals(e.type))) {
                drawLootGlint(canvas, e, dx, dy, now);
            }
            int eliteLayer = -1;
            if (e.elite >= 0) {
                eliteLayer = beginElite(canvas, e, dx, dy, now);
            }
            switch (e.type) {
                case "Boss":
                    drawBoss(canvas, e, dx, dy, now);
                    break;
                case "BossChest":
                    drawFrameScaled(canvas, frame1D(bossChestImage, e.flag ? 1 : 0), dx, dy,
                            chestPopScale(e, anims, now));
                    break;
                case "Player":
                    drawHumanoid(canvas, e, dx, dy, playerimage, playerattackingimage, now, armorSnap);
                    break;
                case "EvilMonk":
                    drawHumanoid(canvas, e, dx, dy, monkimage, monkattackingimage, now, null);
                    break;
                case "Skelett":
                    drawHumanoid(canvas, e, dx, dy, skelettimage, skelettattackingimage, now, null);
                    break;
                case "Door":
                    drawFrame(canvas, frame1D(doorimage, e.flag ? 1 : 0), dx, dy);
                    break;
                case "Merchant":
                    drawMerchant(canvas, dx, dy, e.flag, now);
                    break;
                case "Chest":
                    drawFrameScaled(canvas, frame1D(chestimage, e.flag ? 1 : 0), dx, dy,
                            chestPopScale(e, anims, now));
                    break;
                case "Ork":
                    drawFrame(canvas, frame1D(orkimage, orkIndex(e.orient)),
                            dx, idleBobY(e, dy, now));
                    break;
                case "Knight":
                    drawFrame(canvas, frame1D(knightimage, orkIndex(e.orient)),
                            dx, idleBobY(e, dy, now));
                    break;
                case "Troll":
                    drawFrame(canvas, frame1D(trollimage, e.hit ? 1 : 0),
                            dx, idleBobY(e, dy, now));
                    break;
                case "Stairs":
                    drawFrame(canvas, frame1D(stairsimage, 0), dx, dy);
                    break;
                case "Key":
                    drawFrame(canvas, keyimage, dx, dy);
                    break;
                case "Heart":
                    drawFrame(canvas, heartimage, dx, dy);
                    break;
                case "Coin":
                    drawFrame(canvas, coinimage, dx, dy);
                    break;
                case "Arrow":
                    drawFlyingArrow(canvas, e, dx, dy);
                    break;
                default:
                    break;
            }
            if (eliteLayer >= 0) {
                canvas.restoreToCount(eliteLayer);
                drawEliteLabel(canvas, e, dx, dy);
            }
            if (e.windup > 0f) {
                // Ausholen: roter Kreis wächst bis zum Schlag.
                fxPaint.setStyle(Paint.Style.STROKE);
                fxPaint.setStrokeWidth(3f);
                fxPaint.setColor(0xE6FF3020);
                canvas.drawCircle(dx + FIELDSIZE / 2f, dy + FIELDSIZE / 2f,
                        FIELDSIZE * (0.2f + 0.4f * e.windup), fxPaint);
                fxPaint.setStyle(Paint.Style.FILL);
            }
            if (e.staggered) {
                fxPaint.setStyle(Paint.Style.FILL);
                fxPaint.setColor(0xFFFFE070);
                for (int i = 0; i < 3; i++) {
                    double a = now / 120.0 + i * 2.1;
                    canvas.drawCircle(dx + FIELDSIZE / 2f + (float) Math.cos(a) * 10f,
                            dy + 4f + (float) Math.sin(a) * 3f, 2.5f, fxPaint);
                }
            }
            if ("Player".equals(e.type) && armorSnap != null && armorSnap.barrier) {
                fxPaint.setStyle(Paint.Style.STROKE);
                fxPaint.setStrokeWidth(3f);
                fxPaint.setColor(0xD060D8FF);
                canvas.drawCircle(dx + FIELDSIZE / 2f, dy + FIELDSIZE / 2f,
                        FIELDSIZE * 0.68f + (float) Math.sin(now / 130.0) * 2f, fxPaint);
                fxPaint.setStyle(Paint.Style.FILL);
            }
            if (e.hit) {
                drawFrame(canvas, frame1D(bloodimage, e.counter), dx, dy);
            }
            if (monster && e.hit) {
                boolean whiteFlash = ((now / 70L) & 1L) == 0L;
                fxPaint.setStyle(Paint.Style.FILL);
                fxPaint.setColor(whiteFlash ? 0x33FFFFFF : 0x33FF4444);
                canvas.drawRect(dx, dy, dx + FIELDSIZE, dy + FIELDSIZE, fxPaint);
                if (lightingEnabled) {
                    drawHitSparks(canvas, dx + FIELDSIZE / 2f, dy + FIELDSIZE / 2f,
                            hashSeed(e.x, e.y), now);
                }
            }
        }
    }

    /** Boss: vier Bilder (zwei zum Gehen, zwei zum Angreifen), 2,8 Kacheln groß. */
    private void drawBoss(Canvas canvas, EntitySnap e, float x, float y, long now) {
        if (bossImages == null) {
            return;
        }
        float cx = x + FIELDSIZE / 2f;
        float bottom = y + FIELDSIZE + 2f;
        float size = FIELDSIZE * 2.8f;
        if (e.enraged) {
            fxPaint.setStyle(Paint.Style.FILL);
            fxPaint.setColor(Color.argb(50 + (int) (30 * Math.sin(now / 90.0)), 255, 40, 20));
            canvas.drawCircle(cx, bottom - size * 0.45f, size * 0.5f, fxPaint);
        }
        int frame = (e.attacking ? 2 : 0) + (int) ((now / (e.walking ? 220L : 500L)) % 2L);
        spriteDst.set(cx - size / 2f, bottom - size, cx + size / 2f, bottom);
        Bitmap bmp = frame1D(bossImages[e.variant % bossImages.length], frame);
        if (bmp != null) {
            canvas.drawBitmap(bmp, null, spriteDst, spriteContrastPaint);
        }
    }

    private static int traitColor(int trait) {
        switch (Monster.Trait.values()[trait]) {
            case SCHNELL:
                return 0xFF40D8FF;
            case VAMPIRISCH:
                return 0xFFFF3050;
            case EXPLOSIV:
                return 0xFFFF9A20;
            default:
                return 0xFFC8D4E8;
        }
    }

    /**
     * Zeichnet die Aura und öffnet eine um die Hälfte vergrößerte, umgefärbte
     * Ebene für das Sprite des Zwischenbosses.
     */
    private int beginElite(Canvas canvas, EntitySnap e, float x, float y, long now) {
        float cx = x + FIELDSIZE / 2f;
        float bottom = y + FIELDSIZE;
        int color = traitColor(e.elite);
        float pulse = (float) Math.sin(now / 180.0);
        fxPaint.setStyle(Paint.Style.FILL);
        fxPaint.setColor((color & 0x00FFFFFF) | 0x38000000);
        canvas.drawCircle(cx, y + FIELDSIZE * 0.4f, FIELDSIZE * 0.82f + 2f * pulse, fxPaint);
        fxPaint.setStyle(Paint.Style.STROKE);
        fxPaint.setStrokeWidth(2f);
        fxPaint.setColor((color & 0x00FFFFFF) | 0xC0000000);
        canvas.drawCircle(cx, y + FIELDSIZE * 0.4f, FIELDSIZE * 0.82f + 2f * pulse, fxPaint);
        fxPaint.setStyle(Paint.Style.FILL);
        Paint tint = elitePaints[e.elite];
        if (tint == null) {
            tint = new Paint();
            float keep = 0.45f;
            ColorMatrix m = new ColorMatrix(new float[]{
                    keep + 0.55f * Color.red(color) / 255f, 0, 0, 0, 0,
                    0, keep + 0.55f * Color.green(color) / 255f, 0, 0, 0,
                    0, 0, keep + 0.55f * Color.blue(color) / 255f, 0, 0,
                    0, 0, 0, 1, 0});
            tint.setColorFilter(new ColorMatrixColorFilter(m));
            elitePaints[e.elite] = tint;
        }
        spriteDst.set(x - FIELDSIZE, y - FIELDSIZE * 1.5f,
                x + FIELDSIZE * 2f, y + FIELDSIZE * 1.5f);
        int count = canvas.saveLayer(spriteDst, tint);
        canvas.scale(1.5f, 1.5f, cx, bottom);
        return count;
    }

    private void drawEliteLabel(Canvas canvas, EntitySnap e, float x, float y) {
        float cx = x + FIELDSIZE / 2f;
        float top = y - FIELDSIZE * 0.62f;
        float half = FIELDSIZE * 0.6f;
        fxPaint.setStyle(Paint.Style.FILL);
        fxPaint.setColor(0xC0000000);
        canvas.drawRect(cx - half, top, cx + half, top + 5f, fxPaint);
        fxPaint.setColor(0xFFE03838);
        canvas.drawRect(cx - half + 1f, top + 1f,
                cx - half + 1f + (2f * half - 2f) * e.hpFraction, top + 4f, fxPaint);
        fxPaint.setTextAlign(Paint.Align.CENTER);
        fxPaint.setTextSize(FIELDSIZE * 0.3f);
        fxPaint.setFakeBoldText(true);
        fxPaint.setColor(0xFF000000);
        canvas.drawText(e.name, cx + 1f, top - 2f, fxPaint);
        fxPaint.setColor(traitColor(e.elite));
        canvas.drawText(e.name, cx, top - 3f, fxPaint);
        fxPaint.setFakeBoldText(false);
        fxPaint.setTextAlign(Paint.Align.LEFT);
    }

    /** Lebensleiste mit Namen unten in der Mitte, solange der Bosskampf läuft. */
    private void drawBossBar(Canvas canvas, int w, int h) {
        List<EntitySnap> snaps = entitySnaps;
        for (int i = 0; i < snaps.size(); i++) {
            EntitySnap e = snaps.get(i);
            if (!"Boss".equals(e.type) || !e.awake) {
                continue;
            }
            float dp = density;
            float half = Math.min(180f * dp, w * 0.22f);
            float bottom = h - 14f * dp;
            float top = bottom - 12f * dp;
            fxPaint.setStyle(Paint.Style.FILL);
            fxPaint.setColor(0xD0000000);
            canvas.drawRect(w / 2f - half - 2f * dp, top - 2f * dp,
                    w / 2f + half + 2f * dp, bottom + 2f * dp, fxPaint);
            fxPaint.setColor(e.enraged ? 0xFFFF7A20 : 0xFFC82828);
            canvas.drawRect(w / 2f - half, top,
                    w / 2f - half + 2f * half * e.hpFraction, bottom, fxPaint);
            fxPaint.setTextAlign(Paint.Align.CENTER);
            fxPaint.setTextSize(15f * dp);
            fxPaint.setFakeBoldText(true);
            fxPaint.setColor(0xFF000000);
            canvas.drawText(e.name, w / 2f + dp, top - 5f * dp, fxPaint);
            fxPaint.setColor(0xFFFFE0B0);
            canvas.drawText(e.name, w / 2f, top - 6f * dp, fxPaint);
            fxPaint.setFakeBoldText(false);
            fxPaint.setTextAlign(Paint.Align.LEFT);
        }
    }

    /** Pulsierender additiver Glanz + kleiner Glanzpunkt hinter Loot-Sprites. */
    private void drawLootGlint(Canvas canvas, EntitySnap e, float dx, float dy, long now) {
        Bitmap glow = "Heart".equals(e.type) ? heartGlowBitmap : goldGlowBitmap;
        if (glow == null) {
            return;
        }
        int seed = hashSeed(e.x, e.y);
        float pulse = Atmosphere.lootPulse(seed, now);
        int alpha = Atmosphere.lootGlowAlpha(seed, now);
        float cx = dx + FIELDSIZE / 2f;
        float cy = dy + FIELDSIZE / 2f + 2f;
        float r = 20f + 4.5f * pulse;
        addFxPaint.setStyle(Paint.Style.FILL);
        addFxPaint.setAlpha(alpha);
        lightDstRect.set(cx - r, cy - r, cx + r, cy + r);
        canvas.drawBitmap(glow, null, lightDstRect, addFxPaint);

        float dotX = cx + 5f + (pulse - 0.5f) * 2f;
        float dotY = cy - 6f;
        addFxPaint.setColor(0xFFFFFFFF);
        addFxPaint.setAlpha(Math.round(75f + 145f * pulse));
        canvas.drawCircle(dotX, dotY, 1.6f, addFxPaint);
        addFxPaint.setAlpha(255);
    }

    /** Kurze radiale Funkenstriche um ein getroffenes Monster (additiv). */
    private void drawHitSparks(Canvas canvas, float cx, float cy, int seed, long now) {
        int count = Atmosphere.sparkCount(seed);
        addFxPaint.setStyle(Paint.Style.STROKE);
        addFxPaint.setStrokeWidth(2.4f);
        addFxPaint.setStrokeCap(Paint.Cap.ROUND);
        for (int i = 0; i < count; i++) {
            int alpha = Atmosphere.sparkAlpha(seed, i, now);
            if (alpha <= 0) {
                continue;
            }
            float angle = Atmosphere.sparkAngle(seed, i);
            float dist = Atmosphere.sparkDistance(seed, i, now);
            float dirX = (float) Math.cos(angle);
            float dirY = (float) Math.sin(angle);
            float len = 4.5f + 3.5f * AnimationMath.hash01(seed, 950 + i);
            float x1 = cx + dirX * dist;
            float y1 = cy + dirY * dist * 0.8f;
            addFxPaint.setColor((i & 1) == 0 ? 0xFFFFF2B0 : 0xFFFFC85A);
            addFxPaint.setAlpha(alpha);
            canvas.drawLine(x1, y1, x1 + dirX * len, y1 + dirY * len, addFxPaint);
        }
        addFxPaint.setStyle(Paint.Style.FILL);
        addFxPaint.setStrokeCap(Paint.Cap.BUTT);
        addFxPaint.setAlpha(255);
    }

    private static float idleBobY(EntitySnap e, float y, long now) {
        if (e.hit) {
            return y;
        }
        return y + AnimationMath.idleBob(e.x / FIELDSIZE, e.y / FIELDSIZE, now);
    }

    private static float chestPopScale(EntitySnap e, List<AnimEvent> anims, long now) {
        if (!"Chest".equals(e.type) || !e.flag || anims.isEmpty()) {
            return 1f;
        }
        for (int i = 0; i < anims.size(); i++) {
            AnimEvent ev = anims.get(i);
            if (ev.type == ANIM_CHEST_OPEN && ev.x == e.x && ev.y == e.y) {
                long elapsed = now - ev.start;
                if (elapsed >= 0L && elapsed < AnimationMath.CHEST_POP_MS) {
                    float p = elapsed / (float) AnimationMath.CHEST_POP_MS;
                    return 1f + 0.15f * (float) Math.sin(Math.PI * p);
                }
            }
        }
        return 1f;
    }

    private void drawFrameScaled(Canvas canvas, Bitmap bmp, float x, float y, float scale) {
        if (bmp == null) {
            return;
        }
        if (scale == 1f) {
            drawFrame(canvas, bmp, x, y);
            return;
        }
        float cx = x + FIELDSIZE / 2f;
        float cy = y + FIELDSIZE / 2f;
        float half = FIELDSIZE / 2f * scale;
        spriteDst.set(cx - half, cy - half, cx + half, cy + half);
        canvas.drawBitmap(bmp, null, spriteDst, spriteContrastPaint);
    }

    private void drawAnimations(Canvas canvas, List<AnimEvent> anims, long now,
                                boolean[][] fogRef) {
        if (anims.isEmpty()) {
            return;
        }
        ensureGlowBitmaps();
        for (int i = 0; i < anims.size(); i++) {
            AnimEvent ev = anims.get(i);
            if (!FogRenderPolicy.shouldDrawEffect(fogRef, view, ev.x, ev.y, FIELDSIZE)) {
                continue;
            }
            long elapsed = now - ev.start;
            if (elapsed < 0L) {
                elapsed = 0L;
            }
            long duration = animDuration(ev.type);
            if (elapsed > duration) {
                continue;
            }
            float cx = ev.x - viewportx + FIELDSIZE / 2f;
            float cy = ev.y - viewporty + FIELDSIZE / 2f;
            float margin = 2f * FIELDSIZE;
            if (cx < -margin || cx > worldW + margin || cy < -margin || cy > worldH + margin) {
                continue;
            }
            float p = AnimationMath.progress(elapsed, duration);
            int seed = hashSeed(ev.x, ev.y);
            switch (ev.type) {
                case ANIM_CHEST_OPEN:
                    drawChestOpenFx(canvas, cx, cy, p, seed);
                    break;
                case ANIM_DOOR_OPEN:
                    drawDoorOpenFx(canvas, cx, cy, p, seed);
                    break;
                case ANIM_HEAL:
                    drawHealFx(canvas, cx, cy, p, seed);
                    break;
                case ANIM_DEATH_PUFF:
                    drawDeathPuffFx(canvas, cx, cy, p, seed);
                    break;
                case ANIM_LEVEL_UP:
                    drawLevelUpFx(canvas, cx, cy, p, seed);
                    break;
                case ANIM_SLASH:
                    drawSlashFx(canvas, cx, cy, p, ev.orient);
                    break;
                default:
                    break;
            }
        }
    }

    /** Kurzer, goldener Frontbogen für den Feger (rein visuell, 280 ms). */
    private void drawSlashFx(Canvas canvas, float cx, float cy, float p,
                             MainModel.Richtung orient) {
        float centerAngle;
        if (orient == MainModel.Richtung.UP) {
            centerAngle = 270f;
        } else if (orient == MainModel.Richtung.LEFT) {
            centerAngle = 180f;
        } else if (orient == MainModel.Richtung.RIGHT) {
            centerAngle = 0f;
        } else {
            centerAngle = 90f;
        }
        float radius = FIELDSIZE * (0.9f + 0.8f * AnimationMath.easeOutCubic(p));
        tempRect.set(cx - radius, cy - radius, cx + radius, cy + radius);
        fxPaint.setStyle(Paint.Style.STROKE);
        fxPaint.setStrokeCap(Paint.Cap.ROUND);
        fxPaint.setStrokeWidth(6f - 2f * p);
        fxPaint.setColor(0xFFFFF0B0);
        fxPaint.setAlpha(Math.round(235f * AnimationMath.fadeOut(p)));
        canvas.drawArc(tempRect, centerAngle - 75f + 20f * p,
                150f - 40f * p, false, fxPaint);
        fxPaint.setStyle(Paint.Style.FILL);
        fxPaint.setStrokeCap(Paint.Cap.BUTT);
        fxPaint.setAlpha(255);
    }

    private void drawParticle(Canvas canvas, float x, float y, float radius, int color, int alpha) {
        if (alpha <= 0 || radius <= 0f) {
            return;
        }
        fxPaint.setStyle(Paint.Style.FILL);
        fxPaint.setColor(color);
        fxPaint.setAlpha(Math.min(255, alpha));
        canvas.drawCircle(x, y, radius, fxPaint);
        fxPaint.setAlpha(255);
    }

    private void drawChestOpenFx(Canvas canvas, float cx, float cy, float p, int seed) {
        long elapsed = (long) (p * AnimationMath.CHEST_OPEN_MS);
        float flashP = AnimationMath.progress(elapsed, 420L);
        float flashR = (1.1f + 1.0f * AnimationMath.easeOutCubic(flashP)) * FIELDSIZE;
        glowPaint.setAlpha(Math.round(170f * AnimationMath.fadeOut(flashP)));
        lightDstRect.set(cx - flashR, cy - flashR, cx + flashR, cy + flashR);
        canvas.drawBitmap(torchGlowBitmap, null, lightDstRect, glowPaint);
        glowPaint.setAlpha(255);
        for (int i = 0; i < 10; i++) {
            float angle = AnimationMath.hash01(seed, i * 7 + 1) * (float) (Math.PI * 2.0);
            float dist = (0.2f + 0.7f * AnimationMath.hash01(seed, i * 7 + 2)) * FIELDSIZE
                    * AnimationMath.easeOutCubic(p);
            float rise = AnimationMath.floatRise(p,
                    FIELDSIZE * (0.6f + 0.5f * AnimationMath.hash01(seed, i * 7 + 3)));
            float px = cx + (float) Math.cos(angle) * dist;
            float py = cy + (float) Math.sin(angle) * dist * 0.55f - rise;
            float r = 1.8f + 1.8f * AnimationMath.hash01(seed, i * 7 + 4);
            int alpha = Math.round(255f * AnimationMath.particleAlpha(p));
            int color = (i % 3 == 0) ? 0xFFFFF2A8 : (i % 3 == 1 ? 0xFFFFD24A : 0xFFFFB347);
            drawParticle(canvas, px, py, r, color, alpha);
        }
    }

    private void drawDoorOpenFx(Canvas canvas, float cx, float cy, float p, int seed) {
        float flashR = (0.8f + 0.5f * AnimationMath.easeOutCubic(p)) * FIELDSIZE;
        glowPaint.setAlpha(Math.round(120f * AnimationMath.fadeOut(p)));
        lightDstRect.set(cx - flashR, cy - flashR, cx + flashR, cy + flashR);
        canvas.drawBitmap(torchGlowBitmap, null, lightDstRect, glowPaint);
        glowPaint.setAlpha(255);
        for (int i = 0; i < 8; i++) {
            float angle = AnimationMath.hash01(seed, i * 5 + 21) * (float) (Math.PI * 2.0);
            float dist = (0.15f + 0.5f * AnimationMath.hash01(seed, i * 5 + 22)) * FIELDSIZE
                    * AnimationMath.easeOutCubic(p);
            float rise = AnimationMath.floatRise(p,
                    FIELDSIZE * (0.25f + 0.35f * AnimationMath.hash01(seed, i * 5 + 23)));
            float px = cx + (float) Math.cos(angle) * dist;
            float py = cy + (float) Math.sin(angle) * dist * 0.6f - rise;
            float r = 1.2f + 1.6f * AnimationMath.hash01(seed, i * 5 + 24);
            int alpha = Math.round(220f * AnimationMath.particleAlpha(p));
            int color = (i % 2 == 0) ? 0xFFD8B98A : 0xFFB89060;
            drawParticle(canvas, px, py, r, color, alpha);
        }
    }

    private void drawHealFx(Canvas canvas, float cx, float cy, float p, int seed) {
        float ringR = (0.35f + 1.05f * AnimationMath.easeOutCubic(p)) * FIELDSIZE;
        fxPaint.setStyle(Paint.Style.STROKE);
        fxPaint.setStrokeWidth(3f);
        fxPaint.setColor(0xFF66FF88);
        fxPaint.setAlpha(Math.round(210f * AnimationMath.fadeOut(p)));
        canvas.drawCircle(cx, cy, ringR, fxPaint);
        fxPaint.setAlpha(255);
        for (int i = 0; i < 10; i++) {
            float spread = (AnimationMath.hash01(seed, i * 5 + 1) - 0.5f) * 1.4f * FIELDSIZE;
            float drift = (AnimationMath.hash01(seed, i * 5 + 2) - 0.5f) * 0.25f * FIELDSIZE;
            float px = cx + spread * (0.5f + 0.5f * p) + drift * p;
            float rise = AnimationMath.floatRise(p,
                    FIELDSIZE * (0.9f + 0.5f * AnimationMath.hash01(seed, i * 5 + 3)));
            float py = cy + FIELDSIZE * 0.25f - rise;
            float r = 1.6f + 1.6f * AnimationMath.hash01(seed, i * 5 + 4);
            int alpha = Math.round(240f * AnimationMath.particleAlpha(p));
            int color = (i % 2 == 0) ? 0xFF8CFFA8 : 0xFFB8FFC4;
            drawParticle(canvas, px, py, r, color, alpha);
        }
    }

    private void drawDeathPuffFx(Canvas canvas, float cx, float cy, float p, int seed) {
        float cloudR = (0.35f + 0.55f * AnimationMath.easeOutCubic(p)) * FIELDSIZE;
        fxPaint.setStyle(Paint.Style.FILL);
        fxPaint.setColor(0xFF5A0E0E);
        fxPaint.setAlpha(Math.round(90f * AnimationMath.fadeOut(p)));
        canvas.drawCircle(cx, cy, cloudR, fxPaint);
        fxPaint.setAlpha(255);
        for (int i = 0; i < 10; i++) {
            float angle = AnimationMath.hash01(seed, i * 3 + 1) * (float) (Math.PI * 2.0);
            float dist = (0.25f + 0.55f * AnimationMath.hash01(seed, i * 3 + 2)) * FIELDSIZE
                    * AnimationMath.easeOutCubic(p);
            float px = cx + (float) Math.cos(angle) * dist;
            float py = cy + (float) Math.sin(angle) * dist * 0.7f
                    - AnimationMath.floatRise(p, FIELDSIZE * 0.4f);
            float r = (2.4f + 2.0f * AnimationMath.hash01(seed, i * 3 + 3)) * (1f - 0.4f * p);
            int alpha = Math.round(230f * AnimationMath.particleAlpha(p));
            int color = (i % 3 == 0) ? 0xFF3A0C0C : (i % 3 == 1 ? 0xFF8A1A1A : 0xFF2A2A2A);
            drawParticle(canvas, px, py, r, color, alpha);
        }
    }

    private void drawLevelUpFx(Canvas canvas, float cx, float cy, float p, int seed) {
        float ringR = (0.3f + 1.2f * AnimationMath.easeOutCubic(p)) * FIELDSIZE;
        fxPaint.setStyle(Paint.Style.STROKE);
        fxPaint.setStrokeWidth(3f);
        fxPaint.setColor(0xFFFFD24A);
        fxPaint.setAlpha(Math.round(200f * AnimationMath.fadeOut(p)));
        canvas.drawCircle(cx, cy, ringR, fxPaint);
        fxPaint.setAlpha(255);
        for (int i = 0; i < 12; i++) {
            float angle = AnimationMath.hash01(seed, i * 5 + 11) * (float) (Math.PI * 2.0);
            float dist = (0.25f + 0.8f * AnimationMath.hash01(seed, i * 5 + 12)) * FIELDSIZE
                    * AnimationMath.easeOutCubic(p);
            float px = cx + (float) Math.cos(angle) * dist;
            float py = cy + (float) Math.sin(angle) * dist * 0.6f
                    - AnimationMath.floatRise(p, FIELDSIZE * 0.7f);
            float r = 1.8f + 2.0f * AnimationMath.hash01(seed, i * 5 + 13);
            int alpha = Math.round(255f * AnimationMath.particleAlpha(p));
            int color = (i % 2 == 0) ? 0xFFFFF2A8 : 0xFFFFC83D;
            drawParticle(canvas, px, py, r, color, alpha);
        }
    }

    private void drawHumanoid(Canvas canvas, EntitySnap e, float x1, float y1,
                              Bitmap[][] walking, Bitmap[][] attacking, long now,
                              PlayerSnap armorSnap) {
        int dir = dirIndex(e.orient);
        Bitmap bmp;
        if (e.walking) {
            int frame = animCounter % 8;
            bmp = frame2D(walking, frame, dir);
        } else if (e.attacking) {
            int frame = animCounter % 5;
            bmp = frame2D(attacking, frame, dir);
        } else {
            bmp = frame2D(walking, 0, dir);
        }
        float y = y1;
        if (!e.walking && !e.attacking && !e.hit) {
            y += AnimationMath.idleBob(e.x / FIELDSIZE, e.y / FIELDSIZE, now);
        }
        drawFrame(canvas, bmp, x1, y);
        if (armorSnap != null) {
            drawPlayerArmor(canvas, e, x1, y, armorSnap);
        }
    }

    /**
     * Zeichnet die ausgerüstete Rüstung sichtbar über den Spieler-Sprite:
     * Torso/Schulterplatten, Helm mit Visier/Kamm, Handschuhe, Stiefel und
     * einen getönten Schild an der Seite. Koordinaten relativ zur 40x40-Tile,
     * keine Allokationen pro Frame.
     */
    private void drawPlayerArmor(Canvas canvas, EntitySnap e, float x, float y,
                                 PlayerSnap ps) {
        if (ps.armorTier <= 0) {
            return;
        }
        int tier = ps.armorTier > ArmorVisual.MAX_TIER
                ? ArmorVisual.MAX_TIER : ps.armorTier;
        int dir = dirIndex(e.orient);
        boolean up = dir == 0;
        boolean left = dir == 1;
        boolean down = dir == 2;
        boolean right = dir == 3;
        int hi = ps.armorHighlight;
        int mid = ps.armorMid;
        int dark = ps.armorDark;

        canvas.save();
        canvas.translate(x, y);

        if (ps.armorBody) {
            float tx0 = left ? 9f : (right ? 15f : 11f);
            float tx1 = left ? 25f : (right ? 31f : 29f);
            float ty0 = 13f;
            float ty1 = 26.5f;
            armorOutlinePaint.setColor(0xCC140F0B);
            canvas.drawRect(tx0 - 1f, ty0 - 1f, tx1 + 1f, ty1 + 1f, armorOutlinePaint);
            armorFillPaint.setColor(mid);
            canvas.drawRect(tx0, ty0, tx1, ty1, armorFillPaint);
            armorFillPaint.setColor(hi);
            canvas.drawRect(tx0 + 1f, ty0, tx1 - 1f, ty0 + 2f, armorFillPaint);
            armorFillPaint.setColor(dark);
            canvas.drawRect(tx0 + 1f, ty1 - 2f, tx1 - 1f, ty1, armorFillPaint);
            float cx = (tx0 + tx1) * 0.5f;
            armorFillPaint.setColor(dark);
            canvas.drawRect(cx - 1f, ty0 + 3f, cx + 1f, ty1 - 2f, armorFillPaint);
            if (left) {
                drawArmorPad(canvas, 7f, 12f, 6f, 5f, hi, mid, dark);
                drawArmorPad(canvas, 22f, 12f, 6f, 5f, hi, mid, dark);
            } else if (right) {
                drawArmorPad(canvas, 12f, 12f, 6f, 5f, hi, mid, dark);
                drawArmorPad(canvas, 27f, 12f, 6f, 5f, hi, mid, dark);
            } else {
                drawArmorPad(canvas, 7f, 12f, 6f, 5f, hi, mid, dark);
                drawArmorPad(canvas, 27f, 12f, 6f, 5f, hi, mid, dark);
            }
            if (tier >= ArmorVisual.TIER_STEEL) {
                armorFillPaint.setColor(hi);
                canvas.drawRect(cx - 2f, ty0 + 5f, cx + 2f, ty0 + 8f, armorFillPaint);
            }
        }

        if (ps.armorHelmet) {
            armorOutlinePaint.setColor(0xCC140F0B);
            canvas.drawOval(10.5f, 0.5f, 29.5f, 12.5f, armorOutlinePaint);
            armorFillPaint.setColor(mid);
            canvas.drawOval(11.5f, 1.5f, 28.5f, 11.5f, armorFillPaint);
            armorFillPaint.setColor(hi);
            canvas.drawOval(13f, 2f, 27f, 6f, armorFillPaint);
            armorFillPaint.setColor(dark);
            if (down) {
                canvas.drawRect(14f, 6.5f, 26f, 8.5f, armorFillPaint);
                canvas.drawRect(19f, 8f, 21f, 11f, armorFillPaint);
            } else if (up) {
                canvas.drawRect(13f, 9f, 27f, 11.5f, armorFillPaint);
            } else if (left) {
                canvas.drawRect(12f, 6.5f, 20f, 8.5f, armorFillPaint);
            } else {
                canvas.drawRect(20f, 6.5f, 28f, 8.5f, armorFillPaint);
            }
            if (tier >= ArmorVisual.TIER_IRON) {
                armorFillPaint.setColor(hi);
                canvas.drawRect(17f, 0f, 23f, 2.5f, armorFillPaint);
            }
            if (tier >= ArmorVisual.TIER_STEEL) {
                armorFillPaint.setColor(dark);
                canvas.drawRect(18f, -1f, 22f, 1f, armorFillPaint);
            }
        }

        if (ps.armorGloves) {
            if (left) {
                drawArmorPad(canvas, 5f, 21f, 5f, 5f, hi, mid, dark);
                drawArmorPad(canvas, 22f, 21f, 5f, 5f, hi, mid, dark);
            } else if (right) {
                drawArmorPad(canvas, 13f, 21f, 5f, 5f, hi, mid, dark);
                drawArmorPad(canvas, 29f, 21f, 5f, 5f, hi, mid, dark);
            } else {
                drawArmorPad(canvas, 4f, 21f, 5f, 5f, hi, mid, dark);
                drawArmorPad(canvas, 31f, 21f, 5f, 5f, hi, mid, dark);
            }
        }

        if (ps.armorShoes) {
            armorOutlinePaint.setColor(0xCC140F0B);
            canvas.drawRect(9f, 33f, 18f, 38.5f, armorOutlinePaint);
            canvas.drawRect(22f, 33f, 31f, 38.5f, armorOutlinePaint);
            armorFillPaint.setColor(dark);
            canvas.drawRect(10f, 34f, 17f, 37.5f, armorFillPaint);
            canvas.drawRect(23f, 34f, 30f, 37.5f, armorFillPaint);
            armorFillPaint.setColor(mid);
            canvas.drawRect(10f, 34f, 17f, 35.5f, armorFillPaint);
            canvas.drawRect(23f, 34f, 30f, 35.5f, armorFillPaint);
        }

        if (ps.armorShield) {
            float sx;
            float sy;
            if (down) {
                sx = 25f;
                sy = 16f;
            } else if (up) {
                sx = 1f;
                sy = 15f;
            } else if (left) {
                sx = 0f;
                sy = 14f;
            } else {
                sx = 26f;
                sy = 14f;
            }
            float sw = 14f;
            float sh = 18f;
            if (shieldIcon != null) {
                spriteDst.set(sx + 1.5f, sy + 1.5f, sx + 1.5f + sw, sy + 1.5f + sh);
                canvas.drawBitmap(shieldIcon, null, spriteDst, armorShieldShadowPaint);
                spriteDst.set(sx, sy, sx + sw, sy + sh);
                Paint sp = tier >= 1 && tier < armorShieldPaints.length
                        ? armorShieldPaints[tier] : armorShieldPaints[1];
                canvas.drawBitmap(shieldIcon, null, spriteDst, sp);
            } else {
                armorOutlinePaint.setColor(0xCC140F0B);
                canvas.drawRect(sx - 1f, sy - 1f, sx + sw + 1f, sy + sh + 1f,
                        armorOutlinePaint);
                armorFillPaint.setColor(mid);
                canvas.drawRect(sx, sy, sx + sw, sy + sh, armorFillPaint);
                armorFillPaint.setColor(dark);
                canvas.drawRect(sx + sw * 0.5f, sy, sx + sw * 0.5f + 1.5f,
                        sy + sh, armorFillPaint);
            }
        }

        canvas.restore();
    }

    private void drawArmorPad(Canvas canvas, float x, float y, float w, float h,
                              int hi, int mid, int dark) {
        armorOutlinePaint.setColor(0xCC140F0B);
        canvas.drawRect(x - 1f, y - 1f, x + w + 1f, y + h + 1f, armorOutlinePaint);
        armorFillPaint.setColor(mid);
        canvas.drawRect(x, y, x + w, y + h, armorFillPaint);
        armorFillPaint.setColor(hi);
        canvas.drawRect(x + 1f, y, x + w - 1f, y + 1.8f, armorFillPaint);
        armorFillPaint.setColor(dark);
        canvas.drawRect(x, y + h - 1.8f, x + w, y + h, armorFillPaint);
    }

    private static int dirIndex(MainModel.Richtung r) {
        return LightMaskKey.dirIndex(r);
    }

    private static int orkIndex(MainModel.Richtung r) {
        if (r == null) {
            return 1;
        }
        switch (r) {
            case RIGHT:
                return 0;
            case DOWN:
                return 1;
            case UP:
                return 2;
            case LEFT:
                return 3;
            default:
                return 1;
        }
    }

    private static Bitmap frame1D(Bitmap[] arr, int index) {
        if (arr == null || arr.length == 0) {
            return null;
        }
        int i = ((index % arr.length) + arr.length) % arr.length;
        return arr[i];
    }

    private static Bitmap frame2D(Bitmap[][] arr, int a, int b) {
        if (arr == null || arr.length == 0 || arr[0] == null || arr[0].length == 0) {
            return null;
        }
        int ia = ((a % arr.length) + arr.length) % arr.length;
        int ib = ((b % arr[0].length) + arr[0].length) % arr[0].length;
        return arr[ia][ib];
    }

    private void drawFrame(Canvas canvas, Bitmap bmp, float x, float y) {
        if (bmp == null) {
            return;
        }
        spriteDst.set(x, y, x + FIELDSIZE, y + FIELDSIZE);
        canvas.drawBitmap(bmp, null, spriteDst, spriteContrastPaint);
    }

    /**
     * Schwebetexte (XP, Muenzen, Schaden, Funde) in Weltkoordinaten, aber auf
     * der UI-Ebene. Die Sichtbarkeit entscheidet {@link FogRenderPolicy}.
     */
    private void drawFloatingTexts(Canvas canvas, int w, int h, boolean[][] fogRef) {
        List<EffectSnap> snaps = effectSnaps;
        if (snaps.isEmpty()) {
            return;
        }
        textPaint.setTextSize(20f);
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setStrokeWidth(4f);
        textPaint.setStrokeJoin(Paint.Join.ROUND);
        canvas.save();
        canvas.clipRect(0f, 0f, w, h);
        canvas.scale(viewportScale, viewportScale);
        for (EffectSnap e : snaps) {
            if (!FogRenderPolicy.shouldDrawText(fogRef, e.content, e.x, e.y, FIELDSIZE)) {
                continue;
            }
            if (e.x < viewportx - FIELDSIZE || e.x > viewportx + FIELDSIZE + worldW
                    || e.y < viewporty - FIELDSIZE || e.y > viewporty + FIELDSIZE + worldH) {
                continue;
            }
            float x = e.x - viewportx + FIELDSIZE / 2f;
            float y = e.y - viewporty;
            if ("*".equals(e.content)) {
                // Einschlag (Schockwelle, Explosion, Ketten) als Funkenstern statt Textzeichen.
                float cy = y + FIELDSIZE / 2f;
                textPaint.setStyle(Paint.Style.STROKE);
                textPaint.setColor(Color.rgb(e.r, e.g, e.b));
                for (int i = 0; i < 8; i++) {
                    double angle = i * Math.PI / 4;
                    float outer = FIELDSIZE * (i % 2 == 0 ? 0.45f : 0.32f);
                    float ux = (float) Math.cos(angle);
                    float uy = (float) Math.sin(angle);
                    canvas.drawLine(x + ux * FIELDSIZE * 0.12f, cy + uy * FIELDSIZE * 0.12f,
                            x + ux * outer, cy + uy * outer, textPaint);
                }
                canvas.drawCircle(x, cy, FIELDSIZE * 0.1f, textPaint);
                continue;
            }
            boolean crit = e.content.length() > 1 && e.content.endsWith("!")
                    && Character.isDigit(e.content.charAt(0));
            float textSize = textPaint.getTextSize();
            if (crit) {
                textPaint.setTextSize(textSize * 1.7f);
            }
            textPaint.setStyle(Paint.Style.STROKE);
            textPaint.setColor(0xD0000000);
            canvas.drawText(e.content, x, y, textPaint);
            textPaint.setStyle(Paint.Style.FILL);
            textPaint.setColor(crit ? 0xFFFF9A1F : Color.rgb(e.r, e.g, e.b));
            canvas.drawText(e.content, x, y, textPaint);
            textPaint.setTextSize(textSize);
        }
        canvas.restore();
    }

    /** Zeichnet einen feindlichen Pfeil samt warmem Schweif in beiden Lichtmodi. */
    private void drawFlyingArrow(Canvas canvas, EntitySnap e, float dx, float dy) {
        float ux = e.dirX;
        float uy = e.dirY;
        float len = (float) Math.sqrt(ux * ux + uy * uy);
        if (len < 0.001f) {
            ux = 0f;
            uy = 1f;
        } else {
            ux /= len;
            uy /= len;
        }
        float px = -uy;
        float py = ux;
        float cx = dx + FIELDSIZE / 2f;
        float cy = dy + FIELDSIZE / 2f;
        float tipX = cx + ux * 11f;
        float tipY = cy + uy * 11f;
        float tailX = cx - ux * 11f;
        float tailY = cy - uy * 11f;

        if (lightingEnabled && torchGlowBitmap != null) {
            addFxPaint.setStyle(Paint.Style.FILL);
            addFxPaint.setAlpha(90);
            float glowR = 12f;
            lightDstRect.set(cx - glowR, cy - glowR, cx + glowR, cy + glowR);
            canvas.drawBitmap(torchGlowBitmap, null, lightDstRect, addFxPaint);
            addFxPaint.setAlpha(255);
        }

        arrowPaint.setStyle(Paint.Style.STROKE);
        arrowPaint.setStrokeCap(Paint.Cap.ROUND);
        arrowPaint.setStrokeWidth(3f);
        arrowPaint.setColor(0x66FFB050);
        canvas.drawLine(tailX - ux * 9f, tailY - uy * 9f, tailX, tailY, arrowPaint);
        arrowPaint.setStrokeWidth(2.5f);
        arrowPaint.setColor(0xFFFFE08A);
        canvas.drawLine(tailX, tailY, tipX, tipY, arrowPaint);

        arrowPaint.setStyle(Paint.Style.FILL);
        arrowPaint.setColor(0xFFFFFFFF);
        arrowPath.reset();
        arrowPath.moveTo(tipX, tipY);
        arrowPath.lineTo(tipX - ux * 6f + px * 3.5f, tipY - uy * 6f + py * 3.5f);
        arrowPath.lineTo(tipX - ux * 6f - px * 3.5f, tipY - uy * 6f - py * 3.5f);
        arrowPath.close();
        canvas.drawPath(arrowPath, arrowPaint);

        arrowPaint.setStyle(Paint.Style.STROKE);
        arrowPaint.setStrokeWidth(2f);
        arrowPaint.setColor(0xFFE0B050);
        canvas.drawLine(tailX, tailY, tailX + ux * 4f + px * 3f,
                tailY + uy * 4f + py * 3f, arrowPaint);
        canvas.drawLine(tailX, tailY, tailX + ux * 4f - px * 3f,
                tailY + uy * 4f - py * 3f, arrowPaint);
        arrowPaint.setStrokeCap(Paint.Cap.BUTT);
    }

    /**
     * Nicht-interaktiver Kompass als kleine, beruehrungsdurchlaessige Canvas-
     * Grafik. Der Pfeil zeigt absolut in Weltkoordinaten (Norden = Bild oben);
     * nur der Pfeil rotiert, das Ziel-Icon bleibt daneben aufrecht.
     */
    private void drawWaypointGuide(Canvas canvas, int w, int h,
                                   float playerX, float playerY, long nowMillis) {
        if (!waypointGuideVisible || playerSnap == null) {
            return;
        }
        waypointGuide.fillRenderState(playerX, playerY, waypointRenderState);
        WaypointGuide.RenderState state = waypointRenderState;
        if (!state.visible) {
            return;
        }

        float dp = density > 0f ? density : 1f;
        float badgeW = 64f * dp;
        float badgeH = 42f * dp;
        float margin = 8f * dp;
        float top = 12f * dp;
        float left = (w - badgeW) / 2f;
        HudLayout hud = currentHudLayout(w, h);
        float minLeft = hud.right() + margin;
        float maxLeft = touch.getTopRightLeft() - margin - badgeW;
        if (minLeft <= maxLeft) {
            left = Math.max(minLeft, Math.min(maxLeft, left));
        } else {
            // Schmale Displays mit Cutout: freie schwebende Position unter HUD/Buttons.
            left = Math.max(margin, Math.min(w - margin - badgeW, left));
            top = Math.max(hud.bottom(), touch.getMenuBottom()) + margin;
        }
        if (left < 0 || left + badgeW > w || top + badgeH > h) {
            return;
        }

        tempRect.set(left, top, left + badgeW, top + badgeH);
        canvas.drawRoundRect(tempRect, 12f * dp, 12f * dp, hudBgPaint);
        hudBorderPaint.setStrokeWidth(1.2f * dp);
        canvas.drawRoundRect(tempRect, 12f * dp, 12f * dp, hudBorderPaint);

        float arrowCx = left + 21f * dp;
        float arrowCy = top + badgeH / 2f
                + (float) Math.sin(nowMillis * (Math.PI * 2.0 / 1400.0)) * 1.5f * dp;
        arrowPath.reset();
        arrowPath.moveTo(arrowCx, arrowCy - 13f * dp);
        arrowPath.lineTo(arrowCx + 9f * dp, arrowCy - 2f * dp);
        arrowPath.lineTo(arrowCx + 3.5f * dp, arrowCy - 2f * dp);
        arrowPath.lineTo(arrowCx + 3.5f * dp, arrowCy + 11f * dp);
        arrowPath.lineTo(arrowCx - 3.5f * dp, arrowCy + 11f * dp);
        arrowPath.lineTo(arrowCx - 3.5f * dp, arrowCy - 2f * dp);
        arrowPath.lineTo(arrowCx - 9f * dp, arrowCy - 2f * dp);
        arrowPath.close();

        canvas.save();
        canvas.rotate(state.angleDegrees, arrowCx, arrowCy);
        arrowPaint.setStyle(Paint.Style.STROKE);
        arrowPaint.setStrokeWidth(3f * dp);
        arrowPaint.setStrokeJoin(Paint.Join.ROUND);
        arrowPaint.setColor(0xCC000000);
        canvas.drawPath(arrowPath, arrowPaint);
        arrowPaint.setStyle(Paint.Style.FILL);
        arrowPaint.setColor(state.icon == WaypointGuide.Icon.KEY
                ? 0xFFFFD35A : 0xFFB9E7FF);
        canvas.drawPath(arrowPath, arrowPaint);
        canvas.restore();

        Bitmap icon = state.icon == WaypointGuide.Icon.KEY
                ? keyimage : frame1D(stairsimage, 0);
        if (icon != null) {
            float iconLeft = left + badgeW - 25f * dp;
            float iconTop = top + (badgeH - 20f * dp) / 2f;
            spriteDst.set(iconLeft, iconTop, iconLeft + 20f * dp, iconTop + 20f * dp);
            canvas.drawBitmap(icon, null, spriteDst, waypointIconPaint);
        }
    }

    private ScreenShape screenShape(int w, int h) {
        return new ScreenShape(w, h, cutoutRects, cornerRadii);
    }

    private HudLayout currentHudLayout(int w, int h) {
        float topRightLeft = touch.getTopRightLeft();
        if (hudLayout == null || hudLayoutW != w || hudLayoutH != h
                || hudLayoutDensity != density || hudLayoutCutouts != cutoutRects
                || hudLayoutCorners != cornerRadii || hudLayoutTopRightLeft != topRightLeft) {
            hudLayout = HudLayout.compute(screenShape(w, h), density, topRightLeft);
            hudLayoutW = w;
            hudLayoutH = h;
            hudLayoutDensity = density;
            hudLayoutCutouts = cutoutRects;
            hudLayoutCorners = cornerRadii;
            hudLayoutTopRightLeft = topRightLeft;
        }
        return hudLayout;
    }

    private void drawHud(Canvas canvas, int w, int h, PlayerSnap ps, long now) {
        if (ps == null) {
            return;
        }
        HudLayout L = currentHudLayout(w, h);
        if (L.width <= 0f || L.height <= 0f) {
            return;
        }
        float dp = density;
        float panelRadius = 10f * dp;
        tempRect.set(L.left, L.top, L.left + L.width, L.top + L.height);
        canvas.drawRoundRect(tempRect, panelRadius, panelRadius, hudBgPaint);
        hudBorderPaint.setStrokeWidth(1.2f * dp);
        canvas.drawRoundRect(tempRect, panelRadius, panelRadius, hudBorderPaint);

        if (heartIcon != null) {
            float heartAspect = heartIcon.getWidth() / (float) heartIcon.getHeight();
            float drawW = L.heartSize;
            float drawH = L.heartSize;
            if (heartAspect > 1f) {
                drawH = L.heartSize / heartAspect;
            } else {
                drawW = L.heartSize * heartAspect;
            }
            float drawLeft = L.heartLeft + (L.heartSize - drawW) / 2f;
            float drawTop = L.heartTop + (L.heartSize - drawH) / 2f;
            spriteDst.set(drawLeft, drawTop, drawLeft + drawW, drawTop + drawH);
            canvas.drawBitmap(heartIcon, null, spriteDst, hudIconPaint);
        }

        float frac = ps.maxHp > 0
                ? Math.max(0f, Math.min(1f, ps.hp / (float) ps.maxHp))
                : 0f;
        boolean lowHp = ps.maxHp > 0 && frac <= LOW_HP_THRESHOLD;
        float pulse = lowHp ? LightingLayout.lowHpPulse(now) : 0f;

        // Große HP-Zeile, bei Bedarf an die Panelbreite angepasst.
        hudSb.setLength(0);
        hudSb.append("HP ").append(ps.hp).append(" / ").append(ps.maxHp);
        if (keyimage != null) {
            // Gedimmt, bis der Schlüssel dieses Levels eingesammelt ist.
            keyHudPaint.setAlpha(ps.keyFound ? 255 : 55);
            spriteDst.set(L.keyLeft, L.keyTop, L.keyLeft + L.keySize, L.keyTop + L.keySize);
            canvas.drawBitmap(keyimage, null, spriteDst, keyHudPaint);
        }
        float innerRight = L.keyLeft - 4f * dp;
        float maxTextW = Math.max(0f, innerRight - L.hpTextLeft);
        float textSize = L.hpTextSize;
        float minTextSize = 12f * dp;
        hudTextPaint.setTextSize(textSize);
        float tw = hudTextPaint.measureText(hudSb, 0, hudSb.length());
        for (int attempt = 0; attempt < 4 && tw > maxTextW && maxTextW > 0f; attempt++) {
            textSize = Math.max(minTextSize, textSize * maxTextW / tw);
            hudTextPaint.setTextSize(textSize);
            tw = hudTextPaint.measureText(hudSb, 0, hudSb.length());
            if (textSize <= minTextSize) {
                break;
            }
        }
        if (lowHp) {
            int tint = Math.round(70f * pulse);
            hudTextPaint.setColor(Color.rgb(255, 255 - tint, 255 - tint));
        } else {
            hudTextPaint.setColor(Color.WHITE);
        }
        Paint.FontMetrics fm = hudTextPaint.getFontMetrics();
        float baseline = L.heroCenterY - (fm.ascent + fm.descent) / 2f;
        canvas.drawText(hudSb, 0, hudSb.length(), L.hpTextLeft, baseline, hudTextPaint);

        drawHealthBar(canvas, L, frac, lowHp, pulse, dp);
        drawManaBar(canvas, L, ps, dp);
        drawXpBar(canvas, w, h, L, ps, now, dp);
        drawSecondaryStats(canvas, L, ps, dp);
        if (ps.dev) {
            hudTextPaint.setTextSize(13f * dp);
            hudTextPaint.setColor(0xFFFF5060);
            canvas.drawText("DEV", L.left + L.width + 6f * dp, L.top + 14f * dp, hudTextPaint);
        }
    }

    private void drawManaBar(Canvas canvas, HudLayout L, PlayerSnap ps, float dp) {
        float radius = L.manaHeight / 2f;
        float frac = ps.maxMana > 0
                ? Math.max(0f, Math.min(1f, ps.mana / (float) ps.maxMana)) : 0f;
        controlFillPaint.setStyle(Paint.Style.FILL);
        controlFillPaint.setColor(0xFF161430);
        tempRect.set(L.barLeft, L.manaTop, L.barRight(), L.manaTop + L.manaHeight);
        canvas.drawRoundRect(tempRect, radius, radius, controlFillPaint);
        if (frac > 0f) {
            controlFillPaint.setColor(0xFF5B5BE0);
            tempRect.right = L.barLeft + L.barWidth * frac;
            canvas.drawRoundRect(tempRect, radius, radius, controlFillPaint);
        }
        hudSb.setLength(0);
        hudSb.append("MP ").append(ps.mana).append(" / ").append(ps.maxMana);
        if (ps.manaPotions > 0) {
            hudSb.append("  · Manatränke ").append(ps.manaPotions);
        }
        hudTextPaint.setTextSize(L.manaHeight * 0.9f);
        hudTextPaint.setColor(Color.WHITE);
        Paint.FontMetrics fm = hudTextPaint.getFontMetrics();
        canvas.drawText(hudSb, 0, hudSb.length(), L.barLeft + 4f * dp,
                L.manaTop + L.manaHeight / 2f - (fm.ascent + fm.descent) / 2f, hudTextPaint);
    }

    /** Levelabzeichen, animierter XP-Balken und Blitz beim Stufenaufstieg. */
    private void drawXpBar(Canvas canvas, int w, int h, HudLayout L, PlayerSnap ps,
                           long now, float dp) {
        XpProgress progress = XpProgress.of(ps.xp, ps.xpPrevious, ps.xpNext);
        xpAnimator.update(ps.lvl, ps.xp, progress.fraction, now);
        float flash = xpAnimator.levelFlash(now);
        float glow = xpAnimator.gainGlow(now);
        float blink = 0.65f + 0.35f * (float) Math.cos(now / 90.0);

        float barH = L.xpHeight * 0.66f;
        float barTop = L.xpTop + (L.xpHeight - barH) / 2f;
        float radius = barH / 2f;
        xpPaint.setStyle(Paint.Style.FILL);
        xpPaint.setColor(UiStyle.XP_TRACK);
        tempRect.set(L.xpLeft, barTop, L.xpLeft + L.xpWidth, barTop + barH);
        canvas.drawRoundRect(tempRect, radius, radius, xpPaint);
        float fillW = L.xpWidth * xpAnimator.shownFraction(now);
        if (fillW > 0.5f) {
            xpPaint.setColor(UiStyle.XP_FILL);
            float fr = Math.min(radius, fillW / 2f);
            tempRect.set(L.xpLeft, barTop, L.xpLeft + fillW, barTop + barH);
            canvas.drawRoundRect(tempRect, fr, fr, xpPaint);
            if (glow > 0f) {
                xpPaint.setColor(Color.argb(Math.round(150f * glow), 255, 255, 255));
                canvas.drawRoundRect(tempRect, fr, fr, xpPaint);
            }
        }
        xpPaint.setStyle(Paint.Style.STROKE);
        xpPaint.setStrokeWidth(dp);
        xpPaint.setColor(UiStyle.BORDER);
        tempRect.set(L.xpLeft, barTop, L.xpLeft + L.xpWidth, barTop + barH);
        canvas.drawRoundRect(tempRect, radius, radius, xpPaint);

        hudTextPaint.setTextSize(barH * 0.72f);
        hudTextPaint.setTextAlign(Paint.Align.CENTER);
        hudTextPaint.setColor(UiStyle.TEXT);
        hudTextPaint.setShadowLayer(2f * dp, 0f, dp, 0xFF000000);
        Paint.FontMetrics fm = hudTextPaint.getFontMetrics();
        canvas.drawText(progress.label, L.xpLeft + L.xpWidth / 2f,
                barTop + barH / 2f - (fm.ascent + fm.descent) / 2f, hudTextPaint);

        float cx = L.badgeLeft + L.badgeSize / 2f;
        float cy = L.xpTop + L.xpHeight / 2f;
        float r = L.badgeSize / 2f * (1f + 0.25f * flash * blink);
        xpPaint.setStyle(Paint.Style.FILL);
        xpPaint.setColor(flash > 0f ? UiStyle.GOLD : UiStyle.SURFACE);
        canvas.drawCircle(cx, cy, r, xpPaint);
        xpPaint.setStyle(Paint.Style.STROKE);
        xpPaint.setStrokeWidth(2f * dp);
        xpPaint.setColor(UiStyle.GOLD);
        canvas.drawCircle(cx, cy, r, xpPaint);
        hudTextPaint.setTextSize(L.badgeSize * 0.56f);
        hudTextPaint.setColor(flash > 0f ? UiStyle.SCREEN_BG : UiStyle.GOLD);
        hudTextPaint.clearShadowLayer();
        fm = hudTextPaint.getFontMetrics();
        hudSb.setLength(0);
        hudSb.append(ps.lvl);
        canvas.drawText(hudSb, 0, hudSb.length(), cx, cy - (fm.ascent + fm.descent) / 2f,
                hudTextPaint);
        hudTextPaint.setTextAlign(Paint.Align.LEFT);
        hudTextPaint.setColor(Color.WHITE);

        if (flash > 0f) {
            xpPaint.setStyle(Paint.Style.FILL);
            xpPaint.setColor(Color.argb(Math.round(70f * flash * flash), 255, 210, 90));
            canvas.drawRect(0f, 0f, w, h, xpPaint);
            xpPaint.setStyle(Paint.Style.STROKE);
            xpPaint.setStrokeWidth(4f * dp);
            xpPaint.setColor(Color.argb(Math.round(255f * flash * blink), 255, 214, 100));
            tempRect.set(L.left, L.top, L.right(), L.bottom());
            canvas.drawRoundRect(tempRect, UiStyle.RADIUS_DP * dp, UiStyle.RADIUS_DP * dp,
                    xpPaint);
        }
    }

    private void drawHealthBar(Canvas canvas, HudLayout L, float frac,
                               boolean lowHp, float pulse, float dp) {
        float radius = L.barHeight / 2f;
        tempRect.set(L.barLeft, L.barTop, L.barRight(), L.barBottom());
        canvas.drawRoundRect(tempRect, radius, radius, hudBarTrackPaint);

        float fillW = L.barWidth * frac;
        if (fillW > 0.5f) {
            if (lowHp) {
                int r = 190 + Math.round(65f * pulse);
                int g = 22 + Math.round(72f * pulse);
                int b = 22 + Math.round(48f * pulse);
                hudBarFillPaint.setColor(Color.rgb(r, g, b));
            } else {
                hudBarFillPaint.setColor(0xFFD93434);
            }
            float fr = Math.min(radius, fillW / 2f);
            tempRect.set(L.barLeft, L.barTop, L.barLeft + fillW, L.barBottom());
            canvas.drawRoundRect(tempRect, fr, fr, hudBarFillPaint);

            float inset = Math.min(fillW * 0.25f, 2f * dp);
            float hlLeft = L.barLeft + inset;
            float hlRight = L.barLeft + fillW - inset;
            if (hlRight > hlLeft + 1f) {
                float hlTop = L.barTop + 1.5f * dp;
                float hlBottom = Math.min(L.barBottom() - 1.5f * dp,
                        hlTop + Math.max(1f * dp, L.barHeight * 0.34f));
                if (hlBottom > hlTop) {
                    float hlRadius = Math.min((hlBottom - hlTop) / 2f,
                            (hlRight - hlLeft) / 2f);
                    tempRect.set(hlLeft, hlTop, hlRight, hlBottom);
                    canvas.drawRoundRect(tempRect, hlRadius, hlRadius, hudBarHighlightPaint);
                }
            }
        }
        if (lowHp) {
            // Dezenter roter Pulsrand um den Balken bei niedriger HP.
            hudBarHighlightPaint.setStyle(Paint.Style.STROKE);
            hudBarHighlightPaint.setStrokeWidth((1.5f + 1.5f * pulse) * dp);
            hudBarHighlightPaint.setColor(Color.argb(Math.round(70f + 150f * pulse), 255, 60, 44));
            float grow = 1.5f * dp;
            tempRect.set(L.barLeft - grow, L.barTop - grow,
                    L.barRight() + grow, L.barBottom() + grow);
            canvas.drawRoundRect(tempRect, radius + grow, radius + grow, hudBarHighlightPaint);
            hudBarHighlightPaint.setStyle(Paint.Style.FILL);
            hudBarHighlightPaint.setColor(0x33FFFFFF);
        }
    }

    private static final String[] HUD_STAT_LABELS = {"DMG ", "DEF ", ""};

    private void appendSecondaryStat(int index, PlayerSnap ps) {
        hudSb.setLength(0);
        hudSb.append(HUD_STAT_LABELS[index]);
        switch (index) {
            case 0:
                hudSb.append(ps.dmg);
                break;
            case 1:
                hudSb.append(ps.defence);
                break;
            default:
                hudSb.append(ps.coins);
                break;
        }
    }

    private Bitmap secondaryStatIcon(int index) {
        switch (index) {
            case 0:
                return daggerIcon;
            case 1:
                return shieldIcon;
            default:
                return coinimage;
        }
    }

    private void drawSecondaryStats(Canvas canvas, HudLayout L, PlayerSnap ps, float dp) {
        float icon = L.secondaryIconSize;
        float iconTextGap = 2.5f * dp;
        float gap = L.secondaryGap;
        float avail = Math.max(0f, L.width - 2f * L.padding);
        float textSize = L.secondaryTextSize;
        float minText = 8f * dp;
        float total = 0f;
        for (int attempt = 0; attempt < 4; attempt++) {
            hudTextPaint.setTextSize(textSize);
            total = 0f;
            for (int i = 0; i < HUD_STAT_LABELS.length; i++) {
                appendSecondaryStat(i, ps);
                total += icon + iconTextGap
                        + hudTextPaint.measureText(hudSb, 0, hudSb.length());
                if (i < HUD_STAT_LABELS.length - 1) {
                    total += gap;
                }
            }
            if (total <= avail || textSize <= minText || total <= 0f) {
                break;
            }
            textSize = Math.max(minText, textSize * avail / total * 0.99f);
        }

        hudTextPaint.setColor(0xFFD6DAE6);
        Paint.FontMetrics fm = hudTextPaint.getFontMetrics();
        float baseline = L.secondaryCenterY - (fm.ascent + fm.descent) / 2f;
        float x = L.left + L.padding;
        for (int i = 0; i < HUD_STAT_LABELS.length; i++) {
            Bitmap iconBmp = secondaryStatIcon(i);
            if (iconBmp != null) {
                float aspect = iconBmp.getWidth() / (float) iconBmp.getHeight();
                float drawW = icon;
                float drawH = icon;
                if (aspect > 1f) {
                    drawH = icon / aspect;
                } else {
                    drawW = icon * aspect;
                }
                float left = x + (icon - drawW) / 2f;
                float top = L.secondaryCenterY - drawH / 2f;
                spriteDst.set(left, top, left + drawW, top + drawH);
                canvas.drawBitmap(iconBmp, null, spriteDst, hudIconPaint);
            }
            x += icon + iconTextGap;
            appendSecondaryStat(i, ps);
            canvas.drawText(hudSb, 0, hudSb.length(), x, baseline, hudTextPaint);
            x += hudTextPaint.measureText(hudSb, 0, hudSb.length());
            if (i < HUD_STAT_LABELS.length - 1) {
                x += gap;
            }
        }
        hudTextPaint.setColor(Color.WHITE);
    }

    private void drawMessageLog(Canvas canvas, int w, int h) {
        List<MessageLog.VisibleLine> lines = MessageLog.shared()
                .getRecentVisibleLines(3, System.currentTimeMillis(), MESSAGE_TTL_MS);
        if (lines.isEmpty()) {
            return;
        }
        HudLayout L = currentHudLayout(w, h);
        float left = HudLayout.MARGIN_DP * density;
        float top = L.bottom() + 4f * density;
        float menuLeft = touch.getTopRightLeft();
        float maxW = menuLeft - left - 12f * density;
        if (maxW < 120f * density) {
            maxW = w * 0.55f;
        }
        float textSize = 12f * density;
        logTextPaint.setTextSize(textSize);
        Paint.FontMetrics fm = logTextPaint.getFontMetrics();
        float lineH = (fm.descent - fm.ascent) * 1.1f;
        float pad = 5f * density;
        // Nie ins Steuerkreuz hineinragen: notfalls aeltere Zeilen weglassen.
        float room = touch.getDpadCy() - touch.getDpadRadius() - top - 2f * pad;
        int fit = Math.max(0, (int) (room / lineH));
        if (fit == 0) {
            return;
        }
        if (lines.size() > fit) {
            lines = lines.subList(lines.size() - fit, lines.size());
        }

        String[] ellipsized = new String[lines.size()];
        float maxLineW = 0;
        for (int i = 0; i < lines.size(); i++) {
            CharSequence cs = TextUtils.ellipsize(lines.get(i).getText(), logTextPaint,
                    maxW, TextUtils.TruncateAt.END);
            ellipsized[i] = cs.toString();
            maxLineW = Math.max(maxLineW, logTextPaint.measureText(ellipsized[i]));
        }
        float bottom = top + lineH * lines.size() + pad * 2;
        left += screenShape(w, h).inwardShift(true, density, new float[]{left, top,
                left + maxLineW + pad * 2, bottom, UiStyle.RADIUS_DP * density});
        tempRect.set(left, top, left + maxLineW + pad * 2, bottom);
        canvas.drawRoundRect(tempRect, UiStyle.RADIUS_DP * density,
                UiStyle.RADIUS_DP * density, logBgPaint);
        float baseline = top + pad - fm.ascent;
        for (int i = 0; i < lines.size(); i++) {
            long remaining = MESSAGE_TTL_MS - lines.get(i).getAgeMillis();
            float alpha = remaining >= MESSAGE_FADE_MS
                    ? 1f
                    : Math.max(0f, Math.min(1f, remaining / (float) MESSAGE_FADE_MS));
            logTextPaint.setColor(Color.WHITE);
            logTextPaint.setAlpha(Math.round(alpha * 255f));
            canvas.drawText(ellipsized[i], left + pad, baseline, logTextPaint);
            baseline += lineH;
        }
        logTextPaint.setAlpha(255);
    }

    private void drawControls(Canvas canvas, PlayerSnap ps) {
        if (ps != null) {
            drawSkillControls(canvas, ps);
        }
        drawDpad(canvas);
        drawRoundButton(canvas, touch.getAttackCx(), touch.getAttackCy(), touch.getAttackRadius(),
                TouchControlsState.Action.ATTACK);
        drawRoundButton(canvas, touch.getActionCx(), touch.getActionCy(), touch.getActionRadius(),
                TouchControlsState.Action.ACTION);
        drawRoundButton(canvas, touch.getPotionCx(), touch.getPotionCy(), touch.getPotionRadius(),
                TouchControlsState.Action.POTION);
        drawRoundButton(canvas, touch.getShootCx(), touch.getShootCy(), touch.getShootRadius(),
                TouchControlsState.Action.SHOOT);
        drawRoundButton(canvas, touch.getSlashCx(), touch.getSlashCy(), touch.getSlashRadius(),
                TouchControlsState.Action.SLASH);
        drawTopRightButton(canvas, touch.getMapLeft(), touch.getMapTop(),
                touch.getMapRight(), touch.getMapBottom(), TouchControlsState.Action.MAP);
        drawTopRightButton(canvas, touch.getInventoryLeft(), touch.getInventoryTop(),
                touch.getInventoryRight(), touch.getInventoryBottom(),
                TouchControlsState.Action.INVENTORY);
        drawTopRightButton(canvas, touch.getMenuLeft(), touch.getMenuTop(),
                touch.getMenuRight(), touch.getMenuBottom(), TouchControlsState.Action.MENU);
    }

    private void drawSkillControls(Canvas canvas, PlayerSnap ps) {
        float r = touch.getExtraRadius();
        drawRoundButton(canvas, touch.getDodgeCx(), touch.getDodgeCy(), r,
                TouchControlsState.Action.DODGE);
        drawCooldown(canvas, touch.getDodgeCx(), touch.getDodgeCy(), r,
                ps.dodgeCooldown, ps.dodgeSeconds);
        for (int i = 0; i < ACTIVE_SKILLS.length; i++) {
            touch.setSkillShown(i, ps.skillLearned[i]);
            if (!ps.skillLearned[i]) {
                continue;
            }
            float cx = touch.getSkillCx(i);
            float cy = touch.getSkillCy();
            drawRoundButton(canvas, cx, cy, r, TouchControlsState.Action.values()[
                    TouchControlsState.Action.SKILL1.ordinal() + i]);
            if (!ps.skillAffordable[i]) {
                controlFillPaint.setColor(0x99202070);
                canvas.drawCircle(cx, cy, r, controlFillPaint);
            }
            drawCooldown(canvas, cx, cy, r, ps.skillCooldown[i], ps.skillSeconds[i]);
        }
        drawTopRightButton(canvas, touch.getSkillsLeft(), touch.getMenuTop(),
                touch.getSkillsRight(), touch.getMenuBottom(), TouchControlsState.Action.SKILLS);
        if (ps.skillPoints > 0) {
            // Nur Hinweis, kein Dialog: unterbricht keinen Kampf.
            float x = touch.getSkillsRight() - 2f * density;
            float y = touch.getMenuTop() + 4f * density;
            controlFillPaint.setColor(0xFFD03028);
            canvas.drawCircle(x, y, 9f * density, controlFillPaint);
            hudTextPaint.setTextSize(12f * density);
            hudTextPaint.setColor(Color.WHITE);
            String count = String.valueOf(ps.skillPoints);
            canvas.drawText(count, x - hudTextPaint.measureText(count) / 2f,
                    y + 4f * density, hudTextPaint);
            String hint = "Fertigkeitspunkt verfügbar";
            hudTextPaint.setColor(UiStyle.GOLD);
            canvas.drawText(hint, touch.getMenuRight() - hudTextPaint.measureText(hint),
                    touch.getMenuBottom() + 16f * density, hudTextPaint);
            hudTextPaint.setColor(Color.WHITE);
        }
    }

    private void drawCooldown(Canvas canvas, float cx, float cy, float r,
                              float fraction, float seconds) {
        if (fraction <= 0f) {
            return;
        }
        controlFillPaint.setStyle(Paint.Style.FILL);
        controlFillPaint.setColor(0xB0000000);
        tempRect.set(cx - r, cy - r, cx + r, cy + r);
        canvas.drawArc(tempRect, -90f, 360f * Math.min(1f, fraction), true, controlFillPaint);
        String text = String.valueOf((int) Math.ceil(seconds));
        hudTextPaint.setTextSize(r * 0.8f);
        hudTextPaint.setColor(Color.WHITE);
        canvas.drawText(text, cx - hudTextPaint.measureText(text) / 2f, cy + r * 0.28f,
                hudTextPaint);
    }

    private void drawDpad(Canvas canvas) {
        float cx = touch.getDpadCx();
        float cy = touch.getDpadCy();
        float r = touch.getDpadRadius();
        if (r <= 0) {
            return;
        }
        controlFillPaint.setStyle(Paint.Style.FILL);
        controlFillPaint.setColor(0x66000000);
        canvas.drawCircle(cx, cy, r, controlFillPaint);

        int dir = touch.getDirection();
        if (dir != TouchControlsState.DIR_NONE) {
            controlFillPaint.setColor(0x99B75916);
            tempRect.set(cx - r, cy - r, cx + r, cy + r);
            float start;
            switch (dir) {
                case TouchControlsState.DIR_UP:
                    start = 225f;
                    break;
                case TouchControlsState.DIR_DOWN:
                    start = 45f;
                    break;
                case TouchControlsState.DIR_LEFT:
                    start = 135f;
                    break;
                case TouchControlsState.DIR_RIGHT:
                default:
                    start = -45f;
                    break;
            }
            canvas.drawArc(tempRect, start, 90f, true, controlFillPaint);
        }

        controlFillPaint.setColor(0x55000000);
        canvas.drawCircle(cx, cy, r * 0.30f, controlFillPaint);

        controlStrokePaint.setStrokeWidth(2f * density);
        controlStrokePaint.setColor(0xAAFFFFFF);
        canvas.drawCircle(cx, cy, r, controlStrokePaint);

        float arrowDist = r * 0.62f;
        float arrowHalf = r * 0.16f;
        float arrowLen = r * 0.18f;
        int arrowColor = 0xCCFFFFFF;
        drawArrow(canvas, cx, cy - arrowDist, 0, -1, arrowHalf, arrowLen,
                dir == TouchControlsState.DIR_UP ? 0xFFFFB347 : arrowColor);
        drawArrow(canvas, cx, cy + arrowDist, 0, 1, arrowHalf, arrowLen,
                dir == TouchControlsState.DIR_DOWN ? 0xFFFFB347 : arrowColor);
        drawArrow(canvas, cx - arrowDist, cy, -1, 0, arrowHalf, arrowLen,
                dir == TouchControlsState.DIR_LEFT ? 0xFFFFB347 : arrowColor);
        drawArrow(canvas, cx + arrowDist, cy, 1, 0, arrowHalf, arrowLen,
                dir == TouchControlsState.DIR_RIGHT ? 0xFFFFB347 : arrowColor);
    }

    private void drawArrow(Canvas canvas, float x, float y, float dx, float dy,
                           float half, float len, int color) {
        float px = -dy;
        float py = dx;
        float tipX = x + dx * len;
        float tipY = y + dy * len;
        float baseX = x - dx * len;
        float baseY = y - dy * len;
        arrowPath.reset();
        arrowPath.moveTo(tipX, tipY);
        arrowPath.lineTo(baseX + px * half, baseY + py * half);
        arrowPath.lineTo(baseX - px * half, baseY - py * half);
        arrowPath.close();
        controlFillPaint.setStyle(Paint.Style.FILL);
        controlFillPaint.setColor(color);
        canvas.drawPath(arrowPath, controlFillPaint);
    }

    private void drawRoundButton(Canvas canvas, float cx, float cy, float r,
                                 TouchControlsState.Action action) {
        if (r <= 0) {
            return;
        }
        boolean pressed = touch.isButtonPressed(action);
        controlFillPaint.setStyle(Paint.Style.FILL);
        controlFillPaint.setColor(pressed ? UiStyle.CONTROL_PRESSED : UiStyle.CONTROL_FILL);
        canvas.drawCircle(cx, cy, r, controlFillPaint);
        controlStrokePaint.setStrokeWidth((pressed ? 2.5f : UiStyle.STROKE_DP) * density);
        controlStrokePaint.setColor(pressed ? UiStyle.TEXT : UiStyle.CONTROL_BORDER);
        canvas.drawCircle(cx, cy, r, controlStrokePaint);
        buttonIcons.draw(canvas, action, cx, cy, r * (pressed ? 1.02f : 1.12f));
    }

    private void drawTopRightButton(Canvas canvas, float l, float t, float r, float b,
                                    TouchControlsState.Action action) {
        boolean pressed = touch.isButtonPressed(action);
        float radius = UiStyle.RADIUS_DP * density;
        tempRect.set(l, t, r, b);
        controlFillPaint.setStyle(Paint.Style.FILL);
        controlFillPaint.setColor(pressed ? UiStyle.CONTROL_PRESSED : UiStyle.CONTROL_FILL);
        canvas.drawRoundRect(tempRect, radius, radius, controlFillPaint);
        controlStrokePaint.setStrokeWidth((pressed ? 2.5f : UiStyle.STROKE_DP) * density);
        controlStrokePaint.setColor(pressed ? UiStyle.TEXT : UiStyle.CONTROL_BORDER);
        canvas.drawRoundRect(tempRect, radius, radius, controlStrokePaint);
        buttonIcons.draw(canvas, action, (l + r) / 2f, (t + b) / 2f,
                (b - t) * (pressed ? 0.54f : 0.6f));
    }

    // --------------------------------------------------------------- snapshots

    private static final class EntitySnap {
        String type;
        int x;
        int y;
        MainModel.Richtung orient;
        boolean walking;
        boolean attacking;
        boolean hit;
        int counter;
        float windup;
        List<int[]> tiles;
        boolean staggered;
        boolean flag;
        float dirX;
        float dirY;
        int variant;
        /** Ordnungszahl der Zwischenboss-Eigenschaft, -1 = gewöhnlich. */
        int elite = -1;
        boolean awake;
        boolean enraged;
        String name;
        float hpFraction;
    }

    private static final class EffectSnap {
        int x;
        int y;
        String content;
        int r;
        int g;
        int b;
    }

    private static final class PlayerSnap {
        int x;
        int y;
        int hp;
        int maxHp;
        int xp;
        int lvl;
        int xpPrevious;
        int xpNext;
        int dmg;
        int defence;
        int coins;
        boolean dev;
        boolean keyFound;
        int mana;
        int maxMana;
        int manaPotions;
        int skillPoints;
        boolean barrier;
        float dodgeCooldown;
        float dodgeSeconds;
        final boolean[] skillLearned = new boolean[4];
        final boolean[] skillAffordable = new boolean[4];
        final float[] skillCooldown = new float[4];
        final float[] skillSeconds = new float[4];
        MainModel.Richtung orient;
        int armorTier;
        boolean armorBody;
        boolean armorHelmet;
        boolean armorShield;
        boolean armorGloves;
        boolean armorShoes;
        int armorHighlight;
        int armorMid;
        int armorDark;
    }

    private static final class AnimEvent {
        int type;
        int x;
        int y;
        long start;
        MainModel.Richtung orient;
    }
}
