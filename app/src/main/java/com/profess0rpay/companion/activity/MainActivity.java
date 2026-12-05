package com.profess0rpay.companion.activity;

import android.content.Intent;
import android.os.Build;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.profess0rpay.companion.R;
import com.profess0rpay.companion.fragment.AnalyticFragment;
import com.profess0rpay.companion.fragment.HomeFragment;
import com.profess0rpay.companion.fragment.SendersFragment;
import com.profess0rpay.companion.fragment.SettingFragment;
import com.profess0rpay.companion.service.Profess0rPayService;
import com.profess0rpay.companion.util.PrefManager;

public class MainActivity extends AppCompatActivity {

    public static final String EXTRA_OPEN_PAYMENTS = "open_payments";
    private Fragment activeFragment;
    private BottomNavigationView bottomNav;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        PrefManager prefManager = new PrefManager(this);
        if (!prefManager.isLoggedIn()) {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            return;
        }

        com.profess0rpay.companion.sync.SyncScheduler.start(this);
        if (prefManager.isServiceEnabled()) {
            try { androidx.core.content.ContextCompat.startForegroundService(this, new Intent(this, Profess0rPayService.class)); }
            catch (RuntimeException ignored) { }
        }

        bottomNav = findViewById(R.id.bottom_navigation);
        bottomNav.setOnItemReselectedListener(item -> { });
        for (Fragment restored : getSupportFragmentManager().getFragments()) {
            if (restored.isAdded() && !restored.isHidden()) activeFragment = restored;
        }
        bottomNav.setOnItemSelectedListener(item -> {
            int itemId = item.getItemId();
            if (itemId == R.id.nav_home) {
                loadTab("home");
                return true;
            } else if (itemId == R.id.nav_payments) {
                loadTab("payments");
                return true;
            } else if (itemId == R.id.nav_senders) {
                loadTab("senders");
                return true;
            } else if (itemId == R.id.nav_analytic) {
                loadTab("analytic");
                return true;
            } else if (itemId == R.id.nav_setting) {
                loadTab("setting");
                return true;
            }
            return false;
        });

        // Load default fragment
        if (savedInstanceState == null) {
            loadTab("home");
        }
        if (getIntent().getBooleanExtra(EXTRA_OPEN_PAYMENTS, false)) {
            getIntent().removeExtra(EXTRA_OPEN_PAYMENTS);
            openPayments();
        }
    }

    @Override protected void onResume() {
        super.onResume();
        com.profess0rpay.companion.sync.SmsInboxScanner.scanAsync(this);
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (intent.getBooleanExtra(EXTRA_OPEN_PAYMENTS, false)) openPayments();
    }

    public void openPayments() {
        if (bottomNav != null) bottomNav.setSelectedItemId(R.id.nav_payments);
    }

    public void setPaymentBadge(int count) {
        if (bottomNav == null) return;
        if (count <= 0) bottomNav.removeBadge(R.id.nav_payments);
        else {
            com.google.android.material.badge.BadgeDrawable badge = bottomNav.getOrCreateBadge(R.id.nav_payments);
            badge.setContentDescriptionQuantityStringsResource(R.plurals.payment_badge_review);
            badge.setBackgroundColor(androidx.core.content.ContextCompat.getColor(this, R.color.nav_badge_fill));
            badge.setBadgeTextColor(androidx.core.content.ContextCompat.getColor(this, R.color.nav_badge_label));
            badge.setVerticalOffset(getResources().getDimensionPixelSize(R.dimen.nav_badge_offset));
            badge.setMaxCharacterCount(3);
            badge.setNumber(count);
        }
    }

    private void loadTab(String tag) {
        androidx.fragment.app.FragmentManager manager = getSupportFragmentManager();
        if (manager.isStateSaved()) return;
        Fragment target = manager.findFragmentByTag(tag);
        if (target != null && target == activeFragment) return;
        if (target == null) {
            switch (tag) {
                case "payments": target = new com.profess0rpay.companion.fragment.PaymentsFragment(); break;
                case "senders": target = new SendersFragment(); break;
                case "analytic": target = new AnalyticFragment(); break;
                case "setting": target = new SettingFragment(); break;
                default: target = new HomeFragment(); break;
            }
        }
        com.profess0rpay.companion.util.UiFeedback.dismiss();
        androidx.fragment.app.FragmentTransaction transaction = manager.beginTransaction().setReorderingAllowed(true);
        if (activeFragment != null) {
            transaction.setCustomAnimations(R.anim.tab_fade_in, R.anim.tab_fade_out);
            transaction.hide(activeFragment).setMaxLifecycle(activeFragment, androidx.lifecycle.Lifecycle.State.STARTED);
        }
        if (target.isAdded()) transaction.show(target);
        else transaction.add(R.id.fragment_container, target, tag);
        transaction.setMaxLifecycle(target, androidx.lifecycle.Lifecycle.State.RESUMED);
        transaction.setPrimaryNavigationFragment(target);
        transaction.commitNow();
        activeFragment = target;
    }
    @Override protected void onStop() {
        com.profess0rpay.companion.util.UiFeedback.dismiss();
        super.onStop();
    }
}
