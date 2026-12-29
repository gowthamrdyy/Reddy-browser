package org.reddybrowser.mobile;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.InputType;

import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.webkit.*;
import android.widget.*;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

public class MainActivity extends Activity {
    private static final int MATCH = -1, WRAP = -2;
    private static final int INK = 0xff172033, MUTED = 0xffc8c9d2, PINK = 0xffff9cb2;
    private final ArrayList<Tab> tabs = new ArrayList<>();
    private final Set<String> saved = new HashSet<>();
    private LinearLayout root, addressRow;
    private FrameLayout viewport, content;
    private ScrollView matches;
    private LinearLayout results;
    private EditText input;
    private TextView count, search, provider;
    private ProgressBar progress;
    private ImageButton back, forward, reload, star;
    private SharedPreferences preferences;
    private Profile profile;
    private boolean temporary;
    private boolean closeOnBackground;
    private Protection protection;
    private ImageButton shield;
    private static final int UNLOCK = 401;
    private final Set<String> skipHistory = new HashSet<>();
    private Tab current;
    private View home;
    private ImageView scene;
    private boolean clearing;
    private final java.util.ArrayDeque<String> closed = new java.util.ArrayDeque<>();

    private static final class Tab {
        WebView web;
        volatile String url = "";
        String title = "New Tab";
        int percent = 100;
        boolean pinned;
        String group = "";
        String caption() {
            return (pinned ? "★ " : "") + (group.isEmpty() ? "" : group+" · ") + title;
        }
    }

