package com.example.companionbot;

import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import io.netty.channel.Channel;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.Connection;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundCustomPayloadPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;

import java.lang.reflect.Field;
import java.util.Set;

/** Sahibin bir tusa basinca gonderdigi mod paketlerini 5 saniye boyunca kaydeder. */
public class PacketRecorder extends ChannelInboundHandlerAdapter {
    private static final String NAME = "companionbot_recorder";
    private static final Set<String> IGNORED = Set.of("minecraft", "forge", "fml", "curios");

    private final ServerPlayer player;
    private ListTag packets = new ListTag();
    private String target; // null: kayit yok
    private boolean swallow;

    private PacketRecorder(ServerPlayer player) {
        this.player = player;
    }

    /** Oyuncunun baglantisina pasif dinleyiciyi takar. */
    public static PacketRecorder install(ServerPlayer player) {
        try {
            Connection connection = byType(ServerGamePacketListenerImpl.class, player.connection, Connection.class);
            Channel channel = byType(Connection.class, connection, Channel.class);
            PacketRecorder old = (PacketRecorder) channel.pipeline().get(NAME);
            if (old != null) return old;
            PacketRecorder recorder = new PacketRecorder(player);
            channel.pipeline().addBefore("packet_handler", NAME, recorder);
            return recorder;
        } catch (ReflectiveOperationException e) {
            player.sendSystemMessage(Component.literal("Tus dinleyici kurulamadi: " + e));
            return null;
        }
    }

    /** Yedek yol: otomatik tarama bir tusu bulamazsa elle kayit. */
    public static void start(ServerPlayer player, String macro) {
        PacketRecorder r = install(player);
        if (r == null) return;
        try {
            Connection connection = byType(ServerGamePacketListenerImpl.class, player.connection, Connection.class);
            Channel channel = byType(Connection.class, connection, Channel.class);
            channel.eventLoop().execute(() -> r.begin(macro, false));
            channel.eventLoop().schedule(r::end, 5, java.util.concurrent.TimeUnit.SECONDS);
            player.sendSystemMessage(Component.literal("5 saniye icinde ilgili tusa bir kez bas."));
        } catch (ReflectiveOperationException e) {
            player.sendSystemMessage(Component.literal("Kayit baslatilamadi: " + e));
        }
    }

    private static <T> T byType(Class<?> owner, Object target, Class<T> type) throws ReflectiveOperationException {
        for (Field f : owner.getDeclaredFields()) {
            if (f.getType() == type) {
                f.setAccessible(true);
                return type.cast(f.get(target));
            }
        }
        throw new NoSuchFieldException(type.getName());
    }

    private void begin(String macro, boolean block) {
        target = macro;
        swallow = block;
        packets = new ListTag();
    }

    private void end() {
        if (target == null) return;
        String name = target;
        ListTag done = packets;
        target = null;
        swallow = false;
        if (done.isEmpty() || name.isEmpty()) return;
        player.server.execute(() -> {
            BotMemory memory = BotMemory.get(player.server);
            CompoundTag macros = memory.section(player.getUUID(), "macros");
            macros.put(name, done);
            macros.put(name.substring(name.indexOf('/') + 1), done.copy());
            memory.setDirty();
            player.sendSystemMessage(Component.literal("[Bot] Ogrendim: " + name));
        });
    }

    @Override
    public void channelRead(ChannelHandlerContext ctx, Object msg) throws Exception {
        if (msg instanceof ServerboundCustomPayloadPacket p) {
            FriendlyByteBuf data = p.getData();
            byte[] bytes = ByteBufUtil.getBytes(data, data.readerIndex(), data.readableBytes());
            if (p.getIdentifier().getNamespace().equals(CompanionMod.ID)) {
                String[] m = new FriendlyByteBuf(Unpooled.wrappedBuffer(bytes)).readUtf().split("\\|");
                boolean allowed = !CompanionMod.TEACH_NEEDS_OP.get() || player.hasPermissions(2);
                if (m[0].equals("end")) end();
                // Izin yoksa da paketi yutariz (oyuncu donusmesin) ama kaydetmeyiz.
                else if (m.length == 3) begin(allowed ? m[1] + "/" + m[2] : "", true);
                return;
            }
            if (target != null && !IGNORED.contains(p.getIdentifier().getNamespace()) && packets.size() < 16) {
                CompoundTag tag = new CompoundTag();
                tag.putString("channel", p.getIdentifier().toString());
                tag.putByteArray("data", bytes);
                packets.add(tag);
                // Tarama sirasinda paket sunucuya ulasmaz: sen donusmezsin.
                if (swallow) return;
            }
        }
        super.channelRead(ctx, msg);
    }
}
