package com.example.ppcompat;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * Compatibility bridge between Pretty Pipes and Litematica/Forgematica.
 * Handles post-placement NBT restoration (modules + covers) when Easy Place places bare pipes.
 */
public class PrettyPipesLitematicaCompat {

    private static final ResourceLocation PIPE_BLOCK_ID =
            ResourceLocation.fromNamespaceAndPath("prettypipes", "pipe");

    @SubscribeEvent
    public static void onPipePlaced(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        if (!event.getLevel().isClientSide()) return;

        BlockState placedState = event.getPlacedBlock();
        ResourceLocation blockId = BuiltInRegistries.BLOCK.getKey(placedState.getBlock());
        if (!PIPE_BLOCK_ID.equals(blockId)) return;

        // 1. Fetch schematic NBT for this BlockPos from Litematica/Forgematica's SchematicWorldHandler
        CompoundTag schematicNbt = getSchematicBlockEntityNbt(event.getPos());
        if (schematicNbt == null || schematicNbt.isEmpty()) return;

        // 2. Restore Pipe Cover if present in schematic NBT
        restorePipeCover(player, event.getPos(), schematicNbt);

        // 3. Restore Upgrade Modules (Extraction, Retrieval, Filter, Speed, etc.)
        restorePipeModules(player, event.getPos(), schematicNbt);
    }

    /**
     * Hook into Forgematica / Litematica's SchematicWorldHandler to read the ghost BlockEntity NBT.
     * Replace body with:
     *   Level schematicWorld = SchematicWorldHandler.getSchematicWorld();
     *   BlockEntity be = schematicWorld != null ? schematicWorld.getBlockEntity(pos) : null;
     *   return be != null ? be.saveWithoutMetadata(player.registryAccess()) : null;
     */
    private static CompoundTag getSchematicBlockEntityNbt(BlockPos pos) {
        // Placeholder for SchematicWorldHandler.getSchematicWorld().getBlockEntity(pos)
        return new CompoundTag();
    }

    private static void restorePipeCover(Player player, BlockPos pos, CompoundTag pipeNbt) {
        if (!pipeNbt.contains("cover", Tag.TAG_COMPOUND)) return;

        CompoundTag coverTag = pipeNbt.getCompound("cover");
        String coverBlockName = coverTag.getString("Name");
        if (coverBlockName.isEmpty()) return;

        Block coverBlock = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(coverBlockName));
        Item coverItem = coverBlock.asItem();

        int slot = findItemInInventory(player, coverItem);
        if (slot == -1) return;

        // Simulate right-clicking the placed pipe with the cover block in hand
        swapAndUseOnPipe(player, pos, slot);
    }

    private static void restorePipeModules(Player player, BlockPos pos, CompoundTag pipeNbt) {
        if (!pipeNbt.contains("modules", Tag.TAG_COMPOUND)) return;

        CompoundTag modulesTag = pipeNbt.getCompound("modules");
        ListTag items = modulesTag.getList("Items", Tag.TAG_COMPOUND);

        List<Item> requiredModules = new ArrayList<>();
        for (int i = 0; i < items.size(); i++) {
            CompoundTag itemTag = items.getCompound(i);
            String itemId = itemTag.getString("id");
            if (!itemId.isEmpty()) {
                requiredModules.add(BuiltInRegistries.ITEM.get(ResourceLocation.parse(itemId)));
            }
        }

        for (Item moduleItem : requiredModules) {
            int slot = findItemInInventory(player, moduleItem);
            if (slot != -1) {
                // Right-clicking a Pretty Pipe while holding a module directly inserts it into an open slot
                swapAndUseOnPipe(player, pos, slot);
            }
        }
    }

    private static int findItemInInventory(Player player, Item target) {
        for (int i = 0; i < player.getInventory().items.size(); i++) {
            ItemStack stack = player.getInventory().items.get(i);
            if (!stack.isEmpty() && stack.is(target)) {
                return i;
            }
        }
        return -1;
    }

    private static void swapAndUseOnPipe(Player player, BlockPos pos, int inventorySlot) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.gameMode == null) return;

        int previousSlot = player.getInventory().selected;
        if (inventorySlot < 9) {
            player.getInventory().selected = inventorySlot;
        }

        BlockHitResult hitResult = new BlockHitResult(
                Vec3.atCenterOf(pos),
                Direction.UP,
                pos,
                false
        );
        mc.gameMode.useItemOn(player, InteractionHand.MAIN_HAND, hitResult);

        player.getInventory().selected = previousSlot;
    }
}
