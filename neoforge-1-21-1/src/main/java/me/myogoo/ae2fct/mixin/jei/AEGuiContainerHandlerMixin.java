package me.myogoo.ae2fct.mixin.jei;

import appeng.api.stacks.AEFluidKey;
import appeng.client.gui.StackWithBounds;
import me.myogoo.ae2fct.integration.jei.AE2FCTJeiPlugin;
import mezz.jei.api.runtime.IClickableIngredient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Optional;

@Pseudo
@Mixin(targets = "tamaized.ae2jeiintegration.integration.modules.jei.AEGuiContainerHandler", remap = false)
abstract class AEGuiContainerHandlerMixin {
    @Inject(method = "makeClickableIngredient(Lappeng/client/gui/StackWithBounds;)Ljava/util/Optional;",
            at = @At("RETURN"), require = 1, expect = 1)
    private void ae2fct$rememberFluidSource(StackWithBounds source,
            CallbackInfoReturnable<Optional<IClickableIngredient<?>>> cir) {
        if (source.stack().what() instanceof AEFluidKey) {
            cir.getReturnValue().ifPresent(slot -> AE2FCTJeiPlugin.markMeFluidIngredient(slot.getTypedIngredient()));
        }
    }
}
