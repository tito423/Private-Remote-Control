package app.privateserver.mobile;

import android.app.*;
import android.content.*;
import android.content.res.*;
import android.database.Cursor;
import android.graphics.*;
import android.net.Uri;
import android.os.*;
import android.provider.DocumentsContract;
import android.provider.OpenableColumns;
import android.text.*;
import android.view.*;
import android.widget.*;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import org.json.*;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import static app.privateserver.mobile.Design.*;

public final class MainActivity extends LocalizedActivity {
    // Server error text used to decide when to offer pairing.
    private static final String SERVER_NOT_PAIRED = "غير مقترن";
    private static final String SUPPORT_URL = "https://paypal.me/Tito320";
    private static final int PAGE_LIMIT = 200;
    private static final int REQ_UAC_NOTIFICATIONS = 202;
    private static final int REQ_TAILNET_NOTIFICATIONS = 203;
    private static final int REQ_APP_LOCK = 204, REQ_UPLOAD_FOLDER = 104;
    /** Id of the finished download a notification asks to open. */
    static final String OPEN_TRANSFER = "openTransfer";
    /** Paired laptop address a notification asks to open. */
    static final String EXTRA_LAPTOP = "address";
    private final ExecutorService workers = Executors.newFixedThreadPool(4);
    private final ExecutorService connections = Executors.newCachedThreadPool();
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final FileThumbnails thumbnails = new FileThumbnails();
    private String address, page = "home", root = "", path = "", search = "", filter = "", status = "";
    private String sortField = "name", sortDir = "asc";
    private boolean connecting, connected, privateRoute, driveReady, desktopReady, searching, gridMode, manualGridChoice;
    private boolean trustedPhone, togglingLaptopTheme;
    private String laptopThemeMode = "";
    private LinearLayout laptopThemeButton;
    private TaskRollbackPanel taskRollbacks;
    private boolean resumed;
    private int laptopThemeRevision;
    private JSONArray folders = new JSONArray();
    private final List<JSONObject> currentItems = new ArrayList<>();
    private final List<FastScrollBar.Section> currentSections = new ArrayList<>();
    private int totalEntries, filteredEntries, nextCursor;
    private boolean hasMore, loadingPage;
    private LinearLayout content, filterBar;
    private RecyclerView fileRecycler;
    private FileListAdapter fileAdapter;
    private FastScrollBar fastScrollBar;
    private TextView emptyNotice, countSummary, sortButton, viewModeButton;
    private EditText searchInput;
    private JSONObject selection;
    private LinearLayout selectionBar;
    /** The transfers page updates in place, so a tap or a scroll is never lost to a progress report. */
    private final Map<String, TransferCard> transferCards = new HashMap<>();
    private String shownTransfers = "", transferToOpen;
    private String uploadRoot, uploadPath, uploadAddress, downloadAddress, uacPermissionAddress;
    private int generation, completed, connectionAttempt;
    private final Runnable debouncedSearch = () -> loadPage(0, false);
    private final BroadcastReceiver changes = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            if ("jobs".equals(page)) refreshJobs();
            if ("files".equals(page) && completed != completeCount() && !selecting()) {
                completed = completeCount();
                load();
            }
        }
    };

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        DeviceAuth.init(this);
        Design.applyTheme(this);
        AppSettings.migrateLaptops(getPreferences(0).getString("address", ""));
        if (state == null) selectRequestedLaptop(getIntent());
        address = AppSettings.currentLaptop();
        if (state != null) {
            if (address.equals(state.getString("address", address))) {
                page = state.getString("page", "home");
                root = state.getString("root", "");
                path = state.getString("path", "");
            }
            uploadRoot = state.getString("uploadRoot");
            uploadPath = state.getString("uploadPath");
            uploadAddress = state.getString("uploadAddress");
            downloadAddress = state.getString("downloadAddress");
            uacPermissionAddress = state.getString("uacPermissionAddress");
            try { selection = new JSONObject(state.getString("selection", "")); } catch (Exception ignored) {}
        }
        if (getIntent().getBooleanExtra("transfers", false)) page = "jobs";
        if (state == null) transferToOpen = getIntent().getStringExtra(OPEN_TRANSFER);
        if (state == null) receiveShare(getIntent());
        PhoneFiles.deleteOldCopies(this);
        IntentFilter update = new IntentFilter(Transfers.CHANGED);
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(changes, update, RECEIVER_NOT_EXPORTED);
        else registerReceiver(changes, update);
        completed = completeCount();
        render();
        connect();
        offerSharedFiles();
        watchNetwork();
        if (state == null && address.isEmpty()) addLaptop();
    }

    private android.net.ConnectivityManager.NetworkCallback networkWatcher;
    private boolean firstResume = true;
    private boolean waitingForTailscale;

    private void watchNetwork() {
        android.net.ConnectivityManager manager = getSystemService(android.net.ConnectivityManager.class);
        if (manager == null) return;
        networkWatcher = new android.net.ConnectivityManager.NetworkCallback() {
            @Override public void onAvailable(android.net.Network network) {
                ui.postDelayed(() -> {
                    if (!connected && !connecting && !address.isEmpty() && AppSettings.autoReconnect() && !isFinishing()) connect();
                },1500);
            }
        };
        try { manager.registerDefaultNetworkCallback(networkWatcher); } catch (Exception ignored) { networkWatcher = null; }
    }

    @Override protected void onResume() {
        super.onResume();
        resumed = true;
        if (taskRollbacks != null && !AppLock.locked(this)) taskRollbacks.resume();
        UacAlerts.resume(this);
        Transfers.recover(this);
        openFinishedTransfer();
        if (waitingForTailscale && TailscaleApp.installed(this) && !AppLock.locked(this)) {
            waitingForTailscale = false;
            askLaptop();
        }
        if (!address.equals(AppSettings.currentLaptop())) {
            reconnectToCurrent();
            firstResume = false;
            return;
        }
        if (firstResume) { firstResume = false; return; }
        if (connected && trustedPhone && !address.isEmpty()) fetchLaptopTheme(address);
        if (!connected && !connecting && !address.isEmpty() && AppSettings.autoReconnect()) connect();
    }

    @Override protected void onPause() {
        resumed = false;
        if (taskRollbacks != null) taskRollbacks.pause();
        super.onPause();
    }

    @Override protected void onSaveInstanceState(Bundle bundle) {
        super.onSaveInstanceState(bundle);
        bundle.putString("page",page); bundle.putString("root",root); bundle.putString("path",path);
        bundle.putString("address",address);
        bundle.putString("uploadRoot",uploadRoot); bundle.putString("uploadPath",uploadPath);
        bundle.putString("uploadAddress",uploadAddress); bundle.putString("downloadAddress",downloadAddress);
        bundle.putString("uacPermissionAddress",uacPermissionAddress);
        if (selection != null) bundle.putString("selection",selection.toString());
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        selectRequestedLaptop(intent);
        if (!address.equals(AppSettings.currentLaptop())) reconnectToCurrent();
        else if (intent != null && intent.hasExtra(EXTRA_LAPTOP) && !connected && !connecting && !address.isEmpty()) connect();
        if (intent != null && intent.getBooleanExtra("transfers",false)) go("jobs");
        transferToOpen = intent == null ? null : intent.getStringExtra(OPEN_TRANSFER);
        receiveShare(intent);
        offerSharedFiles();
    }

    private static void selectRequestedLaptop(Intent intent) {
        if (intent == null) return;
        String requested = intent.getStringExtra(EXTRA_LAPTOP);
        if (requested != null && AppSettings.laptop(requested) != null) {
            AppSettings.selectLaptop(requested);
        }
    }

    // ==================== Share INTO Private Remote Control (save on the laptop) ====================

    private final ArrayList<Uri> sharedIn = new ArrayList<>();
    private String sharedText;

    private void receiveShare(Intent intent) {
        if (intent == null) return;
        String action = intent.getAction();
        if (!Intent.ACTION_SEND.equals(action) && !Intent.ACTION_SEND_MULTIPLE.equals(action)) return;
        sharedIn.clear(); sharedText = null;
        if (Intent.ACTION_SEND_MULTIPLE.equals(action)) {
            ArrayList<Uri> many = intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM);
            if (many != null) sharedIn.addAll(many);
        } else {
            Uri one = intent.getParcelableExtra(Intent.EXTRA_STREAM);
            if (one != null) sharedIn.add(one);
            else {
                CharSequence text = intent.getCharSequenceExtra(Intent.EXTRA_TEXT);
                if (text != null && text.length() > 0) sharedText = text.toString();
            }
        }
        // Keep each grant where the provider allows it; otherwise a private copy is made on save.
        for (Uri uri : sharedIn) {
            try { getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION); }
            catch (Exception notPersistable) { }
        }
        setIntent(new Intent(this, MainActivity.class));
    }

    private void offerSharedFiles() {
        if (sharedIn.isEmpty() && sharedText == null) return;
        List<Uri> files = new ArrayList<>(sharedIn);
        String text = sharedText;
        sharedIn.clear(); sharedText = null;
        List<AppSettings.Laptop> laptops = AppSettings.laptops();
        if (laptops.isEmpty()) {
            toast(getString(R.string.set_computer_address_first));
        } else if (laptops.size() == 1) {
            offerShareFolders(laptops.get(0), files, text);
        } else {
            String[] names = new String[laptops.size()];
            for (int i = 0; i < names.length; i++) names[i] = laptops.get(i).name;
            menu(getString(R.string.share_pick_laptop), names, i -> offerShareFolders(laptops.get(i), files, text));
        }
    }

    private void offerShareFolders(AppSettings.Laptop laptop, List<Uri> files, String text) {
        if (!DeviceAuth.paired(laptop.address)) {
            toast(getString(R.string.save_to_laptop_not_allowed));
            return;
        }
        Remote remote = new Remote(laptop.address);
        work(remote::details, data -> showShareFolders(remote, data, files, text), this::toast);
    }

    private void showShareFolders(Remote remote, JSONObject data, List<Uri> files, String text) {
        JSONArray roots = data.optJSONArray("roots");
        List<JSONObject> targets = new ArrayList<>();
        for (int index = 0; roots != null && index < roots.length(); index++) {
            JSONObject root = roots.optJSONObject(index);
            if (root != null && root.optBoolean("writable")) targets.add(root);
        }
        if (!data.optBoolean("remote") || !data.optBoolean("deviceTrusted") || targets.isEmpty()) {
            toast(getString(R.string.save_to_laptop_not_allowed));
            return;
        }
        int count = text != null ? 1 : files.size();
        String[] names = new String[targets.size()];
        for (int index = 0; index < names.length; index++) names[index] = targets.get(index).optString("label");
        dialogBuilder().setTitle(getString(R.string.save_to_laptop_title, count))
            .setItems(names, (window, which) -> saveShared(remote, targets.get(which).optString("id"), files, text))
            .setNegativeButton(getString(R.string.cancel), null)
            .show();
    }

    private void saveShared(Remote remote, String target, List<Uri> files, String text) {
        final String folder = getString(R.string.from_phone_folder);
        work(() -> {
            try { remote.post("mkdir", Remote.object("root", target, "path", "", "name", folder)); }
            catch (Exception exists) { }
            JSONArray jobs = new JSONArray();
            if (text != null) jobs.put(PhoneFiles.textJob(this, remote.base, target, folder, text));
            for (Uri uri : files) jobs.put(PhoneFiles.uploadJob(this, remote.base, target, folder, uri));
            return Remote.object("jobs", jobs);
        }, result -> {
            JSONArray jobs = result.optJSONArray("jobs");
            for (int index = 0; jobs != null && index < jobs.length(); index++) queue(jobs.optJSONObject(index));
            toast(getString(R.string.saving_to_laptop, jobs == null ? 0 : jobs.length()));
            go("jobs");
        }, this::toast);
    }

    @Override public void onConfigurationChanged(Configuration state) { super.onConfigurationChanged(state); render(); }

    @Override public void onTrimMemory(int level) {
        super.onTrimMemory(level);
        if (level >= TRIM_MEMORY_RUNNING_LOW) thumbnails.trim();
    }

    @Override protected void onDestroy() {
        closeTaskRollbacks();
        ui.removeCallbacksAndMessages(null);
        if (networkWatcher != null) {
            try { getSystemService(android.net.ConnectivityManager.class).unregisterNetworkCallback(networkWatcher); } catch (Exception ignored) {}
        }
        unregisterReceiver(changes);
        thumbnails.shutdown();
        workers.shutdownNow();
        connections.shutdownNow();
        super.onDestroy();
    }

    @Override public void onBackPressed() {
        if (selecting()) { select(new ArrayList<>()); return; }
        if (searching) {
            searching = false;
            search = "";
            ui.removeCallbacks(debouncedSearch);
            render();
            loadPage(0, false);
        } else if ("files".equals(page) && !root.isEmpty()) {
            if (path.isEmpty()) openExplorer(); else open(root,parent(path));
        }
        else if (!"home".equals(page)) go("home");
        else super.onBackPressed();
    }

    private int completeCount() {
        int count = 0;
        JSONArray jobs = Transfers.read(this);
        for (int index = 0; index < jobs.length(); index++) {
            JSONObject job = jobs.optJSONObject(index);
            if (job.optString("direction").startsWith("up") && "done".equals(job.optString("state"))) count++;
        }
        return count;
    }

    private void connect() {
        if (address.isEmpty()) return;
        String endpoint = address;
        int attempt = ++connectionAttempt;
        connecting = true;
        status = "";
        render();
        work(connections, () -> new Remote(endpoint).details(AppSettings.timeout(Remote.CONNECT_CHECK_MS)), data -> {
            if (attempt != connectionAttempt || !endpoint.equals(address)) return;
            adoptLaptopName(endpoint, data);
            folders = data.optJSONArray("roots");
            if (folders == null) folders = new JSONArray();
            connecting = false;
            connected = true;
            privateRoute = data.optBoolean("remote");
            trustedPhone = privateRoute && data.optBoolean("deviceTrusted");
            laptopThemeMode = trustedPhone ? AppSettings.laptopTheme(endpoint) : "";
            closeTaskRollbacks();
            if (trustedPhone) {
                taskRollbacks = new TaskRollbackPanel(this, new TasksApi(endpoint), workers, this::toast, () -> {});
                if (resumed && !AppLock.locked(this)) taskRollbacks.resume();
            }
            driveReady = data.optBoolean("driveConnected");
            desktopReady = data.optBoolean("desktopReady");
            status = "";
            render();
            load();
            if (trustedPhone) {
                startTrustedNotifications();
                fetchLaptopTheme(endpoint);
            }
        }, error -> {
            if (attempt != connectionAttempt || !endpoint.equals(address)) return;
            forgetConnection();
            status = error;
            render();
        });
    }

    private void closeTaskRollbacks() {
        if (taskRollbacks != null) taskRollbacks.close();
        taskRollbacks = null;
    }

    private void forgetConnection() {
        closeTaskRollbacks();
        laptopThemeRevision++;
        connecting = connected = privateRoute = driveReady = desktopReady = trustedPhone = togglingLaptopTheme = false;
        laptopThemeMode = "";
        folders = new JSONArray();
    }

    private void reconnectNow() {
        forgetConnection();
        connect();
    }

    private Remote remote() { return new Remote(address); }
    private void open(String id, String location) { root = id; path = location; go("files"); }
    private void openExplorer() { open("",""); }

    private void go(String next) {
        generation++;
        ui.removeCallbacks(debouncedSearch);
        page = next; search = ""; filter = ""; status = ""; searching = false;
        gridMode = false; manualGridChoice = false;
        sortField = "name"; sortDir = "asc";
        currentItems.clear();
        currentSections.clear();
        totalEntries = filteredEntries = nextCursor = 0;
        hasMore = loadingPage = false;
        if (connected) { render(); load(); }
        else if (address.isEmpty()) render();
        else connect();
    }

    private void load() {
        loadPage(0, false);
    }

    private void loadPage(int cursor, boolean append) {
        boolean trash = "trash".equals(page);
        if (!connected || (!trash && (!"files".equals(page) || root.isEmpty()))) return;
        if (append && (loadingPage || !hasMore || trash)) return;
        final String selected = root, location = path, activeFilter = filter, activeSearch = search.trim();
        final String activeSort = sortField, activeDir = sortDir;
        final Remote source = remote();
        final int request = append ? generation : ++generation;
        loadingPage = true;
        if (append && fileAdapter != null) fileAdapter.setShowFooter(true);
        if (!append && currentItems.isEmpty()) {
            status = getString(R.string.opening_files);
            updateEmptyOverlay();
        }
        workers.execute(() -> {
            try {
                if (trash) {
                    JSONArray array = source.trash();
                    List<JSONObject> nextList = new ArrayList<>(array.length());
                    for (int i = 0; i < array.length(); i++) {
                        JSONObject item = array.optJSONObject(i);
                        if (item != null) nextList.add(item);
                    }
                    runOnUiThread(() -> {
                        if (isDestroyed() || isFinishing() || request != generation) return;
                        loadingPage = false;
                        status = "";
                        totalEntries = filteredEntries = nextList.size();
                        hasMore = false;
                        nextCursor = 0;
                        currentItems.clear();
                        currentItems.addAll(nextList);
                        currentSections.clear();
                        applyListUpdate(nextList, null, false);
                    });
                    return;
                }
                JSONObject response = source.listPage(selected, location, activeFilter, activeSearch, activeSort, activeDir, cursor, PAGE_LIMIT);
                JSONArray array = response.optJSONArray("items");
                List<JSONObject> pageItems = new ArrayList<>(array == null ? 0 : array.length());
                if (array != null) {
                    for (int i = 0; i < array.length(); i++) {
                        JSONObject item = array.optJSONObject(i);
                        if (item != null) pageItems.add(item);
                    }
                }
                List<JSONObject> nextList = pageItems;
                List<FastScrollBar.Section> sections = new ArrayList<>();
                JSONArray idx = response.optJSONArray("index");
                if (idx != null) {
                    for (int i = 0; i < idx.length(); i++) {
                        JSONObject s = idx.optJSONObject(i);
                        if (s != null) sections.add(new FastScrollBar.Section(s.optString("label"), s.optInt("offset")));
                    }
                }
                int respTotal = response.optInt("total", nextList.size());
                int respFiltered = response.optInt("filtered", nextList.size());
                boolean respHasMore = response.optBoolean("hasMore", false);
                int respNext = response.optInt("nextCursor", nextList.size());
                runOnUiThread(() -> {
                    if (isDestroyed() || isFinishing() || request != generation) return;
                    loadingPage = false;
                    status = "";
                    totalEntries = respTotal;
                    filteredEntries = respFiltered;
                    hasMore = respHasMore;
                    nextCursor = respNext;
                    if (!append) {
                        currentItems.clear();
                        currentSections.clear();
                        currentSections.addAll(sections);
                    }
                    currentItems.addAll(pageItems);
                    if (append && fileAdapter != null) {
                        fileAdapter.appendPage(pageItems);
                        if (fastScrollBar != null) fastScrollBar.updateData(filteredEntries, currentSections);
                        updateEmptyOverlay();
                    } else {
                        applyListUpdate(new ArrayList<>(currentItems), null, true);
                    }
                });
            } catch (Exception error) {
                String explained = Remote.explain(this, error);
                runOnUiThread(() -> {
                    if (isDestroyed() || isFinishing() || request != generation) return;
                    loadingPage = false;
                    if (fileAdapter != null) fileAdapter.setShowFooter(false);
                    if (append) toast(explained);
                    else { status = explained; updateEmptyOverlay(); }
                });
            }
        });
    }

    private void applyListUpdate(List<JSONObject> nextList, DiffUtil.DiffResult diff, boolean resetScroll) {
        if (fileAdapter != null) {
            fileAdapter.setShowFooter(false);
            fileAdapter.configure(remote(), "trash".equals(page), gridMode);
            if (diff == null) fileAdapter.replaceAll(nextList);
            else fileAdapter.applyDiff(nextList, diff);
        }
        if (resetScroll && fileRecycler != null) fileRecycler.scrollToPosition(0);
        if (fastScrollBar != null) fastScrollBar.updateData(filteredEntries, currentSections);
        if (countSummary != null) {
            if (filteredEntries == totalEntries) {
                countSummary.setText(totalEntries == 0 ? "" : getResources().getQuantityString(R.plurals.item_count, totalEntries, totalEntries));
            } else {
                countSummary.setText(getString(R.string.filtered_item_count, filteredEntries, totalEntries));
            }
        }
        updateEmptyOverlay();
    }

    private void updateEmptyOverlay() {
        if (emptyNotice == null) return;
        if (!status.isEmpty() && currentItems.isEmpty()) {
            emptyNotice.setText(status);
            emptyNotice.setVisibility(View.VISIBLE);
        } else if (currentItems.isEmpty() && !loadingPage) {
            emptyNotice.setText("trash".equals(page) ? getString(R.string.trash_empty) : getString(R.string.no_files_here));
            emptyNotice.setVisibility(View.VISIBLE);
        } else {
            emptyNotice.setVisibility(View.GONE);
        }
    }

    private int d(float amount) { return dp(this,amount); }
    private boolean compact() {
        Configuration device = getResources().getConfiguration();
        return device.screenWidthDp > device.screenHeightDp && device.screenHeightDp < 470;
    }
    private LinearLayout column() { return container(LinearLayout.VERTICAL); }
    private LinearLayout row() { return container(LinearLayout.HORIZONTAL); }
    private LinearLayout container(int direction) {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(direction);
        layout.setLayoutDirection(getResources().getConfiguration().getLayoutDirection());
        if (direction == LinearLayout.HORIZONTAL) layout.setGravity(Gravity.CENTER_VERTICAL);
        return layout;
    }

    private void space(LinearLayout group,int height) { group.addView(new View(this),-1,d(height)); }
    private void full(LinearLayout group, View child, int height) { group.addView(child,-1,height < 0 ? height : d(height)); }
    private void pad(View view,int x,int y) { view.setPadding(d(x),d(y),d(x),d(y)); }
    private void weighted(LinearLayout group, View view, int height, int end) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0,height < 0 ? height : d(height),1);
        params.setMarginEnd(d(end));
        group.addView(view,params);
    }

    private TextView text(String value, float size, int color, boolean bold) {
        TextView text = new TextView(this);
        text.setText(value);
        text.setTextSize(size);
        text.setTextColor(color);
        text.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        text.setTextDirection(View.TEXT_DIRECTION_FIRST_STRONG);
        text.setIncludeFontPadding(false);
        text.setLineSpacing(d(3),1);
        if (bold) text.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        return text;
    }

    private FrameLayout glyph(String icon,int ink,int fill,int symbol) {
        FrameLayout frame = new FrameLayout(this);
        frame.setBackground(shape(this,fill,13,0));
        frame.addView(new Icon(this,icon,ink),new FrameLayout.LayoutParams(d(symbol),d(symbol),Gravity.CENTER));
        return frame;
    }

    private View small(String icon,String title,Runnable tap) {
        FrameLayout frame = glyph(icon,INK,RAISED,20);
        button(frame,RAISED,14,LINE);
        frame.setContentDescription(title);
        frame.setFocusable(true);
        frame.setOnClickListener(view -> tap.run());
        return frame;
    }

    private View action(String icon,String title,boolean accent,Runnable tap) {
        LinearLayout view = row();
        view.setGravity(Gravity.CENTER);
        pad(view,7,4);
        int color = accent ? DARK : INK;
        if (icon != null) view.addView(new Icon(this,icon,color),d(18),d(18));
        TextView label = text(title,14,color,true);
        if (icon != null) pad(label,6,0);
        view.addView(label);
        button(view,accent ? LIME : RAISED,14,accent ? 0 : LINE);
        view.setFocusable(true);
        view.setContentDescription(title);
        view.setOnClickListener(child -> tap.run());
        return view;
    }

    private void pair(View first,View second) {
        LinearLayout actions = row();
        weighted(actions,first,48,8);
        weighted(actions,second,48,0);
        full(content,actions,-2);
    }

    private void heading(String title,String subtitle) {
        LinearLayout line = row();
        weighted(line,text(title,22,INK,true),-2,7);
        if (!subtitle.isEmpty()) line.addView(text(subtitle,12,MUTED,false));
        full(content,line,-2);
    }

    private void render() {
        LinearLayout shell = column();
        shell.setBackgroundColor(BG);
        LinearLayout bar = row();
        pad(bar,19,10);
        bar.addView(glyph("shield",LIME,RAISED,20),d(42),d(42));
        TextView wordmark = text(getString(R.string.app_name),23,INK,true);
        wordmark.setMaxLines(1);
        wordmark.setEllipsize(TextUtils.TruncateAt.END);
        wordmark.setAutoSizeTextTypeUniformWithConfiguration(15,23,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        wordmark.setTextDirection(View.TEXT_DIRECTION_LTR);
        wordmark.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        wordmark.setPaddingRelative(d(10),0,d(8),0);
        weighted(bar,wordmark,46,5);
        if (!address.isEmpty()) {
            bar.addView(small("refresh", getString(R.string.reconnect), this::reconnectNow), d(48), d(48));
        }
        LinearLayout.LayoutParams settingsParams = new LinearLayout.LayoutParams(d(48), d(48));
        if (!address.isEmpty()) settingsParams.setMarginStart(d(6));
        bar.addView(small("settings", getString(R.string.connection_settings), this::settings), settingsParams);
        full(shell,bar,compact() ? 58 : 70);
        boolean recyclingPage = "trash".equals(page) || ("files".equals(page) && !root.isEmpty());
        fileRecycler = null;
        fileAdapter = null;
        selectionBar = null;
        transferCards.clear();
        fastScrollBar = null;
        emptyNotice = null;
        countSummary = null;
        filterBar = null;
        sortButton = null;
        viewModeButton = null;
        searchInput = null;
        laptopThemeButton = null;
        if (taskRollbacks != null) taskRollbacks.releaseView();
        int margin = 18 + Math.max(0,(getResources().getConfiguration().screenWidthDp - 850)/2);
        if (recyclingPage) {
            content = column();
            content.setPadding(d(margin),d(4),d(margin),0);
            shell.addView(content,new LinearLayout.LayoutParams(-1,0,1));
            filePage("trash".equals(page));
        } else {
            ScrollView scroll = new ScrollView(this);
            scroll.setVerticalScrollBarEnabled(false);
            content = column();
            content.setPadding(d(margin),d(4),d(margin),d(20));
            scroll.addView(content,-1,-2);
            shell.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
            switch (page) {
                case "files": explorer(); break;
                case "jobs": jobs(); break;
                case "drive": drive(); break;
                default: home();
            }
        }
        full(shell,navigation(),compact() ? 58 : 69);
        setContentView(shell);
    }

    private View navigation() {
        LinearLayout rail = row();
        rail.setPadding(d(5),d(5),d(5),d(4));
        rail.setBackgroundColor(light || Design.themed ? SURFACE : 0xff18211a);
        String[] pages = {"home","files","jobs","drive","trash"};
        String[] names = {getString(R.string.home),getString(R.string.files),getString(R.string.transfers_tab),getString(R.string.drive),getString(R.string.trash)};
        String[] icons = {"home","folder","transfer","upload","trash"};
        for (int index = 0; index < pages.length; index++) {
            String next = pages[index];
            boolean selected = page.equals(next);
            int tint = selected ? LIME : MUTED;
            LinearLayout tab = column();
            tab.setGravity(Gravity.CENTER);
            tab.addView(glyph(icons[index],tint,selected ? (Design.themed ? RAISED : 0xff354a34) : 0,18),d(47),d(28));
            TextView label = text(names[index],12,tint,selected);
            label.setGravity(Gravity.CENTER);
            tab.addView(label,-1,d(22));
            tab.setContentDescription(names[index]);
            tab.setSelected(selected);
            tab.setFocusable(true);
            tab.setOnClickListener(view -> { if ("files".equals(next)) openExplorer(); else go(next); });
            weighted(rail,tab,-1,0);
        }
        return rail;
    }

    private void home() {
        AppSettings.Laptop selected = AppSettings.laptop(address);
        String label = selected == null ? getString(R.string.laptop_add) : selected.name + " ▾";
        View switcher = action("computer", label, false, this::laptopSwitcher);
        if (selected != null) switcher.setOnLongClickListener(view -> { laptopActions(selected); return true; });
        full(content, switcher, 47);
        if (selected != null) {
            int state = trustedPhone ? R.string.laptop_trusted
                : connected && DeviceAuth.paired(address) ? R.string.laptop_untrusted
                : DeviceAuth.paired(address) ? R.string.paired_with_device_key : R.string.not_paired_with_device_key;
            full(content, text(getString(state), 13, MUTED, false), -2);
        }
        if (trustedPhone && UacAlerts.enabled(address) && UacAlerts.allowed(this)) backgroundWarning();
        space(content, 10);
        FrameLayout hero = new FrameLayout(this);
        hero.addView(new Hero(this),new FrameLayout.LayoutParams(-1,-1));
        LinearLayout overlay = column();
        overlay.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout badge = row();
        View dot = new View(this);
        dot.setBackground(shape(this,connected ? LIME : GOLD,10,0));
        LinearLayout.LayoutParams marker = new LinearLayout.LayoutParams(d(6),d(6));
        marker.setMarginEnd(d(6));
        badge.addView(dot,marker);
        badge.addView(text(connected ? privateRoute ? getString(R.string.connected_tailscale) : getString(R.string.connected_locally)
            : getString(connecting ? R.string.connecting_to_computer : R.string.connect_to_computer),12,LIME,true));
        full(overlay,badge,-2);
        space(overlay,9);
        full(overlay,text(compact() ? getString(R.string.home_headline) : getString(R.string.home_headline_multiline),compact() ? 25 : 28,INK,true),-2);
        space(overlay,7);
        full(overlay,text(getString(R.string.home_subtitle),12,light ? MUTED : 0xffd3e3cd,false),-2);
        int width = getResources().getConfiguration().screenWidthDp;
        FrameLayout.LayoutParams placement = new FrameLayout.LayoutParams(d(compact() ? 265 : width < 375 ? 160 : 180),-1,Gravity.START);
        placement.setMarginStart(d(16));
        hero.addView(overlay,placement);
        full(content,hero,compact() ? 107 : 156);
        space(content,12);
        pair(action("upload",getString(R.string.upload_to_computer),true,() -> chooseRoot(true)),action("transfer",getString(R.string.transfers),false,() -> go("jobs")));
        if (desktopReady || (!address.isEmpty() && !DesktopKeys.get(this,address + "#windows-server").isEmpty())) {
            space(content,8);
            full(content,action("computer",getString(R.string.remote_desktop),false,() ->
                startActivity(new Intent(this,DesktopActivity.class).putExtra("address",address))),48);
        }
        if (trustedPhone) {
            space(content, 8);
            laptopThemeButton = buildLaptopThemeButton();
            pair(action("tasks", getString(R.string.task_manager), false, () ->
                startActivity(TaskManagerActivity.intent(this, address))), laptopThemeButton);
            if (taskRollbacks != null) full(content, taskRollbacks.buildView(), -2);
        }
        if (!connected) {
            space(content,12);
            if (address.isEmpty()) {
                message(getString(R.string.configure_server_address), getString(R.string.configure_connection), this::editAddress);
            } else {
                String note = connecting ? getString(R.string.connecting_to_computer)
                    : status.isEmpty() ? getString(R.string.laptop_not_connected) : status;
                message(note, getString(R.string.reconnect), this::reconnectNow);
            }
        }
        if (!address.isEmpty() && (!DeviceAuth.paired(address) || status.contains(SERVER_NOT_PAIRED))) {
            space(content,12);
            message(getString(R.string.device_pairing_explanation),
                getString(R.string.pair_device),this::pairDevice);
        }
        space(content,compact() ? 12 : 20);
        full(content,action("computer",getString(R.string.windows_explorer),true,this::openExplorer),52);
        if (connected) {
            space(content,12);
            heading(getString(R.string.computer_folders),"");
            space(content,9);
            grid(sharedRoots(false),false);
        }
        if (connected) {
            space(content,9);
            full(content,action("upload",getString(R.string.upload_phone_to_drive),false,this::pickDrive),48);
        }
    }

    private List<JSONObject> sharedRoots(boolean volumes) {
        List<JSONObject> result = new ArrayList<>();
        for (int index = 0; index < folders.length(); index++) {
            JSONObject item = folders.optJSONObject(index);
            if (item.optBoolean("volume") == volumes) result.add(item);
        }
        return result;
    }

    private void explorer() {
        heading(getString(R.string.windows_explorer),"");
        space(content,12);
        if (!connected) {
            message(getString(connecting ? R.string.connecting_to_computer : R.string.connect_to_browse),
                getString(R.string.reconnect), this::reconnectNow);
            return;
        }
        List<JSONObject> disks = sharedRoots(true);
        if (!disks.isEmpty()) {
            heading(getString(R.string.computer_drives),"");
            space(content,9);
            grid(disks,true);
            space(content,10);
        }
        List<JSONObject> personal = sharedRoots(false);
        if (!personal.isEmpty()) {
            heading(getString(R.string.quick_folders),"");
            space(content,9);
            grid(personal,false);
        }
    }

    private void grid(List<JSONObject> folders,boolean disks) {
        int width = getResources().getConfiguration().screenWidthDp;
        int columns = width >= 650 || (disks && width >= 385) ? 3 : 2;
        for (int index = 0; index < folders.size(); index += columns) {
            LinearLayout grid = row();
            for (int count = 0; count < columns; count++) {
                JSONObject shared = index + count >= folders.size() ? null : folders.get(index + count);
                weighted(grid,shared == null ? new View(this) : folderCard(shared),disks || compact() ? 62 : 73,count < columns - 1 ? 8 : 0);
            }
            full(content,grid,-2);
            space(content,8);
        }
    }

    private View folderCard(JSONObject item) {
        String theme = item.optString("theme");
        boolean disk = item.optBoolean("volume");
        int tint = "pictures".equals(theme) ? SKY : "videos".equals(theme) ? PINK
            : "music".equals(theme) ? LAVENDER : "documents".equals(theme) || disk ? LIME : GOLD;
        LinearLayout card = row();
        pad(card,9,7);
        button(card,SURFACE,16,LINE);
        int block = disk ? 32 : 41;
        card.addView(glyph(disk ? "disk" : "folder",tint,subtle(tint),disk ? 19 : 23),d(block),d(block));
        LinearLayout words = column();
        words.setPaddingRelative(d(7),0,d(1),0);
        TextView title = text(item.optString("label"),disk ? 14 : 15,INK,true);
        full(words,title,-2);
        space(words,4);
        String detail = item.optString("detail");
        TextView sub = text(!detail.isEmpty() ? detail : item.optBoolean("writable") ? getString(R.string.on_computer) : getString(R.string.read_only),11,MUTED,false);
        sub.setMaxLines(1);
        sub.setEllipsize(TextUtils.TruncateAt.END);
        full(words,sub,-2);
        weighted(card,words,-2,0);
        card.setContentDescription(item.optString("label"));
        Runnable browse = () -> open(item.optString("id"),"");
        card.setOnClickListener(view -> browse.run());
        card.setOnLongClickListener(view -> {
            boolean writable = item.optBoolean("writable");
            menu(item.optString("label"),writable ? new String[]{getString(R.string.open),getString(R.string.upload_to_this_folder),getString(R.string.details)} : new String[]{getString(R.string.open),getString(R.string.details)},which -> {
                if (which == 0) browse.run();
                else if (writable && which == 1) pickPhone(item.optString("id"),"",false);
                else showDetails(item.optString("label"),disk ? getString(R.string.disk) : getString(R.string.folder),detail,writable);
            });
            return true;
        });
        return card;
    }

    private JSONObject shared(String id) {
        for (int index = 0; index < folders.length(); index++) {
            JSONObject item = folders.optJSONObject(index);
            if (id.equals(item.optString("id"))) return item;
        }
        return new JSONObject();
    }

    private void filePage(boolean trash) {
        if (!trash && root.isEmpty()) {
            explorer();
            return;
        }
        if (trash) {
            heading(getString(R.string.recycle_bin),"");
            space(content,6);
            full(content,text(getString(R.string.trash_restore_hint),14,MUTED,false),-2);
        } else {
            JSONObject item = shared(root);
            LinearLayout header = row();
            header.addView(small("back",getString(R.string.back),this::onBackPressed),d(46),d(46));
            LinearLayout title = column();
            pad(title,9,0);
            TextView name = text(path.isEmpty() ? item.optString("label",getString(R.string.files)) : basename(path),21,INK,true);
            name.setMaxLines(1); name.setEllipsize(TextUtils.TruncateAt.END);
            name.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
            full(title,name,-2);
            space(title,3);
            String source = getString(!item.optBoolean("volume") ? R.string.quick_folders
                : item.optBoolean("writable") ? R.string.windows_explorer_writable : R.string.windows_explorer_read_only);
            TextView subtitle = text(path.isEmpty() ? source : getString(R.string.folder_path, item.optString("label"), path),12,MUTED,false);
            subtitle.setSingleLine(true); subtitle.setEllipsize(TextUtils.TruncateAt.START);
            full(title,subtitle,-2);
            weighted(header,title,-2,0);
            header.addView(small("search",getString(R.string.search),() -> {
                searching = !searching;
                if (!searching && !search.isEmpty()) { search = ""; loadPage(0, false); }
                render();
            }),d(46),d(46));
            full(content,header,-2);
            space(content,8);
            LinearLayout topActions = row();
            weighted(topActions,action("computer",getString(R.string.computer),false,this::openExplorer),44,6);
            if (item.optBoolean("writable")) {
                weighted(topActions,action("upload",getString(R.string.upload),true,() -> chooseUpload(root,path,address)),44,6);
            }
            weighted(topActions,action("more",getString(R.string.options),false,this::folderMenu),44,0);
            full(content,topActions,-2);

            if (searching) {
                space(content,8);
                searchInput = field(search,getString(R.string.search_this_folder));
                full(content,searchInput,46);
                searchInput.addTextChangedListener(new TextWatcher() {
                    public void beforeTextChanged(CharSequence value,int start,int count,int after) {}
                    public void onTextChanged(CharSequence value,int start,int before,int count) {
                        search = value.toString();
                        ui.removeCallbacks(debouncedSearch);
                        ui.postDelayed(debouncedSearch, 200);
                    }
                    public void afterTextChanged(Editable value) {}
                });
            }

            space(content,8);
            filterBar = row();
            rebuildFilterBar();
            full(content,filterBar,-2);

            space(content,6);
            LinearLayout metaBar = row();
            countSummary = text(totalEntries > 0 ? getResources().getQuantityString(R.plurals.item_count, totalEntries, totalEntries) : "",12,MUTED,false);
            weighted(metaBar,countSummary,-2,6);
            sortButton = smallPill(sortLabel(), this::chooseSort);
            LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-2,d(34));
            sp.setMarginEnd(d(6));
            metaBar.addView(sortButton, sp);
            viewModeButton = smallPill(gridMode ? getString(R.string.list) : getString(R.string.grid), this::toggleGridMode);
            metaBar.addView(viewModeButton, new LinearLayout.LayoutParams(-2,d(34)));
            full(content,metaBar,-2);
        }
        space(content,8);

        FrameLayout listHost = new FrameLayout(this);
        fileRecycler = new RecyclerView(this);
        fileRecycler.setLayoutDirection(getResources().getConfiguration().getLayoutDirection());
        fileRecycler.setItemAnimator(null);
        fileRecycler.setClipToPadding(false);
        fileRecycler.setPadding(0, 0, 0, d(14));
        applyLayoutManager();

        fileAdapter = new FileListAdapter(this, thumbnails, new FileListAdapter.Listener() {
            @Override public void onItemClick(JSONObject item) {
                if (selecting()) toggleSelection(item);
                else if (trash) restore(item);
                else if ("folder".equals(item.optString("kind"))) open(item.optString("root"), item.optString("path"));
                else preview(item);
            }
            @Override public void onItemAction(JSONObject item) {
                if (trash) restore(item);
                else fileMenu(item);
            }
            @Override public void onItemDownload(JSONObject item) { download(item, address); }
            @Override public void onItemLongClick(JSONObject item) {
                if (trash) restore(item);
                else toggleSelection(item);
            }
        });
        fileAdapter.configure(connected ? remote() : null, trash, gridMode);
        fileRecycler.setAdapter(fileAdapter);
        if (!currentItems.isEmpty()) {
            fileAdapter.replaceAll(new ArrayList<>(currentItems));
        }

        fileRecycler.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override public void onScrolled(RecyclerView rv, int dx, int dy) {
                if (trash || !hasMore || loadingPage || dy <= 0) return;
                RecyclerView.LayoutManager lm = rv.getLayoutManager();
                int last = lm instanceof LinearLayoutManager ? ((LinearLayoutManager) lm).findLastVisibleItemPosition() : -1;
                if (last >= currentItems.size() - 40) loadPage(nextCursor, true);
            }
        });

        listHost.addView(fileRecycler, new FrameLayout.LayoutParams(-1, -1));

        fastScrollBar = new FastScrollBar(this);
        fastScrollBar.attach(fileRecycler, new FastScrollBar.Callback() {
            @Override public void onScrubOffset(int globalOffset) {
                if (!trash) loadPage(Math.max(0, globalOffset - 10), false);
            }
            @Override public String labelForPosition(int adapterPosition) {
                JSONObject it = fileAdapter == null ? null : fileAdapter.getItemAt(adapterPosition);
                if (it == null) return "";
                String n = it.optString("name", "").trim();
                return n.isEmpty() ? "" : n.substring(0, 1).toUpperCase(Locale.ROOT);
            }
        });
        fastScrollBar.updateData(filteredEntries, currentSections);
        listHost.addView(fastScrollBar, new FrameLayout.LayoutParams(-1, -1));

        emptyNotice = text("", 15, MUTED, false);
        emptyNotice.setGravity(Gravity.CENTER);
        listHost.addView(emptyNotice, new FrameLayout.LayoutParams(-1, -1));
        updateEmptyOverlay();

        content.addView(listHost, new LinearLayout.LayoutParams(-1, 0, 1));
        selectionBar = row();
        pad(selectionBar, 0, 6);
        selectionBar.setVisibility(View.GONE);
        full(content, selectionBar, -2);
    }

    // ==================== Choosing several files ====================

    private boolean selecting() { return fileAdapter != null && fileAdapter.selecting(); }

    private void toggleSelection(JSONObject item) {
        fileAdapter.toggle(item);
        showSelectionBar();
    }

    private void select(List<JSONObject> items) {
        fileAdapter.select(items);
        showSelectionBar();
    }

    private void showSelectionBar() {
        List<JSONObject> chosen = fileAdapter.selection();
        selectionBar.removeAllViews();
        selectionBar.setVisibility(chosen.isEmpty() ? View.GONE : View.VISIBLE);
        if (chosen.isEmpty()) return;
        String from = address;
        weighted(selectionBar, action("download", getString(R.string.download_selected, chosen.size()), true, () -> {
            select(new ArrayList<>());
            for (JSONObject item : chosen) download(item, from);
        }), 48, 6);
        addSelectionTool("grid", R.string.select_all, () -> select(currentItems));
        if (chosen.get(0).optBoolean("writable")) addSelectionTool("trash", R.string.move_to_trash, () -> trashAll(chosen));
        if (chosen.size() == 1) addSelectionTool("more", R.string.options, () -> { select(new ArrayList<>()); fileMenu(chosen.get(0)); });
        addSelectionTool("close", R.string.cancel, () -> select(new ArrayList<>()));
    }

    private void addSelectionTool(String icon, int label, Runnable tap) {
        LinearLayout.LayoutParams place = new LinearLayout.LayoutParams(d(48), d(48));
        place.setMarginEnd(d(6));
        selectionBar.addView(small(icon, getString(label), tap), place);
    }

    private void trashAll(List<JSONObject> items) {
        String count = getResources().getQuantityString(R.plurals.item_count, items.size(), items.size());
        confirm(getString(R.string.confirm_move_to_trash), items.size() == 1 ? items.get(0).optString("name") : count,
            getString(R.string.move_to_trash), () -> {
                Remote source = remote();
                select(new ArrayList<>());
                work(() -> {
                    for (JSONObject item : items) source.post("trash", location(item));
                    return items.size();
                }, moved -> { toast(getString(R.string.moved_to_trash)); load(); }, problem -> { toast(problem); load(); });
            });
    }

    private TextView smallPill(String label, Runnable tap) {
        TextView view = text(label, 12, INK, true);
        view.setGravity(Gravity.CENTER);
        pad(view, 10, 4);
        button(view, RAISED, 11, LINE);
        view.setFocusable(true);
        view.setOnClickListener(v -> tap.run());
        return view;
    }

    private void rebuildFilterBar() {
        if (filterBar == null) return;
        filterBar.removeAllViews();
        String[] kinds = {"","image","video","audio"};
        String[] names = {getString(R.string.all),getString(R.string.images),getString(R.string.video),getString(R.string.audio)};
        for (int index = 0; index < kinds.length; index++) {
            String kind = kinds[index];
            weighted(filterBar, action(null, names[index], kind.equals(filter), () -> selectFilter(kind)), 42, index == 3 ? 0 : 6);
        }
    }

    private void selectFilter(String nextFilter) {
        if (nextFilter.equals(filter)) return;
        filter = nextFilter;
        if (!manualGridChoice) {
            boolean wantGrid = "image".equals(filter);
            if (wantGrid != gridMode) {
                gridMode = wantGrid;
                applyLayoutManager();
                if (viewModeButton != null) viewModeButton.setText(gridMode ? getString(R.string.list) : getString(R.string.grid));
            }
        }
        rebuildFilterBar();
        loadPage(0, false);
    }

    private void toggleGridMode() {
        manualGridChoice = true;
        gridMode = !gridMode;
        if (viewModeButton != null) viewModeButton.setText(gridMode ? getString(R.string.list) : getString(R.string.grid));
        applyLayoutManager();
        if (fileAdapter != null) fileAdapter.configure(connected ? remote() : null, "trash".equals(page), gridMode);
    }

    private void applyLayoutManager() {
        if (fileRecycler == null) return;
        if (gridMode) {
            int widthDp = getResources().getConfiguration().screenWidthDp;
            int spans = widthDp >= 600 ? 4 : 3;
            GridLayoutManager gm = new GridLayoutManager(this, spans);
            gm.setSpanSizeLookup(new GridLayoutManager.SpanSizeLookup() {
                @Override public int getSpanSize(int position) {
                    return fileAdapter != null && fileAdapter.getItemViewType(position) == FileListAdapter.TYPE_FOOTER ? spans : 1;
                }
            });
            fileRecycler.setLayoutManager(gm);
        } else {
            fileRecycler.setLayoutManager(new LinearLayoutManager(this));
        }
    }

    private String sortLabel() {
        if ("date".equals(sortField)) return getString(R.string.sort_by_date, "desc".equals(sortDir) ? "↓" : "↑");
        if ("size".equals(sortField)) return getString(R.string.sort_by_size, "desc".equals(sortDir) ? "↓" : "↑");
        return getString(R.string.sort_by_name, "desc".equals(sortDir) ? "↓" : "↑");
    }

    private void chooseSort() {
        String[] labels = {getString(R.string.sort_name_ascending), getString(R.string.sort_name_descending), getString(R.string.sort_newest), getString(R.string.sort_oldest), getString(R.string.sort_largest), getString(R.string.sort_smallest)};
        String[][] opts = {{"name","asc"},{"name","desc"},{"date","desc"},{"date","asc"},{"size","desc"},{"size","asc"}};
        menu(getString(R.string.sort_files), labels, which -> {
            sortField = opts[which][0];
            sortDir = opts[which][1];
            if (sortButton != null) sortButton.setText(sortLabel());
            loadPage(0, false);
        });
    }

    private void chooseRoot(boolean upload) {
        ArrayList<JSONObject> options = new ArrayList<>();
        for (int index = 0; index < folders.length(); index++) {
            JSONObject item = folders.optJSONObject(index);
            if (!upload || item.optBoolean("writable")) options.add(item);
        }
        if (options.isEmpty()) { toast(getString(R.string.connect_first)); return; }
        String[] labels = new String[options.size()];
        for (int index = 0; index < options.size(); index++) labels[index] = options.get(index).optString("label");
        String endpoint = address;
        menu(upload ? getString(R.string.upload_to_computer_folder) : getString(R.string.choose_folder_or_drive),labels,index -> {
            String chosen = options.get(index).optString("id");
            if (upload) chooseUpload(chosen, "", endpoint);
            else if (address.equals(endpoint)) open(chosen, "");
        });
    }

    private void folderMenu() {
        boolean write = shared(root).optBoolean("writable");
        menu(getString(R.string.folder_options),write ? new String[]{getString(R.string.refresh),getString(R.string.new_folder)} : new String[]{getString(R.string.refresh)},index -> {
            if (index == 0) load();
            else newFolder(root,path);
        });
    }

    private void newFolder(String id,String folderPath) {
        prompt(getString(R.string.new_folder),"",getString(R.string.folder_name),getString(R.string.create),value -> change("mkdir",
            Remote.object("root",id,"path",folderPath,"name",value),getString(R.string.folder_created)));
    }

    private void fileMenu(JSONObject item) {
        Remote source = remote();
        List<String> labels = new ArrayList<>();
        List<Runnable> actions = new ArrayList<>();
        String kind = item.optString("kind");
        boolean folder = "folder".equals(kind), writable = item.optBoolean("writable");
        String name = item.optString("name");
        if (folder) {
            String id = item.optString("root"), directory = item.optString("path");
            labels.add(getString(R.string.open_folder)); actions.add(() -> open(id,directory));
            if (PhoneStorage.savesDirectly()) { labels.add(getString(R.string.download_folder_to_phone)); actions.add(() -> download(item, source.base)); }
            if (writable) {
                labels.add(getString(R.string.upload_to_this_folder)); actions.add(() -> chooseUpload(id,directory,source.base));
                labels.add(getString(R.string.new_folder)); actions.add(() -> newFolder(id,directory));
            }
        } else {
            labels.add(getString(R.string.preview)); actions.add(() -> preview(item, source));
            labels.add(getString(R.string.share)); actions.add(() -> SharedPreview.share(this,source,item));
            labels.add(getString(R.string.open_with)); actions.add(() -> SharedPreview.open(this,source,item));
            labels.add(getString(R.string.download_to_phone)); actions.add(() -> download(item, source.base));
            if (PhoneStorage.savesDirectly()) { labels.add(getString(R.string.download_to_chosen_place)); actions.add(() -> save(item, source.base)); }
            labels.add(getString(R.string.upload_to_drive)); actions.add(() -> pushDrive(item, source.base));
        }
        if (writable) {
            labels.add(getString(R.string.rename));
            actions.add(() -> prompt(getString(R.string.rename),item.optString("name"),getString(R.string.new_name),getString(R.string.save),value -> {
                JSONObject entry = location(item); Transfers.put(entry,"name",value);
                change("rename",entry,getString(R.string.renamed));
            }));
            labels.add(getString(R.string.move_to_folder)); actions.add(() -> move(item,"",""));
            if ("text".equals(kind)) { labels.add(getString(R.string.edit_text)); actions.add(() -> edit(item)); }
            labels.add(getString(R.string.move_to_trash)); actions.add(() -> confirm(getString(R.string.confirm_move_to_trash),item.optString("name"),getString(R.string.move_to_trash),
                () -> change("trash",location(item),getString(R.string.moved_to_trash))));
        }
        labels.add(getString(R.string.details)); actions.add(() -> showDetails(name,folder ? getString(R.string.folder) : getString(R.string.file),
            folder ? "" : fileSize(this, item.optLong("size")),writable));
        menu(name,labels.toArray(new String[0]),index -> actions.get(index).run());
    }

    private void showDetails(String name,String type,String detail,boolean writable) {
        String access = getString(writable ? R.string.read_and_write : R.string.read_only);
        dialog(dialogBuilder().setTitle(name)
            .setMessage(detail.isEmpty() ? getString(R.string.file_details, type, access)
                : getString(R.string.file_details_with_description, type, detail, access))
            .setPositiveButton(getString(R.string.close),null).create());
    }

    private void move(JSONObject item,String target,String current) {
        if (target.isEmpty()) {
            List<JSONObject> writable = new ArrayList<>();
            for (int index = 0; index < folders.length(); index++) {
                JSONObject candidate = folders.optJSONObject(index);
                if (candidate.optBoolean("writable")) writable.add(candidate);
            }
            String[] names = new String[writable.size()];
            for (int index = 0; index < names.length; index++) names[index] = writable.get(index).optString("label");
            menu(getString(R.string.move_to),names,index -> move(item,writable.get(index).optString("id"),""));
            return;
        }
        work(() -> remote().listPage(target, current, "folder", "", "name", "asc", 0, 200), pageResult -> {
            JSONArray result = pageResult.optJSONArray("items");
            if (result == null) result = new JSONArray();
            List<String> labels = new ArrayList<>(Arrays.asList(getString(R.string.move_here),getString(R.string.back)));
            List<String> paths = new ArrayList<>();
            for (int index = 0; index < result.length(); index++) {
                JSONObject folder = result.optJSONObject(index);
                if ("folder".equals(folder.optString("kind"))) { labels.add(folder.optString("name")); paths.add(folder.optString("path")); }
            }
            menu(current.isEmpty() ? shared(target).optString("label") : basename(current),labels.toArray(new String[0]),index -> {
                if (index == 0) {
                    JSONObject entry = location(item);
                    Transfers.put(entry,"toRoot",target); Transfers.put(entry,"toPath",current);
                    change("move",entry,getString(R.string.moved));
                } else if (index == 1) move(item,current.isEmpty() ? "" : target,parent(current));
                else move(item,target,paths.get(index - 2));
            });
        },this::toast);
    }

    private void restore(JSONObject item) {
        confirm(getString(R.string.restore_file),item.optString("name"),getString(R.string.restore),() -> change("restore",
            Remote.object("root",item.optString("root"),"id",item.optString("id")),getString(R.string.restored)));
    }

    private void change(String operation,JSONObject input,String success) {
        work(() -> remote().post(operation,input),ignored -> { toast(success); load(); },this::toast);
    }

    private static JSONObject location(JSONObject item) {
        return Remote.object("root",item.optString("root"),"path",item.optString("path"));
    }

    private void drive() {
        heading(getString(R.string.google_drive),"");
        space(content,11);
        if (!driveReady) {
            message(getString(R.string.connect_google_drive),
                getString(R.string.refresh_connection),this::connect);
            return;
        }
        full(content,text(getString(R.string.drive_upload_hint),15,MUTED,false),-2);
        space(content,15);
        full(content,action("upload",getString(R.string.upload_from_phone),true,this::pickDrive),49);
        space(content,8);
        full(content,action("folder",getString(R.string.pick_computer_file),false,() -> chooseRoot(false)),49);
    }

    private void pickDrive() {
        if (!driveReady) { go("drive"); return; }
        pickPhone("","",true);
    }

    private void pushDrive(JSONObject item, String endpoint) {
        if (address.equals(endpoint) && !driveReady) { go("drive"); return; }
        confirm(getString(R.string.upload_to_drive),item.optString("name"),getString(R.string.upload),() -> {
            JSONObject job = Transfers.job("drive-lab",endpoint,item.optString("root"),item.optString("path"),
                item.optString("name"),item.optLong("size"),Uri.EMPTY);
            Transfers.put(job,"version",item.optString("version"));
            queue(job); go("jobs");
        });
    }

    private void jobs() {
        JSONArray jobs = Transfers.read(this);
        shownTransfers = transferStates(jobs);
        heading(getString(R.string.transfers),jobs.length() == 0 ? "" : getResources().getQuantityString(R.plurals.transfer_count, jobs.length(), jobs.length()));
        space(content,12);
        if (jobs.length() == 0) { message(getString(R.string.transfers_hint),getString(R.string.upload_to_computer),() -> chooseRoot(true)); return; }
        if (shownTransfers.contains("done")) {
            full(content,action("close",getString(R.string.clear_finished),false,() -> Transfers.clearFinished(this)),44);
            space(content,9);
        }
        for (int index = jobs.length() - 1; index >= 0; index--) {
            full(content,transferCard(jobs.optJSONObject(index)),-2);
            space(content,9);
        }
    }

    private void refreshJobs() {
        JSONArray jobs = Transfers.read(this);
        if (!transferStates(jobs).equals(shownTransfers)) {
            int scrolled = ((View) content.getParent()).getScrollY();
            render();
            View page = (View) content.getParent();
            page.post(() -> page.scrollTo(0,scrolled));
            return;
        }
        for (int index = 0; index < jobs.length(); index++) {
            TransferCard card = transferCards.get(jobs.optJSONObject(index).optString("id"));
            if (card != null) showProgress(card,jobs.optJSONObject(index));
        }
    }

    /** Changes when a card needs other buttons or another name, not when bytes arrive. */
    private static String transferStates(JSONArray jobs) {
        StringBuilder states = new StringBuilder();
        for (int index = 0; index < jobs.length(); index++) {
            JSONObject job = jobs.optJSONObject(index);
            states.append(job.optString("id")).append(job.optString("state")).append(job.optString("name")).append('\n');
        }
        return states.append(Transfers.isActive()).toString();
    }

    private record TransferCard(ProgressBar bar, TextView amount) {}

    private void showProgress(TransferCard card,JSONObject job) {
        card.bar.setProgress(job.optString("state").equals("done") ? 100 : Transfers.percent(job));
        card.amount.setText(getString(R.string.progress_fraction, fileSize(this, job.optLong("offset")), fileSize(this, job.optLong("size"))));
    }

    private View transferCard(JSONObject job) {
        String stage = job.optString("state");
        LinearLayout card = column();
        pad(card,13,11); card.setBackground(shape(this,SURFACE,16,LINE));
        TextView filename = text(job.optString("name"),16,INK,true);
        filename.setSingleLine(true); filename.setEllipsize(TextUtils.TruncateAt.MIDDLE);
        filename.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        full(card,filename,-2);
        space(card,6);
        full(card,text(getString(R.string.transfer_destination_status, transferDestination(job), transferStatus(job)),13,stage.equals("failed") ? RED : MUTED,false),-2);
        space(card,8);
        ProgressBar progress = new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
        progress.setProgressTintList(ColorStateList.valueOf(LIME));
        progress.setProgressBackgroundTintList(ColorStateList.valueOf(LINE));
        full(card,progress,8);
        space(card,5);
        TextView amount = text("",12,MUTED,false);
        full(card,amount,-2);
        TransferCard live = new TransferCard(progress,amount);
        transferCards.put(job.optString("id"),live);
        showProgress(live,job);
        space(card,9);
        full(card,transferButtons(job),-2);
        return card;
    }

    private String transferDestination(JSONObject job) {
        if (job.optString("direction").startsWith("drive")) return getString(R.string.destination_drive);
        if (!Transfers.fromLaptop(job)) return getString(R.string.destination_computer);
        boolean downloads = job.optBoolean("direct") || job.optString("direction").equals("down-tree");
        return getString(downloads ? R.string.destination_phone_downloads : R.string.destination_phone);
    }

    private String transferStatus(JSONObject job) {
        switch (job.optString("state")) {
            case "done":
                int skipped = job.optInt("skipped");
                return skipped == 0 ? getString(R.string.done) : getString(R.string.done_with_skipped, skipped);
            case "queued": return getString(R.string.queued);
            case "waiting": return getString(Transfers.isActive() ? R.string.waiting_for_connection : R.string.ready_to_resume);
            case "paused": return getString(R.string.paused);
            case "failed": return Transfers.errorText(this, job);
            default: return getString(Transfers.isActive() ? R.string.transferring : R.string.ready_to_resume);
        }
    }

    private View transferButtons(JSONObject job) {
        String stage = job.optString("state"), direction = job.optString("direction"), name = job.optString("name");
        LinearLayout buttons = row();
        if (!stage.equals("done")) {
            boolean running = Transfers.isActive() && !stage.equals("paused") && !stage.equals("failed");
            weighted(buttons,action(null,getString(running ? R.string.pause : R.string.resume),!running,() -> {
                if (running) Transfers.pause(this,job.optString("id")); else queue(job);
            }),48,6);
        } else if (direction.equals("down")) {
            Uri file = Uri.parse(job.optString("uri"));
            weighted(buttons,action(null,getString(R.string.open_file),true,() -> PhoneStorage.open(this,file,name)),48,6);
            weighted(buttons,action("share",getString(R.string.share),false,() -> PhoneStorage.share(this,file,name)),48,6);
        } else if (direction.equals("down-tree")) {
            weighted(buttons,action("folder",getString(R.string.open_phone_downloads),true,
                () -> startActivity(new Intent(android.app.DownloadManager.ACTION_VIEW_DOWNLOADS))),48,6);
        } else buttons.addView(new View(this),new LinearLayout.LayoutParams(0,1,1));
        buttons.addView(small("close",getString(stage.equals("done") ? R.string.remove_from_list : R.string.cancel_transfer),() -> {
            if (stage.equals("done")) Transfers.remove(this,job);
            else confirm(getString(R.string.cancel_transfer),name,getString(R.string.cancel_transfer),() -> Transfers.remove(this,job));
        }),d(48),d(48));
        return buttons;
    }

    /** Opens the file a "saved" notification was about, after the app lock lets the owner in. */
    private void openFinishedTransfer() {
        if (transferToOpen == null || AppLock.locked(this)) return;
        String id = transferToOpen;
        transferToOpen = null;
        JSONArray jobs = Transfers.read(this);
        for (int index = 0; index < jobs.length(); index++) {
            JSONObject job = jobs.optJSONObject(index);
            if (id.equals(job.optString("id")) && !job.optString("uri").isEmpty()) {
                PhoneStorage.open(this,Uri.parse(job.optString("uri")),job.optString("name"));
            }
        }
    }

    /** One tap saves in the phone's Downloads. Phones before Android 10 ask where to save each file. */
    private void download(JSONObject item,String endpoint) {
        if (PhoneStorage.savesDirectly()) {
            queue(Transfers.downloadJob(endpoint,item));
            toast(getString(R.string.saving_to_phone_downloads));
        } else if ("folder".equals(item.optString("kind"))) toast(getString(R.string.folder_needs_android_10));
        else save(item,endpoint);
    }

    private void chooseUpload(String target,String location,String endpoint) {
        menu(getString(R.string.upload),new String[]{getString(R.string.upload_files),getString(R.string.upload_folder)},index -> {
            if (index == 0) pickPhone(target,location,false,endpoint);
            else {
                uploadRoot = target; uploadPath = location; uploadAddress = endpoint;
                startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE),REQ_UPLOAD_FOLDER);
            }
        });
    }

    private void queueFolderUpload(Uri tree) {
        String address = uploadAddress, root = uploadRoot, path = uploadPath;
        getContentResolver().takePersistableUriPermission(tree,Intent.FLAG_GRANT_READ_URI_PERMISSION);
        Uri folder = DocumentsContract.buildDocumentUriUsingTree(tree,DocumentsContract.getTreeDocumentId(tree));
        work(() -> {
            try (Cursor cursor = getContentResolver().query(folder,new String[]{DocumentsContract.Document.COLUMN_DISPLAY_NAME},null,null,null)) {
                if (cursor == null || !cursor.moveToFirst()) throw new AppError(R.string.phone_file_unavailable);
                return Transfers.job("up-tree",address,root,path,cursor.getString(0),0,tree);
            }
        },job -> { queue(job); go("jobs"); },this::toast);
    }

    private void queueUploads(List<Uri> files) {
        String address = uploadAddress, root = uploadRoot, path = uploadPath;
        work(() -> {
            List<JSONObject> jobs = new ArrayList<>();
            for (Uri uri : files) jobs.add(PhoneFiles.uploadJob(this,address,root,path,uri));
            return jobs;
        },jobs -> { for (JSONObject job : jobs) queue(job); go("jobs"); },this::toast);
    }

    private void pickPhone(String target,String location,boolean drive) {
        pickPhone(target, location, drive, address);
    }

    private void pickPhone(String target, String location, boolean drive, String endpoint) {
        uploadRoot = target; uploadPath = location; uploadAddress = endpoint;
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE);
        intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        startActivityForResult(intent,drive ? 103 : 101);
    }

    private void save(JSONObject item, String endpoint) {
        selection = item;
        downloadAddress = endpoint;
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT).setType(PhoneStorage.mime(item.optString("name"))).addCategory(Intent.CATEGORY_OPENABLE);
        intent.putExtra(Intent.EXTRA_TITLE,item.optString("name"));
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        startActivityForResult(intent,102);
    }

    @Override protected void onActivityResult(int request,int code,Intent data) {
        super.onActivityResult(request,code,data);
        if (request == REQ_APP_LOCK && code == RESULT_OK) appLockMenu();
        if (code != RESULT_OK || data == null) return;
        try {
            if (request == 102 && selection != null && downloadAddress != null && data.getData() != null) {
                JSONObject item = selection;
                selection = null;
                Uri uri = data.getData();
                retain(uri,data,true);
                JSONObject job = Transfers.job("down",downloadAddress,item.optString("root"),item.optString("path"),
                    item.optString("name"),item.optLong("size"),uri);
                Transfers.put(job,"etag",item.optString("version"));
                queue(job); go("jobs");
            } else if (request == REQ_UPLOAD_FOLDER && uploadAddress != null && data.getData() != null) {
                queueFolderUpload(data.getData());
            } else if ((request == 101 || request == 103) && uploadAddress != null) {
                ArrayList<Uri> files = new ArrayList<>();
                if (data.getClipData() != null) {
                    for (int index = 0; index < data.getClipData().getItemCount(); index++) files.add(data.getClipData().getItemAt(index).getUri());
                } else if (data.getData() != null) files.add(data.getData());
                for (Uri uri : files) retain(uri,data,false);
                if (request == 101) { queueUploads(files); return; }
                for (Uri uri : files) {
                    try {
                        try (Cursor cursor = getContentResolver().query(uri,new String[]{OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE},null,null,null)) {
                            if (cursor == null || !cursor.moveToFirst() || cursor.isNull(1)) { toast(getString(R.string.selected_file_size_unavailable)); continue; }
                            queue(Transfers.job("drive-up",uploadAddress,uploadRoot,uploadPath,
                                cursor.getString(0),cursor.getLong(1),uri));
                        }
                    } catch (Exception error) { toast(Remote.explain(this, error)); }
                }
                if (!files.isEmpty()) go("jobs");
            }
        } catch (Exception error) { toast(Remote.explain(this, error)); }
    }

    private void retain(Uri uri,Intent intent,boolean writable) {
        int mode = Intent.FLAG_GRANT_READ_URI_PERMISSION | (writable ? Intent.FLAG_GRANT_WRITE_URI_PERMISSION : 0);
        getContentResolver().takePersistableUriPermission(uri,intent.getFlags() & mode);
    }

    private void queue(JSONObject job) {
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
                && !getPreferences(0).getBoolean("notificationsAsked",false)) {
            getPreferences(0).edit().putBoolean("notificationsAsked",true).apply();
            requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},201);
        }
        Transfers.queue(this,job);
    }

    private void edit(JSONObject item) {
        work(() -> remote().text(item.optString("root"),item.optString("path")),result -> {
            EditText editor = field(result.optString("value"),getString(R.string.text));
            editor.setSingleLine(false);
            editor.setGravity(Gravity.TOP | Gravity.START);
            LinearLayout form = column(); pad(form,16,8); full(form,editor,223);
            dialog(dialogBuilder().setTitle(item.optString("name")).setView(form).setNegativeButton(getString(R.string.cancel),null)
                .setPositiveButton(getString(R.string.save),(window,which) -> {
                    JSONObject entry = location(item);
                    Transfers.put(entry,"text",editor.getText().toString());
                    Transfers.put(entry,"revision",result.optString("revision"));
                    change("text",entry,getString(R.string.text_saved));
                }).create());
        },this::toast);
    }

    private void preview(JSONObject item) {
        preview(item, remote());
    }

    private void preview(JSONObject item, Remote source) {
        String kind = item.optString("kind");
        if ("video".equals(kind) || "audio".equals(kind)) {
            MediaQueue.set(currentItems,item);
            startActivity(MediaPlaybackActivity.intent(this,source,item));
            return;
        }
        if ("image".equals(kind)) { imageViewer(item, source); return; }
        LinearLayout pane = column(); pad(pane,15,8);
        TextView note = text("",14,MUTED,false);
        switch (kind) {
            case "text":
                ScrollView document = new ScrollView(this);
                TextView data = text(getString(R.string.opening_file),15,INK,false); data.setTextIsSelectable(true);
                document.addView(data,-1,-2); full(pane,document,220);
                work(() -> source.text(item.optString("root"),item.optString("path")),result -> data.setText(result.optString("value")),data::setText);
                break;
            default:
                note.setText(getString(R.string.pick_app_for_file));
        }
        full(pane,note,-2);
        AlertDialog viewer = dialogBuilder().setTitle(item.optString("name")).setView(pane)
            .setNegativeButton(getString(R.string.close),null).setPositiveButton(getString(R.string.download),(window,which) -> download(item, source.base))
            .setNeutralButton(getString(R.string.open_with),(window,which) -> SharedPreview.open(this,source,item)).create();
        dialog(viewer);
    }

    /** Photo viewer: swipe right for the next photo, left for the previous one (RTL order). */
    private void imageViewer(JSONObject first, Remote source) {
        List<JSONObject> photos = MediaQueue.sameKind(currentItems,first);
        final int[] at = {Math.max(0,MediaQueue.indexOf(photos,first))};
        final JSONObject[] shown = {first};
        final int[] ticket = {0};
        LinearLayout pane = column(); pad(pane,10,6);
        ImageView image = new ImageView(this);
        image.setScaleType(ImageView.ScaleType.FIT_CENTER);
        full(pane,image,380);
        TextView note = text("",13,MUTED,false); note.setGravity(Gravity.CENTER);
        full(pane,note,-2);
        AlertDialog viewer = dialogBuilder().setTitle(first.optString("name")).setView(pane)
            .setNegativeButton(getString(R.string.close),null).setPositiveButton(getString(R.string.download),(window,which) -> download(shown[0], source.base))
            .setNeutralButton(getString(R.string.share),(window,which) -> SharedPreview.share(this,source,shown[0])).create();
        Runnable load = () -> {
            JSONObject current = shown[0];
            int mine = ++ticket[0];
            viewer.setTitle(current.optString("name"));
            image.setContentDescription(current.optString("name"));
            image.setImageDrawable(null);
            note.setText(photos.size() > 1 ? getString(R.string.photo_swipe_hint, at[0] + 1, photos.size()) : getString(R.string.opening));
            String root = current.optString("root"), file = current.optString("path");
            work(() -> bitmap(source,root,file),bitmap -> { if (mine == ticket[0]) image.setImageBitmap(bitmap); },
                error -> { if (mine == ticket[0]) note.setText(getString(R.string.image_needs_external_app)); });
        };
        GestureDetector swipe = new GestureDetector(this,new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onDown(MotionEvent e) { return true; }
            @Override public boolean onFling(MotionEvent a,MotionEvent b,float vx,float vy) {
                if (Math.abs(vx) < 600 || Math.abs(vx) < Math.abs(vy) * 1.3f) return false;
                int next = at[0] + (vx > 0 ? 1 : -1);
                if (next < 0 || next >= photos.size()) { toast(next < 0 ? getString(R.string.first_image) : getString(R.string.last_loaded_image)); return true; }
                at[0] = next; shown[0] = photos.get(next); load.run();
                return true;
            }
        });
        image.setOnTouchListener((view,event) -> swipe.onTouchEvent(event));
        dialog(viewer);
        load.run();
    }

    /** Signed download, decoded at most ~2048 px so big photos cannot exhaust memory. */
    private Bitmap bitmap(Remote source,String root,String file) throws Exception {
        HttpURLConnection connection = source.connection("GET",source.link("file",root,file));
        try {
            Remote.requireOk(connection);
            if (connection.getContentLengthLong() > 60L * 1024 * 1024) throw new AppError(R.string.image_too_large);
            byte[] raw;
            try (InputStream stream = connection.getInputStream()) {
                java.io.ByteArrayOutputStream data = new java.io.ByteArrayOutputStream(1 << 16);
                byte[] buffer = new byte[16384]; int count;
                while ((count = stream.read(buffer)) > 0) {
                    data.write(buffer,0,count);
                    if (data.size() > 60 * 1024 * 1024) throw new AppError(R.string.image_too_large);
                }
                raw = data.toByteArray();
            }
            BitmapFactory.Options bounds = new BitmapFactory.Options(); bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(raw,0,raw.length,bounds);
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw new AppError(R.string.unsupported_image);
            BitmapFactory.Options options = new BitmapFactory.Options();
            int sample = 1;
            while (Math.max(bounds.outWidth,bounds.outHeight) / (sample * 2) >= 2048) sample *= 2;
            options.inSampleSize = sample;
            Bitmap bitmap = BitmapFactory.decodeByteArray(raw,0,raw.length,options);
            if (bitmap == null) throw new AppError(R.string.unsupported_image);
            return bitmap;
        } finally {
            connection.disconnect();
        }
    }


    private void reconnectToCurrent() {
        address = AppSettings.currentLaptop();
        connectionAttempt++;
        forgetConnection();
        root = path = "";
        go("home");
    }

    private void laptopSwitcher() {
        List<AppSettings.Laptop> laptops = AppSettings.laptops();
        if (laptops.isEmpty()) { addLaptop(); return; }
        String[] names = new String[laptops.size() + 2];
        for (int i = 0; i < laptops.size(); i++) {
            AppSettings.Laptop laptop = laptops.get(i);
            names[i] = laptop.address.equals(address) ? "✓ " + laptop.name : laptop.name;
        }
        names[laptops.size()] = getString(R.string.laptop_add);
        names[laptops.size() + 1] = getString(R.string.phone_devices);
        AlertDialog list = dialogBuilder().setTitle(R.string.phone_all_devices).setItems(names, (window, which) -> {
            if (which == laptops.size()) { addLaptop(); return; }
            if (which == laptops.size() + 1) { showPhoneDevices(); return; }
            AppSettings.selectLaptop(laptops.get(which).address);
            if (!address.equals(AppSettings.currentLaptop())) reconnectToCurrent();
        }).setNegativeButton(R.string.cancel, null).create();
        dialog(list);
        list.getListView().setOnItemLongClickListener((parent, view, position, id) -> {
            if (position >= laptops.size()) return false;
            list.dismiss();
            laptopActions(laptops.get(position));
            return true;
        });
    }

    private void showPhoneDevices() {
        String endpoint = address;
        work(() -> new PhoneRelayClient(endpoint).phones(), devices -> {
            if (endpoint.equals(address)) PhoneViewer.showDevices(this, endpoint, devices);
        }, this::toast);
    }

    private void laptopActions(AppSettings.Laptop laptop) {
        menu(laptop.name, new String[]{getString(R.string.rename), getString(R.string.laptop_remove)}, which -> {
            if (which == 0) {
                // The laptop keeps the name, so every paired phone shows the same one.
                prompt(getString(R.string.rename), laptop.name, getString(R.string.laptop_name), getString(R.string.save), name ->
                    work(() -> new Remote(laptop.address).post("laptop-name", Remote.object("name", name)), data -> {
                        adoptLaptopName(laptop.address, data);
                        render();
                    }, this::toast));
            } else {
                confirm(getString(R.string.laptop_remove), getString(R.string.laptop_remove_confirm, laptop.name),
                    getString(R.string.laptop_remove), () -> {
                        AppSettings.removeLaptop(laptop.address);
                        forgetLaptop(laptop.address);
                        if (!address.equals(AppSettings.currentLaptop())) reconnectToCurrent();
                        else render();
                    });
            }
        });
    }

    private void adoptLaptopName(String endpoint, JSONObject data) {
        AppSettings.Laptop saved = AppSettings.laptop(endpoint);
        String name = data.isNull("laptopName") ? "" : data.optString("laptopName").trim();
        if (saved == null || name.isEmpty() || name.equals(saved.name)) return;
        AppSettings.saveLaptop(endpoint, name, endpoint, false);
        UacAlerts.resume(this);
    }

    private void addLaptop() {
        if (TailscaleApp.installed(this)) { askLaptop(); return; }
        dialog(dialogBuilder().setTitle(R.string.tailscale_needed).setMessage(R.string.tailscale_needed_hint)
            .setPositiveButton(R.string.tailscale_get, (window, which) -> { waitingForTailscale = true; TailscaleApp.open(this); })
            .setNeutralButton(R.string.tailscale_skip, (window, which) -> askLaptop())
            .setNegativeButton(R.string.cancel, null).create());
    }

    private void askLaptop() {
        LinearLayout form = column(); pad(form, 16, 8);
        EditText name = field("", "");
        EditText endpoint = field("", "https://device.tailnet.ts.net:10000");
        endpoint.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        endpoint.setTextDirection(View.TEXT_DIRECTION_LTR);
        labelled(form, getString(R.string.laptop_name), name);
        space(form, 12);
        labelled(form, getString(R.string.computer_address), endpoint);
        AlertDialog add = dialogBuilder().setTitle(R.string.laptop_add).setView(form)
            .setNegativeButton(R.string.cancel, null).setPositiveButton(R.string.pair, null)
            .setNeutralButton(R.string.tailscale_open, null).create();
        dialog(add);
        // Keep the form open while the user signs in to Tailscale.
        add.getButton(DialogInterface.BUTTON_NEUTRAL).setOnClickListener(button -> TailscaleApp.open(this));
        add.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener(button -> {
            String label = name.getText().toString().trim();
            if (label.isEmpty()) { name.setError(getString(R.string.laptop_name)); return; }
            try {
                String next = AppSettings.laptopAddress(endpoint.getText().toString());
                AppSettings.saveLaptop("", label, next, true);
                add.dismiss();
                reconnectToCurrent();
                pairDevice();
            } catch (Exception error) { endpoint.setError(Remote.explain(this, error)); }
        });
    }

    private void editAddress() {
        AppSettings.Laptop laptop = AppSettings.laptop(address);
        if (laptop == null) { addLaptop(); return; }
        prompt(getString(R.string.computer_address), laptop.address, "https://device.tailnet.ts.net:10000", getString(R.string.connect), value -> {
            try {
                if (AppSettings.laptop(laptop.address) == null) return;
                String next = AppSettings.laptopAddress(value);
                AppSettings.saveLaptop(laptop.address, laptop.name, next, false);
                if (!next.equals(laptop.address)) UacAlerts.disable(this, laptop.address);
                reconnectToCurrent();
            } catch (Exception error) { toast(Remote.explain(this, error)); }
        });
    }

    private EditText field(String value,String hint) {
        EditText input = new EditText(this);
        input.setText(value); input.setHint(hint); input.setSingleLine(true);
        input.setTextColor(INK); input.setHintTextColor(MUTED); input.setTextSize(15);
        input.setTextDirection(View.TEXT_DIRECTION_FIRST_STRONG);
        pad(input,12,8); input.setBackground(shape(this,RAISED,11,LINE));
        return input;
    }

    /** A field whose name stays visible above it while the user types (a hint disappears). */
    private void labelled(LinearLayout group, String label, EditText input) {
        TextView caption = text(label, 13, MUTED, true);
        input.setId(View.generateViewId());
        caption.setLabelFor(input.getId());
        full(group, caption, -2);
        space(group, 4);
        full(group, input, 48);
    }

    private void prompt(String title,String initial,String hint,String accept,Use<String> answer) {
        LinearLayout group = column(); pad(group,16,9);
        EditText input = field(initial,hint); input.setSelectAllOnFocus(true); full(group,input,52);
        AlertDialog value = dialogBuilder().setTitle(title).setView(group).setNegativeButton(getString(R.string.cancel),null)
            .setPositiveButton(accept,(window,which) -> answer.use(input.getText().toString())).create();
        value.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
        dialog(value);
    }

    private void menu(String title,String[] options,Use<Integer> pick) {
        if (options.length == 0) return;
        ArrayAdapter<String> items = new ArrayAdapter<String>(this,android.R.layout.simple_list_item_1,options) {
            @Override public View getView(int position,View reuse,ViewGroup parent) {
                TextView item = (TextView) super.getView(position,reuse,parent);
                item.setTextColor(INK); return item;
            }
        };
        dialog(dialogBuilder().setTitle(title).setAdapter(items,(window,index) -> pick.use(index))
            .setNegativeButton(getString(R.string.cancel),null).create());
    }

    private void confirm(String title,String subtitle,String accept,Runnable tap) {
        dialog(dialogBuilder().setTitle(title).setMessage(subtitle).setNegativeButton(getString(R.string.cancel),null)
            .setPositiveButton(accept,(window,which) -> tap.run()).create());
    }

    private AlertDialog.Builder dialogBuilder() {
        return new AlertDialog.Builder(this, light ? R.style.PrivateDialogLight : R.style.PrivateDialogDark);
    }

    private void dialog(AlertDialog dialog) {
        dialog.show();
        int titleId = getResources().getIdentifier("alertTitle","id","android");
        TextView title = titleId == 0 ? null : dialog.findViewById(titleId);
        if (title != null) title.setTextColor(INK);
        TextView body = dialog.findViewById(android.R.id.message);
        if (body != null) body.setTextColor(INK);
        if (Design.themed && dialog.getWindow() != null)
            dialog.getWindow().setBackgroundDrawable(Design.shape(this,SURFACE,18,LINE));
        int buttonColor = Design.themed ? (light ? INK : LIME) : light ? Color.rgb(58,110,22) : LIME;
        for (int which : new int[]{AlertDialog.BUTTON_POSITIVE,AlertDialog.BUTTON_NEGATIVE,AlertDialog.BUTTON_NEUTRAL}) {
            Button button = dialog.getButton(which);
            if (button != null) button.setTextColor(buttonColor);
        }
        dialog.getWindow().getDecorView().setLayoutDirection(getResources().getConfiguration().getLayoutDirection());
        dialog.getWindow().setBackgroundDrawable(shape(this,SURFACE,22,LINE));
    }

    private void message(String message,String button,Runnable tap) {
        LinearLayout banner = column(); pad(banner,13,11); banner.setBackground(shape(this,SURFACE,16,LINE));
        full(banner,text(message,15,INK,false),-2);
        space(banner,9); full(banner,action(null,button,false,tap),48); full(content,banner,-2);
    }

    /** Without these the phone silences laptop alerts soon after the owner leaves the app. */
    private void backgroundWarning() {
        if (!BackgroundAccess.allowed(this)) {
            space(content, 10);
            message(getString(R.string.background_battery_hint), getString(R.string.background_battery_allow),
                () -> BackgroundAccess.ask(this));
        } else if (BackgroundAccess.needsLaunchReview()) {
            space(content, 10);
            message(getString(R.string.background_launch_hint), getString(R.string.background_launch_open),
                () -> BackgroundAccess.openLaunchList(this));
        }
    }

    private AlertDialog settingsDialog;

    private void settings() {
        LinearLayout list = column(); pad(list,14,6);
        settingRow(list,"address",getString(R.string.computer_address),address.isEmpty() ? getString(R.string.not_configured) : address,() -> closeSettings(this::editAddress));
        settingRow(list,"theme",getString(R.string.appearance),themeLabel(),this::pickTheme);
        settingRow(list, "computer", getString(R.string.phone_host_title), getString(R.string.phone_host_settings_hint),
            () -> closeSettings(() -> startActivity(new Intent(this, PhoneHostSettingsActivity.class)
                .putExtra(PhoneRelayClient.ADDRESS, address))));
        settingRow(list, "language", getString(R.string.language), getString(languageLabel(AppSettings.language())), this::pickLanguage);
        toggleRow(list,getString(R.string.auto_reconnect),getString(R.string.auto_reconnect_hint),
            AppSettings.autoReconnect(),AppSettings::autoReconnect);
        toggleRow(list,getString(R.string.slow_network),getString(R.string.slow_network_hint),AppSettings.slowNetwork(),AppSettings::slowNetwork);
        toggleRow(list,getString(R.string.video_in_background),getString(R.string.video_in_background_hint),
            AppSettings.videoInBackground(),AppSettings::videoInBackground);
        settingRow(list, "stats-card", getString(R.string.stats_card_title),
            getString(StatsCardOptions.modeLabel(AppSettings.streamStats().mode())),
            () -> closeSettings(() -> StatsCardOptions.show(this, false, null)));
        settingRow(list,"test",getString(R.string.test_connection),getString(R.string.test_connection_hint),this::testConnection);
        settingRow(list,"lock",getString(R.string.connection_security),DeviceAuth.paired(address) ? getString(R.string.paired_with_device_key) : getString(R.string.not_paired_with_device_key),
            () -> closeSettings(this::securityMenu));
        settingRow(list, "app-lock", getString(R.string.app_lock), getString(AppLock.enabled(this) ? R.string.app_lock_on : R.string.app_lock_off),
            () -> closeSettings(this::openAppLock));
        toggleRow(list, getString(R.string.uac_alert_channel), getString(R.string.uac_alert_setting_hint),
            UacAlerts.enabled(address) && UacAlerts.allowed(this), this::toggleUacAlerts);
        String version = "";
        try { version = getPackageManager().getPackageInfo(getPackageName(),0).versionName; } catch (Exception ignored) {}
        space(list,10);
        TextView about = text(getString(R.string.about_app, version),13,MUTED,false);
        about.setGravity(Gravity.CENTER); full(list,about,-2);
        space(list,10);
        full(list,action(null,getString(R.string.support_app),false,this::openSupport),48);
        ScrollView scroll = new ScrollView(this); scroll.addView(list);
        settingsDialog = dialogBuilder().setTitle(getString(R.string.settings)).setView(scroll).setPositiveButton(getString(R.string.done),null).create();
        dialog(settingsDialog);
    }

    private void openSupport() {
        Intent browser = new Intent(Intent.ACTION_VIEW, Uri.parse(SUPPORT_URL));
        browser.addCategory(Intent.CATEGORY_BROWSABLE);
        try {
            startActivity(browser);
        } catch (ActivityNotFoundException e) {
            toast(getString(R.string.support_open_failed));
        }
    }

    private void toggleUacAlerts(boolean enabled) {
        if (!enabled) {
            UacAlerts.disable(this, address);
        } else if (!trustedPhone || !DeviceAuth.paired(address)) {
            closeSettings(() -> toast(getString(R.string.uac_alert_pair_first)));
        } else if (!UacAlerts.allowed(this)) {
            uacPermissionAddress = address;
            closeSettings(() -> requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, REQ_UAC_NOTIFICATIONS));
        } else {
            UacAlerts.enable(this, address);
            BackgroundAccess.ask(this);
        }
    }

    private void openAppLock() {
        startActivityForResult(AppLockActivity.intent(this, AppLock.enabled(this)
            ? AppLockActivity.Mode.CONFIRM : AppLockActivity.Mode.NEW_PASSWORD), REQ_APP_LOCK);
    }

    /** Shown only after the current password, pattern or fingerprint was given again. */
    private void appLockMenu() {
        boolean pattern = AppLock.has(this, AppLock.Secret.PATTERN), fingerprint = AppLock.fingerprintEnabled(this);
        List<String> labels = new ArrayList<>();
        List<Runnable> actions = new ArrayList<>();
        labels.add(getString(R.string.app_lock_change_password));
        actions.add(() -> startActivity(AppLockActivity.intent(this, AppLockActivity.Mode.NEW_PASSWORD)));
        labels.add(getString(pattern ? R.string.app_lock_change_pattern : R.string.app_lock_add_pattern));
        actions.add(() -> startActivity(AppLockActivity.intent(this, AppLockActivity.Mode.NEW_PATTERN)));
        if (pattern) {
            labels.add(getString(R.string.app_lock_remove_pattern));
            actions.add(() -> AppLock.removePattern(this));
        }
        if (AppLock.fingerprintSupported(this)) {
            labels.add(getString(fingerprint ? R.string.app_lock_remove_fingerprint : R.string.app_lock_add_fingerprint));
            actions.add(() -> {
                if (fingerprint) AppLock.fingerprintEnabled(this, false);
                else startActivity(AppLockActivity.intent(this, AppLockActivity.Mode.NEW_FINGERPRINT));
            });
        }
        labels.add(getString(R.string.app_lock_turn_off));
        actions.add(() -> AppLock.disable(this));
        menu(getString(R.string.app_lock), labels.toArray(new String[0]), index -> actions.get(index).run());
    }

    @Override public void onRequestPermissionsResult(int request, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(request, permissions, results);
        if (request == 201 || request == REQ_TAILNET_NOTIFICATIONS) {
            UacAlerts.resume(this);
            return;
        }
        if (request != REQ_UAC_NOTIFICATIONS) return;
        String endpoint = uacPermissionAddress;
        uacPermissionAddress = null;
        if (UacAlerts.allowed(this) && endpoint != null && AppSettings.laptop(endpoint) != null && DeviceAuth.paired(endpoint)) UacAlerts.enable(this, endpoint);
        else toast(getString(R.string.uac_alert_need_permission));
    }

    private void startTrustedNotifications() {
        if (UacAlerts.allowed(this)) {
            UacAlerts.resume(this);
        } else if (!getPreferences(0).getBoolean("notificationsAsked", false) && hasWindowFocus()) {
            getPreferences(0).edit().putBoolean("notificationsAsked", true).apply();
            requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, REQ_TAILNET_NOTIFICATIONS);
        }
    }

    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if (focused && trustedPhone) startTrustedNotifications();
    }

    private void closeSettings(Runnable next) {
        if (settingsDialog != null) settingsDialog.dismiss();
        next.run();
    }

    private void settingRow(LinearLayout list,String key,String title,String value,Runnable tap) {
        LinearLayout row = column(); pad(row,14,11); row.setBackground(shape(this,RAISED,14,LINE));
        full(row,text(title,16,INK,true),-2);
        TextView detail = text(value,13,MUTED,false); detail.setSingleLine(true);
        detail.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE); full(row,detail,-2);
        row.setTag(key); row.setClickable(true); row.setOnClickListener(view -> tap.run());
        space(list,8); full(list,row,-2);
    }

    private void toggleRow(LinearLayout list,String title,String detail,boolean value,Use<Boolean> save) {
        LinearLayout row = row(); pad(row,14,10); row.setBackground(shape(this,RAISED,14,LINE));
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout words = column();
        full(words,text(title,16,INK,true),-2); full(words,text(detail,13,MUTED,false),-2);
        row.addView(words,new LinearLayout.LayoutParams(0,-2,1));
        Switch toggle = new Switch(this); toggle.setChecked(value);
        toggle.setOnCheckedChangeListener((button,on) -> save.use(on));
        row.addView(toggle,-2,-2);
        row.setOnClickListener(view -> toggle.toggle());
        space(list,8); full(list,row,-2);
    }

    /** Dark, light, follow device, then the ten named themes (same set as Rafeeq Al-Darb's text Qur'an). */
    private static final String[] THEME_MODES = {AppSettings.DARK,AppSettings.LIGHT,AppSettings.SYSTEM,
        "classic","night","sepia","madinah","charcoal","azure","emerald","parchment","rose","contrast"};
    private static final int[] THEME_NAMES = {R.string.theme_dark,R.string.theme_light,R.string.theme_system,
        R.string.theme_classic,R.string.theme_night,R.string.theme_sepia,R.string.theme_madinah,R.string.theme_charcoal,
        R.string.theme_azure,R.string.theme_emerald,R.string.theme_parchment,R.string.theme_rose,R.string.theme_contrast};

    private String themeLabel() {
        String mode = AppSettings.theme();
        for (int i = 0; i < THEME_MODES.length; i++) if (THEME_MODES[i].equals(mode)) return getString(THEME_NAMES[i]);
        return getString(R.string.theme_dark);
    }

    private void pickTheme() {
        String[] modes = THEME_MODES;
        String[] names = new String[THEME_NAMES.length];
        for (int i = 0; i < names.length; i++) names[i] = getString(THEME_NAMES[i]);
        menu(getString(R.string.appearance),names,index -> {
            AppSettings.theme(modes[index]);
            if (settingsDialog != null) settingsDialog.dismiss();
            recreate();
        });
    }

    private static int languageLabel(String language) {
        return switch (language) {
            case AppSettings.ARABIC -> R.string.language_arabic;
            case AppSettings.ENGLISH -> R.string.language_english;
            default -> R.string.language_system;
        };
    }

    private void pickLanguage() {
        String[] choices = {AppSettings.SYSTEM, AppSettings.ARABIC, AppSettings.ENGLISH};
        String current = AppSettings.language();
        String[] labels = new String[choices.length];
        int checked = 0;
        for (int index = 0; index < choices.length; index++) {
            labels[index] = getString(languageLabel(choices[index]));
            if (choices[index].equals(current)) checked = index;
        }
        dialog(dialogBuilder().setTitle(R.string.language)
            .setSingleChoiceItems(labels, checked, (picker, index) -> {
                picker.dismiss();
                String selected = choices[index];
                if (selected.equals(current)) return;
                AppSettings.language(selected);
                if (settingsDialog != null) settingsDialog.dismiss();
                recreate();
            }).setNegativeButton(R.string.cancel, null).create());
    }

    private void testConnection() {
        if (address.isEmpty()) { toast(getString(R.string.set_computer_address_first)); return; }
        String endpoint = address;
        toast(getString(R.string.testing_connection));
        work(() -> {
            long started = System.nanoTime();
            new Remote(endpoint).details();
            return (System.nanoTime() - started) / 1_000_000L;
        },ms -> toast(getString(DeviceAuth.paired(endpoint) ? R.string.signed_connection_test_result : R.string.connection_test_result, ms)),this::toast);
    }

    private void securityMenu() {
        if (address.isEmpty()) { toast(getString(R.string.set_computer_address_first)); return; }
        if (!DeviceAuth.paired(address)) { pairDevice(); return; }
        String endpoint = address;
        menu(getString(R.string.connection_security),new String[]{getString(R.string.pair_again),getString(R.string.unpair_from_phone)},index -> {
            if (index == 0) pairDevice();
            else confirm(getString(R.string.unpair),getString(R.string.unpair_confirmation),getString(R.string.unpair),() -> {
                forgetLaptop(endpoint);
                if (endpoint.equals(address)) reconnectToCurrent();
            });
        });
    }

    private void pairDevice() {
        String endpoint = address;
        prompt(getString(R.string.pair_device),"",getString(R.string.pairing_code_from_computer),getString(R.string.pair),code -> {
            work(() -> DeviceAuth.pair(endpoint,code,android.os.Build.MODEL),result -> {
                if (AppSettings.laptop(endpoint) == null) { forgetLaptop(endpoint); return; }
                dialog(dialogBuilder().setTitle(getString(R.string.paired))
                    .setMessage(getString(result.trusted ? R.string.paired_fingerprint_trusted : R.string.paired_fingerprint_untrusted, result.compare))
                    .setPositiveButton(getString(R.string.ok),null).create());
                UacAlerts.resume(this);
                if (endpoint.equals(address)) { status = ""; connect(); }
            },this::toast);
        });
    }

    private void forgetLaptop(String endpoint) {
        DeviceAuth.forget(endpoint);
        DesktopKeys.remove(this, endpoint);
        DesktopKeys.remove(this, endpoint + "#windows-server");
        DesktopKeys.remove(this, endpoint + "#windows-credentials");
        UacAlerts.disable(this, endpoint);
    }

    private LinearLayout buildLaptopThemeButton() {
        LinearLayout view = row();
        view.setGravity(Gravity.CENTER);
        pad(view, 7, 4);
        button(view, RAISED, 14, LINE);
        view.setFocusable(true);
        view.setOnClickListener(v -> toggleLaptopTheme());
        populateLaptopThemeButton(view);
        return view;
    }

    private void populateLaptopThemeButton(LinearLayout view) {
        if (view == null) return;
        view.removeAllViews();
        String iconName = TasksApi.MODE_LIGHT.equals(laptopThemeMode) ? "sun" : "moon";
        String title = togglingLaptopTheme ? getString(R.string.laptop_theme_switching)
            : TasksApi.MODE_DARK.equals(laptopThemeMode) ? getString(R.string.laptop_theme_dark)
            : TasksApi.MODE_LIGHT.equals(laptopThemeMode) ? getString(R.string.laptop_theme_light)
            : getString(R.string.laptop_theme_tile_label);
        view.addView(new Icon(this, iconName, INK), d(18), d(18));
        TextView label = text(title, 14, INK, true);
        label.setSingleLine(true);
        label.setEllipsize(TextUtils.TruncateAt.END);
        pad(label, 6, 0);
        view.addView(label);
        view.setEnabled(!togglingLaptopTheme);
        view.setContentDescription(getString(R.string.laptop_theme_button_desc, title));
    }

    private void fetchLaptopTheme(String endpoint) {
        if (endpoint == null || endpoint.isEmpty() || togglingLaptopTheme || AppLock.locked(this)) return;
        int revision = ++laptopThemeRevision;
        work(() -> new TasksApi(endpoint).getTheme(), state -> {
            if (revision != laptopThemeRevision || !endpoint.equals(address)) return;
            if (state.isKnown()) {
                laptopThemeMode = state.apps;
                AppSettings.laptopTheme(endpoint, state.apps);
                populateLaptopThemeButton(laptopThemeButton);
                LaptopThemeTile.requestRefresh(this);
            }
        }, ignored -> { /* Keep cached or default label quietly if theme route is temporarily unavailable. */ });
    }

    private void toggleLaptopTheme() {
        if (togglingLaptopTheme || !trustedPhone || address.isEmpty() || AppLock.locked(this)) return;
        String endpoint = address;
        int revision = ++laptopThemeRevision;
        togglingLaptopTheme = true;
        populateLaptopThemeButton(laptopThemeButton);
        work(() -> new TasksApi(endpoint).toggleTheme(), state -> {
            if (revision != laptopThemeRevision || !endpoint.equals(address)) return;
            togglingLaptopTheme = false;
            if (state.isKnown()) {
                laptopThemeMode = state.apps;
                AppSettings.laptopTheme(endpoint, state.apps);
                LaptopThemeTile.requestRefresh(this);
            }
            populateLaptopThemeButton(laptopThemeButton);
            toast(getString(state.isDark()
                ? R.string.laptop_theme_switched_dark : R.string.laptop_theme_switched_light));
        }, error -> {
            if (revision != laptopThemeRevision || !endpoint.equals(address)) return;
            togglingLaptopTheme = false;
            populateLaptopThemeButton(laptopThemeButton);
            toast(error);
        });
    }

    private void toast(String value) { if (!isFinishing()) Toast.makeText(this,value,Toast.LENGTH_LONG).show(); }
    private static String parent(String path) { int cut = path.lastIndexOf('/'); return cut < 0 ? "" : path.substring(0,cut); }
    private static String basename(String path) { return path.substring(path.lastIndexOf('/') + 1); }
    private static int subtle(int tint) { return (tint & 0x00ffffff) | 0x24000000; }

    private interface Get<T> { T get() throws Exception; }
    private interface Use<T> { void use(T result); }

    private <T> void work(Get<T> operation, Use<T> success, Use<String> failure) {
        work(workers, operation, success, failure);
    }

    private <T> void work(ExecutorService executor, Get<T> operation, Use<T> success, Use<String> failure) {
        executor.execute(() -> {
            try {
                T value = operation.get();
                runOnUiThread(() -> { if (!isDestroyed() && !isFinishing()) success.use(value); });
            } catch (Exception error) {
                runOnUiThread(() -> { if (!isDestroyed() && !isFinishing()) failure.use(Remote.explain(this, error)); });
            }
        });
    }
}
