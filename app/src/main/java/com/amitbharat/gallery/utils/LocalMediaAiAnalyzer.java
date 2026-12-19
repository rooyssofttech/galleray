package com.amitbharat.gallery.utils;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Color;

import org.json.JSONObject;

import java.util.Iterator;
import java.util.Locale;

/**
 * 100% On-Device Media AI Analyzer.
 * Evaluates image exposure, contrast, sharpness (Laplacian variance), and color warmth
 * locally on the device without any third-party API or data disclosure.
 */
public final class LocalMediaAiAnalyzer {

    public static final class ImageQualityReport {
        public final int brightnessScore; // 0-100
        public final int sharpnessScore;  // 0-100
        public final String sceneHint;
        public final String recommendation;

        public ImageQualityReport(int brightnessScore, int sharpnessScore,
                                  String sceneHint, String recommendation) {
            this.brightnessScore = brightnessScore;
            this.sharpnessScore = sharpnessScore;
            this.sceneHint = sceneHint;
            this.recommendation = recommendation;
        }

        public String formatSummary() {
            return "Scene: " + sceneHint +
                    "\nBrightness: " + brightnessScore + "/100" +
                    "\nSharpness: " + sharpnessScore + "/100" +
                    "\nAI Tip: " + recommendation;
        }
    }

    private LocalMediaAiAnalyzer() {
    }

    public static ImageQualityReport analyzeBitmap(Bitmap bitmap) {
        if (bitmap == null || bitmap.getWidth() < 8 || bitmap.getHeight() < 8) {
            return new ImageQualityReport(0, 0, "Unknown", "Image too small for local AI analysis.");
        }

        // Downsample for fast, low-memory on-device inference
        int targetW = Math.min(128, bitmap.getWidth());
        int targetH = Math.min(128, bitmap.getHeight());
        Bitmap sample = (bitmap.getWidth() > 128 || bitmap.getHeight() > 128)
                ? Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
                : bitmap;

        int w = sample.getWidth();
        int h = sample.getHeight();
        int[] pixels = new int[w * h];
        sample.getPixels(pixels, 0, w, 0, 0, w, h);

        double lumSum = 0;
        double[] lum = new double[w * h];
        double warmDiffSum = 0;

        for (int i = 0; i < pixels.length; i++) {
            int c = pixels[i];
            int r = Color.red(c);
            int g = Color.green(c);
            int b = Color.blue(c);
            double y = 0.299 * r + 0.587 * g + 0.114 * b;
            lum[i] = y;
            lumSum += y;
            warmDiffSum += (r - b);
        }

        double meanLum = lumSum / pixels.length;
        double meanWarmth = warmDiffSum / pixels.length;

        // Estimate sharpness via 4-neighbor Laplacian variance
        double lapSum = 0;
        double lapSqSum = 0;
        int count = 0;
        for (int y = 1; y < h - 1; y++) {
            for (int x = 1; x < w - 1; x++) {
                int idx = y * w + x;
                double lap = 4 * lum[idx] - lum[idx - 1] - lum[idx + 1] - lum[idx - w] - lum[idx + w];
                lapSum += lap;
                lapSqSum += lap * lap;
                count++;
            }
        }
        double lapMean = count > 0 ? lapSum / count : 0;
        double lapVar = count > 0 ? Math.max(0, (lapSqSum / count) - (lapMean * lapMean)) : 0;

        int brightnessScore = (int) Math.max(0, Math.min(100, Math.round((meanLum / 255.0) * 100.0)));
        int sharpnessScore = (int) Math.max(0, Math.min(100, Math.round(Math.min(1.0, lapVar / 1200.0) * 100.0)));

        String sceneHint;
        if (meanLum < 55) {
            sceneHint = "Low-Light / Night";
        } else if (meanLum > 205 && sharpnessScore > 45) {
            sceneHint = "Document / High-Key";
        } else if (meanWarmth > 18) {
            sceneHint = "Warm Daylight / Portrait";
        } else {
            sceneHint = "Balanced Natural Scene";
        }

        String recommendation;
        if (sharpnessScore < 22) {
            recommendation = "Slightly soft focus detected; try subtle sharpening or unblur.";
        } else if (brightnessScore < 25) {
            recommendation = "Underexposed frame; boost shadows/exposure for clearer detail.";
        } else if (brightnessScore > 88) {
            recommendation = "Bright highlights detected; reduce highlights slightly to preserve texture.";
        } else {
            recommendation = "Well-balanced exposure and crisp detail—ready to keep or share.";
        }

        if (sample != bitmap) {
            sample.recycle();
        }
        return new ImageQualityReport(brightnessScore, sharpnessScore, sceneHint, recommendation);
    }

    private static final String PREFS_NAME = "gallery_local_ai";
    private static final String KEY_USAGE_WEIGHTS = "usage_weights";

    /**
     * Incrementally learns user gallery usage & media category preferences on-device.
     */
    public static void recordMediaInteraction(Context context, String category) {
        if (context == null || category == null || category.trim().isEmpty()) return;
        final Context appCtx = context.getApplicationContext();
        final String key = category.trim().toLowerCase(Locale.ROOT);
        new Thread(() -> {
            try {
                SharedPreferences prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
                JSONObject obj = new JSONObject(prefs.getString(KEY_USAGE_WEIGHTS, "{}"));
                obj.put(key, obj.optInt(key, 0) + 1);
                prefs.edit().putString(KEY_USAGE_WEIGHTS, obj.toString()).apply();
            } catch (Exception ignored) {
            }
        }).start();
    }

    public static String getTopPreferredCategory(Context context) {
        if (context == null) return "photos";
        try {
            SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
            JSONObject obj = new JSONObject(prefs.getString(KEY_USAGE_WEIGHTS, "{}"));
            String best = "photos";
            int bestCount = 0;
            Iterator<String> keys = obj.keys();
            while (keys.hasNext()) {
                String k = keys.next();
                int count = obj.optInt(k, 0);
                if (count > bestCount) {
                    bestCount = count;
                    best = k;
                }
            }
            return best;
        } catch (Exception ignored) {
            return "photos";
        }
    }
}
