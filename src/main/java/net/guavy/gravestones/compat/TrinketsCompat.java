package net.guavy.gravestones.compat;

import dev.emi.trinkets.api.TrinketInventory;
import dev.emi.trinkets.api.TrinketsApi;
import net.guavy.gravestones.api.GravestonesApi;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class TrinketsCompat implements GravestonesApi {
    @Override
    public List<ItemStack> getInventory(PlayerEntity entity) {
        List<ItemStack> itemStacks = new ArrayList<>();

        var component = TrinketsApi.getTrinketComponent(entity);
        if (component.isEmpty()) return itemStacks;
        Map<String, Map<String, TrinketInventory>> inventories = component.get().getInventory();
        for (Map<String, TrinketInventory> map : inventories.values()) {
            for (TrinketInventory inventory : map.values()) {
                for(int i = 0; i < inventory.size(); i++) {
                    itemStacks.add(inventory.getStack(i));
                }
            }
        }
        return itemStacks;
    }

    @Override
    public void setInventory(List<ItemStack> stacks, PlayerEntity entity) {
        var component = TrinketsApi.getTrinketComponent(entity);
        if (component.isEmpty()) {
            for (ItemStack stack : stacks) if (!stack.isEmpty()) entity.dropItem(stack.copy(), false);
            return;
        }
        int index = 0;
        for (var map : component.get().getInventory().values()) {
            for (TrinketInventory inventory : map.values()) {
                for (int i = 0; i < inventory.size() && index < stacks.size(); i++) {
                    ItemStack stack = stacks.get(index++).copy();
                    if (stack.isEmpty()) continue;
                    if (inventory.getStack(i).isEmpty()) inventory.setStack(i, stack);
                    else {
                        entity.getInventory().insertStack(stack);
                        if (!stack.isEmpty()) entity.dropItem(stack, false);
                    }
                }
            }
        }
        while (index < stacks.size()) {
            ItemStack stack = stacks.get(index++).copy();
            if (!stack.isEmpty()) entity.dropItem(stack, false);
        }
    }

    @Override
    public int getInventorySize(PlayerEntity entity) {
        return getInventory(entity).size();
    }

    public static void dropAll(PlayerEntity entity) {
        TrinketsApi.getTrinketComponent(entity).ifPresent(component -> {
            for (var map : component.getInventory().values())
                for (TrinketInventory inventory : map.values()) inventory.clear();
        });
    }
}
