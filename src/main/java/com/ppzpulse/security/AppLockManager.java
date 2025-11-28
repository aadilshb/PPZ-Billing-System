package com.ppzpulse.security;

import com.ppzpulse.dao.ShopSettingsDao;
import com.ppzpulse.model.ShopSettings;
import com.ppzpulse.ui.LockScreenController;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.input.InputEvent;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.stage.StageStyle;
import javafx.stage.Window;

import java.time.Duration;
import java.util.Timer;
import java.util.TimerTask;
import java.util.concurrent.atomic.AtomicBoolean;

public class AppLockManager {

    private static AppLockManager INSTANCE;
    private final ShopSettingsDao settingsDao = new ShopSettingsDao();
    private ShopSettings settings;

    // state
    private final AtomicBoolean locked = new AtomicBoolean(false);
    private int runtimeFailedAttempts = 0; // resets on restart if you want
    private final int MAX_ATTEMPTS = 5;

    // inactivity
    private Timer inactivityTimer;
    private long inactivityMillis = Duration.ofMinutes(15).toMillis();

    private Stage ownerStage;
    
 // track overlay and original effect so we can restore later
    private javafx.scene.effect.Effect originalEffect = null;
    private javafx.scene.Node overlayNode = null;

    // track whether the app truly went to background (no windows focused)
    private volatile boolean appWentToBackground = false;

    private AppLockManager() {
        loadSettings();
    }

    public static synchronized AppLockManager getInstance() {
        if (INSTANCE == null) INSTANCE = new AppLockManager();
        return INSTANCE;
    }

    private void loadSettings() {
        settings = settingsDao.get();
        // ensure sensible defaults for auto-lock
        if (settings.getAutoLockMinutes() <= 0 && settings.getAutoLockMinutes() != -1) {
            settings.setAutoLockMinutes(15);
        }
        inactivityMillis = settings.getAutoLockMinutes() <= 0 ? -1 : Duration.ofMinutes(settings.getAutoLockMinutes()).toMillis();

        // Reset DB-stored failed attempts on startup only if not already zero
        if (settings.getFailedPinAttempts() != 0) {
            settings.setFailedPinAttempts(0);
            settingsDao.save(settings);
        }
        runtimeFailedAttempts = 0;
    }

    /**
     * Register the primary stage so AppLockManager can hook focus/scene events.
     * Call this from Application.start(...) after stage.show().
     */
    public void registerStage(Stage primary) {
	    this.ownerStage = primary;
	
	    // If PIN is enabled at startup, mark locked and show once.
	    if (settings.isPinEnabled()) {
	        locked.set(true);
	        Platform.runLater(this::showLockIfNeeded);
	    }
	
	    // Start/reset the inactivity timer so auto-lock works
	    resetInactivityTimer();
	
	    // add global input event filter to reset inactivity timer (scene might not be ready yet)
	    Scene scene = primary.getScene();
	    if (scene != null) {
	        addInputFilter(scene);
	    } else {
	        primary.sceneProperty().addListener((obs, oldS, newS) -> {
	            if (newS != null) addInputFilter(newS);
	        });
	    }
	}

    /**
     * Returns true if any Window belonging to the application is showing and focused.
     * This prevents treating internal dialogs as 'app background'.
     */
    private boolean isAnyAppWindowFocused() {
        for (Window w : Window.getWindows()) {
            try {
                if (w.isShowing() && w.isFocused()) return true;
            } catch (Exception ignore) {}
        }
        return false;
    }

    private void addInputFilter(Scene s) {
        s.addEventFilter(InputEvent.ANY, e -> resetInactivityTimer());
    }

    private void resetInactivityTimer() {
        if (inactivityMillis <= 0) return; // "Never" option
        if (inactivityTimer != null) {
            inactivityTimer.cancel();
        }
        inactivityTimer = new Timer("InactivityTimer", true);
        inactivityTimer.schedule(new TimerTask() {
            @Override
            public void run() {
                Platform.runLater(() -> lockNow());
            }
        }, inactivityMillis);
    }

