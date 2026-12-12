package me.myogoo.ae2fct.mixin.jei;

import me.myogoo.ae2fct.integration.jei.AE2FCTJeiPlugin;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.library.gui.recipes.RecipeLayout;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(value = RecipeLayout.class, remap = false)
abstract class RecipeLayoutMixin {
    // Both category.setRecipe and builder.buildRecipeLayout need the same targets; the
    // public recipe-manager plugin can supply results, but cannot change their layout focus.
    @ModifyVariable(method = "create(Lmezz/jei/api/recipe/category/IRecipeCategory;Ljava/util/Collection;"
            + "Ljava/lang/Object;Lmezz/jei/api/recipe/IFocusGroup;Lmezz/jei/api/runtime/IIngredientManager;"
            + "Lmezz/jei/api/gui/drawable/IScalableDrawable;I)Ljava/util/Optional;",
            at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 1, expect = 1)
    private static IFocusGroup ae2fct$pinFluidIngredients(IFocusGroup original) {
        return AE2FCTJeiPlugin.withFluidLayoutFocuses(original);
    }
}
