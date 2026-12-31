package com.mqbcoding.stats;

import android.app.Service;
import android.content.Intent;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.RemoteCallbackList;
import android.os.RemoteException;

import com.github.martoreto.aauto.vex.FieldSchema;
import com.github.martoreto.aauto.vex.ICarStats;
import com.github.martoreto.aauto.vex.ICarStatsListener;

import java.util.HashMap;
import java.util.Map;

/** Sends made-up car data the way the VAG service sends real data. Not in release builds. */
public class TestCarData extends Service {
    /** none, park, left, right, slow, fast, reverse or missing. "-day" is by day, "left-yawRate" leaves out what starts with yawRate, "left~" sends nulls after 6 s, "left^" starts
     * a new connection after 6 s that has only the values of missing. */
    static volatile String scene;

    private final RemoteCallbackList<ICarStatsListener> mListeners = new RemoteCallbackList<>();
    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private int mTick;

    private boolean renewed() {
        return scene != null && scene.endsWith("^") && mTick > 300;
    }

    private Map<String, Object> values() {
        String[] parts = (scene == null ? "none" : scene.replaceAll("[~^]", "")).split("-");
        Map<String, Object> car = values(renewed() ? "missing" : parts[0].replace("0", ""));
        for (int i = 1; i < parts.length; i++) {
            String left = parts[i];
            car.keySet().removeIf(key -> key.startsWith(left));
        }
        // "park0" and "left0": every number is 0, apart from the speed and three of the tyres.
        if (parts[0].endsWith("0")) {
            for (Map.Entry<String, Object> value : car.entrySet()) {
                if (value.getValue() instanceof Float && !value.getKey().equals("vehicleSpeed")
                        && !value.getKey().startsWith("tyrePressures") || value.getKey().endsWith("pressureFrontRight")) {
                    value.setValue(0f);
                }
            }
            car.put("currentGear", "0");
        }
        if (scene != null && scene.endsWith("~") && mTick > 300) {
            for (String key : car.keySet()) {
                car.put(key, null);
            }
        }
        return car;
    }

    private Map<String, Object> values(String now) {
        Map<String, Object> car = new HashMap<>();
        if (now.equals("none")) {
            return car;
        }
        car.put("vehicleSpeed.unit", "kmh");
        car.put("engineSpeed", now.equals("park") ? 0f : 2400f + mTick % 40);
        car.put("vehicleSpeed", now.equals("park") ? 0f : now.equals("reverse") ? 6f : now.equals("slow") ? 5f : now.equals("fast") ? 129f : 42f + mTick % 10 / 10f);
        car.put("wheelAngle", now.equals("left") ? 80f : now.equals("reverse") ? -120f : now.equals("right") ? -80f : 0f);
        if (now.equals("missing")) {
            return car;
        }
        car.put("currentGear", now.equals("left") ? "Gear3" : "0");
        car.put("reverseGear.engaged", now.equals("reverse"));
        car.put("driverIsBraking", now.equals("reverse"));
        car.put("blinkingState", now.equals("left") || now.equals("right") ? now : "off");
        car.put("displayNightDesign", !scene.contains("-day"));
        car.put("lateralAcceleration", now.equals("left") ? 0.42f : now.equals("reverse") ? -0.05f : 0f);
        car.put("longitudinalAcceleration", now.equals("left") ? 1.8f : now.equals("reverse") ? -0.9f : 0f);
        car.put("yawRate", now.equals("left") ? 14.2f : now.equals("reverse") ? 6f : now.equals("right") ? -14.2f : 0f);
        car.put("acceleratorPosition", now.equals("left") ? 0.34f : 0f);
        car.put("coolantTemperature", 89f);
        car.put("oilTemperature", 96f);
        car.put("gearboxOilTemperature", 71f);
        car.put("outsideTemperature", 12.5f);
        car.put("tankLevelPrimary", 0.62f);
        car.put("batteryVoltage", 14.2f);
        car.put("relChargingAirPressure", 0.45f);
        car.put("currentOutputPower", 32f);
        car.put("currentTorque", 118f);
        car.put("currentConsumptionPrimary", 7.4f);
        car.put("currentConsumptionPrimary.unit", "l/100km");
        car.put("shortTermConsumptionPrimary", 6.1f);
        car.put("Nav_Heading", 225f);
        car.put("tyrePressures.pressureFrontLeft", 23f);
        car.put("tyrePressures.pressureFrontRight", 19f);
        car.put("tyrePressures.pressureRearLeft", 22f);
        car.put("tyrePressures.pressureRearRight", 22f);
        car.put("tyreTemperatures.temperatureFrontLeft", 31f);
        car.put("tyreTemperatures.temperatureFrontRight", 34f);
        car.put("tyreTemperatures.temperatureRearLeft", 29f);
        car.put("tyreTemperatures.temperatureRearRight", 30f);
        return car;
    }

    private final Runnable mSend = new Runnable() {
        @Override
        public void run() {
            mTick++;
            Map<String, Object> values = values();
            for (int i = mListeners.beginBroadcast(); i > 0; i--) {
                try {
                    if (scene != null && scene.endsWith("^") && mTick == 301) {
                        mListeners.getBroadcastItem(i - 1).onSchemaChanged();
                    }
                    mListeners.getBroadcastItem(i - 1).onNewMeasurements(System.currentTimeMillis(), values);
                } catch (RemoteException e) {
                    // The list forgets listeners that are gone.
                }
            }
            mListeners.finishBroadcast();
            mHandler.postDelayed(this, 20);
        }
    };

    @Override
    public IBinder onBind(Intent intent) {
        mHandler.post(mSend);
        return new ICarStats.Stub() {
            @Override
            public void registerListener(ICarStatsListener listener) {
                mListeners.register(listener);
            }

            @Override
            public void unregisterListener(ICarStatsListener listener) {
                mListeners.unregister(listener);
            }

            @Override
            public Map<String, Object> getMergedMeasurements() {
                return values();
            }

            @Override
            public boolean needsPermissions() {
                return false;
            }

            @Override
            public void requestPermissions() {
            }

            @Override
            public Map<String, FieldSchema> getSchema() {
                Map<String, FieldSchema> schema = new HashMap<>();
                for (String key : values().keySet()) {
                    schema.put(key, new FieldSchema(FieldSchema.TYPE_FLOAT, key, "", 0, 100, 1));
                }
                return schema;
            }
        };
    }

    @Override
    public void onDestroy() {
        mHandler.removeCallbacks(mSend);
        mListeners.kill();
    }
}
