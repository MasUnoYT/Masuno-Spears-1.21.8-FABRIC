package net.masuno.mixin;

import net.masuno.spear.ModItems;
import net.masuno.spear.SpearUpgradeManager;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.SmithingScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.server.network.ServerPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Mixin to detect when a player upgrades a diamond spear to netherite at a smithing table
 */
@Mixin(SmithingScreenHandler.class)
public class SmithingScreenHandlerMixin {

    @Inject(method = "onTakeOutput", at = @At("HEAD"))
    private void onTakeOutput(PlayerEntity player, ItemStack stack, CallbackInfo ci) {
        // Check if the output is a netherite spear
        if (stack.getItem() == ModItems.NETHERITE_SPEAR && player instanceof ServerPlayerEntity serverPlayer) {
            // Notify the upgrade manager that this player crafted a netherite spear
            SpearUpgradeManager.getInstance().onNetheriteUpgrade(serverPlayer);
        }
    }
}
