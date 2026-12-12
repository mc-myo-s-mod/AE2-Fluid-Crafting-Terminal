package me.myogoo.ae2fct.mixin.jei;

import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.GenericStack;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import me.myogoo.ae2fct.integration.jei.AE2FCTJeiPlugin;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.runtime.IIngredientManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = "appeng.client.integrations.jei.JEIPlugin$1", remap = false)
abstract class AeGuiContainerHandlerMixin {
    @WrapOperation(method = "getClickableIngredientUnderMouse(Lmezz/jei/api/gui/builder/IClickableIngredientFactory;"
            + "Lappeng/client/gui/AEBaseScreen;DD)Ljava/util/Optional;",
            at = @At(value = "INVOKE", target = "Lappeng/client/integrations/jei/GenericEntryStackHelper;"
                    + "stackToIngredient(Lmezz/jei/api/runtime/IIngredientManager;Lappeng/api/stacks/GenericStack;)"
                    + "Lmezz/jei/api/ingredients/ITypedIngredient;"), require = 1)
    private ITypedIngredient<?> ae2fct$rememberFluidSource(IIngredientManager ingredients, GenericStack stack,
            Operation<ITypedIngredient<?>> original) {
        var ingredient = original.call(ingredients, stack);
        if (ingredient != null && stack.what() instanceof AEFluidKey) {
            AE2FCTJeiPlugin.markMeFluidIngredient(ingredient);
        }
        return ingredient;
    }
}
