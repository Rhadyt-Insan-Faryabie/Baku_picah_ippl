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
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textview.MaterialTextView;

/**
 * Host activity for the fighter app's primary navigation:
 * Discover · Matches · Bouts · Profile.
 */
public class MainActivity extends AppCompatActivity {

    private static final int[] TRACK_RES = {
            R.raw.song_memory_of_me,
            R.raw.song_fragile_carbon,
            R.raw.song_beyond_the_flesh
    };
    private static final String[] TRACK_LABELS = {
            "Memory of Me — faxjri (BEYOND HUMAN)",
            "Fragile Carbon — faxjri (BEYOND HUMAN)",
            "Beyond the Flesh — faxjri (BEYOND HUMAN)"
    };

    private BottomNavigationView bottomNav;
    private MaterialTextView btnLobbyMusic;
    private MediaPlayer lobbyPlayer;
    private int currentTrackIndex = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        currentTrackIndex = Math.max(0, Math.min(TRACK_RES.length - 1, SessionManager.getMusicTrack(this)));
        btnLobbyMusic = findViewById(R.id.btnLobbyMusic);
        if (btnLobbyMusic != null) {
            btnLobbyMusic.setOnClickListener(v -> showMusicControlDialog());
        }
        initLobbyMusic();
        updateMusicButtonUi();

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
        releaseLobbyPlayer();
        try {
            int resId = TRACK_RES[currentTrackIndex];
            lobbyPlayer = MediaPlayer.create(this, resId);
            if (lobbyPlayer != null) {
                lobbyPlayer.setLooping(true);
                lobbyPlayer.setVolume(0.35f, 0.35f);
            }
        } catch (Exception ignored) {
        }
    }

    private void releaseLobbyPlayer() {
        if (lobbyPlayer != null) {
            try {
                if (lobbyPlayer.isPlaying()) lobbyPlayer.stop();
                lobbyPlayer.release();
            } catch (Exception ignored) {
            }
            lobbyPlayer = null;
        }
    }

    private void updateMusicButtonUi() {
        if (btnLobbyMusic == null) return;
        boolean enabled = SessionManager.isMusicEnabled(this);
        btnLobbyMusic.setText(enabled ? "🎵 faxjri" : "🔇 Musik");
        btnLobbyMusic.setAlpha(enabled ? 1.0f : 0.7f);
    }

    private void showMusicControlDialog() {
        boolean enabled = SessionManager.isMusicEnabled(this);
        new MaterialAlertDialogBuilder(this)
                .setTitle("🎵 Musik Lobby · Album BEYOND HUMAN (faxjri)")
                .setSingleChoiceItems(TRACK_LABELS, currentTrackIndex, (dialog, which) -> {
                    currentTrackIndex = which;
                    SessionManager.setMusicTrack(this, which);
                    SessionManager.setMusicEnabled(this, true);
                    initLobbyMusic();
                    if (lobbyPlayer != null) {
                        try {
                            lobbyPlayer.start();
                        } catch (Exception ignored) {
                        }
                    }
                    updateMusicButtonUi();
                })
                .setPositiveButton(enabled ? "Matikan Musik" : "Nyalakan Musik", (dialog, which) -> {
                    boolean nextState = !enabled;
                    SessionManager.setMusicEnabled(this, nextState);
                    if (nextState) {
                        if (lobbyPlayer == null) initLobbyMusic();
                        if (lobbyPlayer != null && !lobbyPlayer.isPlaying()) {
                            try {
                                lobbyPlayer.start();
                            } catch (Exception ignored) {
                            }
                        }
                    } else if (lobbyPlayer != null && lobbyPlayer.isPlaying()) {
                        try {
                            lobbyPlayer.pause();
                        } catch (Exception ignored) {
                        }
                    }
                    updateMusicButtonUi();
                })
                .setNegativeButton("Tutup", null)
                .show();
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateMusicButtonUi();
        if (SessionManager.isMusicEnabled(this) && lobbyPlayer != null && !lobbyPlayer.isPlaying()) {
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
        releaseLobbyPlayer();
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
