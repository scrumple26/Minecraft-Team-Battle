package com.teambattle.mod;

import com.mojang.logging.LogUtils;
import com.teambattle.mod.command.TeamBattleCommand;
import com.teambattle.mod.event.GameEventHandler;
import com.teambattle.mod.registry.ModMenuTypes;
import com.teambattle.mod.shop.ShopScreen;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

@Mod(TeamBattleMod.MOD_ID)
public class TeamBattleMod {

    public static final String MOD_ID = "teambattle";
    public static final Logger LOGGER = LogUtils.getLogger();

    public TeamBattleMod() {
        IEventBus modEventBus = FMLJavaModLoadingContext.get().getModEventBus();

        ModMenuTypes.MENU_TYPES.register(modEventBus);

        modEventBus.addListener(this::onClientSetup);

        MinecraftForge.EVENT_BUS.register(new GameEventHandler());
        MinecraftForge.EVENT_BUS.addListener(this::onRegisterCommands);
    }

    private void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() ->
            MenuScreens.register(ModMenuTypes.SHOP_MENU.get(), ShopScreen::new)
        );
    }

    private void onRegisterCommands(RegisterCommandsEvent event) {
        TeamBattleCommand.register(event.getDispatcher());
    }
}
