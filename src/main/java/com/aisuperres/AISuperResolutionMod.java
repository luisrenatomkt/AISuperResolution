package com.aisuperres;

import com.aisuperres.config.SRConfig;
import com.aisuperres.core.CompatibilityChecker;
import com.aisuperres.event.FmlBusHandler;
import com.aisuperres.event.ForgeBusHandler;
import net.minecraft.client.settings.KeyBinding;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.lwjgl.input.Keyboard;

/**
 * Minecraft AI Super Resolution - client side only.
 *
 * The 3D world is rendered into a lower resolution framebuffer and reconstructed at the
 * native output resolution by a GLSL spatial upscaler. HUD/GUI are never touched.
 * Integration is done purely with Forge events (no ASM / coremod required).
 */
@Mod(modid = AISuperResolutionMod.MODID,
        name = AISuperResolutionMod.NAME,
        version = AISuperResolutionMod.VERSION,
        clientSideOnly = true,
        acceptedMinecraftVersions = "[1.8.9]",
        guiFactory = "com.aisuperres.gui.SRGuiFactory")
public class AISuperResolutionMod {

    public static final String MODID = "aisuperres";
    public static final String NAME = "Minecraft AI Super Resolution";
    public static final String VERSION = "1.0.0";

    public static final Logger LOGGER = LogManager.getLogger("AISuperResolution");

    public static KeyBinding toggleKey;
    public static KeyBinding openGuiKey;

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        SRConfig.load(event.getSuggestedConfigurationFile());
        CompatibilityChecker.detectMods();
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        toggleKey = new KeyBinding("key.aisr.toggle", Keyboard.KEY_F7, "key.categories.aisr");
        openGuiKey = new KeyBinding("key.aisr.gui", Keyboard.KEY_NONE, "key.categories.aisr");
        ClientRegistry.registerKeyBinding(toggleKey);
        ClientRegistry.registerKeyBinding(openGuiKey);

        MinecraftForge.EVENT_BUS.register(new ForgeBusHandler());
        FMLCommonHandler.instance().bus().register(new FmlBusHandler());
    }
}
