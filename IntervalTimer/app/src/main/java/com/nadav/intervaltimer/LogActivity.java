package com.nadav.intervaltimer;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Small popup (also over the lock screen) to log reps + RIR of the set that just ended. */
public class LogActivity extends Activity {

    private EditText reps, rir;
    private int target;

    private int dp(float v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    private GradientDrawable bg(int color, float radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radius));
        return g;
    }

    private EditText field(String hint, String value) {
        EditText e = new EditText(this);
        e.setInputType(InputType.TYPE_CLASS_NUMBER);
        e.setHint(hint);
        e.setText(value);
        e.setSelectAllOnFocus(true);
        e.setGravity(Gravity.CENTER);
        e.setTextSize(TypedValue.COMPLEX_UNIT_SP, 26);
        e.setTypeface(Typeface.DEFAULT_BOLD);
        e.setTextColor(0xFFF3EFF6);
        e.setHintTextColor(0xFF6C6577);
        e.setBackground(bg(0xFF1E1C26, 14));
        e.setPadding(dp(8), dp(12), dp(8), dp(12));
        return e;
    }

    private TextView label(String t) {
        TextView v = new TextView(this);
        v.setText(t);
        v.setTextColor(0xFF9A93A6);
        v.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        v.setPadding(dp(4), 0, dp(4), dp(6));
        return v;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        setShowWhenLocked(true);
        setTurnScreenOn(true);
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);

        Intent in = getIntent();
        target = in.getIntExtra("target", -1);
        String title = in.getStringExtra("title");
        String label = in.getStringExtra("label");
        int[] cur = TimerService.getLog(target);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.setBackground(bg(0xFF15141B, 24));
        root.setPadding(dp(20), dp(18), dp(20), dp(16));

        TextView h = new TextView(this);
        h.setText(label != null ? label : "");
        h.setTextColor(0xFFF3EFF6);
        h.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        h.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(h);
        TextView sub = new TextView(this);
        sub.setText(title != null ? title : "");
        sub.setTextColor(0xFF9A93A6);
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        sub.setPadding(0, dp(2), 0, dp(14));
        root.addView(sub);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout c1 = new LinearLayout(this), c2 = new LinearLayout(this);
        c1.setOrientation(LinearLayout.VERTICAL);
        c2.setOrientation(LinearLayout.VERTICAL);
        reps = field(getString(R.string.log_reps), cur[0] >= 0 ? String.valueOf(cur[0]) : "");
        rir = field("0–5", cur[1] >= 0 ? String.valueOf(cur[1]) : "");
        c1.addView(label(getString(R.string.log_reps_done)));
        c1.addView(reps);
        c2.addView(label("RIR"));
        c2.addView(rir);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMarginEnd(dp(10));
        row.addView(c1, lp);
        row.addView(c2, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(row);

        rir.setImeOptions(EditorInfo.IME_ACTION_DONE);
        rir.setOnEditorActionListener((v, id, ev) -> { save(); return true; });
        reps.setImeOptions(EditorInfo.IME_ACTION_NEXT);

        LinearLayout btns = new LinearLayout(this);
        btns.setOrientation(LinearLayout.HORIZONTAL);
        btns.setPadding(0, dp(16), 0, 0);
        Button ok = new Button(this);
        ok.setText(R.string.save);
        ok.setAllCaps(false);
        ok.setTextColor(0xFF1A0F16);
        ok.setTypeface(Typeface.DEFAULT_BOLD);
        ok.setBackground(bg(0xFFE58AB4, 14));
        ok.setOnClickListener(v -> save());
        Button cancel = new Button(this);
        cancel.setText(R.string.cancel);
        cancel.setAllCaps(false);
        cancel.setTextColor(0xFFF3EFF6);
        cancel.setBackground(bg(0xFF1E1C26, 14));
        cancel.setOnClickListener(v -> finish());
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(0, dp(50), 1f);
        bl.setMarginEnd(dp(10));
        btns.addView(ok, bl);
        btns.addView(cancel, new LinearLayout.LayoutParams(0, dp(50), 1f));
        root.addView(btns);

        setContentView(root);
        getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
        getWindow().setLayout((int) (getResources().getDisplayMetrics().widthPixels * 0.9),
                WindowManager.LayoutParams.WRAP_CONTENT);
        reps.requestFocus();
    }

    private void save() {
        int r = parse(reps.getText().toString(), 999);
        int i = parse(rir.getText().toString(), 5);
        Intent it = new Intent(this, TimerService.class).setAction(TimerService.A_LOG)
                .putExtra("target", target).putExtra("reps", r).putExtra("rir", i);
        try { startService(it); } catch (Exception ignored) { }
        finish();
    }

    private static int parse(String s, int max) {
        String d = s == null ? "" : s.replaceAll("[^0-9]", "");
        if (d.isEmpty()) return -1;
        try { return Math.min(max, Integer.parseInt(d.length() > 3 ? d.substring(0, 3) : d)); } catch (Exception e) { return -1; }
    }
}
