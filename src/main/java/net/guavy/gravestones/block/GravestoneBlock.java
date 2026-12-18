package net.guavy.gravestones.block;

import net.guavy.gravestones.Gravestones;
import com.mojang.serialization.MapCodec;
import net.minecraft.component.DataComponentTypes;
import net.guavy.gravestones.api.GravestonesApi;
import net.guavy.gravestones.block.entity.GravestoneBlockEntity;
import net.guavy.gravestones.config.GravestoneDropType;
import net.guavy.gravestones.config.GravestoneRetrievalType;
import net.guavy.gravestones.config.GravestonesConfig;
import net.minecraft.block.*;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.item.ItemStack;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.Properties;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.ItemScatterer;
import net.minecraft.util.collection.DefaultedList;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import net.minecraft.world.explosion.Explosion;

public class GravestoneBlock extends HorizontalFacingBlock implements BlockEntityProvider {
    public static final MapCodec<GravestoneBlock> CODEC = createCodec(GravestoneBlock::new);
    @Override
    protected MapCodec<? extends HorizontalFacingBlock> getCodec() { return CODEC; }

    @Override
    protected void onExploded(BlockState state, World world, BlockPos pos, Explosion explosion, BiConsumer<ItemStack, BlockPos> drops) {
        if (world.getBlockEntity(pos) instanceof GravestoneBlockEntity grave && grave.getGraveOwner() != null) return;
        super.onExploded(state, world, pos, explosion, drops);
    }
    public GravestoneBlock(Settings settings) {
        super(settings);
        setDefaultState(this.stateManager.getDefaultState().with(Properties.HORIZONTAL_FACING, Direction.NORTH));
    }

    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> stateManager) {
        stateManager.add(Properties.HORIZONTAL_FACING);
    }

    @Override
    public void onSteppedOn(World world, BlockPos pos, BlockState state, Entity entity) {
        if(GravestonesConfig.getConfig().mainSettings.retrievalType == GravestoneRetrievalType.ON_STEP && entity instanceof PlayerEntity playerEntity) {
            RetrieveGrave(playerEntity, world, pos);
        }

        super.onSteppedOn(world, pos, state, entity);
    }

    @Override
    public ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
        if(GravestonesConfig.getConfig().mainSettings.retrievalType == GravestoneRetrievalType.ON_USE)
            RetrieveGrave(player, world, pos);

        return super.onUse(state, world, pos, player, hit);
    }

    @Override
    public BlockState onBreak(World world, BlockPos pos, BlockState state, PlayerEntity player) {
        if(GravestonesConfig.getConfig().mainSettings.retrievalType == GravestoneRetrievalType.ON_BREAK)
            if(RetrieveGrave(player, world, pos))
                return state;

        dropAllGrave(world, pos);
        return super.onBreak(world, pos, state, player);
    }

    @Override
    @SuppressWarnings("deprecation")
    public VoxelShape getOutlineShape(BlockState state, BlockView view, BlockPos pos, ShapeContext ct) {
        return VoxelShapes.cuboid(0.1f, 0f, 0.1f, 0.9f, 0.3f, 0.9f);
    }

    @Nullable
    @Override
    public BlockEntity createBlockEntity(BlockPos pos, BlockState state) {
        return new GravestoneBlockEntity(pos, state);
    }

    public void dropAllGrave(World world, BlockPos pos) {
        if(world.isClient) return;

        BlockEntity be = world.getBlockEntity(pos);

        if(!(be instanceof GravestoneBlockEntity)) return;
        GravestoneBlockEntity blockEntity = (GravestoneBlockEntity) be;

        blockEntity.markDirty();

        if(blockEntity.getItems() == null) return;

        ItemScatterer.spawn(world, pos, blockEntity.getItems());

        blockEntity.setItems(DefaultedList.copyOf(ItemStack.EMPTY));
    }

    public boolean RetrieveGrave(PlayerEntity playerEntity, World world, BlockPos pos) {
        if(world.isClient) return false;

        BlockEntity be = world.getBlockEntity(pos);

        if(!(be instanceof GravestoneBlockEntity)) return false;
        GravestoneBlockEntity blockEntity = (GravestoneBlockEntity) be;

        blockEntity.markDirty();

        if(blockEntity.getItems() == null) return false;
        if(blockEntity.getGraveOwner() == null) return false;

        if(!GravestonesConfig.getConfig().mainSettings.enableGraveLooting) {
            if (!playerEntity.hasPermissionLevel(GravestonesConfig.getConfig().mainSettings.minimumOpLevelToLoot)
                    && !playerEntity.getGameProfile().getId().equals(blockEntity.getGraveOwner().getId())) {
                return false;
            }
        }

        DefaultedList<ItemStack> items = blockEntity.getItems();

        if(GravestonesConfig.getConfig().mainSettings.dropType == GravestoneDropType.PUT_IN_INVENTORY) {
            var inventory = playerEntity.getInventory();
            for (int i = 0; i < Math.min(41, items.size()); i++) {
                ItemStack stack = items.get(i).copy();
                if (stack.isEmpty()) continue;
                var slots = i < 36 ? inventory.main : i < 40 ? inventory.armor : inventory.offHand;
                int slot = i < 36 ? i : i < 40 ? i - 36 : 0;
                if (slots.get(slot).isEmpty()) slots.set(slot, stack);
                else {
                    inventory.insertStack(stack);
                    if (!stack.isEmpty()) playerEntity.dropItem(stack, false);
                }
            }
            int inventoryOffset = 41;
            for (GravestonesApi gravestonesApi : Gravestones.apiMods) {
                int end = Math.min(items.size(), inventoryOffset + gravestonesApi.getInventorySize(playerEntity));
                if (end > inventoryOffset) gravestonesApi.setInventory(items.subList(inventoryOffset, end), playerEntity);
                inventoryOffset = end;
            }
            while (inventoryOffset < items.size()) {
                ItemStack stack = items.get(inventoryOffset++).copy();
                if (!stack.isEmpty()) playerEntity.dropItem(stack, false);
            }
        }
        else if (GravestonesConfig.getConfig().mainSettings.dropType == GravestoneDropType.DROP_ITEMS) {
            ItemScatterer.spawn(world, pos, blockEntity.getItems());
        }

        playerEntity.addExperience((int) (GravestonesConfig.getConfig().mainSettings.xpPercentage * blockEntity.getXp()));


        world.removeBlock(pos, false);
        return true;
    }

    private List<Integer> getInventoryOpenSlots(DefaultedList<ItemStack> inventory) {
        List<Integer> openSlots = new ArrayList<>();

        for (int i = 0; i < inventory.size(); i++) {
            if(inventory.get(i) == ItemStack.EMPTY)
                openSlots.add(i);
        }

        return openSlots;
    }

    @Override
    public void onPlaced(World world, BlockPos pos, BlockState state, LivingEntity placer, ItemStack itemStack) {
        BlockEntity blockEntity = world.getBlockEntity(pos);

        if(!(blockEntity instanceof GravestoneBlockEntity) || !itemStack.contains(DataComponentTypes.CUSTOM_NAME)) {
            super.onPlaced(world, pos, state, placer, itemStack);
            return;
        }

        GravestoneBlockEntity gravestoneBlockEntity = (GravestoneBlockEntity) blockEntity;

        gravestoneBlockEntity.setCustomName(itemStack.getName().getString());
    }

    public BlockState getPlacementState(ItemPlacementContext ctx) {
        return this.getDefaultState().with(FACING, ctx.getHorizontalPlayerFacing());
    }
}
