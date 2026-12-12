package com.fight.app.ui.auth;

import android.app.DatePickerDialog;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.Base64;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.AppCompatImageButton;
import androidx.appcompat.widget.AppCompatImageView;
import androidx.core.content.ContextCompat;

import com.fight.app.MainActivity;
import com.fight.app.R;
import com.fight.app.data.SessionManager;
import com.fight.app.data.api.ApiCallback;
import com.fight.app.data.api.AuthApi;
import com.fight.app.data.model.Fighter;
import com.fight.app.data.model.UpdateProfileRequest;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.checkbox.MaterialCheckBox;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textview.MaterialTextView;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/**
 * 2-Step Interactive Fighter Profile Setup based on Figma (3:207 and 3:279).
 * - Step 1: Identitas Fighter (Name, Nickname, Birthdate/Age, Weight/Height, Auto Weight Class, City, Photo).
 * - Step 2: Gaya Bertarung (Martial arts disciplines, Experience, Stance, W-L-D Record, Gym, Coach, Bio).
 */
public class ProfileSetupActivity extends AppCompatActivity {

    private static final String CITY_PLACEHOLDER = "Pilih kota domisili…";

    // Header & Navigation
    private AppCompatImageButton btnBack;
    private AppCompatImageButton btnMore;
    private MaterialTextView tvStepEyebrow;
    private MaterialTextView tvStepTitle;
    private View viewProgressBar;

    // Containers
    private LinearLayout layoutStep1;
    private LinearLayout layoutStep2;

    // Step 1 Views
    private FrameLayout flPhotoPlaceholder;
    private AppCompatImageView ivPhotoPreview;
    private AppCompatImageView ivDefaultCamera;
    private MaterialButton btnUploadPhoto;
    private TextInputEditText etFullName;
    private TextInputEditText etNickname;
    private TextInputEditText etPhone;
    private FrameLayout btnPickBirthDate;
    private MaterialTextView tvBirthDate;
    private MaterialTextView tvAge;
    private TextInputEditText etHeight;
    private TextInputEditText etWeight;
    private MaterialTextView tvWeightClass;
    private Spinner spCity;
    private MaterialButton btnNextStep;

    // Step 2 Views
    private ChipGroup cgMartialArts;
    private Spinner spExperience;
    private Spinner spStance;
    private TextInputEditText etWins;
    private TextInputEditText etLosses;
    private TextInputEditText etDraws;
    private TextInputEditText etGym;
    private TextInputEditText etBio;
    private Spinner spPayoutMethod;
    private TextInputEditText etPayoutAccount;
    private MaterialCheckBox cbAgreement;
    private MaterialButton btnSaveProfile;

