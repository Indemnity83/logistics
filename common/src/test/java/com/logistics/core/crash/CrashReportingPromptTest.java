package com.logistics.core.crash;

import static org.assertj.core.api.Assertions.assertThat;

import com.indemnity83.configory.Config;
import com.indemnity83.configory.ConfigKey;
import com.indemnity83.configory.ConfigRegistry;
import com.logistics.LogisticsConfigHost;
import com.logistics.LogisticsCore;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("CrashReportingPrompt")
class CrashReportingPromptTest {

    private static final String RELEASE = "0.9.0+mc26.3.fabric";
    private static final String ALPHA = "0.9.1-a.1+mc26.3.fabric";

    private static Config reporting() {
        return ConfigRegistry.config(LogisticsCore.CONFIG.CRASH_REPORTING_ENABLED.configId());
    }

    @BeforeEach
    @AfterEach
    void reset() {
        CrashReporting.disable();
        resetKey(LogisticsCore.CONFIG.CRASH_REPORTING_ENABLED);
        resetKey(LogisticsCore.CONFIG.CRASH_REPORTING_PROMPTED_VERSION);
        CrashReportingPrompt.resetSession();
    }

    private static <T> void resetKey(ConfigKey<T> key) {
        reporting().set(key, key.definition().defaultValue());
    }

    @Test
    @DisplayName("tells pre-release versions from releases by the part before the build metadata")
    void preReleaseDetection() {
        assertThat(CrashReportingPrompt.isPreRelease(ALPHA)).isTrue();
        assertThat(CrashReportingPrompt.isPreRelease("0.9.0-rc.1+mc26.3.neoforge")).isTrue();
        assertThat(CrashReportingPrompt.isPreRelease(RELEASE)).isFalse();
        assertThat(CrashReportingPrompt.isPreRelease("0.9.0+mc1.21.1-pre.2.fabric")).isFalse();
        assertThat(CrashReportingPrompt.isPreRelease("dev")).isFalse();
    }

    @Test
    @DisplayName("a release asks once, only while reporting is off and nothing was answered")
    void releasePromptsOnce() {
        assertThat(CrashReportingPrompt.shouldPrompt("", false, RELEASE)).isTrue();
        assertThat(CrashReportingPrompt.shouldPrompt("0.8.13+mc26.3.fabric", false, RELEASE)).isFalse();
        assertThat(CrashReportingPrompt.shouldPrompt("", true, RELEASE)).isFalse();
    }

    @Test
    @DisplayName("a pre-release asks again on each new version, even when reporting is on")
    void preReleasePromptsPerVersion() {
        assertThat(CrashReportingPrompt.shouldPrompt(RELEASE, true, ALPHA)).isTrue();
        assertThat(CrashReportingPrompt.shouldPrompt(RELEASE, false, ALPHA)).isTrue();
        assertThat(CrashReportingPrompt.shouldPrompt(ALPHA, false, ALPHA)).isFalse();
    }

    @Test
    @DisplayName("opens at most once per session")
    void claimsOncePerSession() {
        assertThat(CrashReportingPrompt.claimShow()).isTrue();
        assertThat(CrashReportingPrompt.claimShow()).isFalse();
    }

    @Test
    @DisplayName("an answer is recorded against this version and stops the next launch asking")
    void answerStopsAsking() {
        CrashReportingPrompt.record(true);
        CrashReportingPrompt.resetSession();

        assertThat(LogisticsConfigHost.get(LogisticsCore.CONFIG.CRASH_REPORTING_ENABLED)).isTrue();
        assertThat(LogisticsConfigHost.get(LogisticsCore.CONFIG.CRASH_REPORTING_PROMPTED_VERSION))
                .isEqualTo(CrashReportingPrompt.currentVersion());
        assertThat(CrashReportingPrompt.claimShow()).isFalse();
    }
}
