/*
 * Copyright (C) 2026 The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */
package com.android.redmagicgamespace;

import android.app.Activity;
import android.app.ActivityManager;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;

/** Lightweight game launcher and memory-profile selector for gta2slte. */
public final class MainActivity extends Activity {
    private static final String PROFILE_SETTING = "gta2slte_game_mode_profile";
    private static final int ECO = 0;
    private static final int BALANCED = 1;
    private static final int RISE = 2;

    private static final int BG = Color.rgb(12, 15, 24);
    private static final int PANEL = Color.rgb(25, 31, 47);
    private static final int MUTED = Color.rgb(166, 178, 202);
    private static final int ACCENT = Color.rgb(89, 226, 237);
    private LinearLayout mRoot;
    private TextView mProfileDescription;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        buildUi();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshProfileDescription();
    }

    private void buildUi() {
        mRoot = new LinearLayout(this);
        mRoot.setOrientation(LinearLayout.VERTICAL);
        mRoot.setPadding(dp(22), dp(20), dp(22), dp(20));
        mRoot.setBackgroundColor(BG);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.addView(mRoot);
        setContentView(scroll);

        TextView eyebrow = text("SM-T385  •  SNAPDRAGON 425", 12, ACCENT, true);
        mRoot.addView(eyebrow);
        TextView title = text("GAME SPACE", 30, Color.WHITE, true);
        LinearLayout.LayoutParams titleLp = params(-1, -2);
        titleLp.topMargin = dp(5);
        mRoot.addView(title, titleLp);
        TextView subtitle = text("Game launcher · automatic game detection", 14, MUTED, false);
        LinearLayout.LayoutParams subLp = params(-1, -2);
        subLp.topMargin = dp(4);
        mRoot.addView(subtitle, subLp);

        addSectionTitle("PERFORMANCE PROFILE");
        LinearLayout modes = new LinearLayout(this);
        modes.setOrientation(LinearLayout.HORIZONTAL);
        modes.setGravity(Gravity.CENTER_VERTICAL);
        mRoot.addView(modes, params(-1, dp(54)));
        addProfileButton(modes, "ECO", ECO);
        addProfileButton(modes, "BALANCE", BALANCED);
        addProfileButton(modes, "RISE", RISE);

        mProfileDescription = text("", 13, MUTED, false);
        LinearLayout.LayoutParams descLp = params(-1, -2);
        descLp.topMargin = dp(9);
        mRoot.addView(mProfileDescription, descLp);

        LinearLayout memoryCard = panel();
        memoryCard.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams memoryLp = params(-1, -2);
        memoryLp.topMargin = dp(19);
        mRoot.addView(memoryCard, memoryLp);
        memoryCard.addView(text("MEMORY", 12, ACCENT, true));
        ActivityManager.MemoryInfo info = new ActivityManager.MemoryInfo();
        getSystemService(ActivityManager.class).getMemoryInfo(info);
        long total = Math.max(info.totalMem, 1L);
        int availablePercent = (int) Math.min(100, info.availMem * 100 / total);
        memoryCard.addView(text(String.format(Locale.getDefault(), "%d MB available  ·  %d%%",
                info.availMem / (1024 * 1024), availablePercent), 20, Color.WHITE, true),
                topMargin(8));
        memoryCard.addView(text("Reclaim only compacts eligible cached user apps. It does not "
                + "force-stop them or clear the system file cache.", 12, MUTED, false),
                topMargin(6));

        addSectionTitle("YOUR GAMES");
        addInstalledGames();
        TextView footer = text("CPU and GPU clocks remain under the device thermal policy.",
                12, MUTED, false);
        LinearLayout.LayoutParams footerLp = params(-1, -2);
        footerLp.topMargin = dp(24);
        mRoot.addView(footer, footerLp);
    }

    private void addProfileButton(LinearLayout parent, String label, int profile) {
        TextView button = text(label, 12, Color.WHITE, true);
        button.setGravity(Gravity.CENTER);
        button.setBackground(background(PANEL, dp(12), 0));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(48), 1f);
        lp.setMargins(0, 0, dp(7), 0);
        parent.addView(button, lp);
        button.setOnClickListener(v -> {
            Settings.Global.putInt(getContentResolver(), PROFILE_SETTING, profile);
            refreshProfileDescription();
        });
    }

    private void refreshProfileDescription() {
        if (mProfileDescription == null) return;
        int profile = Settings.Global.getInt(getContentResolver(), PROFILE_SETTING, BALANCED);
        switch (profile) {
            case ECO:
                mProfileDescription.setText("Eco · automatic cached-app reclaim is disabled.");
                break;
            case RISE:
                mProfileDescription.setText("Rise · reclaim can start below 35% available RAM; "
                        + "work is capped for this 4-core device.");
                break;
            default:
                mProfileDescription.setText("Balance · reclaim starts only under memory pressure.");
                break;
        }
    }

    private void addInstalledGames() {
        Intent query = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> activities = getPackageManager().queryIntentActivities(query, 0);
        LinkedHashMap<String, ResolveInfo> games = new LinkedHashMap<>();
        for (ResolveInfo resolved : activities) {
            ApplicationInfo app = resolved.activityInfo.applicationInfo;
            if (app.packageName.equals(getPackageName())) continue;
            boolean game = app.category == ApplicationInfo.CATEGORY_GAME
                    || (app.flags & ApplicationInfo.FLAG_IS_GAME) != 0
                    || "com.mojang.minecraftpe".equals(app.packageName);
            if (game) games.put(app.packageName, resolved);
        }

        if (games.isEmpty()) {
            TextView empty = text("No launchable games found yet.", 14, MUTED, false);
            mRoot.addView(empty, topMargin(8));
            return;
        }
        for (ResolveInfo resolved : games.values()) {
            LinearLayout row = panel();
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams rowLp = params(-1, dp(68));
            rowLp.topMargin = dp(7);
            mRoot.addView(row, rowLp);

            ImageView icon = new ImageView(this);
            icon.setImageDrawable(resolved.loadIcon(getPackageManager()));
            row.addView(icon, new LinearLayout.LayoutParams(dp(42), dp(42)));
            TextView label = text(resolved.loadLabel(getPackageManager()).toString(),
                    15, Color.WHITE, true);
            LinearLayout.LayoutParams labelLp = new LinearLayout.LayoutParams(0, -2, 1f);
            labelLp.leftMargin = dp(12);
            row.addView(label, labelLp);
            TextView play = text("PLAY  ›", 12, ACCENT, true);
            row.addView(play, params(-2, -2));
            row.setOnClickListener(v -> {
                Intent launch = getPackageManager().getLaunchIntentForPackage(
                        resolved.activityInfo.packageName);
                if (launch != null) {
                    launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(launch);
                    finish();
                }
            });
        }
    }

    private void addSectionTitle(String value) {
        TextView heading = text(value, 12, MUTED, true);
        LinearLayout.LayoutParams lp = params(-1, -2);
        lp.topMargin = dp(26);
        lp.bottomMargin = dp(10);
        mRoot.addView(heading, lp);
    }

    private LinearLayout panel() {
        LinearLayout result = new LinearLayout(this);
        result.setPadding(dp(14), dp(12), dp(14), dp(12));
        result.setBackground(background(PANEL, dp(16), 0));
        return result;
    }

    private TextView text(String value, float size, int color, boolean bold) {
        TextView result = new TextView(this);
        result.setText(value);
        result.setTextSize(size);
        result.setTextColor(color);
        if (bold) result.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        return result;
    }

    private GradientDrawable background(int color, int radius, int strokeColor) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(radius);
        if (strokeColor != 0) drawable.setStroke(dp(1), strokeColor);
        return drawable;
    }

    private LinearLayout.LayoutParams params(int width, int height) {
        return new LinearLayout.LayoutParams(width, height);
    }

    private LinearLayout.LayoutParams topMargin(int margin) {
        LinearLayout.LayoutParams lp = params(-1, -2);
        lp.topMargin = dp(margin);
        return lp;
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
