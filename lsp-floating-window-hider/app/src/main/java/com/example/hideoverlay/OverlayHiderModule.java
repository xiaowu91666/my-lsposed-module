package com.example.hideoverlay;

import android.os.Build;
import android.view.WindowManager;
import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

public class OverlayHiderModule implements IXposedHookLoadPackage {
    
    private static final String TAG = "OverlayHider";
    private static final int RESTORE_DELAY_MS = 500;
    
    private OverlayStateManager stateManager;
    private ScreenshotDetector screenshotDetector;
    
    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lpparam) throws Throwable {
        if (!lpparam.packageName.equals("android")) {
            return;
        }
        
        XposedBridge.log(TAG + ": Initializing module for Android " + Build.VERSION.SDK_INT);
        
        try {
            stateManager = new OverlayStateManager();
            screenshotDetector = new ScreenshotDetector(stateManager, RESTORE_DELAY_MS);
            
            hookScreenshotCapture(lpparam);
            hookWindowManagerService(lpparam);
            
            XposedBridge.log(TAG + ": Module initialized successfully");
            
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": Initialization failed - " + t.getMessage());
            throw t;
        }
    }
    
    private void hookScreenshotCapture(XC_LoadPackage.LoadPackageParam lpparam) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            hookAndroid14Screenshot(lpparam);
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            hookAndroid12Screenshot(lpparam);
        }
    }
    
    private void hookAndroid14Screenshot(XC_LoadPackage.LoadPackageParam lpparam) {
        try {
            Class<?> screenshotController = XposedHelpers.findClass(
                "com.android.systemui.screenshot.ScreenshotController",
                lpparam.classLoader
            );
            
            XposedBridge.hookAllMethods(
                screenshotController,
                "handleScreenshot",
                new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                        screenshotDetector.onScreenshotStarted();
                    }
                    
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                        screenshotDetector.onScreenshotCompleted();
                    }
                }
            );
            
            XposedBridge.log(TAG + ": Hooked Android 14+ ScreenshotController");
            
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": Android 14+ hook failed - " + t.getMessage());
        }
    }
    
    private void hookAndroid12Screenshot(XC_LoadPackage.LoadPackageParam lpparam) {
        try {
            Class<?> screenshotHelper = XposedHelpers.findClass(
                "com.android.systemui.screenshot.ScreenshotHelper",
                lpparam.classLoader
            );
            
            XposedBridge.hookAllMethods(
                screenshotHelper,
                "takeScreenshot",
                new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                        screenshotDetector.onScreenshotStarted();
                    }
                    
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                        screenshotDetector.onScreenshotCompleted();
                    }
                }
            );
            
            XposedBridge.log(TAG + ": Hooked Android 12-13 ScreenshotHelper");
            
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": Android 12-13 hook failed - " + t.getMessage());
        }
    }
    
    private void hookWindowManagerService(XC_LoadPackage.LoadPackageParam lpparam) {
        try {
            Class<?> wmsClass = XposedHelpers.findClass(
                "com.android.server.wm.WindowManagerService",
                lpparam.classLoader
            );
            
            XposedBridge.hookAllMethods(
                wmsClass,
                "addWindow",
                new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                        try {
                            Object attrs = param.args[2];
                            int type = XposedHelpers.getIntField(attrs, "type");
                            
                            if (type == WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY) {
                                Object windowState = param.getResult();
                                if (windowState != null) {
                                    stateManager.trackWindow(windowState);
                                    XposedBridge.log(TAG + ": Tracked new overlay window");
                                }
                            }
                        } catch (Throwable t) {
                            XposedBridge.log(TAG + ": addWindow tracking error - " + t.getMessage());
                        }
                    }
                }
            );
            
            XposedBridge.log(TAG + ": Hooked WindowManagerService");
            
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": WMS hook failed - " + t.getMessage());
        }
    }
}