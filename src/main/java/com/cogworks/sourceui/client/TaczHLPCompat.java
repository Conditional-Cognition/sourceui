package com.cogworks.sourceui.client;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

public final class TaczHLPCompat {
    private TaczHLPCompat() {}

    public static int classify(ItemStack stack) {
        CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
        if (customData != null) {
            CompoundTag tag = customData.copyTag();
            if (tag.contains("GunId")) {
                String gunId = tag.getString("GunId");
                String path = gunId.contains(":") ? gunId.substring(gunId.indexOf(':') + 1) : gunId;
                int bucket = classifyWeaponPath(path);
                if (bucket != -1) return bucket;
            }
        }

        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if ("hl2arsenal".equals(id.getNamespace())) {
            return classifyWeaponPath(id.getPath());
        }

        return -1;
    }

    private static int classifyWeaponPath(String path) {
        // Bucket 1: Melee
        if (path.contains("crowbar") || path.contains("stunstick")) {
            return 1;
        }
        // Bucket 2: Pistols / Revolvers
        if (path.contains("pistol") || path.contains("usp") || path.contains("9mm")
                || path.contains("357") || path.contains("500") 
                || path.contains("magnum") || path.contains("revolver") 
                || path.contains("python") || path.contains("taurus")) {
            return 2;
        }
        // Bucket 3: SMGs, Rifles, Shotguns, Crossbows
        if (path.contains("smg") || path.contains("mp7") || path.contains("mp5")
                || path.contains("ar2") || path.contains("pulse")
                || path.contains("shotgun") || path.contains("spas")
                || path.contains("crossbow")) {
            return 3;
        }
        // Bucket 4: Heavy, Explosives, Gravity Gun, Energy Weapons
        if (path.contains("rpg") || path.contains("rocket")
                || path.contains("gravity") || path.contains("physcannon")
                || path.contains("grenade") || path.contains("satchel") || path.contains("tripmine")
                || path.contains("snark") || path.contains("bugbait")
                || path.contains("tau") || path.contains("gauss") || path.contains("gluon")) {
            return 4;
        }
        return -1;
    }
}
