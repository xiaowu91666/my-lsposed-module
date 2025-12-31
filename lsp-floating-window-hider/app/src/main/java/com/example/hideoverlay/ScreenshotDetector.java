package com.example.hideoverlay;

import de.robv.android.xposed.XposedBridge;

public class ScreenshotDetector {
    
    private static final String TAG = "ScreenshotDetector";
    
    private final OverlayStateManager stateManager;
    private final int restoreDelayMs;
    private volatile boolean screenshotInProgress = false;
    
    public ScreenshotDetector(OverlayStateManager manager, int delay) {
        this.stateManager = manager;
        this.restoreDelayMs = delay;
    }
    
    public void onScreenshotStarted() {
        if (!screenshotInProgress) {
            screenshotInProgress = true;
            stateManager.hideAllOverlays();
            XposedBridge.log(TAG + ": Screenshot started - overlays hidden");
        }
    }
    
    public void onScreenshotCompleted() {
        if (screenshotInProgress) {
            // Schedule restoration after delay
            new Thread(() -> {
                try {
                    Thread.sleep(restoreDelayMs);
                    stateManager.restoreAllOverlays();
                    screenshotInProgress = false;
                    XposedBridge.log(TAG + ": Screenshot completed - overlays restored");
                } catch (InterruptedException e) {
                    XposedBridge.log(TAG + ": Restore interrupted");
                    screenshotInProgress = false;
                }
            }).start();
        }
    }
    
    public boolean isScreenshotInProgress() {
        return screenshotInProgress;
    }
}