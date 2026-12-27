package com.quickforge.client;

import net.minecraft.client.Minecraft;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

/** 只在客户端加载（由 QuickForge 里的 DistExecutor 调用） */
public final class ClientSetup {

    private ClientSetup() {
    }

    public static void init() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        modBus.addListener(ClientSetup::onRegisterKeys);
        MinecraftForge.EVENT_BUS.addListener(ClientSetup::onKeyInput);
    }

    private static void onRegisterKeys(RegisterKeyMappingsEvent event) {
        event.register(KeyBindings.OPEN);
    }

    private static void onKeyInput(InputEvent.Key event) {
        if (KeyBindings.OPEN.consumeClick()) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null && mc.screen == null) {
                mc.setScreen(new QuickForgeScreen());
            }
        }
    }
}