    private int dp(int n) { return Math.round(n * getResources().getDisplayMetrics().density); }
    private LinearLayout row(boolean column) {
        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER);
        bar.setOrientation(column ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        return bar;
    }
    private GradientDrawable surface(int color, int radius) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(dp(radius));
        return shape;
    }
    private TextView label(String value, int size) {
        TextView v = new TextView(this);
        v.setText(value);
        v.setTextColor(Color.WHITE);
        v.setTextSize(size);
        v.setGravity(Gravity.CENTER);
        return v;
    }
    private ImageButton icon(int resource, String description, View.OnClickListener action) {
        ImageButton button = new ImageButton(this);
        button.setImageResource(resource);
        button.setContentDescription(description);
        button.setBackgroundResource(android.R.drawable.list_selector_background);
        button.setOnClickListener(action);
        return button;
    }
    private void tip(String s) {
        Toast.makeText(this,s,Toast.LENGTH_SHORT).show();
    }
    private void enableControl(View view, boolean enabled) {
        view.setEnabled(enabled);
        view.setAlpha(enabled ? 1 : 0.3f);
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        profile = ((ProfileApp)getApplication()).profile;
        if (profileActivity(profile)!=getClass()) { finish(); return; }
        preferences = getSharedPreferences(profile.preferences(),MODE_PRIVATE);
        temporary = profile==Profile.PRIVATE;
        boolean locked = preferences.getBoolean("locked",false);
        if (locked || temporary) getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);
        if (locked) {
            android.app.KeyguardManager manager = getSystemService(android.app.KeyguardManager.class);
            android.content.Intent prompt = manager.createConfirmDeviceCredentialIntent(
                "Unlock "+profile.label, "Confirm your screen lock to open Reddy");
            if (prompt==null) { tip("Set up a device screen lock to unlock this profile."); finish(); return; }
            startActivityForResult(prompt,UNLOCK);
            return;
        }
        startBrowser();
    }

    @Override protected void onActivityResult(int request,int result,android.content.Intent data) {
        super.onActivityResult(request,result,data);
        if (request!=UNLOCK || root!=null) return;
        if (result!=RESULT_OK) { finish(); return; }
        startBrowser();
    }

    private void startBrowser() {
        getWindow().setStatusBarColor(profile.color);
        getWindow().setNavigationBarColor(profile.color);
        setTitle("Reddy · "+profile.label);
        protection = new Protection(getResources().openRawResource(R.raw.protection));
        if (temporary) CookieManager.getInstance().setAcceptCookie(true);
        if (!temporary) saved.addAll(preferences.getStringSet("bookmarks",Collections.emptySet()));
        folders.putAll(LibraryData.folders(preferences.getStringSet("folders",Collections.emptySet()),saved));
        if (!temporary && preferences.getBoolean("keepHistory",false))
            recent.addAll(LibraryData.read(preferences.getString("recent","")));
        WebView.setWebContentsDebuggingEnabled(false);
        root = row(true);
        root.setBackgroundColor(profile.color);
        LinearLayout top = addressRow = row(false);
        top.setPadding(dp(6),dp(5),dp(6),dp(5));
        ImageButton logo = icon(R.drawable.tiger_white,"Show start page",v -> showHome());
        logo.setOnLongClickListener(v -> { profiles(); return true; });
        logo.setScaleType(ImageView.ScaleType.FIT_CENTER);
        logo.setPadding(dp(9),dp(9),dp(9),dp(9));
        top.addView(logo,dp(48),dp(48));
        input = new EditText(this);
        input.setSingleLine();
        input.setTextSize(15);
        input.setTextColor(Color.WHITE);
        input.setHintTextColor(MUTED);
        input.setHint("Search " + engine().label + " or enter address");
        input.setContentDescription("Address and search");
        input.setBackground(surface(0xff2b374e,16));
        input.setPadding(dp(14),0,dp(10),0);
        input.setImeOptions(EditorInfo.IME_ACTION_GO | EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI
            | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        input.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        input.setSaveEnabled(false);
        input.setOnFocusChangeListener((v,focus) -> {
            if (current == null) return;
            if (focus) {
                input.setText(current.url);
                input.selectAll();
                matches.setVisibility(View.GONE);
            } else {
                matches.setVisibility(View.GONE);
                displayOrigin();
            }
        });
        input.setOnEditorActionListener((v,action,key) -> {
            if (action == EditorInfo.IME_ACTION_GO || (key != null &&
                    key.getKeyCode() == KeyEvent.KEYCODE_ENTER && key.getAction() == KeyEvent.ACTION_DOWN)) {
                navigate(Navigation.resolve(v.getText().toString(),engine()));
                return true;
            }
            return false;
        });
        top.addView(input,new LinearLayout.LayoutParams(0,dp(43),1));
        shield = icon(R.drawable.protect,"Protection",v -> protectionPanel());
        top.addView(shield,dp(48),dp(48));
        star = icon(R.drawable.star,"Bookmark",v -> bookmark());
        if (!temporary) top.addView(star,dp(48),dp(48));
        else {
            ImageButton end = icon(R.drawable.close,"End private session",v -> confirmEnd());
            top.addView(end,dp(48),dp(48));
        }
        strip = new HorizontalScrollView(this);
        strip.setHorizontalScrollBarEnabled(false);
        strip.setVisibility(View.GONE);
        chips = row(false);
        chips.setPadding(dp(4),dp(4),dp(4),0);
        strip.addView(chips,WRAP,WRAP);
        root.addView(strip,MATCH,WRAP);
        root.addView(top,MATCH,WRAP);
        progress = new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
        root.addView(progress,MATCH,dp(3));
        content = new FrameLayout(this);
        content.setBackgroundColor(PAPER);
        content.setFocusableInTouchMode(true);
        content.setSaveFromParentEnabled(false);
        viewport = new FrameLayout(this);
        viewport.addView(content,MATCH,MATCH);
        matches = new ScrollView(this);
        matches.setBackgroundColor(PAPER);
        matches.setElevation(dp(6));
        matches.setVisibility(View.GONE);
        results = row(true);
        matches.addView(results,MATCH,WRAP);
        viewport.addView(matches,new FrameLayout.LayoutParams(MATCH,WRAP,Gravity.TOP));
        root.addView(viewport,new LinearLayout.LayoutParams(MATCH,0,1));
        input.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s,int start,int count,int after) {}
            public void onTextChanged(CharSequence s,int start,int before,int count) {}
            public void afterTextChanged(android.text.Editable s) {
                if (input.hasFocus() && current != null) suggest(s.toString());
            }
        });
        LinearLayout bar = row(false);
        back = icon(R.drawable.back,"Back",v -> goBack());
        forward = icon(R.drawable.forward,"Forward",v -> current.web.goForward());
        reload = icon(R.drawable.refresh,"Reload",v -> {
            if (current.percent < 100) current.web.stopLoading();
            else current.web.reload();
        });
        count = label("1",15);
        count.setOnClickListener(v -> listTabs());
        count.setBackground(surface(0xff35445f,14));
        count.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        count.setOnLongClickListener(v -> { reopen(); return true; });
        // A short swipe across the tab counter switches neighbours without a modal.
        count.setOnTouchListener(new View.OnTouchListener() {
            private float startX, startY;
            private boolean swiped;
            public boolean onTouch(View view,android.view.MotionEvent e) {
                switch (e.getActionMasked()) {
                    case android.view.MotionEvent.ACTION_DOWN:
                        startX = e.getRawX();
                        startY = e.getRawY();
                        swiped = false;
                        break;
                    case android.view.MotionEvent.ACTION_MOVE:
                        float dx = e.getRawX()-startX;
                        if (!swiped && tabs.size()>1 && Math.abs(dx)>dp(30) &&
                                Math.abs(dx)>2*Math.abs(e.getRawY()-startY)) {
                            swiped = true;
                            view.cancelLongPress();
                            view.setPressed(false);
                            select(tabs.get(Session.neighbour(tabs.indexOf(current),tabs.size(),dx<0)));
                        }
                        break;
                }
                return swiped;
            }
        });
        ImageButton create = icon(R.drawable.add,"New tab",v -> addTab());
        create.setColorFilter(INK);
        create.setBackground(new android.graphics.drawable.RippleDrawable(
            android.content.res.ColorStateList.valueOf(0x33000000),surface(0xffffbdac,18),null));
        for (View b : new View[]{back, forward, reload,
                create,count,
                icon(R.drawable.menu,"Browser menu",v -> menu())}) {
            LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(0,dp(48),1);
            if (b==create || b==count) size.setMargins(dp(2),0,dp(2),0);
            bar.addView(b,size);
        }
        bar.setPadding(dp(5),dp(5),dp(5),dp(7));
        root.addView(bar,MATCH,WRAP);
        if (preferences.getBoolean("bottomAddress",false)) placeAddress(true);
        home = homePage();
        setContentView(root);
        Session previous = Session.read(preferences.getString("session", ""));
        if (temporary || !preferences.getBoolean("restore",false) || previous.urls.isEmpty()) addTab();
        else appendSession(previous);
    }

    private void appendSession(Session previous) {
        int start = tabs.size();
        for (int i=0;i<previous.urls.size();i++) {
            Tab tab = new Tab();
            tab.url = previous.urls.get(i);
            tab.group = previous.groups.get(i);
            tab.pinned = previous.pinned.get(i);
            if (!tab.url.isEmpty()) tab.title = "Saved tab";
            tabs.add(tab);
        }
        Tab selected = tabs.get(start+previous.selected);
        tabs.sort((a,b) -> Session.compareTabs(a.pinned,a.group,b.pinned,b.group));
        select(selected);
    }

    private String snapshot() {
        ArrayList<String> urls = new ArrayList<>();
        ArrayList<String> groups = new ArrayList<>();
        ArrayList<Boolean> pins = new ArrayList<>();
        for (Tab tab : tabs) {
            urls.add(tab.url);
            groups.add(tab.group);
            pins.add(tab.pinned);
        }
        return Session.write(urls,tabs.indexOf(current),groups,pins);
    }

    private boolean savingRestore;
    private void remember() {
        if (temporary || savingRestore || !preferences.getBoolean("restore",false)) return;
        String data = snapshot();
        if (!data.equals(preferences.getString("session","")))
            preferences.edit().putString("session",data).apply();
    }

    private void startup() {
        if (savingRestore) return;
        boolean enabled = preferences.getBoolean("restore",false);
        AlertDialog prompt = new AlertDialog.Builder(this,android.R.style.Theme_Material_Light_Dialog_Alert)
            .setTitle("Restore tabs on startup?")
            .setMessage("Save full addresses, including searches, on this device. The selected page reloads on launch. Other tabs load when selected. Turning this off deletes the saved list.")
            .setPositiveButton(enabled ? "Turn off" : "Turn on",null)
            .setNegativeButton("Cancel",null).create();
        prompt.show();
        Button confirm = prompt.getButton(AlertDialog.BUTTON_POSITIVE);
        Button cancel = prompt.getButton(AlertDialog.BUTTON_NEGATIVE);
        confirm.setOnClickListener(v -> {
            if (savingRestore) return;
            String previous = preferences.getString("session",null);
            String data = enabled ? null : snapshot();
            if (!enabled && data.isEmpty()) {
                prompt.setMessage("Unable to capture open tabs. Try again.");
                return;
            }
            savingRestore = true;
            confirm.setEnabled(false);
            cancel.setEnabled(false);
            prompt.setCancelable(false);
            prompt.setMessage("Saving tab settings…");
            // One disk transaction. Do not signal success while only the in-memory flag is set.
            new Thread(() -> {
                boolean ok = preferences.edit().putBoolean("restore",!enabled)
                    .putString("session",data).commit();
                if (!ok) {
                    // A failed commit can still update SharedPreferences in memory.
                    preferences.edit().putBoolean("restore",enabled).putString("session",previous).apply();
                }
                runOnUiThread(() -> {
                    savingRestore = false;
                    if (isDestroyed() || isFinishing()) return;
                    if (ok) {
                        prompt.dismiss();
                        remember(); // A redirect may have completed while the disk write ran.
                    } else {
                        prompt.setMessage("Could not save tab settings. Check free space and retry.");
                        prompt.setCancelable(true);
                        confirm.setEnabled(true);
                        cancel.setEnabled(true);
                    }
                });
            },"ReddySaveTabs").start();
        });
    }

    private void reopen() {
        if (closed.isEmpty()) { tip("No recently closed pages"); return; }
        if (tabs.size() >= Session.LIMIT || clearing) { tip("Cannot open a tab right now"); return; }
        // Closing the last page creates a start tab. Reuse it on undo.
        if (current.web != null || !Session.reuseForReopen(tabs.size(),current.url,current.pinned,current.group))
            addTab();
        navigate(closed.pop());
    }

    private View homePage() {
        FrameLayout frame = new FrameLayout(this);
        scene = new ImageView(this);
        scene.setScaleType(ImageView.ScaleType.CENTER_CROP);
        applyWallpaper();
        frame.addView(scene,MATCH,MATCH);
        LinearLayout center = row(true);
        center.setPadding(dp(24),dp(10),dp(24),dp(10));
        center.setBackgroundColor(0x53070b1c);
        TextClock clock = new TextClock(this);
        clock.setFormat12Hour("h:mm a");
        clock.setFormat24Hour("HH:mm");
        clock.setTypeface(android.graphics.Typeface.create("sans-serif-light",0));
        clock.setTextSize(60);
        clock.setLetterSpacing(-.045f);
        clock.setTextColor(Color.WHITE);
        center.addView(clock);
        TextClock date = new TextClock(this);
        date.setFormat12Hour("EEEE, MMMM d");
        date.setFormat24Hour("EEEE, MMMM d");
        date.setTextSize(16);
        date.setTextColor(Color.WHITE);
        date.setTypeface(android.graphics.Typeface.create("sans-serif-medium",0));
        center.addView(date);
        search = label("Search " + engine().label,16);
        search.setCompoundDrawablesWithIntrinsicBounds(R.drawable.search,0,0,0);
        search.setPadding(dp(18),0,dp(34),0);
        search.setBackground(surface(0xfaffffff,18));
        search.setTextColor(INK);
        search.setCompoundDrawableTintList(android.content.res.ColorStateList.valueOf(RED));
        search.setOnClickListener(v -> {
            input.requestFocus();
            input.selectAll();
            input.post(() -> getSystemService(InputMethodManager.class).showSoftInput(input,0));
        });
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(MATCH,dp(52));
        l.setMargins(0,dp(28),0,dp(18));
        center.addView(search,l);
        provider = label(engine().label + "  ▾",14);
        provider.setContentDescription("Choose search engine");
        provider.setBackground(surface(0xc0172033,22));
        provider.setPadding(dp(18),0,dp(18),0);
        provider.setOnClickListener(v -> chooseEngine());
        center.addView(provider,WRAP,dp(48));
        TextView bookmarks = label("Bookmarks",14);
        if (temporary) {
            bookmarks.setText("Private session · How it works");
            bookmarks.setOnClickListener(v -> privateInfo());
        } else bookmarks.setOnClickListener(v -> bookmarks());
        center.addView(bookmarks,MATCH,dp(48));
        ScrollView homeScroll = new ScrollView(this);
        homeScroll.setFillViewport(true);
        homeScroll.addView(center,MATCH,WRAP);
        homeScroll.setPadding(0,0,0,dp(44));
        frame.addView(homeScroll,MATCH,MATCH);
        TextView status = label("Reddy  /  "+profile.label+" · Use sample data",12);
        frame.addView(status,new FrameLayout.LayoutParams(MATCH,dp(44),Gravity.BOTTOM));
        return frame;
    }

    // A tab acquires its WebView only on the first navigation.
    private WebView createBrowser(final Tab owner) {
        WebView web = new WebView(this);
        web.setBackgroundColor(PAPER);
        WebSettings options = web.getSettings();
        options.setTextZoom(textSize());
        options.setAllowFileAccess(false);
        options.setAllowContentAccess(false);
        options.setSafeBrowsingEnabled(true);
        options.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        options.setJavaScriptEnabled(true);
        if (temporary) {
            options.setCacheMode(WebSettings.LOAD_NO_CACHE);
            web.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);
        }
        options.setDomStorageEnabled(true);
        options.setGeolocationEnabled(false);
        options.setJavaScriptCanOpenWindowsAutomatically(false);
        options.setSupportMultipleWindows(true);
        options.setBuiltInZoomControls(true);
        options.setDisplayZoomControls(false);
        options.setUseWideViewPort(true);
        options.setLoadWithOverviewMode(true);
        CookieManager.getInstance().setAcceptThirdPartyCookies(web,false);
        web.setDownloadListener((url,ua,disposition,mime,size) -> {
            if (temporary) tip("Downloads are off in Private");
            else confirmDownload(owner,web,url,mime,size);
        });
        final Protection rules = protection;
        web.setWebViewClient(new WebViewClient() {
            @Override public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                if (!rules.block(Protection.host(owner.url),request.getUrl().toString(),request.isForMainFrame()))
                    return null;
                return new WebResourceResponse("text/plain","UTF-8",403,"Blocked by Reddy",
                    Collections.singletonMap("Cache-Control","no-store"),new java.io.ByteArrayInputStream(new byte[0]));
            }
            @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                boolean blocked = !Navigation.allowed(request.getUrl().toString());
                if (blocked && request.isForMainFrame() && current == owner) tip("Only HTTPS websites can open.");
                return blocked;
            }
            @Override public void onPageStarted(WebView v, String url, android.graphics.Bitmap icon) {
                if (owner.web != v) return;
                if (!Navigation.allowed(url)) { v.stopLoading(); return; }
                owner.url = url;
                remember();
                owner.title = Navigation.origin(url);
                if (owner == current) renderControls();
            }
            @Override public void doUpdateVisitedHistory(WebView v, String url, boolean reload) {
                if (owner.web != v || !Navigation.allowed(url)) return;
                owner.url = url;
                remember();
                if (owner == current) renderControls();
            }
            @Override public void onPageCommitVisible(WebView v,String url) {
                if (owner.web == v && owner.url.equals(url)) recordVisit(url);
            }
            @Override public void onPageFinished(WebView v, String url) {
                if (owner.web == v && current == owner) renderControls();
            }
            @Override public void onReceivedError(WebView v, WebResourceRequest req, WebResourceError error) {
                if (req.isForMainFrame() && owner == current) tip("Unable to load this website.");
            }
            @Override public boolean onRenderProcessGone(WebView v, RenderProcessGoneDetail detail) {
                if (owner.web == v) {
                    discard(owner);
                    if (current == owner) { select(owner); tip("Web content stopped. Reopen the page."); }
                }
                return true;
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override public void onPermissionRequest(PermissionRequest request) { request.deny(); }
            @Override public void onProgressChanged(WebView w,int value) {
                if (owner.web != w) return;
                owner.percent = value;
                if (current == owner) renderControls();
            }
            @Override public void onReceivedTitle(WebView w,String title) {
                if (owner.web == w && title != null && !title.isEmpty()) {
                    owner.title = title.substring(0,Math.min(title.length(),64));
                    renderStrip();
                }
            }
        });
        return web;
    }

    private void confirmDownload(Tab owner, WebView source, String url, String mime, long size) {
        if (owner != current || owner.web != source || clearing || isFinishing() || isDestroyed()) return;
        if (android.os.Build.VERSION.SDK_INT < 29) {
            tip("Downloads require Android 10 or later.");
            return;
        }
        String extension = DownloadPolicy.extension(url,mime);
        if (extension == null) {
            tip("Only HTTPS PDF, text, PNG, JPEG and WebP downloads are supported.");
            return;
        }
        String name = "Reddy-" + System.currentTimeMillis() + extension;
        String length = size < 0 ? "Unknown size" : android.text.format.Formatter.formatFileSize(this,size);
        new AlertDialog.Builder(this,android.R.style.Theme_Material_Light_Dialog_Alert).setTitle("Save to Downloads?")
            .setMessage(Navigation.origin(url) + "\n" + name + " · " + length +
                "\n\nOnly save files from sites you trust. Android will fetch the link separately and may follow redirects. Saved files remain after clearing site data.")
            .setNegativeButton("Cancel",null)
            .setPositiveButton("Download",(dialog,index) -> {
                if (owner != current || owner.web != source || clearing) return;
                try {
                    android.app.DownloadManager.Request request =
                        new android.app.DownloadManager.Request(android.net.Uri.parse(url));
                    request.setTitle(name)
                        .setDestinationInExternalPublicDir(android.os.Environment.DIRECTORY_DOWNLOADS,name)
                        .setNotificationVisibility(android.app.DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
                    long id = getSystemService(android.app.DownloadManager.class).enqueue(request);
                    Set<String> ids = new HashSet<>(preferences.getStringSet("downloadIds",Collections.emptySet()));
                    ids.add(Long.toString(id));
                    preferences.edit().putStringSet("downloadIds",ids).apply();
                    tip("Download queued. Check Android notifications for progress.");
                } catch (RuntimeException unavailable) {
                    tip("Android could not start the download.");
                }
            }).show();
    }

    private void suggestion(String label,int icon,String completion,Runnable action) {
        TextView link = sheetText(label,15,TEXT);
        link.setSingleLine();
        link.setEllipsize(android.text.TextUtils.TruncateAt.END);
        link.setCompoundDrawablesWithIntrinsicBounds(icon,0,0,0);
        link.setCompoundDrawableTintList(android.content.res.ColorStateList.valueOf(RED));
        link.setCompoundDrawablePadding(dp(12));
        link.setPadding(dp(16),0,dp(16),0);
        link.setBackgroundResource(android.R.drawable.list_selector_background);
        link.setOnClickListener(v -> action.run());
        LinearLayout line = row(false);
        line.addView(link,new LinearLayout.LayoutParams(0,dp(50),1));
        if (completion!=null) {
            ImageButton fill = icon(R.drawable.forward,"Fill address "+completion,v -> {
                input.setText(completion);
                input.setSelection(input.length());
                matches.setVisibility(View.GONE);
            });
            fill.setColorFilter(RED);
            line.addView(fill,dp(48),dp(48));
        }
        results.addView(line,MATCH,WRAP);
    }

    private void suggest(String text) {
        results.removeAllViews();
        String value = text.trim();
        if (value.startsWith("!")) {
            for (Navigation.Engine e : Navigation.Engine.values()) {
                if (!text.endsWith(" ") && e.shortcut.startsWith(value.toLowerCase(java.util.Locale.ROOT))) {
                    suggestion(e.shortcut+"   "+e.label,R.drawable.search,null,() -> {
                        input.setText(e.shortcut+" ");
                        input.setSelection(input.length());
                    });
                }
            }
            Navigation.Engine once = Navigation.shortcut(value);
            if (once!=null && value.length()>once.shortcut.length())
                suggestion("Search "+once.label+" once",R.drawable.search,null,
                    () -> navigate(Navigation.resolve(value,engine())));
        } else if (preferences.getBoolean("suggest",true)) {
            for (String url : Navigation.suggestions(value,saved,recent)) {
                boolean bookmark = saved.contains(url);
                suggestion((bookmark ? "Bookmark" : "History")+" · "+url.substring(8),
                    bookmark ? R.drawable.star : R.drawable.history,url,() -> navigate(url));
            }
        }
        matches.scrollTo(0,0);
        matches.setVisibility(results.getChildCount()>0 ? View.VISIBLE : View.GONE);
    }

    private void navigate(String url) {
        if (clearing) { tip("Clearing site data…"); return; }
        if (!Navigation.allowed(url)) { tip("Enter an HTTPS address or search terms."); return; }
        if (current.web == null) current.web = createBrowser(current);
        current.url = url;
        current.title = Navigation.origin(url);
        select(current);
        current.web.loadUrl(url);
    }
    private void displayOrigin() {
        String origin = Navigation.origin(current.url);
        if (!input.getText().toString().equals(origin)) input.setText(origin);
        input.setSelection(0);
    }
    // Keep tab controls native and outside page content. Reuse chips during progress callbacks.
    private HorizontalScrollView strip;
    private LinearLayout chips;
    private Tab stripSelection;
    private void renderStrip() {
        if (tabs.size()<2 || !preferences.getBoolean("strip",true)) {
            strip.setVisibility(View.GONE);
            chips.removeAllViews();
            stripSelection = null;
            return;
        }
        strip.setVisibility(View.VISIBLE);
        boolean changed = chips.getChildCount()!=tabs.size();
        if (!changed) for (int i=0;i<tabs.size();i++)
            if (chips.getChildAt(i).getTag()!=tabs.get(i)) { changed=true; break; }
        if (changed) {
            chips.removeAllViews();
            for (Tab tab : tabs) {
                LinearLayout chip = row(false);
                chip.setTag(tab);
                TextView title = label("",14);
                title.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
                title.setSingleLine();
                title.setEllipsize(android.text.TextUtils.TruncateAt.END);
                title.setPadding(dp(14),0,0,0);
                title.setOnClickListener(v -> select(tab));
                title.setOnLongClickListener(v -> { tabTools(tab); return true; });
                chip.addView(title,new LinearLayout.LayoutParams(0,MATCH,1));
                ImageButton close = icon(R.drawable.close,"Close strip tab " + (chips.getChildCount()+1),v -> closeTab(tab));
                chip.addView(close,dp(48),dp(48));
                LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dp(172),dp(48));
                params.setMargins(dp(3),0,dp(3),0);
                chips.addView(chip,params);
            }
        }
        for (int i=0;i<tabs.size();i++) {
            Tab tab = tabs.get(i);
            LinearLayout chip = (LinearLayout) chips.getChildAt(i);
            TextView title = (TextView) chip.getChildAt(0);
            boolean active = tab==current;
            if (!tab.caption().contentEquals(title.getText())) {
                title.setText(tab.caption());
                title.setContentDescription("Open tab " + (i+1) + ", " + tab.caption());
            }
            if (changed || chip.isSelected()!=active) {
                chip.setSelected(active);
                chip.setBackground(surface(active ? 0xffffe1d8 : 0xff29354c,14));
                title.setTypeface(android.graphics.Typeface.create(active ? "sans-serif-medium" : "sans-serif",0));
                title.setTextColor(active ? TEXT : Color.WHITE);
                ((ImageButton)chip.getChildAt(1)).setColorFilter(active ? RED : MUTED);
            }
            if (active && (changed || stripSelection!=current)) {
                chip.post(() -> {
                    if (current != tab || chip.getParent()!=chips) return;
                    int start=strip.getScrollX();
                    if (chip.getLeft()<start) strip.smoothScrollTo(chip.getLeft(),0);
                    else if (chip.getRight()>start+strip.getWidth())
                        strip.smoothScrollTo(chip.getRight()-strip.getWidth(),0);
                });
            }
        }
        stripSelection = current;
    }

    private void renderControls() {
        WebView web = current.web;
        if (!input.hasFocus()) displayOrigin();
        enableControl(back,web != null);
        enableControl(forward,web != null && web.canGoForward());
        enableControl(reload,web != null);
        boolean paused = protection.paused(Protection.host(current.url));
        shield.setColorFilter(paused ? 0xffffbe8c : 0xff92e8cc);
        shield.setContentDescription(paused ? "Protection paused" : "Protection");
        enableControl(star,!temporary && Navigation.allowed(current.url));
        boolean savedHere = saved.contains(current.url);
        star.setColorFilter(savedHere ? PINK : Color.WHITE);
        star.setContentDescription(savedHere ? "Remove bookmark" : "Add bookmark");
        boolean busy = web != null && current.percent < 100;
        reload.setImageResource(busy ? R.drawable.close : R.drawable.refresh);
        reload.setContentDescription(busy ? "Stop" : "Reload");
        progress.setVisibility(busy ? View.VISIBLE : View.INVISIBLE);
        progress.setProgress(current.percent);
        renderStrip();
        count.setText(String.valueOf(tabs.size()));
        count.setContentDescription("Show tabs, " + tabs.size() + " open");
    }
    private void select(Tab tab) {
        boolean switching = current != null && current != tab;
        if (switching && current.web != null) current.web.onPause();
        if (current == tab && current.web != null && current.web.getParent() == content) {
            content.requestFocus();
            getSystemService(InputMethodManager.class).hideSoftInputFromWindow(input.getWindowToken(),0);
            renderControls();
            return;
        }
        current = tab;
        boolean resume = tab.web == null && Navigation.allowed(tab.url);
        if (resume) tab.web = createBrowser(tab);
        content.requestFocus();
        getSystemService(InputMethodManager.class).hideSoftInputFromWindow(input.getWindowToken(),0);
        // Keep live surfaces attached. Never display the previous page under a new origin.
        View next = tab.web == null ? home : tab.web;
        if (next.getParent() == null) content.addView(next,MATCH,MATCH);
        for (int i = 0; i < content.getChildCount(); i++) {
            View child = content.getChildAt(i);
            boolean selected = child == next;
            child.animate().cancel();
            child.setTranslationX(0);
            child.setVisibility(selected ? View.VISIBLE : View.INVISIBLE);
            child.setImportantForAccessibility(selected ? View.IMPORTANT_FOR_ACCESSIBILITY_AUTO :
                View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        }
        // Only move the incoming surface after the previous origin is hidden.
        if (switching && android.animation.ValueAnimator.areAnimatorsEnabled()) {
            next.setTranslationX(dp(12));
            next.animate().translationX(0).setDuration(145)
                .setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
        }
        if (tab.web != null) tab.web.onResume();
        if (resume) tab.web.loadUrl(tab.url);
        remember();
        renderControls();
    }
    private void addTab() {
        if (tabs.size() >= Session.LIMIT) { tip("Close a tab first. This build supports 12 tabs."); return; }
        Tab tab = new Tab();
        tabs.add(tab);
        select(tab);
    }
    private void discard(Tab tab) {
        if (tab.web == null) return;
        WebView old = tab.web;
        tab.web = null;
        if (temporary && isFinishing()) old.clearCache(true);
        if (old.getParent() != null) ((ViewGroup)old.getParent()).removeView(old);
        old.destroy();
        tab.title = "New Tab";
        tab.url = "";
        tab.percent = 100;
    }
    private void showHome() { discard(current); select(current); }
    private void closeTab() { closeTab(current); }

    private void closeTab(Tab target) {
        int index = tabs.indexOf(target);
        if (index < 0) return;
        if (temporary && tabs.size()==1) { finishAndRemoveTask(); return; }
        if (!temporary && Navigation.allowed(target.url) && !skipHistory.contains(LibraryData.site(target.url))) {
            closed.push(target.url);
            if (closed.size() > Session.LIMIT) closed.removeLast();
        }
        tabs.remove(index);
        discard(target);
        if (target != current) {
            remember();
            renderControls();
        } else if (tabs.isEmpty()) addTab();
        else select(tabs.get(Math.min(index,tabs.size()-1)));
    }

    // Native panels stay outside WebView content. Never snapshot pages for tab cards.
    private static final int PAPER = 0xfff6f6f9, TEXT = 0xff202335, GRAY = 0xff616778, RED = 0xffa12e48;
    private TextView sheetText(String text,int size,int color) {
        TextView view = label(text,size);
        view.setTextColor(color);
        view.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        return view;
    }

    private final class Sheet extends android.app.Dialog {
        final LinearLayout body = row(true);
        final LinearLayout list = row(true);
        final ScrollView scroll = new ScrollView(MainActivity.this);
        final LinearLayout actions = row(false);
        final TextView heading;

        Sheet(String name) {
            super(MainActivity.this, android.R.style.Theme_Material_Light_Dialog_NoActionBar);
            requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
            body.setPadding(dp(16),dp(10),dp(16),dp(16));
            body.setBackground(surface(PAPER,26));
            LinearLayout head = row(false);
            heading = sheetText(name,23,TEXT);
            heading.setTypeface(android.graphics.Typeface.create("sans-serif-medium",0));
            heading.setLetterSpacing(-.03f);
            heading.setPadding(dp(8),0,0,0);
            head.addView(heading,new LinearLayout.LayoutParams(0,WRAP,1));
            ImageButton done = icon(R.drawable.close,"Dismiss " + name,v -> dismiss());
            done.setColorFilter(TEXT);
            head.addView(done,dp(48),dp(48));
            body.addView(head,MATCH,WRAP);
            scroll.addView(list,MATCH,WRAP);
            scroll.setFillViewport(false);
            scroll.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);
            body.addView(scroll,new LinearLayout.LayoutParams(MATCH,WRAP,1));
            body.addView(actions,MATCH,WRAP);
            setContentView(body);
            setCanceledOnTouchOutside(true);
            android.view.Window w = getWindow();
            w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
            w.setGravity(Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
            w.setDimAmount(.34f);
            if (temporary || preferences.getBoolean("locked",false))
                w.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);
            w.setWindowAnimations(R.style.PanelMotion);
            w.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE |
                android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
        }
        void present() {
            show();
            int width = getResources().getDisplayMetrics().widthPixels;
            getWindow().setLayout(Math.min(dp(580),width-dp(12)),WRAP);
        }
        void shortcuts() {
            LinearLayout links = row(false);
            shortcut(links,"History",R.drawable.history,MainActivity.this::history);
            shortcut(links,"Bookmarks",R.drawable.star,MainActivity.this::bookmarks);
            shortcut(links,"Downloads",R.drawable.download,MainActivity.this::downloads);
            list.addView(links,MATCH,WRAP);
        }
        void shortcut(LinearLayout links,String label,int drawable,Runnable open) {
            TextView link = label(label,13);
            link.setTextColor(TEXT);
            link.setCompoundDrawablesWithIntrinsicBounds(0,drawable,0,0);
            link.setCompoundDrawableTintList(android.content.res.ColorStateList.valueOf(RED));
            link.setCompoundDrawablePadding(dp(6));
            link.setPadding(dp(2),dp(10),dp(2),dp(10));
            link.setBackground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(0x22a12e48),surface(0xffffede7,16),null));
            link.setOnClickListener(v -> { dismiss(); open.run(); });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,WRAP,1);
            lp.setMargins(dp(2),dp(4),dp(2),dp(6));
            links.addView(link,lp);
        }
        void group(String name) {
            TextView caption = sheetText(name,12,GRAY);
            caption.setLetterSpacing(.09f);
            caption.setPadding(dp(10),dp(15),0,dp(5));
            list.addView(caption,MATCH,WRAP);
        }
        void item(String name,int drawable,boolean enabled,Runnable action) {
            TextView item = sheetText(name,16,TEXT);
            item.setCompoundDrawablesWithIntrinsicBounds(drawable,0,0,0);
            item.setCompoundDrawableTintList(android.content.res.ColorStateList.valueOf(RED));
            item.setCompoundDrawablePadding(dp(14));
            item.setPadding(dp(14),dp(10),dp(12),dp(10));
            item.setMinHeight(dp(50));
            item.setBackground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(0x22a12e48),surface(Color.WHITE,14),null));
            item.setOnClickListener(v -> { dismiss(); action.run(); });
            enableControl(item,enabled);
            LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(MATCH,WRAP);
            size.topMargin = dp(3);
            list.addView(item,size);
        }
        void button(String name,boolean primary,Runnable action) {
            TextView item = label(name,15);
            item.setTextColor(primary ? Color.WHITE : TEXT);
            item.setBackground(surface(primary ? RED : 0xffe7e8ee,22));
            item.setPadding(dp(6),dp(10),dp(6),dp(10));
            item.setMinHeight(dp(48));
            item.setOnClickListener(v -> { dismiss(); action.run(); });
            LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(0,WRAP,1);
            size.setMargins(dp(3),dp(12),dp(3),0);
            actions.addView(item,size);
        }
    }

    private void listTabs() {
        Sheet sheet = new Sheet("Tabs");
        EditText filter = new EditText(this);
        filter.setHint("Search tabs");
        filter.setContentDescription("Search tabs");
        filter.setCompoundDrawablesWithIntrinsicBounds(R.drawable.search,0,0,0);
        filter.setCompoundDrawableTintList(android.content.res.ColorStateList.valueOf(GRAY));
        filter.setCompoundDrawablePadding(dp(8));
        filter.setSingleLine();
        filter.setTextSize(16);
        filter.setTextColor(TEXT);
        filter.setHintTextColor(GRAY);
        filter.setBackground(surface(0xffe9eaf0,16));
        filter.setPadding(dp(16),0,dp(12),0);
        filter.setSaveEnabled(false);
        filter.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        filter.setImeOptions(EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING | EditorInfo.IME_ACTION_DONE);
        sheet.body.addView(filter,1,new LinearLayout.LayoutParams(MATCH,dp(48)));
        sheet.button("Close current",false,this::closeTab);
        sheet.button("Organize",false,() -> tabTools(current));
        sheet.button("New tab",true,this::addTab);
        Runnable refresh = new Runnable() {
            @Override public void run() {
                sheet.list.removeAllViews();
                sheet.heading.setText("Tabs  ·  " + tabs.size());
                String query = filter.getText().toString();
                for (Tab tab : tabs) {
                    String origin = Navigation.origin(tab.url);
                    if (!Session.matches(tab.caption(),origin,query)) continue;
                    boolean selected = current == tab;
                    int number = tabs.indexOf(tab)+1;
                    LinearLayout line = row(false);
                    GradientDrawable fill = surface(selected ? 0xffffeee7 : Color.WHITE,18);
                    if (selected) fill.setStroke(dp(1),0xffda947f);
                    line.setBackground(fill);
                    if (selected) line.setTag(current);
                    line.setPadding(dp(12),dp(9),0,dp(9));
                    LinearLayout hit = row(false);
                    TextView badge = label(String.valueOf(number),15);
                    badge.setTextColor(selected ? Color.WHITE : GRAY);
                    badge.setBackground(surface(selected ? RED : 0xffedeff5,13));
                    hit.addView(badge,dp(38),dp(38));
                    LinearLayout words = row(true);
                    words.setPadding(dp(12),0,0,0);
                    TextView title = sheetText(tab.caption(),16,TEXT);
                    title.setSingleLine();
                    title.setEllipsize(android.text.TextUtils.TruncateAt.END);
                    title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
                    String detail = origin.isEmpty() ? "Start page" : origin;
                    TextView subtitle = sheetText((selected ? "Current  ·  " : "") + detail,13,selected ? RED : GRAY);
                    subtitle.setMaxLines(2);
                    words.addView(title,MATCH,WRAP);
                    words.addView(subtitle,MATCH,WRAP);
                    hit.addView(words,new LinearLayout.LayoutParams(0,WRAP,1));
                    hit.setMinimumHeight(dp(50));
                    hit.setOnClickListener(v -> { sheet.dismiss(); select(tab); });
                    hit.setContentDescription("Switch to tab " + number + ", " + detail);
                    hit.setSelected(selected);
                    hit.setOnLongClickListener(v -> { sheet.dismiss(); tabTools(tab); return true; });
                    line.addView(hit,new LinearLayout.LayoutParams(0,WRAP,1));
                    ImageButton close = icon(R.drawable.close,"Close tab " + number,v -> {
                        closeTab(tab);
                        run();
                    });
                    close.setColorFilter(GRAY);
                    line.addView(close,dp(48),dp(48));
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH,WRAP);
                    lp.topMargin = dp(8);
                    sheet.list.addView(line,lp);
                }
                if (sheet.list.getChildCount() == 0)
                    sheet.list.addView(sheetText("No matching tabs",15,GRAY),MATCH,dp(60));
            }
        };
        filter.addTextChangedListener(new android.text.TextWatcher() {
            public void onTextChanged(CharSequence s,int start,int before,int count) {}
            public void beforeTextChanged(CharSequence s,int start,int count,int after) {}
            public void afterTextChanged(android.text.Editable s) { refresh.run(); }
        });
        refresh.run();
        sheet.present();
        sheet.scroll.post(() -> {
            View active = sheet.list.findViewWithTag(current);
            if (active != null) sheet.scroll.scrollTo(0,Math.max(0,active.getTop()-dp(72)));
        });
    }
    private void goBack() {
        if (input.hasFocus()) { content.requestFocus(); displayOrigin(); return; }
        if (current.web != null && current.web.canGoBack()) current.web.goBack();
        else if (current.web != null) showHome();
        else if (tabs.size() > 1) closeTab();
        else if (temporary) finishAndRemoveTask();
        else finish();
    }
    @Override public void onBackPressed() { goBack(); }
    private void bookmark() {
        if (!Navigation.allowed(current.url)) return;
        if (saved.remove(current.url)) tip("Bookmark removed");
        else { saved.add(current.url); tip("Bookmark saved on this device"); }
        saveBookmarks();
    }

    private final java.util.List<String> recent = new ArrayList<>();
    private final java.util.Map<String,String> folders = new java.util.HashMap<>();

    private void recordVisit(String url) {
        if (temporary || skipHistory.contains(LibraryData.site(url))) return;
        if (clearing || !Navigation.allowed(url) || (!recent.isEmpty() && recent.get(0).equals(url))) return;
        LibraryData.visit(recent,url);
        saveHistory();
    }

    private void saveHistory() {
        if (preferences.getBoolean("keepHistory",false))
            preferences.edit().putString("recent",String.join("\n",recent)).apply();
    }

    private void historySetting() {
        boolean keep = preferences.getBoolean("keepHistory",false);
        new AlertDialog.Builder(this,android.R.style.Theme_Material_Light_Dialog_Alert)
            .setTitle(keep ? "Stop saving history?" : "Keep history after restart?")
            .setMessage(keep ? "Remove the saved list. Recent pages remain in memory until you clear history or the process ends." :
                "Save up to 100 recent addresses on this device, including searches and current visits.")
            .setNegativeButton("Cancel",null)
            .setPositiveButton(keep ? "Turn off" : "Turn on",(d,i) -> {
                preferences.edit().putBoolean("keepHistory",!keep)
                    .putString("recent",keep ? null : String.join("\n",recent)).apply();
                history();
            }).show();
    }

    private void filterLinks(Sheet sheet,int first,String hint) {
        int end=sheet.list.getChildCount();
        if (end<=first) return;
        EditText filter = new EditText(this);
        filter.setHint(hint);
        filter.setTextSize(16);
        filter.setSingleLine();
        filter.setTextColor(TEXT);
        filter.setHintTextColor(GRAY);
        filter.setBackground(surface(0xffe9eaf0,16));
        filter.setPadding(dp(16),0,dp(12),0);
        filter.setSaveEnabled(false);
        filter.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        filter.setImeOptions(EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING | EditorInfo.IME_ACTION_DONE);
        sheet.body.addView(filter,1,new LinearLayout.LayoutParams(MATCH,dp(48)));
        TextView empty=sheetText("No matching addresses",15,GRAY);
        empty.setVisibility(View.GONE);
        sheet.list.addView(empty,MATCH,dp(56));
        filter.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence t,int start,int count,int after) {}
            public void onTextChanged(CharSequence t,int start,int before,int count) {}
            public void afterTextChanged(android.text.Editable t) {
                boolean any=false;
                for(int i=first;i<end;i++) {
                    TextView entry=(TextView)sheet.list.getChildAt(i);
                    boolean show=Session.matches(entry.getText().toString(),"",t.toString());
                    entry.setVisibility(show ? View.VISIBLE : View.GONE);
                    any |= show;
                }
                empty.setVisibility(any ? View.GONE : View.VISIBLE);
                sheet.scroll.scrollTo(0,0);
            }
        });
    }

    private void history() {
        Sheet sheet = new Sheet("History");
        sheet.item("Keep after restart · " + (preferences.getBoolean("keepHistory",false) ? "On" : "Off"),
            R.drawable.history,true,this::historySetting);
        sheet.group("RECENT PAGES");
        if (recent.isEmpty()) sheet.item("No recent pages",R.drawable.history,false,() -> {});
        for (String url : new ArrayList<>(recent)) {
            sheet.item(url,R.drawable.history,true,() -> navigate(url));
            TextView item = (TextView)sheet.list.getChildAt(sheet.list.getChildCount()-1);
            item.setMaxLines(2);
            item.setEllipsize(android.text.TextUtils.TruncateAt.END);
            item.setOnLongClickListener(v -> {
                recent.remove(url);
                saveHistory();
                sheet.dismiss();
                history();
                return true;
            });
        }
        if (!recent.isEmpty()) filterLinks(sheet,2,"Search history");
        if (!recent.isEmpty()) sheet.button("Clear history",false,() ->
            new AlertDialog.Builder(this,android.R.style.Theme_Material_Light_Dialog_Alert)
                .setTitle("Clear recent addresses?")
                .setMessage("Open tabs, their Back lists, saved tabs and bookmarks will stay.")
                .setNegativeButton("Cancel",null)
                .setPositiveButton("Clear",(d,i) -> {recent.clear(); saveHistory(); history();}).show());
        sheet.present();
    }

    private void saveBookmarks() {
        folders.keySet().retainAll(saved);
        preferences.edit().putStringSet("bookmarks",new HashSet<>(saved))
            .putStringSet("folders",LibraryData.encode(folders)).apply();
        renderControls();
    }

    private void askName(String title,java.util.function.Consumer<String> save) {
        EditText field = new EditText(new android.view.ContextThemeWrapper(this,android.R.style.Theme_Material_Light));
        field.setHint("Name (up to 32 characters)");
        field.setSingleLine();
        field.setSaveEnabled(false);
        field.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        AlertDialog dialog = new AlertDialog.Builder(this,android.R.style.Theme_Material_Light_Dialog_Alert)
            .setTitle(title).setView(field).setNegativeButton("Cancel",null)
            .setPositiveButton("Save",null).create();
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String name = LibraryData.name(field.getText().toString());
            if (name.isEmpty()) { field.setError("Enter a name of 1–32 characters"); return; }
            dialog.dismiss();
            save.accept(name);
        });
    }

    private void moveBookmarks(ArrayList<String> urls) {
        Sheet sheet = new Sheet("Move to folder");
        java.util.function.Consumer<String> move = folder -> {
            for (String url : urls) {
                if (folder.isEmpty()) folders.remove(url);
                else folders.put(url,folder);
            }
            saveBookmarks();
            bookmarkFolder(folder);
        };
        sheet.item("New folder",R.drawable.add,true,() -> askName("New folder",move));
        sheet.item("Unfiled bookmarks",R.drawable.star,true,() -> move.accept(""));
        for (String folder : new java.util.TreeSet<>(folders.values()))
            sheet.item(folder,R.drawable.folder,true,() -> move.accept(folder));
        sheet.present();
    }

    private void manageBookmarks(ArrayList<String> urls) {
        boolean[] picked = new boolean[urls.size()];
        AlertDialog dialog = new AlertDialog.Builder(this,android.R.style.Theme_Material_Light_Dialog_Alert)
            .setTitle("Select bookmarks")
            .setMultiChoiceItems(urls.toArray(new String[0]),picked,(d,i,value) -> picked[i]=value)
            .setNegativeButton("Cancel",null).setNeutralButton("Remove",null).setPositiveButton("Move",null).create();
        dialog.show();
        for (int button : new int[]{AlertDialog.BUTTON_NEUTRAL,AlertDialog.BUTTON_POSITIVE}) {
            dialog.getButton(button).setOnClickListener(v -> {
                ArrayList<String> selected = new ArrayList<>();
                for (int i=0;i<picked.length;i++) if (picked[i]) selected.add(urls.get(i));
                if (selected.isEmpty()) { tip("Select at least one bookmark"); return; }
                dialog.dismiss();
                if (button==AlertDialog.BUTTON_POSITIVE) moveBookmarks(selected);
                else {
                    new AlertDialog.Builder(this,android.R.style.Theme_Material_Light_Dialog_Alert)
                        .setTitle("Remove " + selected.size() + " selected?")
                        .setNegativeButton("Cancel",null).setPositiveButton("Remove",(d,i) -> {
                            saved.removeAll(selected); saveBookmarks(); bookmarks();
                        }).show();
                }
            });
        }
    }

    private void bookmarks() { bookmarkFolder(null); }

    private void bookmarkFolder(String folder) {
        Sheet sheet = new Sheet(folder==null ? "Bookmarks" : folder.isEmpty() ? "Unfiled bookmarks" : folder);
        if (folder==null && !folders.isEmpty()) {
            for (String group : new java.util.TreeSet<>(folders.values()))
                sheet.item(group,R.drawable.folder,true,() -> bookmarkFolder(group));
            sheet.group("ALL BOOKMARKS");
        }
        ArrayList<String> urls = new ArrayList<>();
        for (String url : saved)
            if (folder==null || folder.equals(folders.getOrDefault(url,""))) urls.add(url);
        Collections.sort(urls);
        int first=sheet.list.getChildCount();
        for (String url : urls) {
            sheet.item(url,R.drawable.star,true,() -> navigate(url));
            TextView row = (TextView) sheet.list.getChildAt(sheet.list.getChildCount()-1);
            row.setMaxLines(2);
            row.setEllipsize(android.text.TextUtils.TruncateAt.END);
        }
        filterLinks(sheet,first,"Search bookmarks");
        if (urls.isEmpty()) sheet.item("Use the star to save a page",R.drawable.star,false,() -> {});
        if (folder!=null) sheet.button("All bookmarks",false,this::bookmarks);
        if (!urls.isEmpty()) sheet.button("Manage",true,() -> manageBookmarks(urls));
        sheet.present();
    }

    private void openDownloads() {
        try {
            startActivity(new android.content.Intent(android.app.DownloadManager.ACTION_VIEW_DOWNLOADS));
        } catch (android.content.ActivityNotFoundException | SecurityException unavailable) {
            tip("Open the Downloads folder in Files");
        }
    }

    private void transferDetails(long id,String summary,boolean completed) {
        String key = Long.toString(id);
        if (!preferences.getStringSet("downloadIds",Collections.emptySet()).contains(key)) return;
        AlertDialog.Builder details = new AlertDialog.Builder(this,android.R.style.Theme_Material_Light_Dialog_Alert)
            .setTitle("Download details").setMessage(summary+"\n\nRemoving this entry keeps the file and does not stop an active transfer.")
            .setNegativeButton("Back",(d,i) -> downloads())
            .setNeutralButton("Hide entry",(d,i) -> {
                Set<String> ids = new HashSet<>(preferences.getStringSet("downloadIds",Collections.emptySet()));
                ids.remove(key);
                preferences.edit().putStringSet("downloadIds",ids).apply();
                downloads();
            });
        if (completed) details.setPositiveButton("Open file",(d,i) -> {
            try {
                android.app.DownloadManager dm = getSystemService(android.app.DownloadManager.class);
                android.net.Uri uri = dm.getUriForDownloadedFile(id);
                if (uri==null || !"content".equals(uri.getScheme())) { tip("File unavailable"); return; }
                String mime = dm.getMimeTypeForDownloadedFile(id);
                if (!DownloadPolicy.canOpen(summary.split("\n",2)[0],mime)) {
                    tip("Download type unavailable or unexpected. Check Files.");
                    return;
                }
                android.content.Intent view = new android.content.Intent(android.content.Intent.ACTION_VIEW)
                    .setDataAndType(uri,mime)
                    .addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION);
                startActivity(android.content.Intent.createChooser(view,"Open download"));
            } catch (RuntimeException unavailable) { tip("Cannot open this download"); }
        });
        details.show();
    }

    private void downloads() {
        Sheet sheet = new Sheet("Downloads");
        sheet.button("All device downloads",true,this::openDownloads);
        sheet.item("Loading downloads…",R.drawable.download,false,() -> {});
        sheet.present();
        android.os.Handler handler = new android.os.Handler(getMainLooper());
        Runnable poll = new Runnable() {
            public void run() {
                if (!sheet.isShowing() || isDestroyed() || isFinishing()) return;
                new Thread(() -> {
                    java.util.Map<Long,String> rows = new java.util.LinkedHashMap<>();
                    Set<Long> completed = new HashSet<>();
                    boolean active = false;
                    android.app.DownloadManager dm = getSystemService(android.app.DownloadManager.class);
                    Set<String> ids = preferences.getStringSet("downloadIds",Collections.emptySet());
                    try (android.database.Cursor cursor = dm.query(new android.app.DownloadManager.Query())) {
                        if (cursor == null) throw new IllegalStateException();
                        int rowId = cursor.getColumnIndexOrThrow(android.app.DownloadManager.COLUMN_ID);
                        int title = cursor.getColumnIndexOrThrow(android.app.DownloadManager.COLUMN_TITLE);
                        int status = cursor.getColumnIndexOrThrow(android.app.DownloadManager.COLUMN_STATUS);
                        int done = cursor.getColumnIndexOrThrow(android.app.DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR);
                        int total = cursor.getColumnIndexOrThrow(android.app.DownloadManager.COLUMN_TOTAL_SIZE_BYTES);
                        while (rows.size()<50 && cursor.moveToNext()) {
                            if (!ids.contains(Long.toString(cursor.getLong(rowId)))) continue;
                            String state;
                            switch (cursor.getInt(status)) {
                                case android.app.DownloadManager.STATUS_SUCCESSFUL: state="Complete"; completed.add(cursor.getLong(rowId)); break;
                                case android.app.DownloadManager.STATUS_FAILED: state="Failed"; break;
                                case android.app.DownloadManager.STATUS_PAUSED: state="Paused by Android"; active=true; break;
                                case android.app.DownloadManager.STATUS_PENDING: state="Queued"; active=true; break;
                                default: state="Downloading"; active=true;
                            }
                            int progress = LibraryData.progress(cursor.getLong(done),cursor.getLong(total));
                            String size = android.text.format.Formatter.formatFileSize(MainActivity.this,Math.max(0L,cursor.getLong(done)));
                            if (cursor.getLong(total)>0 && !completed.contains(cursor.getLong(rowId)))
                                size += " / "+android.text.format.Formatter.formatFileSize(MainActivity.this,cursor.getLong(total));
                            rows.put(cursor.getLong(rowId),cursor.getString(title)+"\n"+state+" · "+size+
                                (progress<0 || completed.contains(cursor.getLong(rowId)) ? "" : " · "+progress+"%"));
                        }
                    } catch (RuntimeException unavailable) {
                        rows.clear();
                        rows.put(-1L,"Status unavailable. Check Files.");
                        active=false;
                    }
                    final boolean again=active;
                    handler.post(() -> {
                        if (!sheet.isShowing() || isDestroyed() || isFinishing()) return;
                        sheet.list.removeAllViews();
                        if (rows.isEmpty()) sheet.item("No downloads yet",R.drawable.download,false,() -> {});
                        for (java.util.Map.Entry<Long,String> row : rows.entrySet()) {
                            long id = row.getKey();
                            sheet.item(row.getValue(),R.drawable.download,true,() -> {
                                if (id<0) openDownloads();
                                else transferDetails(id,row.getValue(),completed.contains(id));
                            });
                        }
                        if (again) handler.postDelayed(this,1800);
                    });
                },"ReddyTransfers").start();
            }
        };
        sheet.setOnDismissListener(d -> handler.removeCallbacks(poll));
        poll.run();
    }

    private void orderTabs() {
        tabs.sort((a,b) -> Session.compareTabs(a.pinned,a.group,b.pinned,b.group));
        remember();
        renderControls();
    }

    private void tabTools(Tab target) {
        if (!tabs.contains(target)) return;
        Sheet sheet = new Sheet("Organize tab");
        sheet.item(target.pinned ? "Unpin tab" : "Pin tab",R.drawable.pin,true,() -> {
            target.pinned=!target.pinned;
            orderTabs();
        });
        sheet.item("Duplicate tab",R.drawable.tabs,tabs.size()<Session.LIMIT && !clearing,() -> {
            Tab copy = new Tab();
            copy.url=target.url;
            copy.title=target.title;
            copy.group=target.group;
            tabs.add(copy);
            tabs.sort((a,b) -> Session.compareTabs(a.pinned,a.group,b.pinned,b.group));
            select(copy);
        });
        sheet.group("MOVE TO GROUP");
        sheet.item("New group",R.drawable.add,true,() -> askName("New tab group",name -> {
            target.group=name;
            orderTabs();
        }));
        if (!target.group.isEmpty())
            sheet.item("Remove from " + target.group,R.drawable.close,true,() -> { target.group=""; orderTabs(); });
        java.util.TreeSet<String> groups = new java.util.TreeSet<>();
        for (Tab tab : tabs) if (!tab.group.isEmpty()) groups.add(tab.group);
        for (String group : groups)
            sheet.item(group,R.drawable.folder,!group.equals(target.group),() -> { target.group=group; orderTabs(); });
        sheet.present();
    }

    private static final String PRIVATE_NOTE =
        "Tabs share temporary cookies and site storage. Sign-ins and scripts work within this session. History, downloads, bookmarks and tab backups are off. End Private or close the last tab to discard the session. Websites and network providers can still see activity.";

    private void confirmEnd() {
        new AlertDialog.Builder(this,android.R.style.Theme_Material_Light_Dialog_Alert)
            .setTitle("End private session?")
            .setMessage("Close all private tabs and discard session data. Other profiles stay open.")
            .setNegativeButton("Cancel",null).setPositiveButton("End Private",(d,i) -> finishAndRemoveTask()).show();
    }

    private void privateInfo() {
        Sheet sheet = new Sheet("Private session");
        TextView note = sheetText(PRIVATE_NOTE,15,GRAY);
        note.setPadding(dp(12),dp(10),dp(12),dp(14));
        sheet.list.addView(note,MATCH,WRAP);
        sheet.item("End in background · "+(closeOnBackground ? "On":"Off"),R.drawable.tabs,true,() -> {
            closeOnBackground=!closeOnBackground;
            privateInfo();
        });
        sheet.button("End Private",true,this::confirmEnd);
        sheet.present();
    }

    private TextView metric(String title,long value) {
        TextView v = label(value+"\n"+title,16);
        v.setTextColor(0xffa9f5dc);
        v.setPadding(dp(5),dp(14),dp(5),dp(14));
        return v;
    }

    private void protectionPanel() {
        Sheet sheet = new Sheet("Protection");
        String host = Protection.host(current.url);
        boolean paused = protection.paused(host);
        sheet.group("BLOCKED IN THIS WINDOW");
        LinearLayout stats = row(false);
        stats.setBackground(surface(0xff162d37,18));
        stats.addView(metric("Ads",protection.ads.get()),new LinearLayout.LayoutParams(0,WRAP,1));
        stats.addView(metric("Trackers",protection.trackers.get()),new LinearLayout.LayoutParams(0,WRAP,1));
        sheet.list.addView(stats,MATCH,WRAP);
        TextView note = sheetText(protection.size()+" local host rules · Third-party cookies blocked",14,GRAY);
        note.setPadding(dp(8),dp(12),dp(8),dp(12));
        sheet.list.addView(note,MATCH,WRAP);
        if (!host.isEmpty()) {
            sheet.item((paused ? "Resume for " : "Pause for ")+host,R.drawable.protect,true,() -> {
                if (!host.equals(Protection.host(current.url))) { tip("Page changed. Open Protection again."); return; }
                protection.setPaused(host,!paused);
                renderControls();
                tip("Applies to new requests in this window. Reload to update the page.");
            });
            sheet.item("Site controls",R.drawable.settings,true,this::siteControls);
        }
        sheet.group("CONNECTION");
        sheet.item(NetworkTools.status(this),R.drawable.info,true,() -> NetworkTools.settings(this));
        sheet.item("1.1.1.1 with WARP",R.drawable.protect,true,() -> NetworkTools.warp(this));
        sheet.present();
    }

    private void profileLock() {
        boolean locked = preferences.getBoolean("locked",false);
        if (!locked && !getSystemService(android.app.KeyguardManager.class).isDeviceSecure()) {
            tip("Set up a device screen lock first.");
            return;
        }
        new AlertDialog.Builder(this,android.R.style.Theme_Material_Light_Dialog_Alert)
            .setTitle((locked ? "Remove lock from " : "Lock ")+profile.label+"?")
            .setMessage(locked ? "This profile will open without device confirmation." :
                "Require your device screen lock to reopen. Leaving this profile closes its window. Unsaved tabs and forms can be lost. Anyone who can unlock this device can open the profile.")
            .setNegativeButton("Cancel",null).setPositiveButton(locked ? "Remove" : "Enable",(d,i) -> {
                preferences.edit().putBoolean("locked",!locked).apply();
                if (locked) getWindow().clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);
                else getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);
                tip(locked ? "Profile lock off" : "Profile lock on");
            }).show();
    }

    private void siteControls() {
        final String origin = LibraryData.site(current.url);
        if (origin.isEmpty()) { tip("Open an HTTPS site first."); return; }
        Sheet sheet = new Sheet("Site controls");
        TextView address = sheetText(origin,15,TEXT);
        address.setTextIsSelectable(true);
        sheet.list.addView(address,MATCH,WRAP);
        sheet.group("PERMISSIONS");
        for (String rule : new String[]{"Camera and microphone blocked","Location blocked",
                "Third-party cookies blocked",
                "JavaScript on"}) {
            TextView item = sheetText(rule,15,GRAY);
            item.setPadding(dp(8),dp(9),0,dp(9));
            sheet.list.addView(item,MATCH,WRAP);
        }
        if (!temporary) {
            sheet.item("Share page",R.drawable.share,true,this::share);
            boolean skip = skipHistory.contains(origin);
            sheet.item("Pause history · "+(skip ? "On" : "Off"),R.drawable.history,true,() -> {
                if (skip) skipHistory.remove(origin);
                else skipHistory.add(origin);
                tip(skip ? "History resumed" : "New visits and closed tabs skipped until profile closes. Tab backups still apply.");
            });
            sheet.item("Forget visits",R.drawable.clear,true,() ->
                new AlertDialog.Builder(this,android.R.style.Theme_Material_Light_Dialog_Alert)
                    .setTitle("Forget visits to "+origin+"?")
                    .setMessage("Remove this origin from recent history and recently closed tabs. Open tabs, Back lists, backups, cookies, site storage and bookmarks stay.")
                    .setNegativeButton("Cancel",null).setPositiveButton("Forget",(d,i) -> {
                        LibraryData.forget(recent,origin);
                        LibraryData.forget(closed,origin);
                        saveHistory();
                        tip("Visits removed");
                    }).show());
            sheet.item("Clear all profile site data",R.drawable.clear,!clearing,this::clearSites);
        }
        sheet.present();
    }

    private void clearSites() {
        if (clearing) return;
        new AlertDialog.Builder(this,android.R.style.Theme_Material_Light_Dialog_Alert).setTitle("Clear site data?")
            .setMessage("Close all "+profile.label+" tabs and clear this profile’s tab backup, recent history, cookies, web storage and cache. Bookmarks stay on this device.")
            .setNegativeButton("Cancel",null).setPositiveButton("Clear",(d,i) -> {
                clearing = true;
                closed.clear();
                recent.clear();
                preferences.edit().remove("recent").apply();
                preferences.edit().remove("session").remove("backup").apply();
                for (Tab t:tabs) discard(t);
                tabs.clear();
                addTab();
                WebView cleaner = new WebView(this);
                cleaner.clearCache(true);
                cleaner.destroy();
                WebStorage.getInstance().deleteAllData();
                CookieManager.getInstance().removeAllCookies(done -> {
                    CookieManager.getInstance().flush();
                    clearing = false;
                    if (!isDestroyed()) tip("Site data cleanup requested");
                });
            }).show();
    }
    private void findText() {
        final WebView page = current.web;
        if (page == null) { tip("Open a website first."); return; }
        EditText query = new EditText(new android.view.ContextThemeWrapper(this,android.R.style.Theme_Material_Light));
        query.setSingleLine();
        query.setHint("Text to find");
        query.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        query.setSaveEnabled(false);
        AlertDialog dialog = new AlertDialog.Builder(this,android.R.style.Theme_Material_Light_Dialog_Alert).setTitle("Find in page")
            .setView(query).setPositiveButton("Next",null).setNeutralButton("Previous",null)
            .setNegativeButton("Done",null).create();
        dialog.setOnDismissListener(d -> {
            if (current.web == page) { page.setFindListener(null); page.clearMatches(); }
        });
        dialog.show();
        page.setFindListener((index,total,done) -> {
            if (done && dialog.isShowing()) dialog.setTitle(total == 0 ? "No matches" : (index+1)+" of "+total);
        });
        query.addTextChangedListener(new android.text.TextWatcher() {
            public void onTextChanged(CharSequence t,int start,int before,int count) {}
            public void beforeTextChanged(CharSequence t,int start,int count,int after) {}
            public void afterTextChanged(android.text.Editable t) {
                if (current.web != page) return;
                if (t.length() == 0) { page.clearMatches(); dialog.setTitle("Find in page"); }
                else page.findAllAsync(t.toString());
            }
        });
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> page.findNext(true));
        dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> page.findNext(false));
        query.requestFocus();
    }
    private void share() {
        if (!Navigation.allowed(current.url)) { tip("Open a website first."); return; }
        android.content.Intent send = new android.content.Intent(android.content.Intent.ACTION_SEND);
        send.setType("text/plain");
        send.putExtra(android.content.Intent.EXTRA_TEXT, current.url);
        startActivity(android.content.Intent.createChooser(send,"Share page"));
    }
    private Navigation.Engine privateEngine = Navigation.Engine.DUCK;
    private Navigation.Engine engine() {
        if (temporary) return privateEngine;
        return Navigation.Engine.from(preferences.getString("engine","DUCK"));
    }

    private static final int[] SIZES = {80,90,100,110,125,150,175,200};
    private int textSize() {
        int stored = preferences.getInt("textSize",100);
        return java.util.Arrays.binarySearch(SIZES,stored) < 0 ? 100 : stored;
    }

    private static final String[] WALLPAPERS = {"Munnar","Twilight","Solid"};
    private int wallpaper() {
        int choice = preferences.getInt("wallpaper",0);
        return choice < 0 || choice >= WALLPAPERS.length ? 0 : choice;
    }
    private void applyWallpaper() {
        scene.setBackgroundColor(INK);
        scene.setImageResource(wallpaper() == 0 ? R.drawable.hills :
            wallpaper() == 1 ? R.drawable.evening : 0);
    }
    private void choices(String title,String[] options,int selected,java.util.function.IntConsumer choose) {
        Sheet sheet = new Sheet(title);
        for (int i=0;i<options.length;i++) {
            final int index = i;
            sheet.item(options[i],i == selected ? R.drawable.check : R.drawable.circle,
                true,() -> choose.accept(index));
            sheet.list.getChildAt(i).setSelected(i == selected);
        }
        sheet.present();
    }

    private void chooseWallpaper() {
        choices("Start page background",WALLPAPERS,wallpaper(),i -> {
            preferences.edit().putInt("wallpaper",i).apply();
            applyWallpaper();
        });
    }

    private void placeAddress(boolean bottom) {
        ((FrameLayout.LayoutParams)matches.getLayoutParams()).gravity = bottom ? Gravity.BOTTOM : Gravity.TOP;
        matches.requestLayout();
        root.removeView(addressRow);
        root.removeView(progress);
        int index = bottom ? root.indexOfChild(viewport)+1 : root.indexOfChild(strip)+1;
        root.addView(bottom ? progress : addressRow,index);
        root.addView(bottom ? addressRow : progress,index+1);
    }

    private void settings() {
        Sheet sheet = new Sheet("Settings");
        sheet.group("BROWSING");
        sheet.item("Search engine · " + engine().label,R.drawable.search,true,this::chooseEngine);
        sheet.item("Website text · " + textSize() + "%",R.drawable.text,true,this::chooseSize);
        sheet.item("Background · " + WALLPAPERS[wallpaper()],R.drawable.home,true,this::chooseWallpaper);
        boolean bottom = preferences.getBoolean("bottomAddress",false);
        sheet.item("Address bar · " + (bottom ? "Bottom" : "Top"),R.drawable.search,true,() -> {
            preferences.edit().putBoolean("bottomAddress",!bottom).apply();
            placeAddress(!bottom);
        });
        boolean visible = preferences.getBoolean("strip",true);
        sheet.item("Tab strip · " + (visible ? "On" : "Off"),R.drawable.tabs,true,() -> {
            preferences.edit().putBoolean("strip",!visible).apply();
            renderStrip();
            tip(visible ? "Tab strip hidden" : "Tab strip appears with two or more tabs");
        });
        boolean suggest = preferences.getBoolean("suggest",true);
        sheet.item("Local suggestions · " + (suggest ? "On" : "Off"),R.drawable.history,true,() -> {
            preferences.edit().putBoolean("suggest",!suggest).apply();
            matches.setVisibility(View.GONE);
            tip(suggest ? "Bookmark and history suggestions off" : "Bookmark and history suggestions on");
        });
        sheet.group("PRIVACY & APP");
        sheet.item("Clear site data",R.drawable.clear,!clearing,this::clearSites);
        sheet.item("About Reddy",R.drawable.info,true,this::about);
        sheet.present();
    }

    private void chooseEngine() {
        Navigation.Engine[] engines = Navigation.Engine.values();
        String[] labels = new String[engines.length];
        for (int i=0; i<labels.length; i++) labels[i] = engines[i].label;
        choices("Send searches to",labels,engine().ordinal(),i -> {
            if (temporary) privateEngine = engines[i];
            else preferences.edit().putString("engine",engines[i].name()).apply();
            search.setText("Search " + engines[i].label);
            provider.setText(engines[i].label + "  ▾");
            input.setHint("Search " + engines[i].label + " or enter address");
        });
    }

    private void chooseSize() {
        String[] labels = new String[SIZES.length];
        for (int i=0; i<SIZES.length; i++) labels[i] = SIZES[i] + "%";
        choices("Website text size",labels,java.util.Arrays.binarySearch(SIZES,textSize()),i -> {
            preferences.edit().putInt("textSize",SIZES[i]).apply();
            for (Tab tab : tabs) if (tab.web != null) tab.web.getSettings().setTextZoom(SIZES[i]);
        });
    }

    private static Class<? extends MainActivity> profileActivity(Profile p) {
        switch (p) {
            case PRIVATE: return PrivateActivity.class;
            case WORK: return WorkActivity.class;
            case STUDY: return StudyActivity.class;
            default: return MainActivity.class;
        }
    }

    private void profiles() {
        Sheet sheet = new Sheet("Profiles");
        boolean supported = android.os.Build.VERSION.SDK_INT >= 28;
        sheet.group(supported ? "SEPARATE TABS & SITE DATA" : "MORE PROFILES REQUIRE ANDROID 9");
        for (Profile p : Profile.values()) {
            sheet.item(p.label+(profile==p ? " · Current" : ""),
                profile==p ? R.drawable.check : R.drawable.circle,supported && profile!=p,() -> {
                    remember();
                    android.content.Intent intent = new android.content.Intent(this,profileActivity(p));
                    intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK);
                    if (p==Profile.PRIVATE) {
                        new AlertDialog.Builder(this,android.R.style.Theme_Material_Light_Dialog_Alert)
                            .setTitle("Private browsing")
                            .setMessage(PRIVATE_NOTE).setNegativeButton("Cancel",null)
                            .setPositiveButton("Open Private",(d,i) -> startActivity(intent)).show();
                    } else startActivity(intent);
                });
        }
        if (temporary) {
            sheet.button("End Private",true,this::finishAndRemoveTask);
            sheet.present();
            return;
        }
        sheet.button(preferences.getBoolean("locked",false) ? "Lock · On" : "Lock · Off",false,this::profileLock);
        sheet.button("Clear site data",false,this::clearSites);
        sheet.group(profile.label.toUpperCase(java.util.Locale.ROOT)+" TAB BACKUP");
        Session backup = Session.read(preferences.getString("backup",""));
        sheet.item("Save open tabs",R.drawable.tabs,!clearing,() ->
            new AlertDialog.Builder(this,android.R.style.Theme_Material_Light_Dialog_Alert)
                .setTitle("Save "+profile.label+" tabs?")
                .setMessage("Full addresses including searches will replace this profile’s last backup on this device. Page contents and forms are excluded.")
                .setNegativeButton("Cancel",null).setPositiveButton("Save",(d,i) -> {
                    preferences.edit().putString("backup",snapshot()).apply();
                    tip("Saved "+profile.label+" tabs");
                }).show());
        if (!backup.urls.isEmpty()) {
            sheet.item("Restore backup · "+backup.urls.size()+(backup.urls.size()==1 ? " tab" : " tabs"),R.drawable.refresh,!clearing,() -> restoreBackup(backup));
            sheet.item("Delete backup",R.drawable.clear,true,() ->
                new AlertDialog.Builder(this,android.R.style.Theme_Material_Light_Dialog_Alert)
                    .setTitle("Delete "+profile.label+" tab backup?")
                    .setNegativeButton("Cancel",null).setPositiveButton("Delete",(d,i) ->
                        preferences.edit().remove("backup").apply()).show());
        }
        sheet.present();
    }

    private void restoreBackup(Session backup) {
        boolean reuse = current.web==null && Session.reuseForReopen(tabs.size(),current.url,current.pinned,current.group);
        if (tabs.size()+backup.urls.size()-(reuse ? 1 : 0)>Session.LIMIT) {
            tip("Close some tabs first. The backup is unchanged.");
            return;
        }
        if (reuse) tabs.clear();
        appendSession(backup);
    }

    private void menu() {
        Sheet sheet = new Sheet("Reddy");
        LinearLayout header = (LinearLayout)sheet.heading.getParent();
        TextView switcher = label(profile.label+"  ▾",14);
        switcher.setMinWidth(dp(80));
        switcher.setContentDescription("Switch profile · "+profile.label);
        switcher.setBackground(surface(profile.color,18));
        switcher.setPadding(dp(14),0,dp(14),0);
        switcher.setOnClickListener(v -> { sheet.dismiss(); profiles(); });
        header.addView(switcher,1,new LinearLayout.LayoutParams(WRAP,dp(48)));
        boolean page = current.web != null;
        if (temporary) {
            sheet.item("Private session details",R.drawable.info,true,this::privateInfo);
            sheet.item("End Private",R.drawable.clear,true,this::finishAndRemoveTask);
        } else {
            sheet.item("Settings",R.drawable.settings,true,this::settings);
            sheet.shortcuts();
        }
        sheet.item("Find in page",R.drawable.search,page,this::findText);
        sheet.item("Site controls",R.drawable.settings,page,this::siteControls);

        sheet.group("TABS");
        if (!temporary) sheet.item("Reopen closed tab",R.drawable.refresh,!closed.isEmpty(),this::reopen);
        if (!temporary) sheet.item("Restore tabs · " + (preferences.getBoolean("restore",false) ? "On" : "Off"),
            R.drawable.tabs,true,this::startup);
        sheet.item("Close tab",R.drawable.close,true,this::closeTab);
        sheet.button("All tabs",false,this::listTabs);
        sheet.button("New tab",true,this::addTab);
        sheet.present();
    }
    private void about() {
        new AlertDialog.Builder(this,android.R.style.Theme_Material_Light_Dialog_Alert).setTitle("Reddy 0.6.0 · Alpha 1")
            .setMessage("Uses Android System WebView. Searches go to " + engine().label + ". Websites may store data. Local ad and tracker filters are on by default. Avoid sensitive browsing.")
            .setPositiveButton("OK",null).show();
    }
    @Override protected void onPause() {
        if (current != null && current.web != null) current.web.onPause();
        super.onPause();
    }
    @Override protected void onResume() {
        super.onResume();
        if (current != null && current.web != null) current.web.onResume();
    }
    @Override protected void onStop() {
        super.onStop();
        if (root==null || isChangingConfigurations()) return;
        if (temporary && closeOnBackground) finishAndRemoveTask();
        else if (!temporary && preferences.getBoolean("locked",false)) {
            remember();
            finish();
        }
    }
    @Override protected void onDestroy() {
        if (temporary && root!=null && isFinishing()) {
            CookieManager.getInstance().removeAllCookies(null);
            WebStorage.getInstance().deleteAllData();
        }
        for (Tab tab:tabs) discard(tab);
        super.onDestroy();
    }
}
