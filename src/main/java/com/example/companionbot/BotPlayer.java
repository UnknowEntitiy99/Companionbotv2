package com.example.companionbot;

import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.Connection;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ServerboundCustomPayloadPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.event.entity.living.LivingEvent;

/** Botun "oyuncu yuzu". Dunyaya eklenmez; mod kodlari ServerPlayer istediginde bunu gorur. */
public class BotPlayer extends FakePlayer {
    private final ServerGamePacketListenerImpl replay;

    public BotPlayer(ServerLevel level, GameProfile profile) {
        super(level, profile);
        ServerGamePacketListenerImpl dummy = this.connection;
        // Yapici this.connection'i degistirir; sessiz sahte baglantiyi geri koyuyoruz.
        this.replay = new ServerGamePacketListenerImpl(level.getServer(),
                new Connection(PacketFlow.SERVERBOUND), this);
        this.connection = dummy;
    }

    /** Kaydedilen paketleri, gonderen bu sahte oyuncuymus gibi isletir. */
    public void replay(ListTag packets) {
        for (int i = 0; i < packets.size(); i++) {
            CompoundTag p = packets.getCompound(i);
            FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.wrappedBuffer(p.getByteArray("data")));
            replay.handleCustomPayload(new ServerboundCustomPayloadPacket(
                    new ResourceLocation(p.getString("channel")), buf));
        }
    }

    /** FakePlayer tick almaz; modlarin bekledigi temel tick olaylarini elle veriyoruz. */
    public void botTick() {
        tickCount++;
        attackStrengthTicker = 100;
        tickEffects();
        getCooldowns().tick();
        ForgeEventFactory.onPlayerPreTick(this);
        MinecraftForge.EVENT_BUS.post(new LivingEvent.LivingTickEvent(this));
        ForgeEventFactory.onPlayerPostTick(this);
    }
}
