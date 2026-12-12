package me.myogoo.ae2fct.integration.jei;

import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.GenericStack;
import com.google.common.collect.MapMaker;
import me.myogoo.ae2fct.Ae2fct;
import me.myogoo.ae2fct.config.FluidCraftingConfig;
import me.myogoo.ae2fct.init.AE2FCTItems;
import me.myogoo.ae2fct.integration.recipeviewer.VirtualFluidBlacklistRecipes;
import me.myogoo.ae2fct.util.FluidCraftingHelper;
import me.myogoo.ae2fct.util.VirtualFluidStorage;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.forge.ForgeTypes;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.recipe.IFocus;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.advanced.IRecipeManagerPlugin;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.registration.IAdvancedRegistration;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidUtil;
import net.minecraftforge.fml.ModList;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

@JeiPlugin
public final class AE2FCTJeiPlugin implements IModPlugin, IRecipeManagerPlugin {
    // AEFluidKey.toStack allocates a fresh stack for every ME slot read. Legacy JEI replaces
    // its typed wrapper before creating a focus, so track the stack object, not its contents.
    private static final Set<FluidStack> meFluidStacks =
            Collections.newSetFromMap(new MapMaker().weakKeys().makeMap());
    private static IJeiRuntime runtime;

    @Override
    public ResourceLocation getPluginUid() {
        return Ae2fct.makeId("virtual_fluid_lookup");
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        registration.addRecipeCategories(new VirtualFluidBlacklistJeiCategory(
                registration.getJeiHelpers().getGuiHelper()));
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addRecipeCatalyst(AE2FCTItems.TERMINAL_FLUID_INTERACT_CARD.get(),
                VirtualFluidBlacklistJeiCategory.TYPE);
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        var level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        registration.addRecipes(VirtualFluidBlacklistJeiCategory.TYPE,
                VirtualFluidBlacklistRecipes.fromLocalConfig(level.getRecipeManager(), level.registryAccess()));
    }

    @Override
    public void registerAdvanced(IAdvancedRegistration registration) {
        if (!ModList.get().isLoaded("emi")) {
            registration.addRecipeManagerPlugin(this);
        }
    }

    @Override
    public void onRuntimeAvailable(IJeiRuntime runtime) {
        AE2FCTJeiPlugin.runtime = runtime;
    }

    @Override
    public void onRuntimeUnavailable() {
        runtime = null;
        meFluidStacks.clear();
    }

    @Override
    public <V> List<RecipeType<?>> getRecipeTypes(IFocus<V> focus) {
        List<IFocus<?>> targets = fluidTargets(focus);
        if (targets.isEmpty()) {
            return List.of();
        }
        return runtime.getRecipeManager().createRecipeCategoryLookup().limitFocus(targets).get()
                .<RecipeType<?>>map(IRecipeCategory::getRecipeType).toList();
    }

    @Override
    public <T, V> List<T> getRecipes(IRecipeCategory<T> category, IFocus<V> focus) {
        List<IFocus<?>> targets = fluidTargets(focus);
        if (targets.isEmpty()) {
            return List.of();
        }
        return runtime.getRecipeManager().createRecipeLookup(category.getRecipeType()).limitFocus(targets).get().toList();
    }

    @Override
    public <T> List<T> getRecipes(IRecipeCategory<T> category) {
        return List.of();
    }

    public static void markMeFluidIngredient(ITypedIngredient<?> ingredient) {
        if (ingredient.getType() == ForgeTypes.FLUID_STACK && ingredient.getIngredient() instanceof FluidStack stack) {
            meFluidStacks.add(stack);
        }
    }

    public static void inheritMeFluidSource(ITypedIngredient<?> original, ITypedIngredient<?> copied) {
        if (original != copied && original.getIngredient() instanceof FluidStack source && meFluidStacks.contains(source)) {
            markMeFluidIngredient(copied);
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
        FluidStack fluid;
        boolean showBucket;
        boolean showFluid;
        var source = focus.getTypedValue();
        if (source.getIngredient() instanceof ItemStack item) {
            var virtual = FluidCraftingHelper.isVirtualFluidItem(item)
                    ? VirtualFluidStorage.get(item) : null;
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
        } else if (source.getIngredient() instanceof FluidStack nativeFluid && meFluidStacks.contains(nativeFluid)
                && FluidCraftingConfig.showBucketRecipesForAe2FluidKeys()) {
            fluid = new FluidStack(nativeFluid, (int) AEFluidKey.AMOUNT_BUCKET);
            showBucket = true;
            showFluid = false; // JEI already handles the original fluid focus.
        } else {
            return List.of();
        }
        if (fluid.isEmpty()) {
            return List.of();
        }

        // Targets are ordinary, unmarked ingredients, so nested public lookups do not expand again.
        var ingredientManager = runtime.getIngredientManager();
        var factory = runtime.getJeiHelpers().getFocusFactory();
        List<IFocus<?>> targets = new ArrayList<>(2);
        if (showBucket) {
            var bucket = FluidUtil.getFilledBucket(fluid);
            if (!bucket.isEmpty()) {
                ingredientManager.createTypedIngredient(VanillaTypes.ITEM_STACK, bucket)
                        .ifPresent(typed -> targets.add(factory.createFocus(focus.getRole(), typed)));
            }
        }
        if (showFluid) {
            ingredientManager.createTypedIngredient(ForgeTypes.FLUID_STACK, fluid)
                    .ifPresent(typed -> targets.add(factory.createFocus(focus.getRole(), typed)));
        }
        return targets;
    }
}
