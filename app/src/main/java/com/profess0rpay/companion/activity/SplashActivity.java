package com.profess0rpay.companion.activity;

import android.annotation.SuppressLint;
import android.content.Intent;
import android.os.Bundle;
import androidx.appcompat.app.AppCompatActivity;
import com.profess0rpay.companion.util.PrefManager;

/** Routes immediately without an extra loading screen or artificial delay. */
@SuppressLint("CustomSplashScreen")
public class SplashActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        PrefManager preferences = new PrefManager(this);
        Class<?> destination = preferences.isLoggedIn() && !preferences.getToken().isEmpty()
                ? MainActivity.class : GetStartedActivity.class;
        startActivity(new Intent(this, destination));
        overridePendingTransition(0, 0);
        finish();
    }
}
