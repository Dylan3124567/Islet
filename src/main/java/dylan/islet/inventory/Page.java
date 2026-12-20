package dylan.islet.inventory;

//one entry of the storage list, an ender chest page or a backpack
public record Page(String key, String name, int slots, String state) {
    public static final String OPEN = "open";
    public static final String LOCKED = "locked";
    public static final String EMPTY = "empty"; //a backpack slot with nothing in it

    public boolean isEnder() {
        return key.startsWith("ec");
    }

    //the command that opens it, like /ec 2
    public String command() {
        return (isEnder() ? "/ec " : "/bp ") + key.substring(2);
    }
}
