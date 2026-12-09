package pt.upt.studymatch.auth.application;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SessionTokensTest {

    @Test
    void tokensAreUrlSafeWith256BitsAndNeverRepeat() {
        Set<String> tokens = new HashSet<>();
        for (int i = 0; i < 1000; i++) {
            String token = SessionTokens.newToken();
            assertEquals(43, token.length(), "32 bytes in Base64 without padding");
            assertTrue(token.matches("[A-Za-z0-9_-]+"));
            tokens.add(token);
        }
        assertEquals(1000, tokens.size());
    }

    @Test
    void theStoredHashIsTheSha256InHexAndDiffersFromTheToken() {
        String token = SessionTokens.newToken();
        String hash = SessionTokens.hash(token);

        assertEquals(64, hash.length());
        assertTrue(hash.matches("[0-9a-f]+"));
        assertEquals(hash, SessionTokens.hash(token));
        assertNotEquals(token, hash);
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", SessionTokens.hash("abc"));
    }
}
