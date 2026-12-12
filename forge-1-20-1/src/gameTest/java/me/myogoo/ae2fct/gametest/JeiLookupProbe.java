package me.myogoo.ae2fct.gametest;

import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.GenericStack;
import com.mojang.logging.LogUtils;
import me.myogoo.ae2fct.config.FluidCraftingConfig;
import me.myogoo.ae2fct.util.VirtualFluidStorage;
import me.myogoo.ae2fct.integration.jei.AE2FCTJeiPlugin;
import me.myogoo.ae2fct.item.VirtualFluidItem;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.helpers.IJeiHelpers;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.forge.ForgeTypes;
import mezz.jei.api.recipe.IFocus;
import mezz.jei.api.recipe.IFocusFactory;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.IRecipeCategoriesLookup;
import mezz.jei.api.recipe.IRecipeManager;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.runtime.IIngredientManager;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.fluids.FluidStack;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/** Exercises focus translation via the public recipe-manager plugin against recorded lookup inputs. */
final class JeiLookupProbe {
    static void run() {
        var config = FluidCraftingConfig.CLIENT;
        boolean oldBucket = config.showBucketRecipesForVirtualFluids.get();
        boolean oldFluid = config.showFluidRecipesForVirtualFluids.get();
        boolean oldNative = config.showBucketRecipesForAe2FluidKeys.get();
        var plugin = new AE2FCTJeiPlugin();
        var queries = new ArrayList<IFocus<?>>();
        var lookup = stub(IRecipeCategoriesLookup.class, (self, method, args) -> switch (method.getName()) {
            case "limitFocus" -> {
                for (Object focus : (Collection<?>) args[0]) queries.add((IFocus<?>) focus);
                yield self;
            }
            case "get" -> Stream.empty();
            default -> throw new AssertionError(method);
        });
        var manager = stub(IRecipeManager.class, (self, method, args) -> lookup);
        var ingredients = stub(IIngredientManager.class, (self, method, args) ->
                Optional.of(typed(args[1])));
        var factory = stub(IFocusFactory.class, (self, method, args) -> switch (method.getName()) {
            case "createFocus" -> focus((RecipeIngredientRole) args[0], (ITypedIngredient<?>) args[1]);
            case "createFocusGroup" -> stub(IFocusGroup.class, (s, m, a) -> List.copyOf((Collection<?>) args[0]));
            default -> throw new AssertionError(method);
        });
        var helpers = stub(IJeiHelpers.class, (self, method, args) -> factory);
        plugin.onRuntimeAvailable(stub(IJeiRuntime.class, (self, method, args) -> switch (method.getName()) {
            case "getRecipeManager" -> manager;
            case "getIngredientManager" -> ingredients;
            case "getJeiHelpers" -> helpers;
            default -> throw new AssertionError(method);
        }));
        try {
            var virtual = VirtualFluidItem.createItemStack(Fluids.WATER);
            var wrapped = GenericStack.wrapInItemStack(AEFluidKey.of(Fluids.WATER), 1000);
            var water = new FluidStack(Fluids.WATER, 1000);
            var meWater = typed(water);
            var sidebarWater = typed(water.copy());
            AE2FCTJeiPlugin.markMeFluidIngredient(meWater);
            var copiedMeWater = typed(water.copy());
            // .173 rewraps the clickable's stack, then deep-copies it at focus creation.
            AE2FCTJeiPlugin.inheritMeFluidSource(typed(water), copiedMeWater);
            var notVirtual = new ItemStack(Items.STICK);
            VirtualFluidStorage.set(notVirtual, VirtualFluidStorage.get(virtual));
            for (var role : RecipeIngredientRole.values()) {
                config.showBucketRecipesForAe2FluidKeys.set(true);
                plugin.getRecipeTypes(focus(role, sidebarWater));
                assertTargets(plugin, queries, role, false, false);
                plugin.getRecipeTypes(focus(role, typed(new ItemStack(Items.WATER_BUCKET))));
                assertTargets(plugin, queries, role, false, false);
                for (boolean bucket : new boolean[]{false, true}) {
                    for (boolean fluid : new boolean[]{false, true}) {
                        config.showBucketRecipesForVirtualFluids.set(bucket);
                        config.showFluidRecipesForVirtualFluids.set(fluid);
                        plugin.getRecipeTypes(focus(role, typed(virtual)));
                        assertTargets(plugin, queries, role, bucket, fluid);
                    }
                    config.showBucketRecipesForAe2FluidKeys.set(bucket);
                    plugin.getRecipeTypes(focus(role, copiedMeWater));
                    assertTargets(plugin, queries, role, bucket, false);
                    plugin.getRecipeTypes(focus(role, typed(wrapped)));
                    assertTargets(plugin, queries, role, bucket, bucket);
                }
                plugin.getRecipeTypes(focus(role, typed(notVirtual)));
                assertTargets(plugin, queries, role, false, false);
            }
            var input = focus(RecipeIngredientRole.INPUT, typed(virtual));
            var catalyst = focus(RecipeIngredientRole.CATALYST, sidebarWater);
            var group = stub(IFocusGroup.class, (self, method, args) -> List.of(input, catalyst));
            config.showFluidRecipesForVirtualFluids.set(false);
            config.showBucketRecipesForVirtualFluids.set(false);
            if (AE2FCTJeiPlugin.withFluidLayoutFocuses(group) != group) {
                throw new AssertionError("Disabled virtual lookup changed layout focus");
            }
            config.showBucketRecipesForVirtualFluids.set(true);
            var layout = AE2FCTJeiPlugin.withFluidLayoutFocuses(group).getAllFocuses();
            if (layout.size() != 3 || layout.stream().noneMatch(f -> f == input)
                    || layout.stream().noneMatch(f -> f == catalyst)
                    || layout.stream().noneMatch(f -> f.getRole() == RecipeIngredientRole.INPUT
                            && f.getTypedValue().getIngredient() instanceof ItemStack stack && stack.is(Items.WATER_BUCKET))) {
                throw new AssertionError("Expected an input water bucket and both original layout focuses");
            }
        } finally {
            config.showBucketRecipesForVirtualFluids.set(oldBucket);
            config.showFluidRecipesForVirtualFluids.set(oldFluid);
            config.showBucketRecipesForAe2FluidKeys.set(oldNative);
            plugin.onRuntimeUnavailable();
        }
        LogUtils.getLogger().info("AE2FCT public JEI focus translation PASS");
    }

