package com.quickforge;

import com.quickforge.network.QuickForgeNetwork;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.eventbus.api.IEventBus;

@Mod(QuickForge.MODID)
public class QuickForge {

    public static final String MODID = "quickforge";

    public QuickForge() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        modBus.addListener(this::commonSetup);

        // 客户端初始化（快捷键、界面）
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> com.quickforge.client.ClientSetup::init);
    }

    private void commonSetup(final FMLCommonSetupEvent event) {
        event.enqueueWork(QuickForgeNetwork::register);
    }
}
