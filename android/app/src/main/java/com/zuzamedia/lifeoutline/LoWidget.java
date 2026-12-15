package com.zuzamedia.lifeoutline;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.view.View;
import android.widget.RemoteViews;
import org.json.JSONArray;
import org.json.JSONObject;

/** Home-screen widget: the top next actions from To-Do, plus a quick-add button. */
public class LoWidget extends AppWidgetProvider {
    private static final int[] ROWS = { R.id.w_item1, R.id.w_item2, R.id.w_item3, R.id.w_item4, R.id.w_item5 };

    @Override
    public void onUpdate(Context ctx, AppWidgetManager mgr, int[] ids) {
        for (int id : ids) mgr.updateAppWidget(id, build(ctx));
    }

    static RemoteViews build(Context ctx) {
        RemoteViews v = new RemoteViews(ctx.getPackageName(), R.layout.lo_widget);
        String header = "To-Do";
        int shown = 0;
        try {
            SharedPreferences sp = ctx.getSharedPreferences("CapacitorStorage", Context.MODE_PRIVATE);
            String raw = sp.getString("widget", null);
            if (raw != null) {
                JSONObject o = new JSONObject(raw);
                int count = o.optInt("count", 0);
                header = "To-Do · " + count + " next action" + (count == 1 ? "" : "s");
                JSONArray items = o.optJSONArray("items");
                for (int i = 0; items != null && i < items.length() && i < ROWS.length; i++) {
                    JSONObject it = items.getJSONObject(i);
                    String due = it.optString("due", "");
                    String line = "• " + it.optString("title", "Untitled") + (due.isEmpty() ? "" : "   " + due);
                    v.setTextViewText(ROWS[i], line);
                    v.setViewVisibility(ROWS[i], View.VISIBLE);
                    shown++;
                }
            }
        } catch (Exception ignored) { }
        for (int i = shown; i < ROWS.length; i++) v.setViewVisibility(ROWS[i], View.GONE);
        v.setTextViewText(R.id.w_header, header);
        v.setViewVisibility(R.id.w_empty, shown == 0 ? View.VISIBLE : View.GONE);

        int flags = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
        Intent open = new Intent(ctx, MainActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        v.setOnClickPendingIntent(R.id.w_root, PendingIntent.getActivity(ctx, 1, open, flags));
        Intent add = new Intent(ctx, MainActivity.class);
        add.setAction(MainActivity.ACTION_QUICK_ADD);
        add.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        v.setOnClickPendingIntent(R.id.w_add, PendingIntent.getActivity(ctx, 2, add, flags));
        return v;
    }
}
