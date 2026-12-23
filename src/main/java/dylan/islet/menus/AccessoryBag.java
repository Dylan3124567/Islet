package dylan.islet.menus;

import com.mojang.blaze3d.platform.InputConstants;
import dylan.islet.SkyItem;
import dylan.islet.Skyblock;
import dylan.islet.inventory.Commands;
import dylan.islet.inventory.Entry;
import dylan.islet.inventory.Hint;
import dylan.islet.inventory.InventoryLook;
import dylan.islet.inventory.Locks;
import dylan.islet.inventory.Pickup;
import dylan.islet.inventory.Saved;
import dylan.islet.ui.Screens;
import dylan.islet.ui.Ui;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

//The bag is a catalogue. An icon of a missing accessory is not proof the player owns it.
public final class AccessoryBag extends MenuScreen {
    private static final Entry BAG = Commands.find("accessories");
    private static final Pattern TYPE = Pattern.compile("(?i)^(?:a )?(?:(?:VERY )?[A-Z]+ )?(?:DUNGEON |RIFT )?(?:ACCESSORY|HATCESSORY)(?: a)?$");
    private static final Pattern REMOVE = Pattern.compile("(?i)^(?:shift[ -])?(?:(?:right|left)[ -])?click to (?:remove|unequip|take out)\\b.*");
    private static final Pattern ADD = Pattern.compile("(?i)^(?:left[ -])?click to (?:equip|insert|add|store|place)(?: (?:this )?(?:item|accessory))?(?: (?:in|into|to) (?:your|the) (?:accessory )?bag)?[!.]?$");
    private static final long WAIT = 700_000_000L;
    private record Choice(Saved owner, int index, ItemStack item, long expires) {}
    private static Choice opening;
    private Choice chosen;
    private Slot sending;
    private long sentAt;
    private final int start;
    private final Ghost preview;
    private Rect action;

