package com.teambattle.mod.registry;

import com.teambattle.mod.TeamBattleMod;
import com.teambattle.mod.shop.ShopMenu;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import net.minecraft.world.inventory.MenuType;

public class ModMenuTypes {

    public static final DeferredRegister<MenuType<?>> MENU_TYPES =
            DeferredRegister.create(ForgeRegistries.MENU_TYPES, TeamBattleMod.MOD_ID);

    public static final RegistryObject<MenuType<ShopMenu>> SHOP_MENU =
            MENU_TYPES.register("shop", () -> IForgeMenuType.create(ShopMenu::new));
}
