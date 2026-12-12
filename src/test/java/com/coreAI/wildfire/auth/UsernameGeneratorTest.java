package com.coreAI.wildfire.auth;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class UsernameGeneratorTest {

    @Test
    void turkishLettersAreTransliterated() {
        assertEquals("ali.yilmaz", UsernameGenerator.base("Ali", "Yılmaz"));
        assertEquals("ilker.ozturk", UsernameGenerator.base("İlker", "Öztürk"));
        assertEquals("cagla.gunes", UsernameGenerator.base("Çağla", "Güneş"));
        assertEquals("sukru.isik", UsernameGenerator.base("ŞÜKRÜ", "IŞIK"));
    }

    @Test
    void spacesHyphensAndApostrophesAreDropped() {
        assertEquals("ahmetcan.yilmazsahin", UsernameGenerator.base("Ahmet Can", "Yılmaz-Şahin"));
        assertEquals("ayse.oneil", UsernameGenerator.base(" Ayşe ", "O'Neil"));
    }

    @Test
    void shortAndLongNamesFitTheDatabaseRules() {
        assertEquals("a.b", UsernameGenerator.base("A", "B"));
        assertEquals("aluser", UsernameGenerator.base("Al", "-"));
        String longName = UsernameGenerator.base("A".repeat(50), "B".repeat(50));
        assertEquals(UsernameGenerator.MAX_LENGTH - 4, longName.length()); // sona "2", "3"… eki sığsın
    }
}
