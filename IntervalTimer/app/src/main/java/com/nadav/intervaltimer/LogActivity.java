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
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;

/**
 * Popup (also over the lock screen) with a compact table of every set in the workout:
 * weight, reps and RIR. Opens focused on the set that just ended; earlier sets can be edited too.
 */
public class LogActivity extends Activity {

    private static class Row {
        int i;
        EditText kg, reps, rir;
        String kg0, reps0, rir0;
    }

    private final ArrayList<Row> rows = new ArrayList<>();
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

    private EditText cell(String value, boolean decimal, boolean current) {
        EditText e = new EditText(this);
        e.setInputType(decimal ? (InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL) : InputType.TYPE_CLASS_NUMBER);
        e.setText(value);
        e.setHint("—");
        e.setSelectAllOnFocus(true);
        e.setSingleLine(true);
        e.setGravity(Gravity.CENTER);
        e.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        e.setTypeface(Typeface.DEFAULT_BOLD);
        e.setTextColor(0xFFEEF3FA);
        e.setHintTextColor(0xFF5F6C84);
        e.setBackground(bg(current ? 0xFF173049 : 0xFF1A2232, 10));
        e.setPadding(dp(2), dp(8), dp(2), dp(8));
        e.setImeOptions(EditorInfo.IME_ACTION_NEXT);
        return e;
    }

    private TextView text(String t, int color, float sp, boolean bold) {
        TextView v = new TextView(this);
        v.setText(t);
        v.setTextColor(color);
        v.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        if (bold) v.setTypeface(Typeface.DEFAULT_BOLD);
        return v;
    }

