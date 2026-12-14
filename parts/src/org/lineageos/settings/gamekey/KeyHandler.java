/*
 * SPDX-FileCopyrightText: Evolution X
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.gamekey;

import android.app.ActivityTaskManager;
import android.app.KeyguardManager;
import android.app.NotificationManager;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.hardware.input.InputManager;
import android.media.AudioManager;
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
import android.view.KeyEvent;

import com.android.internal.os.DeviceKeyHandler;

public class KeyHandler implements DeviceKeyHandler {
    private static final String TAG = "IngresGameKeyHandler";

    private static final String ACTION_TRIGGER_SLIDER_OPEN =
            "org.lineageos.settings.ACTION_TRIGGER_SLIDER_OPEN";
    private static final String ACTION_TOGGLE_BYPASS_CHARGE =
            "org.lineageos.settings.ACTION_TOGGLE_BYPASS_CHARGE";
    private static final String PARTS_PACKAGE = "org.lineageos.settings";
    private static final String GAMESPACE_PACKAGE = "io.chaldeaprjkt.gamespace";
    private static final String WALLET_PACKAGE = "com.google.android.apps.walletnfcrel";

    private static final long LONG_PRESS_DELAY_MS = 420L;

    private final Context mContext;
    private final Handler mHandler;
    private final PowerManager mPowerManager;
    private final AudioManager mAudioManager;
    private final NotificationManager mNotificationManager;
    private final CameraManager mCameraManager;
    private final KeyguardManager mKeyguardManager;
    private final Vibrator mVibrator;

    private String mRearCameraId;
    private volatile boolean mTorchEnabled = false;

    private boolean mLeftLongFired = false;
    private boolean mRightLongFired = false;

    private final Runnable mLeftLongRunnable = () -> {
        mLeftLongFired = true;
        String action = getSetting(GameKeyPrefs.KEY_LEFT_LONG, GameKeyPrefs.ACTION_TORCH);
        if (!GameKeyPrefs.ACTION_NONE.equals(action)) {
            vibrate(true);
            executeAction(action, true);
        }
    };

    private final Runnable mRightLongRunnable = () -> {
        mRightLongFired = true;
        String action = getSetting(GameKeyPrefs.KEY_RIGHT_LONG, GameKeyPrefs.ACTION_CAMERA);
        if (!GameKeyPrefs.ACTION_NONE.equals(action)) {
            vibrate(true);
            executeAction(action, false);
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

        initCamera();
        Log.i(TAG, "Ingres GameKey DeviceKeyHandler initialized");
    }

    private void initCamera() {
        if (mCameraManager == null) return;
        try {
            for (String id : mCameraManager.getCameraIdList()) {
                CameraCharacteristics c = mCameraManager.getCameraCharacteristics(id);
                Integer facing = c.get(CameraCharacteristics.LENS_FACING);
                Boolean hasFlash = c.get(CameraCharacteristics.FLASH_INFO_AVAILABLE);
                if (facing != null && facing == CameraCharacteristics.LENS_FACING_BACK
                        && Boolean.TRUE.equals(hasFlash)) {
                    mRearCameraId = id;
                    break;
                }
            }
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

    @Override
    public KeyEvent handleKeyEvent(KeyEvent event) {
        final int keyCode = event.getKeyCode();
        if (keyCode != KeyEvent.KEYCODE_F1 && keyCode != KeyEvent.KEYCODE_F2
                && keyCode != KeyEvent.KEYCODE_F3 && keyCode != KeyEvent.KEYCODE_F4
                && keyCode != KeyEvent.KEYCODE_F5 && keyCode != KeyEvent.KEYCODE_F6) {
            return event;
        }

        final int action = event.getAction();
        final ContentResolver cr = mContext.getContentResolver();
        final boolean masterEnabled = Settings.System.getIntForUser(
                cr, GameKeyPrefs.KEY_ENABLED, 1, UserHandle.USER_CURRENT) == 1;

        // Hall sensor slider events (F3/F5 = open, F4/F6 = close)
        if (keyCode == KeyEvent.KEYCODE_F3 || keyCode == KeyEvent.KEYCODE_F5
                || keyCode == KeyEvent.KEYCODE_F4 || keyCode == KeyEvent.KEYCODE_F6) {
            if ((keyCode == KeyEvent.KEYCODE_F3 || keyCode == KeyEvent.KEYCODE_F5)
                    && action == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
                notifySliderOpened();
                if (masterEnabled && !isGameActive()) {
                    boolean interactive = mPowerManager != null && mPowerManager.isInteractive();
                    boolean allowOff = Settings.System.getIntForUser(
                            cr, GameKeyPrefs.KEY_SCREEN_OFF, 0, UserHandle.USER_CURRENT) == 1;
                    if (interactive || allowOff) {
                        String sliderAction = getSetting(
                                GameKeyPrefs.KEY_SLIDER_ACTION, GameKeyPrefs.ACTION_NONE);
                        if (!GameKeyPrefs.ACTION_NONE.equals(sliderAction)) {
                            vibrate(false);
                            executeAction(sliderAction, keyCode == KeyEvent.KEYCODE_F3);
                        }
                    }
                }
            }
            return null; // Never leak F3-F6 into apps
        }

        // Trigger buttons (F1 = Left, F2 = Right)
        if (!masterEnabled) {
            return event;
        }

        // Pass straight through to GameSpace KeyInputMonitor when a game is active
        if (isGameActive()) {
            return event;
        }

        final boolean interactive = mPowerManager != null && mPowerManager.isInteractive();
        final boolean allowOff = Settings.System.getIntForUser(
                cr, GameKeyPrefs.KEY_SCREEN_OFF, 0, UserHandle.USER_CURRENT) == 1;
        if (!interactive && !allowOff) {
            return null; // Pocket-safe silent swallow
        }

        final boolean isLeft = (keyCode == KeyEvent.KEYCODE_F1);
        final String singleAction = isLeft
                ? getSetting(GameKeyPrefs.KEY_LEFT_SINGLE, GameKeyPrefs.ACTION_NONE)
                : getSetting(GameKeyPrefs.KEY_RIGHT_SINGLE, GameKeyPrefs.ACTION_NONE);
        final String longAction = isLeft
                ? getSetting(GameKeyPrefs.KEY_LEFT_LONG, GameKeyPrefs.ACTION_TORCH)
                : getSetting(GameKeyPrefs.KEY_RIGHT_LONG, GameKeyPrefs.ACTION_CAMERA);

        if (GameKeyPrefs.ACTION_NONE.equals(singleAction)
                && GameKeyPrefs.ACTION_NONE.equals(longAction)) {
            return null;
        }

        if (action == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
            if (isLeft) {
                mLeftLongFired = false;
                mHandler.removeCallbacks(mLeftLongRunnable);
            } else {
                mRightLongFired = false;
                mHandler.removeCallbacks(mRightLongRunnable);
            }

            if (GameKeyPrefs.ACTION_NONE.equals(longAction)) {
                vibrate(false);
                executeAction(singleAction, isLeft);
            } else {
                mHandler.postDelayed(
                        isLeft ? mLeftLongRunnable : mRightLongRunnable,
                        LONG_PRESS_DELAY_MS);
            }
        } else if (action == KeyEvent.ACTION_UP) {
            if (isLeft) {
                mHandler.removeCallbacks(mLeftLongRunnable);
                if (!mLeftLongFired && !GameKeyPrefs.ACTION_NONE.equals(longAction)
                        && !GameKeyPrefs.ACTION_NONE.equals(singleAction)) {
                    vibrate(false);
                    executeAction(singleAction, true);
                }
                mLeftLongFired = false;
            } else {
                mHandler.removeCallbacks(mRightLongRunnable);
                if (!mRightLongFired && !GameKeyPrefs.ACTION_NONE.equals(longAction)
                        && !GameKeyPrefs.ACTION_NONE.equals(singleAction)) {
                    vibrate(false);
                    executeAction(singleAction, false);
                }
                mRightLongFired = false;
            }
        }

        return null;
    }

    private String getSetting(String key, String defaultVal) {
        String val = Settings.System.getStringForUser(
                mContext.getContentResolver(), key, UserHandle.USER_CURRENT);
        return (val == null || val.isEmpty()) ? defaultVal : val;
    }

    private boolean isGameActive() {
        final ContentResolver cr = mContext.getContentResolver();
        if (Settings.System.getIntForUser(cr, "gamespace_active_session", 0,
                UserHandle.USER_CURRENT) == 1) {
            return true;
        }
        try {
            ActivityTaskManager.RootTaskInfo info =
                    ActivityTaskManager.getService().getFocusedRootTaskInfo();
            if (info == null || info.topActivity == null) return false;
            String pkg = info.topActivity.getPackageName();
            if (pkg == null) return false;

            String custom = Settings.System.getStringForUser(
                    cr, GameKeyPrefs.KEY_CUSTOM_GAMES, UserHandle.USER_CURRENT);
            if (custom != null && !custom.isEmpty()) {
                for (String p : custom.split(",")) {
                    if (pkg.equals(p.trim())) return true;
                }
            }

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

    private void wakeScreenIfNeeded() {
        if (mPowerManager != null && !mPowerManager.isInteractive()) {
            mPowerManager.wakeUp(
                    SystemClock.uptimeMillis(),
                    PowerManager.WAKE_REASON_APPLICATION,
                    "ingres_gamekey");
        }
    }

    private void executeAction(String action, boolean isLeft) {
        mHandler.post(() -> {
            try {
                switch (action) {
                    case GameKeyPrefs.ACTION_TORCH:
                        toggleTorch();
                        break;
                    case GameKeyPrefs.ACTION_WALLET:
                        wakeScreenIfNeeded();
                        launchPackage(WALLET_PACKAGE);
                        break;
                    case GameKeyPrefs.ACTION_CAMERA:
                        wakeScreenIfNeeded();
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
                    case GameKeyPrefs.ACTION_MUTE_TOGGLE:
                        cycleRingerMode();
                        break;
                    case GameKeyPrefs.ACTION_DND_TOGGLE:
                        toggleDnd();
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
                        String pkg = getSetting(
                                isLeft ? GameKeyPrefs.KEY_LEFT_APP : GameKeyPrefs.KEY_RIGHT_APP,
                                "");
                        if (!pkg.isEmpty()) {
                            launchPackage(pkg);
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
        if (mCameraManager == null || mRearCameraId == null) return;
        try {
            mCameraManager.setTorchMode(mRearCameraId, !mTorchEnabled);
        } catch (Exception e) {
            Log.w(TAG, "toggleTorch failed: " + e.getMessage());
        }
    }

    private void launchCamera() {
        boolean locked = mKeyguardManager != null && mKeyguardManager.isKeyguardLocked();
        Intent intent = new Intent(locked
                ? MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA_SECURE
                : MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        mContext.startActivityAsUser(intent, UserHandle.CURRENT);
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
        InputManager im = mContext.getSystemService(InputManager.class);
        if (im == null) return;
        long now = SystemClock.uptimeMillis();
        im.injectInputEvent(new KeyEvent(now, now, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_SYSRQ, 0),
                InputManager.INJECT_INPUT_EVENT_MODE_ASYNC);
        im.injectInputEvent(new KeyEvent(now, now, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_SYSRQ, 0),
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
}
