package gtnhqol.ingameinfo.neoforge;

import com.mojang.blaze3d.platform.InputConstants;
import gtnhqol.ingameinfo.IgiCommand;
import gtnhqol.ingameinfo.InGameInfoXML;
import gtnhqol.ingameinfo.hud.Hud;
import gtnhqol.ingameinfo.screen.ConfigScreen;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.CommandSourceStack;
//#if <=1.21.1
import net.minecraft.resources.ResourceLocation;
//#else
import net.minecraft.resources.Identifier;
//#endif
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.common.NeoForge;

/** The client part: the key, the HUD layer, /igi and the mod list's config button. */
@Mod(value = InGameInfoXML.MODID, dist = Dist.CLIENT)
public final class NeoForgeClient {

    //#if <=1.21.1
    private static final String CATEGORY = InGameInfoXML.CATEGORY;
    //#else
    private static final KeyMapping.Category CATEGORY =
            new KeyMapping.Category(Identifier.fromNamespaceAndPath(InGameInfoXML.MODID, "main"));
    //#endif

    public NeoForgeClient(IEventBus modBus, ModContainer container) {
        InGameInfoXML.init(FMLPaths.CONFIGDIR.get());

        // Unbound by default, as in GTNH.
        //#if <=26.2
        InGameInfoXML.toggle = new KeyMapping(InGameInfoXML.KEY_TOGGLE, KeyConflictContext.IN_GAME,
                InputConstants.Type.KEYSYM, InputConstants.UNKNOWN.getValue(), CATEGORY);
        //#else
        InGameInfoXML.toggle = new KeyMapping(InGameInfoXML.KEY_TOGGLE, KeyConflictContext.IN_GAME,
                InputConstants.Type.KEYBOARD, InputConstants.UNKNOWN.getValue(), CATEGORY);
        //#endif

        //#if <=1.21.1
        modBus.addListener((RegisterKeyMappingsEvent event) -> event.register(InGameInfoXML.toggle));
        //#else
        modBus.addListener((RegisterKeyMappingsEvent event) -> {
            event.registerCategory(CATEGORY);
            event.register(InGameInfoXML.toggle);
        });
        //#endif

        // Under the chat and the player list, as GTNH draws it.
        //#if 1.21.1
        modBus.addListener((RegisterGuiLayersEvent event) -> event.registerBelow(VanillaGuiLayers.CHAT,
                ResourceLocation.fromNamespaceAndPath(InGameInfoXML.MODID, "hud"),
                (graphics, delta) -> Hud.render(graphics)));
        //#elif <=26.3
        modBus.addListener((RegisterGuiLayersEvent event) -> event.registerBelow(VanillaGuiLayers.CHAT,
                Identifier.fromNamespaceAndPath(InGameInfoXML.MODID, "hud"),
                (graphics, delta) -> Hud.render(graphics)));
        //#else
        modBus.addListener((RegisterGuiLayersEvent event) -> event.registerBelow(VanillaGuiLayers.CHAT,
                Identifier.fromNamespaceAndPath(InGameInfoXML.MODID, "hud"), graphics -> Hud.render(graphics)));
        //#endif

        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) ->
                InGameInfoXML.onClientTick(Minecraft.getInstance()));
        NeoForge.EVENT_BUS.addListener((RegisterClientCommandsEvent event) -> event.getDispatcher().register(
                IgiCommand.<CommandSourceStack>tree((source, text) -> source.sendSuccess(() -> text, false))));
        container.registerExtensionPoint(IConfigScreenFactory.class, (mod, parent) -> new ConfigScreen(parent));
    }
}
