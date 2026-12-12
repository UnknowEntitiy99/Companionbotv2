package com.example.companionbot;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.List;
import java.util.Locale;

public class BotCommands {
    public static void register(CommandDispatcher<CommandSourceStack> d) {
        var bot = Commands.literal("bot");
        for (String word : new String[]{"savas", "saldir", "takip", "bekle", "git", "canta", "durum",
                "kullan", "hafiza", "ogren", "ara"}) {
            bot.then(Commands.literal(word).executes(c -> exec(c.getSource(), word)));
        }
        bot.then(Commands.literal("donus").executes(c -> exec(c.getSource(), "donus"))
                .then(Commands.argument("isim", StringArgumentType.greedyString())
                        .executes(c -> exec(c.getSource(), "donus " + StringArgumentType.getString(c, "isim")))));
        bot.then(Commands.literal("geri").executes(c -> exec(c.getSource(), "geri donus"))
                .then(Commands.literal("donus").executes(c -> exec(c.getSource(), "geri donus"))));
        for (String word : new String[]{"al", "tut", "tak"}) {
            bot.then(Commands.literal(word).then(Commands.argument("esya", StringArgumentType.greedyString())
                    .suggests((c, b) -> SharedSuggestionProvider.suggestResource(ForgeRegistries.ITEMS.getKeys(), b))
                    .executes(c -> exec(c.getSource(), word + " " + StringArgumentType.getString(c, "esya")))));
        }
        for (int n = 1; n <= 3; n++) {
            String key = "guc" + n;
            bot.then(Commands.literal(key).executes(c -> exec(c.getSource(), key)));
        }
        // "ogret", "rol", "unut" ve sohbetteki diger ifadeler
        bot.then(Commands.argument("komut", StringArgumentType.greedyString())
                .executes(c -> exec(c.getSource(), StringArgumentType.getString(c, "komut"))));
        d.register(bot);
    }

