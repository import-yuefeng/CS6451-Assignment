package org.roam.rental.fleet;

import java.util.Map;

/**
 * The Part 1 VIN check, without the catalogue. The example model name stays in catalog.
 * Year is character 10. Letters start at 2010, skipping I, O, Q, U and Z.
 */
public final class VinDecoder {

    private VinDecoder() {}

    public record Decoded(String vin, String suggestedClassId, int year) {}

    public static Decoded decode(String vin) {
        String normalised = vin == null ? "" : vin.trim().toUpperCase();
        if (!isVin(normalised)) {
            throw FleetException.invalid("Check the VIN.", Map.of(
                    "vin", "A VIN is 17 letters or digits, without I, O or Q."));
        }
        return new Decoded(normalised, suggestClass(normalised), modelYear(normalised));
    }

    private static boolean isVin(String vin) {
        if (vin.length() != 17) {
            return false;
        }
        for (int i = 0; i < vin.length(); i++) {
            char c = vin.charAt(i);
            boolean digit = c >= '0' && c <= '9';
            boolean letter = c >= 'A' && c <= 'Z' && c != 'I' && c != 'O' && c != 'Q';
            if (!digit && !letter) {
                return false;
            }
        }
        return true;
    }

    /** Model year is character 10. Digits 1–9 are 2001–2009. N, the code on the Part 1 example, is 2022. */
    static int modelYear(String vin) {
        char code = vin.charAt(9);
        if (code >= '1' && code <= '9') {
            return 2000 + (code - '0');
        }
        String letters = "ABCDEFGHJKLMNPRSTVWXY";
        int index = letters.indexOf(code);
        return index < 0 ? 2020 : 2010 + index;
    }

    /** The first three characters suggest the class. The catalogue still owns the class list and the daily rate. */
    static String suggestClass(String vin) {
        String wmi = vin.substring(0, 3);
        if (wmi.startsWith("5TD") || wmi.startsWith("JTM") || wmi.startsWith("JT")) {
            return "suv";
        }
        if (wmi.startsWith("WBA") || wmi.startsWith("WBS")) {
            return "premium";
        }
        return "compact";
    }
}
