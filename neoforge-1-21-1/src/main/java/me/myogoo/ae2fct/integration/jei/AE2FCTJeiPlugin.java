package me.myogoo.ae2fct.integration.jei;

import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.GenericStack;
import com.google.common.collect.MapMaker;
import me.myogoo.ae2fct.Ae2fct;
import me.myogoo.ae2fct.config.FluidCraftingConfig;
import me.myogoo.ae2fct.init.AE2FCTDataComponent;
import me.myogoo.ae2fct.init.AE2FCTItems;
import me.myogoo.ae2fct.integration.recipeviewer.VirtualFluidBlacklistRecipes;
import me.myogoo.ae2fct.util.FluidCraftingHelper;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.IRecipeSlotBuilder;
import mezz.jei.api.gui.builder.ITooltipBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.neoforge.NeoForgeTypes;
import mezz.jei.api.recipe.IFocus;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.advanced.IRecipeManagerPlugin;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.registration.IAdvancedRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Set;

@JeiPlugin
public final class AE2FCTJeiPlugin implements IModPlugin, IRecipeManagerPlugin {
    private static final RecipeType<RecipeHolder<CraftingRecipe>> VIRTUAL_FLUID_BLACKLIST =
            new RecipeType<>(VirtualFluidBlacklistRecipes.CATEGORY_ID, recipeHolderClass());
    // A returned ME clickable and a JEI sidebar entry can contain identical water. Mark the
    // typed object, never the fluid value. weakKeys uses identity and doesn't retain old slots.
    private static final Set<ITypedIngredient<?>> meFluidIngredients =
            Collections.newSetFromMap(new MapMaker().weakKeys().makeMap());
    private static IJeiRuntime runtime;

    @Override
    public ResourceLocation getPluginUid() {
        return ResourceLocation.fromNamespaceAndPath(Ae2fct.MODID, "virtual_fluid_lookup");
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        registration.addRecipeCategories(new VirtualFluidBlacklistCategory(registration.getJeiHelpers().getGuiHelper()));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return;
        }

        registration.addRecipes(VIRTUAL_FLUID_BLACKLIST,
                VirtualFluidBlacklistRecipes.fromLocalConfig(minecraft.level.getRecipeManager()));
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addRecipeCatalyst(AE2FCTItems.TERMINAL_FLUID_INTERACT_CARD.get(), VIRTUAL_FLUID_BLACKLIST);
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
        meFluidIngredients.clear();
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
        FluidStack fluid;
        boolean showBucket;
        boolean showFluid;
        var source = focus.getTypedValue();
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

        // Targets are ordinary, unmarked ingredients, so nested public lookups do not expand again.
        var ingredientManager = runtime.getIngredientManager();
        var factory = runtime.getJeiHelpers().getFocusFactory();
        List<IFocus<?>> targets = new ArrayList<>(2);
        if (showBucket) {
            var bucket = FluidUtil.getFilledBucket(fluid);
            if (!bucket.isEmpty()) {
                ingredientManager.createTypedIngredient(VanillaTypes.ITEM_STACK, bucket, false)
                        .ifPresent(typed -> targets.add(factory.createFocus(focus.getRole(), typed)));
            }
        }
        if (showFluid) {
            ingredientManager.createTypedIngredient(NeoForgeTypes.FLUID_STACK, fluid, false)
                    .ifPresent(typed -> targets.add(factory.createFocus(focus.getRole(), typed)));
        }
        return targets;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Class<RecipeHolder<CraftingRecipe>> recipeHolderClass() {
        return (Class) RecipeHolder.class;
    }

    private static final class VirtualFluidBlacklistCategory implements IRecipeCategory<RecipeHolder<CraftingRecipe>> {
        private static final int WIDTH = 118;
        private static final int HEIGHT = 68;
        private final IDrawable icon;
        private final IDrawable arrow;

        private VirtualFluidBlacklistCategory(IGuiHelper guiHelper) {
            this.icon = guiHelper.createDrawableIngredient(VanillaTypes.ITEM_STACK,
                    new ItemStack(AE2FCTItems.TERMINAL_FLUID_INTERACT_CARD.get()));
            this.arrow = guiHelper.getRecipeArrow();
        }

        @Override
        public RecipeType<RecipeHolder<CraftingRecipe>> getRecipeType() {
            return VIRTUAL_FLUID_BLACKLIST;
        }

        @Override
        public Component getTitle() {
            return VirtualFluidBlacklistRecipes.TITLE;
        }

        @Override
        public int getWidth() {
            return WIDTH;
        }

        @Override
        public int getHeight() {
            return HEIGHT;
        }

        @Override
        public IDrawable getIcon() {
            return icon;
        }

        @Override
        public void setRecipe(IRecipeLayoutBuilder builder, RecipeHolder<CraftingRecipe> recipe, IFocusGroup focuses) {
            IRecipeSlotBuilder[] grid = new IRecipeSlotBuilder[9];
            for (int i = 0; i < grid.length; i++) {
                grid[i] = builder.addInputSlot(i % 3 * 18, i / 3 * 18)
                        .setStandardSlotBackground();
            }

            var ingredients = recipe.value().getIngredients();
            for (int i = 0; i < ingredients.size(); i++) {
                int gridSlot = VirtualFluidBlacklistRecipes.gridSlot(recipe, i);
                grid[gridSlot].addIngredients(ingredients.get(i));
            }

            RegistryAccess registryAccess = Minecraft.getInstance().level.registryAccess();
            builder.addOutputSlot(92, 14)
                    .setOutputSlotBackground()
                    .addItemStack(VirtualFluidBlacklistRecipes.result(recipe, registryAccess));
        }

        @Override
        public void draw(RecipeHolder<CraftingRecipe> recipe, IRecipeSlotsView recipeSlotsView, GuiGraphics guiGraphics,
                double mouseX, double mouseY) {
            arrow.draw(guiGraphics, 60, 18);
            guiGraphics.drawString(Minecraft.getInstance().font, VirtualFluidBlacklistRecipes.FOOTER, 0, 58, 0xFF808080,
                    false);
        }

        @Override
        public void getTooltip(ITooltipBuilder tooltip, RecipeHolder<CraftingRecipe> recipe,
                IRecipeSlotsView recipeSlotsView, double mouseX, double mouseY) {
            if (mouseY >= 56) {
                tooltip.add(VirtualFluidBlacklistRecipes.FOOTER_TOOLTIP);
            }
        }
    }
}
