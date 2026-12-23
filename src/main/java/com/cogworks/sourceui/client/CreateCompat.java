package com.cogworks.sourceui.client;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public final class CreateCompat {
    private static final String CREATE_NAMESPACE = "create";

    private CreateCompat() {}

    public static int classify(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return -1;
        }

        Item item = stack.getItem();

        // 1. Safe instanceof checks (guarded so missing Create classes won't crash at load time)
        int classBucket = classifyByInstance(item);
        if (classBucket != -1) {
            return classBucket;
        }

        // 2. Registry ID / namespace fallback (handles wrenches, addons, or re-mapped items)
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
        if (id == null) {
            return -1;
        }

        if (isWrenchId(id)) {
            return 1;
        }

        if (CREATE_NAMESPACE.equals(id.getNamespace())) {
            return classifyCreatePath(id.getPath());
        }

        return -1;
    }

    private static int classifyByInstance(Item item) {
        try {
            if (item instanceof com.simibubi.create.content.equipment.wrench.WrenchItem) {
                return 1;
            }
            if (item instanceof com.simibubi.create.content.equipment.tool.CardboardSwordItem) {
                return 1;
            }
            if (item instanceof com.simibubi.create.content.equipment.potatoCannon.PotatoCannonItem) {
                return 3;
            }
            if (item instanceof com.simibubi.create.content.equipment.extendoGrip.ExtendoGripItem) {
                return 4;
            }
            if (item instanceof com.simibubi.create.content.equipment.symmetryWand.SymmetryWandItem) {
                return 4;
            }
        } catch (NoClassDefFoundError ignored) {
            // Create isn't loaded or class layout differs; fall back to ID checks.
        }
        return -1;
    }

    private static boolean isWrenchId(ResourceLocation id) {
        String path = id.getPath();
        return (CREATE_NAMESPACE.equals(id.getNamespace()) && "wrench".equals(path))
                || path.endsWith("_wrench")
                || path.contains("multiwrench");
    }

    private static int classifyCreatePath(String path) {
        // Bucket 1: Wrenches & melee/utility hand tools
        if ("wrench".equals(path) || path.contains("wrench") || path.contains("cardboard_sword")) {
            return 1;
        }
        // Bucket 2: Sidearms / compact utility devices (adjust to your SourceUI HUD layout)
        if (path.contains("schematic_and_quill") || path.contains("clipboard") || path.contains("filter")) {
            return 2;
        }
        // Bucket 3: Ranged / active tools
        if (path.contains("potato_cannon") || path.contains("linked_controller") || path.contains("redstone_link")) {
            return 3;
        }
        // Bucket 4: Heavy / reach / world-shaping tools
        if (path.contains("extendo_grip") || path.contains("wand_of_symmetry") || path.contains("toolbox")) {
            return 4;
        }
        return -1;
    }
}