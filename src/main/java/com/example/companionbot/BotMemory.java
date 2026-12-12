package com.example.companionbot;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.UUID;

/** Sahip UUID'sine bagli kalici hafiza: items (id -> ItemStack), roles (rol -> id), macros (ad -> paketler). */
public class BotMemory extends SavedData {
    private final CompoundTag root;

    private BotMemory(CompoundTag root) {
        this.root = root;
    }

    public static BotMemory get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                tag -> new BotMemory(tag.getCompound("data")),
                () -> new BotMemory(new CompoundTag()), "companionbot_memory");
    }

    public CompoundTag section(UUID owner, String name) {
        CompoundTag o = child(root, owner.toString());
        return child(o, name);
    }

    private static CompoundTag child(CompoundTag parent, String key) {
        if (!parent.contains(key)) parent.put(key, new CompoundTag());
        return parent.getCompound(key);
    }

    public void learn(UUID owner, String id, ItemStack stack) {
        ItemStack copy = stack.copy();
        copy.setCount(1);
        section(owner, "items").put(id, copy.save(new CompoundTag()));
        setDirty();
    }

    /** Mod kaldirilmissa bos doner. */
    public ItemStack recall(UUID owner, String id) {
        CompoundTag items = section(owner, "items");
        return items.contains(id) ? ItemStack.of(items.getCompound(id)) : ItemStack.EMPTY;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.put("data", root);
        return tag;
    }
}
