package com.logistics.core.lib.client.screen.tab;

import static org.assertj.core.api.Assertions.assertThat;

import com.logistics.core.lib.client.screen.tab.tabs.EnergyTab;
import com.logistics.core.lib.client.screen.tab.tabs.InfoTab;
import com.logistics.core.lib.client.screen.tab.tabs.RedstoneTab;
import com.logistics.test.MinecraftTestEnvironment;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Every translation key the side-tab framework and its tabs show has an English entry. Bootstraps because
 * {@link SideTabScreenContractTest#screens()} registers the domains, and its own @BeforeAll does not run here.
 */
@DisplayName("Side tab translations")
class SideTabTranslationTest extends MinecraftTestEnvironment {

    @Test
    @DisplayName("every key used by the host, its tabs and each tabbed screen exists in en_us")
    void everyKeyIsTranslated() {
        List<String> keys = new ArrayList<>(List.of(SideTabHost.NO_ROOM_KEY, InfoTab.TITLE_KEY));
        keys.addAll(EnergyTab.KEYS);
        keys.addAll(RedstoneTab.keys());
        SideTabScreenContractTest.screens().forEach(screen -> keys.add(InfoTab.textKey(screen.key())));

        assertThat(keys).allSatisfy(key -> assertThat(EnglishLang.translations().containsKey(key))
                .as("en_us.json has " + key)
                .isTrue());
    }
}
