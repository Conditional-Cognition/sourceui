package com.cogworks.sourceui.client;

import java.util.Set;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.BannerItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.FishingRodItem;
import net.minecraft.world.item.FlintAndSteelItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.LeadItem;
import net.minecraft.world.item.MaceItem;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.StandingAndWallBlockItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.AnvilBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BrewingStandBlock;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.CartographyTableBlock;
import net.minecraft.world.level.block.CraftingTableBlock;
import net.minecraft.world.level.block.EnderChestBlock;
import net.minecraft.world.level.block.FletchingTableBlock;
import net.minecraft.world.level.block.GrindstoneBlock;
import net.minecraft.world.level.block.LoomBlock;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.level.block.SmithingTableBlock;
import net.minecraft.world.level.block.StonecutterBlock;
import net.minecraft.world.level.block.TntBlock;
import net.minecraft.world.level.block.TorchBlock;

import net.neoforged.fml.ModList;

public final class BucketedUIClassifier {
    private static final boolean CREATE_LOADED = ModList.get().isLoaded("create");
    private static final boolean HL2_ARSENAL_LOADED = ModList.get().isLoaded("hl2arsenal");

    private static final Set<ResourceLocation> BUCKET_4_IDS = Set.of(
        ResourceLocation.withDefaultNamespace("egg"),
        ResourceLocation.withDefaultNamespace("snowball"),
        ResourceLocation.withDefaultNamespace("ender_pearl"),
        ResourceLocation.withDefaultNamespace("wind_charge"),
        ResourceLocation.withDefaultNamespace("end_crystal")
    );

    private BucketedUIClassifier() {}

    public static int classify(ItemStack stack) {
        if (stack.isEmpty()) return 6;

        if (HL2_ARSENAL_LOADED) {
            int hlpBucket = TaczHLPCompat.classify(stack);
            if (hlpBucket != -1) return hlpBucket;
        }
        if (CREATE_LOADED) {
            int hlpBucket = CreateCompat.classify(stack);
            if (hlpBucket != -1) return hlpBucket;
        }

        Item item = stack.getItem();
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
        String path = id.getPath();
        if (   item instanceof SwordItem
            || item instanceof AxeItem
            || item instanceof MaceItem
            || item instanceof TridentItem
            || stack.is(ItemTags.SWORDS)
            || stack.is(ItemTags.AXES)
            || path.contains("sword") && !stack.has(DataComponents.FOOD)
            || path.contains("alibur")
            || path.contains("halberd")
            || path.contains("scythe")
            || path.contains("katana")
            || path.contains("spear")
        ) {
            return 1;
        }

        if (item instanceof ProjectileWeaponItem) {
            return 3;
        }

        if (isBucket4(item, id)) {
            return 4;
        }

        if (item instanceof BlockItem blockItem && isBucket5FunctionalBlock(blockItem, blockItem.getBlock(), id)) {
            return 5;
        }

        if (isBucket2(stack, item, id)) {
            return 2;
        }

        return 6;
    }

    private static boolean isBucket2(ItemStack stack, Item item, ResourceLocation id) {
        if (stack.has(DataComponents.JUKEBOX_PLAYABLE)
            || id.getPath().startsWith("music_disc")
            || stack.is(ItemTags.RAILS)) {
            return false;
        }
        if (item instanceof TieredItem
            || item instanceof FishingRodItem
            || item instanceof FlintAndSteelItem
            || item instanceof LeadItem) {
            return true;
        }
        return stack.has(DataComponents.TOOL) && !id.getPath().contains("rail");
    }

    private static boolean isBucket4(Item item, ResourceLocation id) {
        if (BUCKET_4_IDS.contains(id) || id.getPath().endsWith("_tnt")) {
            return true;
        }
        return item instanceof BlockItem blockItem && blockItem.getBlock() instanceof TntBlock;
    }

    private static boolean isBucket5FunctionalBlock(BlockItem blockItem, Block block, ResourceLocation id) {
        if (blockItem instanceof BannerItem || id.getPath().contains("banner")) return false;
        if (id.getPath().contains("sign") || id.getPath().contains("hanging_sign")) return false;
        if (id.getPath().contains("candle") || id.getPath().contains("bookshelf")) return false;
        if (id.getPath().contains("head") || id.getPath().contains("skull")) return false;
        if (id.getPath().contains("chest") && !(block instanceof EnderChestBlock)) return false;
        if (id.getPath().contains("barrel") || id.getPath().contains("enchanting_table")) return false;

        if (block instanceof TorchBlock || blockItem instanceof StandingAndWallBlockItem) {
            return id.getPath().contains("torch");
        }

        return block instanceof CraftingTableBlock
            || block instanceof AbstractFurnaceBlock
            || block instanceof FletchingTableBlock
            || block instanceof CartographyTableBlock
            || block instanceof SmithingTableBlock
            || block instanceof AnvilBlock
            || block instanceof CampfireBlock
            || block instanceof StonecutterBlock
            || block instanceof GrindstoneBlock
            || block instanceof ShulkerBoxBlock
            || block instanceof EnderChestBlock
            || block instanceof BrewingStandBlock
            || block instanceof LoomBlock;
    }
}