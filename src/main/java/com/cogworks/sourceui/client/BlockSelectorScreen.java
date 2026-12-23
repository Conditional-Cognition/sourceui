package com.cogworks.sourceui.client;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

public class BlockSelectorScreen extends Screen {

    private static final int SLOT_SIZE = 22;
    private static final int GAP = 4;
    private static final int COLS = 6;

    private final List<Integer> slots;
    private final SourceBlockSwitcher.SelectorMode mode;
    private int hoveredIndex = -1;

    public BlockSelectorScreen(List<Integer> slots) {
        this(slots, SourceBlockSwitcher.SelectorMode.FULL_INVENTORY);
    }

    public BlockSelectorScreen(List<Integer> slots, SourceBlockSwitcher.SelectorMode mode) {
        super(Component.translatable("screen.sourceui.block_selector"));
        this.slots = slots;
        this.mode = mode;
    }

    private boolean isSlotEnabled(ItemStack stack) {
        if (stack.isEmpty()) return false;
        return mode == SourceBlockSwitcher.SelectorMode.FULL_INVENTORY
            || SourceBlockSwitcher.isPlaceable(stack);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;

        Inventory inv = mc.player.getInventory();
        int rows = Math.max(1, (slots.size() + COLS - 1) / COLS);
        int panelW = COLS * SLOT_SIZE + (COLS - 1) * GAP + 16;
        int panelH = rows * SLOT_SIZE + (rows - 1) * GAP + 28;
        int startX = (this.width - panelW) / 2;
        int startY = (this.height - panelH) / 2;

        graphics.fill(startX, startY, startX + panelW, startY + panelH, 0xCC111111);
        graphics.renderOutline(startX, startY, panelW, panelH, 0xFFFFAA00);
        graphics.drawString(this.font, this.title, startX + 8, startY + 6, 0xFFFFAA00, false);

        hoveredIndex = -1;
        int gridX = startX + 8;
        int gridY = startY + 20;

        for (int i = 0; i < slots.size(); i++) {
            int col = i % COLS;
            int row = i / COLS;
            int x = gridX + col * (SLOT_SIZE + GAP);
            int y = gridY + row * (SLOT_SIZE + GAP);

            ItemStack stack = inv.getItem(slots.get(i));
            boolean enabled = isSlotEnabled(stack);
            boolean hovered = mouseX >= x && mouseX < x + SLOT_SIZE && mouseY >= y && mouseY < y + SLOT_SIZE;
            if (hovered) {
                hoveredIndex = i;
            }

            int bg = !enabled ? 0x44111111 : (hovered ? 0xCCFFAA00 : 0xAA2A2A2A);
            graphics.fill(x, y, x + SLOT_SIZE, y + SLOT_SIZE, bg);

            if (!stack.isEmpty()) {
                graphics.renderItem(stack, x + 3, y + 3);
                graphics.renderItemDecorations(this.font, stack, x + 3, y + 3);
            }

            if (enabled) {
                graphics.renderOutline(x, y, SLOT_SIZE, SLOT_SIZE, hovered ? 0xFFFFDD55 : 0x88FFAA00);
            } else {
                graphics.fill(x, y, x + SLOT_SIZE, y + SLOT_SIZE, 0xBB111111);
            }
        }

        if (hoveredIndex >= 0 && hoveredIndex < slots.size()) {
            ItemStack hoveredStack = inv.getItem(slots.get(hoveredIndex));
            if (!hoveredStack.isEmpty()) {
                graphics.renderTooltip(this.font, hoveredStack, mouseX, mouseY);
            }
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && hoveredIndex >= 0 && hoveredIndex < slots.size()) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null) {
                int slot = slots.get(hoveredIndex);
                ItemStack stack = mc.player.getInventory().getItem(slot);
                if (!isSlotEnabled(stack)) {
                    return true;
                }
                SourceBlockSwitcher.setLastSlot(slot);
                SourceBlockSwitcher.equipInventorySlot(mc, mc.player.getInventory(), slot);
            }
            this.onClose();
            return true;
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
            this.onClose();
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (SourceBlockSwitcher.CYCLE_BLOCKS_KEY.matches(keyCode, scanCode) || keyCode == GLFW.GLFW_KEY_ESCAPE) {
            this.onClose();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}