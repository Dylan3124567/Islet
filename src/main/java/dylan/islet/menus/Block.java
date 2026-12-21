package dylan.islet.menus;

//a part of a layout that sits in the window. its slots are placed once the window size is known
public interface Block {
    int width();

    int height();

    //true when stretch changes the width, false for blocks with a size of their own
    default boolean flexible() {
        return false;
    }

    //a block that fills the window width takes it here
    default void stretch(int width) {
    }

    //a block that can lose rows to fit a small window gives back the height it freed
    default int shrink(int excess) {
        return 0;
    }

    //Keep the controls and their hit boxes when the panel still needs less height.
    default void compact() {
    }

    void place(Builder builder, int x, int y);
}
