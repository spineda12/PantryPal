package group15.pantrypal.auth;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

// The one-time Google login codes, with a clock we can move forward.
class LoginCodeServiceTests {

    private Instant now = Instant.parse("2026-01-01T12:00:00Z");
    private final LoginCodeService codes = new LoginCodeService(new Clock() {
        @Override public ZoneOffset getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(java.time.ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }
    });

    @Test
    void aFreshCodeGivesBackTheUser() {
        String code = codes.createCode(7);
        assertThat(codes.redeem(code)).contains(7L);
    }

    @Test
    void aCodeStopsWorkingAfterAMinute() {
        String code = codes.createCode(7);
        now = now.plus(LoginCodeService.LIFETIME).plus(Duration.ofSeconds(1));
        assertThat(codes.redeem(code)).isEmpty();
    }

    @Test
    void everyCodeIsDifferent() {
        assertThat(codes.createCode(7)).isNotEqualTo(codes.createCode(7));
    }

    @Test
    void noCodeMeansNoUser() {
        assertThat(codes.redeem(null)).isEmpty();
    }
}
