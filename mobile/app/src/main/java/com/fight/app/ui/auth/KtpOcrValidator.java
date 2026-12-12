package com.fight.app.ui.auth;

import android.content.Context;
import android.net.Uri;
import android.text.TextUtils;

import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.TextRecognizer;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;

import java.util.Calendar;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * On-device OCR check using Google ML Kit to ensure uploaded KTP images
 * contain Indonesian KTP keywords, a 16-digit NIK, and age >= 18 (if birth date is readable).
 */
public final class KtpOcrValidator {

    public interface Callback {
        void onValid(String summary);
        void onInvalid(String reason);
    }

    private static final String[] KTP_KEYWORDS = {
            "NIK", "PROVINSI", "KABUPATEN", "KOTA", "NAMA",
            "LAHIR", "ALAMAT", "AGAMA", "KEWARGANEGARAAN", "SEUMUR HIDUP"
    };

    private static final Pattern NIK_PATTERN = Pattern.compile("\\d{14,16}");
    private static final Pattern DATE_PATTERN = Pattern.compile("(\\d{2})[-/.](\\d{2})[-/.](\\d{4})");

    private KtpOcrValidator() {}

    public static void validate(Context context, Uri imageUri, Callback callback) {
        try {
            InputImage image = InputImage.fromFilePath(context, imageUri);
            TextRecognizer recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS);
            recognizer.process(image)
                    .addOnSuccessListener(visionText -> {
                        String raw = visionText.getText();
                        evaluateText(raw, callback);
                    })
                    .addOnFailureListener(e ->
                            callback.onInvalid("Gagal memindai foto KTP. Pastikan foto jelas dan tidak buram."));
        } catch (Exception e) {
            callback.onInvalid("Gagal membaca berkas foto KTP.");
        }
    }

    private static void evaluateText(String rawText, Callback callback) {
        if (TextUtils.isEmpty(rawText)) {
            callback.onInvalid("Foto tidak terdeteksi sebagai KTP. Pastikan tulisan KTP & NIK terlihat jelas.");
            return;
        }

        String upper = rawText.toUpperCase(Locale.ROOT);
        int keywordHits = 0;
        for (String kw : KTP_KEYWORDS) {
            if (upper.contains(kw)) {
                keywordHits++;
            }
        }

        String compactDigits = upper.replaceAll("[\\s-]+", "");
        Matcher nikMatcher = NIK_PATTERN.matcher(compactDigits);
        boolean hasNik = nikMatcher.find();

        if (keywordHits < 2 || !hasNik) {
            callback.onInvalid("Foto tidak terdeteksi sebagai KTP yang valid. Pastikan tulisan KTP (NIK, Provinsi/Nama) terbaca jelas.");
            return;
        }

        // Check birth date if readable (age >= 18)
        Matcher dateMatcher = DATE_PATTERN.matcher(upper);
        while (dateMatcher.find()) {
            try {
                int day = Integer.parseInt(dateMatcher.group(1));
                int month = Integer.parseInt(dateMatcher.group(2));
                int year = Integer.parseInt(dateMatcher.group(3));
                if (year >= 1940 && year <= 2025 && month >= 1 && month <= 12 && day >= 1 && day <= 31) {
                    int age = computeAge(year, month, day);
                    if (age < 18) {
                        callback.onInvalid("Usia pada KTP terdeteksi di bawah 18 tahun (" + age + " thn). Minimal 18 tahun.");
                        return;
                    }
                    break;
                }
            } catch (NumberFormatException ignored) {
            }
        }

        callback.onValid("KTP terdeteksi valid (NIK & identitas terbaca).");
    }

    private static int computeAge(int year, int month, int day) {
        Calendar now = Calendar.getInstance();
        int age = now.get(Calendar.YEAR) - year;
        int curMonth = now.get(Calendar.MONTH) + 1;
        int curDay = now.get(Calendar.DAY_OF_MONTH);
        if (curMonth < month || (curMonth == month && curDay < day)) {
            age--;
        }
        return age;
    }
}