    // State
    private int currentStep = 1;
    private final Calendar birthCalendar = Calendar.getInstance();
    private final List<String> cityOptions = new ArrayList<>();
    private ActivityResultLauncher<String> imagePickerLauncher;
    private ActivityResultLauncher<String> ktpPickerLauncher;
    private FrameLayout flKtpPlaceholder;
    private AppCompatImageView ivKtpPreview;
    private AppCompatImageView ivKtpDefault;
    private MaterialButton btnUploadKtp;
    private MaterialTextView tvKtpStatus;
    private String selectedProfilePhotoDataUrl;
    private String selectedKtpDataUrl;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_profile_setup);

        initViews();
        setupPhotoPicker();
        setupStep1();
        setupStep2();
        prefillExistingProfile();

        showStep(1);
    }

    private void initViews() {
        btnBack = findViewById(R.id.btnBack);
        btnMore = findViewById(R.id.btnMore);
        tvStepEyebrow = findViewById(R.id.tvStepEyebrow);
        tvStepTitle = findViewById(R.id.tvStepTitle);
        viewProgressBar = findViewById(R.id.viewProgressBar);

        layoutStep1 = findViewById(R.id.layoutStep1);
        layoutStep2 = findViewById(R.id.layoutStep2);

        // Step 1
        flPhotoPlaceholder = findViewById(R.id.flPhotoPlaceholder);
        ivPhotoPreview = findViewById(R.id.ivPhotoPreview);
        ivDefaultCamera = findViewById(R.id.ivDefaultCamera);
        btnUploadPhoto = findViewById(R.id.btnUploadPhoto);
        flKtpPlaceholder = findViewById(R.id.flKtpPlaceholder);
        ivKtpPreview = findViewById(R.id.ivKtpPreview);
        ivKtpDefault = findViewById(R.id.ivKtpDefault);
        btnUploadKtp = findViewById(R.id.btnUploadKtp);
        tvKtpStatus = findViewById(R.id.tvKtpStatus);
        etFullName = findViewById(R.id.etFullName);
        etNickname = findViewById(R.id.etNickname);
        etPhone = findViewById(R.id.etPhone);
        btnPickBirthDate = findViewById(R.id.btnPickBirthDate);
        tvBirthDate = findViewById(R.id.tvBirthDate);
        tvAge = findViewById(R.id.tvAge);
        etHeight = findViewById(R.id.etHeight);
        etWeight = findViewById(R.id.etWeight);
        tvWeightClass = findViewById(R.id.tvWeightClass);
        spCity = findViewById(R.id.spCity);
        btnNextStep = findViewById(R.id.btnNextStep);

        // Step 2
        cgMartialArts = findViewById(R.id.cgMartialArts);
        spExperience = findViewById(R.id.spExperience);
        spStance = findViewById(R.id.spStance);
        etWins = findViewById(R.id.etWins);
        etLosses = findViewById(R.id.etLosses);
        etDraws = findViewById(R.id.etDraws);
        etGym = findViewById(R.id.etGym);
        etBio = findViewById(R.id.etBio);
        spPayoutMethod = findViewById(R.id.spPayoutMethod);
        etPayoutAccount = findViewById(R.id.etPayoutAccount);
        cbAgreement = findViewById(R.id.cbAgreement);

        if (spPayoutMethod != null) {
            String[] methods = {"DANA", "GoPay", "OVO", "BCA", "BNI", "BRI", "Mandiri"};
            android.widget.ArrayAdapter<String> payoutAdapter = new android.widget.ArrayAdapter<>(
                    this, R.layout.item_spinner_dark, methods);
            payoutAdapter.setDropDownViewResource(R.layout.item_spinner_dark);
            spPayoutMethod.setPopupBackgroundResource(R.color.bp_surface);
            spPayoutMethod.setAdapter(payoutAdapter);
        }
        btnSaveProfile = findViewById(R.id.btnSaveProfile);

        btnBack.setOnClickListener(v -> handleBack());
        btnMore.setOnClickListener(v ->
                Toast.makeText(this, "Baku Picah Profile Setup v1.0", Toast.LENGTH_SHORT).show()
        );
    }

    private void setupPhotoPicker() {
        imagePickerLauncher = registerForActivityResult(
                new ActivityResultContracts.GetContent(),
                (Uri uri) -> {
                    if (uri != null) {
                        ivPhotoPreview.setImageURI(uri);
                        ivPhotoPreview.setVisibility(View.VISIBLE);
                        ivDefaultCamera.setVisibility(View.GONE);
                        selectedProfilePhotoDataUrl = encodeUriAsDataUrl(uri);
                    }
                }
        );

        ktpPickerLauncher = registerForActivityResult(
                new ActivityResultContracts.GetContent(),
                (Uri uri) -> {
                    if (uri != null) {
                        if (tvKtpStatus != null) {
                            tvKtpStatus.setText("Memindai & memverifikasi KTP...");
                            tvKtpStatus.setTextColor(ContextCompat.getColor(this, R.color.bp_login_muted));
                        }
                        if (btnUploadKtp != null) btnUploadKtp.setEnabled(false);

                        KtpOcrValidator.validate(this, uri, new KtpOcrValidator.Callback() {
                            @Override
                            public void onValid(String summary) {
                                if (isFinishing()) return;
                                if (btnUploadKtp != null) btnUploadKtp.setEnabled(true);
                                if (ivKtpPreview != null) {
                                    ivKtpPreview.setImageURI(uri);
                                    ivKtpPreview.setVisibility(View.VISIBLE);
                                }
                                if (ivKtpDefault != null) ivKtpDefault.setVisibility(View.GONE);
                                if (tvKtpStatus != null) {
                                    tvKtpStatus.setText("✓ " + summary);
                                    tvKtpStatus.setTextColor(android.graphics.Color.parseColor("#B8D8BC"));
                                }
                                selectedKtpDataUrl = encodeUriAsDataUrl(uri);
                            }

                            @Override
                            public void onInvalid(String reason) {
                                if (isFinishing()) return;
                                if (btnUploadKtp != null) btnUploadKtp.setEnabled(true);
                                selectedKtpDataUrl = null;
                                if (ivKtpPreview != null) ivKtpPreview.setVisibility(View.GONE);
                                if (ivKtpDefault != null) ivKtpDefault.setVisibility(View.VISIBLE);
                                if (tvKtpStatus != null) {
                                    tvKtpStatus.setText(reason);
                                    tvKtpStatus.setTextColor(ContextCompat.getColor(ProfileSetupActivity.this, R.color.bp_login_accent));
                                }
                                Toast.makeText(ProfileSetupActivity.this, reason, Toast.LENGTH_LONG).show();
                            }
                        });
                    }
                }
        );

        View.OnClickListener pickPhoto = v -> imagePickerLauncher.launch("image/*");
        btnUploadPhoto.setOnClickListener(pickPhoto);
        flPhotoPlaceholder.setOnClickListener(pickPhoto);

        View.OnClickListener pickKtp = v -> ktpPickerLauncher.launch("image/*");
        if (btnUploadKtp != null) btnUploadKtp.setOnClickListener(pickKtp);
        if (flKtpPlaceholder != null) flKtpPlaceholder.setOnClickListener(pickKtp);
    }

    private String encodeUriAsDataUrl(Uri uri) {
        try (InputStream is = getContentResolver().openInputStream(uri)) {
            if (is == null) return null;
            Bitmap raw = BitmapFactory.decodeStream(is);
            if (raw == null) return null;
            int maxDim = 512;
            int w = raw.getWidth();
            int h = raw.getHeight();
            Bitmap scaled = raw;
            if (w > maxDim || h > maxDim) {
                float scale = Math.min((float) maxDim / w, (float) maxDim / h);
                scaled = Bitmap.createScaledBitmap(raw, Math.round(w * scale), Math.round(h * scale), true);
            }
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            scaled.compress(Bitmap.CompressFormat.JPEG, 60, baos);
            return "data:image/jpeg;base64," + Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP);
        } catch (Exception e) {
            return null;
        }
    }

    private void setupStep1() {
        // Pre-fill name from session if available
        String savedName = SessionManager.getFullName(this);
        if (!TextUtils.isEmpty(savedName)) {
            etFullName.setText(savedName);
        }

        // Default birth date setup (20 years ago)
        birthCalendar.add(Calendar.YEAR, -22);
        updateBirthDateDisplay();

        btnPickBirthDate.setOnClickListener(v -> showDatePicker());

        // Real-time weight class calculation
        etWeight.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                calculateAndShowWeightClass(s.toString().trim());
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        // City Spinner
        cityOptions.clear();
        cityOptions.add(CITY_PLACEHOLDER);
        cityOptions.addAll(Arrays.asList(getResources().getStringArray(R.array.bp_cities)));
        ArrayAdapter<String> cityAdapter = new ArrayAdapter<>(this, R.layout.item_dropdown_bp, cityOptions);
        cityAdapter.setDropDownViewResource(R.layout.item_dropdown_bp);
        spCity.setAdapter(cityAdapter);

        btnNextStep.setOnClickListener(v -> validateAndProceedToStep2());
    }

    private void setupStep2() {
        // Stance & Experience Spinners
        ArrayAdapter<CharSequence> expAdapter = ArrayAdapter.createFromResource(
                this, R.array.bp_experiences, R.layout.item_dropdown_bp
        );
        expAdapter.setDropDownViewResource(R.layout.item_dropdown_bp);
        spExperience.setAdapter(expAdapter);

        ArrayAdapter<CharSequence> stanceAdapter = ArrayAdapter.createFromResource(
                this, R.array.bp_stances, R.layout.item_dropdown_bp
        );
        stanceAdapter.setDropDownViewResource(R.layout.item_dropdown_bp);
        spStance.setAdapter(stanceAdapter);

        // Pre-select Boxing & MMA by default to guide user
        Chip chipBoxing = findViewById(R.id.chipBoxing);
        if (chipBoxing != null) chipBoxing.setChecked(true);

        btnSaveProfile.setOnClickListener(v -> saveProfile());
    }

    private void prefillExistingProfile() {
        String token = SessionManager.getToken(this);
        if (TextUtils.isEmpty(token)) return;

        AuthApi.me(token, new ApiCallback<Fighter>() {
            @Override
            public void onSuccess(Fighter f) {
                if (isFinishing() || f == null) return;
                if (!TextUtils.isEmpty(f.fullName)) etFullName.setText(f.fullName);
                if (!TextUtils.isEmpty(f.phone) && etPhone != null) etPhone.setText(f.phone);
                if (f.heightCm != null && f.heightCm > 0) {
                    etHeight.setText(String.format(Locale.US, "%.0f", f.heightCm));
                }
                if (f.weightKg != null && f.weightKg > 0) {
                    etWeight.setText(String.format(Locale.US, "%.1f", f.weightKg));
                }
                if (!TextUtils.isEmpty(f.city)) {
                    for (int i = 0; i < cityOptions.size(); i++) {
                        if (cityOptions.get(i).equalsIgnoreCase(f.city)) {
                            spCity.setSelection(i);
                            break;
                        }
                    }
                }
                if (f.martialArts != null && !f.martialArts.isEmpty()) {
                    for (int i = 0; i < cgMartialArts.getChildCount(); i++) {
                        View child = cgMartialArts.getChildAt(i);
                        if (child instanceof Chip) {
                            Chip chip = (Chip) child;
                            boolean match = false;
                            for (String ma : f.martialArts) {
                                if (chip.getText().toString().equalsIgnoreCase(ma)) {
                                    match = true;
                                    break;
                                }
                            }
                            chip.setChecked(match);
                        }
                    }
                }
                if (!TextUtils.isEmpty(f.nickname) && etNickname != null) {
                    etNickname.setText(f.nickname);
                }
                if (!TextUtils.isEmpty(f.gym) && etGym != null) {
                    etGym.setText(f.gym);
                }
                if (!TextUtils.isEmpty(f.bio) && etBio != null) {
                    etBio.setText(f.bio);
                }
                etWins.setText(String.valueOf(f.wins));
                etLosses.setText(String.valueOf(f.losses));
                etDraws.setText(String.valueOf(f.draws));

                if (!TextUtils.isEmpty(f.payoutMethod) && spPayoutMethod != null && spPayoutMethod.getAdapter() != null) {
                    for (int i = 0; i < spPayoutMethod.getAdapter().getCount(); i++) {
                        if (spPayoutMethod.getAdapter().getItem(i).toString().equalsIgnoreCase(f.payoutMethod)) {
                            spPayoutMethod.setSelection(i);
                            break;
                        }
                    }
                }
                if (!TextUtils.isEmpty(f.payoutAccount) && etPayoutAccount != null) {
                    etPayoutAccount.setText(f.payoutAccount);
                }
                if (!TextUtils.isEmpty(f.profilePhotoUrl)) {
                    selectedProfilePhotoDataUrl = f.profilePhotoUrl;
                    try {
                        String b64 = f.profilePhotoUrl;
                        int idx = b64.indexOf(',');
                        if (idx >= 0) b64 = b64.substring(idx + 1);
                        byte[] bytes = Base64.decode(b64, Base64.DEFAULT);
                        Bitmap bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
                        if (bmp != null) {
                            ivPhotoPreview.setImageBitmap(bmp);
                            ivPhotoPreview.setVisibility(View.VISIBLE);
                            ivDefaultCamera.setVisibility(View.GONE);
                        }
                    } catch (Exception ignored) {
                    }
                }
                if (!TextUtils.isEmpty(f.ktpImageUrl)) {
                    selectedKtpDataUrl = f.ktpImageUrl;
                    try {
                        String b64 = f.ktpImageUrl;
                        int idx = b64.indexOf(',');
                        if (idx >= 0) b64 = b64.substring(idx + 1);
                        byte[] bytes = Base64.decode(b64, Base64.DEFAULT);
                        Bitmap bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
                        if (bmp != null) {
                            if (ivKtpPreview != null) {
                                ivKtpPreview.setImageBitmap(bmp);
                                ivKtpPreview.setVisibility(View.VISIBLE);
                            }
                            if (ivKtpDefault != null) ivKtpDefault.setVisibility(View.GONE);
                            if (tvKtpStatus != null) tvKtpStatus.setText("Foto KTP sudah terunggah (privat untuk admin).");
                        }
                    } catch (Exception ignored) {
                    }
                }
            }

            @Override
            public void onError(String message) {
                // Keep defaults if network fails
            }
        });
    }

    private void showDatePicker() {
        DatePickerDialog dialog = new DatePickerDialog(
                this,
                (view, year, month, dayOfMonth) -> {
                    birthCalendar.set(Calendar.YEAR, year);
                    birthCalendar.set(Calendar.MONTH, month);
                    birthCalendar.set(Calendar.DAY_OF_MONTH, dayOfMonth);
                    updateBirthDateDisplay();
                },
                birthCalendar.get(Calendar.YEAR),
                birthCalendar.get(Calendar.MONTH),
                birthCalendar.get(Calendar.DAY_OF_MONTH)
        );
        dialog.show();
    }

    private void updateBirthDateDisplay() {
        SimpleDateFormat sdf = new SimpleDateFormat("dd MMMM yyyy", new Locale("id", "ID"));
        tvBirthDate.setText(sdf.format(birthCalendar.getTime()));

        // Calculate age
        Calendar today = Calendar.getInstance();
        int age = today.get(Calendar.YEAR) - birthCalendar.get(Calendar.YEAR);
        if (today.get(Calendar.DAY_OF_YEAR) < birthCalendar.get(Calendar.DAY_OF_YEAR)) {
            age--;
        }
        if (age < 0) age = 0;
        tvAge.setText(age + " tahun");
    }

    private void calculateAndShowWeightClass(String weightStr) {
        if (TextUtils.isEmpty(weightStr)) {
            tvWeightClass.setText("Masukkan berat badan untuk estimasi kelas");
            tvWeightClass.setTextColor(ContextCompat.getColor(this, R.color.bp_login_muted));
            return;
        }

        try {
            double weight = Double.parseDouble(weightStr);
            String className;
            String targetDesc;

            if (weight <= 56.7) {
                className = "Flyweight";
                targetDesc = "≤ 56.7 kg";
            } else if (weight <= 61.2) {
                className = "Bantamweight";
                targetDesc = "≤ 61.2 kg";
            } else if (weight <= 65.8) {
                className = "Featherweight";
                targetDesc = "≤ 65.8 kg";
            } else if (weight <= 70.3) {
                className = "Lightweight";
                targetDesc = "≤ 70.3 kg";
            } else if (weight <= 77.1) {
                className = "Welterweight";
                targetDesc = "≤ 77.1 kg";
            } else if (weight <= 83.9) {
                className = "Middleweight";
                targetDesc = "≤ 83.9 kg";
            } else if (weight <= 92.9) {
                className = "Light Heavyweight";
                targetDesc = "≤ 92.9 kg";
            } else {
                className = "Heavyweight";
                targetDesc = "> 92.9 kg (Open Weight)";
            }

            tvWeightClass.setText(className + " · target " + targetDesc);
            tvWeightClass.setTextColor(ContextCompat.getColor(this, R.color.bp_login_text));
        } catch (NumberFormatException e) {
            tvWeightClass.setText("Format berat badan tidak valid");
            tvWeightClass.setTextColor(ContextCompat.getColor(this, R.color.bp_login_accent));
        }
    }

    private void validateAndProceedToStep2() {
        if (TextUtils.isEmpty(selectedKtpDataUrl)) {
            Toast.makeText(this, "Unggah foto KTP terlebih dahulu untuk verifikasi identitas", Toast.LENGTH_SHORT).show();
            return;
        }
        String fullName = text(etFullName);
        String phone = text(etPhone);
        String heightStr = text(etHeight);
        String weightStr = text(etWeight);

        if (TextUtils.isEmpty(fullName)) {
            etFullName.setError("Nama lengkap harus diisi");
            etFullName.requestFocus();
            return;
        }

        if (TextUtils.isEmpty(phone) || phone.length() < 9) {
            if (etPhone != null) {
                etPhone.setError("No. HP / WhatsApp wajib diisi (minimal 9 digit)");
                etPhone.requestFocus();
            }
            return;
        }

        if (TextUtils.isEmpty(heightStr) || parseDouble(heightStr) == null || parseDouble(heightStr) <= 0) {
            etHeight.setError("Tinggi badan valid harus diisi");
            etHeight.requestFocus();
            return;
        }

        if (TextUtils.isEmpty(weightStr) || parseDouble(weightStr) == null || parseDouble(weightStr) <= 0) {
            etWeight.setError("Berat badan valid harus diisi");
            etWeight.requestFocus();
            return;
        }

        if (spCity.getSelectedItemPosition() <= 0) {
            Toast.makeText(this, "Silakan pilih kota domisili", Toast.LENGTH_SHORT).show();
            spCity.performClick();
            return;
        }

        showStep(2);
    }

    private void showStep(int step) {
        currentStep = step;
        ViewGroup.LayoutParams params = viewProgressBar.getLayoutParams();

        if (step == 1) {
            layoutStep1.setVisibility(View.VISIBLE);
            layoutStep2.setVisibility(View.GONE);
            tvStepEyebrow.setText(R.string.setup_step1_eyebrow);
            tvStepTitle.setText(R.string.setup_step1_title);

            // 50% width
            int halfWidth = getResources().getDisplayMetrics().widthPixels / 2;
            params.width = halfWidth;
            viewProgressBar.setLayoutParams(params);
        } else {
            layoutStep1.setVisibility(View.GONE);
            layoutStep2.setVisibility(View.VISIBLE);
            tvStepEyebrow.setText(R.string.setup_step2_eyebrow);
            tvStepTitle.setText(R.string.setup_step2_title);

            // 100% width
            params.width = ViewGroup.LayoutParams.MATCH_PARENT;
            viewProgressBar.setLayoutParams(params);
        }
    }

    private void handleBack() {
        if (currentStep == 2) {
            showStep(1);
        } else if (getIntent().getBooleanExtra("is_edit", false)) {
            finish();
        } else {
            Toast.makeText(this, "Lengkapi profil terlebih dahulu untuk masuk ke aplikasi", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public void onBackPressed() {
        if (currentStep == 2) {
            showStep(1);
        } else if (getIntent().getBooleanExtra("is_edit", false)) {
            super.onBackPressed();
        } else {
            Toast.makeText(this, "Lengkapi profil terlebih dahulu untuk masuk ke aplikasi", Toast.LENGTH_SHORT).show();
        }
    }

    private void saveProfile() {
        if (!cbAgreement.isChecked()) {
            Toast.makeText(this, "Kamu harus menyetujui aturan sportivitas untuk melanjutkan", Toast.LENGTH_SHORT).show();
            return;
        }

        List<String> selectedMartialArts = new ArrayList<>();
        for (int i = 0; i < cgMartialArts.getChildCount(); i++) {
            View child = cgMartialArts.getChildAt(i);
            if (child instanceof Chip) {
                Chip chip = (Chip) child;
                if (chip.isChecked()) {
                    selectedMartialArts.add(chip.getText().toString());
                }
            }
        }

        if (selectedMartialArts.isEmpty()) {
            Toast.makeText(this, "Pilih minimal 1 disiplin bela diri", Toast.LENGTH_SHORT).show();
            return;
        }

        String payoutAccountVal = etPayoutAccount != null ? text(etPayoutAccount) : "";
        if (TextUtils.isEmpty(payoutAccountVal)) {
            if (etPayoutAccount != null) {
                etPayoutAccount.setError("Nomor rekening atau e-wallet wajib diisi untuk pengembalian deposit");
                etPayoutAccount.requestFocus();
            }
            return;
        }

        String token = SessionManager.getToken(this);
        if (token == null || token.isEmpty()) {
            // Jika masuk sebagai tamu / tidak ada sesi login, langsung ke halaman utama
            goToMain();
            return;
        }

        String fullName = text(etFullName);
        String city = spCity.getSelectedItem().toString();
        Double weight = parseDouble(text(etWeight));
        Double height = parseDouble(text(etHeight));

        int wins = parseInt(text(etWins));
        int losses = parseInt(text(etLosses));
        int draws = parseInt(text(etDraws));

        String payoutMethod = (spPayoutMethod != null && spPayoutMethod.getSelectedItem() != null)
                ? spPayoutMethod.getSelectedItem().toString() : "DANA";
        String payoutAccount = etPayoutAccount != null ? text(etPayoutAccount) : "";
        if (!TextUtils.isEmpty(payoutAccount)) {
            SessionManager.savePayout(this, payoutMethod, payoutAccount);
        }

        String phone = etPhone != null ? text(etPhone) : "";
        String nickname = etNickname != null ? text(etNickname) : "";
        String gym = etGym != null ? text(etGym) : "";
        String bio = etBio != null ? text(etBio) : "";
        UpdateProfileRequest body = new UpdateProfileRequest(
                fullName,
                city,
                weight,
                height,
                selectedMartialArts,
                null,
                null,
                null,
                payoutMethod,
                TextUtils.isEmpty(payoutAccount) ? null : payoutAccount,
                selectedKtpDataUrl,
                TextUtils.isEmpty(phone) ? null : phone,
                TextUtils.isEmpty(nickname) ? null : nickname,
                TextUtils.isEmpty(gym) ? null : gym,
                TextUtils.isEmpty(bio) ? null : bio,
                selectedProfilePhotoDataUrl
        );

        setLoading(true);
        AuthApi.updateProfile(token, body, new ApiCallback<Fighter>() {
            @Override
            public void onSuccess(Fighter data) {
                setLoading(false);
                if (data != null) {
                    SessionManager.save(
                            ProfileSetupActivity.this,
                            token,
                            data.id,
                            data.username,
                            data.displayName()
                    );
                }
                Toast.makeText(ProfileSetupActivity.this, "Profil petarung berhasil disimpan!", Toast.LENGTH_SHORT).show();
                if (getIntent().getBooleanExtra("is_edit", false)) {
                    finish();
                } else {
                    goToMain();
                }
            }

            @Override
            public void onError(String message) {
                setLoading(false);
                Toast.makeText(ProfileSetupActivity.this, "Gagal menyimpan: " + message, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void setLoading(boolean loading) {
        btnSaveProfile.setEnabled(!loading);
        btnSaveProfile.setText(loading ? "Menyimpan data..." : getString(R.string.setup_save_action));
    }

    private void goToMain() {
        Intent intent = new Intent(this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(intent);
        finish();
    }

    private static String text(TextInputEditText et) {
        return et.getText() == null ? "" : et.getText().toString().trim();
    }

    private static Double parseDouble(String raw) {
        if (TextUtils.isEmpty(raw)) return null;
        try {
            return Double.parseDouble(raw.replace(',', '.'));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static int parseInt(String raw) {
        if (TextUtils.isEmpty(raw)) return 0;
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
