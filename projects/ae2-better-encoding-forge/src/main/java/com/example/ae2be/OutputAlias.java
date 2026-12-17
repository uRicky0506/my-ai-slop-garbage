package com.example.ae2be;

import appeng.api.crafting.IPatternDetails;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.crafting.pattern.AEProcessingPattern;

// Only used by AE2's output index. Crafting jobs use the original pattern.
public record OutputAlias(AEProcessingPattern pattern, GenericStack primaryOutput) implements IPatternDetails {
    @Override
    public AEItemKey getDefinition() {
        return pattern.getDefinition();
    }

    @Override
    public IInput[] getInputs() {
        return pattern.getInputs();
    }

    @Override
    public GenericStack getPrimaryOutput() {
        return primaryOutput;
    }

    @Override
    public GenericStack[] getOutputs() {
        return pattern.getOutputs();
    }
}
