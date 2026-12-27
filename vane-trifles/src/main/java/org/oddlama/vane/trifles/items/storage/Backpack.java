package org.oddlama.vane.trifles.items.storage;

import org.bukkit.DyeColor;
import org.bukkit.Keyed;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.Tag;
import org.bukkit.block.Crafter;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.CrafterCraftEvent;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.inventory.PrepareSmithingEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ShapelessRecipe;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionType;
import org.jetbrains.annotations.Nullable;
import org.oddlama.vane.annotation.item.VaneItem;
import org.oddlama.vane.core.config.recipes.RecipeList;
import org.oddlama.vane.core.config.recipes.SmithingRecipeDefinition;
import org.oddlama.vane.core.item.CustomItem;
import org.oddlama.vane.core.item.CustomItemHelper;
import org.oddlama.vane.core.item.api.InhibitBehavior;
import org.oddlama.vane.core.module.Context;
import org.oddlama.vane.trifles.Trifles;
import org.oddlama.vane.util.StorageUtil;

import java.util.EnumSet;

import static org.oddlama.vane.trifles.StorageGroup.STORAGE_IS_OPEN;
import static org.oddlama.vane.util.PlayerUtil.swing_arm;

@VaneItem(name = "backpack", base = Material.SHULKER_BOX, model_data = 0x760017, version = 1)
public class Backpack extends CustomItem<Trifles> {

    /**
     * Washing a dyed backpack with a water bottle. Registered here and not in default_recipes(),
     * because it is only valid together with the checks in {@link #on_prepare_craft}: the recipe
     * itself matches any plain shulker box and any potion.
     */
    private static final NamespacedKey WASH_RECIPE = StorageUtil.namespaced_key("vane_trifles", "backpack_wash");

    public Backpack(Context<Trifles> context) {
        super(context);
    }

    @Override
    protected void on_enable() {
        super.on_enable();
        final var server = get_module().getServer();
        server.removeRecipe(WASH_RECIPE);
        if (recipes.config_register_recipes) {
            server.addRecipe(
                new ShapelessRecipe(WASH_RECIPE, CustomItemHelper.newStack(this))
                    .addIngredient(baseMaterial())
                    .addIngredient(Material.POTION)
            );
        }
    }

    @Override
    protected void on_disable() {
        // Without the listener below, the recipe would turn a filled shulker box into an empty backpack.
        get_module().getServer().removeRecipe(WASH_RECIPE);
        super.on_disable();
    }

    @Override
    public RecipeList default_recipes() {
        return RecipeList.of(
            new SmithingRecipeDefinition("from_shulker_box")
                .base(Tag.SHULKER_BOXES)
                .addition(Material.LEATHER_CHESTPLATE)
                .copy_nbt(true)
                .result(key().toString())
        );
    }

    @Override
    public ItemStack updateItemStack(ItemStack item_stack) {
        // Add custom storage tag to every created backpack item
        item_stack.editMeta(meta -> {
            meta.getPersistentDataContainer().set(STORAGE_IS_OPEN, PersistentDataType.BOOLEAN, false);
        });
        return item_stack;
    }

