package com.mqbcoding.stats;

import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * Turns what the car sends into what the 3D page shows. A value that is missing or not a number stays
 * null, and the page then hides it. Nothing is worked out from other values.
 *
 * <p>If the car names the unit of a value ("name.unit"), that decides. Otherwise the unit is the one
 * that the gauges take it to be in. Left out: lightState_front and lightState_rear, because only their
 * names are known, not the words that they can send.
 */
final class CarPageData {
    private static final float HP_PER_KW = 1.35962f;
    private static final double G = 9.80665;
    private static final float KMH_PER_MPH = 1.60934f;

    private CarPageData() {
    }

    static Map<String, Object> from(Map<String, Object> car) {
        Map<String, Object> page = new LinkedHashMap<>();
        Double speed = number(car, "vehicleSpeed");
        page.put("speed", speed != null && unit(car, "vehicleSpeed").equals("mph") ? round(speed * KMH_PER_MPH, 1) : round(speed, 1));
        page.put("rpm", round(number(car, "engineSpeed"), 0));
        page.put("gear", gear(car.get("currentGear")));
        page.put("reverse", yesNo(car, "reverseGear.engaged"));
        // Positive is to the left, as the wheel angle gauge and the steering wheel of the dashboard have it.
        page.put("steering", round(number(car, "wheelAngle"), 1));
        // Taken as positive in a left bend and when speeding up. Settings can turn each one round.
        page.put("lat", inG(car, "lateralAcceleration", false));
        page.put("lon", inG(car, "longitudinalAcceleration", true));
        Double yaw = number(car, "yawRate");
        page.put("yaw", round(yaw != null && unit(car, "yawRate").startsWith("rad") ? Double.valueOf(Math.toDegrees(yaw)) : yaw, 1));
        Double pedal = number(car, "acceleratorPosition");
        page.put("throttle", round(pedal != null && unit(car, "acceleratorPosition").equals("%") ? Double.valueOf(pedal / 100) : pedal, 2));
        page.put("brake", brake(car));
        page.put("indicator", indicator(car.get("blinkingState")));
        page.put("night", yesNo(car, "displayNightDesign"));

        page.put("coolant", round(number(car, "coolantTemperature"), 0));
        page.put("oil", round(number(car, "oilTemperature"), 0));
        page.put("gearbox", round(number(car, "gearboxOilTemperature"), 0));
        page.put("outside", round(number(car, "outsideTemperature"), 1));
        Double tank = number(car, "tankLevelPrimary");
        page.put("fuel", tank == null || tank < 0 || tank > 1 ? null : round(tank * 100, 0));
        page.put("battery", round(number(car, "batteryVoltage"), 1));
        page.put("boost", round(number(car, "relChargingAirPressure"), 2));
        Double power = number(car, "currentOutputPower");
        page.put("power", power == null ? null : round(power * HP_PER_KW, 0));
        page.put("torque", round(number(car, "currentTorque"), 0));
        page.put("consumption", per100Km(car, "currentConsumptionPrimary"));
        page.put("trip", per100Km(car, "shortTermConsumptionPrimary"));
        page.put("heading", round(number(car, "Nav_Heading"), 0));
        page.put("tyres", tyres(car));
        page.put("noTyreData", hasNoTyreSensors(car) ? Boolean.TRUE : null);
        return page;
    }

    /** What has to be sent to get from one to the other. A value that has gone is in it as null. */
    static Map<String, Object> changes(Map<String, Object> before, Map<String, Object> now) {
        Map<String, Object> changes = new LinkedHashMap<>();
        for (Map.Entry<String, Object> entry : now.entrySet()) {
            if (!Objects.equals(before.get(entry.getKey()), entry.getValue())) {
                changes.put(entry.getKey(), entry.getValue());
            }
        }
        return changes;
    }

    private static final String[][] TYRES = {
            {"FL", "FrontLeft"}, {"FR", "FrontRight"}, {"RL", "RearLeft"}, {"RR", "RearRight"}};
    /** What the car sends for a value that it does not have. */
    private static final List<String> NO_ANSWER = Arrays.asList(
            "", "nodata", "error", "unknown", "invalid", "notavailable", "init", "off");

