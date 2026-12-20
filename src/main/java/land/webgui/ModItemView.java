package land.webgui;

import java.util.ArrayList;
import java.util.List;
import land.webgui.protocol.ItemRules;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;

/** An item as {@link ItemRules} sees it: what it is, what it is called, and its custom data. */
final class ModItemView implements ItemRules.Item {
    private final ItemStack stack;
    private CompoundTag data;

    ModItemView(ItemStack stack) {
        this.stack = stack;
    }

    @Override
    public String material() {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
    }

    @Override
    public String name() {
        Component name = stack.get(DataComponents.CUSTOM_NAME);
        return name == null ? null : name.getString();
    }

    @Override
    public List<String> lore() {
        List<String> out = new ArrayList<>();
        ItemLore lore = stack.get(DataComponents.LORE);
        if (lore != null) {
            for (Component line : lore.lines()) out.add(line.getString());
        }
        return out;
    }

    @Override
    public Integer customModelData() {
        var cmd = stack.get(DataComponents.CUSTOM_MODEL_DATA);
        return cmd == null || cmd.floats().isEmpty() ? null : (int) (float) cmd.floats().get(0);
    }

    @Override
    public String itemModel() {
        var model = stack.get(DataComponents.ITEM_MODEL);
        return model == null ? null : model.toString();
    }

    @Override
    public String data(String... path) {
        if (data == null) {
            CustomData custom = stack.get(DataComponents.CUSTOM_DATA);
            data = custom == null ? new CompoundTag() : custom.copyTag();
        }
        CompoundTag at = data;
        for (int i = 0; i < path.length - 1; i++) {
            at = at.getCompoundOrEmpty(path[i]);
        }
        String v = at.getStringOr(path[path.length - 1], "");
        return v.isEmpty() ? null : v;
    }
}
