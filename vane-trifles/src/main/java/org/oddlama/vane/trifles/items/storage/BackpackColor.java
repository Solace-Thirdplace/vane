package org.oddlama.vane.trifles.items.storage;

import io.papermc.paper.datacomponent.DataComponentTypes;
import java.util.Locale;
import net.kyori.adventure.key.Key;
import org.bukkit.DyeColor;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * The colour of a backpack, which is stored only as the item's model: vane_trifles:backpack_red
 * and so on. The base material and the custom model data must stay the same for every colour,
 * because the core resets a custom item whose material or model data changed.
 */
final class BackpackColor {

    private static final String BACKPACK_PREFIX = "backpack_";
    private static final String SHULKER_SUFFIX = "_shulker_box";

    private BackpackColor() {}

    private static @Nullable DyeColor parse(final String name) {
        try {
            return DyeColor.valueOf(name.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static @Nullable DyeColor from_shulker_name(final Key key) {
        if (!key.namespace().equals(Key.MINECRAFT_NAMESPACE) || !key.value().endsWith(SHULKER_SUFFIX)) {
            return null;
        }
        return parse(key.value().substring(0, key.value().length() - SHULKER_SUFFIX.length()));
    }

    /** The colour a vanilla shulker box dyeing recipe gives, or null for any other recipe key. */
    static @Nullable DyeColor of_dye_recipe(final Key recipe_key) {
        return from_shulker_name(recipe_key);
    }

    /** The colour of a shulker box material, or null for the plain box and everything else. */
    static @Nullable DyeColor of_shulker_box(final Material material) {
        return from_shulker_name(material.key());
    }

    /**
     * The colour of the shulker box a backpack still looks like, or null. The smithing recipe used
     * to copy the model of a coloured shulker box onto the backpack.
     */
    static @Nullable DyeColor of_shulker_look(final ItemStack backpack) {
        final var model = backpack.getData(DataComponentTypes.ITEM_MODEL);
        return model == null ? null : from_shulker_name(model);
    }

    /** The colour a backpack was dyed, or null. */
    static @Nullable DyeColor of_backpack(final ItemStack backpack) {
        final var model = backpack.getData(DataComponentTypes.ITEM_MODEL);
        if (model == null || !model.namespace().equals("vane_trifles") || !model.value().startsWith(BACKPACK_PREFIX)) {
            return null;
        }
        return parse(model.value().substring(BACKPACK_PREFIX.length()));
    }

    /** Sets the colour, or restores the undyed look for null. Nothing else on the item changes. */
    static void apply(final @NotNull ItemStack backpack, final @Nullable DyeColor color) {
        if (color == null) {
            backpack.resetData(DataComponentTypes.ITEM_MODEL);
        } else {
            backpack.setData(
                DataComponentTypes.ITEM_MODEL,
                Key.key("vane_trifles", BACKPACK_PREFIX + color.name().toLowerCase(Locale.ROOT))
            );
        }
    }
}
