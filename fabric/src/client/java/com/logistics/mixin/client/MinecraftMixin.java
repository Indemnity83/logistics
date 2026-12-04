package com.logistics.mixin.client;

import com.logistics.core.crash.CrashReportingPromptScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Opens the crash-reporting prompt in front of the first title screen of a session, when one is due. */
@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
    @ModifyVariable(method = "setScreen", at = @At("HEAD"), argsOnly = true)
    private Screen logistics$crashReportingPrompt(Screen screen) {
        return CrashReportingPromptScreen.interpose(screen);
    }
}
