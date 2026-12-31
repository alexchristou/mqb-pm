package com.mqbcoding.stats;

import android.content.Context;
import android.graphics.Typeface;

import androidx.annotation.NonNull;
import androidx.annotation.StyleRes;

/** Turns the stored theme and font names into the resources the car screens use. */
final class CarLook {
    private CarLook() {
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
