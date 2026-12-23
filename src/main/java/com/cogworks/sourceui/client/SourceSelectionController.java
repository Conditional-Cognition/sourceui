package com.cogworks.sourceui.client;

import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import org.lwjgl.glfw.GLFW;

@EventBusSubscriber(modid = "sourceui", value = Dist.CLIENT)
public final class SourceSelectionController {

    private static final int MENU_TIMEOUT_TICKS = 60;

    private static int focusedBucket = -1;
    private static int focusedRow = 0;
    private static int selectorTicksLeft = 0;

    private SourceSelectionController() {}

    public static boolean isMenuOpen() {
        return selectorTicksLeft > 0 && focusedBucket >= 1 && focusedBucket <= 6;
    }

    public static int getFocusedBucket() {
        return focusedBucket;
    }

    public static int getFocusedRow() {
        return focusedRow;
    }

    @SubscribeEvent
    public static void onClientTickPre(ClientTickEvent.Pre event) {
        if (!isNormalMode()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null) return;

        for (var key : mc.options.keyHotbarSlots) {
            while (key.consumeClick()) {
            }
            key.setDown(false);
        }

        while (SourceBlockSwitcher.CYCLE_BLOCKS_KEY.consumeClick()) {
            SourceBlockSwitcher.openSelector(mc, SourceBlockSwitcher.SelectorMode.FULL_INVENTORY);
        }
    }

    @SubscribeEvent
    public static void onClientTickPost(ClientTickEvent.Post event) {
        if (!isNormalMode()) {
            resetMenu();
            return;
        }
        if (selectorTicksLeft > 0) {
            selectorTicksLeft--;
            if (selectorTicksLeft == 0) {
                confirmSelection();
            }
        }
    }

    @SubscribeEvent
    public static void onMouseButtonPre(InputEvent.MouseButton.Pre event) {
        if (!isNormalMode() || !isMenuOpen()) return;
        if (event.getAction() != GLFW.GLFW_PRESS) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null) return;

        if (event.getButton() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            confirmSelection();
            event.setCanceled(true);
        } else if (event.getButton() == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
            cancelSelection();
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onMouseScroll(InputEvent.MouseScrollingEvent event) {
        if (!isNormalMode()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null) return;

        double delta = event.getScrollDeltaY();
        if (delta == 0) return;

        int dir = delta > 0 ? -1 : 1;
        Map<Integer, List<SourceHudLayer.Entry>> buckets = SourceHudLayer.getBuckets(mc.player.getInventory());

        if (!isMenuOpen()) {
            focusedBucket = nextNonEmptyBucket(buckets, currentBucketForSelected(mc.player.getInventory()), dir);
            focusedRow = 0;
            selectorTicksLeft = MENU_TIMEOUT_TICKS;
        } else {
            List<SourceHudLayer.Entry> entries = buckets.getOrDefault(focusedBucket, List.of());
            if (!entries.isEmpty()) {
                int nextRow = focusedRow + dir;
                if (nextRow < 0 || nextRow >= entries.size()) {
                    focusedBucket = nextNonEmptyBucket(buckets, focusedBucket, dir);
                    List<SourceHudLayer.Entry> nextEntries = buckets.getOrDefault(focusedBucket, List.of());
                    focusedRow = (dir < 0 && !nextEntries.isEmpty()) ? nextEntries.size() - 1 : 0;
                } else {
                    focusedRow = nextRow;
                }
            } else {
                focusedBucket = nextNonEmptyBucket(buckets, focusedBucket, dir);
                focusedRow = 0;
            }
            selectorTicksLeft = MENU_TIMEOUT_TICKS;
        }

        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onKeyInput(InputEvent.Key event) {
        if (!isNormalMode()) return;
        if (event.getAction() != GLFW.GLFW_PRESS) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null) return;

        int bucket = keyToBucket(mc, event.getKey(), event.getScanCode());
        if (bucket == -1) return;

        Map<Integer, List<SourceHudLayer.Entry>> buckets = SourceHudLayer.getBuckets(mc.player.getInventory());
        List<SourceHudLayer.Entry> entries = buckets.getOrDefault(bucket, List.of());
        if (entries.isEmpty()) return;

        if (isMenuOpen() && focusedBucket == bucket) {
            focusedRow = (focusedRow + 1) % entries.size();
        } else {
            focusedBucket = bucket;
            focusedRow = 0;
        }
        selectorTicksLeft = MENU_TIMEOUT_TICKS;
    }

    public static void confirmSelection() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.gameMode == null || mc.getConnection() == null || focusedBucket == -1) {
            resetMenu();
            return;
        }

        Inventory inv = mc.player.getInventory();
        List<SourceHudLayer.Entry> entries = SourceHudLayer.getBuckets(inv).getOrDefault(focusedBucket, List.of());
        if (!entries.isEmpty()) {
            int clampedRow = Math.min(focusedRow, entries.size() - 1);
            int targetSlot = entries.get(clampedRow).slot();

            if (targetSlot == SourceBlockSwitcher.VIRTUAL_BLOCK_SELECTOR_SLOT) {
                resetMenu();
                SourceBlockSwitcher.openSelector(mc, SourceBlockSwitcher.SelectorMode.BLOCK_FIRST);
                return;
            }
            SourceBlockSwitcher.equipInventorySlot(mc, inv, targetSlot);
        }

        resetMenu();
    }

    public static void cancelSelection() {
        resetMenu();
    }

    private static void resetMenu() {
        focusedBucket = -1;
        focusedRow = 0;
        selectorTicksLeft = 0;
    }

    private static int keyToBucket(Minecraft mc, int key, int scanCode) {
        for (int i = 0; i < 6; i++) {
            if (mc.options.keyHotbarSlots[i].matches(key, scanCode)) {
                return i + 1;
            }
        }
        return switch (key) {
            case GLFW.GLFW_KEY_1 -> 1;
            case GLFW.GLFW_KEY_2 -> 2;
            case GLFW.GLFW_KEY_3 -> 3;
            case GLFW.GLFW_KEY_4 -> 4;
            case GLFW.GLFW_KEY_5 -> 5;
            case GLFW.GLFW_KEY_6 -> 6;
            default -> -1;
        };
    }

    private static int currentBucketForSelected(Inventory inv) {
        var stack = inv.getItem(inv.selected);
        return stack.isEmpty() ? 6 : BucketedUIClassifier.classify(stack);
    }

    private static int nextNonEmptyBucket(Map<Integer, List<SourceHudLayer.Entry>> buckets, int current, int dir) {
        int start = (current < 1 || current > 6) ? 1 : current;
        for (int step = 1; step <= 6; step++) {
            int candidate = ((start - 1 + step * dir) % 6 + 6) % 6 + 1;
            if (!buckets.getOrDefault(candidate, List.of()).isEmpty()) {
                return candidate;
            }
        }
        return start;
    }

    private static boolean isNormalMode() {
        return ClientConfig.SPEC.isLoaded() && ClientConfig.MODE.get() == ClientConfig.SourceUIMode.NORMAL;
    }
}