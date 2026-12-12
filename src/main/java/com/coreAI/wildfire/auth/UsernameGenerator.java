package com.coreAI.wildfire.auth;

import java.text.Normalizer;
import java.util.Locale;

/**
 * Ad soyaddan kullanıcı adı (15. adım, Hasan'ın kararı): "Ali Yılmaz" → "ali.yilmaz", "Ahmet Can Öztürk" → "ahmetcan.ozturk".
 * Türkçe harfler İngilizce karşılıklarına çevrilir (giriş ekranında herkes kolayca yazabilsin).
 * Çakışma kontrolü burada değil, RegistrationService'te (ali.yilmaz2, ali.yilmaz3…).
 */
final class UsernameGenerator {

    static final int MAX_LENGTH = 50;     // users.username VARCHAR(50)
    private static final int SUFFIX_ROOM = 4; // sona "9999"a kadar ek sığsın

    private UsernameGenerator() {}

    static String base(String firstName, String lastName) {
        String first = clean(firstName);
        String last = clean(lastName);
        String name = first.isEmpty() ? last : last.isEmpty() ? first : first + "." + last;
        if (name.length() < 3) {
            name = name + "user"; // en az 3 karakter (DB kuralı): "Al" (soyadsız, harf dışı) → "aluser"
        }
        return name.length() > MAX_LENGTH - SUFFIX_ROOM ? name.substring(0, MAX_LENGTH - SUFFIX_ROOM) : name;
    }

    /** "Öztürk-Şahin" → "ozturksahin": Türkçe harfleri çevir, aksanları at, harf/rakam dışını sil */
    private static String clean(String s) {
        String t = s.trim()
                .replace('ı', 'i').replace('İ', 'i')  // Normalizer ı'yı çözmez; İ'yi i + nokta yapar
                .toLowerCase(Locale.ROOT);
        // NFD: "ç" → "c" + birleşen çengel işareti; işaretleri (\p{M}) atınca düz harf kalır (ç→c, ş→s, ğ→g, ö→o, ü→u)
        t = Normalizer.normalize(t, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return t.replaceAll("[^a-z0-9]", "");
    }
}
