package com.cogworks.sourceui.client;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import org.lwjgl.glfw.GLFW;

@SuppressWarnings("removal")
@EventBusSubscriber(modid = "sourceui", bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class SourceBlockSwitcher {

public enum SelectorMode {
        FULL_INVENTORY,
        BLOCK_FIRST
    }

    public static boolean isPlaceable(ItemStack stack) {
        return !stack.isEmpty() && stack.getItem() instanceof BlockItem;
    }

    public static List<Integer> findAllInventorySlots(Inventory inv) {
        List<Integer> slots = new ArrayList<>();
        for (int i = 0; i < inv.items.size(); i++) {
            if (!inv.items.get(i).isEmpty()) {
                slots.add(i);
            }
        }
        return slots;
    }

    public static void openSelector(Minecraft mc) {
        openSelector(mc, SelectorMode.FULL_INVENTORY);
    }

    public static void openSelector(Minecraft mc, SelectorMode mode) {
        if (mc.player == null || mc.screen != null) return;
        List<Integer> slots = findAllInventorySlots(mc.player.getInventory());
        if (slots.isEmpty()) return;
        mc.setScreen(new BlockSelectorScreen(slots, mode));
    }

    public static final int VIRTUAL_BLOCK_SELECTOR_SLOT = -10;

    public static final KeyMapping CYCLE_BLOCKS_KEY = new KeyMapping(
        "key.sourceui.cycle_blocks",
        InputConstants.Type.KEYSYM,
        GLFW.GLFW_KEY_H,
        "key.categories.sourceui"
    );

    private static int lastSlot = -1;

    private SourceBlockSwitcher() {}

    @SubscribeEvent
    public static void onRegisterKeys(RegisterKeyMappingsEvent event) {
        event.register(CYCLE_BLOCKS_KEY);
    }

    public static boolean isBucket5FunctionalBlock(ItemStack stack) {
        if (stack.isEmpty() || !(stack.getItem() instanceof BlockItem)) return false;
        return BucketedUIClassifier.classify(stack) == 5;
    }

    public static boolean isExtraSelectorCandidate(ItemStack stack) {
        if (stack.isEmpty()) return false;
        int bucket = BucketedUIClassifier.classify(stack);
        if (bucket == 5 || stack.has(net.minecraft.core.component.DataComponents.FOOD)) return false;
        return bucket == 6 || stack.getItem() instanceof BlockItem;
    }

    public static List<Integer> findSelectorSlots(Inventory inv) {
        List<Integer> slots = new ArrayList<>();
        for (int i = 0; i < inv.items.size(); i++) {
            ItemStack stack = inv.items.get(i);
            if (isExtraSelectorCandidate(stack)) {
                slots.add(i);
            }
        }
        return slots;
    }

    public static ItemStack getRepresentativeItem(Inventory inv) {
        List<Integer> slots = findSelectorSlots(inv);
        if (slots.isEmpty()) return ItemStack.EMPTY;
        if (lastSlot >= 0 && lastSlot < inv.items.size() && slots.contains(lastSlot)) {
            return inv.getItem(lastSlot);
        }
        return inv.getItem(slots.get(0));
    }

    public static void setLastSlot(int slot) {
        lastSlot = slot;
    }

    public static void equipInventorySlot(Minecraft mc, Inventory inv, int targetSlot) {
        if (mc.gameMode == null || mc.getConnection() == null) return;
        if (targetSlot >= 0 && targetSlot < 9) {
            inv.selected = targetSlot;
            mc.getConnection().send(new ServerboundSetCarriedItemPacket(targetSlot));
        } else if (targetSlot >= 9 && targetSlot < 36) {
            int hotbarSlot = inv.selected;
            mc.gameMode.handleInventoryMouseClick(
                mc.player.inventoryMenu.containerId,
                targetSlot,
                hotbarSlot,
                ClickType.SWAP,
                mc.player
            );
            mc.getConnection().send(new ServerboundSetCarriedItemPacket(hotbarSlot));
        }
    }
}