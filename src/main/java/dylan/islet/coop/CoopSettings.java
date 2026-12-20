package dylan.islet.coop;

public class CoopSettings {
    public boolean enabled = true;
    public boolean popups = true;
    public boolean translate = true; //sends what others write to the translator, without names
    public boolean local = false; //does it here instead, but needs a file for every language
    public String server = "https://ntfy.sh";
}