    public void setAutoLockMinutes(int minutes) {
        // reload latest settings from DB to avoid overwriting unrelated fields
        ShopSettings fresh = settingsDao.get();
        fresh.setAutoLockMinutes(minutes);
        inactivityMillis = minutes <= 0 ? -1 : Duration.ofMinutes(minutes).toMillis();
        settingsDao.save(fresh);
        // update our cached copy to match DB
        this.settings = fresh;
        resetInactivityTimer();
    }

    public void setPinEnabled(boolean enabled) {
        ShopSettings fresh = settingsDao.get();
        fresh.setPinEnabled(enabled);
        // if disabling pin, maybe also clear appPin? (your UI handles explicit clearing)
        settingsDao.save(fresh);
        this.settings = fresh;
    }

    public boolean isPinEnabled() { return settings.isPinEnabled(); }

    public void setPin(String pin) {
        ShopSettings fresh = settingsDao.get();
        fresh.setAppPin(pin);
        // when setting pin programmatically, probably want to enable it too
        fresh.setPinEnabled(true);
        // reset failed attempts
        fresh.setFailedPinAttempts(0);
        settingsDao.save(fresh);
        this.settings = fresh;
    }

    public void lockNow() {
        if (!settings.isPinEnabled()) return;
        locked.set(true);
        // show lock UI
        showLockDialog();
    }

    public boolean isLocked() { return locked.get(); }

    private void showLockIfNeeded() {
        // Only show lock dialog if we are actually locked.
        // This avoids re-opening immediately after a successful unlock.
        if (!settings.isPinEnabled()) return;
        if (!locked.get()) return;
        showLockDialog();
    }

    private void showLockDialog() {
	    if (ownerStage == null) {
	        // fallback: still attempt to show modal without dimming
	        showLockDialogPlain();
	        return;
	    }
	
	    Stage lockStage = null;
	    try {
	        // prepare lock UI
	        FXMLLoader loader = new FXMLLoader(getClass().getResource("/ui/LockScreen.fxml"));
	        Parent lockRoot = loader.load();
	        LockScreenController ctrl = loader.getController();
	        ctrl.setOwner(ownerStage);
	        ctrl.setManager(this);
	
	        // create lock stage
	        lockStage = new Stage(StageStyle.UNDECORATED);
	        lockStage.initOwner(ownerStage);
	        lockStage.initModality(Modality.APPLICATION_MODAL);
	        lockStage.setScene(new javafx.scene.Scene(lockRoot));
	        lockStage.setAlwaysOnTop(true);
	
	        // DIM + BLUR the ownerStage content (if possible)
	        try {
	            javafx.scene.Scene ownerScene = ownerStage.getScene();
	            if (ownerScene != null) {
	                javafx.scene.Parent ownerRoot = ownerScene.getRoot();
	
	                // store original effect
	                originalEffect = ownerRoot.getEffect();
	
	                // apply blur effect
	                javafx.scene.effect.GaussianBlur blur = new javafx.scene.effect.GaussianBlur(50);
	                ownerRoot.setEffect(blur);
	
	                // create a full-size overlay region that blocks input and dims background
	                javafx.scene.layout.Region overlay = new javafx.scene.layout.Region();
	                overlay.setStyle("-fx-background-color: rgba(0,0,0,0.45);");
	                overlay.setPickOnBounds(true); // blocks mouse events to underlying nodes
	
	                // bind overlay size to scene so it always covers the window
	                overlay.prefWidthProperty().bind(ownerScene.widthProperty());
	                overlay.prefHeightProperty().bind(ownerScene.heightProperty());
	
	                // if owner root is a Pane (StackPane, BorderPane etc.) we can add overlay as child
	                if (ownerRoot instanceof javafx.scene.layout.Pane) {
	                    javafx.scene.layout.Pane p = (javafx.scene.layout.Pane) ownerRoot;
	                    p.getChildren().add(overlay); // last child sits above
	                    overlayNode = overlay;
	                } else {
	                    // fallback: we keep blur but cannot add overlay as child
	                    overlayNode = null;
	                }
	            }
	        } catch (Exception ex) {
	            ex.printStackTrace();
	            originalEffect = null;
	            overlayNode = null;
	        }
	
	        // show the blocking lock dialog
	        lockStage.showAndWait();
	
	    } catch (Exception ex) {
	        ex.printStackTrace();
	        // fallback
	        showLockDialogPlain();
	    } finally {
	        // restore blur/effect & remove overlay
	        try {
	            if (ownerStage != null) {
	                javafx.scene.Scene ownerScene = ownerStage.getScene();
	                if (ownerScene != null) {
	                    javafx.scene.Parent ownerRoot = ownerScene.getRoot();
	                    if (overlayNode != null && ownerRoot instanceof javafx.scene.layout.Pane) {
	                        try {
	                            ((javafx.scene.layout.Pane) ownerRoot).getChildren().remove(overlayNode);
	                        } catch (Exception ignore) {}
	                        overlayNode = null;
	                    }
	                    try {
	                        ownerRoot.setEffect(originalEffect);
	                    } catch (Exception ignore) {}
	                    originalEffect = null;
	                }
	            }
	        } catch (Exception ignore) {}
	        // reset inactivity timer only if unlocked
	        if (!locked.get()) resetInactivityTimer();
	    }
	}

