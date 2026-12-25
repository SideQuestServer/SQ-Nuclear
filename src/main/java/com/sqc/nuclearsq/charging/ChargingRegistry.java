package com.sqc.nuclearsq.charging;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.robotics.drone.DroneRegistry;
import com.sqc.nuclearsq.robotics.drone.SurveyDroneEntity;
import com.sqc.nuclearsq.robotics.pet.RoboPetEntity;
import com.sqc.nuclearsq.robotics.pet.RoboPetRegistry;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ChargingRegistry {
    private ChargingRegistry() {}

    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, NuclearSQ.MODID);

    public static final DeferredHolder<MenuType<?>, MenuType<ChargingStationMenu>> STATION_MENU = MENUS.register("charging_station",
            () -> IMenuTypeExtension.create(ChargingStationMenu::new));

    public static void register(IEventBus modBus) {
        MENUS.register(modBus);
        modBus.addListener(ChargingRegistry::registerCapabilities);
    }

    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerItem(Capabilities.EnergyStorage.ITEM, (stack, ctx) -> new ItemBattery(stack, SurveyDroneEntity.BATTERY, 1_000), DroneRegistry.DRONE_ITEM.get());
        event.registerItem(Capabilities.EnergyStorage.ITEM, (stack, ctx) -> new ItemBattery(stack, RoboPetEntity.BATTERY, 2_000),
                RoboPetRegistry.DOG_KIT.get(), RoboPetRegistry.CAT_KIT.get());
    }
}
