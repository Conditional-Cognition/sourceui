package com.cogworks.sourceui.client;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

@SuppressWarnings("removal")
@EventBusSubscriber(modid = "sourceui", bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class SourceHudLayer {

    public record Entry(int slot, ItemStack stack) {}

    private record HazardAlert(ResourceLocation icon, Component title, Component subtitle, int color) {}

    private static final ResourceLocation FIRE_ICON =
        ResourceLocation.fromNamespaceAndPath("sourceui", "textures/gui/fire.png");
    private static final ResourceLocation OXYGEN_ICON =
        ResourceLocation.fromNamespaceAndPath("sourceui", "textures/gui/oxygen.png");
    private static final ResourceLocation POISON_ICON =
        ResourceLocation.fromNamespaceAndPath("sourceui", "textures/gui/poison.png");
    private static final ResourceLocation WITHERING_ICON =
        ResourceLocation.fromNamespaceAndPath("sourceui", "textures/gui/withering.png");

    private static final Comparator<Entry> ENTRY_SORTER = Comparator
        .comparingInt((Entry e) -> e.stack().getRarity().ordinal()).reversed()
        .thenComparing(e -> e.stack().getHoverName().getString())
        .thenComparingInt(Entry::slot);

    private static final ResourceLocation ARMOR_ICON =
        ResourceLocation.fromNamespaceAndPath("sourceui", "textures/gui/armor.png");
    private static final ResourceLocation HEALTH_ICON =
        ResourceLocation.fromNamespaceAndPath("sourceui", "textures/gui/health.png");
    private static final ResourceLocation HEALTH_LOW_ICON =
        ResourceLocation.fromNamespaceAndPath("sourceui", "textures/gui/health_low.png");
    private static final ResourceLocation HEALTH_OVERH_ICON =
        ResourceLocation.fromNamespaceAndPath("sourceui", "textures/gui/health_overh.png");
    private static final ResourceLocation HUNGER_ICON =
        ResourceLocation.fromNamespaceAndPath("sourceui", "textures/gui/hunger.png");
    private static final ResourceLocation HUNGER_LOW_ICON =
        ResourceLocation.fromNamespaceAndPath("sourceui", "textures/gui/hunger_low.png");
    private static final ResourceLocation HUNGER_SATURATION_ICON =
        ResourceLocation.fromNamespaceAndPath("sourceui", "textures/gui/hunger_saturation.png");

    private static Map<Integer, List<Entry>> cachedBuckets = Map.of();
    private static int lastInvHash = 0;

    private static int oxygenHoldTicks = 0;
    private static boolean wasSubmergedOrLowAir = false;

    @SubscribeEvent
    public static void onRegisterGuiLayers(RegisterGuiLayersEvent event) {
        event.registerAbove(
            VanillaGuiLayers.HOTBAR,
            ResourceLocation.fromNamespaceAndPath("sourceui", "source_hud"),
            SourceHudLayer::render
        );
    }

    private static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        if (!ClientConfig.SPEC.isLoaded()) return;

        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null || mc.options.hideGui) return;

        ClientConfig.SourceUIMode mode = ClientConfig.MODE.get();
        if (mode == ClientConfig.SourceUIMode.MINIMAL) {
            renderMinimalHotbar(graphics, mc, player);
        } else {
            renderBucketedHud(graphics, mc, player);
        }

        renderVitalsHud(graphics, mc, player);
        renderHazardAlerts(graphics, mc, player);
    }

    private static void renderMinimalHotbar(GuiGraphics graphics, Minecraft mc, Player player) {
        int screenWidth = graphics.guiWidth();
        int slotSize = 20;
        int gap = 4;
        int totalWidth = (slotSize * 9) + (gap * 8);
        int startX = (screenWidth - totalWidth) / 2;
        int y = 10;

        for (int i = 0; i < 9; i++) {
            int x = startX + i * (slotSize + gap);
            boolean selected = player.getInventory().selected == i;

            int bgColor = selected ? 0xCCFFAA00 : 0x88111111;
            graphics.fill(x, y, x + slotSize, y + slotSize, bgColor);

            ItemStack stack = player.getInventory().getItem(i);
            if (!stack.isEmpty()) {
                graphics.renderItem(stack, x + 2, y + 2);
                graphics.renderItemDecorations(mc.font, stack, x + 2, y + 2);
            }

            graphics.drawString(mc.font, String.valueOf(i + 1), x + 2, y + slotSize + 2, selected ? 0xFFFFAA00 : 0xFFAAAAAA, false);
        }
    }

    private static void renderBucketedHud(GuiGraphics graphics, Minecraft mc, Player player) {
        Inventory inv = player.getInventory();
        Map<Integer, List<Entry>> buckets = getBuckets(inv);

        int screenWidth = graphics.guiWidth();
        int slotSize = 20;
        int gap = 4;
        int columns = 6;
        int totalWidth = (slotSize * columns) + (gap * (columns - 1));
        int startX = (screenWidth - totalWidth) / 2;
        int headerY = 10;
        int selectedSlot = inv.selected;

        boolean menuOpen = SourceSelectionController.isMenuOpen();
        int focusedBucket = SourceSelectionController.getFocusedBucket();
        int focusedRow = SourceSelectionController.getFocusedRow();

        for (int bucket = 1; bucket <= columns; bucket++) {
            int x = startX + (bucket - 1) * (slotSize + gap);
            List<Entry> entries = buckets.getOrDefault(bucket, List.of());

            boolean activeHeader = menuOpen
                ? bucket == focusedBucket
                : entries.stream().anyMatch(e -> e.slot() == selectedSlot);

            int headerBg = activeHeader ? 0xCCFFAA00 : 0x88111111;
            graphics.fill(x, headerY, x + slotSize, headerY + 12, headerBg);
            graphics.drawString(mc.font, String.valueOf(bucket), x + 6, headerY + 2, activeHeader ? 0xFF000000 : 0xFFDDDDDD, false);

            if (!menuOpen || bucket != focusedBucket) continue;

            int itemY = headerY + 15;
            for (int row = 0; row < entries.size(); row++) {
                Entry entry = entries.get(row);
                boolean highlighted = row == focusedRow;
                int bg = highlighted ? 0xCCFFAA00 : 0x77181818;
                graphics.fill(x, itemY, x + slotSize, itemY + slotSize, bg);
                graphics.renderItem(entry.stack(), x + 2, itemY + 2);
                graphics.renderItemDecorations(mc.font, entry.stack(), x + 2, itemY + 2);
                itemY += slotSize + gap;
            }
        }
    }

    public static Map<Integer, List<Entry>> getBuckets(Inventory inv) {
        ItemStack preview = SourceBlockSwitcher.getRepresentativeItem(inv);
        int hash = computeHash(inv, preview);
        if (hash == lastInvHash && !cachedBuckets.isEmpty()) {
            return cachedBuckets;
        }

        Map<Integer, List<Entry>> map = new LinkedHashMap<>();
        for (int b = 1; b <= 6; b++) {
            map.put(b, new ArrayList<>());
        }

        for (int i = 0; i < inv.items.size(); i++) {
            ItemStack stack = inv.items.get(i);
            if (stack.isEmpty()) continue;
            int bucket = BucketedUIClassifier.classify(stack);
            if (bucket == 6) {
                if (stack.has(DataComponents.FOOD)) {
                    map.get(6).add(new Entry(i, stack));
                }
                continue;
            }
            map.computeIfAbsent(bucket, k -> new ArrayList<>()).add(new Entry(i, stack));
        }

        for (List<Entry> list : map.values()) {
            list.sort(ENTRY_SORTER);
        }

        if (!preview.isEmpty()) {
            map.get(6).add(0, new Entry(SourceBlockSwitcher.VIRTUAL_BLOCK_SELECTOR_SLOT, preview));
        }

        cachedBuckets = map;
        lastInvHash = hash;
        return cachedBuckets;
    }

    private static int computeHash(Inventory inv, ItemStack preview) {
        int h = 1;
        for (int i = 0; i < inv.items.size(); i++) {
            ItemStack stack = inv.items.get(i);
            h = 31 * h + (stack.isEmpty() ? 0 : ItemStack.hashItemAndComponents(stack));
            h = 31 * h + stack.getCount();
        }
        h = 31 * h + (preview.isEmpty() ? 0 : ItemStack.hashItemAndComponents(preview));
        return h;
    }

    private static void renderVitalsHud(GuiGraphics graphics, Minecraft mc, Player player) {
        int screenWidth = graphics.guiWidth();
        int x = 12;
        int y = graphics.guiHeight() - 28;

        int maxAir = Math.max(1, player.getMaxAirSupply());
        int air = Mth.clamp(player.getAirSupply(), 0, maxAir);
        boolean needsAir = air < maxAir || player.isEyeInFluid(FluidTags.WATER);

        if (needsAir) {
            oxygenHoldTicks = 20;
            wasSubmergedOrLowAir = true;
        } else if (wasSubmergedOrLowAir && oxygenHoldTicks > 0) {
            oxygenHoldTicks--;
            if (oxygenHoldTicks == 0) {
                wasSubmergedOrLowAir = false;
            }
        }

        if (needsAir || oxygenHoldTicks > 0) {
            float ratio = needsAir ? (float) air / maxAir : 1.0f;
            boolean lowAir = needsAir && air <= (maxAir / 5);
            int barColor = lowAir ? 0xFFFF2222 : 0xFFFF9900;
            int barWidth = 68;
            int oxyY = y - 13;

            graphics.fill(x, oxyY, x + barWidth, oxyY + 7, 0x99111111);
            graphics.fill(x + 1, oxyY + 1, x + 1 + Math.round((barWidth - 2) * ratio), oxyY + 6, barColor);
            graphics.drawString(mc.font, Component.translatable("hud.sourceui.vitals.o2"), x + barWidth + 4, oxyY, barColor, false);
        }

        float baseMaxHp = (float) player.getAttributeValue(Attributes.MAX_HEALTH);
        float absorption = Math.max(0f, player.getAbsorptionAmount());
        float effectiveMaxHp = baseMaxHp > 20f ? baseMaxHp + absorption : Math.min(20f, baseMaxHp) + absorption;
        float currentHp = Math.min(player.getHealth() + absorption, effectiveMaxHp);
        int displayHp = Mth.ceil(currentHp);

        int hpPanelW = 58;
        int hpPanelH = 18;
        graphics.fill(x, y, x + hpPanelW, y + hpPanelH, 0x88111111);

        ResourceLocation healthIcon;
        int hpColor;
        if ((absorption > 0f && player.getHealth() >= baseMaxHp - 0.01f) || player.hasEffect(MobEffects.DAMAGE_RESISTANCE)) {
            healthIcon = HEALTH_OVERH_ICON;
            hpColor = 0xFFFFDD55;
        } else if (player.getHealth() <= 6f) {
            healthIcon = HEALTH_LOW_ICON;
            hpColor = 0xFFFF3333;
        } else {
            healthIcon = HEALTH_ICON;
            hpColor = 0xFFFFAA00;
        }
        graphics.blit(healthIcon, x + 4, y + 3, 0, 0, 11, 11, 11, 11);
        graphics.drawString(mc.font, String.valueOf(displayHp), x + 20, y + 5, hpColor, false);

        int armor = player.getArmorValue();
        if (armor > 0) {
            int armorX = x + hpPanelW + 6;
            int armorPanelW = 52;
            graphics.fill(armorX, y, armorX + armorPanelW, y + hpPanelH, 0x88111111);
            graphics.blit(ARMOR_ICON, armorX + 4, y + 3, 0, 0, 11, 11, 11, 11);
            graphics.drawString(mc.font, String.valueOf(armor), armorX + 20, y + 5, 0xFFFFAA00, false);
        }

        FoodData foodData = player.getFoodData();
        int foodLevel = foodData.getFoodLevel();
        float saturation = foodData.getSaturationLevel();
        boolean canSprint = foodLevel > 6 || player.isCreative() || player.getAbilities().mayfly;

        ResourceLocation hungerIcon;
        int hungerColor;
        if (!canSprint) {
            hungerIcon = HUNGER_LOW_ICON;
            hungerColor = 0xFFFF3333;
        } else if (saturation > foodLevel / 2.0f || player.hasEffect(MobEffects.SATURATION)) {
            hungerIcon = HUNGER_SATURATION_ICON;
            hungerColor = 0xFFFFDD55;
        } else {
            hungerIcon = HUNGER_ICON;
            hungerColor = 0xFFFFAA00;
        }

        int hungerPanelW = 58;
        int hungerX = screenWidth - x - hungerPanelW;
        graphics.fill(hungerX, y, hungerX + hungerPanelW, y + hpPanelH, 0x88111111);
        graphics.blit(hungerIcon, hungerX + 4, y + 3, 0, 0, 11, 11, 11, 11);
        graphics.drawString(mc.font, String.valueOf(foodLevel), hungerX + 20, y + 5, hungerColor, false);
    }

    private static void renderHazardAlerts(GuiGraphics graphics, Minecraft mc, Player player) {
        List<HazardAlert> alerts = collectHazardAlerts(player);
        if (alerts.isEmpty()) return;

        int boxWidth = 196;
        int boxHeight = 28;
        int gap = 4;
        int x = graphics.guiWidth() - boxWidth - 12;
        int y = graphics.guiHeight() - 36 - (alerts.size() * (boxHeight + gap));

        for (HazardAlert alert : alerts) {
            graphics.fill(x, y, x + boxWidth, y + boxHeight, 0xCC111111);
            graphics.fill(x, y, x + 3, y + boxHeight, alert.color());
            graphics.blit(alert.icon(), x + 7, y + 6, 0, 0, 16, 16, 16, 16);
            graphics.drawString(mc.font, alert.title(), x + 28, y + 5, alert.color(), false);
            graphics.drawString(mc.font, alert.subtitle(), x + 28, y + 16, 0xFFFFAA00, false);
            y += boxHeight + gap;
        }
    }

    private static List<HazardAlert> collectHazardAlerts(Player player) {
        List<HazardAlert> alerts = new ArrayList<>();
        Level level = player.level();

        if (player.isOnFire() || player.getRemainingFireTicks() > 0) {
            alerts.add(new HazardAlert(
                FIRE_ICON,
                Component.translatable("hud.sourceui.hazard.fire.title"),
                Component.translatable("hud.sourceui.hazard.fire.subtitle"),
                0xFFFF9900
            ));
        }

        boolean suffocating = player.getAirSupply() <= 0 || player.isInWall();
        if (suffocating) {
            alerts.add(new HazardAlert(
                OXYGEN_ICON,
                Component.translatable("hud.sourceui.hazard.oxygen.title"),
                Component.translatable("hud.sourceui.hazard.oxygen.subtitle"),
                0xFFFF2222
            ));
        }

        boolean toxin = player.hasEffect(MobEffects.POISON)
            || player.hasEffect(MobEffects.DIG_SLOWDOWN)
            || player.hasEffect(MobEffects.HUNGER)
            || player.hasEffect(MobEffects.WEAKNESS);
        if (toxin) {
            alerts.add(new HazardAlert(
                POISON_ICON,
                Component.translatable("hud.sourceui.hazard.toxin.title"),
                Component.translatable("hud.sourceui.hazard.toxin.subtitle"),
                0xFFFF9900
            ));
        }

        if (player.hasEffect(MobEffects.WITHER) || isNearRadiationSource(level, player, 2.0)) {
            alerts.add(new HazardAlert(
                WITHERING_ICON,
                Component.translatable("hud.sourceui.hazard.radiation.title"),
                Component.translatable("hud.sourceui.hazard.radiation.subtitle"),
                0xFFFF2222
            ));
        }

        return alerts;
    }

    private static boolean isNearRadiationSource(Level level, Player player, double radius) {
        AABB box = player.getBoundingBox().inflate(radius);
        boolean nearMob = !level.getEntitiesOfClass(
            net.minecraft.world.entity.Mob.class,
            box,
            entity -> entity.getType() == EntityType.WITHER_SKELETON || entity.getType() == EntityType.WITHER
        ).isEmpty();
        if (nearMob) return true;

        BlockPos min = BlockPos.containing(box.minX, box.minY, box.minZ);
        BlockPos max = BlockPos.containing(box.maxX, box.maxY, box.maxZ);
        for (BlockPos pos : BlockPos.betweenClosed(min, max)) {
            if (level.getBlockState(pos).is(Blocks.WITHER_ROSE)) {
                return true;
            }
        }
        return false;
    }
}