    // ignoreCancelled = false to catch right-click-air events
    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = false)
    public void on_player_right_click(final PlayerInteractEvent event) {
        if (!event.hasItem() || event.useItemInHand() == Event.Result.DENY) {
            return;
        }

        // Any right click to open
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK && event.getAction() != Action.RIGHT_CLICK_AIR) {
            return;
        }

        // Assert this is a matching custom item
        final var player = event.getPlayer();
        final var item = player.getEquipment().getItem(event.getHand());
        final var custom_item = get_module().core.item_registry().get(item);
        if (!(custom_item instanceof Backpack backpack) || !backpack.enabled()) {
            return;
        }

        // Set all storage items in inventory as closed
        for (var inv_item : player.getInventory().getContents()) {
            if (inv_item != null && inv_item.hasItemMeta()) {
                inv_item.editMeta(meta -> {
                    if (meta.getPersistentDataContainer().has(STORAGE_IS_OPEN)) {
                        meta.getPersistentDataContainer().set(STORAGE_IS_OPEN, PersistentDataType.BOOLEAN, false);
                    }
                });
            }
        }

        // Tag storage item in hand as opened
        item.editMeta(meta -> {
            meta.getPersistentDataContainer().set(STORAGE_IS_OPEN, PersistentDataType.BOOLEAN, true);
        });

        // Never use anything else (e.g., offhand)
        event.setUseInteractedBlock(Event.Result.DENY);
        event.setUseItemInHand(Event.Result.DENY);

        if (get_module().storage_group.open_block_state_inventory(player, item)) {
            player.getWorld().playSound(player, Sound.ITEM_BUNDLE_DROP_CONTENTS, 1.0f, 1.2f);
            swing_arm(player, event.getHand());
        }
    }

    private boolean is_backpack(@Nullable ItemStack item) {
        return item != null && item.getType() == baseMaterial() && get_module().core.item_registry().get(item) == this;
    }

    private @Nullable ItemStack find_backpack(final ItemStack[] items) {
        for (final var item : items) {
            if (is_backpack(item)) {
                return item;
            }
        }
        return null;
    }

    private static int find_water_bottle(final ItemStack[] items) {
        for (int i = 0; i < items.length; ++i) {
            if (
                items[i] != null &&
                items[i].getType() == Material.POTION &&
                items[i].getItemMeta() instanceof PotionMeta meta &&
                meta.getBasePotionType() == PotionType.WATER &&
                !meta.hasCustomEffects()
            ) {
                return i;
            }
        }
        return -1;
    }

    /** The same backpack in another colour, or undyed for null. Contents and identity stay on it. */
    private ItemStack recolored(final ItemStack backpack, final @Nullable DyeColor color) {
        final var result = backpack.clone();
        result.setAmount(1);
        BackpackColor.apply(result, color);
        result.editMeta(meta -> {
            // The smithing recipe used to leave the name of the shulker box on the backpack.
            meta.itemName(displayName());
            meta.getPersistentDataContainer().set(STORAGE_IS_OPEN, PersistentDataType.BOOLEAN, false);
        });
        return result;
    }

    // The vanilla shulker box dyeing recipes match a backpack and a dye. The core has already
    // cleared their result at LOWEST, as for any custom item in a vanilla recipe.
    @EventHandler(priority = EventPriority.LOW)
    public void on_prepare_craft(final PrepareItemCraftEvent event) {
        if (!(event.getRecipe() instanceof Keyed keyed)) {
            return;
        }

        final var inventory = event.getInventory();
        if (keyed.getKey().equals(WASH_RECIPE)) {
            final var matrix = inventory.getMatrix();
            final var backpack = find_backpack(matrix);
            final var dyed =
                backpack != null &&
                (BackpackColor.of_backpack(backpack) != null || BackpackColor.of_shulker_look(backpack) != null);
            inventory.setResult(dyed && find_water_bottle(matrix) >= 0 ? recolored(backpack, null) : null);
            return;
        }

        final var color = BackpackColor.of_dye_recipe(keyed.getKey());
        if (color == null) {
            return;
        }
        final var backpack = find_backpack(inventory.getMatrix());
        if (backpack != null && BackpackColor.of_backpack(backpack) != color) {
            inventory.setResult(recolored(backpack, color));
        }
    }

    // Crafters have no player to show a preview to, and a vanilla recipe would turn the backpack
    // into a shulker box that still carries the backpack's tags.
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void on_crafter_craft(final CrafterCraftEvent event) {
        final var key = event.getRecipe().getKey();
        if (key.equals(WASH_RECIPE)) {
            event.setCancelled(true);
        } else if (
            key.getNamespace().equals(NamespacedKey.MINECRAFT) &&
            event.getBlock().getState(false) instanceof Crafter crafter &&
            find_backpack(crafter.getInventory().getContents()) != null
        ) {
            event.setCancelled(true);
        }
    }

    // Leave the empty bottle in the grid
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void on_wash(final CraftItemEvent event) {
        if (
            !(event.getRecipe() instanceof Keyed keyed) ||
            !keyed.getKey().equals(WASH_RECIPE) ||
            !(event.getWhoClicked() instanceof Player player) ||
            event.getAction() == InventoryAction.NOTHING
        ) {
            return;
        }

        final var inventory = event.getInventory();
        final int slot = find_water_bottle(inventory.getMatrix());
        if (slot < 0) {
            return;
        }

        schedule_for(
            player,
            () -> {
                if (!player.getOpenInventory().getTopInventory().equals(inventory)) {
                    return;
                }
                final var matrix = inventory.getMatrix();
                // Anything still in the slot means the craft did not go through
                if (matrix[slot] == null || matrix[slot].isEmpty()) {
                    matrix[slot] = new ItemStack(Material.GLASS_BOTTLE);
                    inventory.setMatrix(matrix);
                }
            },
            1
        );
    }

    // The core has already copied everything from the shulker box to the result at LOW, including
    // the box's name and model.
    @EventHandler(priority = EventPriority.NORMAL)
    public void on_prepare_smithing(final PrepareSmithingEvent event) {
        final var input = event.getInventory().getInputEquipment();
        if (input == null || is_backpack(input) || !is_backpack(event.getResult())) {
            return;
        }
        event.setResult(recolored(event.getResult(), BackpackColor.of_shulker_box(input.getType())));
    }

    /** Gives backpacks that still look like a coloured shulker box the backpack look in that colour. */
    private void convert_shulker_looks(final Inventory inventory) {
        final var contents = inventory.getContents();
        for (int i = 0; i < contents.length; ++i) {
            if (!is_backpack(contents[i])) {
                continue;
            }
            final var color = BackpackColor.of_shulker_look(contents[i]);
            if (color != null) {
                inventory.setItem(i, recolored(contents[i], color));
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void on_player_join(final PlayerJoinEvent event) {
        convert_shulker_looks(event.getPlayer().getInventory());
    }

    // Only the opened inventory. Replacing an item in the player's own inventory here would cut
    // the link between a backpack's screen, which also fires this event, and the backpack.
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void on_inventory_open(final InventoryOpenEvent event) {
        convert_shulker_looks(event.getInventory());
    }

    @Override
    public EnumSet<InhibitBehavior> inhibitedBehaviors() {
        return EnumSet.of(InhibitBehavior.USE_IN_VANILLA_RECIPE, InhibitBehavior.DISPENSE);
    }
}
