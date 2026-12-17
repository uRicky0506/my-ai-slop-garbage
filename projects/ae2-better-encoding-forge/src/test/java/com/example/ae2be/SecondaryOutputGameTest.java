package com.example.ae2be;

import java.util.concurrent.Future;

import appeng.api.config.Actionable;
import appeng.api.parts.PartHelper;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.networking.crafting.CalculationStrategy;
import appeng.api.networking.crafting.ICraftingPlan;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.blockentity.crafting.PatternProviderBlockEntity;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.core.definitions.AEParts;
import appeng.menu.me.items.PatternEncodingTermMenu;
import appeng.me.helpers.MachineSource;
import appeng.parts.encoding.EncodingMode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Ae2BetterEncoding.ID)
@PrefixGameTestTemplate(false)
public final class SecondaryOutputGameTest {
    @GameTest(template = "processing", timeoutTicks = 300)
    public static void craftSecondaryOutput(GameTestHelper test) {
        verifyAddon(test, "wcwt", "com.lhy.wcwt.menu.WirelessComprehensiveWorkTerminalMenu");
        verifyAddon(test, "ae2peat", "yuuki1293.ae2peat.menu.PatternEncodingAccessTermMenu");
        var providerPos = new BlockPos(2, 1, 2);
        var chestPos = new BlockPos(3, 1, 2);
        var drivePos = new BlockPos(1, 1, 2);
        test.setBlock(providerPos, AEBlocks.PATTERN_PROVIDER.block());
        test.setBlock(chestPos, Blocks.CHEST);
        test.setBlock(drivePos, AEBlocks.DRIVE.block());
        test.setBlock(new BlockPos(2, 2, 2), AEBlocks.CREATIVE_ENERGY_CELL.block());
        test.setBlock(new BlockPos(2, 1, 3), AEBlocks.CRAFTING_STORAGE_1K.block());

        var level = test.getLevel();
        var provider = (PatternProviderBlockEntity) level.getBlockEntity(test.absolutePos(providerPos));
        var chest = (ChestBlockEntity) level.getBlockEntity(test.absolutePos(chestPos));
        var drive = (DriveBlockEntity) level.getBlockEntity(test.absolutePos(drivePos));
        drive.getInternalInventory().setItemDirect(0, AEItems.ITEM_CELL_1K.stack());

        var raw = AEItemKey.of(Items.IRON_ORE);
        var primary = AEItemKey.of(Items.IRON_INGOT);
        var secondary = AEItemKey.of(Items.GOLD_NUGGET);
        var player = FakePlayerFactory.getMinecraft(level);
        var part = PartHelper.setPart(level, test.absolutePos(new BlockPos(4, 1, 4)), Direction.NORTH,
                player, AEParts.PATTERN_ENCODING_TERMINAL.asItem());
        var logic = part.getLogic();
        var menu = new PatternEncodingTermMenu(1, player.getInventory(), part);
        menu.setMode(EncodingMode.PROCESSING);
        var toggle = (EncodingMenu) (Object) menu;
        toggle.ae2be$setEnabled(true);
        menu.encode(); // An empty processing recipe must be handled while the toggle is on.
        logic.getEncodedInputInv().setStack(0, new GenericStack(raw, 1));
        logic.getEncodedOutputInv().setStack(0, new GenericStack(primary, 1));
        logic.getEncodedOutputInv().setStack(1, new GenericStack(secondary, 2));
        logic.getBlankPatternInv().setItemDirect(0, AEItems.BLANK_PATTERN.stack());
        toggle.ae2be$setEnabled(false);
        menu.encode();
        var pattern = logic.getEncodedPatternInv().getStackInSlot(0).copy();
        test.assertTrue(PatternDetailsHelper.isEncodedPattern(pattern), "Terminal did not encode a processing pattern");
        test.assertTrue(!SecondaryRequests.isEnabled(pattern.getTag()), "Disabled toggle must not mark the pattern");
        toggle.ae2be$setEnabled(true);
        menu.encode();
        var marked = logic.getEncodedPatternInv().getStackInSlot(0).copy();
        test.assertTrue(SecondaryRequests.isEnabled(marked.getTag()), "Terminal did not save the enabled toggle");
        var patternInventory = provider.getLogic().getPatternInv();
        patternInventory.setItemDirect(0, pattern);

        test.runAfterDelay(40, () -> {
            var grid = provider.getMainNode().getGrid();
            var craft = grid.getCraftingService();
            var inventory = grid.getStorageService().getInventory();
            var source = new MachineSource(provider);
            test.assertTrue(drive.getMainNode().getGrid() == grid && drive.getMainNode().isOnline(),
                    "Test drive must be online on the provider's network");
            test.assertTrue(craft.isCraftable(primary), "Unmarked pattern must offer its primary output");
            test.assertTrue(!craft.isCraftable(secondary), "Unmarked pattern must not offer its byproduct");
            var reloaded = ItemStack.of(marked.save(new CompoundTag()));
            test.assertTrue(SecondaryRequests.isEnabled(reloaded.getTag()), "Flag must survive NBT round-trip");
            patternInventory.setItemDirect(0, reloaded);
            test.assertTrue(craft.isCraftable(secondary), "Marked byproduct must be craftable");
            test.assertTrue(craft.getCraftables(key -> true).contains(secondary), "Terminal must list the byproduct");
            var original = PatternDetailsHelper.decodePattern(reloaded, level);
            test.assertTrue(craft.getCraftingFor(secondary).contains(original),
                    "Crafting job must use the actual provider pattern");
            test.assertTrue(inventory.insert(raw, 8, Actionable.MODULATE, source) == 8, "Failed to insert test input");

            var plan = craft.beginCraftingCalculation(level, () -> source, secondary, 4,
                    CalculationStrategy.REPORT_MISSING_ITEMS);
            test.startSequence()
                    .thenWaitUntil(() -> test.assertTrue(plan.isDone(), "Waiting for AE2 crafting calculation"))
                    .thenExecute(() -> {
                        var calculated = completedPlan(plan);
                        test.assertTrue(calculated.patternTimes().getOrDefault(original, 0L) == 2,
                                "Requesting 4 byproducts must process the pattern twice");
                        test.assertTrue(calculated.usedItems().get(raw) == 2, "Plan must consume two input items");
                        var submitted = craft.submitJob(calculated, null, null, false, source);
                        test.assertTrue(submitted.successful(), "Crafting job rejected: " + submitted.errorCode());
                    })
                    .thenWaitUntil(() -> test.assertTrue(chest.countItem(Items.IRON_ORE) == 2,
                            "Waiting for two inputs to reach the processing chest"))
                    .thenExecute(() -> {
                        chest.clearContent();
                        // The chest stands in for a machine producing one main output and two byproducts per input.
                        test.assertTrue(inventory.insert(primary, 2, Actionable.MODULATE, source) == 2,
                                "Failed to return the two primary outputs");
                        test.assertTrue(inventory.insert(secondary, 4, Actionable.MODULATE, source) == 4,
                                "Failed to return the four requested byproducts");
                    })
                    .thenWaitUntil(() -> {
                        test.assertTrue(!craft.isRequesting(secondary), "Waiting for the secondary job to finish");
                        test.assertTrue(inventory.getAvailableStacks().get(raw) == 6, "Wrong remaining input count");
                        test.assertTrue(inventory.getAvailableStacks().get(secondary) == 4, "Wrong byproduct count");
                        test.assertTrue(inventory.getAvailableStacks().get(primary) == 2, "Wrong primary output count");
                    })
                    .thenExecute(() -> {
                        patternInventory.setItemDirect(0, pattern);
                        test.assertTrue(!craft.isCraftable(secondary), "Removing the flag must remove the byproduct");
                    })
                    .thenSucceed();
        });
    }

    private static void verifyAddon(GameTestHelper test, String modId, String menuClass) {
        if (ModList.get().isLoaded(modId)) {
            try {
                test.assertTrue(EncodingMenu.class.isAssignableFrom(Class.forName(menuClass)),
                        "Missing terminal integration for " + modId);
            } catch (ClassNotFoundException exception) {
                throw new IllegalStateException("Missing terminal menu for " + modId, exception);
            }
        }
    }

    private static ICraftingPlan completedPlan(Future<ICraftingPlan> plan) {
        try {
            return plan.get();
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(exception);
        } catch (java.util.concurrent.ExecutionException exception) {
            throw new IllegalStateException(exception.getCause());
        }
    }
}
