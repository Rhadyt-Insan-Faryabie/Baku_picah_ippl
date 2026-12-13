package com.fight.app;

import android.content.Intent;
import android.media.MediaPlayer;
import android.os.Bundle;
import android.text.TextUtils;

import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;

import com.fight.app.data.SessionManager;
import com.fight.app.data.api.ApiCallback;
import com.fight.app.data.api.AuthApi;
import com.fight.app.data.model.Fighter;
import com.fight.app.ui.auth.ProfileSetupActivity;
import com.fight.app.ui.auth.WelcomeActivity;
import com.fight.app.ui.bouts.BoutsFragment;
import com.fight.app.ui.discover.DiscoverFragment;
import com.fight.app.ui.matches.MatchesFragment;
import com.fight.app.ui.profile.ProfileFragment;
import com.google.android.material.bottomnavigation.BottomNavigationView;

/**
 * Host activity for the fighter app's primary navigation:
 * Discover · Matches · Bouts · Profile.
 */
public class MainActivity extends AppCompatActivity {

    private BottomNavigationView bottomNav;
    private MediaPlayer lobbyPlayer;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        initLobbyMusic();

        bottomNav = findViewById(R.id.bottomNav);
        bottomNav.setOnItemSelectedListener(item -> {
            switchFragment(item.getItemId());
            return true;
        });

        if (savedInstanceState == null) {
            bottomNav.setSelectedItemId(R.id.nav_discover);
        }

        verifyProfileComplete();
    }

    private void initLobbyMusic() {
        try {
            lobbyPlayer = MediaPlayer.create(this, R.raw.lobby_bgm);
            if (lobbyPlayer != null) {
                lobbyPlayer.setLooping(true);
                lobbyPlayer.setVolume(0.30f, 0.30f);
            }
        } catch (Exception ignored) {
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (lobbyPlayer != null && !lobbyPlayer.isPlaying()) {
            try {
                lobbyPlayer.start();
            } catch (Exception ignored) {
            }
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (lobbyPlayer != null && lobbyPlayer.isPlaying()) {
            try {
                lobbyPlayer.pause();
            } catch (Exception ignored) {
            }
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (lobbyPlayer != null) {
            try {
                lobbyPlayer.release();
            } catch (Exception ignored) {
            }
            lobbyPlayer = null;
        }
    }

    private void verifyProfileComplete() {
        String token = SessionManager.getToken(this);
        if (TextUtils.isEmpty(token)) {
            Intent intent = new Intent(this, WelcomeActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
            return;
        }
        AuthApi.me(token, new ApiCallback<Fighter>() {
            @Override
            public void onSuccess(Fighter fighter) {
                if (isFinishing()) return;
                boolean suspended = fighter != null && fighter.isSuspended();
                SessionManager.setSuspended(MainActivity.this, suspended);
                SessionManager.setSuspendedUntil(MainActivity.this, fighter != null ? fighter.suspendedUntil : null);
                if (suspended) {
                    android.widget.Toast.makeText(
                            MainActivity.this,
                            "Akun sedang disuspend (sisa " + fighter.remainingSuspendText() + "). Kamu hanya bisa melihat-lihat.",
                            android.widget.Toast.LENGTH_LONG
                    ).show();
                }
                if (fighter != null && !fighter.isProfileComplete()) {
                    Intent intent = new Intent(MainActivity.this, ProfileSetupActivity.class);
                    intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    startActivity(intent);
                    finish();
                }
            }

            @Override
            public void onError(String message) {
                // Keep user in app on transient network errors
            }
        });
    }

    private void switchFragment(int itemId) {
        Fragment fragment;
        if (itemId == R.id.nav_matches) {
            fragment = new MatchesFragment();
        } else if (itemId == R.id.nav_bouts) {
            fragment = new BoutsFragment();
        } else if (itemId == R.id.nav_profile) {
            fragment = new ProfileFragment();
        } else {
            fragment = new DiscoverFragment();
        }
        getSupportFragmentManager()
                .beginTransaction()
                .replace(R.id.fragmentContainer, fragment)
                .commit();
    }
}
