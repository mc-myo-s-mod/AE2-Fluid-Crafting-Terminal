package me.myogoo.ae2fct.integration.jei;

import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.GenericStack;
import com.google.common.collect.MapMaker;
import me.myogoo.ae2fct.Ae2fct;
import me.myogoo.ae2fct.config.FluidCraftingConfig;
import me.myogoo.ae2fct.init.AE2FCTDataComponent;
import me.myogoo.ae2fct.init.AE2FCTItems;
import me.myogoo.ae2fct.integration.BlacklistRecipe;
import me.myogoo.ae2fct.util.FluidCraftingHelper;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.neoforge.NeoForgeTypes;
import mezz.jei.api.recipe.IFocus;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.advanced.IRecipeManagerPlugin;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.recipe.types.IRecipeType;
import mezz.jei.api.registration.IAdvancedRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

@JeiPlugin
public final class AE2FCTJeiPlugin implements IModPlugin, IRecipeManagerPlugin {
    // A JEI sidebar entry can have the same fluid value. Weak keys identify only the ME object.
    private static final Set<ITypedIngredient<?>> meFluidIngredients =
            Collections.newSetFromMap(new MapMaker().weakKeys().makeMap());
    private static IJeiRuntime runtime;

    @Override
    public Identifier getPluginUid() {
        return Ae2fct.makeId("virtual_fluid_lookup");
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        registration.addRecipeCategories(new BlacklistRecipeCategory(registration.getJeiHelpers().getGuiHelper()));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        registration.addRecipes(BlacklistRecipeCategory.TYPE, BlacklistRecipe.load());
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addCraftingStation(BlacklistRecipeCategory.TYPE, AE2FCTItems.TERMINAL_FLUID_INTERACT_CARD.get());
    }

    @Override
    public void registerAdvanced(IAdvancedRegistration registration) {
        registration.addRecipeManagerPlugin(this);
    }

    @Override
    public void onRuntimeAvailable(IJeiRuntime runtime) {
        AE2FCTJeiPlugin.runtime = runtime;
    }

    @Override
    public void onRuntimeUnavailable() {
        runtime = null;
        meFluidIngredients.clear();
    }

    @Override
    public <V> List<IRecipeType<?>> getRecipeTypes(IFocus<V> focus) {
        List<IFocus<?>> targets = fluidTargets(focus);
        if (targets.isEmpty()) {
            return List.of();
        }
        return runtime.getRecipeManager().createRecipeCategoryLookup().limitFocus(targets).get()
                .<IRecipeType<?>>map(IRecipeCategory::getRecipeType).toList();
    }

    @Override
    public <T, V> List<T> getRecipes(IRecipeType<T> type, IFocus<V> focus) {
        List<IFocus<?>> targets = fluidTargets(focus);
        if (targets.isEmpty()) {
            return List.of();
        }
        return runtime.getRecipeManager().createRecipeLookup(type).limitFocus(targets).get().toList();
    }

    @Override
    public <T> List<T> getRecipes(IRecipeType<T> type) {
        return List.of();
    }

    public static void markMeFluidIngredient(ITypedIngredient<?> ingredient) {
        if (ingredient.getType() == NeoForgeTypes.FLUID_STACK) {
            meFluidIngredients.add(ingredient);
        }
    }

    public static IFocusGroup withFluidLayoutFocuses(IFocusGroup original) {
        List<IFocus<?>> expanded = null;
        for (var focus : original.getAllFocuses()) {
            var targets = fluidTargets(focus);
            if (!targets.isEmpty()) {
                if (expanded == null) {
                    expanded = new ArrayList<>(original.getAllFocuses());
                }
                expanded.addAll(targets);
            }
        }
        return expanded == null ? original : runtime.getJeiHelpers().getFocusFactory().createFocusGroup(expanded);
    }

    private static List<IFocus<?>> fluidTargets(IFocus<?> focus) {
        if (runtime == null) {
            return List.of();
        }
        var source = focus.getTypedValue();
        FluidStack fluid;
        boolean showBucket;
        boolean showFluid;
        if (source.getIngredient() instanceof ItemStack item) {
            var virtual = FluidCraftingHelper.isVirtualFluidItem(item)
                    ? item.get(AE2FCTDataComponent.VIRTUAL_FLUID) : null;
            var wrapped = GenericStack.unwrapItemStack(item);
            if (virtual != null) {
                fluid = virtual.fluid();
                showBucket = FluidCraftingConfig.showBucketRecipesForVirtualFluids();
                showFluid = FluidCraftingConfig.showFluidRecipesForVirtualFluids();
            } else if (wrapped != null && wrapped.what() instanceof AEFluidKey key
                    && FluidCraftingConfig.showBucketRecipesForAe2FluidKeys()) {
                fluid = key.toStack((int) AEFluidKey.AMOUNT_BUCKET);
                showBucket = true;
                showFluid = true;
            } else {
                return List.of();
            }
        } else if (source.getIngredient() instanceof FluidStack nativeFluid && meFluidIngredients.contains(source)
                && FluidCraftingConfig.showBucketRecipesForAe2FluidKeys()) {
            fluid = nativeFluid.copyWithAmount((int) AEFluidKey.AMOUNT_BUCKET);
            showBucket = true;
            showFluid = false; // JEI already handles the original fluid focus.
        } else {
            return List.of();
        }
        if (fluid.isEmpty()) {
            return List.of();
        }

        // Unmarked bucket/fluid targets don't re-enter the translation in nested public lookups.
        var ingredients = runtime.getIngredientManager();
        var factory = runtime.getJeiHelpers().getFocusFactory();
        List<IFocus<?>> targets = new ArrayList<>(2);
        if (showBucket) {
            var bucket = fluid.getFluidType().getBucket(fluid);
            if (!bucket.isEmpty()) {
                ingredients.createTypedIngredient(VanillaTypes.ITEM_STACK, bucket, false)
                        .ifPresent(typed -> targets.add(factory.createFocus(focus.getRole(), typed)));
            }
        }
        if (showFluid) {
            ingredients.createTypedIngredient(NeoForgeTypes.FLUID_STACK, fluid, false)
                    .ifPresent(typed -> targets.add(factory.createFocus(focus.getRole(), typed)));
        }
        return targets;
    }
}
