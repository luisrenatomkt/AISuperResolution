package com.aisuperres.event;

import com.aisuperres.AISuperResolutionMod;
import com.aisuperres.config.SRConfig;
import com.aisuperres.core.SuperResolutionManager;
import com.aisuperres.gui.SRConfigScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.ChatComponentText;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.InputEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/** Events posted on the FML bus (render tick and key input). */
public class FmlBusHandler {

    @SubscribeEvent
    public void onRenderTick(TickEvent.RenderTickEvent event) {
        Minecraft mc = Minecraft.getMinecraft();
        if (event.phase == TickEvent.Phase.START) {
            SuperResolutionManager.onFrameStart(mc);
        } else {
            SuperResolutionManager.guardNotCapturing(mc);
        }
    }

    @SubscribeEvent
    public void onKeyInput(InputEvent.KeyInputEvent event) {
        Minecraft mc = Minecraft.getMinecraft();
        if (AISuperResolutionMod.toggleKey != null && AISuperResolutionMod.toggleKey.isPressed()) {
            SRConfig.enabled = !SRConfig.enabled;
            SRConfig.changed();
            SRConfig.save();
            if (mc.thePlayer != null) {
                mc.thePlayer.addChatMessage(new ChatComponentText(
                        "[AI Super Resolution] " + I18n.format(SRConfig.enabled ? "aisr.chat.on" : "aisr.chat.off")));
            }
        }
        if (AISuperResolutionMod.openGuiKey != null && AISuperResolutionMod.openGuiKey.isPressed()
                && mc.currentScreen == null) {
            mc.displayGuiScreen(new SRConfigScreen(null));
        }
    }
}
