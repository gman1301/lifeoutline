package com.zuzamedia.lifeoutline;

import android.content.Intent;
import android.os.Bundle;
import com.getcapacitor.BridgeActivity;

public class MainActivity extends BridgeActivity {
    public static final String ACTION_QUICK_ADD = "com.zuzamedia.lifeoutline.QUICK_ADD";

    @Override
    public void onCreate(Bundle savedInstanceState) {
        registerPlugin(WidgetBridge.class);
        super.onCreate(savedInstanceState);
        handleIntent(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleIntent(intent);
    }

    /** Remember a shared text or a quick-add request until the web app asks for it. */
    private void handleIntent(Intent intent) {
        if (intent == null) return;
        String action = intent.getAction();
        if (Intent.ACTION_SEND.equals(action) && "text/plain".equals(intent.getType())) {
            String text = intent.getStringExtra(Intent.EXTRA_TEXT);
            String subject = intent.getStringExtra(Intent.EXTRA_SUBJECT);
            StringBuilder sb = new StringBuilder();
            if (subject != null && !subject.trim().isEmpty()) sb.append(subject.trim());
            if (text != null && !text.trim().isEmpty()) {
                if (sb.length() > 0) sb.append(" — ");
                sb.append(text.trim());
            }
            if (sb.length() > 0) WidgetBridge.setPending("share", sb.toString());
        } else if (ACTION_QUICK_ADD.equals(action)) {
            WidgetBridge.setPending("quickadd", "");
        }
    }
}