    /** Always all four, also when they are empty: the page takes no other sign that a value has gone. */
    private static Map<String, Object> tyres(Map<String, Object> car) {
        Map<String, Object> tyres = new HashMap<>();
        for (String[] place : TYRES) {
            Map<String, Object> tyre = new HashMap<>();
            Double bar = round(tyreBar(car, "tyrePressures.pressure" + place[1]), 1);
            tyre.put("bar", bar);
            tyre.put("temp", round(number(car, "tyreTemperatures.temperature" + place[1]), 0));
            Boolean fine = tyreIsFine(car.get("tyreStates.state" + place[1]));
            // With a pressure, "OK" still leaves it to the page to compare the two on the axle.
            tyre.put("low", fine == null || fine && bar != null ? null : (Object) !fine);
            tyres.put(place[0], tyre);
        }
        return tyres;
    }

    /**
     * Cars that watch the tyres through the wheel speeds have no pressure to send, and send 0 for every
     * tyre. That is neither a flat tyre nor a good one. Next to other pressures, 0 is a flat tyre.
     */
    static boolean hasNoTyreSensors(Map<String, Object> car) {
        boolean sent = false;
        for (String[] place : TYRES) {
            Double pressure = number(car, "tyrePressures.pressure" + place[1]);
            if (pressure != null && pressure != 0 || tyreIsFine(car.get("tyreStates.state" + place[1])) != null) {
                return false;
            }
            sent |= pressure != null;
        }
        return sent;
    }

    /** Sent in tenths of a bar. Null when the car does not know it. */
    static Double tyreBar(Map<String, Object> car, String key) {
        Double pressure = number(car, key);
        boolean measured = false;
        for (String[] place : TYRES) {
            Double other = number(car, "tyrePressures.pressure" + place[1]);
            measured |= other != null && other != 0;
        }
        return pressure == null || !measured ? null : Double.valueOf(pressure / 10);
    }

    /** The car's own word for a tyre. Anything but "OK" is worth a look, and no answer is null. */
    static Boolean tyreIsFine(Object state) {
        if (!(state instanceof String)) {
            return null;
        }
        String word = ((String) state).toLowerCase(Locale.ROOT).replaceAll("[ _]", "");
        return NO_ANSWER.contains(word) ? null : (Boolean) word.equals("ok");
    }

    /** The gauges take the lateral one as g and the longitudinal one as m/s². */
    private static Double inG(Map<String, Object> car, String key, boolean metresUnlessNamed) {
        Double value = number(car, key);
        String unit = unit(car, key);
        boolean metres = unit.startsWith("m/s") || metresUnlessNamed && !unit.equals("g");
        return value != null && metres ? round(value / G, 2) : round(value, 2);
    }

    /** 0 to 1. The switch of the pedal decides whether the brake is on, the pressure how hard. */
    private static Double brake(Map<String, Object> car) {
        Boolean braking = yesNo(car, "driverIsBraking");
        Double pressure = number(car, "brakePressure");
        if (Boolean.FALSE.equals(braking)) {
            return 0.0;
        }
        // The gauge shows the pressure as 0 to 100 %.
        Double hard = pressure == null ? null : round(Math.min(1, Math.max(0, pressure / 100)), 2);
        return braking == null ? hard : hard == null ? Double.valueOf(1) : Double.valueOf(Math.max(0.3, hard));
    }

    private static String unit(Map<String, Object> car, String key) {
        Object unit = car.get(key + ".unit");
        return unit == null ? "" : unit.toString().toLowerCase(Locale.ROOT).replace(" ", "");
    }

    private static Integer gear(Object gear) {
        // The page shows 0 as N.
        if ("0".equals(gear)) {
            return 0;
        }
        if (gear instanceof String && ((String) gear).matches("Gear[1-8]")) {
            return ((String) gear).charAt(4) - '0';
        }
        return null;
    }

    private static String indicator(Object state) {
        String name = state instanceof String ? ((String) state).toLowerCase(Locale.ROOT) : "";
        return name.equals("left") || name.equals("right") || name.equals("off") ? name : null;
    }

    /** While standing the car can give litres an hour, which the page has no place for. */
    private static Double per100Km(Map<String, Object> car, String key) {
        String unit = unit(car, key);
        if (!unit.isEmpty() && !unit.equals("l/100km")) {
            return null;
        }
        return round(number(car, key), 1);
    }

    private static Double number(Map<String, Object> car, String key) {
        Object value = car.get(key);
        if (!(value instanceof Number)) {
            return null;
        }
        double number = ((Number) value).doubleValue();
        return Double.isNaN(number) || Double.isInfinite(number) ? null : number;
    }

    private static Boolean yesNo(Map<String, Object> car, String key) {
        Object value = car.get(key);
        return value instanceof Boolean ? (Boolean) value : null;
    }

    private static Double round(Double value, int decimals) {
        if (value == null) {
            return null;
        }
        double scale = Math.pow(10, decimals);
        return Math.round(value * scale) / scale;
    }
}
