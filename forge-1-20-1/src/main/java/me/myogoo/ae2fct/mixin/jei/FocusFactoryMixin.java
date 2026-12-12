package me.myogoo.ae2fct.mixin.jei;

import me.myogoo.ae2fct.integration.jei.AE2FCTJeiPlugin;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.recipe.IFocus;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.library.focus.FocusFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = FocusFactory.class, remap = false)
abstract class FocusFactoryMixin {
    // Legacy JEI deep-copies the typed ingredient, losing its ME-slot identity.
    @Inject(method = "createFocus(Lmezz/jei/api/recipe/RecipeIngredientRole;Lmezz/jei/api/ingredients/ITypedIngredient;)Lmezz/jei/api/recipe/IFocus;",
            at = @At("RETURN"), require = 1, expect = 1)
    private <V> void ae2fct$carryMeFluidSource(RecipeIngredientRole role, ITypedIngredient<V> source,
            CallbackInfoReturnable<IFocus<V>> cir) {
        AE2FCTJeiPlugin.inheritMeFluidSource(source, cir.getReturnValue().getTypedValue());
    }
}
