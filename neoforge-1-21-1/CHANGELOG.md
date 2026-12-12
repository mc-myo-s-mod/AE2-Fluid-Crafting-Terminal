# Changelog

## 19.1.4 (Minecraft 1.21.1)

- Restored support for JEI `19.57.0.446` and newer. Looking up ME or virtual fluids keeps the matching bucket visible in recipes without changing ordinary JEI fluid entries.

## 19.1.3 (Minecraft 1.21.1)

### Fixes
- Fixed virtual-fluid recipe and usage lookup with newer JEI versions.
- Preserve partial virtual-fluid amounts across network transfers and world reloads, and recover them when their storage host is removed.
- Respect ingredient checks when showing virtual-fluid recipe-transfer and missing-ingredient previews.

### Dependencies
- Requires JEI `19.64.0.455` or newer when installed.
- Requires NeoForge `21.1.238` or newer.

## 19.1.2 (Minecraft 1.21.1)

### Fixes
- Fixed a crash with newer JEI versions when loading fluid recipe and usage lookup.

### Dependencies
- Updated JEI to `19.57.0.446`; requires JEI `19.55.0.432` or newer when installed.

## 19.1.1 (Minecraft 1.21.1)

### Features
- Open the virtual-fluid blacklist category with the usage key on the Terminal Fluid Interact Card in JEI, EMI, or REI.
- Added common QoL config.
    - `QoL`: allows fluid terminal interaction without the Terminal Fluid Interact Card.
- Added JEI/EMI/REI virtual fluid recipe lookup, configurable from the Myotus terminal config tab.

### Fixes
- Hide Extended Terminal crafting output when a blacklisted recipe uses virtual fluid, while keeping real-bucket recipes visible.
- Included filled-bucket recipes when looking up native fluids in EMI.
- Ported REI recipe/usage lookup for virtual fluids, combining fluid and filled-bucket results.
- Applied the virtual-fluid blacklist to Extended Terminal's JEI/EMI ingredient previews, keeping real buckets required for blocked recipes.
- Fixed returned virtual fluids remaining in the client offhand after closing a terminal, allowing duplication in creative mode.
- Fixed virtual fluid ghost ingredients being returned from AE2 pattern slots when closing a terminal.
- Enforced the virtual-fluid recipe blacklist for recipe transfer, manual crafting, and crafting pattern encoding while leaving real buckets valid.
- Require a full 1000 mB virtual-fluid bucket for crafting ingredients, preserving amount-sensitive custom fluid ingredients.
- Fixed FastSuite recipe lookup paths bypassing the virtual-fluid recipe blacklist when matching cached recipes.

### Dependencies
- Updated Myotus to `19.1.1`.
