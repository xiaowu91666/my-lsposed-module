package com.example.hideoverlay;

import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;

import android.view.View;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class OverlayStateManager {
    
    private static final String TAG = "OverlayStateManager";
    
    private final Map<Object, WindowState> trackedWindows = new ConcurrentHashMap<>();
    
    private static class WindowState {
        final Object windowStateObject;
        final int originalVisibility;
        final float originalAlpha;
        final boolean wasVisible;
        
        WindowState(Object windowState, int visibility, float alpha, boolean visible) {
            this.windowStateObject = windowState;
            this.originalVisibility = visibility;
            this.originalAlpha = alpha;
            this.wasVisible = visible;
        }
    }
    
    public void trackWindow(Object windowState) {
        try {
            int visibility = getWindowVisibility(windowState);
            float alpha = getWindowAlpha(windowState);
            boolean visible = isWindowVisible(windowState);
            
            WindowState state = new WindowState(windowState, visibility, alpha, visible);
            trackedWindows.put(windowState, state);
            
            XposedBridge.log(TAG + ": Tracking window (visibility=" + visibility + 
                           ", alpha=" + alpha + ", visible=" + visible + ")");
            
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": Failed to track window - " + t.getMessage());
        }
    }
    
    public void untrackWindow(Object windowState) {
        if (trackedWindows.remove(windowState) != null) {
            XposedBridge.log(TAG + ": Untracked window");
        }
    }
    
    public void hideAllOverlays() {
        XposedBridge.log(TAG + ": Hiding " + trackedWindows.size() + " overlay windows");
        
        for (Map.Entry<Object, WindowState> entry : trackedWindows.entrySet()) {
            try {
                Object windowState = entry.getKey();
                
                setWindowVisibility(windowState, View.GONE);
                setWindowAlpha(windowState, 0.0f);
                
                XposedHelpers.callMethod(windowState, "updateSurfacePosition");
                
            } catch (Throwable t) {
                XposedBridge.log(TAG + ": Hide failed - " + t.getMessage());
            }
        }
    }
    
    public void restoreAllOverlays() {
        XposedBridge.log(TAG + ": Restoring overlays");
        
        for (Map.Entry<Object, WindowState> entry : trackedWindows.entrySet()) {
            try {
                Object windowState = entry.getKey();
                WindowState state = entry.getValue();
                
                setWindowVisibility(windowState, state.originalVisibility);
                setWindowAlpha(windowState, state.originalAlpha);
                
                XposedHelpers.callMethod(windowState, "updateSurfacePosition");
                
            } catch (Throwable t) {
                XposedBridge.log(TAG + ": Restore failed - " + t.getMessage());
            }
        }
    }
    
    private int getWindowVisibility(Object windowState) {
        return XposedHelpers.getIntField(windowState, "mViewVisibility");
    }
    
    private void setWindowVisibility(Object windowState, int visibility) {
        XposedHelpers.setIntField(windowState, "mViewVisibility", visibility);
    }
    
    private float getWindowAlpha(Object windowState) {
        try {
            Object winAnimator = XposedHelpers.getObjectField(windowState, "mWinAnimator");
            return XposedHelpers.getFloatField(winAnimator, "mAlpha");
        } catch (Throwable t) {
            return 1.0f;
        }
    }
    
    private void setWindowAlpha(Object windowState, float alpha) {
        try {
            Object winAnimator = XposedHelpers.getObjectField(windowState, "mWinAnimator");
            XposedHelpers.setFloatField(winAnimator, "mAlpha", alpha);
            
            Object surfaceControl = XposedHelpers.getObjectField(winAnimator, "mSurfaceController");
            if (surfaceControl != null) {
                XposedHelpers.callMethod(surfaceControl, "setAlpha", alpha);
            }
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": setAlpha failed - " + t.getMessage());
        }
    }
    
    private boolean isWindowVisible(Object windowState) {
        return XposedHelpers.getBooleanField(windowState, "mHasSurface");
    }
}