    private static int exec(CommandSourceStack source, String text)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = source.getPlayerOrException();
        if (run(p, text)) return 1;
        p.sendSystemMessage(Component.literal("Bilinmeyen komut veya yakinda senin botun yok."));
        return 0;
    }

    public static void chat(ServerPlayer player, String text) {
        run(player, text);
    }

    private static String normalize(String s) {
        return s.trim().toLowerCase(new Locale("tr", "TR"))
                .replace('ı', 'i').replace('ö', 'o').replace('ü', 'u')
                .replace('ş', 's').replace('ç', 'c').replace('ğ', 'g')
                .replaceAll("[!.?]+$", "").replaceAll("\\s+", " ");
    }

    private static boolean run(ServerPlayer player, String raw) {
        String text = normalize(raw);
        List<CompanionEntity> bots = player.serverLevel().getEntitiesOfClass(CompanionEntity.class,
                player.getBoundingBox().inflate(64), b -> b.isAlive() && b.isOwner(player));
        if (bots.isEmpty()) {
            if (text.startsWith("donus")) player.sendSystemMessage(Component.literal(
                    "Yakinda senin botun yok. Bota bos elle sag tikla veya yeniden cagir."));
            return false;
        }
        CompanionEntity first = bots.get(0);
        String[] w = text.split(" ");

        if (w[0].equals("ogret") && w.length == 2) {
            if (!w[1].matches("donus|geri|guc[1-9]")) return false;
            if (CompanionMod.TEACH_NEEDS_OP.get() && !player.hasPermissions(2)) {
                player.sendSystemMessage(Component.literal("Ogretmek icin OP gerekli."));
            } else PacketRecorder.start(player, w[1]);
            return true;
        }
        if (w[0].equals("rol") && w.length == 2) {
            if (!w[1].matches("transform|weapon") || player.getMainHandItem().isEmpty()) return false;
            first.learn(player, player.getMainHandItem());
            if (CompanionMod.TEACH_NEEDS_OP.get() && !player.hasPermissions(2)) return true;
            BotMemory m = BotMemory.get(player.server);
            m.section(player.getUUID(), "roles").putString(w[1],
                    String.valueOf(ForgeRegistries.ITEMS.getKey(player.getMainHandItem().getItem())));
            m.setDirty();
            return true;
        }
        if (w[0].equals("ara")) {
            String name = text.length() > 4 ? text.substring(4) : "";
            // Bos aramada takilabilen tum mod esyalarini listele.
            List<String> ids = name.isEmpty()
                    ? ForgeRegistries.ITEMS.getKeys().stream()
                        .filter(k -> !k.getNamespace().equals("minecraft")
                                && new net.minecraft.world.item.ItemStack(ForgeRegistries.ITEMS.getValue(k))
                                .getTags().anyMatch(t -> t.location().getNamespace().equals("curios")))
                        .map(Object::toString).sorted().toList()
                    : CompanionEntity.search(name, false);
            player.sendSystemMessage(Component.literal(ids.size() + " sonuc: "
                    + String.join(", ", ids.subList(0, Math.min(40, ids.size())))));
            return true;
        }
        if (w[0].matches("al|tut|tak") && w.length > 1) {
            String name = text.substring(w[0].length() + 1);
            String found = w[0].equals("tak") ? CompanionEntity.find(name, true) : "";
            if (found.isEmpty()) found = CompanionEntity.find(name, false);
            String id = found.isEmpty() ? name : found;
            switch (w[0]) {
                case "al" -> first.give(id);
                case "tut" -> first.equip(id);
                default -> first.wear(id);
            }
            return true;
        }
        if (w[0].equals("donus") && w.length > 1 && !text.equals("donus yap")) {
            String name = text.substring(6);
            bots.forEach(b -> b.transform(name));
            return true;
        }
        if (w[0].equals("unut") && w.length == 2) {
            BotMemory m = BotMemory.get(player.server);
            for (String s : new String[]{"items", "macros", "roles"}) m.section(player.getUUID(), s).remove(w[1]);
            m.setDirty();
            return true;
        }

        switch (text) {
            case "ogren" -> first.learn(player, player.getMainHandItem());
            case "hafiza" -> {
                BotMemory m = BotMemory.get(player.server);
                player.sendSystemMessage(Component.literal(
                        "Esyalar: " + m.section(player.getUUID(), "items").getAllKeys()
                        + "\nRoller: " + m.section(player.getUUID(), "roles")
                        + "\nTuslar: " + m.section(player.getUUID(), "macros").getAllKeys()));
            }
            case "canta" -> first.openBag(player);
            case "durum" -> first.status();
            case "donus", "donus yap" -> bots.forEach(b -> b.transform(""));
            case "geri donus", "geri don" -> bots.forEach(CompanionEntity::detransform);
            case "kullan" -> bots.forEach(CompanionEntity::useHeld);
            case "guc 1 kullan", "guc 1", "guc1" -> bots.forEach(b -> b.power(1));
            case "guc 2 kullan", "guc 2", "guc2" -> bots.forEach(b -> b.power(2));
            case "guc 3 kullan", "guc 3", "guc3" -> bots.forEach(b -> b.power(3));
            case "savas" -> bots.forEach(b -> b.fight(null));
            case "suna saldir", "saldir" -> {
                LivingEntity target = looking(player);
                if (target == null) player.sendSystemMessage(Component.literal("Bir hedefe bak."));
                else bots.forEach(b -> b.fight(target));
            }
            case "takip", "takip et", "gel" ->
                    bots.forEach(b -> b.command(CompanionEntity.Mode.FOLLOW, b.blockPosition()));
            case "bekle", "dur" -> bots.forEach(b -> b.command(CompanionEntity.Mode.STAY, b.blockPosition()));
            case "git", "oraya git" -> {
                HitResult hit = player.pick(48, 1, false);
                if (hit.getType() == HitResult.Type.BLOCK) {
                    var pos = net.minecraft.core.BlockPos.containing(hit.getLocation()).above();
                    bots.forEach(b -> b.command(CompanionEntity.Mode.GOTO, pos));
                }
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    private static LivingEntity looking(ServerPlayer p) {
        Vec3 start = p.getEyePosition();
        Vec3 end = start.add(p.getViewVector(1).scale(48));
        HitResult wall = p.pick(48, 1, false);
        if (wall.getType() != HitResult.Type.MISS) end = wall.getLocation();
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(p, start, end,
                new AABB(start, end).inflate(1), e -> e instanceof LivingEntity && e.isAlive(),
                start.distanceToSqr(end));
        return hit == null ? null : (LivingEntity) hit.getEntity();
    }
}
