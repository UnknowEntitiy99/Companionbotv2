package com.example.companionbot;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.ServerChatEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@Mod(CompanionMod.ID)
public class CompanionMod {
    public static final String ID = "companionbot";

    private static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, ID);
    public static final RegistryObject<EntityType<CompanionEntity>> BOT = ENTITIES.register("companion_bot",
            () -> EntityType.Builder.of(CompanionEntity::new, MobCategory.MISC)
                    .sized(0.6F, 1.8F).clientTrackingRange(10).build("companion_bot"));

    public static final ForgeConfigSpec CONFIG;
    public static final ForgeConfigSpec.BooleanValue CONJURE, TEACH_NEEDS_OP;
    public static final ForgeConfigSpec.IntValue POWER_INTERVAL;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        CONJURE = b.comment("Bot ogrendigi esyayi yoktan uretebilsin mi").define("conjureItems", true);
        TEACH_NEEDS_OP = b.comment("Esya/tus ogretmek icin OP (seviye 2) gerekli mi").define("teachingNeedsOp", true);
        POWER_INTERVAL = b.comment("Savasta iki guc arasi tick").defineInRange("powerIntervalTicks", 100, 20, 12000);
        CONFIG = b.build();
    }

    public CompanionMod() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        ENTITIES.register(bus);
        bus.addListener((EntityAttributeCreationEvent e) -> e.put(BOT.get(), Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 40).add(Attributes.MOVEMENT_SPEED, 0.32)
                .add(Attributes.ATTACK_DAMAGE, 3).add(Attributes.FOLLOW_RANGE, 64).build()));
        ModLoadingContext.get().registerConfig(ModConfig.Type.SERVER, CONFIG);
        MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent e) -> {
            if (e.getEntity() instanceof net.minecraft.server.level.ServerPlayer p) PacketRecorder.install(p);
        });
        MinecraftForge.EVENT_BUS.addListener((RegisterCommandsEvent e) -> BotCommands.register(e.getDispatcher()));
        MinecraftForge.EVENT_BUS.addListener((ServerChatEvent e) -> BotCommands.chat(e.getPlayer(), e.getRawText()));
    }
}
