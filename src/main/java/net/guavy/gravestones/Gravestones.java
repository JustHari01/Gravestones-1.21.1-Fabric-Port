package net.guavy.gravestones;

import me.shedaniel.autoconfig.AutoConfig;
import me.shedaniel.autoconfig.serializer.GsonConfigSerializer;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.object.builder.v1.block.FabricBlockSettings;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.fabricmc.loader.api.FabricLoader;
import net.guavy.gravestones.api.GravestonesApi;
import net.guavy.gravestones.block.GravestoneBlock;
import net.guavy.gravestones.block.entity.GravestoneBlockEntity;
import net.guavy.gravestones.compat.TrinketsCompat;
import net.guavy.gravestones.config.GravestoneRetrievalType;
import net.guavy.gravestones.config.GravestonesConfig;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.*;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.state.property.Properties;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.collection.DefaultedList;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.Vec3i;
import net.minecraft.world.World;

import java.util.ArrayList;

public class Gravestones implements ModInitializer {

	public static final GravestoneBlock GRAVESTONE = new GravestoneBlock(AbstractBlock.Settings.create().strength(0.8f, -1f));
	public static BlockEntityType<GravestoneBlockEntity> GRAVESTONE_BLOCK_ENTITY;

	public static final ArrayList<GravestonesApi> apiMods = new ArrayList<>();

	@Override
	public void onInitialize() {
		Registry.register(Registries.BLOCK, Identifier.of("gravestones", "gravestone"), GRAVESTONE);
		GRAVESTONE_BLOCK_ENTITY = Registry.register(Registries.BLOCK_ENTITY_TYPE, "gravestones:gravestone", FabricBlockEntityTypeBuilder.create(GravestoneBlockEntity::new, GRAVESTONE).build(null));
		Registry.register(Registries.ITEM, Identifier.of("gravestones", "gravestone"), new BlockItem(GRAVESTONE, new Item.Settings()));

		ItemGroupEvents.modifyEntriesEvent(ItemGroups.FUNCTIONAL).register(entries -> entries.add(GRAVESTONE));

		AutoConfig.register(GravestonesConfig.class, GsonConfigSerializer::new);

		if(FabricLoader.getInstance().isModLoaded("trinkets"))
			apiMods.add(new TrinketsCompat());

		apiMods.addAll(FabricLoader.getInstance().getEntrypoints("gravestones", GravestonesApi.class));

		PlayerBlockBreakEvents.BEFORE.register((world, player, pos, state, entity) -> {
			if(entity instanceof GravestoneBlockEntity gravestoneBlockEntity) {
				if (gravestoneBlockEntity.getGraveOwner() == null) return true;
				if (player.hasPermissionLevel(GravestonesConfig.getConfig().mainSettings.minimumOpLevelToLoot)) return true;
				if (!gravestoneBlockEntity.getGraveOwner().getId().equals(player.getGameProfile().getId())
						&& !GravestonesConfig.getConfig().mainSettings.enableGraveLooting) return false;

				if(GravestonesConfig.getConfig().mainSettings.retrievalType != GravestoneRetrievalType.ON_BREAK && gravestoneBlockEntity.getGraveOwner() != null)
					return false;

				if(gravestoneBlockEntity.getGraveOwner() != null && GravestonesConfig.getConfig().mainSettings.retrievalType == GravestoneRetrievalType.ON_BREAK)
					if(!gravestoneBlockEntity.getGraveOwner().getId().equals(player.getGameProfile().getId()) && !GravestonesConfig.getConfig().mainSettings.enableGraveLooting)
						return false;
			}
			return true;
		});
	}

	public static boolean placeGrave(World world, Vec3d pos, PlayerEntity player) {
		if (world.isClient) return false;

		BlockPos blockPos = BlockPos.ofFloored(pos.x, pos.y - 1, pos.z);

		if(blockPos.getY() <= world.getDimension().minY()) {
			blockPos = new BlockPos(blockPos.getX(), world.getDimension().minY(), blockPos.getZ());
		}

		BlockState blockState = world.getBlockState(blockPos);
		Block block = blockState.getBlock();


		DefaultedList<ItemStack> combinedInventory = DefaultedList.of();

		player.getInventory().main.forEach(stack -> combinedInventory.add(stack.copy()));
		player.getInventory().armor.forEach(stack -> combinedInventory.add(stack.copy()));
		player.getInventory().offHand.forEach(stack -> combinedInventory.add(stack.copy()));

		for (GravestonesApi gravestonesApi : Gravestones.apiMods) {
			gravestonesApi.getInventory(player).forEach(stack -> combinedInventory.add(stack.copy()));
		}

		int experience = player.totalExperience;

		boolean placed = false;

		for (BlockPos gravePos : BlockPos.iterateOutwards(blockPos.add(new Vec3i(0, 1, 0)), 5, 5, 5)) {
			if(canPlaceGravestone(world, block, gravePos)) {
				BlockState graveState = Gravestones.GRAVESTONE.getDefaultState().with(Properties.HORIZONTAL_FACING, player.getHorizontalFacing());

				placed = world.setBlockState(gravePos, graveState);
				if (!placed || !(world.getBlockEntity(gravePos) instanceof GravestoneBlockEntity gravestoneBlockEntity)) return false;
				gravestoneBlockEntity.setItems(combinedInventory);
				gravestoneBlockEntity.setGraveOwner(player.getGameProfile());
				gravestoneBlockEntity.setXp(experience);
				player.getInventory().clear();
				player.totalExperience = 0;
				player.experienceProgress = 0;
				player.experienceLevel = 0;

				gravestoneBlockEntity.markDirty();

				if (GravestonesConfig.getConfig().mainSettings.sendGraveCoordinates) {
					player.sendMessage(Text.translatable("text.gravestones.grave_coordinates", gravePos.getX(), gravePos.getY(), gravePos.getZ()), false);
				}
				System.out.println("[Gravestones] Gravestone spawned at: " + gravePos.getX() + ", " + gravePos.getY() + ", " + gravePos.getZ());

				break;
			}
		}

		return placed;
	}

	private static boolean canPlaceGravestone(World world, Block block, BlockPos blockPos) {
		BlockEntity blockEntity = world.getBlockEntity(blockPos);

		if(blockEntity != null || !world.getBlockState(blockPos).isReplaceable()) return false;

		/*
		Set<Block> blackListedBlocks = new HashSet<Block>() {{
			add(Blocks.BEDROCK);
		}};

		if(blackListedBlocks.contains(block)) return false;
		*/

		return !world.isOutOfHeightLimit(blockPos);
	}
}

