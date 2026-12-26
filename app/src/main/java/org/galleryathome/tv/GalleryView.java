package org.galleryathome.tv;

import static android.view.KeyEvent.*;
import static org.galleryathome.tv.Catalogue.*;

import android.content.SharedPreferences;
import android.graphics.*;
import android.os.SystemClock;
import android.view.*;
import java.util.*;
import org.json.JSONArray;

/**
 * Directional navigation and the lifecycle of a single visit. State changes happen on the UI thread.
 */
final class GalleryView extends View {
    static final int HOME = 0, LIST = 1, VIEW = 2, INFO = 3, DETAIL = 4, CREDIT = 5, PREFS = 6;
    static final int ORDER = 0, INTERVAL = 1, QUALITY = 2, CACHE = 3, LOOKAHEAD = 4, CLEAR = 5,
                     HELP = 6;
    static final int TABS = -2, ACTIONS = -1, COLS = 5;
    static final String[] TABS_TEXT = {"Rooms", "Artists", "Genres", "Museums", "Tours", "Favourites"};
    static final String[] ENTRY = {"Play order", "Change every", "Picture quality", "Image cache",
            "Prefetch", "Clear image cache", "Remote guide"};
    static final String[][] CHOICES = {{"In order", "Reverse", "Random"},
            {"10 seconds", "20 seconds", "30 seconds", "1 minute", "2 minutes", "5 minutes"},
            {"Data saver     720p", "Standard     1080p", "High     1440p", "Ultra     4K", "Maximum"},
            {"250 MB", "500 MB"}, {"Off", "Next painting", "Next two paintings"},
            {"Cancel", "Clear cache"}};
    static final int[] SECONDS = {10, 20, 30, 60, 120, 300};
    static final float[] ZOOMS = {1f, 1.5f, 2f, 3f, 4f};
    static final class Hot {
        RectF rect;
        Runnable action;
        Hot(RectF r, Runnable a) {
            rect = r;
            action = a;
        }
    }
    final MainActivity app;
    final Catalogue data;
    final Pictures pics;
    final SharedPreferences prefs;
    final LinkedHashSet<String> saved = new LinkedHashSet<>();
    final ArrayList<Hot> hits = new ArrayList<>();
    final PaintingUI ui;
    final int[] settings = new int[6];
    Route favourites, folder, route;
    int screen = HOME, tab = 0, cursor = ACTIONS, action = 0, rootCursor, rootAction, from,
        viewerReturn;
    int infoItem, settingsItem, sourceItem, picker = -1, choice, zoomIndex;
    boolean gear, play, wait, reduced, pausedApp;
    Walk walk;
    Bitmap photo;
    private String photoSource;
    private String pendingSource;
    String message = "";
    long messageUntil;
    float panX, panY, maxPanX, maxPanY;
    int tier() { return settings[QUALITY]; }
    int interval() { return SECONDS[settings[INTERVAL]]; }
    Route highlights() { return data.groups.get(4).get(0); }
    Route all() { return data.groups.get(4).get(2); }
    Work current() { return data.works.get(walk.id()); }
    boolean showing() { return screen >= VIEW && screen <= CREDIT; }
    boolean favouriteList() { return screen == HOME && tab == 5; }
    Route activeList() { return screen == LIST ? folder : favourites; }
    List<Route> category() { return data.groups.get(tab); }
    int count() { return screen == LIST || tab == 5 ? activeList().ids.size() : category().size(); }
    String value(int which) { return CHOICES[which][which == QUALITY ? tier() : settings[which]]; }
    GalleryView(MainActivity host, Catalogue catalogue, Pictures images, SharedPreferences store) {
        super(host);
        app = host;
        data = catalogue;
        pics = images;
        prefs = store;
        setFocusable(true);
        setFocusableInTouchMode(true);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        settings[ORDER] = prefs.getInt("order", 0);
        settings[INTERVAL] = prefs.getInt("interval", 2);
        settings[QUALITY] = clamp(prefs.getInt("quality", Renditions.STANDARD), 0, Renditions.MAXIMUM);
        settings[CACHE] = prefs.getInt("budget", 250) == 500 ? 1 : 0;
        settings[LOOKAHEAD] = prefs.getInt("ahead", 2);
        try {
            JSONArray ids = new JSONArray(prefs.getString("favourites", "[]"));
            for (int i = 0; i < ids.length(); i++) {
                String id = ids.optString(i);
                if (data.works.containsKey(id)) saved.add(id);
            }
        } catch (Exception ignored) {
        }
        updateFavourites();
        ui = new PaintingUI(this);
        announce();
    }
    private void updateFavourites() {
        favourites = new Route("Favourites", "Your personal collection, in the order you saved it.",
                saved.isEmpty() ? null : saved.iterator().next(), new ArrayList<>(saved));
    }
    void heart() {
        if (walk == null) return;
        boolean added = saved.add(walk.id());
        if (!added) saved.remove(walk.id());
        prefs.edit().putString("favourites", new JSONArray(new ArrayList<>(saved)).toString()).apply();
        boolean wasFavourites = route == favourites;
        updateFavourites();
        if (wasFavourites && !added) {
            walk.removeCurrent();
            route = favourites;
            if (saved.isEmpty()) {
                leavePainting();
                cursor = TABS;
                action = 0;
            } else {
                cursor = Math.min(cursor, saved.size() - 1);
                show(false);
            }
        }
        notifyFor(added ? "Saved to Favourites" : "Removed from Favourites", 1800);
        changed();
    }
    private void announce() {
        String s;
        if (picker >= 0)
            s = picker == HELP ? "Remote guide" : ENTRY[picker] + ", " + CHOICES[picker][choice];
        else if (screen == PREFS)
            s = ENTRY[settingsItem] + (settingsItem < CLEAR ? ", " + value(settingsItem) : "");
        else if (showing()) {
            Work w = current();
            s = w.title + ", " + w.artist;
            if (screen == INFO) s = infoLabels()[infoItem] + ". " + s;
            if (screen == CREDIT) s = "Image credits, " + sourceLabels().get(sourceItem);
            if (screen == DETAIL) s = "Explore, " + ZOOMS[zoomIndex] + " times, " + s;
        } else if (cursor == TABS)
            s = gear ? "Settings" : TABS_TEXT[tab];
        else if (screen == HOME && tab == 0 && cursor == ACTIONS)
            s = new String[] {
                    "Play highlights", "All paintings", data.works.get(data.hero).title}[action];
        else if (cursor == ACTIONS)
            s = activeList().title + ", "
                    + new String[] {"Play", value(ORDER), value(INTERVAL)}[action];
        else if (screen == LIST || tab == 5) {
            Work w = data.works.get(activeList().ids.get(cursor));
            s = w.title + ", " + w.artist;
        } else
            s = category().get(cursor).title;
        setContentDescription(s);
    }
    void changed() {
        announce();
        invalidate();
    }
    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        hits.clear();
        ui.draw(canvas);
    }
    float scale() { return Math.min(getWidth() / 1920f, getHeight() / 1080f); }
    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (event.getAction() == MotionEvent.ACTION_UP) {
            float x = (event.getX() - getWidth() * .5f) / scale() + 960,
                  y = (event.getY() - getHeight() * .5f) / scale() + 540;
            for (int i = hits.size() - 1; i >= 0; i--)
                if (hits.get(i).rect.contains(x, y)) {
                    hits.get(i).action.run();
                    break;
                }
            performClick();
        }
        return true;
    }
    @Override
    public boolean performClick() {
        super.performClick();
        return true;
    }
    void notifyFor(String s, int millis) {
        message = s;
        messageUntil = SystemClock.uptimeMillis() + millis;
        invalidate();
        postInvalidateDelayed(millis + 15);
    }
    private final Runnable cycle = () -> {
        if (play && screen == VIEW && !pausedApp) move(1);
    };
    private final Runnable buffer = this::lookAhead;
    private void lookAhead() {
        if (!showing() || pausedApp || screen == DETAIL || settings[LOOKAHEAD] == 0 || picker >= 0)
            return;
        List<Work> ids = new ArrayList<>();
        for (String id : walk.upcoming())
            if (ids.size() < settings[LOOKAHEAD]) ids.add(data.works.get(id));
        pics.prefetch(ids, tier());
    }
    void schedule() {
        removeCallbacks(cycle);
        boolean running = play && screen == VIEW && picker < 0 && !pausedApp;
        setKeepScreenOn(running);
        // Give the loaded image its full interval. A slow transfer can hold a
        // slide for at most 15 extra seconds before its preview advances.
        if (running) postDelayed(cycle, 1000L * interval() + (wait ? 15000L : 0L));
    }
    void show(boolean keep) {
        removeCallbacks(buffer);
        int quality = screen == DETAIL ? Renditions.MAXIMUM : tier();
        Work work = current();
        String wanted = Pictures.options(work, quality).get(0);
        if (!keep) {
            photo = null;
            photoSource = null;
            reduced = false;
        } else if (wait && wanted.equals(pendingSource)) {
            // Entering Explore while the same source is loading keeps that request.
            schedule();
            changed();
            return;
        } else if (!wait && photo != null && Pictures.satisfies(work, quality, photoSource)) {
            reduced = false;
            if (screen != DETAIL && !pausedApp) postDelayed(buffer, 320);
            schedule();
            changed();
            return;
        }
        wait = true;
        pendingSource = wanted;
        pics.show(work, quality, frame -> {
            pendingSource = null;
            wait = false;
            // A failed upgrade must never replace a sharper, already visible painting.
            if (frame != null && (photo == null || !frame.fallback
                    || (long) frame.bitmap.getWidth() * frame.bitmap.getHeight()
                            > (long) photo.getWidth() * photo.getHeight())) {
                photo = frame.bitmap;
                photoSource = frame.source;
            }
            reduced = frame == null || frame.fallback;
            if (screen != DETAIL && !pausedApp) postDelayed(buffer, 320);
            if (play && screen == VIEW) schedule();
            invalidate();
        });
        schedule();
        changed();
    }
    void open(Route r, String start, boolean autoplay) {
        if (r.ids.isEmpty()) return;
        viewerReturn = screen;
        route = r;
        walk = new Walk(r.ids, settings[ORDER], start);
        screen = VIEW;
        play = autoplay;
        infoItem = 0;
        show(false);
        notifyFor((play ? "Playing  ·  " + value(ORDER) : "OK  ·  Painting details") + "      "
                        + (play ? "↑  Pause" : "↑  Play") + "      ↓  Favourite",
                3100);
    }
    void leavePainting() {
        play = false;
        screen = viewerReturn;
        picker = -1;
        messageUntil = 0;
        pics.stop();
        pendingSource = null;
        photoSource = null;
        photo = null;
        if (cursor >= 0 && (screen == LIST || favouriteList()) && walk.size() > 0)
            cursor = route.ids.indexOf(walk.id());
        route = null;
        walk = null;
        removeCallbacks(buffer);
        schedule();
        if (favouriteList()) cursor = saved.isEmpty() ? TABS : Math.min(cursor, saved.size() - 1);
        changed();
    }
    void move(int step) {
        if (screen != VIEW && screen != INFO) return;
        walk.move(step);
        messageUntil = 0;
        show(false);
    }
    void auto(boolean go) {
        screen = VIEW;
        play = go;
        schedule();
        changed();
        if (go && photo == null && !wait) show(false);
        notifyFor(go ? "Playing  ·  " + value(ORDER) + "  ·  " + value(INTERVAL) : "Paused", 2000);
    }
    void detail() {
        screen = DETAIL;
        play = false;
        zoomIndex = 1;
        panX = panY = 0;
        messageUntil = 0;
        pics.pausePrefetch();
        show(true);
        notifyFor("Arrows  ·  Pan       OK  ·  Zoom       Back  ·  Full view", 3300);
    }
    void zoom() {
        float before = ZOOMS[zoomIndex];
        zoomIndex = (zoomIndex + 1) % ZOOMS.length;
        float ratio = ZOOMS[zoomIndex] / before;
        panX *= ratio;
        panY *= ratio;
        // Zoom is only a change of the drawing rectangle. In particular the
        // 4x -> 1x transition must never schedule another decode.
        if (zoomIndex == 0) panX = panY = 0;
        changed();
    }
    void info() {
        play = false;
        screen = INFO;
        infoItem = 0;
        messageUntil = 0;
        schedule();
        changed();
    }
    String[] infoLabels() {
        return new String[] {"Play",
                saved.contains(walk.id()) ? "Remove from favourites" : "Add to favourites",
                "Explore details", "Play order", "Change every", "Picture quality",
                "Credits and sources", photo == null && !wait ? "Retry full image" : "Full view"};
    }
    List<String> sourceLabels() {
        Work w = current();
        List<String> list = new ArrayList<>();
        list.add(w.recordType + " record");
        if (!w.source.equals(w.record)) list.add("Image source");
        if (w.terms.startsWith("https://")) list.add("Rights terms");
        list.add("Back");
        return list;
    }
    String link(int n) {
        Work w = current();
        if (n == 0) return w.record;
        if (n == 1 && !w.source.equals(w.record)) return w.source;
        return w.terms;
    }
    void useSource(int i) {
        if (i == sourceLabels().size() - 1) {
            back();
            return;
        }
        if (!app.open(link(i)))
            notifyFor("No browser on this TV. The source address is shown above.", 3300);
    }
    void useInfo(int i) {
        infoItem = i;
        switch (i) {
            case 0:
                auto(true);
                break;
            case 1:
                heart();
                break;
            case 2:
                detail();
                break;
            case 3:
            case 4:
            case 5:
                choose(i - 3);
                break;
            case 6:
                screen = CREDIT;
                sourceItem = 0;
                messageUntil = 0;
                changed();
                break;
            case 7:
                back();
                if (photo == null && !wait) show(false);
                break;
        }
    }
    void choose(int k) {
        picker = k;
        choice = k == HELP || k == CLEAR ? 0 : k == QUALITY ? tier() : settings[k];
        messageUntil = 0;
        schedule();
        changed();
    }
    void commit(int v) {
        int k = picker;
        if (k == QUALITY && (v < 0 || v > Renditions.MAXIMUM)) return;
        picker = -1;
        if (k == HELP) {
            changed();
            return;
        }
        if (k == CLEAR) {
            if (v == 1) {
                pics.clear();
                notifyFor("Image cache cleared. Favourites kept.", 2400);
            }
            changed();
            return;
        }
        int old = settings[k];
        settings[k] = v;
        prefs.edit()
                .putInt("order", settings[ORDER])
                .putInt("interval", settings[INTERVAL])
                .putInt("quality", settings[QUALITY])
                .putInt("budget", settings[CACHE] == 1 ? 500 : 250)
                .putInt("ahead", settings[LOOKAHEAD])
                .apply();
        if (k == CACHE) pics.resize(v == 1 ? 500 : 250);
        if (walk != null && old != v) {
            if (k == ORDER) {
                walk.arrange(v, walk.id());
                removeCallbacks(buffer);
                postDelayed(buffer, 100);
            }
            if (k == QUALITY) {
                pics.pausePrefetch();
                show(true);
            }
        }
        schedule();
        changed();
    }
    void pref() {
        if (screen != HOME && screen != LIST) return;
        from = screen;
        screen = PREFS;
        settingsItem = 0;
        changed();
    }
    void selectTab(int next) {
        screen = HOME;
        cursor = TABS;
        gear = next == 6;
        if (!gear) tab = next;
        action = 0;
        changed();
    }
    void openFolder(Route r, int parent) {
        rootCursor = parent;
        rootAction = action;
        folder = r;
        screen = LIST;
        cursor = ACTIONS;
        action = 0;
        changed();
    }
    void useAction(int i) {
        action = i;
        if (screen == HOME && tab == 0) {
            if (i == 0)
                open(highlights(), null, true);
            else if (i == 1)
                openFolder(all(), ACTIONS);
            else {
                String id = data.hero;
                open(data.groups.get(0).get(data.works.get(id).roomNo - 1), id, false);
            }
        } else if (activeList().ids.size() > 0) {
            if (i == 0)
                open(activeList(), null, true);
            else
                choose(i - 1);
        }
    }
    void selectCard(int i) {
        gear = false;
        cursor = i;
        if (screen == LIST || tab == 5)
            open(activeList(), activeList().ids.get(i), false);
        else
            openFolder(category().get(i), i);
    }
    private boolean actions() { return screen == LIST || tab == 0 || tab == 5; }
    void navigate(int dx, int dy) {
        int size = count();
        if (cursor == TABS) {
            if (dx != 0) {
                selectTab(clamp((gear ? 6 : tab) + dx, 0, 6));
                return;
            }
            if (dy > 0) {
                if (gear) {
                    pref();
                    return;
                }
                if (size > 0) cursor = actions() ? ACTIONS : 0;
            }
        } else if (cursor == ACTIONS) {
            if (dy < 0 && screen == HOME)
                cursor = TABS;
            else if (dy > 0 && size > 0)
                cursor = 0;
            else
                action = clamp(action + dx, 0, 2);
        } else if (dx != 0)
            cursor = clamp(cursor + dx, 0, size - 1);
        else if (dy < 0 && cursor < COLS)
            cursor = actions() ? ACTIONS : TABS;
        else if (dy < 0 || ((cursor / COLS + 1) * COLS < size))
            cursor = clamp(cursor + dy * COLS, 0, size - 1);
        changed();
    }
    void arrows(int dx, int dy) {
        int step = dx + dy;
        if (picker >= 0) {
            if (picker == HELP) return;
            choice = clamp(choice + step, 0, CHOICES[picker].length - 1);
        } else
            switch (screen) {
                case HOME:
                case LIST:
                    navigate(dx, dy);
                    return;
                case VIEW:
                    if (dx != 0)
                        move(dx);
                    else if (dy < 0)
                        auto(!play);
                    else
                        heart();
                    return;
                case INFO:
                    if (dx != 0) {
                        move(dx);
                        return;
                    }
                    infoItem = clamp(infoItem + dy, 0, 7);
                    break;
                case CREDIT:
                    sourceItem = clamp(sourceItem + step, 0, sourceLabels().size() - 1);
                    break;
                case PREFS:
                    if (dx > 0) {
                        choose(settingsItem);
                        return;
                    }
                    if (dx < 0) {
                        back();
                        return;
                    }
                    settingsItem = clamp(settingsItem + dy, 0, HELP);
                    break;
                case DETAIL:
                    panX = Math.max(-maxPanX, Math.min(maxPanX, panX - dx * 105));
                    panY = Math.max(-maxPanY, Math.min(maxPanY, panY - dy * 82));
                    break;
            }
        changed();
    }
    void ok() {
        if (picker >= 0) {
            commit(choice);
            return;
        }
        switch (screen) {
            case HOME:
            case LIST:
                if (cursor == TABS) {
                    if (gear)
                        pref();
                    else
                        navigate(0, 1);
                } else if (cursor == ACTIONS)
                    useAction(action);
                else
                    selectCard(cursor);
                return;
            case VIEW:
                info();
                return;
            case INFO:
                useInfo(infoItem);
                return;
            case DETAIL:
                zoom();
                return;
            case CREDIT:
                useSource(sourceItem);
                return;
            case PREFS:
                choose(settingsItem);
                return;
        }
    }
    boolean back() {
        messageUntil = 0;
        if (picker >= 0) {
            picker = -1;
            schedule();
        } else
            switch (screen) {
                case HOME:
                    if (cursor != TABS) {
                        cursor = TABS;
                        action = 0;
                    } else if (tab != 0 || gear) {
                        selectTab(0);
                        cursor = ACTIONS;
                    } else
                        return false;
                    break;
                case LIST:
                    screen = HOME;
                    cursor = rootCursor;
                    action = rootAction;
                    folder = null;
                    break;
                case PREFS:
                    screen = from;
                    break;
                case VIEW:
                    leavePainting();
                    return true;
                case DETAIL:
                    screen = VIEW;
                    play = false;
                    // Retain this artwork's best bitmap. The next painting uses tier().
                    if (!wait) postDelayed(buffer, 320);
                    schedule();
                    break;
                case INFO:
                    screen = VIEW;
                    schedule();
                    break;
                case CREDIT:
                    screen = INFO;
                    break;
            }
        changed();
        return true;
    }
    static int clamp(int x, int lo, int hi) { return Math.max(lo, Math.min(x, hi)); }
    boolean key(KeyEvent e) {
        int code = e.getKeyCode();
        boolean down = e.getAction() == KeyEvent.ACTION_DOWN;
        if (code == KEYCODE_DPAD_UP || code == KEYCODE_DPAD_DOWN || code == KEYCODE_DPAD_LEFT
                || code == KEYCODE_DPAD_RIGHT) {
            if (down && (e.getRepeatCount() == 0 || screen != VIEW && screen != INFO))
                arrows(code == KEYCODE_DPAD_LEFT             ? -1
                                : code == KEYCODE_DPAD_RIGHT ? 1
                                                             : 0,
                        code == KEYCODE_DPAD_UP             ? -1
                                : code == KEYCODE_DPAD_DOWN ? 1
                                                            : 0);
            return true;
        }
        boolean first = down && e.getRepeatCount() == 0;
        switch (code) {
            case KEYCODE_ENTER:
            case KEYCODE_NUMPAD_ENTER:
            case KEYCODE_DPAD_CENTER:
            case KEYCODE_BUTTON_A:
                if (first) ok();
                return true;
            case KEYCODE_MENU:
            case KEYCODE_S:
                if (first && picker < 0) {
                    if (screen == VIEW)
                        info();
                    else if (screen == PREFS)
                        back();
                    else
                        pref();
                }
                return true;
            case KEYCODE_F:
            case KEYCODE_STAR:
            case KEYCODE_BOOKMARK:
                if (first && picker < 0 && (screen == VIEW || screen == INFO)) heart();
                return true;
            case KEYCODE_MEDIA_PLAY_PAUSE:
            case KEYCODE_SPACE:
            case KEYCODE_MEDIA_PLAY:
            case KEYCODE_MEDIA_PAUSE:
                if (first && picker < 0) {
                    if (screen == VIEW || screen == INFO)
                        auto(code == KEYCODE_MEDIA_PLAY || (!play && code != KEYCODE_MEDIA_PAUSE));
                    else if (code != KEYCODE_MEDIA_PAUSE && (screen == LIST || favouriteList())
                            && count() > 0)
                        useAction(0);
                }
                return true;
            case KEYCODE_MEDIA_NEXT:
            case KEYCODE_MEDIA_PREVIOUS:
            case KEYCODE_PAGE_DOWN:
            case KEYCODE_PAGE_UP:
            case KEYCODE_CHANNEL_UP:
            case KEYCODE_CHANNEL_DOWN:
            case KEYCODE_MEDIA_FAST_FORWARD:
            case KEYCODE_MEDIA_REWIND:
                int d = code == KEYCODE_MEDIA_NEXT || code == KEYCODE_PAGE_DOWN
                                || code == KEYCODE_CHANNEL_DOWN || code == KEYCODE_MEDIA_FAST_FORWARD
                        ? 1
                        : -1;
                if (down && picker < 0) {
                    if (screen == VIEW || screen == INFO) move(d);
                    if ((screen == LIST || screen == HOME) && count() > 0) {
                        gear = false;
                        int skip = screen == HOME && tab == 0 && d > 0 && cursor < 5 ? 5 : 10;
                        cursor = clamp(Math.max(0, cursor) + skip * d, 0, count() - 1);
                        changed();
                    }
                }
                return true;
            default:
                return false;
        }
    }
    void suspend() {
        pausedApp = true;
        play = false;
        messageUntil = 0;
        removeCallbacks(buffer);
        pics.stop();
        pendingSource = null;
        schedule();
    }
    void resumeGallery() {
        pausedApp = false;
        if (showing() && (wait || photo == null))
            show(true);
        else
            invalidate();
    }
    void close() {
        removeCallbacks(cycle);
        removeCallbacks(buffer);
        pics.close();
    }
}
