# Changelog

## 15.1.2 (Minecraft 1.20.1)

- Restored JEI support from `15.32.0.173` onward, except the broken Forge builds `15.70.0.221` and `15.71.0.222`. Fluid lookups keep the matching bucket visible in recipes without changing ordinary JEI fluid entries.

## 15.1.1 (Minecraft 1.20.1)

### Fixes
- Fixed virtual-fluid recipe/usage shortcuts and AE2 fluid-key bucket lookup with modern JEI input handling, preserving recipe-viewer settings and native lookup fallback.
- Fixed virtual XP buckets not crafting Mob Grinding Utils chicken feed used to obtain rotten eggs. Fluid tags, bucket amounts, and the recipe blacklist remain enforced.
- Require exactly 1000 mB for ordinary virtual-bucket ingredients.
- Do not offer virtual fluid for recipe transfer or missing-ingredient previews when the ingredient rejects the virtual bucket, including NBT-sensitive buckets.

### Compatibility
- JEI remains optional; when installed, version `15.71.0.223` or newer is required. This is the first modern Forge JEI build with the input-interface reobfuscation fix; `.221` and `.222` crash during GUI input handling.

## 15.1.0 (Minecraft 1.20.1)

### Fixes
- Fixed virtual creosote buckets not matching Immersive Engineering's fluid ingredients, including treated wood crafting. Blacklisted recipes still require real buckets.
- Fixed REI recipe/usage shortcuts for virtual fluids and added filled-bucket results when looking up AE2 fluid keys, respecting the recipe-viewer config.
- Fixed the virtual-fluid blacklist's EMI rendering error caused by a zero-duration animated arrow.
- Fixed returned virtual fluids remaining in the client offhand after closing a terminal, allowing duplication in creative mode.
- Fixed FastSuite/PolyEng bypassing the virtual fluid recipe blacklist during manual crafting, while keeping real filled buckets valid.
- Rechecked the blacklist before using cached crafting and pattern recipes.
- Fixed a Forge production startup crash caused by the missing Minecraft method mapping in the virtual fluid blacklist sync mixin.
- Fixed virtual fluid ghost ingredients being refunded from AE2 fake pattern slots when closing terminals.
- Blocked AE2FCT virtual fluid usage for recipes listed in the virtual fluid recipe blacklist, while keeping real filled buckets valid.

### Features
- Open the virtual-fluid blacklist category with the usage key on the Terminal Fluid Interact Card in JEI, EMI, or REI.
- Added common QoL config.
    - `QoL`: allows fluid terminal interaction without the Terminal Fluid Interact Card.
- Added JEI/EMI/REI virtual fluid recipe lookup, configurable from the Myotus terminal config tab.
- Added a read-only JEI/EMI/REI category for recipes listed in `recipe_transfer.virtualFluidRecipeBlacklist`.

### Versions
- Updated Myotus to `15.1.0`.
