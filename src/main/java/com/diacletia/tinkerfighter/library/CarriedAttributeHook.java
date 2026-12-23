package com.diacletia.tinkerfighter.library;

import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

/** 一件工具放在背包里提供的属性，见 {@link com.diacletia.tinkerfighter.content.modifier.CarriedAttributeModule} */
public interface CarriedAttributeHook
{
    void addCarriedAttributes(IToolStackView tool, ModifierEntry modifier, Sink sink);

    @FunctionalInterface
    interface Sink
    {
        void accept(Attribute attribute, AttributeModifier.Operation operation, double amount);
    }
}
