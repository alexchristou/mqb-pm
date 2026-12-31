package com.mqbcoding.stats;

import android.content.Context;
import android.content.res.Configuration;
import android.content.res.TypedArray;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;

import androidx.annotation.AttrRes;
import androidx.annotation.NonNull;
import androidx.annotation.StyleRes;
import androidx.preference.PreferenceManager;

import android.util.TypedValue;
import android.view.View;

import java.util.Arrays;
import java.util.List;

/** Turns the stored theme and font names into the resources the car screens use. */
final class CarLook {
    static final int LINE_END = 36;
    static final String PREF_LIGHT = "carLight";
    private static final List<String> WITHOUT_LINE = Arrays.asList("background_incar_aa",
            "background_incar_beetle", "background_incar_test", "background_incar_vw_gtd");

    /** The same grounds as in live-car.html. */
    static final int NIGHT_GROUND = 0xFF07090B;
    static final int DAY_GROUND = 0xFFE3E7EA;
    /** The only picture that is light itself. */
    private static final String LIGHT_PICTURE = "background_incar_beetle";

    private CarLook() {
    }

    /** Follows Android Auto (or the phone, for its preview), unless the user wants only one of them. */
    static boolean isDay(Context car) {
        switch (PreferenceManager.getDefaultSharedPreferences(car).getString(PREF_LIGHT, "auto")) {
            case "light":
                return true;
            case "dark":
                return false;
            default:
                return systemIsDay(car);
        }
    }

    /** Dark unless it says otherwise, as the app always was. */
    private static boolean systemIsDay(Context car) {
        return (car.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_NO;
    }

    /** Puts the colours for light or dark on top of the theme. */
    static void wear(Context car) {
        car.getTheme().applyStyle(isDay(car) ? R.style.CarDay : R.style.CarNight, true);
    }

    static int colour(Context car, @AttrRes int name) {
        TypedArray a = car.obtainStyledAttributes(new int[]{name});
        int colour = a.getColor(0, 0xFFFFFFFF);
        a.recycle();
        return colour;
    }

    /**
     * The dials are pictures made for the dark. By day they are drawn with light and dark exchanged,
     * and every colour stays the one it is: a black dial with a red needle is a white one with a red needle.
     */
    static void lighten(View dial, boolean day) {
        if (!day) {
            dial.setLayerType(View.LAYER_TYPE_NONE, null);
            return;
        }
        Paint paint = new Paint();
        paint.setColorFilter(dayFilter());
        dial.setLayerType(View.LAYER_TYPE_HARDWARE, paint);
    }

    static ColorMatrixColorFilter dayFilter() {
        float r = 2 * 0.299f, g = 2 * 0.587f, b = 2 * 0.114f;
        return new ColorMatrixColorFilter(new ColorMatrix(new float[]{
                1 - r, -g, -b, 0, 255,
                -r, 1 - g, -b, 0, 255,
                -r, -g, 1 - b, 0, 255,
                0, 0, 0, 1, 0}));
    }

    /** Behind the pages. What is drawn has a light version of its own, a picture gets one like the dials do. */
    static Drawable ground(Context car, @NonNull String name) {
        GroundArt drawn = GroundArt.of(name, isDay(car));
        if (drawn != null) {
            return drawn;
        }
        Drawable picture = background(car, name);
        if (picture != null && lightened(car, name)) {
            picture.setColorFilter(dayFilter());
        }
        return picture;
    }

    static boolean lightened(Context car, String name) {
        return isDay(car) && !name.equals(LIGHT_PICTURE);
    }

    @StyleRes
    static int themeStyle(@NonNull String theme) {
        switch (theme) {
            case "VW GTI":
                return R.style.AppTheme_VolkswagenGTI;
            case "VW R/GTE":
                return R.style.AppTheme_VolkswagenGTE;
            case "VW":
                return R.style.AppTheme_Volkswagen;
            case "VW MIB2":
                return R.style.AppTheme_VolkswagenMIB2;
            case "VW AID":
                return R.style.AppTheme_VolkswagenAID;
            case "Seat Cupra":
                return R.style.AppTheme_SeatCupra;
            case "Cupra Division":
                return R.style.AppTheme_Cupra;
            case "Audi TT":
                return R.style.AppTheme_AudiTT;
            case "Seat":
                return R.style.AppTheme_Seat;
            case "Skoda":
                return R.style.AppTheme_Skoda;
            case "Skoda ONE":
                return R.style.AppTheme_SkodaOneApp;
            case "Skoda vRS":
                return R.style.AppTheme_SkodavRS;
            case "Skoda Virtual Cockpit":
                return R.style.AppTheme_SkodaVC;
            case "Audi":
                return R.style.AppTheme_Audi;
            case "Audi Virtual Cockpit":
                return R.style.AppTheme_AudiVC;
            case "Clubsport":
                return R.style.AppTheme_Clubsport;
            case "Minimalistic":
                return R.style.AppTheme_Minimalistic;
            case "Test":
                return R.style.AppTheme_Testing;
            case "Dark":
                return R.style.AppTheme_Dark;
            case "Mustang GT":
                return R.style.AppTheme_Ford;
            case "BMW":
                return R.style.AppTheme_BMW;
            default:
                return R.style.AppTheme_VolkswagenMIB2;
        }
    }

    /**
     * Most backgrounds have a line drawn 28 pixels from the top, for the title that used to be there.
     * The picture is used from below that line.
     */
    static Drawable background(Context context, @NonNull String name) {
        GroundArt drawn = GroundArt.of(name, false);
        if (drawn != null) {
            return drawn;
        }
        int id = CarUtils.getDrawableId(context, name);
        if (id == 0) {
            // Nothing chosen yet: the one of the theme.
            TypedValue themed = new TypedValue();
            if (!context.getTheme().resolveAttribute(R.attr.themedCarBackground, themed, true)
                    || themed.resourceId == 0) {
                return null;
            }
            id = themed.resourceId;
            name = context.getResources().getResourceEntryName(id);
        }
        if (WITHOUT_LINE.contains(name)) {
            return context.getDrawable(id).mutate();
        }
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inScaled = false;
        Bitmap whole = BitmapFactory.decodeResource(context.getResources(), id, options);
        return new BitmapDrawable(context.getResources(), Bitmap.createBitmap(whole, 0, LINE_END,
                whole.getWidth(), whole.getHeight() - LINE_END));
    }

    static Typeface typeface(Context context, @NonNull String font) {
        return Typeface.createFromAsset(context.getAssets(), fontAsset(font));
    }

    static String fontAsset(@NonNull String font) {
        switch (font) {
            case "seat":
                return "SEAT_MetaStyle_MonoDigit_Regular.ttf";
            case "audi":
                return "AudiTypeDisplayHigh.ttf";
            case "vw":
                return "VWTextCarUI-Regular.ttf";
            case "vw2":
                return "VWThesis_MIB_Regular.ttf";
            case "frutiger":
                return "Frutiger.otf";
            case "vw3":
                return "VW_Digit_Reg.otf";
            case "skoda":
                return "Skoda.ttf";
            case "larabie":
                return "Larabie.ttf";
            case "ford":
                return "UnitedSans.otf";
            default:
                return "digital.ttf";
        }
    }
}
