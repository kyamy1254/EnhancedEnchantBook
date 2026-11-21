package net.akabox.enhancedenchantbook.listener;

import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import io.papermc.paper.datacomponent.DataComponentTypes;

public final class ToolCosts {
    private ToolCosts() {}
    public static int nominal(Material block,ItemStack tool) {
        var component=tool.getData(DataComponentTypes.TOOL);
        return nominal(block.getHardness(),component==null?0:component.damagePerBlock());
    }
    public static int nominal(double hardness,int damagePerBlock) { return hardness==0?0:Math.max(0,damagePerBlock); }
    public static int supplement(int required,int nominalPaid) { return Math.max(0,required-nominalPaid); }
    public static boolean acceptsBookStack(int count) { return count==1; }
}