	private void showLockDialogPlain() {
	    try {
	        FXMLLoader loader = new FXMLLoader(getClass().getResource("/ui/LockScreen.fxml"));
	        Parent root = loader.load();
	        LockScreenController ctrl = loader.getController();
	        ctrl.setOwner(ownerStage);
	        ctrl.setManager(this);
	        Stage st = new Stage(StageStyle.UNDECORATED);
	        st.initOwner(ownerStage);
	        st.initModality(Modality.APPLICATION_MODAL);
	        st.setScene(new javafx.scene.Scene(root));
	        st.showAndWait();
	    } catch (Exception ex) {
	        ex.printStackTrace();
	        locked.set(false);
	    }
	}
    

    /**
     * Attempt to verify PIN. Returns true if unlocked.
     * On success we clear locked flag and reset counters/flags.
     */
	public synchronized boolean verifyPin(String pin) {
	    // check global lockout quickly using cached runtime counter + db counter
	    // but when we need to persist failedAttempts we must use fresh row
	    ShopSettings fresh = settingsDao.get();

	    if (fresh.getFailedPinAttempts() >= MAX_ATTEMPTS || runtimeFailedAttempts >= MAX_ATTEMPTS) {
	        return false;
	    }

	    if (fresh.getAppPin() != null && fresh.getAppPin().equals(pin)) {
	        // success
	        locked.set(false);
	        runtimeFailedAttempts = 0;
	        fresh.setFailedPinAttempts(0);
	        settingsDao.save(fresh);
	        this.settings = fresh;
	        appWentToBackground = false;
	        resetInactivityTimer();
	        return true;
	    } else {
	        // failure
	        runtimeFailedAttempts++;
	        int total = fresh.getFailedPinAttempts() + 1;
	        fresh.setFailedPinAttempts(total);
	        settingsDao.save(fresh);
	        this.settings = fresh;
	        return false;
	    }
	}

    /**
     * Change pin: requires current pin to match.
     */
	public synchronized void changePin(String current, String next) {
	    ShopSettings fresh = settingsDao.get();
	    if (fresh.getAppPin() == null || !fresh.getAppPin().equals(current)) {
	        throw new IllegalArgumentException("Current PIN does not match");
	    }
	    fresh.setAppPin(next);
	    fresh.setPinEnabled(true);
	    fresh.setFailedPinAttempts(0);
	    settingsDao.save(fresh);
	    this.settings = fresh;
	}

    /**
     * Disable pin - requires current pin
     */
	public synchronized void disablePin(String current) {
	    ShopSettings fresh = settingsDao.get();
	    if (fresh.getAppPin() == null || !fresh.getAppPin().equals(current)) {
	        throw new IllegalArgumentException("Current PIN does not match");
	    }
	    fresh.setAppPin(null);
	    fresh.setPinEnabled(false);
	    fresh.setFailedPinAttempts(0);
	    settingsDao.save(fresh);
	    this.settings = fresh;
	}

    /**
     * Provide hook for settings to read current failed attempts and reset if needed.
     */
    public int getFailedAttempts() {
        return settings.getFailedPinAttempts();
    }
}