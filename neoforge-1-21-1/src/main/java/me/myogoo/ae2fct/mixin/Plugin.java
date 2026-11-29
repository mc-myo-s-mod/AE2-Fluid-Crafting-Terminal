package me.myogoo.ae2fct.mixin;

import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.LoadingModList;
import net.neoforged.fml.loading.moddiscovery.ModInfo;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.nio.file.Files;
import java.util.List;
import java.util.Set;

public final class Plugin implements IMixinConfigPlugin {
    @Override
    public void onLoad(String mixinPackage) {
    }

    @Override
    public String getRefMapperConfig() {
        return "";
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        if (mixinClassName.endsWith(".ETRecipeTransferPreviewMixin")) {
            return isLoaded("extendedterminal") && isLoaded("emi");
        }
        if (mixinClassName.endsWith(".ETJeiRecipeTransferMixin")) {
            if (!isLoaded("extendedterminal") || !isLoaded("jei") || isLoaded("emi")) {
                return false;
            }
            if (targetClassName.contains(".extendedcrafting.")) {
                return isLoaded("extendedcrafting");
            }
            if (targetClassName.contains(".avaritiaRe.") || targetClassName.contains(".avaritiaNeo.")) {
                var avaritia = LoadingModList.get().getModFileById("avaritia");
                if (avaritia == null) {
                    return false;
                }
                String recipeClass = targetClassName.contains(".avaritiaNeo.")
                        ? "net/byAqua3/avaritia/recipe/RecipeExtremeCrafting.class"
                        : "committee/nova/mods/avaritia/api/common/crafting/ITierCraftingRecipe.class";
                return Files.exists(avaritia.getFile().findResource(recipeClass));
            }
            return true;
        }
        if (mixinClassName.contains(".rei.")) {
            return isLoaded("roughlyenoughitems");
        }
        if (mixinClassName.endsWith(".RecipeTransferPreviewMixin")) {
            if (targetClassName.contains(".emi.")) {
                return isLoaded("emi");
            }
            if (targetClassName.contains(".rei.")) {
                return isLoaded("roughlyenoughitems");
            }
            return isLoaded("ae2jeiintegration") && isLoaded("jei");
        }
        if (mixinClassName.contains(".fastsuite.")) {
            return isLoaded("fastsuite");
        }
        if (mixinClassName.contains(".et.")) {
            return isLoaded("extendedterminal");
        }
        if (mixinClassName.contains(".emi.")) {
            return isLoaded("emi");
        }
        if (mixinClassName.endsWith(".AEGuiContainerHandlerMixin")) {
            return !isLoaded("emi") && isLoaded("jei") && isLoaded("ae2jeiintegration");
        }
        if (mixinClassName.contains(".jei.")) {
            return !isLoaded("emi") && isLoaded("jei");
        }
        return true;
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
    }

    @Override
    public List<String> getMixins() {
        return List.of();
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }

    private static boolean isLoaded(String modId) {
        return ModList.get() != null
                ? ModList.get().isLoaded(modId)
                : LoadingModList.get().getMods().stream().map(ModInfo::getModId).anyMatch(modId::equals);
    }
}
