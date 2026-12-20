package dylan.islet.menus;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.SharedConstants;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

public class GhostTest {
    private AbstractContainerMenu menu;
    private Ghost ghost;
    private int sent;

    @BeforeAll
    static void boot() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        BuiltInRegistries.DATA_COMPONENT_INITIALIZERS.build(VanillaRegistries.createWorldLookup()).forEach(pending -> pending.apply());
    }

    @BeforeEach
    void make() {
        var container = new SimpleContainer(3);
        menu = new AbstractContainerMenu(null, 1) {
            {
                for (int i = 0; i < 3; i++) addSlot(new Slot(container, i, 0, 0));
            }

            @Override
            public ItemStack quickMoveStack(net.minecraft.world.entity.player.Player player, int index) {
                return ItemStack.EMPTY;
            }

            @Override
            public boolean stillValid(net.minecraft.world.entity.player.Player player) {
                return true;
            }
        };
        menu.slots.get(0).set(new ItemStack(Items.DIAMOND));
        ghost = new Ghost(menu);
        sent = 0;
    }

    //what vanilla does to the menu when it predicts a pickup
    private Runnable pickup(int slot) {
        return () -> {
            sent++;
            var stack = menu.slots.get(slot).getItem();
            menu.slots.get(slot).set(menu.getCarried());
            menu.setCarried(stack);
        };
    }

    @Test
    void buttonClickIsSentButNotShown() {
        ghost.click(true, ContainerInput.PICKUP, 0, pickup(0));
        assertEquals(1, sent);
        assertTrue(menu.getCarried().isEmpty());
        assertTrue(menu.slots.get(0).getItem().is(Items.DIAMOND));
    }

    @Test
    void itemSlotClickShowsRightAway() {
        ghost.click(false, ContainerInput.PICKUP, 0, pickup(0));
        assertEquals(1, sent);
        assertTrue(menu.getCarried().is(Items.DIAMOND));
        assertTrue(menu.slots.get(0).getItem().isEmpty());
    }

    @Test
    void itemOnTheMouseStaysThereWhenClickingAButton() {
        menu.setCarried(new ItemStack(Items.STICK));
        ghost.click(true, ContainerInput.PICKUP, 0, pickup(0));
        assertTrue(menu.getCarried().is(Items.STICK));
        assertTrue(menu.slots.get(0).getItem().is(Items.DIAMOND));
    }

    @Test
    void shiftAndNumberKeysAreQuietToo() {
        ghost.click(true, ContainerInput.QUICK_MOVE, 0, () -> menu.slots.get(0).set(ItemStack.EMPTY));
        assertTrue(menu.slots.get(0).getItem().is(Items.DIAMOND));
        ghost.click(true, ContainerInput.SWAP, 1, () -> menu.slots.get(1).set(new ItemStack(Items.DIAMOND)));
        assertTrue(menu.slots.get(1).getItem().isEmpty());
    }

    @Test
    void dragOverAButtonIsQuietUntilTheEnd() {
        menu.setCarried(new ItemStack(Items.STICK, 4));
        int start = AbstractContainerMenu.getQuickcraftMask(0, 0);
        int add = AbstractContainerMenu.getQuickcraftMask(1, 0);
        int end = AbstractContainerMenu.getQuickcraftMask(2, 0);
        ghost.click(false, ContainerInput.QUICK_CRAFT, start, () -> {});
        ghost.click(true, ContainerInput.QUICK_CRAFT, add, () -> {});
        ghost.click(false, ContainerInput.QUICK_CRAFT, end, () -> {
            menu.slots.get(0).set(new ItemStack(Items.STICK, 2));
            menu.setCarried(new ItemStack(Items.STICK, 2));
        });
        assertTrue(menu.slots.get(0).getItem().is(Items.DIAMOND));
        assertEquals(4, menu.getCarried().getCount());
        ghost.click(false, ContainerInput.QUICK_CRAFT, start, () -> {});
        ghost.click(false, ContainerInput.QUICK_CRAFT, end, () -> menu.setCarried(ItemStack.EMPTY));
        assertTrue(menu.getCarried().isEmpty());
    }
}
