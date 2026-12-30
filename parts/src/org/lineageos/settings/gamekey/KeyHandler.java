/*
 * SPDX-FileCopyrightText: Evolution X
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.gamekey;

import android.app.ActivityOptions;
import android.app.ActivityTaskManager;
import android.app.KeyguardManager;
import android.app.NotificationManager;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.database.ContentObserver;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.hardware.display.DisplayManager;
import android.hardware.input.InputManager;
import android.media.AudioManager;
import android.net.Uri;
import android.net.wifi.WifiManager;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.os.UserHandle;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.provider.MediaStore;
import android.provider.Settings;
import android.util.Log;
import android.view.Display;
import android.view.DisplayInfo;
import android.view.InputDevice;
import android.view.KeyCharacterMap;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.Surface;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;

import com.android.internal.os.DeviceKeyHandler;

import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

public class KeyHandler implements DeviceKeyHandler {
    private static final String TAG = "IngresGameKeyHandler";

    private static final String ACTION_TRIGGER_SLIDER_OPEN =
            "org.lineageos.settings.ACTION_TRIGGER_SLIDER_OPEN";
    private static final String ACTION_MAPPER_CAPTURE_KEY =
            "com.crdroid.gamespace.ACTION_MAPPER_CAPTURE_KEY";
    private static final String ACTION_TOGGLE_BYPASS_CHARGE =
            "org.lineageos.settings.ACTION_TOGGLE_BYPASS_CHARGE";
    private static final String PARTS_PACKAGE = "org.lineageos.settings";
    private static final String GAMESPACE_PACKAGE = "com.crdroid.gamespace";
    private static final String WALLET_PACKAGE = "com.google.android.apps.walletnfcrel";

    private static final String SETTING_GS_ACTIVE = "gamespace_active_session";
    private static final String SETTING_GS_EDITING = "gamespace_mapper_editing";
    private static final String SETTING_GS_MAPPINGS = "gamespace_active_mappings";

    private static final String VTOUCH_PATH = "/sys/devices/virtual/touch/touch_dev/vtouch";
    private static final long LONG_PRESS_DELAY_MS = 420L;

    private static final class ActiveTouch {
        final int pointerId;
        final float x;
        final float y;

        ActiveTouch(int pointerId, float x, float y) {
            this.pointerId = pointerId;
            this.x = x;
            this.y = y;
        }
    }

    private final Context mContext;
    private final Handler mHandler;
    private final PowerManager mPowerManager;
    private final AudioManager mAudioManager;
    private final NotificationManager mNotificationManager;
    private final CameraManager mCameraManager;
    private final KeyguardManager mKeyguardManager;
    private final Vibrator mVibrator;
    private final DisplayManager mDisplayManager;
    private final InputManager mInputManager;

    private final PowerManager.WakeLock mActionWakeLock;
    private WifiManager.WifiLock mGameWifiLock;

    private String mRearCameraId;
    private int mMaxTorchLevel = 1;
    private volatile boolean mTorchEnabled = false;
    private final boolean[] mVtouchDown = new boolean[]{false, false};

    private volatile boolean mGameSpaceActive = false;
    private volatile boolean mMapperEditing = false;
    private volatile Map<Integer, float[]> mActiveMappings = new HashMap<>();

    private final LinkedHashMap<Integer, ActiveTouch> mActiveTouches = new LinkedHashMap<>();
    private long mGestureDownTime = 0L;

    private volatile boolean mMasterEnabled = true;
    private volatile boolean mAllowScreenOff = false;
    private volatile String mLeftSingle = GameKeyPrefs.ACTION_NONE;
    private volatile String mLeftLong = GameKeyPrefs.ACTION_TORCH;
    private volatile String mRightSingle = GameKeyPrefs.ACTION_NONE;
    private volatile String mRightLong = GameKeyPrefs.ACTION_CAMERA;
    private volatile String mLeftApp = "";
    private volatile String mRightApp = "";
    private volatile String mSliderLeftAction = GameKeyPrefs.ACTION_NONE;
    private volatile String mSliderRightAction = GameKeyPrefs.ACTION_NONE;
    private volatile String mSliderLeftApp = "";
    private volatile String mSliderRightApp = "";
    private volatile boolean mSliderLeftReverse = false;
    private volatile boolean mSliderRightReverse = false;
    private volatile boolean mSliderLeftSleepOnClose = false;
    private volatile boolean mSliderRightSleepOnClose = false;
    private volatile String mSliderLeftMuteMode = GameKeyPrefs.MUTE_MODE_SILENT;
    private volatile String mSliderRightMuteMode = GameKeyPrefs.MUTE_MODE_SILENT;

    private final boolean[] mSliderActiveByUs = new boolean[]{false, false};
    private final String[] mSliderActiveAction = new String[]{null, null};
    private final String[] mSliderLaunchedPkg = new String[]{null, null};
    private final boolean[] mSliderWasScreenOff = new boolean[]{false, false};
    private final int[] mSliderPrevRinger = new int[]{-1, -1};

    private boolean mLeftLongFired = false;
    private boolean mRightLongFired = false;
    private boolean mLeftConsumedInGame = false;
    private boolean mRightConsumedInGame = false;

    private static final long VOLUME_REPEAT_INTERVAL_MS = 130L;
    private static final int VOLUME_REPEAT_MAX_STEPS = 40;
    private int mLeftVolRepeatCount = 0;
    private int mRightVolRepeatCount = 0;
    private int mLeftVolKeyHeld = 0;
    private int mRightVolKeyHeld = 0;
    private long mLeftVolDownTime = 0L;
    private long mRightVolDownTime = 0L;

    private final Runnable mLeftVolRepeatRunnable = new Runnable() {
        @Override
        public void run() {
            if (!mLeftLongFired || mLeftVolRepeatCount >= VOLUME_REPEAT_MAX_STEPS) {
                releaseHeldVolumeKey(true);
                return;
            }
            String action = mLeftLong;
            if (GameKeyPrefs.ACTION_VOLUME_UP.equals(action)) {
                mLeftVolRepeatCount++;
                repeatVolumeHold(true, KeyEvent.KEYCODE_VOLUME_UP, mLeftVolRepeatCount);
                mHandler.postDelayed(this, VOLUME_REPEAT_INTERVAL_MS);
            } else if (GameKeyPrefs.ACTION_VOLUME_DOWN.equals(action)) {
                mLeftVolRepeatCount++;
                repeatVolumeHold(true, KeyEvent.KEYCODE_VOLUME_DOWN, mLeftVolRepeatCount);
                mHandler.postDelayed(this, VOLUME_REPEAT_INTERVAL_MS);
            }
        }
    };

    private final Runnable mRightVolRepeatRunnable = new Runnable() {
        @Override
        public void run() {
            if (!mRightLongFired || mRightVolRepeatCount >= VOLUME_REPEAT_MAX_STEPS) {
                releaseHeldVolumeKey(false);
                return;
            }
            String action = mRightLong;
            if (GameKeyPrefs.ACTION_VOLUME_UP.equals(action)) {
                mRightVolRepeatCount++;
                repeatVolumeHold(false, KeyEvent.KEYCODE_VOLUME_UP, mRightVolRepeatCount);
                mHandler.postDelayed(this, VOLUME_REPEAT_INTERVAL_MS);
            } else if (GameKeyPrefs.ACTION_VOLUME_DOWN.equals(action)) {
                mRightVolRepeatCount++;
                repeatVolumeHold(false, KeyEvent.KEYCODE_VOLUME_DOWN, mRightVolRepeatCount);
                mHandler.postDelayed(this, VOLUME_REPEAT_INTERVAL_MS);
            }
        }
    };

    private final Runnable mLeftLongRunnable = () -> {
        mLeftLongFired = true;
        String action = mLeftLong;
        if (!GameKeyPrefs.ACTION_NONE.equals(action)) {
            vibrate(true);
            if (GameKeyPrefs.ACTION_VOLUME_UP.equals(action)) {
                startVolumeHold(true, KeyEvent.KEYCODE_VOLUME_UP);
                scheduleVolumeRepeat(mLeftVolRepeatRunnable);
            } else if (GameKeyPrefs.ACTION_VOLUME_DOWN.equals(action)) {
                startVolumeHold(true, KeyEvent.KEYCODE_VOLUME_DOWN);
                scheduleVolumeRepeat(mLeftVolRepeatRunnable);
            } else {
                executeAction(action, mLeftApp);
            }
        }
    };

    private final Runnable mRightLongRunnable = () -> {
        mRightLongFired = true;
        String action = mRightLong;
        if (!GameKeyPrefs.ACTION_NONE.equals(action)) {
            vibrate(true);
            if (GameKeyPrefs.ACTION_VOLUME_UP.equals(action)) {
                startVolumeHold(false, KeyEvent.KEYCODE_VOLUME_UP);
                scheduleVolumeRepeat(mRightVolRepeatRunnable);
            } else if (GameKeyPrefs.ACTION_VOLUME_DOWN.equals(action)) {
                startVolumeHold(false, KeyEvent.KEYCODE_VOLUME_DOWN);
                scheduleVolumeRepeat(mRightVolRepeatRunnable);
            } else {
                executeAction(action, mRightApp);
            }
        }
    };

    public KeyHandler(Context context) {
        mContext = context;
        mHandler = new Handler(Looper.getMainLooper());
        mPowerManager = context.getSystemService(PowerManager.class);
        mAudioManager = context.getSystemService(AudioManager.class);
        mNotificationManager = context.getSystemService(NotificationManager.class);
        mCameraManager = context.getSystemService(CameraManager.class);
        mKeyguardManager = context.getSystemService(KeyguardManager.class);
        mVibrator = context.getSystemService(Vibrator.class);
        mDisplayManager = context.getSystemService(DisplayManager.class);
        mInputManager = context.getSystemService(InputManager.class);

        if (mPowerManager != null) {
            mActionWakeLock = mPowerManager.newWakeLock(
                    PowerManager.PARTIAL_WAKE_LOCK, "IngresGameKey:Action");
            mActionWakeLock.setReferenceCounted(false);
        } else {
            mActionWakeLock = null;
        }

        resetStaleGameSpaceState();
        initPrefsObserver();
        initCamera();
        initGameSpaceObserver();
        Log.i(TAG, "Ingres GameKey DeviceKeyHandler initialized");
    }

    private void resetStaleGameSpaceState() {
        try {
            ContentResolver cr = mContext.getContentResolver();
            Settings.System.putIntForUser(cr, SETTING_GS_ACTIVE, 0, UserHandle.USER_CURRENT);
            Settings.System.putIntForUser(cr, SETTING_GS_EDITING, 0, UserHandle.USER_CURRENT);
            Settings.System.putStringForUser(cr, SETTING_GS_MAPPINGS, "", UserHandle.USER_CURRENT);
        } catch (Exception e) {
            Log.w(TAG, "resetStaleGameSpaceState failed: " + e.getMessage());
        }
    }

    private void initPrefsObserver() {
        try {
            ContentResolver cr = mContext.getContentResolver();
            ContentObserver obs = new ContentObserver(mHandler) {
                @Override
                public void onChange(boolean selfChange, Uri uri) {
                    refreshPrefs();
                }
            };
            String[] keys = new String[]{
                GameKeyPrefs.KEY_ENABLED,
                GameKeyPrefs.KEY_SCREEN_OFF,
                GameKeyPrefs.KEY_LEFT_SINGLE,
                GameKeyPrefs.KEY_LEFT_LONG,
                GameKeyPrefs.KEY_RIGHT_SINGLE,
                GameKeyPrefs.KEY_RIGHT_LONG,
                GameKeyPrefs.KEY_LEFT_APP,
                GameKeyPrefs.KEY_RIGHT_APP,
                GameKeyPrefs.KEY_SLIDER_LEFT_ACTION,
                GameKeyPrefs.KEY_SLIDER_RIGHT_ACTION,
                GameKeyPrefs.KEY_SLIDER_LEFT_APP,
                GameKeyPrefs.KEY_SLIDER_RIGHT_APP,
                GameKeyPrefs.KEY_SLIDER_LEFT_REVERSE,
                GameKeyPrefs.KEY_SLIDER_RIGHT_REVERSE,
                GameKeyPrefs.KEY_SLIDER_LEFT_SLEEP_ON_CLOSE,
                GameKeyPrefs.KEY_SLIDER_RIGHT_SLEEP_ON_CLOSE,
                GameKeyPrefs.KEY_SLIDER_LEFT_MUTE_MODE,
                GameKeyPrefs.KEY_SLIDER_RIGHT_MUTE_MODE,
            };
            for (String key : keys) {
                cr.registerContentObserver(Settings.System.getUriFor(key),
                        false, obs, UserHandle.USER_ALL);
            }
            refreshPrefs();
        } catch (Exception e) {
            Log.w(TAG, "Failed to register prefs observer: " + e.getMessage());
        }
    }

    private void refreshPrefs() {
        try {
            ContentResolver cr = mContext.getContentResolver();
            mMasterEnabled = Settings.System.getIntForUser(
                    cr, GameKeyPrefs.KEY_ENABLED, 1, UserHandle.USER_CURRENT) == 1;
            mAllowScreenOff = Settings.System.getIntForUser(
                    cr, GameKeyPrefs.KEY_SCREEN_OFF, 0, UserHandle.USER_CURRENT) == 1;
            mLeftSingle = getSetting(GameKeyPrefs.KEY_LEFT_SINGLE, GameKeyPrefs.ACTION_NONE);
            mLeftLong = getSetting(GameKeyPrefs.KEY_LEFT_LONG, GameKeyPrefs.ACTION_TORCH);
            mRightSingle = getSetting(GameKeyPrefs.KEY_RIGHT_SINGLE, GameKeyPrefs.ACTION_NONE);
            mRightLong = getSetting(GameKeyPrefs.KEY_RIGHT_LONG, GameKeyPrefs.ACTION_CAMERA);
            mLeftApp = getSetting(GameKeyPrefs.KEY_LEFT_APP, "");
            mRightApp = getSetting(GameKeyPrefs.KEY_RIGHT_APP, "");
            mSliderLeftAction = getSetting(GameKeyPrefs.KEY_SLIDER_LEFT_ACTION, GameKeyPrefs.ACTION_NONE);
            mSliderRightAction = getSetting(GameKeyPrefs.KEY_SLIDER_RIGHT_ACTION, GameKeyPrefs.ACTION_NONE);
            mSliderLeftApp = getSetting(GameKeyPrefs.KEY_SLIDER_LEFT_APP, "");
            mSliderRightApp = getSetting(GameKeyPrefs.KEY_SLIDER_RIGHT_APP, "");
            mSliderLeftReverse = Settings.System.getIntForUser(
                    cr, GameKeyPrefs.KEY_SLIDER_LEFT_REVERSE, 0, UserHandle.USER_CURRENT) == 1;
            mSliderRightReverse = Settings.System.getIntForUser(
                    cr, GameKeyPrefs.KEY_SLIDER_RIGHT_REVERSE, 0, UserHandle.USER_CURRENT) == 1;
            mSliderLeftSleepOnClose = Settings.System.getIntForUser(
                    cr, GameKeyPrefs.KEY_SLIDER_LEFT_SLEEP_ON_CLOSE, 0, UserHandle.USER_CURRENT) == 1;
            mSliderRightSleepOnClose = Settings.System.getIntForUser(
                    cr, GameKeyPrefs.KEY_SLIDER_RIGHT_SLEEP_ON_CLOSE, 0, UserHandle.USER_CURRENT) == 1;
            mSliderLeftMuteMode = getSetting(
                    GameKeyPrefs.KEY_SLIDER_LEFT_MUTE_MODE, GameKeyPrefs.MUTE_MODE_SILENT);
            mSliderRightMuteMode = getSetting(
                    GameKeyPrefs.KEY_SLIDER_RIGHT_MUTE_MODE, GameKeyPrefs.MUTE_MODE_SILENT);
        } catch (Exception e) {
            Log.w(TAG, "refreshPrefs failed: " + e.getMessage());
        }
    }

    private void initCamera() {
        if (mCameraManager == null) return;
        try {
            String fallbackId = null;
            int fallbackMaxLvl = 1;
            for (String id : mCameraManager.getCameraIdList()) {
                CameraCharacteristics c = mCameraManager.getCameraCharacteristics(id);
                Integer facing = c.get(CameraCharacteristics.LENS_FACING);
                Boolean hasFlash = c.get(CameraCharacteristics.FLASH_INFO_AVAILABLE);
                if (facing != null && facing == CameraCharacteristics.LENS_FACING_BACK
                        && Boolean.TRUE.equals(hasFlash)) {
                    Integer maxLvl = c.get(CameraCharacteristics.FLASH_INFO_STRENGTH_MAXIMUM_LEVEL);
                    int lvl = (maxLvl != null && maxLvl > 1) ? maxLvl : 1;
                    // Use first back-facing flash camera (physical camera 0 on QTI CamX HAL),
                    // matching SystemUI FlashlightControllerImpl & FlashlightRepository.
                    mRearCameraId = id;
                    mMaxTorchLevel = lvl;
                    break;
                }
            }
            if (mRearCameraId == null && fallbackId != null) {
                mRearCameraId = fallbackId;
                mMaxTorchLevel = fallbackMaxLvl;
            }
            Log.i(TAG, "Selected torch cameraId=" + mRearCameraId + " maxLevel=" + mMaxTorchLevel);
            mCameraManager.registerTorchCallback(new CameraManager.TorchCallback() {
                @Override
                public void onTorchModeChanged(String cameraId, boolean enabled) {
                    if (cameraId.equals(mRearCameraId)) {
                        mTorchEnabled = enabled;
                    }
                }
            }, mHandler);
        } catch (Exception e) {
            Log.w(TAG, "Failed to init CameraManager: " + e.getMessage());
        }
    }

    private void initGameSpaceObserver() {
        try {
            ContentResolver cr = mContext.getContentResolver();
            ContentObserver obs = new ContentObserver(mHandler) {
                @Override
                public void onChange(boolean selfChange, Uri uri) {
                    refreshGameSpaceState();
                }
            };
            cr.registerContentObserver(Settings.System.getUriFor(SETTING_GS_ACTIVE),
                    false, obs, UserHandle.USER_ALL);
            cr.registerContentObserver(Settings.System.getUriFor(SETTING_GS_EDITING),
                    false, obs, UserHandle.USER_ALL);
            cr.registerContentObserver(Settings.System.getUriFor(SETTING_GS_MAPPINGS),
                    false, obs, UserHandle.USER_ALL);
            refreshGameSpaceState();
        } catch (Exception e) {
            Log.w(TAG, "Failed to register GameSpace observer: " + e.getMessage());
        }
    }

    private void refreshGameSpaceState() {
        try {
            ContentResolver cr = mContext.getContentResolver();
            boolean active = Settings.System.getIntForUser(
                    cr, SETTING_GS_ACTIVE, 0, UserHandle.USER_CURRENT) == 1;
            boolean editing = Settings.System.getIntForUser(
                    cr, SETTING_GS_EDITING, 0, UserHandle.USER_CURRENT) == 1;
            String raw = Settings.System.getStringForUser(
                    cr, SETTING_GS_MAPPINGS, UserHandle.USER_CURRENT);

            Map<Integer, float[]> parsed = new HashMap<>();
            if (raw != null && !raw.isEmpty()) {
                for (String entry : raw.split(";")) {
                    String[] parts = entry.split(":");
                    if (parts.length == 3) {
                        try {
                            int kc = Integer.parseInt(parts[0].trim());
                            float xPct = Float.parseFloat(parts[1].trim());
                            float yPct = Float.parseFloat(parts[2].trim());
                            parsed.put(kc, new float[]{xPct, yPct});
                        } catch (NumberFormatException ignored) {
                        }
                    }
                }
            }

            mGameSpaceActive = active;
            mMapperEditing = editing;
            mActiveMappings = parsed;

            updateGameWifiLock(active);

            if (!active || editing || parsed.isEmpty()) {
                mHandler.post(this::releaseAllMappedTouches);
            }
        } catch (Exception e) {
            Log.w(TAG, "refreshGameSpaceState failed: " + e.getMessage());
        }
    }

    @Override
    public KeyEvent handleKeyEvent(KeyEvent event) {
        final int keyCode = event.getKeyCode();
        if (keyCode != KeyEvent.KEYCODE_F1 && keyCode != KeyEvent.KEYCODE_F2
                && keyCode != KeyEvent.KEYCODE_F3 && keyCode != KeyEvent.KEYCODE_F4
                && keyCode != KeyEvent.KEYCODE_F5 && keyCode != KeyEvent.KEYCODE_F6) {
            return event;
        }

        final int action = event.getAction();
        final boolean masterEnabled = mMasterEnabled;

        // Hall sensor slider events (F3/F5 = open, F4/F6 = close)
        if (keyCode == KeyEvent.KEYCODE_F3 || keyCode == KeyEvent.KEYCODE_F5
                || keyCode == KeyEvent.KEYCODE_F4 || keyCode == KeyEvent.KEYCODE_F6) {
            if (action == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
                final boolean isOpen = (keyCode == KeyEvent.KEYCODE_F3 || keyCode == KeyEvent.KEYCODE_F5);
                final boolean isLeftSlider = (keyCode == KeyEvent.KEYCODE_F3 || keyCode == KeyEvent.KEYCODE_F4);
                final int idx = isLeftSlider ? 0 : 1;
                if (isOpen) {
                    notifySliderOpened();
                    if (masterEnabled && !isGameActive()) {
                        boolean interactive = mPowerManager != null && mPowerManager.isInteractive();
                        if (interactive || mAllowScreenOff) {
                            String sliderAction = isLeftSlider ? mSliderLeftAction : mSliderRightAction;
                            String sliderApp = isLeftSlider ? mSliderLeftApp : mSliderRightApp;
                            boolean reverse = isLeftSlider ? mSliderLeftReverse : mSliderRightReverse;
                            if (!GameKeyPrefs.ACTION_NONE.equals(sliderAction)) {
                                if (!interactive) acquireActionWakeLock(2000L);
                                vibrate(false);
                                if (reverse && GameKeyPrefs.supportsReverseClose(sliderAction)) {
                                    executeSliderOpenReverse(idx, sliderAction, sliderApp,
                                            isLeftSlider ? mSliderLeftMuteMode : mSliderRightMuteMode,
                                            !interactive);
                                } else {
                                    mSliderActiveByUs[idx] = false;
                                    executeAction(sliderAction, sliderApp);
                                }
                            }
                        }
                    }
                } else {
                    // Slider closed (F4 = left, F6 = right)
                    if (!masterEnabled || isGameActive()) {
                        mSliderActiveByUs[idx] = false;
                        return null;
                    }
                    boolean reverse = isLeftSlider ? mSliderLeftReverse : mSliderRightReverse;
                    if (reverse && mSliderActiveByUs[idx]) {
                        boolean interactive = mPowerManager != null && mPowerManager.isInteractive();
                        boolean sleepOnClose = isLeftSlider
                                ? mSliderLeftSleepOnClose : mSliderRightSleepOnClose;
                        if (!interactive) acquireActionWakeLock(1500L);
                        executeSliderCloseReverse(idx, sleepOnClose);
                    }
                }
            }
            return null;
        }

        final boolean isLeft = (keyCode == KeyEvent.KEYCODE_F1);

        // Trigger buttons (F1 = Left, F2 = Right)
        if (mGameSpaceActive || isGameActive()) {
            if (action == KeyEvent.ACTION_DOWN) {
                if (isLeft) mLeftConsumedInGame = true; else mRightConsumedInGame = true;
            } else if (action == KeyEvent.ACTION_UP) {
                if (isLeft) mLeftConsumedInGame = false; else mRightConsumedInGame = false;
            }
            // While user is binding keys in GameSpace TapPointOverlay, send explicit capture broadcast
            if (mMapperEditing) {
                if (action == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
                    vibrate(false);
                    mHandler.post(() -> {
                        try {
                            Intent cap = new Intent(ACTION_MAPPER_CAPTURE_KEY);
                            cap.setPackage(GAMESPACE_PACKAGE);
                            cap.putExtra("keyCode", keyCode);
                            mContext.sendBroadcastAsUser(cap, UserHandle.CURRENT);
                        } catch (Exception e) {
                            Log.w(TAG, "capture broadcast failed: " + e.getMessage());
                        }
                    });
                }
                return null;
            }
            // Direct low-latency multi-touch injection for mapped keys
            float[] pct = mActiveMappings.get(keyCode);
            if (pct != null) {
                final float xPct = pct[0];
                final float yPct = pct[1];
                final int repeatCount = event.getRepeatCount();
                mHandler.post(() -> handleMappedTouch(keyCode, action, repeatCount, xPct, yPct));
                return null;
            }
            return event;
        }

        // Swallow trailing ACTION_UP after exiting a game while holding a trigger
        if (action == KeyEvent.ACTION_UP) {
            boolean wasInGame = isLeft ? mLeftConsumedInGame : mRightConsumedInGame;
            if (wasInGame) {
                if (isLeft) mLeftConsumedInGame = false; else mRightConsumedInGame = false;
                mHandler.post(() -> handleMappedTouch(keyCode, KeyEvent.ACTION_UP, 0, 0f, 0f));
                return null;
            }
        } else if (action == KeyEvent.ACTION_DOWN) {
            if (isLeft) mLeftConsumedInGame = false; else mRightConsumedInGame = false;
        }

        if (!masterEnabled) {
            return event;
        }

        final boolean interactive = mPowerManager != null && mPowerManager.isInteractive();
        if (!interactive && !mAllowScreenOff) {
            return null;
        }

        final String singleAction = isLeft ? mLeftSingle : mRightSingle;
        final String longAction = isLeft ? mLeftLong : mRightLong;

        if (GameKeyPrefs.ACTION_NONE.equals(singleAction)
                && GameKeyPrefs.ACTION_NONE.equals(longAction)) {
            return null;
        }

        if (action == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
            if (!interactive) {
                // Keep CPU awake across the 420ms long-press window + action execution
                acquireActionWakeLock(2000L);
            }
            if (isLeft) {
                mLeftLongFired = false;
                mHandler.removeCallbacks(mLeftLongRunnable);
                mHandler.removeCallbacks(mLeftVolRepeatRunnable);
                mHandler.post(() -> releaseHeldVolumeKey(true));
            } else {
                mRightLongFired = false;
                mHandler.removeCallbacks(mRightLongRunnable);
                mHandler.removeCallbacks(mRightVolRepeatRunnable);
                mHandler.post(() -> releaseHeldVolumeKey(false));
            }

            if (GameKeyPrefs.ACTION_NONE.equals(longAction)) {
                vibrate(false);
                executeAction(singleAction, isLeft ? mLeftApp : mRightApp);
            } else {
                mHandler.postDelayed(
                        isLeft ? mLeftLongRunnable : mRightLongRunnable,
                        LONG_PRESS_DELAY_MS);
            }
        } else if (action == KeyEvent.ACTION_UP) {
            if (isLeft) {
                mHandler.removeCallbacks(mLeftLongRunnable);
                mHandler.removeCallbacks(mLeftVolRepeatRunnable);
                mHandler.post(() -> releaseHeldVolumeKey(true));
                if (!mLeftLongFired && !GameKeyPrefs.ACTION_NONE.equals(longAction)
                        && !GameKeyPrefs.ACTION_NONE.equals(singleAction)) {
                    vibrate(false);
                    executeAction(singleAction, mLeftApp);
                }
                mLeftLongFired = false;
            } else {
                mHandler.removeCallbacks(mRightLongRunnable);
                mHandler.removeCallbacks(mRightVolRepeatRunnable);
                mHandler.post(() -> releaseHeldVolumeKey(false));
                if (!mRightLongFired && !GameKeyPrefs.ACTION_NONE.equals(longAction)
                        && !GameKeyPrefs.ACTION_NONE.equals(singleAction)) {
                    vibrate(false);
                    executeAction(singleAction, mRightApp);
                }
                mRightLongFired = false;
            }
        }

        return null;
    }

    private boolean writeVtouch(int slot, boolean down, float xPct, float yPct) {
        File node = new File(VTOUCH_PATH);
        if (!node.exists()) return false;
        int xPm = 0;
        int yPm = 0;
        if (down) {
            int rot = Surface.ROTATION_0;
            if (mDisplayManager != null) {
                Display d = mDisplayManager.getDisplay(Display.DEFAULT_DISPLAY);
                if (d != null) {
                    DisplayInfo di = new DisplayInfo();
                    if (d.getDisplayInfo(di)) rot = di.rotation;
                }
            }
            float px, py;
            switch (rot) {
                case Surface.ROTATION_90:
                    px = 1.0f - yPct;
                    py = xPct;
                    break;
                case Surface.ROTATION_180:
                    px = 1.0f - xPct;
                    py = 1.0f - yPct;
                    break;
                case Surface.ROTATION_270:
                    px = yPct;
                    py = 1.0f - xPct;
                    break;
                default:
                    px = xPct;
                    py = yPct;
                    break;
            }
            xPm = Math.max(0, Math.min(10000, Math.round(px * 10000f)));
            yPm = Math.max(0, Math.min(10000, Math.round(py * 10000f)));
        }
        String payload = slot + " " + (down ? 1 : 0) + " " + xPm + " " + yPm;
        try (FileOutputStream fos = new FileOutputStream(node)) {
            fos.write(payload.getBytes(StandardCharsets.US_ASCII));
            mVtouchDown[slot] = down;
            return true;
        } catch (Exception e) {
            Log.w(TAG, "writeVtouch failed: " + e.getMessage());
            return false;
        }
    }

    private void handleMappedTouch(int keyCode, int keyAction, int repeatCount, float xPct, float yPct) {
        int vslot = (keyCode == KeyEvent.KEYCODE_F1) ? 0
                : (keyCode == KeyEvent.KEYCODE_F2) ? 1 : -1;
        if (vslot >= 0) {
            if (keyAction == KeyEvent.ACTION_DOWN) {
                if (repeatCount != 0 || mVtouchDown[vslot]) return;
                if (writeVtouch(vslot, true, xPct, yPct)) return;
            } else if (keyAction == KeyEvent.ACTION_UP) {
                if (mVtouchDown[vslot] && writeVtouch(vslot, false, 0f, 0f)) return;
            }
        }
        if (mInputManager == null) return;
        if (keyAction == KeyEvent.ACTION_DOWN) {
            if (repeatCount != 0 || mActiveTouches.containsKey(keyCode)) return;
            int[] size = getCurrentDisplaySize();
            float x = xPct * size[0];
            float y = yPct * size[1];
            long now = SystemClock.uptimeMillis();
            int pointerId = allocatePointerId();
            if (mActiveTouches.isEmpty()) {
                mGestureDownTime = now;
                mActiveTouches.put(keyCode, new ActiveTouch(pointerId, x, y));
                injectMultiTouch(MotionEvent.ACTION_DOWN, now);
            } else {
                mActiveTouches.put(keyCode, new ActiveTouch(pointerId, x, y));
                int idx = mActiveTouches.size() - 1;
                int motionAction = MotionEvent.ACTION_POINTER_DOWN
                        | (idx << MotionEvent.ACTION_POINTER_INDEX_SHIFT);
                injectMultiTouch(motionAction, now);
            }
        } else if (keyAction == KeyEvent.ACTION_UP) {
            releaseMappedKey(keyCode, SystemClock.uptimeMillis());
        }
    }

    private int[] getCurrentDisplaySize() {
        if (mDisplayManager != null) {
            Display display = mDisplayManager.getDisplay(Display.DEFAULT_DISPLAY);
            if (display != null) {
                DisplayInfo info = new DisplayInfo();
                if (display.getDisplayInfo(info) && info.logicalWidth > 0 && info.logicalHeight > 0) {
                    return new int[]{info.logicalWidth, info.logicalHeight};
                }
            }
        }
        return new int[]{1080, 2400};
    }

    private int allocatePointerId() {
        for (int id = 0; id < 10; id++) {
            boolean used = false;
            for (ActiveTouch t : mActiveTouches.values()) {
                if (t.pointerId == id) {
                    used = true;
                    break;
                }
            }
            if (!used) return id;
        }
        return mActiveTouches.size();
    }

    private void releaseMappedKey(int keyCode, long now) {
        if (!mActiveTouches.containsKey(keyCode)) return;
        int idx = 0;
        for (Integer k : mActiveTouches.keySet()) {
            if (k == keyCode) break;
            idx++;
        }
        if (mActiveTouches.size() == 1) {
            injectMultiTouch(MotionEvent.ACTION_UP, now);
            mActiveTouches.remove(keyCode);
        } else {
            int motionAction = MotionEvent.ACTION_POINTER_UP
                    | (idx << MotionEvent.ACTION_POINTER_INDEX_SHIFT);
            injectMultiTouch(motionAction, now);
            mActiveTouches.remove(keyCode);
        }
    }

    private void releaseAllMappedTouches() {
        for (int slot = 0; slot < 2; slot++) {
            if (mVtouchDown[slot]) {
                writeVtouch(slot, false, 0f, 0f);
            }
        }
        long now = SystemClock.uptimeMillis();
        while (!mActiveTouches.isEmpty()) {
            Integer lastKey = null;
            for (Integer k : mActiveTouches.keySet()) lastKey = k;
            if (lastKey == null) break;
            releaseMappedKey(lastKey, now);
        }
    }

    private void injectMultiTouch(int action, long eventTime) {
        int count = mActiveTouches.size();
        if (count == 0 || mInputManager == null) return;
        MotionEvent.PointerProperties[] props = new MotionEvent.PointerProperties[count];
        MotionEvent.PointerCoords[] coords = new MotionEvent.PointerCoords[count];
        int i = 0;
        for (ActiveTouch t : mActiveTouches.values()) {
            props[i] = new MotionEvent.PointerProperties();
            props[i].id = t.pointerId;
            props[i].toolType = MotionEvent.TOOL_TYPE_FINGER;
            coords[i] = new MotionEvent.PointerCoords();
            coords[i].x = t.x;
            coords[i].y = t.y;
            coords[i].pressure = 1.0f;
            coords[i].size = 1.0f;
            i++;
        }
        MotionEvent ev = MotionEvent.obtain(
                mGestureDownTime, eventTime, action, count,
                props, coords,
                0, 0, 1.0f, 1.0f,
                -1, 0, InputDevice.SOURCE_TOUCHSCREEN, Display.DEFAULT_DISPLAY, 0);
        try {
            mInputManager.injectInputEvent(ev, InputManager.INJECT_INPUT_EVENT_MODE_ASYNC);
        } finally {
            ev.recycle();
        }
    }

    private String getSetting(String key, String defaultVal) {
        String val = Settings.System.getStringForUser(
                mContext.getContentResolver(), key, UserHandle.USER_CURRENT);
        return (val == null || val.isEmpty()) ? defaultVal : val;
    }

    private boolean isGameActive() {
        if (mGameSpaceActive) return true;
        try {
            ActivityTaskManager.RootTaskInfo info =
                    ActivityTaskManager.getService().getFocusedRootTaskInfo();
            if (info == null || info.topActivity == null) return false;
            String pkg = info.topActivity.getPackageName();
            if (pkg == null) return false;

            ApplicationInfo ai = mContext.getPackageManager().getApplicationInfo(pkg, 0);
            return ai != null && ai.category == ApplicationInfo.CATEGORY_GAME;
        } catch (Exception e) {
            return false;
        }
    }

    private void notifySliderOpened() {
        mHandler.post(() -> {
            try {
                Intent intent = new Intent(ACTION_TRIGGER_SLIDER_OPEN);
                intent.setPackage(PARTS_PACKAGE);
                mContext.sendBroadcastAsUser(intent, UserHandle.CURRENT);
            } catch (Exception e) {
                Log.w(TAG, "notifySliderOpened failed: " + e.getMessage());
            }
        });
    }

    private void vibrate(boolean strong) {
        if (mVibrator == null || !mVibrator.hasVibrator()) return;
        try {
            int effect = strong ? VibrationEffect.EFFECT_HEAVY_CLICK : VibrationEffect.EFFECT_CLICK;
            mVibrator.vibrate(VibrationEffect.createPredefined(effect));
        } catch (Exception ignored) {
        }
    }

    private void acquireActionWakeLock(long timeoutMs) {
        if (mActionWakeLock == null) return;
        try {
            mActionWakeLock.acquire(timeoutMs);
        } catch (Exception ignored) {
        }
    }

    private void updateGameWifiLock(boolean active) {
        mHandler.post(() -> {
            try {
                if (active) {
                    if (mGameWifiLock == null) {
                        WifiManager wm = mContext.getSystemService(WifiManager.class);
                        if (wm != null) {
                            mGameWifiLock = wm.createWifiLock(
                                    WifiManager.WIFI_MODE_FULL_LOW_LATENCY,
                                    "IngresGameKeyLowLatency");
                            mGameWifiLock.setReferenceCounted(false);
                        }
                    }
                    if (mGameWifiLock != null && !mGameWifiLock.isHeld()) {
                        mGameWifiLock.acquire();
                        Log.i(TAG, "Acquired WIFI_MODE_FULL_LOW_LATENCY for game session");
                    }
                } else {
                    if (mGameWifiLock != null && mGameWifiLock.isHeld()) {
                        mGameWifiLock.release();
                        Log.i(TAG, "Released WIFI_MODE_FULL_LOW_LATENCY");
                    }
                }
            } catch (Exception e) {
                Log.w(TAG, "updateGameWifiLock failed: " + e.getMessage());
            }
        });
    }

    private void wakeScreenIfNeeded() {
        if (mPowerManager != null && !mPowerManager.isInteractive()) {
            mPowerManager.wakeUp(
                    SystemClock.uptimeMillis(),
                    PowerManager.WAKE_REASON_APPLICATION,
                    "ingres_gamekey");
        }
    }

    private void executeAction(String action, String customAppPkg) {
        mHandler.post(() -> {
            try {
                switch (action) {
                    case GameKeyPrefs.ACTION_TORCH:
                        toggleTorch();
                        break;
                    case GameKeyPrefs.ACTION_WALLET:
                        launchWallet();
                        break;
                    case GameKeyPrefs.ACTION_CAMERA:
                        launchCamera();
                        break;
                    case GameKeyPrefs.ACTION_SCREENSHOT:
                        takeScreenshot();
                        break;
                    case GameKeyPrefs.ACTION_MEDIA_PLAY_PAUSE:
                        sendMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE);
                        break;
                    case GameKeyPrefs.ACTION_MEDIA_NEXT:
                        sendMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT);
                        break;
                    case GameKeyPrefs.ACTION_MEDIA_PREV:
                        sendMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS);
                        break;
                    case GameKeyPrefs.ACTION_VOLUME_UP:
                        injectVolumeKeyTap(KeyEvent.KEYCODE_VOLUME_UP);
                        break;
                    case GameKeyPrefs.ACTION_VOLUME_DOWN:
                        injectVolumeKeyTap(KeyEvent.KEYCODE_VOLUME_DOWN);
                        break;
                    case GameKeyPrefs.ACTION_MUTE_TOGGLE:
                        cycleRingerMode();
                        break;
                    case GameKeyPrefs.ACTION_DND_TOGGLE:
                        toggleDnd();
                        break;
                    case GameKeyPrefs.ACTION_ROTATION_TOGGLE:
                        toggleAutoRotate();
                        break;
                    case GameKeyPrefs.ACTION_LOCK_SCREEN:
                        lockScreen();
                        break;
                    case GameKeyPrefs.ACTION_BYPASS_CHARGE:
                        Intent bypass = new Intent(ACTION_TOGGLE_BYPASS_CHARGE);
                        bypass.setPackage(PARTS_PACKAGE);
                        mContext.sendBroadcastAsUser(bypass, UserHandle.CURRENT);
                        break;
                    case GameKeyPrefs.ACTION_LAUNCH_GAMESPACE:
                        wakeScreenIfNeeded();
                        launchPackage(GAMESPACE_PACKAGE);
                        break;
                    case GameKeyPrefs.ACTION_LAUNCH_APP:
                        wakeScreenIfNeeded();
                        if (customAppPkg != null && !customAppPkg.isEmpty()) {
                            launchPackage(customAppPkg);
                        }
                        break;
                    default:
                        break;
                }
            } catch (Exception e) {
                Log.w(TAG, "Failed executing action " + action + ": " + e.getMessage());
            }
        });
    }

    private void toggleTorch() {
        acquireActionWakeLock(1500L);
        if (mCameraManager == null) return;
        if (mRearCameraId == null) {
            initCamera();
            if (mRearCameraId == null) return;
        }
        final boolean wantOn = !mTorchEnabled;
        if (!applyTorchState(wantOn)) {
            // CameraService occasionally rejects the very first call right after Deep Sleep;
            // retry once after a short settle delay while holding the partial wake lock.
            mHandler.postDelayed(() -> applyTorchState(wantOn), 150L);
        }
    }

    private boolean applyTorchState(boolean enable) {
        try {
            if (enable) {
                if (mMaxTorchLevel > 1) {
                    try {
                        mCameraManager.turnOnTorchWithStrengthLevel(mRearCameraId, mMaxTorchLevel);
                    } catch (Exception e) {
                        Log.w(TAG, "turnOnTorchWithStrengthLevel failed, falling back: " + e.getMessage());
                        mCameraManager.setTorchMode(mRearCameraId, true);
                    }
                } else {
                    mCameraManager.setTorchMode(mRearCameraId, true);
                }
            } else {
                mCameraManager.setTorchMode(mRearCameraId, false);
            }
            return true;
        } catch (Exception e) {
            Log.w(TAG, "applyTorchState(" + enable + ") failed: " + e.getMessage());
            return false;
        }
    }

    private boolean invokeStatusBarGesture(String methodName, boolean passIntSource) {
        try {
            Class<?> ls = Class.forName("com.android.server.LocalServices");
            Class<?> sbmi = Class.forName("com.android.server.statusbar.StatusBarManagerInternal");
            Object svc = ls.getMethod("getService", Class.class).invoke(null, sbmi);
            if (svc != null) {
                if (passIntSource) {
                    // StatusBarManager.CAMERA_LAUNCH_SOURCE_POWER_DOUBLE_TAP = 1
                    sbmi.getMethod(methodName, int.class).invoke(svc, 1);
                } else {
                    sbmi.getMethod(methodName).invoke(svc);
                }
                return true;
            }
        } catch (Exception e) {
            Log.w(TAG, methodName + " failed: " + e.getMessage());
        }
        return false;
    }

    private void scheduleVolumeRepeat(Runnable r) {
        mHandler.postDelayed(r, VOLUME_REPEAT_INTERVAL_MS);
    }

    private void adjustVolume(int direction) {
        if (mAudioManager == null) return;
        try {
            mAudioManager.adjustSuggestedStreamVolume(
                    direction,
                    AudioManager.USE_DEFAULT_STREAM_TYPE,
                    AudioManager.FLAG_SHOW_UI);
        } catch (Exception e) {
            Log.w(TAG, "adjustVolume failed: " + e.getMessage());
        }
    }

    private boolean injectVolumeKeyEvent(long downTime, long eventTime, int action,
            int keyCode, int repeat, int flags) {
        if (mInputManager == null) return false;
        try {
            KeyEvent ev = new KeyEvent(
                    downTime,
                    eventTime,
                    action,
                    keyCode,
                    repeat,
                    0,
                    KeyCharacterMap.VIRTUAL_KEYBOARD,
                    0,
                    flags | KeyEvent.FLAG_FROM_SYSTEM,
                    InputDevice.SOURCE_KEYBOARD);
            return mInputManager.injectInputEvent(ev, InputManager.INJECT_INPUT_EVENT_MODE_ASYNC);
        } catch (Exception e) {
            Log.w(TAG, "injectVolumeKeyEvent failed: " + e.getMessage());
            return false;
        }
    }

    private void injectVolumeKeyTap(int keyCode) {
        final boolean interactive = mPowerManager != null && mPowerManager.isInteractive();
        if (!interactive) {
            adjustVolume(keyCode == KeyEvent.KEYCODE_VOLUME_UP
                    ? AudioManager.ADJUST_RAISE : AudioManager.ADJUST_LOWER);
            return;
        }
        long now = SystemClock.uptimeMillis();
        if (!injectVolumeKeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0, 0)) {
            adjustVolume(keyCode == KeyEvent.KEYCODE_VOLUME_UP
                    ? AudioManager.ADJUST_RAISE : AudioManager.ADJUST_LOWER);
            return;
        }
        injectVolumeKeyEvent(now, now + 10L, KeyEvent.ACTION_UP, keyCode, 0, 0);
    }

    private void startVolumeHold(boolean isLeft, int keyCode) {
        releaseHeldVolumeKey(isLeft);
        if (isLeft) {
            mLeftVolRepeatCount = 0;
        } else {
            mRightVolRepeatCount = 0;
        }
        final boolean interactive = mPowerManager != null && mPowerManager.isInteractive();
        if (!interactive) {
            adjustVolume(keyCode == KeyEvent.KEYCODE_VOLUME_UP
                    ? AudioManager.ADJUST_RAISE : AudioManager.ADJUST_LOWER);
            return;
        }
        long now = SystemClock.uptimeMillis();
        if (injectVolumeKeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0, 0)) {
            if (isLeft) {
                mLeftVolKeyHeld = keyCode;
                mLeftVolDownTime = now;
            } else {
                mRightVolKeyHeld = keyCode;
                mRightVolDownTime = now;
            }
        } else {
            adjustVolume(keyCode == KeyEvent.KEYCODE_VOLUME_UP
                    ? AudioManager.ADJUST_RAISE : AudioManager.ADJUST_LOWER);
        }
    }

    private void repeatVolumeHold(boolean isLeft, int keyCode, int repeatCount) {
        int heldKey = isLeft ? mLeftVolKeyHeld : mRightVolKeyHeld;
        if (heldKey != 0) {
            long downTime = isLeft ? mLeftVolDownTime : mRightVolDownTime;
            long now = SystemClock.uptimeMillis();
            injectVolumeKeyEvent(downTime, now, KeyEvent.ACTION_DOWN, heldKey,
                    repeatCount, KeyEvent.FLAG_LONG_PRESS);
        } else {
            adjustVolume(keyCode == KeyEvent.KEYCODE_VOLUME_UP
                    ? AudioManager.ADJUST_RAISE : AudioManager.ADJUST_LOWER);
        }
    }

    private void releaseHeldVolumeKey(boolean isLeft) {
        int heldKey = isLeft ? mLeftVolKeyHeld : mRightVolKeyHeld;
        if (heldKey == 0) return;
        long downTime = isLeft ? mLeftVolDownTime : mRightVolDownTime;
        if (isLeft) {
            mLeftVolKeyHeld = 0;
            mLeftVolDownTime = 0L;
        } else {
            mRightVolKeyHeld = 0;
            mRightVolDownTime = 0L;
        }
        long now = SystemClock.uptimeMillis();
        injectVolumeKeyEvent(downTime, Math.max(now, downTime + 1L),
                KeyEvent.ACTION_UP, heldKey, 0, 0);
    }

    private void launchCamera() {
        acquireActionWakeLock(3000L);
        final boolean wasInteractive = mPowerManager != null && mPowerManager.isInteractive();
        final boolean locked = (mKeyguardManager != null && mKeyguardManager.isKeyguardLocked())
                || !wasInteractive;
        wakeScreenIfNeeded();
        final Runnable launchTask = () -> {
            try {
                if (locked) {
                    Intent intent = new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA_SECURE);
                    intent.setClassName("com.android.camera", "com.android.camera.Camera");
                    if (mContext.getPackageManager().resolveActivityAsUser(
                            intent, 0, UserHandle.USER_CURRENT) == null) {
                        intent.setComponent(null);
                    }
                    intent.putExtra("StartActivityWhenLocked", true);
                    intent.putExtra("ShowCameraWhenLocked", true);
                    intent.putExtra("android.intent.extra.CAMERA_LAUNCH_SOURCE", 1);
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                            | Intent.FLAG_ACTIVITY_CLEAR_TOP
                            | Intent.FLAG_ACTIVITY_SINGLE_TOP
                            | Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS);
                    ActivityOptions opts = ActivityOptions.makeBasic();
                    opts.setDisallowEnterPictureInPictureWhileLaunching(true);
                    opts.setLaunchDisplayId(Display.DEFAULT_DISPLAY);
                    try {
                        ActivityTaskManager.getService().startActivityAsUser(
                                null,
                                mContext.getBasePackageName(),
                                mContext.getAttributionTag(),
                                intent,
                                intent.resolveTypeIfNeeded(mContext.getContentResolver()),
                                null,
                                null,
                                0,
                                Intent.FLAG_ACTIVITY_NEW_TASK,
                                null,
                                opts.toBundle(),
                                UserHandle.USER_CURRENT);
                    } catch (Exception atmErr) {
                        Log.w(TAG, "ATM startActivityAsUser failed, falling back: " + atmErr.getMessage());
                        mContext.startActivityAsUser(intent, opts.toBundle(), UserHandle.CURRENT);
                    }
                    return;
                }
                Intent intent = new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA);
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
                mContext.startActivityAsUser(intent, UserHandle.CURRENT);
            } catch (Exception e) {
                Log.w(TAG, "launchCamera failed: " + e.getMessage());
            }
        };
        if (!wasInteractive) {
            // Give PowerManager.wakeUp() + Keyguard a moment to exit Deep Doze before starting activity
            mHandler.postDelayed(launchTask, 120L);
        } else {
            launchTask.run();
        }
    }

    private void launchWallet() {
        boolean locked = mKeyguardManager != null && mKeyguardManager.isKeyguardLocked();
        if (locked) {
            wakeScreenIfNeeded();
            if (invokeStatusBarGesture("onWalletLaunchGestureDetected", false)) {
                return;
            }
        }
        wakeScreenIfNeeded();
        launchPackage(WALLET_PACKAGE);
    }

    private void launchPackage(String pkg) {
        PackageManager pm = mContext.getPackageManager();
        Intent intent = pm.getLaunchIntentForPackage(pkg);
        if (intent != null) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
            mContext.startActivityAsUser(intent, UserHandle.CURRENT);
        }
    }

    private void takeScreenshot() {
        if (mInputManager == null) return;
        long now = SystemClock.uptimeMillis();
        mInputManager.injectInputEvent(
                new KeyEvent(now, now, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_SYSRQ, 0),
                InputManager.INJECT_INPUT_EVENT_MODE_ASYNC);
        mInputManager.injectInputEvent(
                new KeyEvent(now, now, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_SYSRQ, 0),
                InputManager.INJECT_INPUT_EVENT_MODE_ASYNC);
    }

    private void sendMediaKey(int keyCode) {
        if (mAudioManager == null) return;
        long now = SystemClock.uptimeMillis();
        mAudioManager.dispatchMediaKeyEvent(new KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0));
        mAudioManager.dispatchMediaKeyEvent(new KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0));
    }

    private void cycleRingerMode() {
        if (mAudioManager == null) return;
        int cur = mAudioManager.getRingerMode();
        int next;
        if (cur == AudioManager.RINGER_MODE_NORMAL) {
            next = AudioManager.RINGER_MODE_VIBRATE;
        } else if (cur == AudioManager.RINGER_MODE_VIBRATE) {
            next = AudioManager.RINGER_MODE_SILENT;
        } else {
            next = AudioManager.RINGER_MODE_NORMAL;
        }
        mAudioManager.setRingerMode(next);
    }

    private void toggleDnd() {
        if (mNotificationManager == null) return;
        int cur = mNotificationManager.getCurrentInterruptionFilter();
        if (cur == NotificationManager.INTERRUPTION_FILTER_ALL
                || cur == NotificationManager.INTERRUPTION_FILTER_UNKNOWN) {
            mNotificationManager.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY);
        } else {
            mNotificationManager.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL);
        }
    }

    private void toggleAutoRotate() {
        try {
            ContentResolver cr = mContext.getContentResolver();
            int cur = Settings.System.getIntForUser(
                    cr, Settings.System.ACCELEROMETER_ROTATION, 0, UserHandle.USER_CURRENT);
            Settings.System.putIntForUser(
                    cr, Settings.System.ACCELEROMETER_ROTATION, cur == 0 ? 1 : 0, UserHandle.USER_CURRENT);
        } catch (Exception e) {
            Log.w(TAG, "toggleAutoRotate failed: " + e.getMessage());
        }
    }

    private void executeSliderOpenReverse(int idx, String action, String customAppPkg,
            String muteMode, boolean wasScreenOff) {
        mSliderActiveByUs[idx] = true;
        mSliderActiveAction[idx] = action;
        mSliderLaunchedPkg[idx] = null;
        mSliderWasScreenOff[idx] = wasScreenOff;
        mSliderPrevRinger[idx] = -1;

        mHandler.post(() -> {
            try {
                switch (action) {
                    case GameKeyPrefs.ACTION_TORCH:
                        if (!mTorchEnabled) applyTorchState(true);
                        break;
                    case GameKeyPrefs.ACTION_DND_TOGGLE:
                        setDndEnabled(true);
                        break;
                    case GameKeyPrefs.ACTION_ROTATION_TOGGLE:
                        setAutoRotateEnabled(true);
                        break;
                    case GameKeyPrefs.ACTION_BYPASS_CHARGE:
                        sendBypassChargeSet(true);
                        break;
                    case GameKeyPrefs.ACTION_MUTE_TOGGLE:
                        if (mAudioManager != null) {
                            mSliderPrevRinger[idx] = mAudioManager.getRingerMode();
                            int target = GameKeyPrefs.MUTE_MODE_VIBRATE.equals(muteMode)
                                    ? AudioManager.RINGER_MODE_VIBRATE
                                    : AudioManager.RINGER_MODE_SILENT;
                            mAudioManager.setRingerMode(target);
                        }
                        break;
                    case GameKeyPrefs.ACTION_MEDIA_PLAY_PAUSE:
                        sendMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE);
                        break;
                    case GameKeyPrefs.ACTION_CAMERA:
                        mSliderLaunchedPkg[idx] = "com.android.camera";
                        launchCamera();
                        break;
                    case GameKeyPrefs.ACTION_WALLET:
                        mSliderLaunchedPkg[idx] = WALLET_PACKAGE;
                        launchWallet();
                        break;
                    case GameKeyPrefs.ACTION_LAUNCH_GAMESPACE:
                        mSliderLaunchedPkg[idx] = GAMESPACE_PACKAGE;
                        wakeScreenIfNeeded();
                        launchPackage(GAMESPACE_PACKAGE);
                        break;
                    case GameKeyPrefs.ACTION_LAUNCH_APP:
                        if (customAppPkg != null && !customAppPkg.isEmpty()) {
                            mSliderLaunchedPkg[idx] = customAppPkg;
                            wakeScreenIfNeeded();
                            launchPackage(customAppPkg);
                        } else {
                            mSliderActiveByUs[idx] = false;
                        }
                        break;
                    default:
                        mSliderActiveByUs[idx] = false;
                        break;
                }
            } catch (Exception e) {
                Log.w(TAG, "executeSliderOpenReverse(" + action + ") failed: " + e.getMessage());
            }
        });
    }

    private void executeSliderCloseReverse(int idx, boolean sleepOnClose) {
        final String action = mSliderActiveAction[idx];
        final String launchedPkg = mSliderLaunchedPkg[idx];
        final boolean wasScreenOff = mSliderWasScreenOff[idx];
        final int prevRinger = mSliderPrevRinger[idx];

        mSliderActiveByUs[idx] = false;
        mSliderActiveAction[idx] = null;
        mSliderLaunchedPkg[idx] = null;
        mSliderWasScreenOff[idx] = false;
        mSliderPrevRinger[idx] = -1;

        if (action == null) return;

        mHandler.post(() -> {
            try {
                switch (action) {
                    case GameKeyPrefs.ACTION_TORCH:
                        if (mTorchEnabled) applyTorchState(false);
                        break;
                    case GameKeyPrefs.ACTION_DND_TOGGLE:
                        setDndEnabled(false);
                        break;
                    case GameKeyPrefs.ACTION_ROTATION_TOGGLE:
                        setAutoRotateEnabled(false);
                        break;
                    case GameKeyPrefs.ACTION_BYPASS_CHARGE:
                        sendBypassChargeSet(false);
                        break;
                    case GameKeyPrefs.ACTION_MUTE_TOGGLE:
                        if (mAudioManager != null && prevRinger >= 0) {
                            mAudioManager.setRingerMode(prevRinger);
                        }
                        break;
                    case GameKeyPrefs.ACTION_MEDIA_PLAY_PAUSE:
                        sendMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE);
                        break;
                    case GameKeyPrefs.ACTION_CAMERA:
                    case GameKeyPrefs.ACTION_WALLET:
                    case GameKeyPrefs.ACTION_LAUNCH_GAMESPACE:
                    case GameKeyPrefs.ACTION_LAUNCH_APP:
                        closeLaunchedAppIfForeground(action, launchedPkg, wasScreenOff, sleepOnClose);
                        break;
                    default:
                        break;
                }
            } catch (Exception e) {
                Log.w(TAG, "executeSliderCloseReverse(" + action + ") failed: " + e.getMessage());
            }
        });
    }

    private String getTopForegroundPackage() {
        try {
            java.util.List<android.app.ActivityManager.RunningTaskInfo> tasks =
                    ActivityTaskManager.getService().getTasks(1, false, false, Display.DEFAULT_DISPLAY);
            if (tasks != null && !tasks.isEmpty() && tasks.get(0).topActivity != null) {
                return tasks.get(0).topActivity.getPackageName();
            }
        } catch (Exception e) {
            Log.w(TAG, "getTopForegroundPackage failed: " + e.getMessage());
        }
        return null;
    }

    private void closeLaunchedAppIfForeground(String action, String launchedPkg,
            boolean wasScreenOff, boolean sleepOnClose) {
        String topPkg = getTopForegroundPackage();
        boolean matches = false;
        if (launchedPkg != null && launchedPkg.equals(topPkg)) {
            matches = true;
        } else if (GameKeyPrefs.ACTION_WALLET.equals(action)
                && ("com.google.android.gms".equals(topPkg)
                    || "com.android.systemui".equals(topPkg))) {
            matches = true;
        } else if (GameKeyPrefs.ACTION_CAMERA.equals(action)
                && topPkg != null && topPkg.contains("camera")) {
            matches = true;
        }
        if (!matches) {
            return;
        }
        if (wasScreenOff && sleepOnClose) {
            lockScreen();
            return;
        }
        Intent home = new Intent(Intent.ACTION_MAIN);
        home.addCategory(Intent.CATEGORY_HOME);
        home.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        mContext.startActivityAsUser(home, UserHandle.CURRENT);
    }

    private void sendBypassChargeSet(boolean enable) {
        Intent bp = new Intent(GameKeyActionReceiver.ACTION_SET_BYPASS_CHARGE);
        bp.setPackage(PARTS_PACKAGE);
        bp.putExtra(GameKeyActionReceiver.EXTRA_ENABLE, enable);
        mContext.sendBroadcastAsUser(bp, UserHandle.CURRENT);
    }

    private void setDndEnabled(boolean enable) {
        if (mNotificationManager == null) return;
        mNotificationManager.setInterruptionFilter(enable
                ? NotificationManager.INTERRUPTION_FILTER_PRIORITY
                : NotificationManager.INTERRUPTION_FILTER_ALL);
    }

    private void setAutoRotateEnabled(boolean enable) {
        try {
            Settings.System.putIntForUser(
                    mContext.getContentResolver(),
                    Settings.System.ACCELEROMETER_ROTATION,
                    enable ? 1 : 0,
                    UserHandle.USER_CURRENT);
        } catch (Exception e) {
            Log.w(TAG, "setAutoRotateEnabled failed: " + e.getMessage());
        }
    }

    private void lockScreen() {
        if (mPowerManager != null && mPowerManager.isInteractive()) {
            mPowerManager.goToSleep(SystemClock.uptimeMillis());
        }
    }
}
