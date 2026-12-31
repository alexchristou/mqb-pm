package com.mqbcoding.stats;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.HashMap;
import java.util.Map;

/** Units, directions and missing values between the car and the 3D page. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, application = android.app.Application.class)
public class CarPageDataTest {
    private final Map<String, Object> mCar = new HashMap<>();

    private Object shown(String key) {
        return CarPageData.from(mCar).get(key);
    }

    private void is(Object expected, String page, String car, Object value) {
        mCar.put(car, value);
        assertEquals(car + " " + value, expected, shown(page));
    }

    @Test
    @SuppressWarnings("unchecked")
    public void nothingIsMadeUp() {
        for (Map.Entry<String, Object> entry : CarPageData.from(mCar).entrySet()) {
            if (!entry.getKey().equals("tyres")) {
                assertNull(entry.getKey(), entry.getValue());
            }
        }
        Map<String, Map<String, Object>> tyres = (Map<String, Map<String, Object>>) shown("tyres");
        assertEquals(4, tyres.size());
        for (Map<String, Object> tyre : tyres.values()) {
            for (String key : new String[]{"bar", "temp", "low"}) {
                assertTrue(key, tyre.containsKey(key));
                assertNull(key, tyre.get(key));
            }
        }
    }

    @Test
    public void unitsAreThoseOfTheGauges() {
        is(42.3, "speed", "vehicleSpeed", 42.3f);
        is(42.3, "speed", "vehicleSpeed.unit", "kmh");
        mCar.put("vehicleSpeed", 50f);
        is(80.5, "speed", "vehicleSpeed.unit", "mph");
        is(2400.0, "rpm", "engineSpeed", 2400f);
        is(62.0, "fuel", "tankLevelPrimary", 0.62f);
        is(null, "fuel", "tankLevelPrimary", 31f);
        is(14.2, "battery", "batteryVoltage", 14.2f);
        is(0.45, "boost", "relChargingAirPressure", 0.45f);
        is(109.0, "power", "currentOutputPower", 80f);
        is(118.0, "torque", "currentTorque", 118f);
        is(-3.5, "outside", "outsideTemperature", -3.5f);
        is(89.0, "coolant", "coolantTemperature", 89f);
        is(0.0, "oil", "oilTemperature", 0f);
        is(225.0, "heading", "Nav_Heading", 225f);
    }

    @Test
    public void positiveSteeringIsLeft() {
        is(80.0, "steering", "wheelAngle", 80f);
        is(-120.5, "steering", "wheelAngle", -120.5f);
    }

    @Test
    public void onlyKnownWordsAreUsed() {
        is(3, "gear", "currentGear", "Gear3");
        is(0, "gear", "currentGear", "0");
        is(null, "gear", "currentGear", "Gear9");
        is("left", "indicator", "blinkingState", "left");
        is("off", "indicator", "blinkingState", "Off");
        is(null, "indicator", "blinkingState", "something");
        is(true, "reverse", "reverseGear.engaged", true);
        is(1.0, "brake", "driverIsBraking", true);
        is(0.0, "brake", "driverIsBraking", false);
        is(true, "night", "displayNightDesign", true);
        is(null, "night", "displayNightDesign", "yes");
    }

    @Test
    public void consumptionOnlyInLitresPer100Km() {
        is(7.4, "consumption", "currentConsumptionPrimary", 7.4f);
        is(7.4, "consumption", "currentConsumptionPrimary.unit", "l/100km");
        is(null, "consumption", "currentConsumptionPrimary.unit", "l/h");
        is(null, "consumption", "currentConsumptionPrimary.unit", "mpg");
        is(6.1, "trip", "shortTermConsumptionPrimary", 6.1f);
    }

    @Test
    @SuppressWarnings("unchecked")
    public void tyresAreInTenthsOfABar() {
        mCar.put("tyrePressures.pressureRearLeft", 22f);
        mCar.put("tyreTemperatures.temperatureRearLeft", 31f);
        Map<String, Map<String, Object>> tyres = (Map<String, Map<String, Object>>) shown("tyres");
        assertEquals(2.2, tyres.get("RL").get("bar"));
        assertEquals(31.0, tyres.get("RL").get("temp"));
        assertNull(tyres.get("FR").get("bar"));
    }

    @Test
    public void movementComesFromTheCarAndNeverFromOtherValues() {
        mCar.put("vehicleSpeed", 60f);
        mCar.put("wheelAngle", 90f);
        for (String key : new String[]{"lat", "lon", "yaw", "throttle", "brake"}) {
            assertNull(key, shown(key));
        }
        is(0.42, "lat", "lateralAcceleration", 0.42f);
        is(0.5, "lon", "longitudinalAcceleration", 4.903325f);
        is(-0.2, "lon", "longitudinalAcceleration", -1.96133f);
        is(-7.5, "yaw", "yawRate", -7.5f);
        is(0.34, "throttle", "acceleratorPosition", 0.34f);
    }

    @Test
    public void theUnitThatTheCarNamesDecides() {
        mCar.put("lateralAcceleration.unit", "m/s^2");
        is(0.5, "lat", "lateralAcceleration", 4.903325f);
        mCar.put("longitudinalAcceleration.unit", "g");
        is(0.5, "lon", "longitudinalAcceleration", 0.5f);
        mCar.put("yawRate.unit", "rad/s");
        is(57.3, "yaw", "yawRate", 1f);
        mCar.put("yawRate.unit", "deg/s");
        is(1.0, "yaw", "yawRate", 1f);
        mCar.put("acceleratorPosition.unit", "%");
        is(0.34, "throttle", "acceleratorPosition", 34f);
    }

    @Test
    public void zeroIsAValueAndNothingIsNot() {
        String[][] pairs = {{"lat", "lateralAcceleration"}, {"lon", "longitudinalAcceleration"}, {"yaw", "yawRate"},
                {"throttle", "acceleratorPosition"}, {"steering", "wheelAngle"}, {"brake", "brakePressure"},
                {"speed", "vehicleSpeed"}, {"rpm", "engineSpeed"}, {"coolant", "coolantTemperature"},
                {"oil", "oilTemperature"}, {"gearbox", "gearboxOilTemperature"}, {"outside", "outsideTemperature"}};
        for (String[] pair : pairs) {
            is(0.0, pair[0], pair[1], 0f);
            is(null, pair[0], pair[1], null);
            is(null, pair[0], pair[1], Float.NaN);
            is(null, pair[0], pair[1], "error");
        }
    }

    @Test
    public void thePedalSwitchDecidesAndThePressureSaysHowHard() {
        is(0.4, "brake", "brakePressure", 40f);
        is(0.0, "brake", "driverIsBraking", false);
        is(0.4, "brake", "driverIsBraking", true);
        is(0.3, "brake", "brakePressure", 2f);
        is(1.0, "brake", "brakePressure", 140f);
        is(1.0, "brake", "brakePressure", null);
    }

    @Test
    @SuppressWarnings("unchecked")
    public void aTyreCanHaveOnlyATemperatureOrOnlyTheWordOk() {
        mCar.put("tyreTemperatures.temperatureFrontLeft", 0f);
        mCar.put("tyrePressures.pressureRearRight", 0f);
        mCar.put("tyrePressures.pressureFrontLeft", 23f);
        mCar.put("tyreStates.stateFrontRight", "OK");
        mCar.put("tyreStates.stateRearLeft", "something");
        Map<String, Map<String, Object>> tyres = (Map<String, Map<String, Object>>) shown("tyres");
        assertEquals(0.0, tyres.get("FL").get("temp"));
        assertEquals(2.3, tyres.get("FL").get("bar"));
        assertEquals("flat, as another has pressure", 0.0, tyres.get("RR").get("bar"));
        assertEquals(false, tyres.get("FR").get("low"));
        assertEquals(true, tyres.get("RL").get("low"));
        mCar.put("tyrePressures.pressureFrontRight", 19f);
        tyres = (Map<String, Map<String, Object>>) shown("tyres");
        assertNull("the pressures are compared instead", tyres.get("FR").get("low"));
    }

    /** What the Fabia sends: 0 for every tyre and no states. That is no flat tyre and no good one. */
    @Test
    @SuppressWarnings("unchecked")
    public void zeroForEveryTyreIsNoAnswer() {
        assertNull(shown("noTyreData"));
        for (String place : new String[]{"FrontLeft", "FrontRight", "RearLeft", "RearRight"}) {
            mCar.put("tyrePressures.pressure" + place, 0f);
        }
        mCar.put("tyreStates.stateFrontLeft", "noData");
        assertEquals(true, shown("noTyreData"));
        for (Map<String, Object> tyre : ((Map<String, Map<String, Object>>) shown("tyres")).values()) {
            assertNull(tyre.get("bar"));
            assertNull(tyre.get("low"));
        }
        mCar.put("tyreStates.stateFrontLeft", "OK");
        assertNull(shown("noTyreData"));
        mCar.put("tyreStates.stateFrontLeft", null);
        mCar.put("tyrePressures.pressureRearLeft", 22f);
        assertNull(shown("noTyreData"));
        assertEquals(0.0, ((Map<String, Map<String, Object>>) shown("tyres")).get("FR").get("bar"));
    }

    @Test
    public void coldEngineTemperaturesBelowZeroAreShown() {
        is(-6.0, "coolant", "coolantTemperature", -6f);
        is(-6.0, "oil", "oilTemperature", -6f);
    }

    /** Only the names of these are known, not what they can send. */
    @Test
    public void whatIsNotKnownStaysOut() {
        mCar.put("lightState_front", "on");
        nothingIsMadeUp();
    }

    @Test
    public void onlyChangesAreSentAndAValueThatGoesIsSentAsNull() throws Exception {
        mCar.put("engineSpeed", 900f);
        mCar.put("batteryVoltage", 14.2f);
        Map<String, Object> first = CarPageData.from(mCar);
        assertEquals("{\"rpm\":900,\"battery\":14.2}", Car3dFragment.json(
                CarPageData.changes(CarPageData.from(new HashMap<>()), first)).toString());
        mCar.put("engineSpeed", 900.2f);
        mCar.put("batteryVoltage", null);
        Map<String, Object> second = CarPageData.from(mCar);
        assertEquals("{\"battery\":null}", Car3dFragment.json(CarPageData.changes(first, second)).toString());
        assertTrue(CarPageData.changes(second, second).isEmpty());
        mCar.put("batteryVoltage", Float.NaN);
        assertNull(shown("battery"));
    }
}
