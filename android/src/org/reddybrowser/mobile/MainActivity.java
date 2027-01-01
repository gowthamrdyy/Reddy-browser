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
    private LinearLayout root, addressRow, bottomBar;
    private android.graphics.Typeface inter;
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
    private boolean closeOnBackground,expireAway;
    private long privateLeftAt=-1;
    private final Runnable expireSession=()->{
        if(temporary && privateLeftAt>=0 && expireAway && !isFinishing())finishAndRemoveTask();
    };
    private Protection protection;
    private ImageButton shield;
    private static final int UNLOCK = 401;
    private final Set<String> skipHistory = new HashSet<>();
    private Tab current;
    private View home;
    private ImageView scene;
    private TextView wallpaperTitle;
    private int wallpaperGeneration;
    private boolean wallpaperEvicted;
    private void dropHiddenWallpaper(){
        if(scene==null || current==null || current.web==null || wallpaperEvicted)return;
        ++wallpaperGeneration;
        scene.animate().cancel();
        scene.setAlpha(1f);
        scene.setImageDrawable(null);
        wallpaperEvicted=true;
    }
    private static final int PICK_WALL = 813;
    private boolean clearing;
    private final java.util.ArrayDeque<String> closed = new java.util.ArrayDeque<>();

    private final class Tab {
        WebView web;
        volatile String url = "";
        String title = "New Tab";
        int percent = 100;
        boolean pinned, committed, sensitive=true, audio;
        boolean sleeping,transfer,capture,edited;
        long idleAt;
        int wakeY;
        String wakeUrl;
        int generation;
        Runnable settledScroll;
        long lastScroll;
        boolean scrollPending;
        android.graphics.Bitmap favicon;
        String group = "";
        String caption() {
            if (masked(this)) return temporary?"Private tab":"Hidden tab";
            return (sleeping?"Sleeping · ":"") + (pinned ? "★ " : "") + (group.isEmpty() ? "" : group+" · ") + title;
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
        v.setTypeface(inter);
        v.setLetterSpacing(-.015f);
        v.setGravity(Gravity.CENTER);
        return v;
    }
    private ImageButton icon(int resource, String description, View.OnClickListener action) {
        ImageButton button = new ImageButton(this);
        button.setImageResource(resource);
        button.setColorFilter(TEXT);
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
        inter=getResources().getFont(R.font.inter);
        temporary = profile==Profile.PRIVATE;
        backgroundPlay=!temporary && preferences.getBoolean("backgroundPlay",true);
        boolean locked = preferences.getBoolean("locked",false);
        if (android.os.Build.VERSION.SDK_INT>=33) setRecentsScreenshotEnabled(false);
        else getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);
        if (locked || temporary) getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);
        if (locked) {
            if(android.os.Build.VERSION.SDK_INT>=30){unlockProfile();return;}
            android.app.KeyguardManager manager = getSystemService(android.app.KeyguardManager.class);
            android.content.Intent prompt = manager.createConfirmDeviceCredentialIntent(
                "Unlock "+profile.label, "Confirm your screen lock to open Reddy");
            if (prompt==null) { tip("Set up a device screen lock to unlock this profile."); finish(); return; }
            startActivityForResult(prompt,UNLOCK);
            return;
        }
        startBrowser();
    }

    private android.os.CancellationSignal unlockSignal;
    private void unlockProfile(){
        unlockSignal=new android.os.CancellationSignal();
        new android.hardware.biometrics.BiometricPrompt.Builder(this)
            .setTitle("Unlock "+profile.label)
            .setAllowedAuthenticators(android.hardware.biometrics.BiometricManager.Authenticators.BIOMETRIC_STRONG
                | android.hardware.biometrics.BiometricManager.Authenticators.DEVICE_CREDENTIAL)
            .build().authenticate(unlockSignal,getMainExecutor(),new android.hardware.biometrics.BiometricPrompt.AuthenticationCallback(){
                @Override public void onAuthenticationSucceeded(android.hardware.biometrics.BiometricPrompt.AuthenticationResult result){
                    if(!isFinishing()&&!isDestroyed()&&root==null)startBrowser();
                }
                @Override public void onAuthenticationError(int error,CharSequence message){finish();}
            });
    }
    @Override protected void onActivityResult(int request,int result,android.content.Intent data) {
        super.onActivityResult(request,result,data);
        if(request==EXPORT_PROFILE || request==IMPORT_PROFILE){
            if(result==RESULT_OK && data!=null)archivePassword(request==EXPORT_PROFILE,data.getData());
            return;
        }
        if(request==PICK_WALL){
            if(!temporary && result==RESULT_OK && data!=null && data.getData()!=null) {
                android.net.Uri uri=data.getData();
                if(!"content".equals(uri.getScheme())) return;
                try {
                    getContentResolver().takePersistableUriPermission(uri,android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    loadPhoto(uri,true);
                } catch(SecurityException error) { tip("Choose an image from local storage."); }
            }
            return;
        }
        if(request==SAVE_CAPTURE){finishCapture(result,data);return;}
        if (request!=UNLOCK || root!=null) return;
        if (result!=RESULT_OK) { finish(); return; }
        startBrowser();
    }

    private void startBrowser() {
        int chrome=temporary?0xfff2edf7:0xfffafbfc;
        getWindow().setStatusBarColor(chrome);
        getWindow().setNavigationBarColor(chrome);
        getWindow().getDecorView().setSystemUiVisibility(0x2010);
        setTitle("Reddy · "+identity());
        protection = Protection.bundled(()->getResources().openRawResource(R.raw.protection));
        if(!temporary)protection.options=preferences.getInt("filters",Protection.STANDARD);
        CookieManager.getInstance().setAcceptCookie(temporary || preferences.getBoolean("allowCookies",true));
        if(!temporary)new Thread(()->SharedImage.prune(this),"ExpireImages").start();
        if (!temporary) saved.addAll(preferences.getStringSet("bookmarks",Collections.emptySet()));
        folders.putAll(LibraryData.folders(preferences.getStringSet("folders",Collections.emptySet()),saved));
        if (!temporary && preferences.getBoolean("keepHistory",false))
            recent.addAll(LibraryData.read(preferences.getString("recent","")));
        WebView.setWebContentsDebuggingEnabled(false);
        root = row(true);
        root.setBackgroundColor(chrome);
        LinearLayout top = addressRow = row(false);
        top.setPadding(dp(6),dp(5),dp(6),dp(5));
        ImageButton logo = icon(R.drawable.orbit_glyph,"Show start page",v -> showHome());
        logo.setColorFilter(temporary?0xff614079:0xff503edf);
        logo.setOnLongClickListener(v -> { profiles(); return true; });
        logo.setScaleType(ImageView.ScaleType.FIT_CENTER);
        logo.setPadding(dp(9),dp(9),dp(9),dp(9));
        top.addView(logo,dp(48),dp(48));
        input = new EditText(this);
        input.setSingleLine();
        input.setTextSize(16);
        input.setTypeface(inter);
        input.setTextColor(TEXT);
        input.setHintTextColor(GRAY);
        input.setHint("Search " + engine().label + " or enter address");
        input.setContentDescription("Address and search");
        input.setBackground(surface(0xffe9edef,28));
        input.setPadding(dp(14),0,dp(10),0);
        input.setImeOptions(EditorInfo.IME_ACTION_GO | EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI
            | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        input.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        input.setSaveEnabled(false);
        input.setOnFocusChangeListener((v,focus) -> {
            forgetPhrases();
            cancelOnline();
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
                typedAddress(Navigation.resolve(v.getText().toString(),engine()));
                return true;
            }
            return false;
        });
        top.addView(input,new LinearLayout.LayoutParams(0,dp(43),1));
        if(!temporary){
            ImageButton accounts=icon(R.drawable.account_circle,"Google accounts and profiles",v->accounts());
            top.addView(accounts,dp(48),dp(48));
        }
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
        LinearLayout bar = bottomBar = row(false);
        back = icon(R.drawable.back,"Back",v -> goBack());
        forward = icon(R.drawable.forward,"Forward",v -> current.web.goForward());
        reload = icon(R.drawable.refresh,"Reload",v -> {
            if (current.percent < 100) current.web.stopLoading();
            else current.web.reload();
        });
        count = label("1",15);
        count.setOnClickListener(v -> listTabs());
        count.setTextColor(TEXT);
        count.setBackground(surface(0xffe8edef,18));
        count.setTypeface(inter,android.graphics.Typeface.BOLD);
        count.setOnLongClickListener(v -> { if(!switchStudy())reopen(); return true; });
        // A short swipe across the tab counter switches neighbours without a modal.
        count.setOnTouchListener(new View.OnTouchListener() {
            private float startX, startY;
            private boolean swiped, cancelled;
            public boolean onTouch(View view,android.view.MotionEvent e) {
                switch (e.getActionMasked()) {
                    case android.view.MotionEvent.ACTION_DOWN:
                        startX = e.getRawX();
                        startY = e.getRawY();
                        swiped = false; cancelled=false;
                        break;
                    case android.view.MotionEvent.ACTION_MOVE:
                        float dx = e.getRawX()-startX;
                        if(Math.abs(e.getRawY()-startY)>dp(16) && Math.abs(dx)<Math.abs(e.getRawY()-startY))
                            cancelled=true;
                        if (!cancelled && !swiped && tabs.size()>1 && Math.abs(dx)>dp(30) &&
                                Math.abs(dx)>2*Math.abs(e.getRawY()-startY)) {
                            swiped = true;
                            view.cancelLongPress();
                            view.setPressed(false);
                            select(tabs.get(Session.neighbour(tabs.indexOf(current),tabs.size(),dx<0)));
                        }
                        break;
                }
                if(e.getPointerCount()>1 || e.getActionMasked()==android.view.MotionEvent.ACTION_CANCEL)
                    cancelled=true;
                if(cancelled){view.cancelLongPress();view.setPressed(false);}
                return swiped || cancelled;
            }
        });
        ImageButton create = icon(R.drawable.add,"New tab",v -> addTab());
        create.setColorFilter(Color.WHITE);
        create.setBackground(new android.graphics.drawable.RippleDrawable(
            android.content.res.ColorStateList.valueOf(0x33000000),surface(0xff191b1f,18),null));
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
        if(!temporary){
            energySaver=preferences.getBoolean("energySaver",false);
            sleepMinutes=preferences.getInt("idleMinutes",0);
            stayAwake.addAll(preferences.getStringSet("stayAwake",Collections.emptySet()));
        }
        android.app.ActivityManager manager=getSystemService(android.app.ActivityManager.class);
        previews.resize(SleepPolicy.previewBytes(manager!=null && manager.isLowRamDevice(),Runtime.getRuntime().maxMemory()));
        scheduleCheck();
        setContentView(root);
        Session previous = !temporary && preferences.getBoolean("restore",false)
            ? Session.read(preferences.getString("session","")) : new Session();
        if (previous.urls.isEmpty()) addTab();
        else appendSession(previous);
        receiveOrigin();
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
        if (temporary || savingRestore || resettingProfile || !preferences.getBoolean("restore",false)) return;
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
        closedFrames.remove(closed.peek());
        navigate(closed.pop());
    }

    private void privateTab(){
        if(android.os.Build.VERSION.SDK_INT<28){tip("Private browsing needs Android 9 or newer");return;}
        remember();
        android.content.Intent intent=new android.content.Intent(this,PrivateActivity.class);
        intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK);
        new AlertDialog.Builder(this,android.R.style.Theme_Material_Light_Dialog_Alert)
            .setTitle("Private browsing").setMessage(PRIVATE_NOTE).setNegativeButton("Cancel",null)
            .setPositiveButton("Open Private",(d,i)->startActivity(intent)).show();
    }
    private TextView pill(String name,int icon,Runnable action) {
        TextView b=label(name,14);
        b.setTextColor(TEXT);
        b.setBackground(new android.graphics.drawable.RippleDrawable(
            android.content.res.ColorStateList.valueOf(0x19000000),surface(0xf3ffffff,26),null));
        b.setCompoundDrawablesWithIntrinsicBounds(icon,0,0,0);
        b.setCompoundDrawableTintList(android.content.res.ColorStateList.valueOf(TEXT));
        b.setCompoundDrawablePadding(dp(8));
        b.setPadding(dp(14),dp(6),dp(12),dp(6));
        b.setMinHeight(dp(48));b.setOnClickListener(v->action.run());
        return b;
    }
    private void shortcut(LinearLayout parent,String name,int resource,Runnable run){
        LinearLayout column=row(true);
        ImageButton button=icon(resource,name,v->run.run());
        button.setColorFilter(TEXT); button.setBackground(surface(0xffedf0f2,26));
        column.addView(button,dp(48),dp(48));
        TextView caption=label(name,12);
        caption.setTextColor(TEXT);caption.setPadding(0,dp(9),0,0);
        caption.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        caption.setOnClickListener(v->run.run());
        column.addView(caption,MATCH,WRAP);
        parent.addView(column,new LinearLayout.LayoutParams(0,WRAP,1));
    }
    private View homePage() {
        FrameLayout frame=new FrameLayout(this);
        scene=new ImageView(this);
        scene.setScaleType(ImageView.ScaleType.CENTER_CROP);
        applyWallpaper();
        frame.addView(scene,MATCH,MATCH);
        LinearLayout center=row(true);
        center.setGravity(Gravity.CENTER);
        center.setPadding(dp(18),dp(22),dp(18),dp(20));
        LinearLayout mast=row(false);
        TextView name=label(temporary?"Private":"Reddy",39);
        name.setLetterSpacing(-.055f);name.setTextColor(temporary?0xff614079:0xff173f44);
        name.setTypeface(inter,android.graphics.Typeface.BOLD);
        wallpaperTitle=name;
        if(!temporary){
            ImageView symbol=new ImageView(this);
            symbol.setImageResource(R.drawable.kingfisher_tile);
            LinearLayout.LayoutParams badge=new LinearLayout.LayoutParams(dp(42),dp(42));
            badge.setMarginEnd(dp(9));
            mast.addView(symbol,badge);
        }
        mast.addView(name);
        center.addView(mast,MATCH,dp(90));
        search=pill("Search "+engine().label,R.drawable.search,()->{
            input.requestFocus();input.selectAll();
            input.post(()->getSystemService(InputMethodManager.class).showSoftInput(input,0));
        });
        search.setGravity(Gravity.CENTER_VERTICAL|Gravity.START);
        search.setTextSize(17);search.setCompoundDrawablePadding(dp(14));
        search.setBackground(surface(temporary?0xffe5deed:0xffe1e6e8,34));
        search.setPadding(dp(22),0,dp(14),0);
        center.addView(search,MATCH,dp(66));
        LinearLayout buttons=row(false);
        provider=pill(engine().label+"  ▾",0,this::chooseEngine);
        provider.setContentDescription("Choose search engine");
        buttons.addView(provider,new LinearLayout.LayoutParams(0,WRAP,1));
        LinearLayout.LayoutParams side=new LinearLayout.LayoutParams(0,WRAP,1);
        side.leftMargin=dp(9);
        buttons.addView(pill(temporary?"Details":"Private",R.drawable.protect,
            ()->{if(temporary)privateInfo();else privateTab();}),side);
        LinearLayout.LayoutParams pills=new LinearLayout.LayoutParams(MATCH,WRAP);
        pills.setMargins(0,dp(10),0,dp(19));center.addView(buttons,pills);
        LinearLayout links=row(false);
        links.setBackground(surface(0xf9ffffff,26));links.setPadding(dp(4),dp(20),dp(4),dp(20));
        if(!temporary){
            shortcut(links,"Bookmarks",R.drawable.star,this::bookmarks);
            shortcut(links,"History",R.drawable.history,this::history);
            shortcut(links,"Downloads",R.drawable.download,this::downloads);
        }
        shortcut(links,"Tabs",R.drawable.tabs,this::listTabs);
        if(temporary)shortcut(links,"End Private",R.drawable.close,this::confirmEnd);
        center.addView(links,MATCH,WRAP);
        TextView status=label("Protection  ·  "+filterName(),14);
        status.setTextColor(0xff225e5c);status.setOnClickListener(v->protectionPanel());
        status.setMinHeight(dp(56));center.addView(status,MATCH,WRAP);
        homeStatus=status;
        TextView identity=label(temporary?"Private session · How it works":"Reddy  /  "+profile.label+" · 1.0.0 Stable",13);
        homeIdentity=identity;
        identity.setTextColor(GRAY);
        if(temporary)identity.setOnClickListener(v->privateInfo());
        else identity.setOnClickListener(v->accounts());
        center.addView(identity,MATCH,dp(48));
        if(!temporary && !preferences.getBoolean("setup11",false)){
            LinearLayout setup=row(false);
            setup.setBackground(surface(0xf9ffffff,24));
            setup.setPadding(dp(8),dp(8),dp(8),dp(8));
            setup.addView(pill("Photo",R.drawable.home,this::chooseWallpaper),new LinearLayout.LayoutParams(0,dp(48),1));
            setup.addView(pill("Profiles",0,this::profiles),new LinearLayout.LayoutParams(0,dp(48),1));
            setup.addView(pill("Dismiss",0,()->{
                setup.setVisibility(View.GONE);
                preferences.edit().putBoolean("setup11",true).apply();
            }),new LinearLayout.LayoutParams(0,dp(48),1));
            center.addView(setup,MATCH,WRAP);
        }
        ScrollView scroll=new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.addView(center,MATCH,WRAP);frame.addView(scroll,MATCH,MATCH);
        return frame;
    }
    private TextView homeStatus,homeIdentity;

    // A tab acquires its WebView only on the first navigation.
    private boolean imageBusy;
    private void inspectHold(Tab tab,WebView web,boolean picture,String source,String link){
        if(tab!=current || tab.web!=web || !resumed || clearing || fullscreen!=null)return;
        boolean image=picture && Navigation.allowed(source), anchor=Navigation.allowed(link);
        if(!image && !anchor){tip("No direct HTTPS address for this item");return;}
        Sheet s=new Sheet(image?"Image":"Link");
        if(image){
            s.group(Navigation.origin(source));
            s.item("Open image in new tab",R.drawable.tabs,true,()->openHeld(source,false));
            if(!temporary){
                s.item("Image preview",R.drawable.info,true,()->fetchHeld(web,source,"preview"));
                s.item("Download image",R.drawable.download,true,()->heldDownload(tab,web,source,true));
                s.item("Copy image",R.drawable.share,true,()->fetchHeld(web,source,"copy"));
                s.item("Copy image address",R.drawable.share,true,()->copyAddress(source));
                s.item("Share image",R.drawable.share,true,()->fetchHeld(web,source,"share"));
            }
        }
        if(anchor){
            s.group(Navigation.origin(link));
            s.item("Open in new tab",R.drawable.tabs,true,()->openHeld(link,false));
            s.item("Open in background tab",R.drawable.tabs,true,()->openHeld(link,true));
            if(!temporary){
                s.item("Download link",R.drawable.download,true,()->heldDownload(tab,web,link,false));
                s.item("Copy link",R.drawable.share,true,()->copyAddress(link));
                s.item("Share link",R.drawable.share,true,()->shareText(link));
            }
        }
        if(temporary)s.group("Copy, sharing and downloads are off in Private");
        s.present();
    }

    private boolean heldAllowed(String url){
        if(current==null||clearing||!Navigation.allowed(url))return false;
        if(siteRoutes.selected(url)){tip("Open this site in Reddy Sites");return false;}
        if(protection.adNavigation(Protection.host(current.url),url)){tip("Ad link blocked");return false;}
        return true;
    }
    private void openHeld(String url,boolean background){
        if(!heldAllowed(url))return;
        if(tabs.size()>=Session.LIMIT){tip("Close a tab first");return;}
        Tab tab=new Tab();
        tab.url=url;
        tab.title=Navigation.origin(url);
        tabs.add(tab);
        if(!background)select(tab);
        else {remember();renderControls();tip("Opened in background");}
    }
    private void copyAddress(String url){
        getSystemService(android.content.ClipboardManager.class).setPrimaryClip(
            android.content.ClipData.newPlainText("Address",url));
        tip("Address copied");
    }
    private void heldDownload(Tab tab,WebView web,String url,boolean picture){
        if(!heldAllowed(url) || temporary)return;
        if(denied(LibraryData.site(tab.url),"download") || denied(LibraryData.site(url),"download")){
            tip("Downloads blocked in Site controls");return;
        }
        String type=DownloadPolicy.fromPath(url);
        if(DownloadPolicy.dangerous(url)){tip("Blocked potentially dangerous download");return;}
        if(type!=null && (!picture || type.startsWith("image/"))){
            confirmDownload(tab,web,url,type,-1);
            return;
        }
        // Extensionless image CDNs and document links. Never persist credentials.
        new Thread(()->{
            String mime=null;long length=-1;
            try{
                javax.net.ssl.HttpsURLConnection c=SharedImage.connection(url);
                try{
                    c.setRequestMethod("HEAD");
                    if(c.getResponseCode()==200 && c.getContentType()!=null){
                        mime=c.getContentType().split(";",2)[0].trim().toLowerCase(java.util.Locale.ROOT);
                        length=c.getContentLengthLong();
                    }
                }finally{c.disconnect();}
            }catch(java.io.IOException | RuntimeException ignored){}
            final String kind=mime;final long bytes=length;
            runOnUiThread(()->{
                if(!resumed || current!=tab || tab.web!=web)return;
                if(kind==null || (picture&&!kind.startsWith("image/")))tip("File type unavailable. Open in a new tab first.");
                else confirmDownload(tab,web,url,kind,bytes);
            });
        },"FileType").start();
    }
    private void fetchHeld(WebView web,String url,String action){
        if(temporary||!heldAllowed(url)||imageBusy)return;
        if(denied(LibraryData.site(current.url),"images") ||
           denied(LibraryData.site(url),"images")){
            tip("Network images blocked in Site controls");return;
        }
        imageBusy=true;
        String page=web.getUrl();
        new Thread(()->{
            try{
                android.graphics.Bitmap bitmap=SharedImage.fetch(url);
                android.net.Uri address="preview".equals(action)?null:SharedImage.publish(this,bitmap);
                runOnUiThread(()->{
                    if(!resumed||isFinishing()||current==null||current.web!=web||
                       !java.util.Objects.equals(page,web.getUrl())||clearing)return;
                    if(address==null){
                        Sheet view=new Sheet("Image preview");
                        ImageView photo=new ImageView(this);
                        photo.setImageBitmap(bitmap);
                        photo.setContentDescription("Image from "+Navigation.origin(url));
                        photo.setScaleType(ImageView.ScaleType.FIT_CENTER);
                        view.list.addView(photo,MATCH,dp(300));
                        view.button("Download original",true,()->heldDownload(current,web,url,true));
                        view.present();
                        return;
                    }
                    try{
                        android.content.ClipData clip=android.content.ClipData.newUri(getContentResolver(),"Image",address);
                        if("copy".equals(action)){
                            getSystemService(android.content.ClipboardManager.class).setPrimaryClip(clip);
                            tip("Image copied · available for 15 minutes");
                        }else{
                            android.content.Intent send=new android.content.Intent(android.content.Intent.ACTION_SEND)
                                .setType("image/png").putExtra(android.content.Intent.EXTRA_STREAM,address)
                                .addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION);
                            send.setClipData(clip);
                            startActivity(android.content.Intent.createChooser(send,"Share image"));
                        }
                    }catch(RuntimeException e){tip("Unable to share this image");}
                });
            }catch(java.io.IOException | RuntimeException e){
                runOnUiThread(()->{if(resumed)tip("Image unavailable, protected or over the size limit");});
            }finally{runOnUiThread(()->imageBusy=false);}
        },"SharedImage").start();
    }

    // A site request, the Android runtime prompt and final grant belong to one document.
    private PendingMedia awaiting;
    private int nextMediaCode=5000;
    private final class PendingMedia {
        final Tab tab;
        final WebView web;
        final PermissionRequest request;
        final String origin;
        final ArrayList<String> resources=new ArrayList<>(), permissions=new ArrayList<>();
        int code;
        AlertDialog dialog;
        PendingMedia(Tab tab,WebView web,PermissionRequest request){
            this.tab=tab;this.web=web;this.request=request;
            origin=LibraryData.site(request.getOrigin().toString());
        }
        boolean valid(){
            return awaiting==this && !temporary && !clearing && !isFinishing() && !isDestroyed()
                && tab==current && tab.web==web && web.isShown() && !isInPictureInPictureMode()
                && (curtain==null || !curtain.isShowing())
                && LibraryData.sameMeetingSite(origin,web.getUrl(),tab.url)
                && (!permissions.contains(android.Manifest.permission.CAMERA)||!denied(origin,"camera"))
                && (!permissions.contains(android.Manifest.permission.RECORD_AUDIO)||!denied(origin,"mic"));
        }
        void finish(boolean allow){
            if(awaiting!=this)return;
            boolean ok=allow && valid();
            for(String p:permissions)ok &= checkSelfPermission(p)==android.content.pm.PackageManager.PERMISSION_GRANTED;
            clear();
            if(!ok){request.deny();return;}
            if(floating!=null)unfloat();
            tab.capture=true;
            previews.remove(tab);
            request.grant(resources.toArray(new String[0]));
        }
        void clear(){
            awaiting=null;
            if(dialog!=null)dialog.dismiss();
        }
        void prompt(){
            for(String resource:request.getResources()){
                if(PermissionRequest.RESOURCE_AUDIO_CAPTURE.equals(resource)){
                    permissions.add(android.Manifest.permission.RECORD_AUDIO);
                    resources.add(PermissionRequest.RESOURCE_AUDIO_CAPTURE);
                }else if(PermissionRequest.RESOURCE_VIDEO_CAPTURE.equals(resource)){
                    permissions.add(android.Manifest.permission.CAMERA);
                    resources.add(PermissionRequest.RESOURCE_VIDEO_CAPTURE);
                }else{finish(false);return;}
            }
            if(!resumed || !valid() || resources.isEmpty()){finish(false);return;}
            String devices=resources.size()>1?"camera and microphone":
                permissions.contains(android.Manifest.permission.CAMERA)?"camera":"microphone";
            dialog=new AlertDialog.Builder(MainActivity.this)
                .setTitle("Allow "+devices+"?")
                .setMessage(origin+" requests access in this tab. Close the tab to end access. Only allow a site you trust.")
                .setNegativeButton("Block",(d,i)->finish(false))
                .setOnCancelListener(d->finish(false))
                .setPositiveButton("Allow",(d,i)->{
                    if(!valid()){finish(false);return;}
                    ArrayList<String> missing=new ArrayList<>();
                    for(String p:permissions)if(checkSelfPermission(p)!=android.content.pm.PackageManager.PERMISSION_GRANTED)
                        missing.add(p);
                    if(missing.isEmpty()){finish(true);return;}
                    code=nextMediaCode++;
                    if(nextMediaCode>60000)nextMediaCode=5000;
                    try{requestPermissions(missing.toArray(new String[0]),code);}
                    catch(RuntimeException e){finish(false);}
                }).show();
        }
    }
    @Override public void onRequestPermissionsResult(int code,String[] names,int[] results){
        super.onRequestPermissionsResult(code,names,results);
        if(awaiting!=null && awaiting.code==code && code>=5000){
            boolean approved=results.length>0 && results.length==names.length;
            for(int result:results)approved &= result==android.content.pm.PackageManager.PERMISSION_GRANTED;
            awaiting.finish(approved);
        }
    }

    private WebView createBrowser(final Tab owner) {
        WebView web = new WebView(this) {
            @Override public android.view.inputmethod.InputConnection onCreateInputConnection(EditorInfo info) {
                android.view.inputmethod.InputConnection connection=super.onCreateInputConnection(info);
                if(connection!=null && onCheckIsTextEditor()) {owner.edited=true;previews.remove(owner);}
                return connection;
            }
        };
        web.setBackgroundColor(PAPER);
        WebSettings options = web.getSettings();
        options.setTextZoom(textSize());
        options.setAllowFileAccess(false);
        options.setAllowContentAccess(false);
        options.setSafeBrowsingEnabled(true);
        options.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        options.setJavaScriptEnabled(true);
        if (temporary) options.setCacheMode(WebSettings.LOAD_NO_CACHE);
        else options.setCacheMode(WebSettings.LOAD_DEFAULT);
        applyPermissions(web,owner.url);
        options.setDomStorageEnabled(true);
        options.setGeolocationEnabled(false);
        options.setJavaScriptCanOpenWindowsAutomatically(false);
        options.setSupportMultipleWindows(true);
        options.setBuiltInZoomControls(true);
        options.setDisplayZoomControls(false);
        options.setUseWideViewPort(true);
        options.setLoadWithOverviewMode(true);
        CookieManager.getInstance().setAcceptThirdPartyCookies(web,false);
        // Coalesce scroll events. Do not scan the main-thread queue on every frame.
        owner.settledScroll=new Runnable(){
            @Override public void run(){
                if(owner.web!=web)return;
                owner.scrollPending=false;
                if(owner!=current || !web.hasWindowFocus())return;
                long left=240-(android.os.SystemClock.uptimeMillis()-owner.lastScroll);
                if(left>0){
                    web.removeCallbacks(this);
                    owner.scrollPending=web.postDelayed(this,left);
                }else {web.removeCallbacks(this);inspectPage(owner);}
            }
        };
        web.setOnScrollChangeListener((view,x,y,oldX,oldY)->{
            if (owner==current && owner.web==web) {
                owner.lastScroll=android.os.SystemClock.uptimeMillis();
                if(!owner.scrollPending){
                    ++owner.generation;
                    previews.remove(owner);
                    owner.scrollPending=web.postDelayed(owner.settledScroll,240);
                }
            }
        });
        web.setOnLongClickListener(view->{
            WebView.HitTestResult hit=web.getHitTestResult();
            if(hit==null)return false;
            int kind=hit.getType();
            String value=hit.getExtra();
            if(kind==WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE){
                String page=web.getUrl();
                android.os.Handler receiver=new android.os.Handler(getMainLooper(),msg->{
                    if(java.util.Objects.equals(page,web.getUrl())){
                        String src=msg.getData().getString("src");
                        inspectHold(owner,web,true,src==null?value:src,msg.getData().getString("url"));
                    }
                    return true;
                });
                web.requestFocusNodeHref(receiver.obtainMessage());
            }else if(kind==WebView.HitTestResult.IMAGE_TYPE)inspectHold(owner,web,true,value,null);
            else if(kind==WebView.HitTestResult.SRC_ANCHOR_TYPE)inspectHold(owner,web,false,null,value);
            else return false; // Text selection and editable fields keep WebView defaults.
            return true;
        });
        web.setDownloadListener((url,ua,disposition,mime,size) -> {
            // Android owns the file transfer once it is queued. A dismissed prompt must not pin the tab.
            if (temporary) tip("Downloads are off in Private");
            else confirmDownload(owner,web,url,mime,size);
        });
        final Protection rules = protection;
        web.setWebViewClient(new WebViewClient() {
            @Override public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                if(request.isForMainFrame() && siteRoutes.selected(request.getUrl().toString()))
                    return new WebResourceResponse("text/plain","UTF-8",403,"Open in Reddy Sites",
                        Collections.singletonMap("Cache-Control","no-store"),new java.io.ByteArrayInputStream(new byte[0]));
                if (!rules.block(Protection.host(owner.url),request.getUrl().toString(),request.isForMainFrame()))
                    return null;
                // Only already-blocked YouTube endpoints can receive an empty local
                // response. Never synthesize playback, navigation or stream data.
                int status=SiteFilters.emptyResponse(Protection.host(owner.url),request.getUrl().toString());
                if(status!=0){
                    boolean json=status==200;
                    return new WebResourceResponse(json?"application/json":"text/plain","UTF-8",
                        status,json?"OK":"No Content",Collections.singletonMap("Cache-Control","no-store"),
                        new java.io.ByteArrayInputStream(json?new byte[]{123,125}:new byte[0]));
                }
                return new WebResourceResponse("text/plain","UTF-8",403,"Blocked by Reddy",
                    Collections.singletonMap("Cache-Control","no-store"),new java.io.ByteArrayInputStream(new byte[0]));
            }
            @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                String url=request.getUrl().toString();
                if(url.startsWith("reddy-media:")){
                    if(request.isForMainFrame() && request.hasGesture() && owner==current &&
                        owner.web==view && !restricted() && fullscreen==null && !isInPictureInPictureMode()
                        && Navigation.allowed(view.getUrl()) && url.startsWith("reddy-media:save?url=")
                        && url.length()<=24600){
                        String target=android.net.Uri.decode(url.substring("reddy-media:save?url=".length()));
                        String type=DownloadPolicy.mediaMime(target);
                        if(type!=null && !rules.adNavigation(Protection.host(owner.url),target))
                            confirmDownload(owner,view,target,type,-1);
                        else tip("No supported direct file at this address");
                    }
                    return true;
                }
                if(request.isForMainFrame() && rules.adNavigation(Protection.host(owner.url),url))
                    return true;
                if(request.isForMainFrame() && siteRoutes.selected(url)){
                    if(owner==current && request.hasGesture() && "GET".equals(request.getMethod()))openSite(url);
                    else if(owner==current)tip("Automatic redirect stopped. Open this address in Selected sites.");
                    return true;
                }
                boolean blocked = !Navigation.allowed(url);
                if (blocked && request.isForMainFrame() && current == owner) tip("Only HTTPS websites can open.");
                return blocked;
            }
            @Override public void onPageStarted(WebView v, String url, android.graphics.Bitmap icon) {
                if (owner.web != v) return;
                if(awaiting!=null && awaiting.web==v)awaiting.finish(false);
                owner.capture=false;
                invalidatePage(owner);
                if (!Navigation.allowed(url)) { v.stopLoading(); return; }
                if(!url.equals(owner.wakeUrl))owner.wakeUrl=null;
                if(owner==current){playingVideo=false;leaveFullScreen();}
                owner.url = url;
                applyPermissions(v,url);
                remember();
                applyPlayerFilter(v,url);
                owner.title = Navigation.origin(url);
                if (owner == current) renderControls();
            }
            @Override public void doUpdateVisitedHistory(WebView v, String url, boolean reload) {
                if (owner.web != v || !Navigation.allowed(url)) return;
                // A same-document History API change has no new commit callback.
                boolean sameDocument=owner.committed && !owner.url.equals(url)
                    && LibraryData.site(url).equals(LibraryData.site(owner.url));
                if (!owner.url.equals(url)) invalidatePage(owner);
                owner.url = url;
                if(sameDocument){
                    owner.committed=true;
                    decorate(owner);
                    v.postDelayed(owner.settledScroll,350);
                }
                remember();
                if (owner == current) renderControls();
            }
            @Override public void onPageCommitVisible(WebView v,String url) {
                if (owner.web == v && owner.url.equals(url)) {
                    owner.committed=true;
                    decorate(owner);
                    syncSaveMedia(owner);
                    recordVisit(url);
                    inspectPage(owner);
                }
            }
            @Override public void onPageFinished(WebView v, String url) {
                if (owner.web==v && owner.url.equals(url)) {
                    decorate(owner);
                    syncSaveMedia(owner);
                    restoreScroll(owner,v,url);
                    v.postDelayed(()->{if(owner.web==v && owner.url.equals(url))inspectPage(owner);},250);
                }
                if (owner.web == v && current == owner) {renderControls();scheduleMedia();}
            }
            @Override public void onReceivedError(WebView v, WebResourceRequest req, WebResourceError error) {
                if (req.isForMainFrame() && owner.web==v) invalidatePage(owner);
                if (req.isForMainFrame() && owner == current) tip("Unable to load this website.");
            }
            @Override public boolean onRenderProcessGone(WebView v, RenderProcessGoneDetail detail) {
                if (owner.web == v) {
                    String last=owner.url;
                    discard(owner);
                    if(current==owner){
                        select(owner);
                        if(portable() && Navigation.allowed(last)){
                            new AlertDialog.Builder(MainActivity.this).setTitle("Page stopped")
                                .setMessage("Reload "+Navigation.origin(last)+"? Unsaved form edits may be lost.")
                                .setNegativeButton("Stay on start page",null)
                                .setPositiveButton("Reload",(dialog,which)->{
                                    if(portable() && current==owner && owner.web==null)navigate(last);
                                }).show();
                        }else tip("Web content stopped.");
                    }else if(!temporary && Navigation.allowed(last)){
                        owner.url=last;
                        owner.title=Navigation.origin(last);
                        owner.sleeping=true;
                    }
                }
                return true;
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override public void onShowCustomView(View view,CustomViewCallback callback) {
                if(current!=owner || fullscreen!=null){callback.onCustomViewHidden();return;}
                if(floating!=null)unfloat();
                fullscreen=view; exitVideo=callback; syncSaveMedia(owner);
                content.setVisibility(View.INVISIBLE);
                viewport.addView(view,MATCH,MATCH);
            }
            @Override public void onHideCustomView(){if(current==owner)leaveFullScreen();}
            @Override public boolean onCreateWindow(WebView view,boolean dialog,boolean gesture,android.os.Message out){
                if(gesture && owner==current)tip("Popup blocked. Hold a link to open a new tab.");
                return false;
            }
            @Override public void onPermissionRequest(PermissionRequest request) {
                if(awaiting!=null || temporary || owner!=current || owner.web!=web){request.deny();return;}
                awaiting=new PendingMedia(owner,web,request);
                awaiting.prompt();
            }
            @Override public void onPermissionRequestCanceled(PermissionRequest request){
                if(awaiting!=null && awaiting.request==request)awaiting.clear();
            }
            @Override public void onProgressChanged(WebView w,int value) {
                if (owner.web != w || owner.percent==value) return;
                owner.percent = value;
                if (current == owner) renderControls();
            }
            @Override public void onReceivedIcon(WebView w,android.graphics.Bitmap bitmap) {
                if(owner.web==w && !restricted() && owner.url.equals(w.getUrl()) && bitmap!=null)
                    owner.favicon=android.graphics.Bitmap.createScaledBitmap(bitmap,48,48,true);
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
        final boolean legacy=android.os.Build.VERSION.SDK_INT<29;
        if(denied(LibraryData.site(owner.url),"download") || denied(LibraryData.site(url),"download")){
            tip("Downloads blocked in Site controls");return;
        }
        if (temporary || !Navigation.allowed(url)) {tip("Only regular HTTPS file downloads are available");return;}
        if(DownloadPolicy.dangerous(url) || "application/vnd.android.package-archive".equalsIgnoreCase(mime)){
            tip("Blocked potentially dangerous download");return;
        }
        final String initiatingPage=owner.url;
        String extension = DownloadPolicy.extension(url,mime);
        if (extension == null) {
            tip("Choose a supported HTTPS document, image, video or audio file.");
            return;
        }
        String name = DownloadPolicy.filename(url,mime,System.currentTimeMillis());
        String length = size < 0 ? "Unknown size" : android.text.format.Formatter.formatFileSize(this,size);
        new AlertDialog.Builder(this,android.R.style.Theme_Material_Light_Dialog_Alert).setTitle(legacy?"Save in Reddy?":"Save to Downloads?")
            .setMessage(Navigation.origin(url) + "\n" + name + " · " + length +
                "\n\nOnly save files from sites you trust. Android will fetch the link separately and may follow redirects. Saved files remain after clearing site data."+
                (legacy?" Open from Reddy Downloads. Uninstalling Reddy deletes these files.":""))
            .setNegativeButton("Cancel",null)
            .setPositiveButton("Download",(dialog,index) -> {
                if (owner != current || owner.web != source || clearing || !initiatingPage.equals(owner.url)) return;
                try {
                    android.app.DownloadManager.Request request =
                        new android.app.DownloadManager.Request(android.net.Uri.parse(url));
                    if(legacy)request.setDestinationInExternalFilesDir(this,android.os.Environment.DIRECTORY_DOWNLOADS,name);
                    else request.setDestinationInExternalPublicDir(android.os.Environment.DIRECTORY_DOWNLOADS,name);
                    request.setTitle(name).setNotificationVisibility(android.app.DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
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
                cancelOnline();
                input.setSelection(input.length());
                matches.setVisibility(View.GONE);
            });
            fill.setColorFilter(RED);
            line.addView(fill,dp(48),dp(48));
        }
        results.addView(line,MATCH,WRAP);
    }

    private volatile int queryEpoch;
    private Runnable pendingSearch;
    private final java.util.concurrent.ExecutorService suggestWorker =
        java.util.concurrent.Executors.newSingleThreadExecutor();
    private void cancelOnline(){
        queryEpoch++;
        if(input!=null && pendingSearch!=null)input.removeCallbacks(pendingSearch);
        pendingSearch=null;
    }
    private boolean canSuggest(String term,int token) {
        return token==queryEpoch && !restricted() && resumed && input.hasFocus() &&
            preferences.getBoolean("googleSuggestions",false) &&
            term.equals(input.getText().toString().trim()) && !isFinishing() && !isDestroyed();
    }
    // One opt-in query per editing session. Never put remote results on disk.
    private String lastQuery;
    private String[] lastPhrases;
    private long phraseExpiry;
    private void forgetPhrases() {
        lastQuery=null;
        lastPhrases=null;
    }
    private void showPhrases(String[] items) {
        for(String phrase:items)
            suggestion("Google · "+phrase,R.drawable.search,phrase,
                ()->navigate("https://www.google.com/search?q="+android.net.Uri.encode(phrase)));
        matches.setVisibility(View.VISIBLE);
    }
    private void queueOnline(String term) {
        int token=queryEpoch;
        if(term.length()<3 || term.length()>64 ||
            !term.matches("[\\p{L}\\p{M} ]+") || term.equalsIgnoreCase("localhost") || !canSuggest(term,token)) return;
        if(term.equals(lastQuery) && android.os.SystemClock.elapsedRealtime()<phraseExpiry){
            input.post(()->{
                if(canSuggest(term,token) && hasWindowFocus() && term.equals(lastQuery))
                    showPhrases(lastPhrases);
            });
            return;
        }
        pendingSearch=()->{
            if(!canSuggest(term,token))return;
            suggestWorker.execute(()->{
                if(token!=queryEpoch)return;
                javax.net.ssl.HttpsURLConnection connection=null;
                try {
                    java.net.URL endpoint=new java.net.URL("https://suggestqueries.google.com/complete/search?client=firefox&q="+
                        java.net.URLEncoder.encode(term,"UTF-8"));
                    connection=(javax.net.ssl.HttpsURLConnection)endpoint.openConnection();
                    connection.setInstanceFollowRedirects(false);
                    connection.setConnectTimeout(2200);
                    connection.setReadTimeout(2200);
                    connection.setUseCaches(false);
                    if(connection.getResponseCode()!=200)return;
                    java.io.ByteArrayOutputStream bytes=new java.io.ByteArrayOutputStream();
                    try(java.io.InputStream stream=connection.getInputStream()){
                        byte[] block=new byte[1024];
                        int n;
                        while((n=stream.read(block))!=-1){
                            if(bytes.size()+n>32768 || token!=queryEpoch)return;
                            bytes.write(block,0,n);
                        }
                    }
                    org.json.JSONArray payload=new org.json.JSONArray(bytes.toString("UTF-8"));
                    if(!term.equals(payload.optString(0)))return;
                    org.json.JSONArray items=payload.getJSONArray(1);
                    java.util.LinkedHashSet<String> phrases=new java.util.LinkedHashSet<>();
                    for(int i=0;i<items.length() && phrases.size()<4;i++) {
                        String phrase=items.optString(i,"").trim();
                        if(phrase.length()>0 && phrase.length()<=100 && phrase.matches("[\\p{L}\\p{M}0-9 '-]+"))
                            phrases.add(phrase);
                    }
                    runOnUiThread(()->{
                        if(!canSuggest(term,token) || phrases.isEmpty() || !hasWindowFocus())return;
                        lastQuery=term;
                        lastPhrases=phrases.toArray(new String[0]);
                        phraseExpiry=android.os.SystemClock.elapsedRealtime()+15000;
                        showPhrases(lastPhrases);
                    });
                } catch(Exception ignored) {
                    // Keep local matches if the provider is unavailable.
                } finally { if(connection!=null)connection.disconnect(); }
            });
        };
        input.postDelayed(pendingSearch,savingEnergy()?550:350);
    }
    private void onlineSetting(){
        forgetPhrases();
        cancelOnline();
        if(restricted())return;
        if(preferences.getBoolean("googleSuggestions",false)){
            preferences.edit().remove("googleSuggestions").apply();
            tip("Google suggestions off");
            return;
        }
        new AlertDialog.Builder(this).setTitle("Enable Google suggestions?")
            .setMessage("Eligible typed text goes to Google while you type, even with another default engine. Selecting a Google suggestion searches Google. Private and locked profiles stay local.")
            .setNegativeButton("Cancel",null).setPositiveButton("Enable",(d,w)->{
                if(!restricted())preferences.edit().putBoolean("googleSuggestions",true).apply();
            }).show();
    }
    private void suggest(String text) {
        cancelOnline();
        queueOnline(text.trim());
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
            if(value.length()>=2 && !restricted()){
                int count=0;
                for(Tab t:tabs)if(t!=current && !masked(t) && Navigation.allowed(t.url)
                    && Session.matches(t.title,Navigation.origin(t.url),value)){
                    String address=t.url;
                    suggestion("Switch tab · "+Navigation.origin(address),R.drawable.tabs,null,()->{
                        if(tabs.contains(t) && address.equals(t.url) && !masked(t))select(t);
                    });
                    if(++count==3)break;
                }
            }
            for (String url : Navigation.suggestions(value,saved,recent)) {
                boolean bookmark = saved.contains(url);
                suggestion((bookmark ? "Bookmark" : "History")+" · "+url.substring(8),
                    bookmark ? R.drawable.star : R.drawable.history,url,() -> navigate(url));
            }
        }
        matches.scrollTo(0,0);
        matches.setVisibility(results.getChildCount()>0 ? View.VISIBLE : View.GONE);
    }

    private final SiteRoute siteRoutes=new SiteRoute();
    private boolean sitesAvailable(){
        return !restricted() && profile==Profile.PERSONAL &&
            getPackageManager().checkSignatures(getPackageName(),SiteRoute.COMPANION)
                ==android.content.pm.PackageManager.SIGNATURE_MATCH;
    }
    private boolean openSite(String url){
        if(!sitesAvailable() || !Navigation.allowed(url)){
            tip("Install the matching Reddy Sites APK. Page not opened.");return false;
        }
        try{
            android.content.Intent launch=new android.content.Intent()
                .setClassName(SiteRoute.COMPANION,"org.reddybrowser.mobile.SitesActivity")
                .putExtra("address",url);
            startActivityForResult(launch,800);
            return true;
        }catch(android.content.ActivityNotFoundException | SecurityException unavailable){
            tip("Reddy Sites unavailable. Page not opened.");return false;
        }
    }
    private void confirmSite(String url,boolean move){
        if(!Navigation.allowed(url)){tip("Enter a complete HTTPS address");return;}
        Tab target=current;
        new AlertDialog.Builder(this,android.R.style.Theme_Material_Light_Dialog_Alert)
            .setTitle("Open "+Protection.host(url)+" in Reddy Sites?")
            .setMessage("Send the full address to the separate app with its own cookies. Typed addresses and tapped links for this exact host use Sites until you close this window. Other open tabs stay unchanged. Configure your VPN to include only Reddy Sites."+
                (move?" The current tab will return to Start. Unsaved changes will be lost.":""))
            .setNegativeButton("Cancel",null)
            .setPositiveButton("Open in Sites",(d,i)->{
                if(move && (target!=current || !url.equals(current.url))){tip("Page changed");return;}
                boolean added=siteRoutes.add(url);
                if(!added && !siteRoutes.selected(url)){tip("Remove a site first");return;}
                if(openSite(url)){
                    if(move){showHome();remember();}
                }else if(added)siteRoutes.remove(Protection.host(url));
            }).show();
    }
    private void selectedSites(){
        Sheet sheet=new Sheet("Selected sites");
        boolean ready=sitesAvailable();
        networkRow(sheet,ready?
            "In your VPN app, include only Reddy Sites. Connect it before opening a site. All links and media inside Sites use that app’s network. Other apps follow your VPN settings.":
            "Install Reddy Sites from the same build as this browser. An external VPN with app selection and a working gateway is required.");
        sheet.item("WireGuard",R.drawable.protect,true,()->NetworkTools.wireGuard(this));
        if(ready){
            sheet.item("Add HTTPS address",R.drawable.add,true,()->{
                EditText field=new EditText(new android.view.ContextThemeWrapper(this,android.R.style.Theme_Material_Light));
                field.setHint("https://example.org");
                field.setSingleLine();
                field.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_URI);
                new AlertDialog.Builder(this,android.R.style.Theme_Material_Light_Dialog_Alert)
                    .setTitle("Add site").setView(field).setNegativeButton("Cancel",null)
                    .setPositiveButton("Continue",(d,i)->{
                        String value=field.getText().toString().trim();
                        confirmSite(value.contains("://")?value:"https://"+value,false);
                    }).show();
            });
        }
        sheet.group("This window · Tap to remove");
        String[] hosts=siteRoutes.list();
        java.util.Arrays.sort(hosts);
        if(hosts.length==0)networkRow(sheet,"No sites selected");
        for(String host:hosts)sheet.item(host,R.drawable.close,true,()->{siteRoutes.remove(host);selectedSites();});
        sheet.present();
    }
    private void navigate(String url) {
        if (clearing) { tip("Clearing site data…"); return; }
        if (!Navigation.allowed(url)) { tip("Enter an HTTPS address or search terms."); return; }
        if(siteRoutes.selected(url)){openSite(url);return;}
        if (current.web == null) current.web = createBrowser(current);
        invalidatePage(current);
        current.url = url;
        current.title = Navigation.origin(url);
        select(current);
        applyPermissions(current.web,url);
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
    private int activeTint=0xffd6eaed;
    private void applyTint(int color){
        activeTint=color;
        if(addressRow==null || bottomBar==null || temporary)return;
        int pale=Color.rgb(102+Color.red(color)*3/5,102+Color.green(color)*3/5,102+Color.blue(color)*3/5);
        if(strip!=null)strip.setBackgroundColor(pale);
        addressRow.setBackgroundColor(pale);
        bottomBar.setBackgroundColor(pale);
        getWindow().setStatusBarColor(pale);
        getWindow().setNavigationBarColor(pale);
        count.setBackground(surface(color,18));
        if(strip!=null && chips!=null){
            for(int i=0;i<chips.getChildCount();i++) if(chips.getChildAt(i).isSelected())
                chips.getChildAt(i).setBackground(surface(color,14));
        }
    }
    private Tab stripSelection;
    private void renderStrip() {
        if (isInPictureInPictureMode() || tabs.size()<2 || !preferences.getBoolean("strip",true)) {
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
                chip.animate().cancel();
                chip.setTranslationY(0);
                if(active && stripSelection!=current && animateTabs()){
                    chip.setTranslationY(dp(3));
                    chip.animate().translationY(0).setDuration(motion(180))
                        .setInterpolator(new android.view.animation.PathInterpolator(.2f,.8f,.2f,1f)).start();
                }
                chip.setSelected(active);
                chip.setBackground(surface(active ? activeTint : 0xffedf0f3,14));
                title.setTypeface(inter,active?android.graphics.Typeface.BOLD:android.graphics.Typeface.NORMAL);
                title.setTextColor(active ? TEXT : GRAY);
                ((ImageButton)chip.getChildAt(1)).setColorFilter(active ? TEXT : GRAY);
            }
            if (active && (changed || stripSelection!=current)) {
                chip.post(() -> {
                    if (current != tab || chip.getParent()!=chips) return;
                    int start=strip.getScrollX();
                    int target=Math.min(chip.getLeft(),Math.max(start,chip.getRight()-strip.getWidth()));
                    if(target==start)return;
                    if(animateTabs())strip.smoothScrollTo(target,0);
                    else strip.scrollTo(target,0);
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
        shield.setColorFilter(paused ? 0xff8d451d : protection.adsEnabled(Protection.host(current.url)) ? 0xff126759 : GRAY);
        shield.setContentDescription(paused ? "Protection paused" : "Protection");
        enableControl(star,!temporary && Navigation.allowed(current.url));
        boolean savedHere = saved.contains(current.url);
        star.setColorFilter(savedHere ? RED : TEXT);
        star.setContentDescription(savedHere ? "Remove bookmark" : "Add bookmark");
        boolean busy = web != null && current.percent < 100;
        reload.setImageResource(busy ? R.drawable.close : R.drawable.refresh);
        reload.setContentDescription(busy ? "Stop" : "Reload");
        progress.setVisibility(isInPictureInPictureMode()?View.GONE:busy ? View.VISIBLE : View.INVISIBLE);
        progress.setProgress(current.percent);
        renderStrip();
        count.setText(String.valueOf(tabs.size()));
        count.setContentDescription("Show tabs, " + tabs.size() + " open");
    }
    private void select(Tab tab) {
        if(floating!=null && (tab==floating || tab.capture || restricted()))unfloat();
        if(awaiting!=null && awaiting.tab!=tab)awaiting.finish(false);
        if(current!=tab && pipWeb!=null)endPipLayout();
        leaveFullScreen();
        playingVideo=false;
        boolean switching = current != null && current != tab;
        int direction=tabs.indexOf(tab)<tabs.indexOf(current)?-1:1;
        long start=android.os.SystemClock.uptimeMillis();
        if(switching) {
            forgetPhrases();
            cancelOnline();
            current.idleAt=android.os.SystemClock.elapsedRealtime();
            ++current.generation;
        }
        tab.sleeping=false;
        if (switching && tab.web!=null) tab.web.postDelayed(()->{if(current==tab)inspectPage(tab);},220);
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
        if(tab.web==null && home==null)home=homePage();
        else if(tab.web==null && wallpaperEvicted)applyWallpaper();
        View next = tab.web == null ? home : tab.web;
        scheduleMedia();
        trackFrame(tab,switching,start);
        if (next.getParent() == null) content.addView(next,MATCH,MATCH);
        for (int i = 0; i < content.getChildCount(); i++) {
            View child = content.getChildAt(i);
            boolean selected = child == next;
            if(!selected && child.getVisibility()==View.INVISIBLE && child.getTranslationX()==0)continue;
            child.animate().cancel();
            child.setTranslationX(0);
            child.setVisibility(selected ? View.VISIBLE : View.INVISIBLE);
            child.setImportantForAccessibility(selected ? View.IMPORTANT_FOR_ACCESSIBILITY_AUTO :
                View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        }
        // Only move the incoming surface after the previous origin is hidden.
        if (switching && (tab.web==null || tab.committed) && animateTabs()) {
            sampleMotion();
            next.setTranslationX(direction*dp(10));
            next.animate().translationX(0).setDuration(motion(160))
                .setInterpolator(new android.view.animation.PathInterpolator(.18f,.8f,.22f,1f)).start();
        }
        if (tab.web != null) tab.web.onResume();
        if (resume) tab.web.loadUrl(tab.url);
        if(switching && tab.web!=null && !tab.committed) {
            WebView incoming=tab.web;
            View cover=new View(this);
            cover.setBackgroundColor((getResources().getConfiguration().uiMode & 48)==32?0xff202126:PAPER);
            cover.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            cover.setClickable(true);
            content.addView(cover,MATCH,MATCH);
            Runnable reveal=()->{if(cover.getParent()==content) content.removeView(cover);};
            incoming.postVisualStateCallback(0,new WebView.VisualStateCallback(){
                @Override public void onComplete(long id){ incoming.postOnAnimation(reveal); }
            });
            cover.postDelayed(reveal,450);
        }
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
        if(awaiting!=null && awaiting.tab==tab)awaiting.finish(false);
        if(tab==lecture || tab==reference){lecture=null;reference=null;}
        if(tab==current){playingVideo=false;leaveFullScreen();}
        tab.wakeUrl=null;
        tab.sleeping=false;
        tab.edited=false;tab.transfer=false;tab.capture=false;
        invalidatePage(tab);
        if (tab.web == null) return;
        WebView old = tab.web;
        old.removeCallbacks(tab.settledScroll);
        tab.settledScroll=null;
        tab.scrollPending=false;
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
        if (!restricted() && PreviewPolicy.ordinary(target.url) && !target.sensitive && Navigation.allowed(target.url) && !skipHistory.contains(LibraryData.site(target.url))) {
            closedFrames.remove(target.url);
            android.graphics.Bitmap frame=masked(target)?null:previews.get(target);
            if(frame!=null && !savingEnergy())closedFrames.put(target.url,frame);
            closed.push(target.url);
            if (closed.size() > Session.LIMIT) closedFrames.remove(closed.removeLast());
        }
        tabs.remove(index);
        discard(target);
        if (target != current) {
            remember();
            renderControls();
        } else if (tabs.isEmpty()) addTab();
        else select(tabs.get(Math.min(index,tabs.size()-1)));
    }

    // Native panels stay outside WebView content.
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
        final boolean isMenu;

        Sheet(String name) {
            super(MainActivity.this, android.R.style.Theme_Material_Light_Dialog_NoActionBar);
            requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
            isMenu=name.equals("Reddy");
            body.setPadding(dp(16),dp(10),dp(16),dp(16));
            body.setBackground(surface(PAPER,26));
            LinearLayout head = row(false);
            heading = sheetText(name,23,TEXT);
            heading.setTypeface(inter);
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
            w.setGravity(Gravity.BOTTOM | (isMenu?Gravity.END:Gravity.CENTER_HORIZONTAL));
            if(isMenu){
                android.view.WindowManager.LayoutParams pos=w.getAttributes();
                pos.x=dp(8); pos.y=dp(64);w.setAttributes(pos);
                body.setBackground(surface(Color.WHITE,28));
                body.setElevation(dp(9));
            }
            w.setDimAmount(isMenu?.14f:.28f);
            if (temporary || preferences.getBoolean("locked",false))
                w.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);
            w.setWindowAnimations(animateTabs()?R.style.PanelMotion:0);
            w.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE |
                android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
        }
        void present() {
            show();
            int width = getResources().getDisplayMetrics().widthPixels;
            if (heading.getText().toString().equals("Settings")) {
                body.setBackgroundColor(0xffefeff1);
                list.setGravity(Gravity.TOP);
                getWindow().setLayout(MATCH,MATCH);
                return;
            }
            int available=Math.max(dp(180),root.getHeight()-dp(80));
            getWindow().setLayout(Math.min(dp(isMenu?318:580),width-dp(18)),isMenu?Math.min(dp(668),available):WRAP);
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
            link.setCompoundDrawableTintList(android.content.res.ColorStateList.valueOf(TEXT));
            link.setCompoundDrawablePadding(dp(6));
            link.setPadding(dp(2),dp(10),dp(2),dp(10));
            link.setBackground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(0x22a12e48),surface(0xffeceef2,16),null));
            link.setOnClickListener(v -> { dismiss(); open.run(); });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,WRAP,1);
            lp.setMargins(dp(2),dp(4),dp(2),dp(6));
            links.addView(link,lp);
        }
        void group(String name) {
            TextView caption = sheetText(name,14,GRAY);
            caption.setLetterSpacing(.01f);
            caption.setPadding(dp(10),dp(15),0,dp(5));
            list.addView(caption,MATCH,WRAP);
        }
        void item(String name,int drawable,boolean enabled,Runnable action) {
            TextView item = sheetText(name,16,TEXT);
            item.setCompoundDrawablesWithIntrinsicBounds(drawable,0,0,0);
            item.setCompoundDrawableTintList(android.content.res.ColorStateList.valueOf(TEXT));
            item.setCompoundDrawablePadding(dp(14));
            item.setPadding(dp(14),dp(10),dp(12),dp(10));
            item.setMinHeight(dp(isMenu?48:56));
            item.setBackground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(0x22a12e48),surface(Color.WHITE,14),null));
            item.setOnClickListener(v -> { dismiss(); action.run(); });
            enableControl(item,enabled);
            LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(MATCH,WRAP);
            size.topMargin = dp(isMenu?0:2);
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

    // Per-activity and therefore per-profile. No snapshot enters saved instance state.
    private final android.util.LruCache<Tab,android.graphics.Bitmap> previews =
        new android.util.LruCache<Tab,android.graphics.Bitmap>(3*1024*1024) {
            protected int sizeOf(Tab tab,android.graphics.Bitmap b) { return b.getAllocationByteCount(); }
        };
    private final android.util.LruCache<String,android.graphics.Bitmap> closedFrames=new android.util.LruCache<>(3);
    private Overview overview;
    private boolean restricted() { return temporary || preferences.getBoolean("locked",false); }
    private boolean masked(Tab t) {
        return restricted() || t.capture || (!t.url.isEmpty() && (!PreviewPolicy.ordinary(t.url) ||
            t.sensitive || t.edited || skipHistory.contains(LibraryData.site(t.url))));
    }
    private void invalidatePage(Tab t) {
        if(t==floating)unfloat();
        if(pipWeb!=null && t.web==pipWeb)endPipLayout();
        ++t.generation;
        t.committed=false;
        t.sensitive=true;
        t.audio=false;
        t.favicon=null;
        previews.remove(t);
        if (overview!=null) overview.refresh();
    }
    private void purgePreviews() {
        closedFrames.evictAll();
        previews.evictAll();
        for (Tab t:tabs) { ++t.generation; t.favicon=null; }
        if (overview!=null) overview.refresh();
    }
    @Override public void onTrimMemory(int level) {
        super.onTrimMemory(level);
        dropHiddenWallpaper();
        purgePreviews();
        if (root!=null && resumed && (level==TRIM_MEMORY_RUNNING_LOW || level==TRIM_MEMORY_RUNNING_CRITICAL))
            scanIdle();
    }
    @Override public void onLowMemory() { super.onLowMemory(); dropHiddenWallpaper(); purgePreviews(); }

    private void inspectPage(Tab t) {
        WebView web=t.web;
        if (web==null || !PreviewPolicy.eligible(restricted(),t.committed,t.url,web.getUrl())
            || skipHistory.contains(LibraryData.site(t.url))) return;
        int generation=++t.generation;
        // No bridge, page text or form values. Media reports playback only.
        web.evaluateJavascript("(()=>{const a=[...document.querySelectorAll('audio,video')].some(m=>!m.paused&&!m.muted&&m.volume>0);"+
            "const risk=document.querySelector('input,textarea,form,iframe,object,embed,[contenteditable],canvas')||"+
            "/sign ?in|log ?in|password|payment|banking|checkout|account/i.test(document.title);"+
            "return risk?0:(document.querySelector('video')?(a?3:2):(a?4:1))})()", result -> {
            if (generation!=t.generation || web!=t.web || !t.url.equals(web.getUrl()) || restricted()) return;
            t.audio="3".equals(result)||"4".equals(result);
            t.sensitive=!("1".equals(result)||"4".equals(result)||"2".equals(result)||"3".equals(result));
            if(masked(t) || "2".equals(result) || "3".equals(result))previews.remove(t);
            if ((!savingEnergy() || openingGrid || overview!=null) && !masked(t) && ("1".equals(result)||"4".equals(result)) && current==t &&
                web.isShown() && web.getWidth()>0 && web.getHeight()>0 && web.getProgress()==100) {
                web.postOnAnimation(()->{
                    if(t==current && web==t.web && generation==t.generation && !masked(t))
                        captureFrame(t,web,generation);
                });
            }
            renderStrip();
            if (overview!=null) overview.refresh();
        });
    }

    // Copy a composited frame asynchronously. Never force WebView to render
    // into a software canvas inside its own JavaScript result callback.
    private void captureFrame(Tab tab,WebView web,int generation){
        if(floating!=null || !resumed || curtain!=null || !web.hasWindowFocus() || !web.isAttachedToWindow() || input.hasFocus()
            || matches.isShown() || overview!=null || android.os.Build.VERSION.SDK_INT<33)return;
        int[] location=new int[2];
        web.getLocationInWindow(location);
        int width=web.getWidth(),height=web.getHeight(),scroll=web.getScrollY();
        if(width<1 || height<1)return;
        int srcHeight=Math.min(height,width*336/256);
        android.graphics.Rect rect=new android.graphics.Rect(location[0],location[1],
            location[0]+width,location[1]+srcHeight);
        android.graphics.Bitmap bitmap=android.graphics.Bitmap.createBitmap(256,
            Math.max(1,srcHeight*256/width),android.graphics.Bitmap.Config.ARGB_8888);
        try{
            android.view.PixelCopy.request(getWindow(),rect,bitmap,result->{
                if(floating!=null || result!=android.view.PixelCopy.SUCCESS || tab!=current || web!=tab.web ||
                   generation!=tab.generation || masked(tab) || !tab.url.equals(web.getUrl()) ||
                   !web.isShown() || web.getScrollY()!=scroll || width!=web.getWidth() ||
                   height!=web.getHeight() || matches.isShown() || input.hasFocus() || !resumed)return;
                int min=255,max=0;
                for(int x=3;x<bitmap.getWidth();x+=7)for(int y=3;y<bitmap.getHeight();y+=7){
                    int value=Color.green(bitmap.getPixel(x,y));
                    min=Math.min(min,value);max=Math.max(max,value);
                }
                if(max-min>12){
                    previews.put(tab,bitmap);
                    if(overview!=null)overview.refresh();
                }
            },new android.os.Handler(android.os.Looper.getMainLooper()));
        }catch(IllegalArgumentException unavailable){
            previews.remove(tab);
        }
    }

    private void listTabs() { openGrid(null); }
    private void openGrid(Tab initial) {
        if (overview!=null || clearing || openingGrid) return;
        Tab selected=current;
        if(selected.web!=null && !masked(selected) && selected.committed && android.os.Build.VERSION.SDK_INT>=33){
            // PixelCopy needs the window focus that the dialog is about to take.
            // Discard the old frame even if the renderer does not answer.
            openingGrid=true;
            previews.remove(selected);
            selected.sensitive=true;
            inspectPage(selected);
            root.postDelayed(()->{
                openingGrid=false;
                if(!clearing && selected==current && resumed && !isFinishing() &&
                    !isDestroyed() && overview==null)showGrid(initial);
            },48);
            return;
        }
        inspectPage(selected);
        showGrid(initial);
    }
    private boolean openingGrid;
    private void showGrid(Tab initial){
        overview=new Overview(initial);
        overview.show();
        overview.getWindow().setLayout(MATCH,MATCH);
    }

    private final class Overview extends android.app.Dialog {
        final boolean dark=(getResources().getConfiguration().uiMode & 48)==32 || temporary;
        final int bg=dark?0xff151619:0xfffafafa, fg=dark?0xfff6f6f8:0xff17181b;
        final int soft=dark?0xff292b30:0xffeaeaec, muted=dark?0xffc4c6cc:0xff57595e;
        final int accent=temporary?0xffd3bdff:dark?0xffffacbd:0xff9c213d;
        final EditText filter=new EditText(MainActivity.this);
        final ScrollView scroll=new ScrollView(MainActivity.this);
        final LinearLayout grid=row(true), tools=row(false);
        final Set<Tab> picked=new HashSet<>();
        final TextView heading=label("",18);
        final TextView undo=label("Undo close",15);
        boolean selecting,recentMode;
        Tab dragged;
        Overview(Tab initial) {
            super(MainActivity.this, android.R.style.Theme_Material_Light_NoActionBar);
            if (initial!=null) { selecting=true; picked.add(initial); }
            android.view.Window window=getWindow();
            if (restricted() || android.os.Build.VERSION.SDK_INT<33) window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);
            window.setStatusBarColor(bg); window.setNavigationBarColor(bg);
            if (!dark) window.getDecorView().setSystemUiVisibility(0x2010);
            window.setSoftInputMode(16|2);
            LinearLayout body=row(true), head=row(false);
            body.setBackgroundColor(bg);
            body.setPadding(dp(12),dp(8),dp(12),dp(6));
            ImageButton plus=icon(R.drawable.add,"New tab",v->{dismiss();addTab();});
            plus.setBackground(surface(fg,16)); plus.setColorFilter(bg);
            head.addView(plus,dp(48),dp(48));
            heading.setTextColor(fg); heading.setLetterSpacing(-.02f);
            head.addView(heading,new LinearLayout.LayoutParams(0,WRAP,1));
            ImageButton done=icon(R.drawable.close,"Dismiss Tabs",v->dismiss());
            done.setColorFilter(fg);head.addView(done,dp(48),dp(48));
            body.addView(head,MATCH,WRAP);
            filter.setSingleLine();filter.setTypeface(inter);filter.setTextSize(16);filter.setTextColor(fg);
            filter.setHint("Search your tabs");filter.setContentDescription("Search tabs");
            filter.setHintTextColor(muted);filter.setBackground(surface(soft,28));
            filter.setCompoundDrawablesWithIntrinsicBounds(R.drawable.search,0,0,0);
            filter.setCompoundDrawableTintList(android.content.res.ColorStateList.valueOf(muted));
            filter.setCompoundDrawablePadding(dp(10));filter.setPadding(dp(18),0,dp(12),0);
            filter.setSaveEnabled(false);filter.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
            filter.setImeOptions(EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING|EditorInfo.IME_ACTION_DONE);
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(MATCH,dp(48));
            lp.setMargins(dp(4),dp(12),dp(4),dp(8));body.addView(filter,lp);
            scroll.addView(grid,MATCH,WRAP);
            body.addView(scroll,new LinearLayout.LayoutParams(MATCH,0,1));
            undo.setBackground(surface(fg,20));undo.setTextColor(bg);undo.setVisibility(View.GONE);
            body.addView(undo,MATCH,dp(48));body.addView(tools,MATCH,WRAP);
            window.setWindowAnimations(0);
            window.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(bg));
            setContentView(body);
            if(animateTabs()){
                grid.setAlpha(0f);
                grid.setTranslationY(dp(16));
                grid.setScaleX(.94f);grid.setScaleY(.94f);
                head.setTranslationY(-dp(10));
                android.view.animation.PathInterpolator ease=new android.view.animation.PathInterpolator(.2f,.78f,.2f,1f);
                setOnShowListener(dialog->{
                    sampleMotion();
                    grid.setPivotY(0f);
                    grid.animate().alpha(1f).translationY(0).scaleX(1f).scaleY(1f)
                        .setInterpolator(ease).setDuration(motion(225)).start();
                    head.animate().translationY(0).setInterpolator(ease).setDuration(motion(180)).start();
                });
            }
            setOnDismissListener(d->{if(overview==this) overview=null;});
            filter.addTextChangedListener(new android.text.TextWatcher() {
                public void beforeTextChanged(CharSequence s,int a,int b,int c){}
                public void onTextChanged(CharSequence s,int a,int b,int c){}
                public void afterTextChanged(android.text.Editable s){refresh();scroll.scrollTo(0,0);}
            });
            refresh();
            scroll.post(()->{View active=grid.findViewWithTag(current);
                if(active!=null) active.requestRectangleOnScreen(new android.graphics.Rect(0,0,active.getWidth(),active.getHeight()),true);});
        }
        void action(String name,Runnable run) {
            TextView item=label(name,14);
            item.setTextColor(accent);item.setMinHeight(dp(48));item.setOnClickListener(v->run.run());
            tools.addView(item,new LinearLayout.LayoutParams(0,WRAP,1));
        }
        void closeOne(Tab t) {
            int at=tabs.indexOf(t);
            if(at<0)return;
            String url=t.url, group=t.group; boolean pin=t.pinned, last=tabs.size()==1;
            boolean allow=!masked(t);
            closeTab(t);
            if(isFinishing())return;
            undo.setVisibility(allow?View.VISIBLE:View.GONE);
            if(allow) undo.setOnClickListener(v->{
                if(tabs.size()>=Session.LIMIT && !last)return;
                Tab restored=new Tab();restored.url=url;restored.pinned=pin;restored.group=group;
                if(last && current.url.isEmpty())tabs.remove(current);
                tabs.add(Math.min(at,tabs.size()),restored);
                if(!url.isEmpty()){closed.removeFirstOccurrence(url);closedFrames.remove(url);}
                dismiss();select(restored);
            });
            refresh();
        }
        void refresh() {
            grid.removeAllViews();tools.removeAllViews();
            picked.retainAll(tabs);
            heading.setText(selecting?picked.size()+" selected":recentMode?"Recently closed":"Tabs  "+tabs.size());
            String q=filter.getText().toString();
            if(recentMode) {
                action("Open tabs",()->{recentMode=false;refresh();});
                for(String url:closed) {
                    if(!PreviewPolicy.ordinary(url)||!Session.matches("",Navigation.origin(url),q))continue;
                    TextView item=sheetText(Navigation.origin(url),16,fg);
                    item.setPadding(dp(16),0,0,0);
                    item.setOnClickListener(v->{if(tabs.size()<Session.LIMIT){closed.removeFirstOccurrence(url);
                        closed.push(url);dismiss();reopen();}else tip("Close a tab first");});
                    android.graphics.Bitmap thumb=restricted()?null:closedFrames.get(url);
                    if(thumb!=null){
                        android.graphics.drawable.BitmapDrawable image=new android.graphics.drawable.BitmapDrawable(getResources(),thumb);
                        image.setBounds(0,0,dp(56),dp(72));
                        item.setCompoundDrawables(image,null,null,null);
                        item.setCompoundDrawablePadding(dp(16));
                    }
                    grid.addView(item,MATCH,dp(thumb==null?56:90));
                }
            } else {
                if(selecting) {
                    action("Cancel",()->{selecting=false;picked.clear();refresh();});
                    action("Group",()->{if(picked.isEmpty())return;dismiss();
                        askName("New tab group",name->{for(Tab t:picked)t.group=name;orderTabs();});});
                    action("Close selected",()->{if(picked.isEmpty())return;
                        new AlertDialog.Builder(MainActivity.this).setMessage("Close "+picked.size()+" selected tabs?")
                            .setPositiveButton("Close",(d,i)->{dismiss();for(Tab t:new ArrayList<>(picked))closeTab(t);})
                            .setNegativeButton("Cancel",null).show();});
                } else {
                    action("Close current",()->{dismiss();closeTab();});
                    action("Select",()->{selecting=true;refresh();});
                    if(!restricted())action("Recent",()->{recentMode=true;refresh();});
                }
                int columns=getResources().getConfiguration().fontScale>1.5f?1:2;
                int shown=0;LinearLayout line=null;
                boolean islands=preferences.getBoolean("islands",false) && !restricted() && !selecting;
                java.util.function.Function<Tab,String> island=t->
                    t.pinned || !t.group.isEmpty() || masked(t)?"":LibraryData.site(t.url);
                java.util.List<Tab> arranged=islands?Motion.islands(tabs,island):tabs;
                String lastSite="";
                for(Tab tab:arranged) {
                    String title=masked(tab)?(temporary?"Private tab":"Hidden tab"):tab.caption();
                    String origin=masked(tab)?"":Navigation.origin(tab.url);
                    if(!Session.matches(title,origin,q))continue;
                    if(islands){
                        String site=island.apply(tab);
                        if(!site.equals(lastSite)){
                            if(shown%columns!=0)line.addView(new View(MainActivity.this),new LinearLayout.LayoutParams(0,1,1));
                            shown=0;
                            grid.addView(sheetText(site.isEmpty()?"Other tabs":site.substring(8),14,muted),MATCH,dp(36));
                        }
                        lastSite=site;
                    }
                    if(shown++%columns==0){line=row(false);grid.addView(line,MATCH,WRAP);}
                    LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,WRAP,1);
                    lp.setMargins(dp(5),dp(6),dp(5),dp(8));
                    line.addView(card(tab,title,origin),lp);
                }
                if(shown%columns!=0)line.addView(new View(MainActivity.this),new LinearLayout.LayoutParams(0,1,1));
            }
            if(grid.getChildCount()==0)grid.addView(sheetText(recentMode?"No recently closed tabs":"No matching tabs",16,muted),MATCH,dp(60));
        }
        View card(Tab tab,String title,String origin) {
            boolean active=tab==current, chosen=picked.contains(tab), hidden=masked(tab);
            int number=tabs.indexOf(tab)+1;
            int ink=chosen?Color.WHITE:active?bg:fg;
            LinearLayout card=row(true),head=row(false);
            card.setTag(tab);card.setSelected(selecting?chosen:active);
            GradientDrawable shell=surface(chosen?RED:active?fg:soft,23);
            if(active)shell.setStroke(dp(2),accent);
            card.setBackground(shell);card.setPadding(dp(4),dp(2),dp(4),dp(4));
            ImageView fav=new ImageView(MainActivity.this);
            if(!hidden && tab.favicon!=null)fav.setImageBitmap(tab.favicon);
            else {fav.setImageResource(hidden?R.drawable.protect:R.drawable.tabs);fav.setColorFilter(ink);}
            LinearLayout.LayoutParams size=new LinearLayout.LayoutParams(dp(18),dp(18));
            size.setMargins(dp(8),0,dp(6),0);head.addView(fav,size);
            LinearLayout words=row(true);
            TextView name=sheetText((chosen?"✓ ":"")+(!hidden&&tab.audio?"♫ ":"")+title,14,ink);
            name.setSingleLine();name.setEllipsize(android.text.TextUtils.TruncateAt.END);
            words.addView(name,MATCH,WRAP);
            if(!origin.isEmpty()){
                TextView host=sheetText(origin.substring(8),11,ink);
                host.setSingleLine();host.setEllipsize(android.text.TextUtils.TruncateAt.START);
                words.addView(host,MATCH,WRAP);
            }
            head.addView(words,new LinearLayout.LayoutParams(0,WRAP,1));
            if(!selecting){
                ImageButton x=icon(R.drawable.close,"Close tab "+number,v->closeOne(tab));
                x.setColorFilter(ink);head.addView(x,dp(48),dp(48));
            }
            head.setMinimumHeight(dp(48));card.addView(head,MATCH,WRAP);
            FrameLayout frame=new FrameLayout(MainActivity.this);
            frame.setBackground(surface(bg,19));frame.setClipToOutline(true);
            android.graphics.Bitmap b=hidden?null:previews.get(tab);
            if(b!=null) {
                ImageView image=new ImageView(MainActivity.this);image.setImageBitmap(b);
                image.setScaleType(ImageView.ScaleType.FIT_START);frame.addView(image,MATCH,MATCH);
            } else if(!hidden && tab.url.isEmpty()){
                LinearLayout start=row(true);
                start.addView(sheetText("Reddy",21,fg),WRAP,dp(46));
                TextView field=sheetText("Search "+engine().label,11,fg);
                field.setBackground(surface(soft,18));
                field.setPadding(dp(12),0,dp(12),0);
                start.addView(field,WRAP,dp(32));
                LinearLayout icons=row(false);
                for(int icon:new int[]{R.drawable.star,R.drawable.history,R.drawable.download}){
                    ImageView badge=new ImageView(MainActivity.this);
                    badge.setImageResource(icon);badge.setColorFilter(muted);
                    badge.setPadding(dp(8),dp(8),dp(8),dp(8));
                    icons.addView(badge,dp(32),dp(32));
                }
                start.addView(icons,WRAP,dp(50));
                frame.addView(start,MATCH,MATCH);
            } else {
                LinearLayout tile=row(true);
                tile.setPadding(dp(10),0,dp(10),0);
                ImageView mark=new ImageView(MainActivity.this);
                if(!hidden && tab.favicon!=null)mark.setImageBitmap(tab.favicon);
                else {mark.setImageResource(hidden?R.drawable.protect:R.drawable.tabs);mark.setColorFilter(muted);}
                tile.addView(mark,dp(32),dp(32));
                TextView fallback=label(hidden?"Preview hidden":tab.sleeping?"Tap to wake":
                    tab.web==null?"Tap to load":tab.percent<100?"Loading…":title,13);
                fallback.setMaxLines(3);fallback.setEllipsize(android.text.TextUtils.TruncateAt.END);
                fallback.setPadding(0,dp(12),0,0);
                fallback.setTextColor(muted);tile.addView(fallback,MATCH,WRAP);
                frame.addView(tile,MATCH,MATCH);
            }
            card.addView(frame,MATCH,dp(185));
            card.setContentDescription((selecting?"Select tab ":"Switch to tab ")+number+", "+
                (hidden?title:origin.isEmpty()?"Start page":origin));
            card.setFocusable(true);
            card.setOnClickListener(v->{
                if(!tabs.contains(tab))return;
                if(selecting){if(!picked.add(tab))picked.remove(tab);refresh();}
                else {
                    if(animateTabs()){
                        v.animate().scaleX(1.035f).scaleY(1.035f).setDuration(motion(90)).withEndAction(()->{
                            if(isShowing() && tabs.contains(tab) && resumed && !clearing){dismiss();select(tab);}
                        }).start();
                    }else {dismiss();select(tab);}
                }
            });
            card.setOnLongClickListener(v->{dismiss();tabTools(tab);return true;});
            card.setOnTouchListener(new View.OnTouchListener(){
                float x,y; boolean swipe;
                public boolean onTouch(View v,android.view.MotionEvent e){
                    float dx=e.getRawX()-x,dy=e.getRawY()-y;
                    switch(e.getActionMasked()){
                    case 0: v.animate().cancel();x=e.getRawX()-v.getTranslationX();y=e.getRawY();swipe=false;break;
                    case 2:
                        if(!swipe && Math.abs(dx)>dp(14) && Math.abs(dx)>Math.abs(dy)){
                            swipe=true;v.cancelLongPress();v.getParent().requestDisallowInterceptTouchEvent(true);
                        }
                        if(swipe)v.setTranslationX(dx);
                        break;
                    case 1:case 3:
                        if(swipe && e.getActionMasked()==1 && Math.abs(dx)>v.getWidth()*.42f){
                            v.setPressed(false);closeOne(tab);return true;
                        }
                        if(animateTabs() && v.getTranslationX()!=0)
                            v.animate().translationX(0).setDuration(motion(185))
                                .setInterpolator(new android.view.animation.PathInterpolator(.18f,.82f,.22f,1f)).start();
                        else v.setTranslationX(0);
                        if(swipe){v.setPressed(false);return true;}
                    }
                    return swipe;
                }
            });
            fav.setContentDescription("Move tab "+number);
            fav.setOnLongClickListener(v->{
                dragged=tab;
                return card.startDragAndDrop(android.content.ClipData.newPlainText("Tab",""),
                    new View.DragShadowBuilder(fav),tab,View.DRAG_FLAG_OPAQUE);
            });
            card.setOnDragListener((v,e)->{
                if(dragged==null || e.getLocalState()!=dragged)return false;
                switch(e.getAction()){
                    case android.view.DragEvent.ACTION_DRAG_ENTERED:v.setAlpha(.65f);break;
                    case android.view.DragEvent.ACTION_DRAG_EXITED:
                    case android.view.DragEvent.ACTION_DRAG_ENDED:v.setAlpha(1);break;
                    case android.view.DragEvent.ACTION_DROP:
                        if(PreviewPolicy.move(tabs,dragged,tab)){remember();renderControls();refresh();}
                        break;
                }
                return true;
            });
            return card;
        }
    }

    private void goBack() {
        if(fullscreen!=null){leaveFullScreen();return;}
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
        filter.setTypeface(inter);filter.setTextSize(16);
        filter.setSingleLine();
        filter.setTextColor(TEXT);
        filter.setHintTextColor(GRAY);
        filter.setBackground(surface(0xffe9eaf0,16));
        filter.setPadding(dp(16),0,dp(12),0);
        filter.setSaveEnabled(false);
        filter.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        filter.setImeOptions(EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING | EditorInfo.IME_ACTION_DONE);
        sheet.body.addView(filter,1,new LinearLayout.LayoutParams(MATCH,dp(48)));
        TextView empty=sheetText(hint.equals("Search settings")?"No matching settings":"No matching addresses",15,GRAY);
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
                .setPositiveButton("Clear",(d,i) -> {recent.clear(); closed.clear();closedFrames.evictAll(); saveHistory(); history();}).show());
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

    private void transferDetails(long id,String summary,boolean completed,String retryUrl,String retryMime) {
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
        if(!restricted() && DownloadPolicy.extension(retryUrl,retryMime)!=null)
            details.setPositiveButton("Retry download",(d,i)->{
                if(portable() && current!=null && preferences.getStringSet("downloadIds",Collections.emptySet()).contains(key))
                    confirmDownload(current,current.web,retryUrl,retryMime,-1);
            });
        if(completed && !restricted() && android.os.Build.VERSION.SDK_INT>=29){
            String name=summary.split("\n",2)[0];
            String type=DownloadPolicy.retryMime(name);
            if(type!=null && (type.startsWith("image/") || type.startsWith("video/"))){
                ImageView preview=new ImageView(this);
                preview.setScaleType(ImageView.ScaleType.FIT_CENTER);
                preview.setAdjustViewBounds(true);
                preview.setMaxHeight(dp(210));
                preview.setContentDescription("File preview");
                details.setView(preview);
                android.os.CancellationSignal signal=new android.os.CancellationSignal();
                details.setOnDismissListener(d->signal.cancel());
                new Thread(()->{
                    try{
                        android.app.DownloadManager dm=getSystemService(android.app.DownloadManager.class);
                        android.net.Uri uri=dm.getUriForDownloadedFile(id);
                        if(uri==null || !"content".equals(uri.getScheme()) ||
                            !DownloadPolicy.canOpen(name,dm.getMimeTypeForDownloadedFile(id)))return;
                        android.graphics.Bitmap thumb=getContentResolver().loadThumbnail(uri,new android.util.Size(640,400),signal);
                        runOnUiThread(()->{
                            if(!signal.isCanceled() && portable() && resumed)preview.setImageBitmap(thumb);
                        });
                    }catch(java.io.IOException | RuntimeException unavailable){ /* File details remain usable. */ }
                },"ReddyThumbnail").start();
            }
        }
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
        if(temporary){tip("Download history is unavailable in Private");return;}
        Set<String> finishedIds=new HashSet<>();
        sheet.button("Clear history",false,()->new AlertDialog.Builder(this)
            .setTitle("Clear download history?")
            .setMessage("Remove completed and failed entries from this profile. Files and active transfers stay on your device.")
            .setNegativeButton("Cancel",(dialog,i)->downloads())
            .setPositiveButton("Clear",(dialog,i)->{
                Set<String> ids=new HashSet<>(preferences.getStringSet("downloadIds",Collections.emptySet()));
                ids.removeAll(finishedIds);
                preferences.edit().putStringSet("downloadIds",ids).apply();
                downloads();
            }).show());
        sheet.button("All device downloads",true,this::openDownloads);
        sheet.item("Loading downloads…",R.drawable.download,false,() -> {});
        sheet.present();
        android.os.Handler handler = new android.os.Handler(getMainLooper());
        Runnable poll = new Runnable() {
            final java.util.Map<Long,Long> previous=new java.util.HashMap<>();
            long sampledAt;
            public void run() {
                if (!sheet.isShowing() || isDestroyed() || isFinishing()) return;
                new Thread(() -> {
                    java.util.Map<Long,String> rows = new java.util.LinkedHashMap<>();
                    Set<Long> completed = new HashSet<>();
                    java.util.Map<Long,String> failed=new java.util.HashMap<>(), types=new java.util.HashMap<>();
                    boolean active = false;
                    long now=android.os.SystemClock.elapsedRealtime();
                    java.util.Map<Long,Integer> fractions=new java.util.HashMap<>();
                    android.app.DownloadManager dm = getSystemService(android.app.DownloadManager.class);
                    Set<String> ids = preferences.getStringSet("downloadIds",Collections.emptySet());
                    try (android.database.Cursor cursor = dm.query(new android.app.DownloadManager.Query())) {
                        if (cursor == null) throw new IllegalStateException();
                        int rowId = cursor.getColumnIndexOrThrow(android.app.DownloadManager.COLUMN_ID);
                        int title = cursor.getColumnIndexOrThrow(android.app.DownloadManager.COLUMN_TITLE);
                        int status = cursor.getColumnIndexOrThrow(android.app.DownloadManager.COLUMN_STATUS);
                        int done = cursor.getColumnIndexOrThrow(android.app.DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR);
                        int total = cursor.getColumnIndexOrThrow(android.app.DownloadManager.COLUMN_TOTAL_SIZE_BYTES);
                        while (cursor.moveToNext()) {
                            if (!ids.contains(Long.toString(cursor.getLong(rowId)))) continue;
                            String state;
                            switch (cursor.getInt(status)) {
                                case android.app.DownloadManager.STATUS_SUCCESSFUL: state="Complete"; completed.add(cursor.getLong(rowId)); break;
                                case android.app.DownloadManager.STATUS_FAILED:
                                    state="Failed · "+DownloadPolicy.reason(cursor.getInt(cursor.getColumnIndexOrThrow(android.app.DownloadManager.COLUMN_REASON)));
                                    long failure=cursor.getLong(rowId);
                                    failed.put(failure,cursor.getString(cursor.getColumnIndexOrThrow(android.app.DownloadManager.COLUMN_URI)));
                                    String filename=cursor.getString(title);
                                    String retryType=DownloadPolicy.retryMime(filename);
                                    if(retryType!=null)types.put(failure,retryType);
                                    break;
                                case android.app.DownloadManager.STATUS_PAUSED: state="Paused by Android"; active=true; break;
                                case android.app.DownloadManager.STATUS_PENDING: state="Queued"; active=true; break;
                                default: state="Downloading"; active=true;
                            }
                            int progress = LibraryData.progress(cursor.getLong(done),cursor.getLong(total));
                            String size = android.text.format.Formatter.formatFileSize(MainActivity.this,Math.max(0L,cursor.getLong(done)));
                            if (cursor.getLong(total)>0 && !completed.contains(cursor.getLong(rowId)))
                                size += " / "+android.text.format.Formatter.formatFileSize(MainActivity.this,cursor.getLong(total));
                            long id=cursor.getLong(rowId);
                            long bytes=cursor.getLong(done);
                            Long before=previous.put(id,bytes);
                            if("Downloading".equals(state)){
                                fractions.put(id,progress);
                                if(before!=null && now>sampledAt && bytes>before){
                                    long bps=(long)((bytes-before)*1000.0/(now-sampledAt));
                                    if(bps>0){
                                        size+=" · "+android.text.format.Formatter.formatFileSize(MainActivity.this,bps)+"/s";
                                        if(cursor.getLong(total)>bytes)
                                            size+=" · ~"+android.text.format.DateUtils.formatElapsedTime((cursor.getLong(total)-bytes)/bps);
                                    }
                                }
                            }
                            long updated=cursor.getLong(cursor.getColumnIndexOrThrow(android.app.DownloadManager.COLUMN_LAST_MODIFIED_TIMESTAMP));
                            String date=android.text.format.DateUtils.formatDateTime(MainActivity.this,updated,
                                android.text.format.DateUtils.FORMAT_SHOW_DATE|android.text.format.DateUtils.FORMAT_SHOW_TIME);
                            rows.put(id,cursor.getString(title)+"\n"+state+" · "+size+
                                (progress<0 || completed.contains(cursor.getLong(rowId)) ? "" : " · "+progress+"%")+"\n"+date);
                        }
                    } catch (RuntimeException unavailable) {
                        rows.clear();
                        rows.put(-1L,"Status unavailable. Check Files.");
                        active=false;
                    }
                    sampledAt=now;
                    final boolean again=active;
                    handler.post(() -> {
                        if (!sheet.isShowing() || isDestroyed() || isFinishing()) return;
                        int offset=sheet.scroll.getScrollY();
                        sheet.list.removeAllViews();
                        finishedIds.clear();
                        for(long id:completed)finishedIds.add(Long.toString(id));
                        for(long id:failed.keySet())finishedIds.add(Long.toString(id));
                        if (rows.isEmpty()) sheet.item("No downloads yet",R.drawable.download,false,() -> {});
                        for(String group:new String[]{"In progress","Completed","Failed"}){
                          boolean heading=false;
                          int displayed=0;
                          for (java.util.Map.Entry<Long,String> row : rows.entrySet()) {
                            long id = row.getKey();
                            String section=completed.contains(id)?"Completed":failed.containsKey(id)?"Failed":"In progress";
                            if(!group.equals(section))continue;
                            if(++displayed>100)break;
                            if(!heading && id>=0){sheet.group(group);heading=true;}
                            sheet.item(row.getValue(),R.drawable.download,true,() -> {
                                if (id<0) openDownloads();
                                else transferDetails(id,row.getValue(),completed.contains(id),failed.get(id),types.get(id));
                            });
                            if(fractions.containsKey(id)){
                                ProgressBar bar=new ProgressBar(MainActivity.this,null,android.R.attr.progressBarStyleHorizontal);
                                int fraction=fractions.get(id);
                                bar.setIndeterminate(fraction<0);
                                if(fraction>=0)bar.setProgress(fraction);
                                bar.setContentDescription(fraction<0?"Downloading":fraction+" percent");
                                sheet.list.addView(bar,MATCH,dp(6));
                            }
                          }
                        }
                        sheet.scroll.post(()->sheet.scroll.scrollTo(0,offset));
                        if (again) handler.postDelayed(this,1800);
                    });
                },"ReddyTransfers").start();
            }
        };
        sheet.setOnDismissListener(d -> handler.removeCallbacks(poll));
        poll.run();
    }

    private void moveBy(Tab t,int delta) {
        int index=tabs.indexOf(t)+delta;
        if(index>=0 && index<tabs.size() && PreviewPolicy.move(tabs,t,tabs.get(index))) {
            remember();renderControls();listTabs();
        }
    }
    private void orderTabs() {
        tabs.sort((a,b) -> Session.compareTabs(a.pinned,a.group,b.pinned,b.group));
        remember();
        renderControls();
    }

    private void tabTools(Tab target) {
        if (!tabs.contains(target)) return;
        Sheet sheet = new Sheet("Organize tab");
        sheet.item("Select multiple tabs",R.drawable.check,true,()->openGrid(target));
        sheet.item("Move earlier",R.drawable.back,tabs.indexOf(target)>0,()->moveBy(target,-1));
        sheet.item("Move later",R.drawable.forward,tabs.indexOf(target)+1<tabs.size(),()->moveBy(target,1));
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
        sheet.item("Cookies and storage",R.drawable.protect,true,this::cookiePanel);
        sheet.item("End in background · "+(closeOnBackground ? "On":"Off"),R.drawable.tabs,true,() -> {
            closeOnBackground=!closeOnBackground;
            privateInfo();
        });
        sheet.item("End after 5 minutes away · "+(expireAway?"On":"Off"),R.drawable.tabs,!closeOnBackground,()->{
            expireAway=!expireAway;privateInfo();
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
        if(!host.isEmpty()){
            Tab target=current;
            Switch ads=new Switch(this);
            ads.setText("Ad blocker");
            ads.setTextColor(TEXT);ads.setTextSize(17);ads.setTypeface(inter);
            ads.setChecked(protection.adsEnabled(host));
            ads.setEnabled(!paused);
            ads.setContentDescription("Ad blocker for "+host);
            ads.setBackground(surface(Color.WHITE,18));
            ads.setPadding(dp(16),dp(10),dp(16),dp(10));
            ads.setMinHeight(dp(58));
            ads.setOnCheckedChangeListener((button,on)->{
                sheet.dismiss();
                if(target!=current || !host.equals(Protection.host(target.url)) || protection.paused(host)){
                    tip("Page changed. Open Protection again.");return;
                }
                protection.setAds(host,on);
                for(Tab t:tabs)if(host.equals(Protection.host(t.url)))decorate(t);
                renderControls();
                if(target.web!=null && !target.edited && !target.capture && !target.transfer){
                    target.web.reload();
                    tip(on?"Ad blocker on · Reloading":"Ad blocker off · Reloading");
                }else tip("Ad preference changed. Reload when ready.");
            });
            sheet.list.addView(ads,MATCH,WRAP);
            TextView detail=sheetText(host+" · "+(paused?"Resume protection to change this setting":
                "This session only. Reloads this page. Tracker settings stay the same."),13,GRAY);
            detail.setPadding(dp(10),dp(7),dp(10),0);
            sheet.list.addView(detail,MATCH,WRAP);
        }
        if(SiteFilters.youtube(host) && !restricted() && current.web!=null){
            WebView page=current.web;
            TextView timing=sheetText("Video timing · Waiting for playback",13,GRAY);
            timing.setPadding(dp(10),dp(8),dp(10),dp(2));
            sheet.list.addView(timing,MATCH,WRAP);
            page.evaluateJavascript("window[Symbol.for('reddy.video.timing.v1')]?.()",raw->{
                if(current==null || current.web!=page || raw==null || raw.length()>72 || restricted())return;
                try{
                    org.json.JSONArray m=new org.json.JSONArray(raw);
                    int total=m.getInt(0),play=m.getInt(1),waits=m.getInt(2);
                    if(total<0 || waits<0 || play>total)return;
                    timing.setText((m.getInt(3)==1?"Video start":"Still loading")+" · "+total+" ms"+
                        (play<0?"":"\nPlay to playing · "+play+" ms")+"\nBuffering events · "+waits);
                }catch(org.json.JSONException unavailable){ /* No media events observed. */ }
            });
        }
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
                for(Tab t:tabs)decorate(t);
                renderControls();
                tip("Applies to new requests in this window. Reload to update the page.");
            });
            if(sitesAvailable()){
                String address=current.url;
                Switch route=new Switch(this);
                route.setText("Open in Reddy Sites");route.setTypeface(inter);route.setTextColor(TEXT);
                route.setChecked(siteRoutes.selected(address));route.setMinHeight(dp(52));
                route.setPadding(dp(14),0,dp(14),0);route.setBackground(surface(Color.WHITE,16));
                route.setOnCheckedChangeListener((v,on)->{
                    sheet.dismiss();
                    if(on)confirmSite(address,true);
                    else siteRoutes.remove(host);
                });
                sheet.list.addView(route,MATCH,WRAP);
            }
            sheet.item("Site controls",R.drawable.settings,true,this::siteControls);
        }
        sheet.item("Protection · "+filterName(),R.drawable.protect,true,this::filterMode);
        if(current.web!=null)sheet.item("Reload page",R.drawable.refresh,true,()->{if(current.web!=null)current.web.reload();});
        sheet.group("Connection");
        sheet.item("VPN and network",R.drawable.info,true,this::networkPanel);
        sheet.item("1.1.1.1 with WARP",R.drawable.protect,true,() -> NetworkTools.warp(this));
        sheet.item("Filter list credits",R.drawable.info,true,()->new AlertDialog.Builder(this)
            .setTitle("Filter list credits").setMessage(readRaw(R.raw.rule_credits))
            .setPositiveButton("OK",null).show());
        sheet.present();
    }

    private TextView networkRow(Sheet sheet,String text){
        TextView row=sheetText(text,15,TEXT);
        row.setLineSpacing(dp(4),1);
        row.setPadding(dp(16),dp(13),dp(16),dp(13));
        row.setBackground(surface(Color.WHITE,17));
        sheet.list.addView(row,MATCH,WRAP);
        return row;
    }

    private void networkPanel(){
        Sheet sheet=new Sheet("VPN and network");
        TextView status=networkRow(sheet,"Checking Android network…");
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        sheet.group("Default routes and DNS");
        TextView details=networkRow(sheet,"Unknown");
        final long[] baseline={-1,-1};
        TextView meter=networkRow(sheet,"Measure app traffic · All profiles");
        if(restricted())meter.setVisibility(View.GONE);
        else meter.setOnClickListener(v->new AlertDialog.Builder(this,android.R.style.Theme_Material_Light_Dialog_Alert)
            .setTitle("Measure app traffic?")
            .setMessage("Android combines all Reddy profiles, including Private. These totals cover this app only and are discarded when the panel closes.")
            .setNegativeButton("Cancel",null)
            .setPositiveButton("Measure",(dialog,which)->{
                if(!sheet.isShowing() || restricted())return;
                int uid=android.os.Process.myUid();
                baseline[0]=android.net.TrafficStats.getUidRxBytes(uid);
                baseline[1]=android.net.TrafficStats.getUidTxBytes(uid);
                meter.setText(baseline[0]<0 || baseline[1]<0?"Traffic unavailable":"Measuring all profiles…");
            }).show());
        if(!restricted() && profile==Profile.PERSONAL)
            sheet.item("Selected sites",R.drawable.protect,true,this::selectedSites);
        sheet.group("VPN apps");
        sheet.item("Android VPN settings",R.drawable.settings,true,()->NetworkTools.settings(this));
        sheet.item("WireGuard",R.drawable.protect,true,()->NetworkTools.wireGuard(this));
        sheet.item("1.1.1.1 with WARP",R.drawable.protect,true,()->NetworkTools.warp(this));
        if(android.os.Build.VERSION.SDK_INT>=28){
            sheet.item("Private DNS settings",R.drawable.settings,true,()->{
                try {startActivity(new android.content.Intent("android.settings.PRIVATE_DNS_SETTINGS"));}
                catch(android.content.ActivityNotFoundException | SecurityException unavailable){
                    try {startActivity(new android.content.Intent(android.provider.Settings.ACTION_WIRELESS_SETTINGS));}
                    catch(android.content.ActivityNotFoundException | SecurityException ignored){tip("Search Android Settings for Private DNS");}
                }
            });
            networkRow(sheet,"System-wide Private DNS · Choose provider hostname in Android Settings. Cloudflare · one.one.one.one   Google · dns.google   Quad9 · dns.quad9.net   Or use your own hostname.");
        }
        sheet.group("What this check covers");
        networkRow(sheet,"Android reports the network used by Reddy. Routes do not prove traffic or DNS coverage. App totals are shared across profiles, including Private. They are not VPN usage.\n\nReddy VPN is not connected. No gateway is configured. Endpoint health and latency are unknown.");
        Runnable refresh=new Runnable(){
            String previous;
            long observed;
            public void run(){
                if(!sheet.isShowing() || isFinishing() || isDestroyed())return;
                if(resumed){
                    NetworkTools.Reading info=NetworkTools.read(MainActivity.this);
                    long now=android.os.SystemClock.elapsedRealtime();
                    if(!info.status.equals(previous)){
                        observed=now;previous=info.status;
                        status.setText(info.status);
                    }
                    details.setText(info.routes+"\n"+info.dns+"\nStatus observed · "+(now-observed)/1000+" s");
                    if(baseline[0]>=0 && baseline[1]>=0 && !restricted())
                        meter.setText("All profiles · Tap to reset\n"+NetworkTools.appTraffic(MainActivity.this,baseline[0],baseline[1]));
                }
                status.postDelayed(this,2000);
            }
        };
        sheet.setOnDismissListener(dialog->status.removeCallbacks(refresh));
        sheet.present();
        refresh.run();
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
                purgePreviews();closed.clear();renderStrip();
                if (locked && android.os.Build.VERSION.SDK_INT>=33) getWindow().clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);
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
        if(!restricted())sheet.item("Site text zoom · "+zoomFor(origin)+"%",R.drawable.text,true,()->{
            String key="zoom."+origin;
            String[] labels=new String[SIZES.length+1];
            labels[0]="Use browser default";
            for(int i=0;i<SIZES.length;i++)labels[i+1]=SIZES[i]+"%";
            choices("Text zoom · "+origin,labels,preferences.contains(key)?1+java.util.Arrays.binarySearch(SIZES,zoomFor(origin)):0,i->{
                if(i==0)preferences.edit().remove(key).apply();
                else preferences.edit().putInt(key,SIZES[i-1]).apply();
                for(Tab t:tabs)if(t.web!=null && origin.equals(LibraryData.site(t.url)))t.web.getSettings().setTextZoom(zoomFor(origin));
            });
        });
        sheet.group("PERMISSIONS");
        for (String rule : new String[]{temporary?"Camera and microphone blocked":"Camera and microphone · Ask or block","Location blocked",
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
                else {
                    skipHistory.add(origin);
                    LibraryData.forget(closed,origin);closedFrames.evictAll();
                    for(Tab t:tabs) if(origin.equals(LibraryData.site(t.url))) invalidatePage(t);
                    renderStrip();
                }
                tip(skip ? "History resumed" : "New visits and closed tabs skipped until profile closes. Tab backups still apply.");
            });
            sheet.item("Forget visits",R.drawable.clear,true,() ->
                new AlertDialog.Builder(this,android.R.style.Theme_Material_Light_Dialog_Alert)
                    .setTitle("Forget visits to "+origin+"?")
                    .setMessage("Remove this origin from recent history and recently closed tabs. Open tabs, Back lists, backups, cookies, site storage and bookmarks stay.")
                    .setNegativeButton("Cancel",null).setPositiveButton("Forget",(d,i) -> {
                        LibraryData.forget(recent,origin);
                        LibraryData.forget(closed,origin);closedFrames.evictAll();
                        saveHistory();
                        tip("Visits removed");
                    }).show());
            sheet.item("Clear all profile site data",R.drawable.clear,!clearing,this::clearSites);
        }
        if(!temporary){
            permissionRow(sheet,origin,"camera","Camera");
            permissionRow(sheet,origin,"mic","Microphone");
            if(current.capture)sheet.item("End device access and close tab",R.drawable.close,true,()->closeTab(current));
            permissionRow(sheet,origin,"images","Network images");
            permissionRow(sheet,origin,"fill","Autofill");
            permissionRow(sheet,origin,"download","Downloads");
        }
        sheet.item("Cookies and storage",R.drawable.protect,true,this::cookiePanel);
        sheet.present();
    }

    private void clearSites() {
        if (clearing) return;
        new AlertDialog.Builder(this,android.R.style.Theme_Material_Light_Dialog_Alert).setTitle("Clear site data?")
            .setMessage("Close all "+profile.label+" tabs and clear this profile’s tab backup, recent history, cookies, web storage and cache. Bookmarks stay on this device.")
            .setNegativeButton("Cancel",null).setPositiveButton("Clear",(d,i) -> {
                clearing = true;
                closed.clear();closedFrames.evictAll();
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
    private boolean backgroundPlay;
    private boolean playingVideo;
    private View fullscreen;
    private WebChromeClient.CustomViewCallback exitVideo;
    private String css;
    private String playerFilter, timingScript, pageGuard;
    private String readRaw(int resource) {
        try(java.util.Scanner scanner=new java.util.Scanner(getResources().openRawResource(resource),"UTF-8")){
            return scanner.useDelimiter("\\A").next();
        }
    }
    private void applyPlayerFilter(WebView web,String url){
        String host=Protection.host(url);
        if(host.isEmpty())return;
        boolean enabled=protection.adsEnabled(host);
        boolean strict=protection.enabled(Protection.STRICT) && !protection.paused(host);
        if(pageGuard==null)pageGuard=readRaw(R.raw.page_guard);
        web.evaluateJavascript("("+pageGuard+")("+org.json.JSONObject.quote(host)+","+enabled+","+strict+")",null);
        if(!SiteFilters.youtube(host))return;
        if(playerFilter==null)playerFilter=readRaw(R.raw.player_filter);
        if(!restricted()){
            if(timingScript==null)timingScript=readRaw(R.raw.video_timing);
            web.evaluateJavascript(timingScript,null);
        }
        web.evaluateJavascript("("+playerFilter+")("+enabled+","+org.json.JSONObject.quote(host)+")",null);
    }
    private String saveMediaScript;
    private void syncSaveMedia(Tab tab) {syncSaveMedia(tab,false);}
    private void syncSaveMedia(Tab tab,boolean manual) {
        if(tab==null || tab.web==null || tab.url==null || !tab.url.startsWith("https://")
            || !tab.url.equals(tab.web.getUrl()))return;
        String site=Protection.host(tab.url);
        boolean show=!restricted() && !site.isEmpty() && fullscreen==null && !isInPictureInPictureMode()
                && (manual || (preferences.getBoolean("mediaSave",true) && preferences.getBoolean("mediaSave."+site,true)));
        if(show){
            if(saveMediaScript==null)saveMediaScript=readRaw(R.raw.media_save);
            tab.web.evaluateJavascript(saveMediaScript+"(true,"+manual+",true)",null);
        }else tab.web.evaluateJavascript("window[Symbol.for('reddy.save.media.1')]?.(false)",null);
    }
    private void decorate(Tab tab){
        WebView web=tab.web;
        if(web==null || !tab.url.equals(web.getUrl()))return;
        applyPlayerFilter(web,tab.url);
        if(!tab.committed)return;
        boolean enabled=protection.cosmeticsEnabled(Protection.host(tab.url));
        if(enabled && css==null)css=readRaw(R.raw.site_style);
        String style=enabled?css:"";
        web.evaluateJavascript("(()=>{const id='reddy-local-filter';let s=document.querySelector('style#'+id);"+
            "const c="+org.json.JSONObject.quote(style)+";if(s&&s.textContent===c)return;"+
            "if(s)s.remove();if(!c||!document.head)return;"+
            "s=document.createElement('style');s.id=id;s.textContent=c;document.head.append(s)})()",null);
    }
    private void setFilters(int flags){
        protection.options=flags;
        if(homeStatus!=null)homeStatus.setText("Protection  ·  "+filterName());
        if(!temporary)preferences.edit().putInt("filters",flags).apply();
        for(Tab t:tabs)decorate(t);
    }
    private String filterName(){
        return protection.options==Protection.STANDARD?"Standard":protection.options==Protection.ALL?"Strict":"Custom";
    }
    private void filterMode(){
        Sheet sheet=new Sheet("Privacy and security");
        sheet.item("Standard",R.drawable.protect,true,()->setFilters(Protection.STANDARD));
        sheet.item("Strict",R.drawable.protect,true,()->setFilters(Protection.ALL));
        sheet.group("Custom");
        String[] labels={"Ad requests","Trackers","Hide ad placements","Strict tracking and fingerprint controls"};
        for(int i=0;i<labels.length;i++){
            int bit=1<<i;
            sheet.item(labels[i]+(protection.enabled(bit)?" · On":" · Off"),R.drawable.check,true,()->{
                setFilters(protection.options^bit);filterMode();
            });
        }
        sheet.list.addView(sheetText("Strict limits canvas exports, GPU identification and direct WebRTC connections. Some calls and editors may need a site exception. Reload after changing network rules.",14,GRAY),MATCH,WRAP);
        if(current.web!=null)sheet.button("Reload",true,()->{if(current.web!=null)current.web.reload();});
        sheet.present();
    }
    private void mediaSetting(){
        backgroundPlay=!backgroundPlay;
        preferences.edit().putBoolean("backgroundPlay",backgroundPlay).apply();
        if(!backgroundPlay)playingVideo=false;
        scheduleMedia();
        tip(backgroundPlay?"Background playback on for supported sites":"Background playback off");
    }
    private final Runnable mediaCheck=new Runnable(){
        @Override public void run(){
            if(!resumed || !backgroundPlay || restricted() || current==null)return;
            Tab tab=current;
            WebView web=tab.web;
            if(web==null)return;
            int version=selectionVersion;
            // Avoid resending the full player helper on every sample. Reinstall
            // only when a new document has no helper of its own.
            String url=tab.url;
            android.webkit.ValueCallback<String> sample=value->{
                if(!resumed || current!=tab || tab.web!=web || version!=selectionVersion ||
                   !backgroundPlay || restricted() || !url.equals(tab.url))return;
                playingVideo=videoSample(value);
                tab.audio=playingVideo||"1".equals(value);
            };
            web.evaluateJavascript("(f=>typeof f==='function'?f('sample'):-1)(window[Symbol.for('reddy.video.pip.v1')])",value->{
                if(!"-1".equals(value)) { sample.onReceiveValue(value); return; }
                if(resumed && current==tab && tab.web==web && version==selectionVersion &&
                   backgroundPlay && !restricted() && url.equals(tab.url))
                    web.evaluateJavascript(pipCommand("sample"),sample);
            });
            // Keep live media samples fresh for Home, back off on quiet pages.
            root.postDelayed(this,tab.audio ? 1250 : savingEnergy() ? 3000 : 2000);
        }
    };
    private void scheduleMedia(){
        if(root==null)return;
        root.removeCallbacks(mediaCheck);
        if(resumed && backgroundPlay && !restricted() && current!=null && current.web!=null)
            root.post(mediaCheck);
    }
    private void leaveFullScreen(){
        if(fullscreen==null)return;
        ((ViewGroup)fullscreen.getParent()).removeView(fullscreen);
        fullscreen=null;
        WebChromeClient.CustomViewCallback cb=exitVideo;
        exitVideo=null;
        content.setVisibility(View.VISIBLE);
        if(cb!=null)cb.onCustomViewHidden();
        syncSaveMedia(current);
    }
    private String pipScript;
    private Tab floating;
    private FrameLayout player;
    private void unfloat(){
        if(floating==null)return;
        WebView w=floating.web;
        floating=null;
        player.removeAllViews();
        viewport.removeView(player);
        player=null;
        if(w!=null){
            w.setVisibility(View.INVISIBLE);
            content.addView(w,MATCH,MATCH);
            w.evaluateJavascript("(f=>typeof f==='function'&&f(false))(window[Symbol.for('reddy.video.pip.v1')])",null);
        }
    }
    private void floatVideo(){
        Tab source=current;
        WebView web=source.web;
        String url=source.url;
        if(!portable() || web==null || fullscreen!=null || source.capture || pipWeb!=null || floating!=null)return;
        web.evaluateJavascript(pipCommand("sample"),value->{
            if(!portable() || !resumed || source!=current || web!=source.web || !url.equals(source.url)
                || web.getParent()!=content || source.capture || fullscreen!=null || pipWeb!=null || floating!=null)return;
            if(!videoSample(value)){tip("Start a supported video first");return;}
            Tab other=null;
            for(Tab t:tabs)if(t!=source && !t.capture){other=t;break;}
            if(other==null && tabs.size()>=Session.LIMIT){tip("Open another available tab first");return;}
            floating=source;
            player=new FrameLayout(this);
            player.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
            player.setBackgroundColor(INK);
            player.setElevation(dp(4));
            int width=Math.min(dp(260),viewport.getWidth()*2/3);
            int height=width*9/16;
            content.removeView(web);
            player.addView(web,width,height);
            web.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            // The page receives no touches while another address is displayed.
            TextView back=label("↗  "+Protection.host(url),13);
            back.setSingleLine();back.setEllipsize(android.text.TextUtils.TruncateAt.END);
            back.setTextColor(Color.WHITE);back.setGravity(Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL);
            back.setPadding(dp(8),0,dp(8),dp(10));
            back.setOnClickListener(v->{if(floating==source)select(source);});
            player.addView(back,MATCH,MATCH);
            FrameLayout.LayoutParams p=new FrameLayout.LayoutParams(width,height+dp(40),Gravity.END|Gravity.BOTTOM);
            p.setMargins(dp(8),dp(8),dp(8),dp(8));
            viewport.addView(player,p);
            web.evaluateJavascript(pipCommand("enter"),null);
            if(other==null)addTab();else select(other);
        });
    }
    private WebView pipWeb;
    private int pipGeneration;
    private int pipRatio=1778;
    private String pipAction;
    private String pipCommand(String action){
        if(pipScript==null)pipScript=readRaw(R.raw.video_pip);
        String key="window[Symbol.for('reddy.video.pip.v1')]";
        return "(typeof "+key+"==='function'?"+key+":("+pipScript+"))('"+action+"')";
    }
    private boolean livePip(){
        return pipWeb!=null && current!=null && current.web==pipWeb && !restricted()
            && isInPictureInPictureMode() && !isFinishing() && !isDestroyed();
    }
    private final android.content.BroadcastReceiver pipControls=new android.content.BroadcastReceiver(){
        @Override public void onReceive(android.content.Context context,android.content.Intent intent){
            if(!livePip() || pipAction==null || !pipAction.equals(intent.getAction()))return;
            ++pipGeneration; // A user action cancels any pending recovery.
            pipWeb.evaluateJavascript(pipCommand(intent.getBooleanExtra("play",false)?"play":"pause"),null);
        }
    };
    private android.app.RemoteAction pipButton(boolean play){
        String label=play?"Play":"Pause";
        android.content.Intent intent=new android.content.Intent(pipAction)
            .setPackage(getPackageName()).putExtra("play",play);
        android.app.PendingIntent action=android.app.PendingIntent.getBroadcast(this,play?1:2,
            intent,android.app.PendingIntent.FLAG_IMMUTABLE|android.app.PendingIntent.FLAG_UPDATE_CURRENT);
        return new android.app.RemoteAction(android.graphics.drawable.Icon.createWithResource(this,
            play?R.drawable.pip_play:R.drawable.pip_pause),label,label,action);
    }
    private void endPipLayout(){
        ++pipGeneration;
        if(pipAction!=null){unregisterReceiver(pipControls);pipAction=null;}
        WebView web=pipWeb;
        pipWeb=null;
        if(web!=null && current!=null && current.web==web)
            web.evaluateJavascript("(f=>typeof f==='function'&&f(false))(window[Symbol.for('reddy.video.pip.v1')])",null);
    }
    private void playbackMenu(){
        if(current==null || current.web==null || restricted())return;
        WebView web=current.web;
        Sheet panel=new Sheet("Playback");
        String[] labels={"Play or pause","Back 10 seconds","Forward 10 seconds","Cycle playback speed","Mute or unmute"};
        String[] commands={"play","back","ahead","speed","mute"};
        for(int i=0;i<commands.length;i++){
            String cmd=commands[i];
            panel.item(labels[i],R.drawable.media,true,()->{
                if(current==null || current.web!=web || restricted())return;
                web.evaluateJavascript("("+readRaw(R.raw.page_tools)+")('"+cmd+"')",result->{
                    if(current==null || current.web!=web)return;
                    if(!"true".equals(result))tip("No supported player on this page");
                    scheduleMedia();
                });
            });
        }
        if(floating==null)panel.item("Float across tabs",R.drawable.media,true,this::floatVideo);
        else panel.item("Return to floating video",R.drawable.media,true,()->{if(floating!=null)select(floating);});
        panel.item("Picture in picture",R.drawable.media,true,this::requestMiniPlayer);
        panel.present();
    }
    private boolean videoSample(String value){
        try{
            int ratio=Integer.parseInt(value);
            if(ratio<420 || ratio>2380)return false;
            pipRatio=ratio;
            return true;
        }catch(NumberFormatException invalid){return false;}
    }
    private void requestMiniPlayer(){
        if(current==null || current.web==null || restricted())return;
        WebView web=current.web;
        web.evaluateJavascript(pipCommand("sample"),result->{
            if(current==null || current.web!=web || restricted() || !resumed)return;
            if(videoSample(result))miniPlayer();else tip("Start a supported video first");
        });
    }
    private void miniPlayer(){
        if(floating!=null)unfloat();
        if(current==null || current.web==null || restricted() || isInPictureInPictureMode() ||
            isFinishing() || pipWeb!=null || !getPackageManager().hasSystemFeature(android.content.pm.PackageManager.FEATURE_PICTURE_IN_PICTURE))return;
        String action=getPackageName()+".pip."+java.util.UUID.randomUUID();
        android.content.IntentFilter filter=new android.content.IntentFilter(action);
        if(android.os.Build.VERSION.SDK_INT>=33)registerReceiver(pipControls,filter,RECEIVER_NOT_EXPORTED);
        else registerReceiver(pipControls,filter);
        pipAction=action;
        pipWeb=current.web;
        pipWeb.evaluateJavascript(pipCommand(fullscreen==null?"enter":"fullscreen"),null);
        try{
            boolean entered=enterPictureInPictureMode(new android.app.PictureInPictureParams.Builder()
                .setActions(java.util.Arrays.asList(pipButton(true),pipButton(false)))
                .setAspectRatio(new android.util.Rational(pipRatio,1000)).build());
            if(entered)return;
        }catch(IllegalStateException|IllegalArgumentException unavailable){ /* Restore normal layout. */ }
        endPipLayout();
        tip("Picture in picture unavailable");
    }
    @Override protected void onUserLeaveHint(){
        super.onUserLeaveHint();
        if(curtain==null && root!=null && backgroundPlay && playingVideo && !input.hasFocus()
            && overview==null && resumed)miniPlayer();
    }
    @Override public void onPictureInPictureModeChanged(boolean pip,android.content.res.Configuration config){
        super.onPictureInPictureModeChanged(pip,config);
        syncSaveMedia(current);
        if(root==null)return;
        for(View v:new View[]{addressRow,progress,strip,bottomBar})v.setVisibility(pip?View.GONE:View.VISIBLE);
        if(pip){
            matches.setVisibility(View.GONE);
            if(pipWeb!=null && current.web==pipWeb){
                pipWeb.onResume();
                int session=++pipGeneration;
                // Android schedules these even when the page's JS timers are throttled.
                for(int delay:new int[]{100,650,1750,2600,3900})root.postDelayed(()->{
                    if(session==pipGeneration && livePip())
                        pipWeb.evaluateJavascript(pipCommand("recover"),null);
                },delay);
            }
        }else{
            endPipLayout();
            renderControls();
        }
    }
    private void shareText(String url){
        android.content.Intent send = new android.content.Intent(android.content.Intent.ACTION_SEND);
        send.setType("text/plain");
        send.putExtra(android.content.Intent.EXTRA_TEXT,url);
        startActivity(android.content.Intent.createChooser(send,"Share page"));
    }
    private void share(){
        String original=current.url;
        if(!Navigation.allowed(original)){tip("Open a website first.");return;}
        String clean=SiteFilters.clean(original);
        if(clean.equals(original)){shareText(original);return;}
        new AlertDialog.Builder(this,android.R.style.Theme_Material_Light_Dialog_Alert)
            .setTitle("Remove tracking parameters?").setMessage(clean)
            .setNegativeButton("Cancel",null).setNeutralButton("Original",(d,i)->shareText(original))
            .setPositiveButton("Share clean link",(d,i)->shareText(clean)).show();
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

    private String[] backgrounds(){
        java.util.List<String> names=new java.util.ArrayList<>(java.util.Arrays.asList("Mist","Dusk","Slate"));
        try {
            for(String item:getAssets().list("themes")){
                if(item.matches("[a-z0-9_]+[.]webp"))
                    names.add(Character.toUpperCase(item.charAt(0))+item.substring(1,item.length()-5));
            }
        } catch(java.io.IOException ignored) {}
        return names.toArray(new String[0]);
    }
    private String[] WALLPAPERS;
    private java.io.InputStream photoStream(android.net.Uri uri) throws java.io.IOException {
        if("bundled".equals(uri.getScheme()))return getAssets().open("themes/"+uri.getLastPathSegment());
        return getContentResolver().openInputStream(uri);
    }
    private int wallpaper() {
        if(WALLPAPERS==null)WALLPAPERS=backgrounds();
        int meadow=java.util.Arrays.asList(WALLPAPERS).indexOf("Meadow");
        int choice = preferences.getInt("wallpaper",temporary?0:Math.max(0,meadow));
        return choice < 0 || choice >= WALLPAPERS.length ? 0 : choice;
    }
    private void loadPhoto(android.net.Uri uri,boolean save) {
        int request=++wallpaperGeneration;
        new Thread(()->{
            try {
                android.graphics.BitmapFactory.Options options=new android.graphics.BitmapFactory.Options();
                options.inJustDecodeBounds=true;
                try(java.io.InputStream inputStream=photoStream(uri)){
                    android.graphics.BitmapFactory.decodeStream(inputStream,null,options);
                }
                int longest=Math.max(options.outWidth,options.outHeight);
                if(longest<1 || longest>32768) throw new java.io.IOException();
                options.inJustDecodeBounds=false;
                options.inSampleSize=1;
                android.util.DisplayMetrics metrics=getResources().getDisplayMetrics();
                int screen=Math.max(1,Math.max(metrics.widthPixels,metrics.heightPixels));
                long budget=Math.min(10000000L,Runtime.getRuntime().maxMemory()/32);
                while((long)(options.outWidth/options.inSampleSize)*(options.outHeight/options.inSampleSize)>budget ||
                      longest/options.inSampleSize>4096 || longest/(2*options.inSampleSize)>=screen)
                    options.inSampleSize*=2;
                android.graphics.Bitmap image;
                try(java.io.InputStream inputStream=photoStream(uri)){
                    image=android.graphics.BitmapFactory.decodeStream(inputStream,null,options);
                }
                if(image==null) throw new java.io.IOException();
                float[] bins=new float[24],hsv=new float[3];
                int best=0;
                for(int x=0;x<40;x++)for(int y=0;y<28;y++){
                    int pixel=image.getPixel(image.getWidth()*(x*2+1)/80,image.getHeight()*(y*2+1)/56);
                    Color.colorToHSV(pixel,hsv);
                    if(Color.alpha(pixel)<128 || hsv[2]<.16f || hsv[1]*hsv[2]<.07f)continue;
                    int bin=Math.round(hsv[0]/15f)%24;
                    bins[bin]+=hsv[1]*hsv[2]*(float)Math.sqrt(hsv[2]);
                    if(bins[bin]>bins[best])best=bin;
                }
                int tint=bins[best]==0?0xffd9e1eb:Color.HSVToColor(new float[]{best*15f,.29f,.99f});
                boolean warm=Color.red(tint)>Color.blue(tint);
                runOnUiThread(()->{
                    if(isDestroyed() || request!=wallpaperGeneration || temporary || resettingProfile)return;
                    if(save)preferences.edit().putString("homePhoto",uri.toString()).apply();
                    scene.animate().cancel();
                    scene.setAlpha(1f);
                    scene.setImageBitmap(image);
                    if(animateTabs() && scene.isShown()){
                        scene.setAlpha(.55f);
                        scene.animate().alpha(1f).setDuration(motion(240))
                            .setInterpolator(new android.view.animation.PathInterpolator(.18f,.78f,.2f,1f)).start();
                    }
                    scene.setColorFilter(0x20071118);
                    wallpaperTitle.setTypeface(warm?android.graphics.Typeface.SERIF:inter,android.graphics.Typeface.BOLD);
                    wallpaperTitle.setTextColor(Color.WHITE);
                    wallpaperTitle.setShadowLayer(dp(5),0,dp(1),0xcc000000);
                    boolean follow=preferences.getBoolean("followPhoto",true);
                    search.setBackground(surface(follow?tint:0xffe1e6e8,34));
                    if(follow)applyTint(tint);
                    if(homeStatus!=null)homeStatus.setTextColor(Color.WHITE);
                    if(homeIdentity!=null)homeIdentity.setTextColor(Color.WHITE);
                });
            } catch(Exception e){
                runOnUiThread(()->{
                    if(request!=wallpaperGeneration || isDestroyed())return;
                    if(!save)preferences.edit().remove("homePhoto").apply();
                    tip("Photo unavailable. Choose another wallpaper.");
                });
            }
        },"ReddyWallpaper").start();
    }
    private void applyWallpaper() {
        if(scene==null)return;
        wallpaperEvicted=false;
        wallpaperGeneration++;
        if(!temporary && wallpaperTitle!=null && search!=null){
            applyTint(0xffd6eaed);
            if(homeStatus!=null)homeStatus.setTextColor(0xff225e5c);
            if(homeIdentity!=null)homeIdentity.setTextColor(GRAY);
            wallpaperTitle.setShadowLayer(0,0,0,0);
            wallpaperTitle.setTextColor(0xff173f44);
            wallpaperTitle.setTypeface(inter,android.graphics.Typeface.BOLD);
            search.setBackground(surface(0xffe1e6e8,34));
        }
        String photo=temporary?null:preferences.getString("homePhoto",null);
        if(photo!=null)loadPhoto(android.net.Uri.parse(photo),false);
        scene.setBackgroundColor(temporary?0xffefeaf4:0xfff2f4f5);
        scene.setColorFilter(temporary?0xdcefeaf4:0xc7f2f4f5);
        int choice=wallpaper();
        scene.setImageDrawable(null);
        if(!temporary)scene.setBackgroundColor(choice==1?0xffe7e4ee:choice==2?0xffe2e6eb:0xffe4f1ef);
        if(photo==null && choice>=3 && !temporary)
            loadPhoto(android.net.Uri.parse("bundled://themes/"+WALLPAPERS[choice].toLowerCase(java.util.Locale.ROOT)+".webp"),false);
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

    private String backgroundName(){int index=wallpaper();return WALLPAPERS[index];}
    private void chooseWallpaper() {
        int index=wallpaper();
        String[] options=java.util.Arrays.copyOf(WALLPAPERS,temporary?3:WALLPAPERS.length+1);
        if(!temporary)options[WALLPAPERS.length]="Choose photo…";
        choices("Start page background",options,preferences.contains("homePhoto")?WALLPAPERS.length:index,i -> {
            if(i==WALLPAPERS.length){
                android.content.Intent pick=new android.content.Intent(android.content.Intent.ACTION_OPEN_DOCUMENT)
                    .addCategory(android.content.Intent.CATEGORY_OPENABLE).setType("image/*");
                try { startActivityForResult(pick,PICK_WALL); }
                catch(android.content.ActivityNotFoundException e){tip("No photo picker available.");}
                return;
            }
            preferences.edit().remove("homePhoto").putInt("wallpaper",i).apply();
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

    private final long createdAt=android.os.SystemClock.uptimeMillis();
    private long firstFrame=-1,lastSwitch=-1,slowestSwitch=-1;
    private int selectionVersion;
    private final Set<String> stayAwake=new HashSet<>();
    private boolean energySaver;
    private boolean savingEnergy() {
        if(energySaver)return true;
        if(!preferences.getBoolean("followBatterySaver",false))return false;
        android.os.PowerManager power=getSystemService(android.os.PowerManager.class);
        return power!=null && power.isPowerSaveMode();
    }
    private float displayHz(){
        android.view.Display d=root==null?null:root.getDisplay();
        return d==null?60f:d.getRefreshRate();
    }
    private int motion(int ms){return Motion.duration(ms,displayHz());}
    private int sampleEpoch, sampleFrames, sampleMisses;
    private float sampleHz;
    private void sampleMotion(){
        final int epoch=++sampleEpoch;
        sampleFrames=sampleMisses=0;
        sampleHz=displayHz();
        android.view.Choreographer.getInstance().postFrameCallback(new android.view.Choreographer.FrameCallback(){
            long first,last;
            public void doFrame(long now){
                if(epoch!=sampleEpoch || !resumed || isDestroyed())return;
                if(first==0)first=now;
                if(last!=0){
                    sampleFrames++;
                    sampleMisses+=Motion.missed(now-last,sampleHz);
                }
                last=now;
                if(now-first<260000000L)android.view.Choreographer.getInstance().postFrameCallback(this);
            }
        });
    }
    private boolean animateTabs() {
        return preferences.getBoolean("tabMotion",true) &&
            android.animation.ValueAnimator.areAnimatorsEnabled() && !savingEnergy();
    }
    private int sleepMinutes;
    private boolean resumed;
    private final Runnable idleCheck=new Runnable() {
        public void run() {
            if(!resumed || root==null || sleepMinutes==0 || restricted())return;
            scanIdle();
            root.postDelayed(this,savingEnergy()?60000:30000);
        }
    };
    private void scheduleCheck(){
        if(root==null)return;
        root.removeCallbacks(idleCheck);
        if(resumed && sleepMinutes>0 && !restricted() && preferences.getBoolean("idleChecks",true))root.postDelayed(idleCheck,30000);
    }
    private SleepPolicy.State state(Tab tab,Boolean article) {
        return SleepPolicy.decide(tab==current || tab==floating || tab==lecture || tab==reference,restricted() || masked(tab) || !resumed || clearing || !preferences.getBoolean("idleChecks",true),
            tab.pinned,stayAwake.contains(LibraryData.site(tab.url)),tab.transfer,
            tab.audio||tab.capture,tab.edited,tab.web==null || !tab.committed || tab.percent!=100 ||
            tab.web.canGoBack() || tab.web.canGoForward() || tab.web.getOriginalUrl()==null ||
            !tab.url.equals(tab.web.getOriginalUrl()) || !tab.url.equals(tab.web.getUrl()),
            android.os.SystemClock.elapsedRealtime()-tab.idleAt,sleepMinutes*60000L,article);
    }
    private int idleCursor;
    private long nextProbeAt;
    private void scanIdle(){
        long now=android.os.SystemClock.elapsedRealtime();
        if(overview!=null || isFinishing() || isDestroyed() || !resumed || sleepMinutes<=0 ||
           restricted() || clearing || now<nextProbeAt || !preferences.getBoolean("idleChecks",true))return;
        // Rotate the first candidate and bound DOM work to one probe per scan.
        for(int n=0;n<tabs.size();n++){
            int index=(idleCursor+n)%tabs.size();
            Tab tab=tabs.get(index);
            if(tab==current || tab.web==null || now-tab.idleAt<sleepMinutes*60000L)continue;
            if(state(tab,null)!=SleepPolicy.State.CHECK_DOCUMENT)continue;
            idleCursor=(index+1)%tabs.size();
            nextProbeAt=now+5000;
            final WebView original=tab.web;
            final long idle=tab.idleAt;
            final int generation=tab.generation;
            original.evaluateJavascript(SleepPolicy.CHECK,result->{
                if(original!=tab.web || generation!=tab.generation || idle!=tab.idleAt ||
                    overview!=null || !tabs.contains(tab) || isFinishing() || isDestroyed() ||
                    state(tab,"true".equals(result))!=SleepPolicy.State.SLEEP)return;
                String url=tab.url,title=tab.title;
                int y=original.getScrollY();
                discard(tab);
                tab.url=url;tab.title=title;tab.sleeping=true;tab.sensitive=false;
                tab.wakeY=y;tab.wakeUrl=url;
                renderStrip();
            });
            break;
        }
    }
    private void restoreScroll(Tab tab,WebView web,String url){
        if(tab.wakeUrl==null || !tab.wakeUrl.equals(url))return;
        tab.wakeUrl=null;
        int y=tab.wakeY;
        web.postVisualStateCallback(0,new WebView.VisualStateCallback(){
            @Override public void onComplete(long id){
                if(tab.web==web && url.equals(web.getUrl()) && web.getScrollY()==0)web.scrollTo(0,y);
            }
        });
    }
    private void trackFrame(Tab tab,boolean switching,long start){
        int version=++selectionVersion;
        content.postOnAnimation(()->content.postOnAnimation(()->{
            if(tab!=current || version!=selectionVersion || isDestroyed())return;
            long now=android.os.SystemClock.uptimeMillis();
            if(firstFrame<0){firstFrame=now-createdAt;reportFullyDrawn();}
            if(switching){
                lastSwitch=now-start;
                slowestSwitch=Math.max(slowestSwitch,lastSwitch);
            }
        }));
    }
    private String ms(long n){return n<0?"Unknown":n+" ms";}
    private void performance(){
        Sheet sheet=new Sheet("Performance");
        sheet.group("Display · "+Math.round(displayHz())+" Hz");
        sheet.list.addView(sheetText(sampleFrames==0?"Switch tabs to sample motion.":(
            "Last transition · "+sampleFrames+" frame intervals at "+Math.round(sampleHz)+
            " Hz · "+sampleMisses+" estimated missed vsyncs. Adaptive refresh can affect this estimate."),14,GRAY),MATCH,WRAP);
        sheet.item("Memory Saver · "+(sleepMinutes==0?"Off":sleepMinutes+" min"),R.drawable.tabs,
            !restricted(),()->{
                int[] times={0,5,15,30,60};
                int active=0;
                for(int i=0;i<times.length;i++)if(sleepMinutes==times[i])active=i;
                choices("Sleep idle articles",new String[]{"Off","5 minutes","15 minutes","30 minutes","1 hour"},active,i->{
                    sleepMinutes=times[i];
                    preferences.edit().putInt("idleMinutes",sleepMinutes).apply();
                    scheduleCheck();performance();
                });
            });
        sheet.list.addView(sheetText("Only inactive, static articles can reload. Pinned tabs, forms, calls, media and uncertain pages stay awake. Tap a sleeping tab to reload it.",14,GRAY),MATCH,WRAP);
        String site=LibraryData.site(current.url);
        sheet.item("Stay Awake · "+(stayAwake.contains(site)?"On":"Off"),R.drawable.pin,
            !restricted() && !site.isEmpty(),()->{
                if(!stayAwake.add(site))stayAwake.remove(site);
                preferences.edit().putStringSet("stayAwake",new HashSet<>(stayAwake)).apply();
                performance();
            });
        if(!restricted())for(String entry:new java.util.TreeSet<>(stayAwake))
            sheet.item("Remove "+entry,R.drawable.close,true,()->{
                stayAwake.remove(entry);
                preferences.edit().putStringSet("stayAwake",new HashSet<>(stayAwake)).apply();
                performance();
            });
        sheet.item("Energy Saver · "+(energySaver?"On":"Off"),R.drawable.settings,true,()->{
            energySaver=!energySaver;
            if(!temporary)preferences.edit().putBoolean("energySaver",energySaver).apply();
            if(savingEnergy())purgePreviews();
            scheduleCheck();performance();
        });
        boolean followBattery=preferences.getBoolean("followBatterySaver",false);
        sheet.item("Follow system Battery Saver · "+(followBattery?"On":"Off"),R.drawable.settings,!restricted(),()->{
            preferences.edit().putBoolean("followBatterySaver",!followBattery).apply();
            if(savingEnergy())purgePreviews();
            scheduleCheck();performance();
        });
        sheet.list.addView(sheetText("Energy Saver reduces motion, skips automatic thumbnails and checks idle tabs less often.",14,GRAY),MATCH,WRAP);
        sheet.item("Background checks · "+(preferences.getBoolean("idleChecks",true)?"On":"Off"),
            R.drawable.refresh,!restricted(),()->{
                preferences.edit().putBoolean("idleChecks",!preferences.getBoolean("idleChecks",true)).apply();
                scheduleCheck();performance();
            });
        sheet.item("Task manager",R.drawable.info,true,this::tasks);
        sheet.present();
    }
    private void tasks(){
        Sheet sheet=new Sheet("Task manager");
        Runtime runtime=Runtime.getRuntime();
        long used=runtime.totalMemory()-runtime.freeMemory();
        int live=0,sleeping=0,deferred=0;
        for(Tab t:tabs){
            if(t.web!=null)live++;
            else if(t.sleeping)sleeping++;
            else if(!t.url.isEmpty())deferred++;
        }
        String stats="Loaded "+live+"   Sleeping "+sleeping+"   Deferred "+deferred+"\nJava heap   "+android.text.format.Formatter.formatFileSize(this,used)+
            "\nPreview cache   "+android.text.format.Formatter.formatFileSize(this,previews.size())+" / "+android.text.format.Formatter.formatFileSize(this,previews.maxSize())+
            "\nApp process CPU time   "+ms(android.os.Process.getElapsedCpuTime())+
            "\nFirst UI frame estimate   "+ms(firstFrame)+
            "\nLast switch   "+ms(lastSwitch)+"     Slowest   "+ms(slowestSwitch)+
            "\nHardware acceleration   "+(content.isHardwareAccelerated()?"On":"Off");
        sheet.list.addView(sheetText(stats,15,TEXT),MATCH,WRAP);
        sheet.group("Tabs in this profile");
        for(Tab tab:tabs){
            String status=tab==current?"Current":tab.sleeping?"Wake":tab.web==null?
                (tab.url.isEmpty()?"Start page":"Load"):state(tab,null)==SleepPolicy.State.PROTECTED?"Keep awake":"Open";
            sheet.item(status+" · "+tab.caption(),R.drawable.tabs,tab!=current,()->{
                if(tabs.contains(tab))select(tab);
            });
        }
        sheet.button("Refresh",true,this::tasks);
        sheet.present();
    }

    private void settings() {
        Sheet sheet = new Sheet("Settings");
        sheet.group("Basics");
        sheet.item("Search engine · " + engine().label,R.drawable.search,true,this::chooseEngine);
        sheet.item("Website text · " + textSize() + "%",R.drawable.text,true,this::chooseSize);
        sheet.item("Background · " + (preferences.contains("homePhoto")?"Photo":backgroundName()),R.drawable.home,true,this::chooseWallpaper);
        boolean bottom = preferences.getBoolean("bottomAddress",false);
        sheet.item("Address bar · " + (bottom ? "Bottom" : "Top"),R.drawable.search,true,() -> {
            preferences.edit().putBoolean("bottomAddress",!bottom).apply();
            placeAddress(!bottom);
        });
        boolean visible = preferences.getBoolean("strip",true);
        sheet.item("Cookies and storage",R.drawable.protect,true,this::cookiePanel);
        if(!temporary)sheet.item("Website restrictions",R.drawable.protect,true,this::manageRestrictions);
        sheet.item("WebView version and updates",R.drawable.info,true,this::browserEngine);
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
        if(!restricted())sheet.item("Google suggestions · "+(preferences.getBoolean("googleSuggestions",false)?"On":"Off"),
            R.drawable.search,true,this::onlineSetting);
        if(!temporary){
            boolean match=preferences.getBoolean("followPhoto",true);
            sheet.item("Match toolbar to photo · "+(match?"On":"Off"),R.drawable.home,true,()->{
                preferences.edit().putBoolean("followPhoto",!match).apply();
                applyWallpaper();
            });
            boolean motion=preferences.getBoolean("tabMotion",true);
            sheet.item("Tab motion · "+(motion?"On":"Off"),R.drawable.tabs,true,()->
                preferences.edit().putBoolean("tabMotion",!motion).apply());
        }
        sheet.item("Performance",R.drawable.tabs,true,this::performance);
        sheet.group("Privacy and playback");
        sheet.item("Privacy and security · "+filterName(),R.drawable.protect,true,this::filterMode);
        sheet.item("Filter list credits",R.drawable.info,true,()->new AlertDialog.Builder(this)
            .setTitle("Filter list credits").setMessage(readRaw(R.raw.rule_credits))
            .setPositiveButton("OK",null).show());
        sheet.item("VPN and network",R.drawable.info,true,this::networkPanel);
        if(!restricted()){
            boolean mediaSave=preferences.getBoolean("mediaSave",true);
            sheet.item("Save media button · "+(mediaSave?"On":"Off"),R.drawable.media,true,()->{
                preferences.edit().putBoolean("mediaSave",!mediaSave).apply();
                for(Tab t:tabs)syncSaveMedia(t);
            });
            String mediaHost=current==null?"":Protection.host(current.url);
            if(mediaSave && !mediaHost.isEmpty()){
                String mediaKey="mediaSave."+mediaHost;
                boolean siteSave=preferences.getBoolean(mediaKey,true);
                sheet.item("Save media on "+mediaHost+" · "+(siteSave?"On":"Off"),R.drawable.media,true,()->{
                    preferences.edit().putBoolean(mediaKey,!siteSave).apply();
                    for(Tab t:tabs)syncSaveMedia(t);
                });
            }
        }
        sheet.item("Background playback · "+(backgroundPlay?"On":"Off"),R.drawable.media,!restricted(),this::mediaSetting);
        sheet.item("Clear site data",R.drawable.clear,!clearing,this::clearSites);
        if(!restricted())sheet.item("Browser updates",R.drawable.refresh,true,this::updates);
        sheet.item("About Reddy",R.drawable.info,true,this::about);
        filterLinks(sheet,0,"Search settings");
        sheet.present();
    }

    private void chooseEngine() {
        Navigation.Engine[] engines = Navigation.Engine.values();
        String[] labels = new String[engines.length];
        for (int i=0; i<labels.length; i++) labels[i] = engines[i].label;
        choices("Send searches to",labels,engine().ordinal(),i -> {
            if (temporary) privateEngine = engines[i];
            else preferences.edit().putString("engine",engines[i].name()).apply();
            if(search!=null)search.setText("Search " + engines[i].label);
            if(provider!=null)provider.setText(engines[i].label + "  ▾");
            input.setHint("Search " + engines[i].label + " or enter address");
        });
    }

    private void chooseSize() {
        String[] labels = new String[SIZES.length];
        for (int i=0; i<SIZES.length; i++) labels[i] = SIZES[i] + "%";
        choices("Website text size",labels,java.util.Arrays.binarySearch(SIZES,textSize()),i -> {
            preferences.edit().putInt("textSize",SIZES[i]).apply();
            for (Tab tab : tabs) if (tab.web != null) tab.web.getSettings().setTextZoom(zoomFor(LibraryData.site(tab.url)));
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

    private static final String ROUTE="org.reddybrowser.mobile.CONFIRM_ORIGIN";
    private String identity(){
        String alias=temporary?"":preferences.getString("alias","");
        return alias.isEmpty()?profile.label:alias+" · "+profile.label;
    }
    private void typedAddress(String url){
        if(!restricted() && Navigation.allowed(url) && !siteRoutes.selected(url)){
            for(Tab t:tabs)if(t!=current && url.equals(t.url) && !masked(t)){
                new AlertDialog.Builder(this).setTitle("Already open")
                    .setMessage(Navigation.origin(url))
                    .setNegativeButton("Cancel",null).setNeutralButton("Open here",(d,i)->routeAddress(url))
                    .setPositiveButton("Switch tab",(d,i)->{
                        if(tabs.contains(t) && url.equals(t.url) && !masked(t))select(t);
                    }).show();
                return;
            }
        }
        routeAddress(url);
    }
    private void routeAddress(String url){
        String origin=Profile.routeOrigin(url);
        Profile next=profile.destination(preferences.getString("route."+origin,""),url,restricted());
        if(next==null || siteRoutes.selected(url) || android.os.Build.VERSION.SDK_INT<28){navigate(url);return;}
        new AlertDialog.Builder(this)
            .setTitle("Switch to "+next.label+"?")
            .setMessage(origin+" has a profile rule. Confirm the site in the destination before it opens.")
            .setNegativeButton("Cancel",null).setNeutralButton("Stay here",(d,i)->navigate(url))
            .setPositiveButton("Switch",(d,i)->{
                if(restricted())return;
                remember();
                startActivity(new android.content.Intent(this,profileActivity(next)).setAction(ROUTE)
                    .setData(android.net.Uri.parse(origin)).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK));
            }).show();
    }
    @Override protected void onNewIntent(android.content.Intent intent){
        super.onNewIntent(intent);
        setIntent(intent);
        if(root!=null)receiveOrigin();
    }
    private void receiveOrigin(){
        android.content.Intent intent=getIntent();
        if(intent==null || !ROUTE.equals(intent.getAction()))return;
        String origin=Profile.routeOrigin(intent.getDataString());
        setIntent(new android.content.Intent());
        if(origin.isEmpty() || restricted() || clearing || siteRoutes.selected(origin) || curtain!=null)return;
        // Personal is also a launcher activity. Treat every incoming URI as untrusted.
        new AlertDialog.Builder(this).setTitle("Open in "+profile.label+"?")
            .setMessage(origin).setNegativeButton("Cancel",null)
            .setPositiveButton("Open",(d,i)->{
                if(restricted() || clearing || siteRoutes.selected(origin))return;
                if(current.web!=null || !current.url.isEmpty()){
                    if(tabs.size()>=Session.LIMIT){tip("Close a tab first.");return;}
                    addTab();
                }
                navigate(origin);
            }).show();
    }
    private void editRoute(String origin){
        if(restricted() || origin.isEmpty())return;
        Sheet sheet=new Sheet("Site profile");
        sheet.group(origin+" · Ask only when typing this exact HTTPS origin. Links and redirects stay here.");
        for(Profile p:Profile.values())if(p!=Profile.PRIVATE && p!=profile)
            sheet.item("Ask to switch to "+p.label,R.drawable.circle,true,()->
                preferences.edit().putString("route."+origin,p.key).apply());
        sheet.item("Remove rule",R.drawable.clear,true,()->preferences.edit().remove("route."+origin).apply());
        sheet.present();
    }
    private void profileSettings(){
        if(temporary)return;
        Sheet sheet=new Sheet("Profile settings");
        sheet.group(identity());
        EditText name=new EditText(this);
        name.setHint("Nickname");
        name.setText(preferences.getString("alias",""));
        name.setSingleLine(true);
        name.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(18)});
        name.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        sheet.list.addView(name,MATCH,WRAP);
        int[] colors={profile.color,0xff813045,0xff145c60,0xff354998};
        String[] choices={"Default","Rose","Jade","Indigo"};
        final int[] color={preferences.getInt("profileColor",profile.color)};
        LinearLayout swatches=row(false);
        for(int j=0;j<colors.length;j++){
            int c=colors[j];
            TextView chip=label(choices[j],13);
            chip.setTextColor(Color.WHITE);
            chip.setBackground(surface(c,18));
            chip.setGravity(Gravity.CENTER);
            chip.setOnClickListener(v->{color[0]=c;name.setTextColor(c);});
            swatches.addView(chip,new LinearLayout.LayoutParams(0,dp(44),1));
        }
        sheet.list.addView(swatches,MATCH,WRAP);
        sheet.item("Save appearance",R.drawable.check,true,()->{
            preferences.edit().putString("alias",name.getText().toString().trim())
                .putInt("profileColor",color[0]).apply();
            setTitle("Reddy · "+identity());
        });
        sheet.item("Privacy Screen",R.drawable.protect,true,this::coverProfile);
        boolean auto=preferences.getBoolean("curtain",false);
        sheet.item("Cover after 1 minute · "+(auto?"On":"Off"),R.drawable.protect,true,()->{
            preferences.edit().putBoolean("curtain",!auto).apply();scheduleCurtain();
        });
        boolean fill=preferences.getBoolean("autofill",true);
        android.view.autofill.AutofillManager manager=getSystemService(android.view.autofill.AutofillManager.class);
        sheet.group(manager!=null && manager.isEnabled() ? "Android Autofill service available" : "No active Autofill service");
        sheet.group("Camera and microphone require approval. Location stays blocked. Reddy does not read the clipboard automatically. Avoid pasting secrets into websites.");
        sheet.item("Android Autofill · "+(fill?"On":"Off"),R.drawable.check,true,()->{
            preferences.edit().putBoolean("autofill",!fill).apply();
            if(fill)cancelFill();
            for(Tab t:tabs)if(t.web!=null)applyPermissions(t.web,t.url);
            profileSettings();
        });
        if(android.os.Build.VERSION.SDK_INT>=34){
            boolean available=false;
            try{
                available=androidx.webkit.WebViewFeature.isFeatureSupported(androidx.webkit.WebViewFeature.WEB_AUTHENTICATION);
            }catch(RuntimeException | LinkageError ignored){}
            sheet.group(!available?"Passkeys unavailable · Update Android System WebView":
                !fill?"Passkeys off · Enable Autofill":"WebView supports passkeys · Provider approval unverified");
            sheet.item("Passwords and passkey providers",R.drawable.circle,true,()->{
                try{startActivity(new android.content.Intent("android.settings.CREDENTIAL_PROVIDER"));}
                catch(android.content.ActivityNotFoundException | SecurityException error){tip("Open Passwords in Android Settings.");}
            });
        }
        if(fill && manager!=null && manager.isEnabled() && current!=null && current.web!=null &&
                current.web.getImportantForAutofill()==View.IMPORTANT_FOR_AUTOFILL_YES){
            final WebView target=current.web;
            final String page=target.getUrl();
            sheet.item("Request Autofill for focused form",R.drawable.check,true,()->target.post(()->{
                if(current==null || current.web!=target || !resumed || temporary ||
                    !java.util.Objects.equals(page,target.getUrl()) ||
                    target.getImportantForAutofill()!=View.IMPORTANT_FOR_AUTOFILL_YES)return;
                target.requestFocus();
                manager.requestAutofill(target);
            }));
        }
        sheet.item("Device Autofill settings",R.drawable.circle,true,()->{
            try{startActivity(new android.content.Intent("android.settings.AUTOFILL_SETTINGS"));}
            catch(android.content.ActivityNotFoundException | SecurityException e){tip("Open Autofill in Android Settings.");}
        });
        if(!restricted() && android.os.Build.VERSION.SDK_INT>=28){
            sheet.group("SITE RULES");
            String origin=Profile.routeOrigin(Navigation.origin(current.url));
            sheet.item("Set rule for current site",R.drawable.tabs,!origin.isEmpty(),()->editRoute(origin));
            for(String key:preferences.getAll().keySet())if(key.startsWith("route.")){
                String site=key.substring(6);
                sheet.item(site+" → "+preferences.getString(key,""),R.drawable.circle,true,()->editRoute(site));
            }
        }
        sheet.item("Review profile reset",R.drawable.clear,!clearing,this::resetProfile);
        sheet.present();
    }
    // Only grant restrictions. Never relax a global autofill setting for a single origin.
    private boolean denied(String origin,String permission){
        return !temporary && !origin.isEmpty() && preferences.getBoolean("deny."+permission+"."+origin,false);
    }
    private int zoomFor(String origin){
        int zoom=temporary || origin.isEmpty()?0:preferences.getInt("zoom."+origin,0);
        return java.util.Arrays.binarySearch(SIZES,zoom)>=0?zoom:textSize();
    }
    private void applyPermissions(WebView web,String url){
        String origin=LibraryData.site(url);
        int size=zoomFor(origin);
        if(web.getSettings().getTextZoom()!=size)web.getSettings().setTextZoom(size);
        boolean canFill=!temporary && !origin.isEmpty() &&
            preferences.getBoolean("autofill",true) && !denied(origin,"fill");
        if(!canFill && web.getImportantForAutofill()==View.IMPORTANT_FOR_AUTOFILL_YES && current!=null && current.web==web)
            cancelFill();
        if(android.os.Build.VERSION.SDK_INT>=34){
            try{
                if(androidx.webkit.WebViewFeature.isFeatureSupported(androidx.webkit.WebViewFeature.WEB_AUTHENTICATION)){
                    androidx.webkit.WebSettingsCompat.setWebAuthenticationSupport(web.getSettings(),
                        canFill ? androidx.webkit.WebSettingsCompat.WEB_AUTHENTICATION_SUPPORT_FOR_BROWSER
                                : androidx.webkit.WebSettingsCompat.WEB_AUTHENTICATION_SUPPORT_NONE);
                }
            }catch(UnsupportedOperationException | SecurityException | LinkageError unavailable){
                // Older providers can still use Android Autofill.
            }
        }
        web.setImportantForAutofill(canFill ?
            View.IMPORTANT_FOR_AUTOFILL_YES:View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);
        boolean hideImages=denied(origin,"images");
        if(web.getSettings().getBlockNetworkImage()!=hideImages)web.getSettings().setBlockNetworkImage(hideImages);
    }
    private void permissionRow(Sheet sheet,String origin,String key,String title){
        boolean block=denied(origin,key);
        boolean device=key.equals("camera")||key.equals("mic");
        sheet.item(title+" · "+(block?"Blocked":device?"Ask":"Use profile default"),R.drawable.protect,true,()->{
            if(!origin.equals(LibraryData.site(current.url))||temporary)return;
            String pref="deny."+key+"."+origin;
            if(block)preferences.edit().remove(pref).apply();
            else preferences.edit().putBoolean(pref,true).apply();
            if(!block && key.equals("fill"))cancelFill();
            if(!block && device)tip("Blocked for future requests. Close active call tabs to stop access.");
            for(Tab t:tabs)if(t.web!=null && origin.equals(LibraryData.site(t.url)))applyPermissions(t.web,t.url);
            siteControls();
        });
    }
    private void cancelFill(){
        android.view.autofill.AutofillManager service=getSystemService(android.view.autofill.AutofillManager.class);
        if(service!=null)service.cancel();
    }
    private void manageRestrictions(){
        Sheet list=new Sheet("Website restrictions");
        Set<String> origins=new java.util.TreeSet<>();
        for(String key:preferences.getAll().keySet()){
            if(!key.startsWith("deny.") || !preferences.getBoolean(key,false))continue;
            int start=key.indexOf("https://");
            if(start>0)origins.add(key.substring(start));
        }
        list.group("Use Site controls to block new camera, microphone, image, autofill or download requests.");
        if(origins.isEmpty())list.group("No site exceptions");
        for(String origin:origins){
            String summary=(denied(origin,"camera")?" Camera":"")+(denied(origin,"mic")?" Microphone":"")+(denied(origin,"fill")?" Autofill":"")+(denied(origin,"download")?" Downloads":"")+
                (denied(origin,"images")?" Images":"");
            list.item(origin+"\nBlocked:"+summary,R.drawable.protect,true,()->
                new AlertDialog.Builder(this).setTitle("Reset site restrictions?")
                .setMessage(origin+" will use your profile defaults. Cookies and history will stay.")
                .setNegativeButton("Cancel",null).setPositiveButton("Reset",(dialog,index)->{
                    preferences.edit().remove("deny.camera."+origin).remove("deny.mic."+origin).remove("deny.fill."+origin).remove("deny.download."+origin)
                        .remove("deny.images."+origin).apply();
                    for(Tab tab:tabs)if(tab.web!=null && origin.equals(LibraryData.site(tab.url)))
                        applyPermissions(tab.web,tab.url);
                    manageRestrictions();
                }).show());
        }
        list.present();
    }
    private void cookiePanel(){
        Sheet sheet=new Sheet("Cookies and storage");
        CookieManager jar=CookieManager.getInstance();
        sheet.group("Third-party cookies blocked · "+profile.label+" only");
        boolean allowed=jar.acceptCookie();
        sheet.item("Cookies · "+(allowed?"On":"Off"),R.drawable.protect,true,()->{
            jar.setAcceptCookie(!allowed);
            if(!temporary)preferences.edit().putBoolean("allowCookies",!allowed).apply();
            tip("Reload pages to apply. Existing cookies are kept.");
        });
        sheet.item("Clear session cookies",R.drawable.clear,true,()->clearJar(false));
        sheet.item("Clear all cookies",R.drawable.clear,true,()->clearJar(true));
        sheet.present();
    }
    private void clearJar(boolean all){
        new AlertDialog.Builder(this).setTitle(all?"Clear all cookies?":"Clear session cookies?")
            .setMessage("This can sign you out in "+profile.label+". Bookmarks and local storage stay.")
            .setNegativeButton("Cancel",null).setPositiveButton("Clear",(d,i)->{
                CookieManager jar=CookieManager.getInstance();
                ValueCallback<Boolean> done=changed->{
                    if(!isFinishing())tip(Boolean.TRUE.equals(changed)?"Cookies removed":"No matching cookies");
                };
                if(all)jar.removeAllCookies(done);else jar.removeSessionCookies(done);
            }).show();
    }
    private void browserEngine(){
        android.content.pm.PackageInfo engine=WebView.getCurrentWebViewPackage();
        if(engine==null){tip("WebView provider unavailable");return;}
        new AlertDialog.Builder(this).setTitle("Android WebView")
            .setMessage(engine.packageName+" · "+engine.versionName+"\nCheck for updates through the installed provider.")
            .setNegativeButton("Close",null).setPositiveButton("Check store",(d,i)->{
                try{startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW,
                    android.net.Uri.parse("market://details?id="+engine.packageName)));}
                catch(RuntimeException e){tip("Check your system update settings");}
            }).show();
    }
    private android.app.Dialog curtain;
    private final Runnable coverIdle=()->{if(resumed && hasWindowFocus() && !isInPictureInPictureMode())coverProfile();};
    private void scheduleCurtain(){
        if(root==null || isDestroyed() || isFinishing())return;
        root.removeCallbacks(coverIdle);
        if(resumed && !temporary && curtain==null && preferences.getBoolean("curtain",false))
            root.postDelayed(coverIdle,60000);
    }
    @Override public void onUserInteraction(){super.onUserInteraction();scheduleCurtain();}
    @Override public void onWindowFocusChanged(boolean focused){
        super.onWindowFocusChanged(focused);
        if(focused)scheduleCurtain();
    }
    private void coverProfile(){
        if(curtain!=null || isFinishing() || clearing)return;
        purgePreviews();
        getSystemService(InputMethodManager.class).hideSoftInputFromWindow(input.getWindowToken(),0);
        curtain=new android.app.Dialog(this,android.R.style.Theme_Material_NoActionBar_Fullscreen);
        curtain.getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);
        curtain.setCancelable(false);
        TextView show=label("Privacy Screen\n\nTap to reveal",21);
        show.setGravity(Gravity.CENTER);show.setBackgroundColor(0xff151821);show.setTextColor(Color.WHITE);
        show.setOnClickListener(v->curtain.dismiss());
        curtain.setContentView(show);
        curtain.setOnDismissListener(d->{curtain=null;root.setVisibility(View.VISIBLE);scheduleCurtain();});
        root.setVisibility(View.INVISIBLE);
        curtain.show();
    }
    private boolean resettingProfile;
    private void resetProfile(){
        if(temporary || clearing)return;
        int notes=StudyData.read(false,preferences.getString("study.v1","")).size();
        new AlertDialog.Builder(this).setTitle("Reset "+profile.label+"?")
            .setMessage(tabs.size()+" tabs, "+saved.size()+" bookmarks and "+notes+" Study items. Removes local history, backups, rules, settings and profile lock. Requests cookie, cache and web storage cleanup. Downloaded files, OS credentials and other profiles stay. The profile slot remains.")
            .setNegativeButton("Cancel",null).setPositiveButton("Reset",(d,i)->{
                clearing=resettingProfile=true;
                purgePreviews();
                root.setVisibility(View.INVISIBLE);
                for(Tab t:tabs)discard(t);
                tabs.clear();
                WebView cleaner=new WebView(this);
                cleaner.clearCache(true);cleaner.clearFormData();cleaner.destroy();
                WebStorage.getInstance().deleteAllData();
                CookieManager.getInstance().removeAllCookies(done->{
                    CookieManager.getInstance().flush();
                    if(!preferences.edit().clear().commit())tip("Profile preferences may remain");
                    finishAndRemoveTask();
                });
            }).show();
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
        sheet.button("Manage",false,this::profileSettings);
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
        if(!restricted()){
            sheet.item("Export encrypted backup",R.drawable.download,!archiveBusy && !clearing,()->chooseArchive(true));
            sheet.item("Import encrypted backup",R.drawable.refresh,!archiveBusy && !clearing,()->chooseArchive(false));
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

    private Tab lecture, reference;
    private long studyEnd;

    private void saveStudy(ArrayList<StudyData> items) {
        if(!restricted()) preferences.edit().putString("study.v1",StudyData.write(false,items)).apply();
    }
    private Tab findStudyTab(String url) {
        for(Tab tab:tabs) if(tab.url.equals(url))return tab;
        return null;
    }
    private Tab studyTab(String url) {
        Tab tab=findStudyTab(url);
        if(tab!=null)return tab;
        tab=new Tab();
        tab.url=url;
        tab.title=Navigation.origin(url);
        tabs.add(tab);
        return tab;
    }
    private void openStudy(StudyData item) {
        if(restricted() || !item.valid())return;
        boolean pair=!item.partner.isEmpty();
        if(siteRoutes.selected(item.url) || (pair && siteRoutes.selected(item.partner))) {
            tip("Open selected sites in Reddy Sites instead.");return;
        }
        if(!StudyData.fits(tabs.size(),findStudyTab(item.url)!=null,!pair || findStudyTab(item.partner)!=null)){
            tip("Close a tab first. Your current tabs are unchanged.");return;
        }
        Tab target=studyTab(item.url);
        if(pair){lecture=target;reference=studyTab(item.partner);}
        select(target);
        if(pair)tip("Space opened. Hold the tab count to switch pages.");
    }
    private boolean switchStudy(){
        if(restricted() || !tabs.contains(lecture) || !tabs.contains(reference))return false;
        select(current==lecture ? reference : lecture);
        return true;
    }
    private void studyEditor(ArrayList<StudyData> items,StudyData original,String source,String partner){
        if(restricted())return;
        boolean pair=!partner.isEmpty();
        Sheet sheet=new Sheet(pair?"Save Space":"Quick note");
        sheet.group(Navigation.origin(source)+(pair?"  +  "+Navigation.origin(partner):""));
        EditText editor=new EditText(this);
        editor.setTextColor(TEXT);editor.setHintTextColor(GRAY);
        editor.setTypeface(inter);editor.setTextSize(17);
        editor.setSingleLine(pair);editor.setMinLines(pair?1:4);
        editor.setSaveEnabled(false);
        editor.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        editor.setImeOptions(EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
        editor.setHint(pair?"Space name":"Write a note or paste a quote");
        editor.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(pair?60:4000)});
        if(original!=null)editor.setText(original.text);
        sheet.list.addView(editor,MATCH,WRAP);
        sheet.group("Saves full HTTPS links in this profile. Avoid sensitive links.");
        sheet.button("Cancel",false,()->{});
        sheet.button("Save",true,()->{
            StudyData entry=new StudyData(editor.getText().toString(),source,partner,original!=null && original.pinned);
            if(!entry.valid() || restricted()){tip("Enter a name or note and use distinct HTTPS links.");return;}
            if(original==null && items.size()>=100){tip("Remove an item before saving another.");return;}
            items.remove(original);
            items.add(0,entry);
            saveStudy(items);
            if(pair)openStudy(entry);else tip("Source note saved");
        });
        sheet.present();
    }
    private void studyItem(ArrayList<StudyData> items,StudyData entry){
        if(restricted())return;
        Sheet sheet=new Sheet(entry.partner.isEmpty()?"Source note":"Space");
        sheet.group(entry.text);
        sheet.group(entry.url+(entry.partner.isEmpty()?"":"\n"+entry.partner));
        sheet.item(entry.partner.isEmpty()?"Open source":"Open both tabs",R.drawable.tabs,true,()->openStudy(entry));
        sheet.item("Edit",R.drawable.text,true,()->studyEditor(items,entry,entry.url,entry.partner));
        sheet.item(entry.pinned?"Unpin":"Pin",R.drawable.pin,true,()->{
            items.set(items.indexOf(entry),new StudyData(entry.text,entry.url,entry.partner,!entry.pinned));
            saveStudy(items);study();
        });
        sheet.item("Share text and source",R.drawable.share,true,()->shareText(entry.text+"\n"+entry.url+"\n"+entry.partner));
        sheet.item("Remove",R.drawable.clear,true,()->{
            items.remove(entry);saveStudy(items);study();
        });
        sheet.present();
    }
    private void study(){
        if(restricted())return;
        ArrayList<StudyData> items=StudyData.read(false,preferences.getString("study.v1",""));
        Sheet sheet=new Sheet("Study");
        boolean source=Navigation.allowed(current.url);
        if(tabs.contains(lecture) && tabs.contains(reference)) {
            sheet.item("Switch paired tab",R.drawable.tabs,true,()->switchStudy());
            sheet.item("Unpair tabs",R.drawable.close,true,()->{lecture=reference=null;study();});
        }
        sheet.item("Quick note",R.drawable.text,source,()->studyEditor(items,null,current.url,""));
        sheet.item("Save tab pair",R.drawable.folder,source,()->{
            Sheet pick=new Sheet("Pair this tab with");
            for(Tab t:tabs)if(t!=current && Navigation.allowed(t.url) && !t.url.equals(current.url)){
                String a=current.url,b=t.url;
                pick.item(Navigation.origin(b)+" · "+t.caption(),R.drawable.tabs,true,()->studyEditor(items,null,a,b));
            }
            if(pick.list.getChildCount()==0)pick.group("Open another HTTPS page first.");
            pick.present();
        });
        boolean running=studyEnd>android.os.SystemClock.elapsedRealtime();
        sheet.item(running?"Stop focus timer":"Focus for 25 minutes",R.drawable.history,true,()->{
            studyEnd=running?0:android.os.SystemClock.elapsedRealtime()+1500000L;
            root.removeCallbacks(studyDone);
            if(!running)root.postDelayed(studyDone,1500000L);
            study();
        });
        if(running) {
            TextView time=sheetText("",18,RED);
            sheet.list.addView(time,MATCH,dp(40));
            time.post(new Runnable(){public void run(){
                if(!sheet.isShowing())return;
                long seconds=Math.max(0,(studyEnd-android.os.SystemClock.elapsedRealtime()+999)/1000);
                time.setText(String.format(java.util.Locale.ROOT,"%02d:%02d",seconds/60,seconds%60));
                if(seconds>0)time.postDelayed(this,1000);
            }});
        }
        sheet.item("Capture and redact",R.drawable.download,canCapture(),this::studyCapture);
        sheet.group("Saved in this profile");
        int start=sheet.list.getChildCount();
        for(StudyData entry:items)
            sheet.item((entry.pinned?"★ ":"")+entry.text+"\n"+Navigation.origin(entry.url),
                entry.partner.isEmpty()?R.drawable.text:R.drawable.folder,true,()->studyItem(items,entry));
        if(!items.isEmpty())filterLinks(sheet,start,"Search notes and Spaces");
        sheet.present();
    }
    private final Runnable studyDone=()->{if(resumed && !restricted())tip("Focus session complete");};
    private static final int SAVE_CAPTURE=812;
    private android.graphics.Bitmap pendingCapture;
    private boolean canCapture(){
        return current!=null && current.web!=null && current.committed && !masked(current) &&
            current.url.equals(current.web.getUrl()) && current.percent==100 &&
            fullscreen==null && floating==null && pipWeb==null && !matches.isShown() && pendingCapture==null;
    }
    private void studyCapture(){
        if(!canCapture())return;
        final Tab tab=current;
        final WebView web=tab.web;
        final int generation=tab.generation;
        web.postDelayed(()->{
            if(!resumed || current!=tab || tab.web!=web || !canCapture() || generation!=tab.generation ||
               !web.isShown() || !web.hasWindowFocus())return;
            int width=web.getWidth(),height=web.getHeight(),y=web.getScrollY();
            if(width<1 || height<1 || (long)width*height>6000000L){tip("Capture size unavailable");return;}
            int[] xy=new int[2];
            web.getLocationInWindow(xy);
            android.graphics.Rect src=new android.graphics.Rect(xy[0],xy[1],xy[0]+width,xy[1]+height);
            android.graphics.Bitmap frame=android.graphics.Bitmap.createBitmap(width,height,android.graphics.Bitmap.Config.ARGB_8888);
            try{
                android.view.PixelCopy.request(getWindow(),src,frame,status->{
                    if(status!=android.view.PixelCopy.SUCCESS || !resumed || current!=tab || web!=tab.web ||
                       generation!=tab.generation || !canCapture() || y!=web.getScrollY() ||
                       width!=web.getWidth() || height!=web.getHeight() || !web.hasWindowFocus()){
                        frame.recycle();return;
                    }
                    editCapture(frame);
                },new android.os.Handler(android.os.Looper.getMainLooper()));
            }catch(IllegalArgumentException unavailable){frame.recycle();tip("Capture unavailable");}
        },240);
    }
    private final class Redactor extends View {
        final android.graphics.Bitmap bitmap;
        final android.graphics.RectF bounds=new android.graphics.RectF();
        final android.graphics.Paint paint=new android.graphics.Paint();
        int x,y;
        boolean mark;
        Redactor(android.graphics.Bitmap source){
            super(MainActivity.this);
            bitmap=source;
            setSaveEnabled(false);
            setContentDescription("Drag across the image to cover an area permanently");
        }
        @Override protected void onDraw(android.graphics.Canvas canvas){
            float scale=Math.min((float)getWidth()/bitmap.getWidth(),(float)getHeight()/bitmap.getHeight());
            float w=bitmap.getWidth()*scale,h=bitmap.getHeight()*scale;
            bounds.set((getWidth()-w)/2,(getHeight()-h)/2,(getWidth()+w)/2,(getHeight()+h)/2);
            canvas.drawBitmap(bitmap,null,bounds,null);
        }
        @Override public boolean onTouchEvent(android.view.MotionEvent e){
            if(bounds.isEmpty())return false;
            int a=Math.max(0,Math.min(bitmap.getWidth(),Math.round((e.getX()-bounds.left)*bitmap.getWidth()/bounds.width())));
            int b=Math.max(0,Math.min(bitmap.getHeight(),Math.round((e.getY()-bounds.top)*bitmap.getHeight()/bounds.height())));
            if(e.getActionMasked()==android.view.MotionEvent.ACTION_DOWN){
                if(!bounds.contains(e.getX(),e.getY()))return false;
                getParent().requestDisallowInterceptTouchEvent(true);
                x=a;y=b;return true;
            }
            if(e.getActionMasked()==android.view.MotionEvent.ACTION_UP){
                paint.setColor(mark?0xffffb12d:Color.BLACK);
                paint.setStyle(mark?android.graphics.Paint.Style.STROKE:android.graphics.Paint.Style.FILL);
                paint.setStrokeWidth(6);
                new android.graphics.Canvas(bitmap).drawRect(Math.min(x,a)-1,Math.min(y,b)-1,Math.max(x,a)+1,Math.max(y,b)+1,paint);
                invalidate();
            }
            return true;
        }
    }
    private void editCapture(android.graphics.Bitmap bitmap){
        Sheet sheet=new Sheet("Edit capture");
        sheet.getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);
        Redactor editor=new Redactor(bitmap);
        sheet.list.addView(editor,MATCH,Math.max(dp(160),root.getHeight()/2));
        CheckBox mode=new CheckBox(this);
        mode.setText("Outline only · does not hide text");
        mode.setTextColor(TEXT);
        mode.setOnCheckedChangeListener((button,on)->editor.mark=on);
        sheet.list.addView(mode,MATCH,dp(46));
        sheet.group("Drag to black out an area. Check every block before saving.");
        sheet.button("Cancel",false,()->{});
        sheet.button("Save PNG",true,()->{
            if(restricted() || pendingCapture!=null)return;
            pendingCapture=bitmap;
            android.content.Intent intent=new android.content.Intent(android.content.Intent.ACTION_CREATE_DOCUMENT)
                .addCategory(android.content.Intent.CATEGORY_OPENABLE).setType("image/png")
                .putExtra(android.content.Intent.EXTRA_TITLE,"Reddy-capture.png");
            try{startActivityForResult(intent,SAVE_CAPTURE);}
            catch(android.content.ActivityNotFoundException e){pendingCapture=null;tip("No file picker available");}
        });
        sheet.present();
    }
    private void finishCapture(int result,android.content.Intent data){
        android.graphics.Bitmap bitmap=pendingCapture;
        pendingCapture=null;
        if(bitmap==null || result!=RESULT_OK || data==null || data.getData()==null ||
           !"content".equals(data.getData().getScheme()) || restricted())return;
        new Thread(()->{
            boolean saved=false;
            try(java.io.OutputStream stream=getContentResolver().openOutputStream(data.getData(),"wt")){
                if(stream!=null)saved=bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,stream);
            }catch(java.io.IOException|RuntimeException e){saved=false;}
            final boolean success=saved;
            runOnUiThread(()->{if(!isDestroyed())tip(success?"Capture saved":"Could not save capture");});
        }).start();
    }
    @Override public boolean onKeyShortcut(int key,KeyEvent event){
        if(key==KeyEvent.KEYCODE_K && (event.isCtrlPressed() || event.isMetaPressed())
            && current!=null && resumed && curtain==null && fullscreen==null && !isInPictureInPictureMode()){
            if(event.getRepeatCount()==0)quickActions();
            return true;
        }
        return super.onKeyShortcut(key,event);
    }

    private void googlePage(String address){
        if(temporary || clearing || current==null)return;
        if(current.url.isEmpty() && current.web==null)navigate(address);
        else openHeld(address,false);
    }
    private void accounts(){
        if(temporary)return;
        Sheet panel=new Sheet("Accounts");
        String chooser="https://accounts.google.com/AccountChooser?continue=";
        String mail=android.net.Uri.encode("https://mail.google.com/");
        panel.group("Google · choose on Google's page");
        panel.item("Choose Gmail account",R.drawable.account_circle,true,()->googlePage(chooser+mail));
        panel.item("Sign in or add account",R.drawable.add,true,()->googlePage("https://accounts.google.com/AddSession?continue="+mail));
        panel.item("Gmail",R.drawable.forward,true,()->googlePage("https://mail.google.com/"));
        panel.item("Choose Drive account",R.drawable.folder,true,()->googlePage(chooser+android.net.Uri.encode("https://drive.google.com/")));
        panel.item("Classroom",R.drawable.tabs,true,()->googlePage("https://classroom.google.com/"));
        panel.item("Meet",R.drawable.media,true,()->googlePage("https://meet.google.com/"));
        panel.item("Open Gmail in Chrome · separate sign-in",R.drawable.forward,true,()->{
            try {
                startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW,
                    android.net.Uri.parse(chooser+mail)).setPackage("com.android.chrome"));
            }catch(android.content.ActivityNotFoundException | SecurityException unavailable){
                tip("Open Gmail in a supported external browser");
            }
        });
        panel.group("Browser · separate tabs and site data");
        panel.item("Switch Reddy profile",R.drawable.account_circle,true,this::profiles);
        panel.present();
    }
    private void quickActions(){
        Sheet s=new Sheet("Quick Actions");
        s.item("New tab",R.drawable.add,true,this::addTab);
        s.item("Search tabs",R.drawable.tabs,true,this::listTabs);
        if(!restricted()){
            s.item("Reopen closed tab",R.drawable.refresh,!closed.isEmpty(),this::reopen);
            s.item("Google accounts and profiles",R.drawable.account_circle,true,this::accounts);
            s.item("Session Spaces",R.drawable.folder,true,this::spaces);
            boolean islands=preferences.getBoolean("islands",false);
            s.item("Tab Islands · "+(islands?"On":"Off"),R.drawable.tabs,true,()->{
                preferences.edit().putBoolean("islands",!islands).apply();
                if(overview!=null)overview.refresh();
                tip(islands?"Normal tab order":"Related sites grouped in Tabs");
            });
            s.item("Downloads",R.drawable.download,true,this::downloads);
            s.item("Wallpapers",R.drawable.settings,true,this::chooseWallpaper);
            if(current.web!=null){
                s.item("Copy clean link",R.drawable.share,Navigation.allowed(current.url),()->copyAddress(SiteFilters.clean(current.url)));
                s.item("Reader",R.drawable.text,true,this::reader);
                s.item("Playback and floating video",R.drawable.media,true,this::playbackMenu);
            }
        }
        if(current.web!=null){
            s.item("Site controls",R.drawable.protect,true,this::siteControls);
            s.item("Find in page",R.drawable.search,true,this::findText);
        }
        if(!temporary){
            s.item("Performance",R.drawable.info,true,this::performance);
            s.item("Settings",R.drawable.settings,true,this::settings);
        }
        filterLinks(s,0,"Search actions");
        s.present();
        s.body.getChildAt(1).requestFocus();
    }

    private void reader(){
        Tab source=current;
        WebView web=source.web;
        if(web==null || restricted() || !source.committed)return;
        int generation=source.generation;
        web.evaluateJavascript("(()=>{let a=document.querySelector('article,main,[role=main]');"+
            "if(!a||a.querySelector('input,textarea,[contenteditable=true]'))return '';"+
            "return a.innerText.trim().slice(0,80000)})()",raw->{
            if(!resumed || current!=source || web!=source.web || generation!=source.generation || restricted())return;
            try{
                Object result=new org.json.JSONTokener(raw==null?"null":raw).nextValue();
                if(!(result instanceof String) || ((String)result).length()<80){tip("No readable article found");return;}
                Sheet s=new Sheet("Reader");
                s.getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);
                s.group(LibraryData.site(source.url));
                TextView article=sheetText((String)result,19,TEXT);
                article.setLineSpacing(dp(3),1.23f);
                article.setTypeface(android.graphics.Typeface.SERIF);
                article.setPadding(dp(12),dp(12),dp(12),dp(32));
                article.setSaveEnabled(false);
                s.list.addView(article,MATCH,WRAP);
                s.present();
            }catch(org.json.JSONException error){tip("Article unavailable");}
        });
    }

    // Explicit local snapshots share this profile's cookies. Never silently replace open forms.
    private void spaces(){
        if(restricted())return;
        Sheet s=new Sheet("Session Spaces");
        s.group("Tab sets share this profile’s sign-ins. Use Profiles for separate site data.");
        s.item("Switch profile",R.drawable.folder,true,this::profiles);
        for(String name:new String[]{"College","Entertainment","Personal"}){
            String key="space."+name;
            Session data=Session.read(preferences.getString(key,""));
            s.group(name+" · "+data.urls.size()+" saved");
            s.item("Save current tabs",R.drawable.star,!clearing,()->
                new AlertDialog.Builder(this).setTitle("Replace "+name+"?")
                .setMessage("Store full addresses, including searches, groups and pins on this device. No page contents or form data.")
                .setNegativeButton("Cancel",null).setPositiveButton("Save",(d,i)->{
                    if(!restricted() && !clearing)preferences.edit().putString(key,snapshot()).apply();
                }).show());
            if(!data.urls.isEmpty()){
                s.item("Open "+name,R.drawable.tabs,!clearing,()->
                    new AlertDialog.Builder(this).setTitle("Switch to "+name+"?")
                    .setMessage("This closes the current tabs. Unsaved forms and page state will be lost.")
                    .setNegativeButton("Cancel",null).setPositiveButton("Switch",(d,i)->{
                        if(restricted() || clearing || savingRestore)return;
                        for(Tab t:tabs)if(t.capture || t.transfer){tip("Finish downloads and calls first");return;}
                        cancelOnline();forgetPhrases();purgePreviews();closed.clear();
                        for(Tab t:tabs)discard(t);
                        tabs.clear(); current=null; appendSession(data);
                    }).show());
                s.item("Forget "+name,R.drawable.clear,true,()->{
                    preferences.edit().remove(key).apply();spaces();
                });
            }
        }
        s.present();
    }

    private void menu() {
        Sheet sheet = new Sheet("Reddy");
        LinearLayout header = (LinearLayout)sheet.heading.getParent();
        TextView switcher = label(identity()+"  ▾",14);
        switcher.setMinWidth(dp(80));
        switcher.setSingleLine(true);switcher.setEllipsize(android.text.TextUtils.TruncateAt.END);
        switcher.setContentDescription("Switch profile · "+profile.label);
        switcher.setBackground(surface(preferences.getInt("profileColor",profile.color),18));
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
        sheet.item("Quick Actions  ·  Ctrl K",R.drawable.search,true,this::quickActions);
        if(page)sheet.item("Find in page",R.drawable.search,true,this::findText);
        if(page)sheet.item("Site controls",R.drawable.protect,true,this::siteControls);

        sheet.group("Tabs");
        if (!temporary) sheet.item("Reopen closed tab",R.drawable.refresh,!closed.isEmpty(),this::reopen);
        if (!temporary) sheet.item("Restore tabs · " + (preferences.getBoolean("restore",false) ? "On" : "Off"),
            R.drawable.tabs,true,this::startup);
        sheet.item("Close tab",R.drawable.close,true,this::closeTab);
        if(page && !restricted()){
            sheet.item("Picture in picture",R.drawable.media,true,this::requestMiniPlayer);
            sheet.item("Save media",R.drawable.download,true,()->syncSaveMedia(current,true));
            sheet.item("Playback",R.drawable.media,true,this::playbackMenu);
        }
        if(!temporary){
            sheet.group("More");
            if(!restricted())sheet.item("Study",R.drawable.folder,true,this::study);
            sheet.item("New private tab",R.drawable.protect,android.os.Build.VERSION.SDK_INT>=28,this::privateTab);
            sheet.item("Add tab to group",R.drawable.folder,true,()->tabTools(current));
            sheet.item("Customize new tab",R.drawable.home,true,this::chooseWallpaper);
            sheet.item("Delete browsing data",R.drawable.clear,true,this::clearSites);
        }
        sheet.button("All tabs",false,this::listTabs);
        sheet.button("New tab",true,this::addTab);
        sheet.present();
    }
    private static final int EXPORT_PROFILE=920, IMPORT_PROFILE=921;
    private boolean archiveBusy;
    private boolean portable(){
        return root!=null && !restricted() && !clearing && !resettingProfile && !isFinishing() && !isDestroyed();
    }
    private void chooseArchive(boolean save){
        if(!portable() || archiveBusy)return;
        android.content.Intent intent=new android.content.Intent(save ?
            android.content.Intent.ACTION_CREATE_DOCUMENT : android.content.Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(android.content.Intent.CATEGORY_OPENABLE);
        intent.setType(save?"application/octet-stream":"*/*");
        if(save)intent.putExtra(android.content.Intent.EXTRA_TITLE,"Reddy-"+profile.label+".reddy");
        try{startActivityForResult(intent,save?EXPORT_PROFILE:IMPORT_PROFILE);}
        catch(android.content.ActivityNotFoundException e){tip("File picker unavailable");}
    }
    private void archivePassword(boolean save,android.net.Uri uri){
        if(!portable() || archiveBusy || uri==null || !"content".equals(uri.getScheme()))return;
        EditText pass=new EditText(new android.view.ContextThemeWrapper(this,android.R.style.Theme_Material_Light));
        pass.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        pass.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        pass.setHint("Passphrase · 12+ characters");
        new AlertDialog.Builder(this,android.R.style.Theme_Material_Light_Dialog_Alert)
            .setTitle(save?"Encrypt "+profile.label+" backup":"Unlock backup")
            .setMessage(save?"Includes full tab URLs, bookmarks, folders, saved history, Study and appearance settings. Keep the password separately. Lost passwords cannot be recovered.":"Review the contents before importing. Only use files you trust.")
            .setView(pass).setNegativeButton("Cancel",null)
            .setPositiveButton(save?"Encrypt":"Review",(d,i)->{
                if(!portable() || archiveBusy)return;
                if(pass.length()<12){tip("Use at least 12 characters. Choose the file again.");return;}
                char[] secret=new char[pass.length()];
                pass.getText().getChars(0,secret.length,secret,0);
                pass.setText("");
                ProfileArchive a=new ProfileArchive();
                if(save){
                    a.links.addAll(saved);a.folders.putAll(folders);a.tabs=snapshot();
                    a.study=preferences.getString("study.v1","");
                    if(preferences.getBoolean("keepHistory",false))a.history=String.join("\n",recent);
                    a.engine=engine().name();a.energy=energySaver;a.wall=Math.min(wallpaper(),2);a.zoom=textSize();
                    a.motion=preferences.getBoolean("tabMotion",true);
                }
                archiveBusy=true;
                new Thread(()->{
                    try{
                        if(save){
                            byte[] bytes=a.seal(secret);
                            try(java.io.OutputStream stream=getContentResolver().openOutputStream(uri,"wt")){
                                stream.write(bytes);
                            }
                            runOnUiThread(()->{if(portable())offerTransfer(uri);});
                        }else{
                            try(java.io.InputStream stream=getContentResolver().openInputStream(uri)){
                                ProfileArchive incoming=ProfileArchive.open(stream,secret);
                                runOnUiThread(()->{if(portable())reviewArchive(incoming);});
                            }
                        }
                    }catch(Exception error){
                        runOnUiThread(()->{if(portable())tip(save?"Backup failed. Check storage and retry.":"Cannot unlock file. Check the file and password.");});
                    }finally{
                        java.util.Arrays.fill(secret,'\0');
                        runOnUiThread(()->archiveBusy=false);
                    }
                },"Reddy archive").start();
            }).show();
    }
    private void offerTransfer(android.net.Uri uri){
        new AlertDialog.Builder(this).setTitle("Encrypted backup saved")
            .setMessage("To move it to another device, choose Quick Share if available. Import the file from Profiles on the other Android device.")
            .setNegativeButton("Done",null).setPositiveButton("Share file",(d,i)->{
                if(!portable())return;
                android.content.Intent send=new android.content.Intent(android.content.Intent.ACTION_SEND)
                    .setType("application/octet-stream").putExtra(android.content.Intent.EXTRA_STREAM,uri)
                    .addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION);
                try{startActivity(android.content.Intent.createChooser(send,"Send encrypted backup"));}
                catch(RuntimeException e){tip("Share the saved file from Files.");}
            }).show();
    }
    private void reviewArchive(ProfileArchive a){
        if(a.linksOnly){
            new AlertDialog.Builder(this).setTitle("Import links into "+profile.label+"?")
                .setMessage("Merge "+a.links.size()+" bookmarks. Settings, history and tabs stay unchanged.")
                .setNegativeButton("Cancel",null).setPositiveButton("Import",(d,i)->{
                    if(!portable())return;
                    saved.addAll(a.links);
                    preferences.edit().putStringSet("bookmarks",new HashSet<>(saved)).apply();
                    renderControls();tip("Bookmarks merged");
                }).show();
            return;
        }
        boolean keep=preferences.getBoolean("keepHistory",false);
        int count=Session.read(a.tabs).urls.size();
        new AlertDialog.Builder(this).setTitle("Import into "+profile.label+"?")
            .setMessage("Merge "+a.links.size()+" bookmarks. Replace Study ("+StudyData.read(false,a.study).size()+" items), saved tab backup ("+count+" tabs), engine, text size, built-in background, motion and Energy Saver."+
                (keep?" Replace saved history.":" History import is off.")+" Open tabs stay open. Use Restore backup to open the imported tabs.")
            .setNegativeButton("Cancel",null).setPositiveButton("Import",(d,i)->{
                if(!portable())return;
                saved.addAll(a.links);
                for(java.util.Map.Entry<String,String> e:a.folders.entrySet())folders.putIfAbsent(e.getKey(),e.getValue());
                SharedPreferences.Editor edit=preferences.edit().putStringSet("bookmarks",new HashSet<>(saved))
                    .putStringSet("folders",LibraryData.encode(folders)).putString("backup",a.tabs)
                    .putString("study.v1",a.study).putString("engine",a.engine).putInt("textSize",a.zoom)
                    .putInt("wallpaper",a.wall).putBoolean("tabMotion",a.motion).putBoolean("energySaver",a.energy);
                if(keep && preferences.getBoolean("keepHistory",false)){
                    recent.clear();recent.addAll(LibraryData.read(a.history));edit.putString("recent",a.history);
                }
                edit.apply();
                energySaver=a.energy;
                for(Tab tab:tabs)if(tab.web!=null)tab.web.getSettings().setTextZoom(zoomFor(LibraryData.site(tab.url)));
                if(search!=null)search.setText("Search "+engine().label);
                scheduleCheck();scheduleMedia();applyWallpaper();renderControls();
                tip("Profile imported. Open Profiles to restore saved tabs.");
            }).show();
    }

    private boolean checkingBuild;
    private void updates(){
        if(!portable())return;
        boolean auto=preferences.getBoolean("releaseCheck",false);
        new AlertDialog.Builder(this).setTitle("Browser updates")
            .setMessage("Check GitHub for published releases. GitHub receives your IP address. Installation requires confirmation in Android. Keep your data if Android rejects a signature change. Do not uninstall.")
            .setNegativeButton("Cancel",null)
            .setNeutralButton(auto?"Disable daily check":"Enable daily check",(d,i)->{
                preferences.edit().putBoolean("releaseCheck",!auto).apply();
                if(!auto)checkRelease(true);
            }).setPositiveButton("Check now",(d,i)->checkRelease(true)).show();
    }
    private void checkRelease(boolean manual){
        if(!portable() || checkingBuild)return;
        long now=System.currentTimeMillis();
        long last=preferences.getLong("releaseTime",0L);
        if(!manual && (!preferences.getBoolean("releaseCheck",false) || (now>=last && now-last<86400000L)))return;
        checkingBuild=true;
        preferences.edit().putLong("releaseTime",now).apply();
        new Thread(()->{
            javax.net.ssl.HttpsURLConnection conn=null;
            try{
                conn=(javax.net.ssl.HttpsURLConnection)new java.net.URL("https://api.github.com/repos/gowthamrdyy/Reddy-browser/releases?per_page=8").openConnection();
                conn.setConnectTimeout(5000);conn.setReadTimeout(6000);conn.setInstanceFollowRedirects(false);
                conn.setRequestProperty("User-Agent","Reddy-Update-Check");
                if(conn.getResponseCode()!=200)throw new java.io.IOException();
                java.io.ByteArrayOutputStream data=new java.io.ByteArrayOutputStream();
                try(java.io.InputStream input=conn.getInputStream()){
                    byte[] chunk=new byte[8192];
                    for(int n;(n=input.read(chunk))!=-1;){
                        if(data.size()+n>1048576)throw new java.io.IOException();
                        data.write(chunk,0,n);
                    }
                }
                org.json.JSONArray rows=new org.json.JSONArray(data.toString("UTF-8"));
                String currentVersion=getPackageManager().getPackageInfo(getPackageName(),0).versionName;
                String latest=currentVersion;
                for(int i=0;i<rows.length();i++){
                    org.json.JSONObject row=rows.getJSONObject(i);
                    String tag=row.optString("tag_name");
                    if(row.optBoolean("draft") || row.optBoolean("prerelease") || tag.contains("-") || !tag.startsWith("v") || !ReleaseVersion.newer(tag.substring(1),latest))continue;
                    org.json.JSONArray assets=row.getJSONArray("assets");
                    for(int j=0;j<assets.length();j++){
                        org.json.JSONObject asset=assets.getJSONObject(j);
                        if("Reddy-Android.apk".equals(asset.optString("name")) && "uploaded".equals(asset.optString("state")) && asset.optLong("size")>0)
                            latest=tag.substring(1);
                    }
                }
                String result=latest;
                runOnUiThread(()->{
                    if(!portable() || !resumed || (!manual && !preferences.getBoolean("releaseCheck",false)))return;
                    if(result.equals(currentVersion)){if(manual)tip("No newer published APK found");return;}
                    new AlertDialog.Builder(this).setTitle("Reddy "+result+" available")
                        .setMessage("Review the release notes and checksums before installing. Back up your profile first.")
                        .setNegativeButton("Later",null).setPositiveButton("View release",(d,i)->{
                            if(!portable())return;
                            android.net.Uri page=android.net.Uri.parse("https://github.com/gowthamrdyy/Reddy-browser/releases/tag/v"+result);
                            try { startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW,page)); }
                            catch(android.content.ActivityNotFoundException e){tip("Open the release in a browser that supports APK downloads.");}
                        }).show();
                });
            }catch(Exception error){
                if(manual)runOnUiThread(()->{if(portable())tip("GitHub update check unavailable");});
            }finally{
                if(conn!=null)conn.disconnect();
                runOnUiThread(()->checkingBuild=false);
            }
        },"Reddy release check").start();
    }

    private void about() {
        new AlertDialog.Builder(this,android.R.style.Theme_Material_Light_Dialog_Alert).setTitle("Reddy 1.0.0 · Stable")
            .setMessage("Created by Gowtham Sree Charan Reddy\n\nUses Android System WebView. Searches go to " + engine().label + ". Websites may store data. Local ad and tracker filters are on by default. Avoid sensitive browsing.")
            .setPositiveButton("OK",null).show();
    }
    // Ask Android for the fastest available same-resolution cadence only while
    // interacting. A zero preference returns control to the OS (including PiP).
    private final Runnable resetCadence=()->setCadence(0f);
    private void setCadence(float hz){
        android.view.WindowManager.LayoutParams params=getWindow().getAttributes();
        if(params.preferredRefreshRate!=hz){
            params.preferredRefreshRate=hz;
            getWindow().setAttributes(params);
        }
    }
    @Override public boolean dispatchTouchEvent(android.view.MotionEvent e){
        if(root!=null && android.os.Build.VERSION.SDK_INT>=30){
            int action=e.getActionMasked();
            if(action==android.view.MotionEvent.ACTION_DOWN){
                root.removeCallbacks(resetCadence);
                android.view.Display display=root.getDisplay();
                android.os.PowerManager power=getSystemService(android.os.PowerManager.class);
                if(display!=null && (power==null || !power.isPowerSaveMode()) && !isInPictureInPictureMode() && animateTabs()){
                    android.view.Display.Mode currentMode=display.getMode();
                    float hz=0;
                    for(android.view.Display.Mode mode:display.getSupportedModes())
                        if(mode.getPhysicalWidth()==currentMode.getPhysicalWidth() &&
                           mode.getPhysicalHeight()==currentMode.getPhysicalHeight())
                            hz=Math.max(hz,mode.getRefreshRate());
                    if(hz>60f)setCadence(hz);
                }
            }else if(action==android.view.MotionEvent.ACTION_UP || action==android.view.MotionEvent.ACTION_CANCEL){
                root.removeCallbacks(resetCadence);
                root.postDelayed(resetCadence,850);
            }
        }
        return super.dispatchTouchEvent(e);
    }
    @Override protected void onPause() {
        ++sampleEpoch;
        if(floating!=null)unfloat();
        if(root!=null)root.removeCallbacks(resetCadence);
        setCadence(0f);
        forgetPhrases();
        cancelOnline();
        if (current != null && current.web != null && !isInPictureInPictureMode() &&
            (!backgroundPlay || restricted()) && !current.capture) current.web.onPause();
        if(root!=null)root.removeCallbacks(mediaCheck);
        resumed=false;scheduleCheck();
        super.onPause();
    }
    @Override protected void onResume() {
        super.onResume();
        if(root!=null)root.removeCallbacks(expireSession);
        if(temporary && expireAway && privateLeftAt>=0 &&
                android.os.SystemClock.elapsedRealtime()-privateLeftAt>=300000L){
            finishAndRemoveTask();return;
        }
        privateLeftAt=-1;
        if(!isInPictureInPictureMode())endPipLayout();
        resumed=true;scheduleCurtain();scheduleCheck();scheduleMedia();
        if(portable() && preferences.getBoolean("releaseCheck",false))checkRelease(false);
        if (current != null && current.web != null) {
            current.web.onResume();
            current.web.postDelayed(current.settledScroll,300);
        }
    }
    @Override protected void onStop() {
        super.onStop();
        if(awaiting!=null)awaiting.finish(false);
        ++pipGeneration;
        purgePreviews();
        if (root==null || isChangingConfigurations() || resettingProfile) return;
        if (temporary && closeOnBackground) finishAndRemoveTask();
        else if(temporary && expireAway){
            privateLeftAt=android.os.SystemClock.elapsedRealtime();
            root.postDelayed(expireSession,300000L);
        }
        else if (!temporary && preferences.getBoolean("locked",false)) {
            remember();
            finish();
        }
    }
    @Override protected void onDestroy() {
        cancelOnline();
        if(unlockSignal!=null)unlockSignal.cancel();
        suggestWorker.shutdownNow();
        if(root!=null){root.removeCallbacks(expireSession);root.removeCallbacks(studyDone);root.removeCallbacks(coverIdle);}
        if(curtain!=null)curtain.dismiss();
        pendingCapture=null;
        if (temporary && root!=null && isFinishing()) {
            CookieManager.getInstance().removeAllCookies(null);
            WebStorage.getInstance().deleteAllData();
        }
        endPipLayout();
        leaveFullScreen();
        if(overview!=null){overview.dismiss();overview=null;}
        for (Tab tab:tabs) discard(tab);
        super.onDestroy();
    }
}
