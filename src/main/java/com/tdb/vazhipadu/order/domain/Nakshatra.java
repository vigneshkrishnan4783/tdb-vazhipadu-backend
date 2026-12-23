package com.tdb.vazhipadu.order.domain;

import com.tdb.vazhipadu.common.exception.BusinessRuleViolationException;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The 27 Vedic/Malayalam lunar mansions (Nakshatras) used in temple vazhipadu rituals.
 * Supports both Malayalam (Kerala/TDB) and Sanskrit transliterations.
 */
public enum Nakshatra {
    ASHWATHI("Ashwathi", List.of("ashwathi", "aswathi", "ashwini", "aswini")),
    BHARANI("Bharani", List.of("bharani")),
    KARTHIKA("Karthika", List.of("karthika", "krittika", "krithika")),
    ROHINI("Rohini", List.of("rohini")),
    MAKAYIRAM("Makayiram", List.of("makayiram", "mrigashira", "mrigashirsha", "mrigasira")),
    THIRUVATHIRA("Thiruvathira", List.of("thiruvathira", "ardra", "arudra")),
    PUNARTHAM("Punartham", List.of("punartham", "punarvasu")),
    POOYAM("Pooyam", List.of("pooyam", "pushya", "pushyam")),
    AYILYAM("Ayilyam", List.of("ayilyam", "ashlesha", "aslesha")),
    MAKAM("Makam", List.of("makam", "magha")),
    POORAM("Pooram", List.of("pooram", "purvaphalguni", "purva phalguni")),
    UTHRAM("Uthram", List.of("uthram", "uttaraphalguni", "uttara phalguni")),
    ATHAM("Atham", List.of("atham", "hasta", "hastha")),
    CHITHIRA("Chithira", List.of("chithira", "chitra")),
    CHOTHI("Chothi", List.of("chothi", "swati", "swathi")),
    VISHAKHAM("Vishakham", List.of("vishakham", "visakham", "vishakha", "visakha")),
    ANIZHAM("Anizham", List.of("anizham", "anuradha")),
    THRIKKETTA("Thrikketta", List.of("thrikketta", "kettai", "jyeshtha", "jyeshta")),
    MOOLAM("Moolam", List.of("moolam", "mula", "moola")),
    POORADAM("Pooradam", List.of("pooradam", "purvashadha", "purva ashadha")),
    UTHRADAM("Uthradam", List.of("uthradam", "uttarashadha", "uttara ashadha")),
    THIRUVONAM("Thiruvonam", List.of("thiruvonam", "shravana", "sravana")),
    AVITTAM("Avittam", List.of("avittam", "dhanishta", "dhanishtha")),
    CHATHAYAM("Chathayam", List.of("chathayam", "shatabhisha", "satabhisha", "shatabhishta")),
    POORURUTTATHI("Pooruruttathi", List.of("pooruruttathi", "purvabhadrapada", "purva bhadrapada")),
    UTHRATTATHI("Uthrattathi", List.of("uthrattathi", "uttarabhadrapada", "uttara bhadrapada")),
    REVATHI("Revathi", List.of("revathi", "revati"));

    private static final Map<String, Nakshatra> LOOKUP = new HashMap<>();

    static {
        for (Nakshatra nakshatra : values()) {
            LOOKUP.put(normalizeKey(nakshatra.name()), nakshatra);
            for (String alias : nakshatra.aliases) {
                LOOKUP.put(normalizeKey(alias), nakshatra);
            }
        }
    }

    private final String displayName;
    private final List<String> aliases;

    Nakshatra(String displayName, List<String> aliases) {
        this.displayName = displayName;
        this.aliases = aliases;
    }

    public String getDisplayName() {
        return displayName;
    }

    public static Nakshatra parse(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new BusinessRuleViolationException("INVALID_BIRTH_STAR", "Birth star (nakshatra) is required");
        }
        Nakshatra match = LOOKUP.get(normalizeKey(raw));
        if (match == null) {
            throw new BusinessRuleViolationException(
                    "INVALID_BIRTH_STAR",
                    "Unrecognized birth star (nakshatra): '" + raw.trim() + "'"
            );
        }
        return match;
    }

    private static String normalizeKey(String value) {
        return value.trim().toLowerCase(Locale.ROOT).replaceAll("[\\s_-]+", "");
    }
}
