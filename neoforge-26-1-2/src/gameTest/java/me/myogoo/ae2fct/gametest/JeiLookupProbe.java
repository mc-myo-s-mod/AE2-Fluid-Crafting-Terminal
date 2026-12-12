package me.myogoo.ae2fct.gametest;

import me.myogoo.ae2fct.config.FluidCraftingConfig;
import me.myogoo.ae2fct.integration.jei.AE2FCTJeiPlugin;
import me.myogoo.ae2fct.item.VirtualFluidItem;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.helpers.IJeiHelpers;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.neoforge.NeoForgeTypes;
import mezz.jei.api.recipe.IFocus;
import mezz.jei.api.recipe.IFocusFactory;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.runtime.IIngredientManager;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.util.List;
import java.util.Optional;

final class JeiLookupProbe {
    static void run() {
        var config = FluidCraftingConfig.CLIENT;
        boolean oldNative = config.showBucketRecipesForAe2FluidKeys.get();
        boolean oldBucket = config.showBucketRecipesForVirtualFluids.get();
        boolean oldFluid = config.showFluidRecipesForVirtualFluids.get();
        var plugin = new AE2FCTJeiPlugin();
        var ingredients = stub(IIngredientManager.class, (self, method, args) -> Optional.of(typed(args[1])));
        var factory = stub(IFocusFactory.class, (self, method, args) -> switch (method.getName()) {
            case "createFocus" -> focus((RecipeIngredientRole) args[0], (ITypedIngredient<?>) args[1]);
            case "createFocusGroup" -> stub(IFocusGroup.class, (s, m, a) -> args[0]);
            default -> throw new AssertionError(method);
        });
        var helpers = stub(IJeiHelpers.class, (self, method, args) -> factory);
        plugin.onRuntimeAvailable(stub(IJeiRuntime.class, (self, method, args) -> switch (method.getName()) {
            case "getIngredientManager" -> ingredients;
            case "getJeiHelpers" -> helpers;
            default -> throw new AssertionError(method);
        }));
        try {
            var water = new FluidStack(Fluids.WATER, 1000);
            var nativeWater = typed(water);
            var sidebarWater = typed(water);
            var virtualWater = typed(VirtualFluidItem.createItemStack(Fluids.WATER));
            AE2FCTJeiPlugin.markMeFluidIngredient(nativeWater);
            for (var role : RecipeIngredientRole.values()) {
                var nativeGroup = group(focus(role, nativeWater));
                var sidebarGroup = group(focus(role, sidebarWater));
                var virtualGroup = group(focus(role, virtualWater));

                config.showBucketRecipesForAe2FluidKeys.set(false);
                config.showBucketRecipesForVirtualFluids.set(false);
                config.showFluidRecipesForVirtualFluids.set(false);
                if (AE2FCTJeiPlugin.withFluidLayoutFocuses(nativeGroup) != nativeGroup
                        || AE2FCTJeiPlugin.withFluidLayoutFocuses(virtualGroup) != virtualGroup) {
                    throw new AssertionError("Disabled lookup changed layout focuses");
                }

                config.showBucketRecipesForAe2FluidKeys.set(true);
                config.showBucketRecipesForVirtualFluids.set(true);
                if (AE2FCTJeiPlugin.withFluidLayoutFocuses(sidebarGroup) != sidebarGroup) {
                    throw new AssertionError("Ordinary JEI water was treated as ME water");
                }
                for (var original : List.of(nativeGroup, virtualGroup)) {
                    var result = AE2FCTJeiPlugin.withFluidLayoutFocuses(original).getAllFocuses();
                    if (result.size() != 2 || result.getFirst() != original.getAllFocuses().getFirst()
                            || result.get(1).getRole() != role
                            || !(result.get(1).getTypedValue().getIngredient() instanceof ItemStack bucket)
                            || !bucket.is(Items.WATER_BUCKET)) {
                        throw new AssertionError("Expected the original focus and the matching bucket focus");
                    }
                }
            }
        } finally {
            config.showBucketRecipesForAe2FluidKeys.set(oldNative);
            config.showBucketRecipesForVirtualFluids.set(oldBucket);
            config.showFluidRecipesForVirtualFluids.set(oldFluid);
            plugin.onRuntimeUnavailable();
        }
    }

    private static IFocusGroup group(IFocus<?> focus) {
        return stub(IFocusGroup.class, (self, method, args) -> List.of(focus));
    }

    private static ITypedIngredient<?> typed(Object ingredient) {
        return stub(ITypedIngredient.class, (self, method, args) -> switch (method.getName()) {
            case "getIngredient" -> ingredient;
            case "getType" -> ingredient instanceof ItemStack ? VanillaTypes.ITEM_STACK : NeoForgeTypes.FLUID_STACK;
            default -> throw new AssertionError(method);
        });
    }

    private static IFocus<?> focus(RecipeIngredientRole role, ITypedIngredient<?> ingredient) {
        return stub(IFocus.class, (self, method, args) -> switch (method.getName()) {
            case "getRole" -> role;
            case "getTypedValue" -> ingredient;
            default -> throw new AssertionError(method);
        });
    }

    private static <T> T stub(Class<T> type, InvocationHandler handler) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, handler));
    }
}
