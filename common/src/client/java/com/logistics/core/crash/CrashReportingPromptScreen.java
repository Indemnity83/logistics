package com.logistics.core.crash;

import java.net.URI;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.MultiLineTextWidget;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.layouts.FrameLayout;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;

/**
 * Client-side crash-reporting opt-in, opened over the title screen via {@link #interpose} (Fabric's
 * {@code MinecraftMixin}, NeoForge's {@code ScreenEvent.Opening}). Reaches players the
 * operator chat notice can't, such as single-player worlds with commands off. Both answers are equal
 * weight; Escape skips the question until the next launch.
 */
public final class CrashReportingPromptScreen extends Screen {
    private static final String KEY = "screen.logistics.crash_reporting.";
    private static final int TEXT_WIDTH = 300;
    private static final int BUTTON_WIDTH = 120;

    private final Screen next;
    private final boolean preRelease;

    /** The screen to actually open: this prompt in front of the session's first title screen, when due. */
    public static Screen interpose(Screen screen) {
        if (screen instanceof TitleScreen && CrashReportingPrompt.claimShow()) {
            return new CrashReportingPromptScreen(screen);
        }
        return screen;
    }

    private CrashReportingPromptScreen(Screen next) {
        super(Component.translatable(KEY + "title"));
        this.next = next;
        this.preRelease = CrashReportingPrompt.isPreRelease(CrashReportingPrompt.currentVersion());
    }

    @Override
    protected void init() {
        LinearLayout layout = LinearLayout.vertical().spacing(10);
        layout.defaultCellSetting().alignHorizontallyCenter();
        layout.addChild(new StringWidget(this.title, this.font));
        layout.addChild(paragraph(Component.translatable(KEY + "body")));
        if (preRelease) {
            layout.addChild(paragraph(
                    Component.translatable(KEY + "pre_release", CrashReportingPrompt.currentVersion())));
        }

        LinearLayout answers = layout.addChild(LinearLayout.horizontal().spacing(8));
        answers.addChild(button("enable", b -> answer(true)));
        answers.addChild(button("decline", b -> answer(false)));

        LinearLayout links = layout.addChild(LinearLayout.horizontal().spacing(8));
        links.addChild(button("more_info", ConfirmLinkScreen.confirmLink(this, URI.create(CrashReportNotifier.DETAILS_URL))));
        if (preRelease) {
            links.addChild(button("report_issue", ConfirmLinkScreen.confirmLink(this, URI.create(CrashReportingPrompt.ISSUE_URL))));
        }

        layout.arrangeElements();
        FrameLayout.centerInRectangle(layout, 0, 0, this.width, this.height);
        layout.visitWidgets(this::addRenderableWidget);
    }

    @Override
    public void onClose() {
        this.minecraft.setScreen(next);
    }

    private void answer(boolean enabled) {
        CrashReportingPrompt.answer(enabled);
        onClose();
    }

    private MultiLineTextWidget paragraph(Component text) {
        return new MultiLineTextWidget(text, this.font).setMaxWidth(TEXT_WIDTH).setCentered(true);
    }

    private static Button button(String key, Button.OnPress onPress) {
        return Button.builder(Component.translatable(KEY + key), onPress).width(BUTTON_WIDTH).build();
    }
}