    public static void setup() {
        if (BAG == null) return;
        Screens.add(title -> Menus.settings.revamp && BAG.shows(title), AccessoryBag::new);
        Skyblock.onChange(on -> opening = null);
        ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> {
            if (!(Minecraft.getInstance().gui.screen() instanceof InventoryScreen screen) || !Menus.settings.revamp
                || !InventoryLook.active(screen.getMenu()) || screen.hoveredSlot == null || !ItemStack.matches(screen.hoveredSlot.getItem(), stack)
                || !eligible(screen.hoveredSlot)) return;
            lines.add(Component.translatable("islet.accessory.open").withStyle(ChatFormatting.AQUA));
            lines.add(Component.translatable("islet.accessory.path").withStyle(ChatFormatting.GRAY));
        });
    }

    private static boolean eligible(Slot slot) {
        if (!(slot.container instanceof Inventory) || slot.getContainerSlot() >= Inventory.INVENTORY_SIZE
            || slot.getItem().getCount() != 1 || !slot.getItem().has(DataComponents.CUSTOM_DATA)) return false;
        var lore = SkyItem.lore(slot.getItem());
        for (int i = lore.size() - 1; i >= 0; i--) {
            String line = Skyblock.plain(lore.get(i)).trim();
            if (TYPE.matcher(line).matches())
                return !SkyItem.id(slot.getItem()).isEmpty() && !(Locks.on() && Locks.locked(slot));
            if (SkyItem.rarity(line) != null) return false;
        }
        return false;
    }

    public static boolean open(InventoryScreen screen, MouseButtonEvent event) {
        if (!event.hasShiftDown() || event.button() != InputConstants.MOUSE_BUTTON_RIGHT || BAG == null || !Menus.settings.revamp || !Skyblock.on()
            || !screen.getMenu().getCarried().isEmpty() || Pickup.current(screen) != null) return false;
        var mc = Minecraft.getInstance();
        if (mc.player == null || mc.player.isSpectator() || mc.gui.screen() != screen || mc.player.containerMenu != screen.getMenu()) return false;
        for (Slot slot : screen.getMenu().slots) {
            if (!new Rect(screen.leftPos + slot.x - 1, screen.topPos + slot.y - 1, 18, 18).has(event.x(), event.y())
                || !eligible(slot) || !slot.mayPickup(mc.player)) continue;
            if (Commands.run(BAG)) {
                opening = new Choice(Saved.current(), slot.getContainerSlot(), slot.getItem().copy(), System.nanoTime() + 15_000_000_000L);
            }
            return true;
        }
        return false;
    }

    private AccessoryBag(ChestMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        start = menu.getRowCount() * 9;
        preview = new Ghost(menu);
        if (opening != null && opening.expires > System.nanoTime()) chosen = opening;
        opening = null;
    }

    private boolean ready() {
        if (!Skyblock.on() || minecraft.gui.screen() != this || minecraft.player == null || minecraft.player.isSpectator()
            || minecraft.player.containerMenu != menu || !menu.getCarried().isEmpty() || menu.getSlot(start).x < 0) return false;
        for (int i = start - 9; i < start; i++) {
            var item = menu.getSlot(i).getItem();
            if (item.is(Items.BARRIER) && Skyblock.plain(item.getHoverName()).trim().equalsIgnoreCase("Close")) return true;
        }
        return false;
    }

    private Slot selected() {
        if (chosen == null || chosen.owner != Saved.current()) return null;
        var slot = menu.getSlot(start + (chosen.index + 27) % 36);
        var item = slot.getItem();
        if (slot.getContainerSlot() != chosen.index || !eligible(slot)) return null;
        //The server can append click instructions to the same physical accessory.
        String uuid = SkyItem.uuid(item);
        return ItemStack.matches(item, chosen.item) || !uuid.isEmpty() && uuid.equals(SkyItem.uuid(chosen.item))
            && SkyItem.id(item).equals(SkyItem.id(chosen.item)) ? slot : null;
    }

    private static boolean prompt(ItemStack stack, Pattern action) {
        return SkyItem.lore(stack).stream().anyMatch(line -> action.matcher(Skyblock.plain(line).trim()).matches());
    }

    private boolean owned(Slot source) {
        String id = SkyItem.id(source.getItem());
        for (int i = 0; i < start - 9; i++) {
            var item = menu.getSlot(i).getItem();
            if (id.equals(SkyItem.id(item)) && prompt(item, REMOVE)) return true;
        }
        return false;
    }

    @Override
    protected void extractSlots(GuiGraphicsExtractor g, int mx, int my) {
        super.extractSlots(g, mx, my);
        action = null;
        if (!ready()) return;
        Slot target = selected();
        Slot over = target == null && hoveredSlot != null && eligible(hoveredSlot) ? hoveredSlot : target;
        boolean already = over != null && owned(over);
        int count = 0;
        for (int i = start; i < menu.slots.size(); i++) {
            var slot = menu.getSlot(i);
            if (!eligible(slot)) continue;
            count++;
            int color = slot != over ? 0xFF248452 : already ? 0xFFB26B00 : 0xFF00CFFF;
            if (slot == sending && System.nanoTime() - sentAt < WAIT) color = 0xFFFFD34D;
            g.outline(slot.x - 1, slot.y - 1, 18, 18, color);
        }
        if (count == 0) return;
        var first = menu.getSlot(start);
        String label = Look.tr("islet.accessory." + (already ? "owned" : target == null ? "quick" : "equip"));
        int width = Math.min(imageWidth - first.x - 12 - font.width(playerInventoryTitle), font.width(label) + 8);
        int x = imageWidth - 8 - width, y = first.y - 14;
        if (target != null && !already) {
            action = new Rect(x, y, width, 12);
            boolean hovered = action.has(mx - leftPos, my - topPos);
            Ui.card(g, x, y, width, 12, hovered, true);
            if (hovered) g.setTooltipForNextFrame(font, target.getItem(), mx, my);
        }
        Look.text(g, font, label, x + 4, y + 2, width - 8);
    }

    //A separate player input commits the transfer. Opening a menu alone never moves an item.
    private boolean equip(Slot source) {
        if (source == null || !ready() || source.container != minecraft.player.getInventory() || !source.mayPickup(minecraft.player)
            || source == sending && System.nanoTime() - sentAt < WAIT) return false;
        if (owned(source)) {
            Hint.show(Component.translatable("islet.accessory.owned"));
            return false;
        }
        if (chosen != null && chosen.index == source.getContainerSlot()) chosen = null;
        sending = source;
        sentAt = System.nanoTime();
        action = null;
        ContainerInput input = prompt(source.getItem(), ADD) ? ContainerInput.PICKUP : ContainerInput.QUICK_MOVE;
        preview.click(true, input, 0, () -> super.slotClicked(source, source.index, 0, input));
        return true;
    }

    @Override
    protected void slotClicked(Slot slot, int slotId, int button, ContainerInput input) {
        if (input == ContainerInput.QUICK_MOVE && slot != null && eligible(slot) && ready()) equip(slot);
        else super.slotClicked(slot, slotId, button, input);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (chosen != null && !searchBox().isFocused() && !dylan.islet.items.Items.typing()
            && (event.key() == InputConstants.KEY_RETURN || event.key() == InputConstants.KEY_NUMPADENTER)) {
            return action != null && equip(selected());
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT && action != null && action.has(event.x() - leftPos, event.y() - topPos)) {
            equip(selected());
            return true;
        }
        return super.mouseClicked(event, doubled);
    }
}
