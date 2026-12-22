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

import java.io.File;
import java.io.IOException;
import java.io.InputStream;

/**
 * Einzige Activity: Menü, Story, Spiel, Pause, Hilfe, Credits, Game Over.
 */
public class MainActivity extends Activity implements GameView.Listener {

    private enum Screen { MENU, STORY, GAME }

    private static final int COLOR_BG = 0xFF272727;
    private static final int COLOR_ACCENT = 0xFFB75916;
    private static final int COLOR_WHITE = 0xFFFFFFFF;

    private static final String STORY_TEXT =
            "Du bist ein erfolgloser Abenteurer auf der Suche nach Reichtum. Eines Tages hörst du in einer Taverne von einem verfluchten Gefängnis in den Bergen. Dort soll es viele Schätze zu finden geben, aber auch Gefahren! Schnell besorgst du dir Proviant und machst dich auf den Weg in die Gegend, wo das Gefängnis sein soll. Nach einigen Tagen kommst du an. Du siehst einen großen kahlen Berg.In einem Tal davor rotten einige Steinbauten vor sich hin. Du machst dich dort auf die Suche nach einem Eingang. Schließlich findest du eine zugewachsene und halb verfallene Tür in den Berg. Du überlegst nicht lange und stemmst die Tür auf und machst dich auf den Weg in die Dunkelheit...\n\n";

    private static final String HELP_TEXT =
            "Bedienung:\n"
                    + "Steuerkreuz unten links - Bewegung\n"
                    + "Angriff - Monster angreifen\n"
                    + "Aktion - Türen/Truhen/Gegenstände benutzen\n"
                    + "Trank - Heiltrank benutzen\n"
                    + "Menü - Pausenmenü\n\n"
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
    private Button menuLoadButton;
    private Button pauseLoadButton;
    private TextView gameOverScore;

    private GameController controller;

    private Screen screen = Screen.MENU;
    private boolean hasStartedGame = false;
    private boolean pauseOpen = false;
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
        gameView = new GameView(this, controller);
        gameView.setListener(this);
        controller.setObserver(gameView);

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

        scroll.addView(col, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return scroll;
    }

    private View buildStoryScreen() {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setBackgroundColor(COLOR_ACCENT);
        col.setPadding(dp(14), dp(10), dp(14), dp(10));

        ScrollView scroll = new ScrollView(this);
        TextView text = createText(STORY_TEXT, 16f, COLOR_WHITE, true, false);
        text.setLineSpacing(dp(3), 1f);
        text.setPadding(dp(10), dp(8), dp(10), dp(8));
        scroll.addView(text, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        col.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        Button start = createButton("Start");
        start.setTextSize(20f);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(54));
        lp.setMargins(0, dp(8), 0, 0);
        start.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startGame();
            }
        });
        col.addView(start, lp);
        return col;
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

    // ------------------------------------------------------------ screen flow

    private void showMenu() {
        screen = Screen.MENU;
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
        menuScreen.setVisibility(View.GONE);
        storyScreen.setVisibility(View.GONE);
        gameContainer.setVisibility(View.VISIBLE);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        gameView.requestFocus();
    }

    private void showPause() {
        if (pauseOpen || screen != Screen.GAME || gameOverVisible) {
            return;
        }
        pauseOpen = true;
        controller.pauseGame();
        gameView.cancelTouches();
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
        clearKeyboardDirection();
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
                removePauseOverlay();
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
        if (screen == Screen.GAME && !pauseOpen && !gameOverVisible) {
            showPause();
        }
    }

    // ---------------------------------------------------------------- input

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (screen == Screen.GAME && !gameOverVisible) {
            int keyCode = event.getKeyCode();
            int action = event.getAction();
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
        if (screen == Screen.GAME && !pauseOpen && !gameOverVisible) {
            controller.pauseGame();
            pausedByLifecycle = true;
            gameView.cancelTouches();
            clearKeyboardDirection();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        hideSystemUi();
        if (pausedByLifecycle && screen == Screen.GAME && !pauseOpen && !gameOverVisible) {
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
        if (controller != null) {
            controller.shutdown();
        }
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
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
