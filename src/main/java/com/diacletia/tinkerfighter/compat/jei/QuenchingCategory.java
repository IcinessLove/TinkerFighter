package com.diacletia.tinkerfighter.compat.jei;

import com.diacletia.tinkerfighter.TinkerFighter;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.IRecipeSlotBuilder;
import mezz.jei.api.gui.builder.ITooltipBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Items;

/**
 * 淬火页布局（宽 152，高 64）：
 * [原物品] 熔炉 → [热的物品] 炼药锅 → [产物]
 * 下面三行文字说明步骤和时限。
 */
public class QuenchingCategory implements IRecipeCategory<QuenchingRecipe>
{
    private static final int WIDTH = 152;
    private static final int HEIGHT = 64;
    private static final int FURNACE_X = 21;
    private static final int CAULDRON_X = 87;
    private static final int ICON_Y = 4;

    private final IDrawable icon;
    private final IDrawable arrow;
    private final IDrawable furnace;
    private final IDrawable cauldron;

    public QuenchingCategory(IGuiHelper guiHelper)
    {
        this.icon = guiHelper.createDrawableItemLike(Items.CAULDRON);
        this.arrow = guiHelper.getRecipeArrow();
        this.furnace = guiHelper.createDrawableItemLike(Items.FURNACE);
        this.cauldron = guiHelper.createDrawableItemLike(Items.CAULDRON);
    }

    private static String key(String suffix)
    {
        return "jei." + TinkerFighter.MOD_ID + ".quenching" + suffix;
    }

    private static MutableComponent timingText(QuenchingRecipe recipe, String suffix)
    {
        return Component.translatable(key(recipe.tungstenSteel() ? suffix + ".tungsten_steel" : suffix));
    }

    @Override
    public RecipeType<QuenchingRecipe> getRecipeType()
    {
        return TFJeiPlugin.QUENCHING;
    }

    @Override
    public Component getTitle()
    {
        return Component.translatable(key(""));
    }

    @Override
    public int getWidth()
    {
        return WIDTH;
    }

    @Override
    public int getHeight()
    {
        return HEIGHT;
    }

    @Override
    public IDrawable getIcon()
    {
        return icon;
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, QuenchingRecipe recipe, IFocusGroup focuses)
    {
        IRecipeSlotBuilder input = builder.addSlot(RecipeIngredientRole.INPUT, 1, 5).setStandardSlotBackground().addItemStacks(recipe.inputs());
        // 热的物品只是中间状态，不参与 JEI 的用途/配方查找
        IRecipeSlotBuilder hot = builder.addSlot(RecipeIngredientRole.RENDER_ONLY, 67, 5).setStandardSlotBackground().addItemStacks(recipe.hots());
        IRecipeSlotBuilder output = builder.addSlot(RecipeIngredientRole.OUTPUT, 133, 5).setStandardSlotBackground().addItemStacks(recipe.outputs());
        builder.createFocusLink(input, hot, output);
    }

    @Override
    public void draw(QuenchingRecipe recipe, IRecipeSlotsView slots, GuiGraphics graphics, double mouseX, double mouseY)
    {
        furnace.draw(graphics, FURNACE_X, ICON_Y);
        arrow.draw(graphics, FURNACE_X + 18, 5);
        cauldron.draw(graphics, CAULDRON_X, ICON_Y);
        arrow.draw(graphics, CAULDRON_X + 18, 5);
        Font font = Minecraft.getInstance().font;
        graphics.drawString(font, timingText(recipe, ".heat"), 0, 30, 0xFF404040, false);
        graphics.drawString(font, timingText(recipe, ".quench"), 0, 41, 0xFF404040, false);
        graphics.drawString(font, timingText(recipe, ".cool"), 0, 52, 0xFF808080, false);
    }

    @Override
    public void getTooltip(ITooltipBuilder tooltip, QuenchingRecipe recipe, IRecipeSlotsView slots, double mouseX, double mouseY)
    {
        if (over(mouseX, mouseY, FURNACE_X))
        {
            tooltip.add(timingText(recipe, ".furnace_tip"));
        }
        else if (over(mouseX, mouseY, CAULDRON_X))
        {
            tooltip.add(Component.translatable(key(".cauldron_tip")));
            tooltip.add(timingText(recipe, ".cool").withStyle(ChatFormatting.GRAY));
        }
    }

    private static boolean over(double mouseX, double mouseY, int x)
    {
        return mouseX >= x && mouseX < x + 16 && mouseY >= ICON_Y && mouseY < ICON_Y + 16;
    }

    @Override
    public ResourceLocation getRegistryName(QuenchingRecipe recipe)
    {
        return recipe.id();
    }
}