    private static String num(double v) {
        if (v < 0) return "";
        if (v == Math.floor(v)) return String.valueOf((long) v);
        return String.valueOf(Math.round(v * 100) / 100.0);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        setShowWhenLocked(true);
        setTurnScreenOn(true);
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE
                | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        target = getIntent().getIntExtra("target", -1);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.setBackground(bg(0xFF111723, 24));
        root.setPadding(dp(14), dp(16), dp(14), dp(12));

        root.addView(text(getString(R.string.log_title), 0xFFEEF3FA, 19, true));

        // column headers
        LinearLayout head = new LinearLayout(this);
        head.setPadding(0, dp(10), 0, dp(4));
        String[] hs = {getString(R.string.col_set), getString(R.string.col_kg), getString(R.string.col_reps), "RIR"};
        float[] ws = {1.1f, 1f, 1f, 1f};
        for (int k = 0; k < hs.length; k++) {
            TextView t = text(hs[k], 0xFF5F6C84, 12, false);
            t.setGravity(Gravity.CENTER);
            head.addView(t, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, ws[k]));
        }
        root.addView(head);

        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        View focusRow = null;
        Row focus = null;
        JSONArray data = TimerService.logRows();
        String lastTitle = null;
        for (int n = 0; n < data.length(); n++) {
            JSONObject o = data.optJSONObject(n);
            if (o == null) continue;
            String title = o.optString("title");
            if (!title.equals(lastTitle)) {
                TextView g = text(title, 0xFFEEF3FA, 15, true);
                g.setPadding(dp(4), dp(12), dp(4), dp(4));
                list.addView(g);
                lastTitle = title;
            }
            Row r = new Row();
            r.i = o.optInt("i");
            boolean cur = r.i == target;
            boolean done = o.optBoolean("done");
            r.kg0 = num(o.optDouble("kg", -1));
            r.reps0 = o.has("reps") ? String.valueOf(o.optInt("reps")) : "";
            r.rir0 = o.has("rir") ? String.valueOf(o.optInt("rir")) : "";
            LinearLayout line = new LinearLayout(this);
            line.setGravity(Gravity.CENTER_VERTICAL);
            line.setPadding(0, dp(3), 0, dp(3));
            int setNo = o.optInt("set", -1);
            TextView lab = text(setNo < 0 ? getString(R.string.warmup) : String.valueOf(setNo + 1),
                    cur ? 0xFF5AC8F5 : done ? 0xFFEEF3FA : 0xFF5F6C84, setNo < 0 ? 13 : 16, true);
            lab.setGravity(Gravity.CENTER);
            line.addView(lab, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.1f));
            r.kg = cell(r.kg0, true, cur);
            r.reps = cell(r.reps0, false, cur);
            String target = o.optString("target", "");
            if (!target.isEmpty() && !"null".equals(target)) r.reps.setHint(target); // grey target range until you type
            r.rir = cell(r.rir0, false, cur);
            EditText[] cells = {r.kg, r.reps, r.rir};
            for (EditText c : cells) {
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
                lp.setMarginStart(dp(4));
                line.addView(c, lp);
            }
            list.addView(line);
            rows.add(r);
            if (cur) { focusRow = line; focus = r; }
        }

        ScrollView sv = new ScrollView(this);
        sv.addView(list);
        int maxH = (int) (getResources().getDisplayMetrics().heightPixels * 0.5);
        root.addView(sv, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, maxH));

        LinearLayout btns = new LinearLayout(this);
        btns.setPadding(0, dp(12), 0, 0);
        Button ok = new Button(this);
        ok.setText(R.string.save);
        ok.setAllCaps(false);
        ok.setTextColor(0xFF06131D);
        ok.setTypeface(Typeface.DEFAULT_BOLD);
        ok.setBackground(bg(0xFF5AC8F5, 14));
        ok.setOnClickListener(v -> save());
        Button cancel = new Button(this);
        cancel.setText(R.string.cancel);
        cancel.setAllCaps(false);
        cancel.setTextColor(0xFFEEF3FA);
        cancel.setBackground(bg(0xFF1A2232, 14));
        cancel.setOnClickListener(v -> { refreshIsland(); finish(); });
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(0, dp(48), 1f);
        bl.setMarginEnd(dp(10));
        btns.addView(ok, bl);
        btns.addView(cancel, new LinearLayout.LayoutParams(0, dp(48), 1f));
        root.addView(btns);

        setContentView(root);
        getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
        getWindow().setLayout((int) (getResources().getDisplayMetrics().widthPixels * 0.94),
                WindowManager.LayoutParams.WRAP_CONTENT);

        if (focus != null) {
            final View fr = focusRow;
            final EditText f = focus.reps;
            f.requestFocus();
            sv.post(() -> sv.smoothScrollTo(0, Math.max(0, fr.getTop() - dp(60))));
        }
    }

    private static double parseD(String s) {
        String d = s == null ? "" : s.trim().replace(',', '.').replaceAll("[^0-9.]", "");
        if (d.isEmpty()) return -1;
        try { return Double.parseDouble(d); } catch (Exception e) { return -1; }
    }

    private void save() {
        JSONArray changes = new JSONArray();
        for (Row r : rows) {
            String kg = r.kg.getText().toString().trim(), rp = r.reps.getText().toString().trim(), ri = r.rir.getText().toString().trim();
            if (kg.equals(r.kg0) && rp.equals(r.reps0) && ri.equals(r.rir0)) continue;
            try {
                JSONObject c = new JSONObject().put("i", r.i);
                double k = parseD(kg);
                if (k >= 0) c.put("kg", k);
                double p = parseD(rp);
                c.put("reps", p >= 0 ? (int) Math.min(999, p) : -1);
                double q = parseD(ri);
                c.put("rir", q >= 0 ? (int) Math.min(5, q) : -1);
                changes.put(c);
            } catch (Exception ignored) {
            }
        }
        if (changes.length() > 0) {
            Intent it = new Intent(this, TimerService.class).setAction(TimerService.A_LOGALL)
                    .putExtra("data", changes.toString());
            try { startService(it); } catch (Exception ignored) { }
        } else {
            refreshIsland();
        }
        finish();
    }

    /** bring the island back after opening this popup from it */
    private void refreshIsland() {
        try { startService(new Intent(this, TimerService.class).setAction(TimerService.A_REFRESH)); } catch (Exception ignored) { }
    }
}
