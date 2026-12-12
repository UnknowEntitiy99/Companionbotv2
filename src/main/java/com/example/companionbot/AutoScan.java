package com.example.companionbot;

import io.netty.buffer.Unpooled;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.game.ServerboundCustomPayloadPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Oyuna girince modlarin donusum/guc tuslarini kendisi "basar"; sunucu paketleri kaydedip yutar. */
@Mod.EventBusSubscriber(modid = CompanionMod.ID, value = Dist.CLIENT)
public class AutoScan {
    private record Job(KeyMapping key, String mod, String action) { }

    private static final Pattern POWER = Pattern.compile("(action|ability|skill|power)(key)?([1-9])");
    private static final Deque<Job> QUEUE = new ArrayDeque<>();
    private static Job current;
    private static int wait = -1, step;

    @SubscribeEvent
    public static void login(ClientPlayerNetworkEvent.LoggingIn e) {
        QUEUE.clear();
        current = null;
        wait = 200;
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (e.phase != TickEvent.Phase.END || mc.player == null) return;
        if (current != null) {
            step++;
            if (step == 3) current.key.setDown(false);
            if (step >= 8) {
                mark("end");
                if (mc.screen != null) mc.setScreen(null);
                current = null;
            }
            return;
        }
        if (mc.screen != null) return;
        if (wait > 0) {
            wait--;
        } else if (wait == 0) {
            wait = -1;
            collect(mc);
        } else if (!QUEUE.isEmpty()) {
            current = QUEUE.poll();
            step = 0;
            mark("begin|" + current.mod + "|" + current.action);
            current.key.setDown(true);
            click(current.key);
        }
    }

    private static void collect(Minecraft mc) {
        for (KeyMapping key : mc.options.keyMappings) {
            String action = classify(key.getName());
            if (action == null) action = classify(I18n.get(key.getName()));
            if (action == null) continue;
            String owner = ModList.get().getMods().stream().map(m -> m.getModId())
                    .filter(id -> !id.equals("minecraft") && !id.equals("forge") && !id.equals(CompanionMod.ID))
                    .filter(id -> key.getName().contains(id) || key.getCategory().contains(id))
                    .findFirst().orElse(null);
            if (owner != null) QUEUE.add(new Job(key, owner, action));
        }
    }

    private static String classify(String text) {
        String s = text.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "")
                .replace("one", "1").replace("two", "2").replace("three", "3");
        if (s.contains("detransform") || s.contains("untransform") || s.contains("renounce")) return "geri";
        if (s.contains("transform")) return "donus";
        Matcher m = POWER.matcher(s);
        return m.find() ? "guc" + m.group(3) : null;
    }

    /** consumeClick() kullanan modlar icin tek tiklama sayaci. */
    private static void click(KeyMapping key) {
        try {
            for (Field f : KeyMapping.class.getDeclaredFields()) {
                if (f.getType() == int.class && !Modifier.isStatic(f.getModifiers())) {
                    f.setAccessible(true);
                    f.setInt(key, 1);
                }
            }
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static void mark(String text) {
        var connection = Minecraft.getInstance().getConnection();
        if (connection == null) return;
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        buf.writeUtf(text);
        connection.send(new ServerboundCustomPayloadPacket(new ResourceLocation(CompanionMod.ID, "scan"), buf));
    }
}
