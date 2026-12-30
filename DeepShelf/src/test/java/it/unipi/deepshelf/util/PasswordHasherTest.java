package it.unipi.deepshelf.util;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class PasswordHasherTest {

    @Test
    void neverStoresThePasswordAsItIs() {
        String stored = PasswordHasher.hash("segreta123");

        assertThat(stored).doesNotContain("segreta123").startsWith("pbkdf2_sha256$");
    }

    @Test
    void recognisesTheRightPasswordOnly() {
        String stored = PasswordHasher.hash("segreta123");

        assertThat(PasswordHasher.matches("segreta123", stored)).isTrue();
        assertThat(PasswordHasher.matches("segreta124", stored)).isFalse();
        assertThat(PasswordHasher.matches("", stored)).isFalse();
    }

    @Test
    void twoHashesOfTheSamePasswordDiffer() {
        assertThat(PasswordHasher.hash("segreta123")).isNotEqualTo(PasswordHasher.hash("segreta123"));
    }

    @Test
    void aMalformedStoredValueNeverMatches() {
        assertThat(PasswordHasher.matches("x", null)).isFalse();
        assertThat(PasswordHasher.matches("x", "testo-qualsiasi")).isFalse();
        assertThat(PasswordHasher.matches("x", "pbkdf2_sha256$non-un-numero$abc$def")).isFalse();
        assertThat(PasswordHasher.matches("x", "pbkdf2_sha256$1000$!!!$!!!")).isFalse();
        assertThat(PasswordHasher.matches(null, PasswordHasher.hash("x"))).isFalse();
    }
}
