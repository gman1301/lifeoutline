package com.zuzamedia.lifeoutline;

import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

/** Small bridge between the web app and Android: widget refresh, shared text and shortcuts. */
@CapacitorPlugin(name = "WidgetBridge")
public class WidgetBridge extends Plugin {
    private static String pendingKind = null;
    private static String pendingText = null;
    private static WidgetBridge instance = null;

    @Override
    public void load() {
        instance = this;
    }

    static synchronized void setPending(String kind, String text) {
        pendingKind = kind;
        pendingText = text;
        if (instance != null) {
            JSObject o = new JSObject();
            o.put("kind", kind);
            instance.notifyListeners("pending", o, true);
        }
    }

    @PluginMethod
    public void takePending(PluginCall call) {
        JSObject ret = new JSObject();
        synchronized (WidgetBridge.class) {
            ret.put("kind", pendingKind);
            ret.put("text", pendingText);
            pendingKind = null;
            pendingText = null;
        }
        call.resolve(ret);
    }

    /** Called after the web app saves the widget data in Preferences. */
    @PluginMethod
    public void refresh(PluginCall call) {
        Context ctx = getContext();
        AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
        int[] ids = mgr.getAppWidgetIds(new ComponentName(ctx, LoWidget.class));
        if (ids.length > 0) {
            Intent i = new Intent(ctx, LoWidget.class);
            i.setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE);
            i.putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids);
            ctx.sendBroadcast(i);
        }
        call.resolve();
    }
}
