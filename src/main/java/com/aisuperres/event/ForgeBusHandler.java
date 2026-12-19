package com.aisuperres.event;

import com.aisuperres.core.SuperResolutionManager;
import com.aisuperres.hud.OverlayRenderer;
import net.minecraft.client.Minecraft;
import net.minecraftforge.client.event.EntityViewRenderEvent;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/** Events posted on MinecraftForge.EVENT_BUS. */
public class ForgeBusHandler {

    /** Fired inside renderWorldPass after the viewport reset and before the buffer clear. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onFogColors(EntityViewRenderEvent.FogColors event) {
        SuperResolutionManager.onWorldPassBegin(Minecraft.getMinecraft());
    }

    /** Lowest priority: other mods' world overlays are still rendered into the low-res target. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onRenderWorldLast(RenderWorldLastEvent event) {
        SuperResolutionManager.onWorldPassEnd(Minecraft.getMinecraft());
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onOverlayPre(RenderGameOverlayEvent.Pre event) {
        if (event.type == RenderGameOverlayEvent.ElementType.ALL) {
            SuperResolutionManager.guardNotCapturing(Minecraft.getMinecraft());
        }
    }

    @SubscribeEvent
    public void onOverlayPost(RenderGameOverlayEvent.Post event) {
        if (event.type == RenderGameOverlayEvent.ElementType.ALL) {
            OverlayRenderer.render(Minecraft.getMinecraft());
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onDrawScreenPre(GuiScreenEvent.DrawScreenEvent.Pre event) {
        SuperResolutionManager.guardNotCapturing(Minecraft.getMinecraft());
    }
}
