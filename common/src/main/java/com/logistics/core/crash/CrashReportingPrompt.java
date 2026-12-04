package com.logistics.core.crash;

import com.indemnity83.configory.Config;
import com.indemnity83.configory.ConfigRegistry;
import com.logistics.LogisticsConfigHost;
import com.logistics.LogisticsCore;
import com.logistics.core.lib.platform.PlatformService;

/**
 * Decides when the client-side crash-reporting prompt opens, and records the player's answer.
 *
 * <p>The prompt exists because the operator chat notice ({@link CrashReportNotifier}) never reaches a
 * single-player world with commands off. It opens over the title screen once per install, and again on each
 * new pre-release build so alpha/RC players see where to report problems. The answer is written to this
 * install's own {@code reporting} config, never a server's.
 */
public final class CrashReportingPrompt {
    /** Prefilled bug-report form, linked from the pre-release variant of the prompt. */
    public static final String ISSUE_URL =
            "https://github.com/Indemnity83/logistics/issues/new?template=bug_report.yml";

    private static volatile boolean shownThisSession;

    private CrashReportingPrompt() {}

    /** Whether the prompt should open now; true at most once per game session. */
    public static boolean claimShow() {
        if (shownThisSession) {
            return false;
        }
        if (!shouldPrompt(
                LogisticsConfigHost.get(LogisticsCore.CONFIG.CRASH_REPORTING_PROMPTED_VERSION),
                LogisticsConfigHost.get(LogisticsCore.CONFIG.CRASH_REPORTING_ENABLED),
                currentVersion())) {
            return false;
        }
        shownThisSession = true;
        return true;
    }

    /**
     * Pure gate: ask once when nothing has been answered and reporting is off, and again on every pre-release
     * version not yet answered for.
     */
    static boolean shouldPrompt(String promptedVersion, boolean enabled, String currentVersion) {
        if (isPreRelease(currentVersion)) {
            return !currentVersion.equals(promptedVersion);
        }
        return !enabled && promptedVersion.isBlank();
    }

    /** {@code 0.9.0-rc.1+mc26.3.fabric} is a pre-release; {@code 0.9.0+mc26.3.fabric} and {@code dev} are not. */
    public static boolean isPreRelease(String version) {
        int build = version.indexOf('+');
        return (build < 0 ? version : version.substring(0, build)).contains("-");
    }

    /** Persist the answer for this version and start or stop the live client to match. */
    public static void answer(boolean enabled) {
        record(enabled).save();
        CrashReporting.reconcile();
    }

    /** Set the answer in memory; split from {@link #answer} so tests don't write the real config file. */
    static Config record(boolean enabled) {
        Config reporting = ConfigRegistry.config(LogisticsCore.CONFIG.CRASH_REPORTING_ENABLED.configId());
        reporting.set(LogisticsCore.CONFIG.CRASH_REPORTING_ENABLED, enabled);
        reporting.set(LogisticsCore.CONFIG.CRASH_REPORTING_PROMPTED_VERSION, currentVersion());
        return reporting;
    }

    public static String currentVersion() {
        try {
            return PlatformService.INSTANCE.modVersion();
        } catch (Throwable t) {
            return "unknown";
        }
    }

    /** Test hook: forget that the prompt opened this session. */
    static void resetSession() {
        shownThisSession = false;
    }
}