    private static void assertTargets(AE2FCTJeiPlugin plugin, ArrayList<IFocus<?>> queries, RecipeIngredientRole role,
            boolean bucket, boolean fluid) {
        if (queries.size() != (bucket ? 1 : 0) + (fluid ? 1 : 0)
                || queries.stream().anyMatch(focus -> focus.getRole() != role)
                || queries.stream().anyMatch(focus -> focus.getTypedValue().getIngredient()
                        instanceof ItemStack stack && stack.is(Items.WATER_BUCKET)) != bucket
                || queries.stream().anyMatch(focus -> focus.getTypedValue().getIngredient()
                        instanceof FluidStack stack && stack.getFluid() == Fluids.WATER) != fluid) {
            throw new AssertionError("Incorrect JEI focus targets: " + queries);
        }
        for (var target : queries) {
            plugin.getRecipeTypes(target);
        }
        queries.clear();
    }

    @SuppressWarnings("unchecked")
    private static <V> ITypedIngredient<V> typed(V ingredient) {
        return (ITypedIngredient<V>) stub(ITypedIngredient.class, (self, method, args) -> switch (method.getName()) {
            case "getIngredient" -> ingredient;
            case "getType" -> ingredient instanceof ItemStack ? VanillaTypes.ITEM_STACK : ForgeTypes.FLUID_STACK;
            default -> throw new AssertionError(method);
        });
    }

    @SuppressWarnings("unchecked")
    private static <V> IFocus<V> focus(RecipeIngredientRole role, ITypedIngredient<V> ingredient) {
        return (IFocus<V>) stub(IFocus.class, (self, method, args) -> switch (method.getName()) {
            case "getRole" -> role;
            case "getTypedValue" -> ingredient;
            case "toString" -> role + " " + ingredient.getIngredient();
            default -> throw new AssertionError(method);
        });
    }

    private static <T> T stub(Class<T> type, InvocationHandler handler) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, handler));
    }
}
